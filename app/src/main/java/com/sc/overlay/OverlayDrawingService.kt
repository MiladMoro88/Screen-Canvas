package com.sc.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sc.R
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingTool
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackKind
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.SettingsSyncCoordinator
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathResultPopup
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelDownloadController
import com.sc.freecanvas.HandwritingModelStatusStore
import com.sc.freecanvas.MATH_RESULT_POPUP_EXIT_ANIM_MS
import com.sc.freecanvas.MATH_RESULT_POPUP_MAX_WIDTH_DP
import com.sc.freecanvas.MATH_RESULT_POPUP_SIDE_PADDING_DP
import com.sc.freecanvas.MathSuggestionState
import com.sc.freecanvas.MlKitHandwritingEngine
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.GestureConfiguratorModal
import com.sc.ui.theme.ScreenCanvasTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private val BUTTERY_EASE_OUT = PathInterpolator(0.22f, 1f, 0.36f, 1f)
private val OVERLAY_HISTORY_NONEMPTY_MARKER = listOf(emptyList<com.sc.drawing.DrawingStroke>())

private fun com.sc.drawing.DrawingUiState.forOverlayChrome(): com.sc.drawing.DrawingUiState =
  copy(
    strokes = emptyList(),
    undoHistory = if (undoHistory.isNotEmpty()) OVERLAY_HISTORY_NONEMPTY_MARKER else emptyList(),
    redoHistory = if (redoHistory.isNotEmpty()) OVERLAY_HISTORY_NONEMPTY_MARKER else emptyList(),
    activeStroke = null,
    eraserCursorPosition = null,
    shapeCorrectionSparkle = null,
    gestureFeedback = null,
    gestureHudMessage = null,
    gestureHudTimestamp = 0L,
  )

class OverlayDrawingService : Service() {

  private lateinit var windowManager: WindowManager
  private lateinit var repository: DrawingRepository
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var lifecycleOwner: OverlayLifecycleOwner? = null
  private var canvasContainer: OverlayCanvasContainer? = null
  private var canvasParams: WindowManager.LayoutParams? = null

  private var pillView: ComposeView? = null
  private var pillParams: WindowManager.LayoutParams? = null
  private val pillVisibleState = mutableStateOf(false)
  private val pillReadyToRevealState = mutableStateOf(false)
  private val pillCollapsedState = mutableStateOf(false)
  private val pillBubbleCollapsedState = mutableStateOf(false)
  private val pillDraggingState = mutableStateOf(false)
  private val usableScreenSizeState = mutableStateOf(1080 to 2400)
  private val isPortraitState = mutableStateOf(true)
  private val anchoredRightState = mutableStateOf(true)
  private var anchoredRight: Boolean
    get() = anchoredRightState.value
    set(value) {
      anchoredRightState.value = value
    }
  private var edgeSnapAnimator: ValueAnimator? = null
  private var desiredPillContentSize = IntSize.Zero
  private var lastExpandedPillContentSize = IntSize.Zero
  private var pendingPillBoundsSync = false
  private var expandFromBubbleCenterPending = false
  private var collapseToBubbleCenterPending = false
  private var preCollapsePillX = 0
  private var preCollapsePillY = 0
  private var preCollapsePillW = 0
  private var preCollapsePillH = 0
  private var bubbleDraggedSinceCollapse = false
  private var initializedPillPlacement = false
  private var pendingSessionPlacementRestore = false
  private val sessionPositionMemory = OverlaySessionPositionMemory()
  private val autoCollapseInteractionTickState = mutableStateOf(0)
  private var lastMeasuredPillW = 0
  private var lastMeasuredPillH = 0
  private var brushTopOffsetInPillPx: Int? = null
  private var highlightTopOffsetInPillPx: Int? = null
  private var eraserTopOffsetInPillPx: Int? = null

  private var popoverView: FrameLayout? = null
  private var popoverParams: WindowManager.LayoutParams? = null
  private val popoverVisibleState = mutableStateOf(false)
  private val openPopoverState = mutableStateOf(OverlayPopover.NONE)
  private val popoverOriginState = mutableStateOf(TransformOrigin(0f, 0.08f))
  private var popoverCloseJob: Job? = null

  private var overlayMathEngine: MlKitHandwritingEngine? = null
  private var overlayMathJob: Job? = null
  private var mathPopupView: ComposeView? = null
  private var mathPopupWindowParams: WindowManager.LayoutParams? = null
  private var mathPopupRemoveJob: Job? = null
  private val overlayMathSuggestionState = mutableStateOf<MathSuggestionState?>(null)
  private var nextOverlayMathSuggestionId = 1L

  private var isStopping = false

  internal var gestureHapticCountForTesting: Int = 0
    private set

  internal var lastGestureHapticConstantForTesting: Int? = null
    private set

  internal var vibratorFallbackCountForTesting: Int = 0
    private set

  internal fun getPillWindowParamsForTesting(): WindowManager.LayoutParams? = pillParams

  internal fun getCanvasContainerForTesting(): View? = canvasContainer

  internal fun getOpenPopoverNameForTesting(): String? =
    openPopoverState.value.takeIf { it != OverlayPopover.NONE }?.name

  internal fun getPopoverViewForTesting(): View? = popoverView

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    repository = DrawingRepository.getInstance(applicationContext)
    SettingsSyncCoordinator.bind(repository, FreeCanvasRepository.getInstance(applicationContext))
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopOverlayGracefully()
      return START_NOT_STICKY
    }

    isStopping = false
    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return START_NOT_STICKY
    }

    if (canvasContainer == null) {
      attachOverlayWindows()
    }
    repository.setOverlayActive(true)
    serviceScope.launch(Dispatchers.Default) {
      ScreenCanvasTileService.requestTileSync(applicationContext)
    }
    return START_STICKY
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    val oldUsableSize = usableScreenSizeState.value
    val oldPortrait = isPortraitState.value
    val newSize = getUsableScreenSize()
    val newPortrait = isScreenPortrait(newConfig, knownSize = newSize)
    val portraitChanged = newPortrait != oldPortrait
    val direction = repository.state.value.overlayDirection

    if (portraitChanged && pillBubbleCollapsedState.value) {
      saveCurrentBubblePlacement(
        isLandscape = !oldPortrait,
        direction = direction,
        knownUsableSize = oldUsableSize,
      )
    }

    usableScreenSizeState.value = newSize
    isPortraitState.value = newPortrait
    updateOverlayMathPopupWindowWidth(newSize.first)

    if (portraitChanged) {
      pendingSessionPlacementRestore = true
      collapseToBubbleCenterPending = false
      preCollapsePillW = 0
      preCollapsePillH = 0
      bubbleDraggedSinceCollapse = true
      if (direction == OverlayDirection.HORIZONTAL) {
        pillCollapsedState.value = newPortrait
      }
    }
    pillView?.post {
      syncPillWindowBounds()
      repositionPopover()
    }
  }

  private fun overlayWindowType(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
      @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
    }

  private fun isScreenPortrait(
    config: Configuration = resources.configuration,
    knownSize: Pair<Int, Int>? = null,
  ): Boolean {
    return when (config.orientation) {
      Configuration.ORIENTATION_PORTRAIT -> true
      Configuration.ORIENTATION_LANDSCAPE -> false
      else -> {
        val (w, h) = knownSize ?: getUsableScreenSize()
        h >= w
      }
    }
  }

  private fun getUsableScreenSize(): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val metrics = windowManager.currentWindowMetrics
      val insets =
        metrics.windowInsets.getInsetsIgnoringVisibility(
          WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
      val usableW = (metrics.bounds.width() - insets.left - insets.right).coerceAtLeast(1)
      val usableH = (metrics.bounds.height() - insets.top - insets.bottom).coerceAtLeast(1)
      return usableW to usableH
    }
    val dm = resources.displayMetrics
    return dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
  }

  private fun attachOverlayWindows() {
    val owner =
      OverlayLifecycleOwner().apply {
        performRestore(null)
        handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        handleLifecycleEvent(Lifecycle.Event.ON_START)
        handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
      }
    lifecycleOwner = owner

    val overlayType = overlayWindowType()

    // 1. Full-screen drawing canvas overlay window
    val cParams =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          overlayType,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
        .apply { gravity = Gravity.TOP or Gravity.START }
    canvasParams = cParams

    val container =
      OverlayCanvasContainer(
        context = this,
        repository = repository,
        onCanvasTouchDown = {
          if (openPopoverState.value != OverlayPopover.NONE) {
            closePopover()
          }
        },
        onGestureAction = { gesture ->
          handleOverlayGestureAction(gesture)
        },
      )
    val canvasCompose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
          val uiState by repository.state.collectAsStateWithLifecycle()
          ScreenCanvasTheme(appLanguage = uiState.appLanguage) {
            OverlayCanvasLayer(uiState = uiState)
          }
        }
      }
    container.setViewTreeLifecycleOwner(owner)
    container.setViewTreeViewModelStoreOwner(owner)
    container.setViewTreeSavedStateRegistryOwner(owner)
    canvasContainer = container
    windowManager.addView(container, cParams)
    container.post {
      if (!isStopping && canvasContainer === container && container.isAttachedToWindow && canvasCompose.parent == null) {
        container.addView(
          canvasCompose,
          FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
          ),
        )
      }
    }
    startOverlayMathObserver(owner)

    // 2. Draggable Material You overlay pill (Vertical: right edge; Horizontal: top-right edge)
    val initialScreenSize = getUsableScreenSize()
    usableScreenSizeState.value = initialScreenSize
    val initialPortrait = isScreenPortrait(knownSize = initialScreenSize)
    isPortraitState.value = initialPortrait
    val initialDirection = repository.state.value.overlayDirection
    val initialSize = repository.state.value.overlaySize
    anchoredRight = true
    val pParams =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          overlayType,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = EDGE_SNAP_MARGIN_PX
          y = EDGE_SNAP_MARGIN_PX
        }
    pillParams = pParams
    pillVisibleState.value = true
    pillReadyToRevealState.value = false
    pillCollapsedState.value =
      shouldHorizontalOverlayStartCollapsed(initialDirection, initialPortrait)
    pillBubbleCollapsedState.value = false
    pillDraggingState.value = false
    desiredPillContentSize = IntSize.Zero
    lastExpandedPillContentSize = IntSize.Zero
    pendingPillBoundsSync = false
    expandFromBubbleCenterPending = false
    initializedPillPlacement = false
    lastMeasuredPillW = 0
    lastMeasuredPillH = 0

    val pView =
      ComposeView(this).apply {
        isHapticFeedbackEnabled = true
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
          val chromeFlow =
            remember(repository) {
              repository.state.map { it.forOverlayChrome() }.distinctUntilChanged()
            }
          val uiState by
            chromeFlow.collectAsStateWithLifecycle(
              initialValue = repository.state.value.forOverlayChrome()
            )
          ScreenCanvasTheme(appLanguage = uiState.appLanguage) {
            val visible by pillVisibleState
            val readyToReveal by pillReadyToRevealState
            val isCollapsed by pillCollapsedState
            val isBubbleCollapsed by pillBubbleCollapsedState
            val isDragging by pillDraggingState
            val screenSize by usableScreenSizeState
            val composeDensity = LocalDensity.current
            val maxAllowedWidthDp =
              with(composeDensity) {
                (screenSize.first - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(100).toDp()
              }
            val maxAllowedHeightDp =
              with(composeDensity) {
                (screenSize.second - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(100).toDp()
              }

            val enterOffsetFraction = remember { Animatable(1f) }
            LaunchedEffect(readyToReveal) {
              if (readyToReveal) {
                enterOffsetFraction.snapTo(1f)
                enterOffsetFraction.animateTo(
                  targetValue = 0f,
                  animationSpec = tween(durationMillis = 230, easing = OVERLAY_COLLAPSE_EASING),
                )
              } else {
                enterOffsetFraction.snapTo(1f)
              }
            }

            val isRightAligned by anchoredRightState
            val openPopoverNow by openPopoverState
            val interactionTick by autoCollapseInteractionTickState
            LaunchedEffect(
              uiState.autoCollapseOverlayEnabled,
              isBubbleCollapsed,
              isDragging,
              openPopoverNow,
              readyToReveal,
              interactionTick,
            ) {
              if (
                uiState.autoCollapseOverlayEnabled &&
                  readyToReveal &&
                  !isBubbleCollapsed &&
                  !isDragging &&
                  openPopoverNow == OverlayPopover.NONE
              ) {
                delay(OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS)
                if (!pillBubbleCollapsedState.value && openPopoverState.value == OverlayPopover.NONE) {
                  collapsePillToBubble()
                }
              }
            }
            Box(
              contentAlignment =
                if (isRightAligned) Alignment.TopEnd else Alignment.TopStart,
              modifier =
                Modifier.graphicsLayer {
                  clip = true
                  val offset =
                    computePillOpenTranslation(
                      direction = uiState.overlayDirection,
                      anchoredRight = isRightAligned,
                      remainingFraction = enterOffsetFraction.value,
                      widthPx = size.width,
                      heightPx = size.height,
                    )
                  translationX = offset.x
                  translationY = offset.y
                },
            ) {
              AnimatedVisibility(
                visible = visible,
                enter = EnterTransition.None,
                exit =
                  fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                    if (uiState.overlayDirection == OverlayDirection.VERTICAL) {
                      slideOutHorizontally(
                        targetOffsetX = { if (isRightAligned) it else -it },
                        animationSpec = tween(170, easing = FastOutSlowInEasing),
                      )
                    } else {
                      slideOutVertically(
                        targetOffsetY = { -it },
                        animationSpec = tween(170, easing = FastOutSlowInEasing),
                      )
                    },
              ) {
                OverlayPillCard(
                  uiState = uiState,
                  isCollapsed = isCollapsed,
                  isBubbleCollapsed = isBubbleCollapsed,
                  isDragging = isDragging,
                  maxAllowedWidth = maxAllowedWidthDp,
                  maxAllowedHeight = maxAllowedHeightDp,
                  onBrushTopYChanged = { topPx -> brushTopOffsetInPillPx = topPx },
                  onHighlightTopYChanged = { topPx -> highlightTopOffsetInPillPx = topPx },
                  onEraserTopYChanged = { topPx -> eraserTopOffsetInPillPx = topPx },
                  onDesiredContentSizeChanged = { contentSize ->
                    if (contentSize.width > 0 && contentSize.height > 0) {
                      if (!pillBubbleCollapsedState.value) {
                        lastExpandedPillContentSize = contentSize
                      }
                      if (contentSize != desiredPillContentSize) {
                        desiredPillContentSize = contentSize
                        if (!initializedPillPlacement) {
                          syncPillWindowBounds()
                        } else {
                          this@apply.post { syncPillWindowBounds() }
                        }
                      }
                    }
                  },
                  onSelectTool = { tool ->
                    repository.selectTool(tool)
                    closePopover()
                  },
                  onLongPressBrush = {
                    repository.selectTool(DrawingTool.BRUSH)
                    togglePopover(owner, OverlayPopover.BRUSH_SETTINGS)
                  },
                  onLongPressHighlight = {
                    repository.selectTool(DrawingTool.HIGHLIGHTER)
                    togglePopover(owner, OverlayPopover.HIGHLIGHT_SETTINGS)
                  },
                  onLongPressEraser = { togglePopover(owner, OverlayPopover.CLEAR_CONFIRM) },
                  onUndo = { repository.undo() },
                  onRedo = { repository.redo() },
                  onToggleTouchMode = {
                    repository.enableTouchMode()
                    closePopover()
                  },
                  onToggleCollapse = { pillCollapsedState.value = !isCollapsed },
                  onDoubleTapToBubble = {
                    closePopover()
                    collapsePillToBubble()
                  },
                  onExpandFromBubble = {
                    expandPillFromBubble()
                  },
                  onDragStart = {
                    edgeSnapAnimator?.cancel()
                    pillDraggingState.value = true
                    autoCollapseInteractionTickState.value++
                  },
                  onDragByRaw = { dx, dy ->
                    movePillBy(dx, dy)
                    autoCollapseInteractionTickState.value++
                  },
                  onDragEnd = {
                    pillDraggingState.value = false
                    snapPillToNearestEdge(repository.state.value.overlayDirection)
                    autoCollapseInteractionTickState.value++
                  },
                  onCloseOverlay = { stopOverlayGracefully() },
                  onOverlayInteraction = { autoCollapseInteractionTickState.value++ },
                  bubbleContentAlignment =
                    when {
                      uiState.overlayDirection == OverlayDirection.HORIZONTAL ->
                        if (isRightAligned) Alignment.TopEnd else Alignment.TopStart
                      isRightAligned -> Alignment.TopEnd
                      else -> Alignment.TopStart
                    },
                )
              }
            }
          }
        }
      }
    pView.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
      val measuredW = right - left
      val measuredH = bottom - top
      if (measuredW <= 0 || measuredH <= 0) return@addOnLayoutChangeListener
      if (measuredW != lastMeasuredPillW || measuredH != lastMeasuredPillH) {
        lastMeasuredPillW = measuredW
        lastMeasuredPillH = measuredH
        if (!initializedPillPlacement) {
          syncPillWindowBounds()
        } else {
          pView.post { syncPillWindowBounds() }
        }
      }
    }
    pView.visibility = View.INVISIBLE
    pillView = pView
    windowManager.addView(pView, pParams)
    pView.viewTreeObserver.addOnPreDrawListener(
      object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
          pView.viewTreeObserver.removeOnPreDrawListener(this)
          syncPillWindowBounds()
          return true
        }
      }
    )

    serviceScope.launch {
      repository.state
        .map { it.isScreenInteractable }
        .distinctUntilChanged()
        .collect { interactable -> updateCanvasTouchability(interactable) }
    }

    serviceScope.launch {
      var lastDirection = initialDirection
      var lastSize = initialSize
      var lastLtr = repository.state.value.horizontalLeftToRight
      var lastTransparency = repository.state.value.overlayTransparency
      repository.state
        .map {
          PillLayoutConfigKey(
            direction = it.overlayDirection,
            size = it.overlaySize,
            horizontalLeftToRight = it.horizontalLeftToRight,
            transparency = it.overlayTransparency,
          )
        }
        .distinctUntilChanged()
        .collect { key ->
          val directionChanged = key.direction != lastDirection
          val sizeChanged = key.size != lastSize
          val ltrChanged = key.horizontalLeftToRight != lastLtr
          val transparencyChanged = key.transparency != lastTransparency
          if (directionChanged || sizeChanged || ltrChanged || transparencyChanged) {
            val previousDirection = lastDirection
            lastDirection = key.direction
            lastSize = key.size
            lastLtr = key.horizontalLeftToRight
            lastTransparency = key.transparency
            if (!openPopoverState.value.isCenteredGesturePopup) {
              closePopover()
            }
            edgeSnapAnimator?.cancel()
            edgeSnapAnimator = null
            if (directionChanged) {
              pendingSessionPlacementRestore = true
              pillCollapsedState.value =
                shouldHorizontalOverlayStartCollapsed(key.direction, isPortraitState.value)
              desiredPillContentSize = IntSize.Zero
              lastExpandedPillContentSize = IntSize.Zero
              pendingPillBoundsSync = false
              expandFromBubbleCenterPending = false
              collapseToBubbleCenterPending = false
              preCollapsePillW = 0
              preCollapsePillH = 0
              bubbleDraggedSinceCollapse = false
              lastMeasuredPillW = 0
              lastMeasuredPillH = 0
              pParams.width = WindowManager.LayoutParams.WRAP_CONTENT
              pParams.height = WindowManager.LayoutParams.WRAP_CONTENT
            }
            pView.post { syncPillWindowBounds() }
          }
        }
    }
  }

  private fun syncPillWindowBounds() {
    val pView = pillView ?: return
    val pParams = pillParams ?: return
    if (!pView.isAttachedToWindow) return

    val desiredW = desiredPillContentSize.width
    val desiredH = desiredPillContentSize.height
    if (desiredW <= 0 || desiredH <= 0) return

    val (curUsableW, curUsableH) = getUsableScreenSize()
    usableScreenSizeState.value = curUsableW to curUsableH

    val isLandscapeNow = curUsableW > curUsableH
    val currentDirection = repository.state.value.overlayDirection
    val isBubbleNow = pillBubbleCollapsedState.value
    val savedPlacement =
      if (isBubbleNow) {
        sessionPositionMemory.getBubble(isLandscapeNow, currentDirection)
      } else {
        sessionPositionMemory.get(isLandscapeNow, currentDirection)
      }

    if (!initializedPillPlacement) {
      initializedPillPlacement = true
      pendingSessionPlacementRestore = false
      anchoredRight = savedPlacement?.anchoredRight ?: true
      val bounds =
        computePillWindowBounds(
          desiredW = desiredW,
          desiredH = desiredH,
          usableW = curUsableW,
          usableH = curUsableH,
          currentX = pParams.x,
          currentY = pParams.y,
          direction = currentDirection,
          anchoredRight = anchoredRight,
          initialPlacement = savedPlacement == null,
          sessionPlacement = savedPlacement,
        )
      pParams.width = bounds.widthParam
      pParams.height = bounds.heightParam
      pParams.x = bounds.x
      pParams.y = bounds.y
      runCatching { windowManager.updateViewLayout(pView, pParams) }
      if (pView.visibility != View.VISIBLE) {
        pView.visibility = View.VISIBLE
      }
      pillReadyToRevealState.value = true
      repositionPopover()
      return
    }

    if (pillDraggingState.value || edgeSnapAnimator?.isRunning == true) {
      pendingPillBoundsSync = true
      return
    }
    pendingPillBoundsSync = false

    val shouldRestoreOrCenter = pendingSessionPlacementRestore
    pendingSessionPlacementRestore = false
    if (shouldRestoreOrCenter) {
      anchoredRight = savedPlacement?.anchoredRight ?: true
    }
    val bubblePxNow = currentBubbleDiameterPx()
    val expandCenter = expandFromBubbleCenterPending
    expandFromBubbleCenterPending = false
    val shouldCenterCollapse =
      collapseToBubbleCenterPending &&
        pillBubbleCollapsedState.value &&
        desiredW <= (bubblePxNow * 1.35f).roundToInt() &&
        desiredH <= (bubblePxNow * 1.35f).roundToInt()
    val (baseCurrentX, baseCurrentY) =
      when {
        expandCenter -> {
          val origin =
            computeExpandedPillOriginFromBubble(
              preCollapsePillX = preCollapsePillX,
              preCollapsePillY = preCollapsePillY,
              preCollapsePillW = preCollapsePillW,
              preCollapsePillH = preCollapsePillH,
              bubbleX = pParams.x,
              bubbleY = pParams.y,
              bubbleW = pParams.width,
              bubbleH = pParams.height,
              targetPillW = desiredW,
              targetPillH = desiredH,
              direction = currentDirection,
              bubbleDraggedSinceCollapse = bubbleDraggedSinceCollapse,
            )
          preCollapsePillW = 0
          preCollapsePillH = 0
          bubbleDraggedSinceCollapse = false
          origin
        }
        shouldCenterCollapse -> {
          collapseToBubbleCenterPending = false
          computeCenteredBubbleOrigin(
            pillX = preCollapsePillX,
            pillY = preCollapsePillY,
            pillW = preCollapsePillW,
            pillH = preCollapsePillH,
            bubbleW = desiredW,
            bubbleH = desiredH,
            direction = currentDirection,
          )
        }
        else -> pParams.x to pParams.y
      }
    val bounds =
      computePillWindowBounds(
        desiredW = desiredW,
        desiredH = desiredH,
        usableW = curUsableW,
        usableH = curUsableH,
        currentX = baseCurrentX,
        currentY = baseCurrentY,
        direction = currentDirection,
        anchoredRight = anchoredRight,
        initialPlacement = shouldRestoreOrCenter && savedPlacement == null,
        sessionPlacement = if (shouldRestoreOrCenter) savedPlacement else null,
      )
    if (
      pParams.width != bounds.widthParam ||
        pParams.height != bounds.heightParam ||
        pParams.x != bounds.x ||
        pParams.y != bounds.y
    ) {
      pParams.width = bounds.widthParam
      pParams.height = bounds.heightParam
      pParams.x = bounds.x
      pParams.y = bounds.y
      runCatching { windowManager.updateViewLayout(pView, pParams) }
      repositionPopover()
    }
    if (pView.visibility != View.VISIBLE) {
      pView.visibility = View.VISIBLE
    }
    if (!pillReadyToRevealState.value) {
      pillReadyToRevealState.value = true
    }
  }

  private fun currentBubbleDiameterPx(): Int {
    val density = resources.displayMetrics.density
    val spec = overlaySizeSpec(repository.state.value.overlaySize)
    return (overlayBubbleDiameterFor(spec).value * density).roundToInt().coerceAtLeast(1)
  }

  private fun saveCurrentBubblePlacement(
    isLandscape: Boolean,
    direction: OverlayDirection,
    knownUsableSize: Pair<Int, Int>? = null,
  ) {
    val pParams = pillParams ?: return
    val (usableW, usableH) = knownUsableSize ?: getUsableScreenSize()
    val bubblePx = currentBubbleDiameterPx()
    val placement =
      computeBubbleSessionPlacement(
        x = pParams.x,
        y = pParams.y,
        bubbleW = bubblePx,
        bubbleH = bubblePx,
        usableW = usableW,
        usableH = usableH,
        direction = direction,
        anchoredRight = anchoredRight,
      )
    sessionPositionMemory.putBubble(
      isLandscape = isLandscape,
      direction = direction,
      placement = placement,
    )
  }

  private fun collapsePillToBubble() {
    if (pillBubbleCollapsedState.value) return
    val pParams = pillParams
    val pView = pillView
    val direction = repository.state.value.overlayDirection
    if (desiredPillContentSize.width > 0 && desiredPillContentSize.height > 0) {
      lastExpandedPillContentSize = desiredPillContentSize
    }
    if (pParams != null) {
      preCollapsePillX = pParams.x
      preCollapsePillY = pParams.y
      preCollapsePillW =
        pParams.width.takeIf { it > 0 }
          ?: pView?.width?.takeIf { it > 0 }
          ?: lastExpandedPillContentSize.width
      preCollapsePillH =
        pParams.height.takeIf { it > 0 }
          ?: pView?.height?.takeIf { it > 0 }
          ?: lastExpandedPillContentSize.height
      bubbleDraggedSinceCollapse = false
      collapseToBubbleCenterPending = true
      val (curUsableW, curUsableH) = getUsableScreenSize()
      val bubblePx = currentBubbleDiameterPx()
      val (centeredBubbleX, centeredBubbleY) =
        computeCenteredBubbleOrigin(
          pillX = preCollapsePillX,
          pillY = preCollapsePillY,
          pillW = preCollapsePillW,
          pillH = preCollapsePillH,
          bubbleW = bubblePx,
          bubbleH = bubblePx,
          direction = direction,
        )
      val placement =
        computeBubbleSessionPlacement(
          x = centeredBubbleX,
          y = centeredBubbleY,
          bubbleW = bubblePx,
          bubbleH = bubblePx,
          usableW = curUsableW,
          usableH = curUsableH,
          direction = direction,
          anchoredRight = anchoredRight,
        )
      sessionPositionMemory.putBubble(
        isLandscape = curUsableW > curUsableH,
        direction = direction,
        placement = placement,
      )
    }
    pillBubbleCollapsedState.value = true
  }

  private fun expandPillFromBubble() {
    edgeSnapAnimator?.cancel()
    edgeSnapAnimator = null
    pillDraggingState.value = false
    pendingPillBoundsSync = false
    collapseToBubbleCenterPending = false
    expandFromBubbleCenterPending = true
    if (lastExpandedPillContentSize.width > 0 && lastExpandedPillContentSize.height > 0) {
      desiredPillContentSize = lastExpandedPillContentSize
    }
    pillBubbleCollapsedState.value = false
    autoCollapseInteractionTickState.value++
    // Immediately resize the WindowManager window to full pill size before the expand morph renders
    // so the pill is never trapped or clipped inside the tiny bubble window bounds.
    syncPillWindowBounds()
    pillView?.post { syncPillWindowBounds() }
  }

  private fun togglePopover(owner: OverlayLifecycleOwner, target: OverlayPopover) {
    val next = if (openPopoverState.value == target) OverlayPopover.NONE else target
    openPopoverState.value = next
    if (next == OverlayPopover.NONE) {
      closePopover()
    } else {
      showOrUpdatePopover(owner)
    }
  }

  private fun openGestureActionPopup(owner: OverlayLifecycleOwner, action: GestureAction) {
    val target =
      when (action) {
        GestureAction.OPEN_OVERLAY_SIZE_PICKER -> OverlayPopover.GESTURE_OVERLAY_SIZE_PICKER
        GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER ->
          OverlayPopover.GESTURE_OVERLAY_TRANSPARENCY_PICKER
        GestureAction.OPEN_BRUSH_SIZE_SLIDER -> OverlayPopover.GESTURE_BRUSH_SIZE_SLIDER
        GestureAction.OPEN_BRUSH_COLOR_PICKER -> OverlayPopover.GESTURE_BRUSH_COLOR_PICKER
        GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER -> OverlayPopover.GESTURE_HIGHLIGHT_SIZE_SLIDER
        GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER ->
          OverlayPopover.GESTURE_HIGHLIGHT_OPACITY_SLIDER
        GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER -> OverlayPopover.GESTURE_HIGHLIGHT_COLOR_PICKER
        GestureAction.OPEN_ERASER_SIZE_SLIDER -> OverlayPopover.GESTURE_ERASER_SIZE_SLIDER
        GestureAction.OPEN_GESTURE_SETTINGS -> OverlayPopover.GESTURE_SETTINGS
        else -> return
      }
    openPopoverState.value = target
    showOrUpdatePopover(owner)
  }

  private fun showOrUpdatePopover(owner: OverlayLifecycleOwner) {
    popoverCloseJob?.cancel()
    popoverCloseJob = null

    val targetPopover = openPopoverState.value
    val isCentered = targetPopover.isCenteredGesturePopup
    val (posX, posY, origin) = computePopoverPlacement()
    popoverOriginState.value = origin

    val desiredW =
      if (isCentered) WindowManager.LayoutParams.MATCH_PARENT
      else WindowManager.LayoutParams.WRAP_CONTENT
    val desiredH =
      if (isCentered) WindowManager.LayoutParams.MATCH_PARENT
      else WindowManager.LayoutParams.WRAP_CONTENT
    val desiredFlags =
      if (isCentered) WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
      else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

    val existingView = popoverView
    val existingParams = popoverParams
    if (existingView != null && existingParams != null) {
      existingParams.width = desiredW
      existingParams.height = desiredH
      existingParams.x = if (isCentered) 0 else posX
      existingParams.y = if (isCentered) 0 else posY
      existingParams.flags = desiredFlags
      existingView.getChildAt(0)?.layoutParams =
        FrameLayout.LayoutParams(desiredW, desiredH)
      if (existingView.isAttachedToWindow) {
        runCatching { windowManager.updateViewLayout(existingView, existingParams) }
      }
      popoverVisibleState.value = true
      return
    }

    val popParams =
      WindowManager.LayoutParams(
          desiredW,
          desiredH,
          overlayWindowType(),
          desiredFlags,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = if (isCentered) 0 else posX
          y = if (isCentered) 0 else posY
        }
    popoverParams = popParams
    popoverVisibleState.value = false

    val popCompose =
      ComposeView(this).apply {
        isHapticFeedbackEnabled = true
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
          val chromeFlow =
            remember(repository) {
              repository.state.map { it.forOverlayChrome() }.distinctUntilChanged()
            }
          val uiState by
            chromeFlow.collectAsStateWithLifecycle(
              initialValue = repository.state.value.forOverlayChrome()
            )
          ScreenCanvasTheme(appLanguage = uiState.appLanguage) {
            val visible by popoverVisibleState
            val activePopover by openPopoverState
            var lastActivePopover by remember { mutableStateOf(OverlayPopover.NONE) }
            if (activePopover != OverlayPopover.NONE) {
              lastActivePopover = activePopover
            }
            val effectivePopover =
              if (activePopover != OverlayPopover.NONE) activePopover else lastActivePopover

            LaunchedEffect(Unit) { popoverVisibleState.value = true }

            if (effectivePopover.isCenteredGesturePopup) {
              if (effectivePopover == OverlayPopover.GESTURE_SETTINGS) {
                GestureConfiguratorModal(
                  visible = visible && activePopover == OverlayPopover.GESTURE_SETTINGS,
                  savedBindings = uiState.gestureBindings,
                  disableBlur = uiState.disableBlur,
                  overlayTransparency = uiState.overlayTransparency,
                  onDismiss = { closePopover() },
                  onSave = { updated -> repository.setGestureBindings(updated) },
                )
              } else {
                Box(modifier = Modifier.fillMaxSize()) {
                  AnimatedVisibility(
                    visible = visible && activePopover.isCenteredGesturePopup,
                    enter = fadeIn(tween(220, easing = LinearOutSlowInEasing)),
                    exit = fadeOut(tween(190, easing = FastOutSlowInEasing)),
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(Color.Black.copy(alpha = 0.22f))
                          .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { closePopover() },
                          )
                          .testTag("overlay_gesture_popup_scrim")
                    )
                  }
                  AnimatedVisibility(
                    visible = visible && activePopover.isCenteredGesturePopup,
                    enter =
                      fadeIn(tween(220, easing = LinearOutSlowInEasing)) +
                        slideInVertically(
                          initialOffsetY = { it },
                          animationSpec =
                            spring(
                              dampingRatio = Spring.DampingRatioNoBouncy,
                              stiffness = 320f,
                              visibilityThreshold = IntOffset.VisibilityThreshold,
                            ),
                        ),
                    exit =
                      fadeOut(tween(190, easing = POPUP_EXIT_EASING)) +
                        slideOutVertically(
                          targetOffsetY = { it },
                          animationSpec = tween(230, easing = POPUP_EXIT_EASING),
                        ),
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Box(
                      modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      AnimatedContent(
                        targetState = effectivePopover,
                        contentAlignment = Alignment.Center,
                        transitionSpec = {
                          (fadeIn(tween(150, easing = FastOutSlowInEasing)) togetherWith
                              fadeOut(tween(110, easing = FastOutSlowInEasing)))
                            .using(SizeTransform(clip = false) { _, _ -> snap() })
                        },
                        label = "centeredGesturePopupSwitch",
                      ) { target ->
                        when (target) {
                          OverlayPopover.GESTURE_BRUSH_COLOR_PICKER ->
                            OverlayGestureColorPickerPopup(
                              isHighlight = false,
                              selectedColor = uiState.selectedColor,
                              paletteColors = uiState.paletteColors,
                              transparency = uiState.overlayTransparency,
                              onSelectColor = { color -> repository.selectColor(color) },
                              onUpdateSlotColor = { idx, color ->
                                repository.setPaletteColor(idx, color)
                              },
                              onResetSlotColor = { idx -> repository.resetPaletteColor(idx) },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_HIGHLIGHT_COLOR_PICKER ->
                            OverlayGestureColorPickerPopup(
                              isHighlight = true,
                              selectedColor = uiState.selectedHighlightColor,
                              paletteColors = uiState.highlightPaletteColors,
                              transparency = uiState.overlayTransparency,
                              onSelectColor = { color -> repository.selectHighlightColor(color) },
                              onUpdateSlotColor = { idx, color ->
                                repository.setHighlightPaletteColor(idx, color)
                              },
                              onResetSlotColor = { idx ->
                                repository.resetHighlightPaletteColor(idx)
                              },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_BRUSH_SIZE_SLIDER ->
                            OverlayGestureSliderPopup(
                              kind = OverlaySliderKind.BRUSH_SIZE,
                              uiState = uiState,
                              onValueChange = { px -> repository.setAppBrushThickness(px) },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_HIGHLIGHT_SIZE_SLIDER ->
                            OverlayGestureSliderPopup(
                              kind = OverlaySliderKind.HIGHLIGHT_SIZE,
                              uiState = uiState,
                              onValueChange = { px -> repository.setAppHighlightThickness(px) },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_HIGHLIGHT_OPACITY_SLIDER ->
                            OverlayGestureSliderPopup(
                              kind = OverlaySliderKind.HIGHLIGHT_OPACITY,
                              uiState = uiState,
                              onValueChange = { pct ->
                                repository.setAppHighlightOpacity(pct.roundToInt())
                              },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_ERASER_SIZE_SLIDER ->
                            OverlayGestureSliderPopup(
                              kind = OverlaySliderKind.ERASER_SIZE,
                              uiState = uiState,
                              onValueChange = { px -> repository.setAppEraserThickness(px) },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_OVERLAY_SIZE_PICKER ->
                            OverlayGestureSizePickerPopup(
                              selectedSize = uiState.overlaySize,
                              transparency = uiState.overlayTransparency,
                              onSelectSize = { size -> repository.setOverlaySize(size) },
                              onDismiss = { closePopover() },
                            )
                          OverlayPopover.GESTURE_OVERLAY_TRANSPARENCY_PICKER ->
                            OverlayGestureTransparencyPickerPopup(
                              selectedTransparency = uiState.overlayTransparency,
                              onSelectTransparency = { trans ->
                                repository.setOverlayTransparency(trans)
                              },
                              onDismiss = { closePopover() },
                            )
                          else -> {}
                        }
                      }
                    }
                  }
                }
              }
            } else {
              val isAnchoredTransitioning = !visible || activePopover == OverlayPopover.NONE
              val edgeFadeAlpha by
                androidx.compose.animation.core.animateFloatAsState(
                  targetValue = if (isAnchoredTransitioning) 1f else 0f,
                  animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                  label = "overlayAnchoredEdgeFade",
                )
              Box(
                modifier =
                  Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                      drawContent()
                      val strength = edgeFadeAlpha.coerceIn(0f, 1f)
                      if (strength > 0.005f && size.height > 1f) {
                        val fadePx = 28.dp.toPx().coerceIn(1f, size.height * 0.45f)
                        val startY = (size.height - fadePx).coerceAtLeast(0f)
                        drawRect(
                          brush =
                            Brush.verticalGradient(
                              colors = listOf(Color.Black, Color.Black.copy(alpha = 1f - strength)),
                              startY = startY,
                              endY = size.height,
                            ),
                          topLeft = Offset(0f, startY),
                          size = Size(size.width, size.height - startY),
                          blendMode = BlendMode.DstIn,
                        )
                      }
                    }
              ) {
                AnimatedVisibility(
                  visible = visible && activePopover != OverlayPopover.NONE,
                  enter =
                    fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
                      slideInVertically(
                        initialOffsetY = { (it * 0.85f).roundToInt() },
                        animationSpec =
                          spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 400f,
                            visibilityThreshold = IntOffset.VisibilityThreshold,
                          ),
                      ),
                  exit =
                    fadeOut(tween(160, easing = POPUP_EXIT_EASING)) +
                      slideOutVertically(
                        targetOffsetY = { (it * 0.85f).roundToInt() },
                        animationSpec = tween(190, easing = POPUP_EXIT_EASING),
                      ),
                ) {
                  AnimatedContent(
                    targetState = effectivePopover,
                    transitionSpec = {
                      (fadeIn(tween(100, easing = FastOutSlowInEasing)) togetherWith
                          fadeOut(tween(75, easing = FastOutSlowInEasing)))
                        .using(SizeTransform(clip = false) { _, _ -> snap() })
                    },
                    label = "popoverSwitch",
                  ) { target ->
                    when (target) {
                      OverlayPopover.BRUSH_SETTINGS ->
                        FloatingBrushSettingsMenu(
                          thicknessPx = uiState.brushThicknessPx,
                          selectedColor = uiState.selectedColor,
                          paletteColors = uiState.paletteColors,
                          transparency = uiState.overlayTransparency,
                          enableEdgeFadeout = true,
                          onThicknessChange = { px -> repository.setOverlayBrushThickness(px) },
                          onSelectColor = { color -> repository.selectColor(color) },
                          onDismiss = { closePopover() },
                        )
                      OverlayPopover.HIGHLIGHT_SETTINGS ->
                        FloatingHighlightSettingsMenu(
                          thicknessPx = uiState.highlightThicknessPx,
                          opacityAlpha = uiState.highlightOpacityAlpha,
                          selectedColor = uiState.selectedHighlightColor,
                          paletteColors = uiState.highlightPaletteColors,
                          transparency = uiState.overlayTransparency,
                          enableEdgeFadeout = true,
                          onThicknessChange = { px -> repository.setOverlayHighlightThickness(px) },
                          onSelectColor = { color -> repository.selectHighlightColor(color) },
                          onDismiss = { closePopover() },
                        )
                      OverlayPopover.CLEAR_CONFIRM ->
                        FloatingClearConfirmMenu(
                          transparency = uiState.overlayTransparency,
                          enableEdgeFadeout = true,
                          onConfirmClear = {
                            repository.clearCanvas()
                            closePopover()
                          },
                          onCancel = { closePopover() },
                        )
                      else -> {}
                    }
                  }
                }
              }
            }
          }
        }
      }
    val wrapper =
      PopoverOutsideTouchContainer(this) { closePopover() }.apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        addView(
          popCompose,
          FrameLayout.LayoutParams(desiredW, desiredH),
        )
      }
    popoverView = wrapper
    windowManager.addView(wrapper, popParams)
  }

  private fun closePopover() {
    if (openPopoverState.value == OverlayPopover.NONE && !popoverVisibleState.value) return
    val wasCentered = openPopoverState.value.isCenteredGesturePopup
    openPopoverState.value = OverlayPopover.NONE
    popoverVisibleState.value = false
    val viewToRemove = popoverView ?: return
    popoverCloseJob?.cancel()
    popoverCloseJob =
      serviceScope.launch {
        delay(if (wasCentered) 260 else 210)
        if (popoverView === viewToRemove && openPopoverState.value == OverlayPopover.NONE) {
          removeViewSafely(viewToRemove)
          popoverView = null
          popoverParams = null
        }
      }
  }

  private fun computePopoverPlacement(): Triple<Int, Int, TransformOrigin> {
    val density = resources.displayMetrics.density
    val (usableW, usableH) = getUsableScreenSize()
    val direction = repository.state.value.overlayDirection
    val pParams = pillParams
    val pX = pParams?.x ?: EDGE_SNAP_MARGIN_PX
    val pY = pParams?.y ?: EDGE_SNAP_MARGIN_PX
    val defaultPillW = if (direction == OverlayDirection.HORIZONTAL) 368f else 54f
    val defaultPillH = if (direction == OverlayDirection.HORIZONTAL) 54f else 410f
    val pillW = pillView?.width?.takeIf { it > 0 } ?: (defaultPillW * density).roundToInt()
    val pillH = pillView?.height?.takeIf { it > 0 } ?: (defaultPillH * density).roundToInt()
    val gapPx = (10f * density).roundToInt()

    val activePopover = openPopoverState.value
    val isClear = activePopover == OverlayPopover.CLEAR_CONFIRM
    val isHighlight = activePopover == OverlayPopover.HIGHLIGHT_SETTINGS
    val popWInt = ((if (isClear) 196f else 220f) * density).roundToInt()
    val popHInt =
      (when {
          isClear -> 104f
          isHighlight -> 152f
          else -> 198f
        } * density)
        .roundToInt()

    return if (direction == OverlayDirection.HORIZONTAL) {
      val openAbove = (pY + pillH / 2) > (usableH / 2)
      val rawY = if (openAbove) pY - popHInt - gapPx else pY + pillH + gapPx
      val maxY = (usableH - popHInt - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
      val y = rawY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)

      val rawX = pX + (pillW - popWInt) / 2
      val maxX = (usableW - popWInt - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
      val x = rawX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
      Triple(x, y, TransformOrigin(0.5f, if (openAbove) 1f else 0f))
    } else {
      val openOnLeft = (pX + pillW / 2) > (usableW / 2)
      val rawX = if (openOnLeft) pX - popWInt - gapPx else pX + pillW + gapPx
      val maxX = (usableW - popWInt - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
      val x = rawX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)

      val fallbackAnchorY =
        when (activePopover) {
          OverlayPopover.CLEAR_CONFIRM -> (120f * density).roundToInt()
          OverlayPopover.HIGHLIGHT_SETTINGS -> (74f * density).roundToInt()
          else -> (28f * density).roundToInt()
        }
      val measuredAnchorY =
        when (activePopover) {
          OverlayPopover.CLEAR_CONFIRM -> eraserTopOffsetInPillPx
          OverlayPopover.HIGHLIGHT_SETTINGS -> highlightTopOffsetInPillPx
          else -> brushTopOffsetInPillPx
        }
      val rawY = pY + (measuredAnchorY ?: fallbackAnchorY)
      val maxY = (usableH - popHInt - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
      val y = rawY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
      Triple(x, y, TransformOrigin(if (openOnLeft) 1f else 0f, 0.08f))
    }
  }

  private fun repositionPopover() {
    if (openPopoverState.value.isCenteredGesturePopup) return
    val popView = popoverView ?: return
    val popParams = popoverParams ?: return
    if (!popView.isAttachedToWindow) return
    val (x, y, origin) = computePopoverPlacement()
    popoverOriginState.value = origin
    popParams.x = x
    popParams.y = y
    runCatching { windowManager.updateViewLayout(popView, popParams) }
  }

  private fun updateCanvasTouchability(interactable: Boolean) {
    val container = canvasContainer ?: return
    val params = canvasParams ?: return
    val hasNotTouchable = (params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
    if (interactable == hasNotTouchable) return

    params.flags =
      if (interactable) {
        params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
      } else {
        params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
      }
    if (container.isAttachedToWindow) {
      runCatching { windowManager.updateViewLayout(container, params) }
    }
  }

  private fun movePillBy(dx: Float, dy: Float) {
    val pView = pillView ?: return
    val params = pillParams ?: return
    if (pillBubbleCollapsedState.value) {
      bubbleDraggedSinceCollapse = true
    }
    val (usableW, usableH) = getUsableScreenSize()
    val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
    val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
    val w = (params.width.takeIf { it > 0 } ?: pView.width).coerceAtLeast(100)
    val h = (params.height.takeIf { it > 0 } ?: pView.height).coerceAtLeast(100)
    val maxX =
      if (w >= maxUsableW) EDGE_SNAP_MARGIN_PX else (usableW - w).coerceAtLeast(0)
    val minX = if (w >= maxUsableW) EDGE_SNAP_MARGIN_PX else 0
    val maxY =
      if (h >= maxUsableH) EDGE_SNAP_MARGIN_PX else (usableH - h).coerceAtLeast(0)
    val minY = if (h >= maxUsableH) EDGE_SNAP_MARGIN_PX else 0
    params.x = (params.x + dx.roundToInt()).coerceIn(minX, maxX)
    params.y = (params.y + dy.roundToInt()).coerceIn(minY, maxY)
    if (pView.isAttachedToWindow) {
      runCatching { windowManager.updateViewLayout(pView, params) }
    }
    repositionPopover()
  }

  private fun snapPillToNearestEdge(
    direction: OverlayDirection,
    resetToDefaultEdge: Boolean = false,
  ) {
    val pView = pillView ?: return
    val params = pillParams ?: return
    val density = resources.displayMetrics.density
    val (usableW, usableH) = getUsableScreenSize()
    val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
    val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)

    val w =
      (desiredPillContentSize.width.takeIf { it > 0 }
          ?: pView.width.takeIf { it > 0 }
          ?: ((if (direction == OverlayDirection.HORIZONTAL) 368f else 54f) * density)
            .roundToInt())
        .coerceAtMost(maxUsableW)
    val h =
      (desiredPillContentSize.height.takeIf { it > 0 }
          ?: pView.height.takeIf { it > 0 }
          ?: ((if (direction == OverlayDirection.HORIZONTAL) 54f else 410f) * density)
            .roundToInt())
        .coerceAtMost(maxUsableH)

    val snap =
      computeEdgeSnapTarget(
        startX = params.x,
        startY = params.y,
        w = w,
        h = h,
        usableW = usableW,
        usableH = usableH,
        direction = direction,
        previousAnchoredRight = anchoredRight,
        resetToDefaultEdge = resetToDefaultEdge,
      )
    val startX = params.x
    val startY = params.y
    val targetX = snap.x
    val targetY = snap.y
    anchoredRight = snap.anchoredRight
    val maxX = (usableW - w - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    val maxY = (usableH - h - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    val rangeX = (maxX - EDGE_SNAP_MARGIN_PX).coerceAtLeast(1)
    val rangeY = (maxY - EDGE_SNAP_MARGIN_PX).coerceAtLeast(1)
    val placement =
      OverlaySessionPlacement(
        xFraction = ((targetX - EDGE_SNAP_MARGIN_PX).toFloat() / rangeX).coerceIn(0f, 1f),
        yFraction = ((targetY - EDGE_SNAP_MARGIN_PX).toFloat() / rangeY).coerceIn(0f, 1f),
        anchoredRight = snap.anchoredRight,
        anchoredBottom =
          direction == OverlayDirection.HORIZONTAL && targetY + h / 2 > usableH / 2,
      )
    if (pillBubbleCollapsedState.value) {
      sessionPositionMemory.putBubble(
        isLandscape = usableW > usableH,
        direction = direction,
        placement = placement,
      )
    } else {
      sessionPositionMemory.put(
        isLandscape = usableW > usableH,
        direction = direction,
        placement = placement,
      )
    }

    if (startX == targetX && startY == targetY) return

    edgeSnapAnimator?.cancel()
    edgeSnapAnimator =
      ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 280L
        interpolator = BUTTERY_EASE_OUT
        var wasCanceled = false
        addUpdateListener { animator ->
          val fraction = animator.animatedFraction
          params.x = (startX + (targetX - startX) * fraction).roundToInt()
          params.y = (startY + (targetY - startY) * fraction).roundToInt()
          if (pView.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(pView, params) }
          }
          repositionPopover()
        }
        addListener(
          object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
              wasCanceled = true
            }

            override fun onAnimationEnd(animation: Animator) {
              edgeSnapAnimator = null
              if (!wasCanceled && pendingPillBoundsSync) {
                pendingPillBoundsSync = false
                syncPillWindowBounds()
              }
            }
          }
        )
        start()
      }
  }

  private fun handleOverlayGestureAction(gesture: MultiTouchAsyncGesture) {
    val action = gesture.action
    if (action == GestureAction.NONE) return
    triggerGestureHaptic(gesture.kind, action)
    repository.cancelActiveStroke()
    repository.executeGestureAction(
      action = action,
      feedbackPoints = gesture.fingerPositions,
      feedbackKind = gesture.kind,
      feedbackTapCount = gesture.tapCount,
      feedbackSwipeDeltaY = gesture.swipeDeltaY,
      feedbackSwipeDeltaX = gesture.swipeDeltaX,
      onToggleOverlayCollapse = {
        val next = !pillCollapsedState.value
        pillCollapsedState.value = next
        next
      },
      onCloseOverlay = { stopOverlayGracefully(fromGesture = true) },
      onOpenGesturePopup = { popupAction ->
        lifecycleOwner?.let { owner -> openGestureActionPopup(owner, popupAction) }
      },
    )
    updateCanvasTouchability(interactable = repository.state.value.isScreenInteractable)
    if (action == GestureAction.TOGGLE_TOUCH_MODE) {
      closePopover()
    }
  }

  private fun triggerGestureHaptic(kind: GestureFeedbackKind, action: GestureAction) {
    val feedbackConstant =
      when {
        kind == GestureFeedbackKind.HOLD_CHORD -> HapticFeedbackConstants.LONG_PRESS
        action == GestureAction.TOGGLE_OVERLAY_COLLAPSE ->
          AppHaptics.expandCollapseConstant(expanded = pillCollapsedState.value)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
          (action == GestureAction.CLEAR_CANVAS || action == GestureAction.CLOSE_OVERLAY) ->
          HapticFeedbackConstants.REJECT
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
          (action == GestureAction.UNDO ||
            action == GestureAction.REDO ||
            action == GestureAction.TOGGLE_TOUCH_MODE) ->
          HapticFeedbackConstants.CONFIRM
        else -> HapticFeedbackConstants.CONTEXT_CLICK
      }
    lastGestureHapticConstantForTesting = feedbackConstant
    gestureHapticCountForTesting++
    val handledByView = canvasContainer?.performHapticFeedback(feedbackConstant) == true
    if (!handledByView) {
      vibratorFallbackCountForTesting++
      performVibratorFallback(kind, action)
    }
  }

  private fun performVibratorFallback(kind: GestureFeedbackKind, action: GestureAction) {
    runCatching {
      @Suppress("DEPRECATION")
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
          getSystemService(Vibrator::class.java)
        }
      if (vibrator == null || !vibrator.hasVibrator()) return
      vibrateWithFallback(vibrator, kind, action)
    }
  }

  private fun getOverlayStatusBarTopInsetPx(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insetTop =
        runCatching {
          windowManager.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
            .top
        }.getOrDefault(0)
      if (insetTop > 0) return insetTop
    }
    val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
  }

  private fun startOverlayMathObserver(owner: OverlayLifecycleOwner) {
    overlayMathJob?.cancel()
    overlayMathJob =
      serviceScope.launch {
        launch {
          repository.mathLiveStrokeIdsEvent.collect { event ->
            val liveIds = event?.second ?: return@collect
            val activeBrush = overlayMathSuggestionState.value?.brushResult ?: return@collect
            if (activeBrush.sourceStrokeIds.isNotEmpty() && !activeBrush.sourceStrokeIds.all { it in liveIds }) {
              hideOverlayMathPopup()
            }
          }
        }
        repository.state
          .map { it.mathFunctionsDetectionEnabled }
          .distinctUntilChanged()
          .collectLatest { enabled ->
            if (!enabled) {
              hideOverlayMathPopup()
              return@collectLatest
            }
            val engine =
              overlayMathEngine
                ?: MlKitHandwritingEngine(applicationContext, HandwritingLanguage.ENGLISH).also {
                  overlayMathEngine = it
                }
            repository.brushMathCandidate.collectLatest { active ->
              if (active == null) return@collectLatest
              val (token, strokes) = active
              try {
                val downloadedNow = HandwritingModelStatusStore.downloaded.value
                val englishReadyResult: Result<Boolean> =
                  if (HandwritingModelStatusStore.hasChecked.value) {
                    Result.success(HandwritingLanguage.ENGLISH in downloadedNow)
                  } else {
                    suspendCancellableCoroutine { cont ->
                      HandwritingModelDownloadController.checkAllModelStatuses(applicationContext) {
                        result ->
                        val mapped =
                          result
                            .onSuccess { statusMap ->
                              HandwritingModelStatusStore.updateFromStatusMap(statusMap)
                            }
                            .map { it[HandwritingLanguage.ENGLISH] == true }
                        if (cont.isActive) cont.resumeWith(Result.success(mapped))
                      }
                    }
                  }
                val englishReady = englishReadyResult.getOrNull() ?: return@collectLatest
                if (!englishReady) {
                  repository.showHudMessage(
                    getString(R.string.math_english_model_required_toast)
                  )
                  return@collectLatest
                }
                val analyzed =
                  withContext(Dispatchers.Default) {
                    FreeCanvasMath2DAnalyzer.analyze2DExpression(
                      strokes,
                      engine,
                      preferredNearStrokeId = strokes.lastOrNull()?.strokeId,
                    )
                  }
                if (analyzed != null && !isStopping) {
                  showOverlayMathPopup(
                    owner = owner,
                    suggestion =
                      MathSuggestionState(
                        id = nextOverlayMathSuggestionId++,
                        evaluation = analyzed.evaluation,
                        brushResult = analyzed,
                      ),
                  )
                }
              } finally {
                repository.consumeBrushMathCandidate(token)
              }
            }
          }
      }
  }

  private fun computeOverlayMathPopupWindowWidthPx(usableWidthPx: Int): Int {
    val density = resources.displayMetrics.density
    val safeScreenW = usableWidthPx.coerceAtLeast(1)
    val sidePadPx = (MATH_RESULT_POPUP_SIDE_PADDING_DP * 2f * density).roundToInt()
    val maxPopupPx = (MATH_RESULT_POPUP_MAX_WIDTH_DP * density).roundToInt()
    val contentW = (safeScreenW - sidePadPx).coerceAtLeast(1).coerceAtMost(maxPopupPx)
    return (contentW + sidePadPx).coerceAtMost(safeScreenW)
  }

  private fun updateOverlayMathPopupWindowWidth(usableWidthPx: Int) {
    val view = mathPopupView ?: return
    val params = mathPopupWindowParams ?: return
    val nextWidth = computeOverlayMathPopupWindowWidthPx(usableWidthPx)
    if (params.width != nextWidth) {
      params.width = nextWidth
      runCatching { windowManager.updateViewLayout(view, params) }
    }
  }

  private fun showOverlayMathPopup(owner: OverlayLifecycleOwner, suggestion: MathSuggestionState) {
    mathPopupRemoveJob?.cancel()
    mathPopupRemoveJob = null
    if (mathPopupView != null) {
      updateOverlayMathPopupWindowWidth(usableScreenSizeState.value.first)
      overlayMathSuggestionState.value = suggestion
      return
    }
    // Mount with null first so AnimatedVisibility runs its smooth enter transition after attach.
    overlayMathSuggestionState.value = null
    val topMarginPx =
      getOverlayStatusBarTopInsetPx() + (12f * resources.displayMetrics.density).roundToInt()
    val mParams =
      WindowManager.LayoutParams(
          computeOverlayMathPopupWindowWidthPx(usableScreenSizeState.value.first),
          WindowManager.LayoutParams.WRAP_CONTENT,
          overlayWindowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
          y = topMarginPx
        }
    val popupCompose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
          val appLanguage by
            remember(repository) {
              repository.state.map { it.appLanguage }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = repository.state.value.appLanguage)
          val overlayTransparency by
            remember(repository) {
              repository.state.map { it.overlayTransparency }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = repository.state.value.overlayTransparency)
          val activeSuggestion by overlayMathSuggestionState
          ScreenCanvasTheme(appLanguage = appLanguage) {
            Box(
              contentAlignment = Alignment.TopCenter,
              modifier = Modifier.fillMaxWidth().padding(horizontal = MATH_RESULT_POPUP_SIDE_PADDING_DP.dp, vertical = 4.dp),
            ) {
              FreeCanvasMathResultPopup(
                suggestion = activeSuggestion,
                onAccept = { accepted ->
                  val brushRes = accepted.brushResult
                  if (brushRes != null && repository.insertMathResultStrokes(brushRes)) {
                    repository.showHudMessage(getString(R.string.math_result_inserted_toast))
                  }
                  hideOverlayMathPopup()
                },
                onDismiss = { hideOverlayMathPopup() },
                overlayTransparency = overlayTransparency,
                backdrop = null,
                disableBlur = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    mathPopupView = popupCompose
    mathPopupWindowParams = mParams
    val added = runCatching { windowManager.addView(popupCompose, mParams) }.isSuccess
    if (!added) {
      mathPopupView = null
      mathPopupWindowParams = null
      return
    }
    popupCompose.post {
      if (mathPopupView === popupCompose && !isStopping) {
        overlayMathSuggestionState.value = suggestion
      }
    }
  }

  private fun hideOverlayMathPopup(immediate: Boolean = false) {
    overlayMathSuggestionState.value = null
    mathPopupRemoveJob?.cancel()
    mathPopupRemoveJob = null
    val view = mathPopupView ?: return
    if (immediate) {
      mathPopupView = null
      mathPopupWindowParams = null
      removeViewSafely(view)
      return
    }
    mathPopupRemoveJob =
      serviceScope.launch {
        delay(MATH_RESULT_POPUP_EXIT_ANIM_MS.toLong() + 40L)
        if (mathPopupView === view && overlayMathSuggestionState.value == null) {
          mathPopupView = null
          mathPopupWindowParams = null
          removeViewSafely(view)
        }
      }
  }

  private fun stopOverlayGracefully(fromGesture: Boolean = false) {
    if (isStopping) return
    isStopping = true
    edgeSnapAnimator?.cancel()
    popoverCloseJob?.cancel()
    overlayMathJob?.cancel()
    overlayMathJob = null
    hideOverlayMathPopup(immediate = true)
    openPopoverState.value = OverlayPopover.NONE
    popoverVisibleState.value = false
    pillVisibleState.value = false
    if (fromGesture) {
      repository.clearCanvas()
      serviceScope.launch {
        delay(380)
        repository.resetOverlaySession()
        launch(Dispatchers.Default) {
          ScreenCanvasTileService.requestTileSync(applicationContext)
        }
        stopSelf()
      }
    } else {
      repository.resetOverlaySession()
      serviceScope.launch(Dispatchers.Default) {
        ScreenCanvasTileService.requestTileSync(applicationContext)
      }
      serviceScope.launch {
        delay(185)
        stopSelf()
      }
    }
  }

  private fun removeViewSafely(view: View?) {
    if (view == null) return
    if (view.isAttachedToWindow) {
      runCatching { windowManager.removeViewImmediate(view) }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    edgeSnapAnimator?.cancel()
    overlayMathJob?.cancel()
    overlayMathJob = null
    hideOverlayMathPopup(immediate = true)
    overlayMathEngine?.close()
    overlayMathEngine = null
    sessionPositionMemory.clear()
    repository.resetOverlaySession()
    val appCtx = applicationContext
    CoroutineScope(Dispatchers.Default).launch {
      ScreenCanvasTileService.requestTileSync(appCtx)
    }
    serviceScope.cancel()
    mathPopupRemoveJob?.cancel()
    mathPopupRemoveJob = null
    removeViewSafely(mathPopupView)
    removeViewSafely(popoverView)
    removeViewSafely(pillView)
    removeViewSafely(canvasContainer)
    mathPopupView = null
    mathPopupWindowParams = null
    popoverView = null
    pillView = null
    canvasContainer = null
    lifecycleOwner?.destroy()
    lifecycleOwner = null
  }

  companion object {
    const val ACTION_STOP = "com.sc.overlay.ACTION_STOP"

    fun start(context: Context) {
      context.startService(Intent(context, OverlayDrawingService::class.java))
    }

    fun stop(context: Context) {
      val appCtx = context.applicationContext
      val intent = Intent(appCtx, OverlayDrawingService::class.java).apply { action = ACTION_STOP }
      val sent = runCatching { appCtx.startService(intent) }.isSuccess
      if (!sent) {
        runCatching { appCtx.stopService(Intent(appCtx, OverlayDrawingService::class.java)) }
        DrawingRepository.getInstance(appCtx).resetOverlaySession()
        ScreenCanvasTileService.requestTileSync(appCtx)
      }
    }
  }
}

private class PopoverOutsideTouchContainer(
  context: Context,
  private val onOutsideTouch: () -> Unit,
) : FrameLayout(context) {
  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
      onOutsideTouch()
      return false
    }
    return super.dispatchTouchEvent(ev)
  }
}

private data class PillLayoutConfigKey(
  val direction: OverlayDirection,
  val size: OverlaySize,
  val horizontalLeftToRight: Boolean,
  val transparency: OverlayTransparency,
)
