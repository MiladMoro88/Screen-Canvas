package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.drawing.CanvasHighlightPalette
import com.example.drawing.CanvasPalette
import com.example.drawing.DrawingRepository
import com.example.drawing.DrawingTool
import com.example.drawing.DrawingUiState
import com.example.drawing.GestureAction
import com.example.drawing.GestureFeedbackEvent
import com.example.drawing.GestureFeedbackKind
import com.example.drawing.OverlayDirection
import com.example.drawing.OverlaySize
import com.example.drawing.OverlayTransparency
import com.example.freecanvas.FreeCanvasTextPalette
import com.example.ui.components.AppHaptics
import com.example.ui.components.BackdropCaptureState
import com.example.ui.components.DrawingStrokesCanvas
import com.example.ui.components.PopupDragHandleBar
import com.example.ui.components.applySwipeDownDismiss
import com.example.ui.components.rememberSwipeDownDismissState
import com.example.ui.components.swipeDownDismissHandle
import com.example.ui.components.GestureConfiguratorModal
import com.example.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.example.ui.components.SingleLineAutoSizeText
import com.example.ui.components.liveBackdropBlur
import com.example.ui.components.rememberSliderHaptics
import com.example.ui.components.rememberSliderTouchMotion
import com.example.ui.components.rememberTactileMotion
import com.example.ui.components.tactileScale
import com.example.ui.theme.ScreenCanvasTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val ANIM_MS = 180
internal const val SHAPE_CORRECTION_HOLD_MS = 750L
private const val EDGE_SNAP_MARGIN_PX = 8
private const val SCROLLBAR_IDLE_HIDE_MS = 2200L
private val BUTTERY_EASE_OUT = PathInterpolator(0.22f, 1f, 0.36f, 1f)
private val OVERLAY_COLLAPSE_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val POPUP_ENTER_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val POPUP_EXIT_EASING = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

internal fun shouldHorizontalOverlayStartCollapsed(
  direction: OverlayDirection,
  isPortrait: Boolean,
): Boolean = direction == OverlayDirection.HORIZONTAL && isPortrait

internal fun computePillOpenTranslation(
  direction: OverlayDirection,
  anchoredRight: Boolean,
  remainingFraction: Float,
  widthPx: Float,
  heightPx: Float,
): Offset {
  val f = remainingFraction.coerceIn(0f, 1f)
  if (f == 0f) return Offset.Zero
  return when (direction) {
    OverlayDirection.VERTICAL ->
      Offset(x = if (anchoredRight) widthPx * f else -widthPx * f, y = 0f)
    OverlayDirection.HORIZONTAL ->
      Offset(x = 0f, y = -heightPx * f)
  }
}

internal data class PillWindowBounds(
  val widthParam: Int,
  val heightParam: Int,
  val x: Int,
  val y: Int,
)

internal fun computePillWindowBounds(
  desiredW: Int,
  desiredH: Int,
  usableW: Int,
  usableH: Int,
  currentX: Int,
  currentY: Int,
  direction: OverlayDirection,
  anchoredRight: Boolean,
  initialPlacement: Boolean,
): PillWindowBounds {
  val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val effectiveW = desiredW.coerceAtMost(maxUsableW)
  val effectiveH = desiredH.coerceAtMost(maxUsableH)
  val overflowsW = desiredW >= maxUsableW
  val overflowsH = desiredH >= maxUsableH
  val widthParam = effectiveW
  val heightParam = effectiveH
  val maxX = (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
  val maxY = (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)

  val nextX =
    when {
      overflowsW -> EDGE_SNAP_MARGIN_PX
      initialPlacement -> maxX
      direction == OverlayDirection.VERTICAL -> if (anchoredRight) maxX else EDGE_SNAP_MARGIN_PX
      else -> if (anchoredRight) maxX else currentX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
    }

  val nextY =
    when {
      overflowsH -> EDGE_SNAP_MARGIN_PX
      initialPlacement ->
        if (direction == OverlayDirection.HORIZONTAL) EDGE_SNAP_MARGIN_PX
        else ((usableH - effectiveH) / 2).coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
      direction == OverlayDirection.HORIZONTAL -> {
        val centerY = currentY + effectiveH / 2
        if (centerY > usableH / 2) maxY else EDGE_SNAP_MARGIN_PX
      }
      else -> currentY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
    }

  return PillWindowBounds(
    widthParam = widthParam,
    heightParam = heightParam,
    x = nextX,
    y = nextY,
  )
}

internal data class EdgeSnapTarget(
  val x: Int,
  val y: Int,
  val anchoredRight: Boolean,
)

internal fun computeEdgeSnapTarget(
  startX: Int,
  startY: Int,
  w: Int,
  h: Int,
  usableW: Int,
  usableH: Int,
  direction: OverlayDirection,
  previousAnchoredRight: Boolean,
  resetToDefaultEdge: Boolean,
): EdgeSnapTarget {
  val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val effectiveW = w.coerceAtMost(maxUsableW)
  val effectiveH = h.coerceAtMost(maxUsableH)
  val overflowsW = effectiveW >= maxUsableW
  val overflowsH = effectiveH >= maxUsableH

  val targetX: Int
  val targetY: Int
  if (direction == OverlayDirection.HORIZONTAL) {
    val maxX = (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    targetX =
      when {
        overflowsW -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> maxX
        else -> startX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
      }
    targetY =
      when {
        overflowsH -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> EDGE_SNAP_MARGIN_PX
        else -> {
          val centerY = startY + effectiveH / 2
          if (centerY < usableH / 2) {
            EDGE_SNAP_MARGIN_PX
          } else {
            (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
          }
        }
      }
  } else {
    val maxY = (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    targetX =
      when {
        overflowsW -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge ->
          (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
        else -> {
          val centerX = startX + effectiveW / 2
          if (centerX < usableW / 2) {
            EDGE_SNAP_MARGIN_PX
          } else {
            (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
          }
        }
      }
    targetY =
      when {
        overflowsH -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> ((usableH - effectiveH) / 2).coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
        else -> startY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
      }
  }

  val nextAnchoredRight =
    if (overflowsW) {
      previousAnchoredRight
    } else {
      resetToDefaultEdge || (targetX + effectiveW / 2) > (usableW / 2)
    }

  return EdgeSnapTarget(
    x = targetX,
    y = targetY,
    anchoredRight = nextAnchoredRight,
  )
}

internal enum class OverlayPopover {
  NONE,
  BRUSH_SETTINGS,
  HIGHLIGHT_SETTINGS,
  TEXT_SETTINGS,
  CLEAR_CONFIRM,
  GESTURE_OVERLAY_SIZE_PICKER,
  GESTURE_OVERLAY_TRANSPARENCY_PICKER,
  GESTURE_BRUSH_SIZE_SLIDER,
  GESTURE_BRUSH_COLOR_PICKER,
  GESTURE_HIGHLIGHT_SIZE_SLIDER,
  GESTURE_HIGHLIGHT_OPACITY_SLIDER,
  GESTURE_HIGHLIGHT_COLOR_PICKER,
  GESTURE_ERASER_SIZE_SLIDER,
  GESTURE_SETTINGS,
  ;

  val isCenteredGesturePopup: Boolean
    get() =
      when (this) {
        NONE,
        BRUSH_SETTINGS,
        HIGHLIGHT_SETTINGS,
        TEXT_SETTINGS,
        CLEAR_CONFIRM -> false
        GESTURE_OVERLAY_SIZE_PICKER,
        GESTURE_OVERLAY_TRANSPARENCY_PICKER,
        GESTURE_BRUSH_SIZE_SLIDER,
        GESTURE_BRUSH_COLOR_PICKER,
        GESTURE_HIGHLIGHT_SIZE_SLIDER,
        GESTURE_HIGHLIGHT_OPACITY_SLIDER,
        GESTURE_HIGHLIGHT_COLOR_PICKER,
        GESTURE_ERASER_SIZE_SLIDER,
        GESTURE_SETTINGS -> true
      }
}

internal enum class ClickAnimStyle {
  TILT_WIGGLE,
  KICK_CCW,
  KICK_CW,
  PULSE_POP,
  POP_TEXT,
}

internal data class OverlaySizeSpec(
  val buttonSize: Dp,
  val toolIconSize: Dp,
  val historyIconSize: Dp,
  val compactBtnSize: Dp,
  val chevronIconSize: Dp,
  val closeIconSize: Dp,
  val handleMajor: Dp,
  val handleMinor: Dp,
  val handleIconSize: Dp,
  val cornerRadius: Dp,
  val padMajor: Dp,
  val padMinor: Dp,
  val spacing: Dp,
  val dividerLength: Dp,
)

internal fun overlaySizeSpec(size: OverlaySize): OverlaySizeSpec =
  when (size) {
    OverlaySize.SMALL ->
      OverlaySizeSpec(
        buttonSize = 36.dp,
        toolIconSize = 18.dp,
        historyIconSize = 17.dp,
        compactBtnSize = 28.dp,
        chevronIconSize = 18.dp,
        closeIconSize = 16.dp,
        handleMajor = 34.dp,
        handleMinor = 18.dp,
        handleIconSize = 16.dp,
        cornerRadius = 24.dp,
        padMajor = 5.dp,
        padMinor = 4.dp,
        spacing = 4.dp,
        dividerLength = 22.dp,
      )
    OverlaySize.MEDIUM ->
      OverlaySizeSpec(
        buttonSize = 41.dp,
        toolIconSize = 20.dp,
        historyIconSize = 19.dp,
        compactBtnSize = 32.dp,
        chevronIconSize = 19.dp,
        closeIconSize = 17.dp,
        handleMajor = 39.dp,
        handleMinor = 21.dp,
        handleIconSize = 17.dp,
        cornerRadius = 28.dp,
        padMajor = 6.dp,
        padMinor = 5.dp,
        spacing = 4.5.dp,
        dividerLength = 24.dp,
      )
    OverlaySize.BIG ->
      OverlaySizeSpec(
        buttonSize = 46.dp,
        toolIconSize = 21.dp,
        historyIconSize = 20.dp,
        compactBtnSize = 36.dp,
        chevronIconSize = 20.dp,
        closeIconSize = 18.dp,
        handleMajor = 44.dp,
        handleMinor = 24.dp,
        handleIconSize = 18.dp,
        cornerRadius = 32.dp,
        padMajor = 7.dp,
        padMinor = 6.dp,
        spacing = 5.dp,
        dividerLength = 26.dp,
      )
  }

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
  private var initializedPillPlacement = false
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
    val newSize = getUsableScreenSize()
    usableScreenSizeState.value = newSize
    val newPortrait = isScreenPortrait(newConfig)
    val portraitChanged = newPortrait != isPortraitState.value
    isPortraitState.value = newPortrait

    val direction = repository.state.value.overlayDirection
    if (portraitChanged && direction == OverlayDirection.HORIZONTAL) {
      pillCollapsedState.value = newPortrait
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
          ScreenCanvasTheme {
            val uiState by repository.state.collectAsStateWithLifecycle()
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
          // Place at safe top-start during the hidden initial measurement pass so WindowManager
          // never clips WRAP_CONTENT width against a right-edge offset; syncPillWindowBounds()
          // immediately snaps to exact top-right/right-edge bounds before revealing.
          x = EDGE_SNAP_MARGIN_PX
          y = EDGE_SNAP_MARGIN_PX
        }
    pillParams = pParams
    pillVisibleState.value = true
    pillReadyToRevealState.value = false
    pillCollapsedState.value =
      shouldHorizontalOverlayStartCollapsed(initialDirection, initialPortrait)
    pillDraggingState.value = false
    desiredPillContentSize = IntSize.Zero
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
          ScreenCanvasTheme {
            val uiState by repository.state.collectAsStateWithLifecycle()
            val visible by pillVisibleState
            val readyToReveal by pillReadyToRevealState
            val isCollapsed by pillCollapsedState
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
            Box(
              contentAlignment =
                if (isRightAligned) Alignment.TopEnd else Alignment.TopStart,
              modifier =
                Modifier.clipToBounds().graphicsLayer {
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
                  isDragging = isDragging,
                  maxAllowedWidth = maxAllowedWidthDp,
                  maxAllowedHeight = maxAllowedHeightDp,
                  onBrushTopYChanged = { topPx -> brushTopOffsetInPillPx = topPx },
                  onHighlightTopYChanged = { topPx -> highlightTopOffsetInPillPx = topPx },
                  onEraserTopYChanged = { topPx -> eraserTopOffsetInPillPx = topPx },
                  onDesiredContentSizeChanged = { contentSize ->
                    if (contentSize.width > 0 && contentSize.height > 0 && contentSize != desiredPillContentSize) {
                      desiredPillContentSize = contentSize
                      if (!initializedPillPlacement) {
                        syncPillWindowBounds()
                      } else {
                        this@apply.post { syncPillWindowBounds() }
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
                    repository.toggleTouchMode()
                    closePopover()
                  },
                  onToggleCollapse = { pillCollapsedState.value = !isCollapsed },
                  onDragStart = {
                    edgeSnapAnimator?.cancel()
                    pillDraggingState.value = true
                  },
                  onDragByRaw = { dx, dy -> movePillBy(dx, dy) },
                  onDragEnd = {
                    pillDraggingState.value = false
                    snapPillToNearestEdge(repository.state.value.overlayDirection)
                  },
                  onCloseOverlay = { stopOverlayGracefully() },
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
              pillCollapsedState.value =
                shouldHorizontalOverlayStartCollapsed(key.direction, isPortraitState.value)
              val prevH =
                desiredPillContentSize.height.takeIf { it > 0 }
                  ?: pParams.height.takeIf { it > 0 }
                  ?: pView.height
              if (
                previousDirection == OverlayDirection.VERTICAL &&
                  key.direction == OverlayDirection.HORIZONTAL &&
                  prevH > 0
              ) {
                val (usableW, usableH) = getUsableScreenSize()
                usableScreenSizeState.value = usableW to usableH
                pParams.y =
                  if (pParams.y + prevH / 2 > usableH / 2) {
                    (usableH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
                  } else {
                    EDGE_SNAP_MARGIN_PX
                  }
              }
              desiredPillContentSize = IntSize.Zero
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

    if (!initializedPillPlacement) {
      initializedPillPlacement = true
      anchoredRight = true
      val bounds =
        computePillWindowBounds(
          desiredW = desiredW,
          desiredH = desiredH,
          usableW = curUsableW,
          usableH = curUsableH,
          currentX = pParams.x,
          currentY = pParams.y,
          direction = repository.state.value.overlayDirection,
          anchoredRight = true,
          initialPlacement = true,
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

    if (pillDraggingState.value || edgeSnapAnimator?.isRunning == true) return

    val bounds =
      computePillWindowBounds(
        desiredW = desiredW,
        desiredH = desiredH,
        usableW = curUsableW,
        usableH = curUsableH,
        currentX = pParams.x,
        currentY = pParams.y,
        direction = repository.state.value.overlayDirection,
        anchoredRight = anchoredRight,
        initialPlacement = false,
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
          ScreenCanvasTheme {
            val uiState by repository.state.collectAsStateWithLifecycle()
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
                        onThicknessChange = { px -> repository.setOverlayHighlightThickness(px) },
                        onSelectColor = { color -> repository.selectHighlightColor(color) },
                        onDismiss = { closePopover() },
                      )
                    OverlayPopover.CLEAR_CONFIRM ->
                      FloatingClearConfirmMenu(
                        transparency = uiState.overlayTransparency,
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

      // Align top directly next to the triggering icon itself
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

    if (startX == targetX && startY == targetY) return

    edgeSnapAnimator?.cancel()
    edgeSnapAnimator =
      ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 280L
        interpolator = BUTTERY_EASE_OUT
        addUpdateListener { animator ->
          val fraction = animator.animatedFraction
          params.x = (startX + (targetX - startX) * fraction).roundToInt()
          params.y = (startY + (targetY - startY) * fraction).roundToInt()
          if (pView.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(pView, params) }
          }
          repositionPopover()
        }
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

  private fun stopOverlayGracefully(fromGesture: Boolean = false) {
    if (isStopping) return
    isStopping = true
    edgeSnapAnimator?.cancel()
    popoverCloseJob?.cancel()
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
    repository.resetOverlaySession()
    val appCtx = applicationContext
    CoroutineScope(Dispatchers.Default).launch {
      ScreenCanvasTileService.requestTileSync(appCtx)
    }
    serviceScope.cancel()
    removeViewSafely(popoverView)
    removeViewSafely(pillView)
    removeViewSafely(canvasContainer)
    popoverView = null
    pillView = null
    canvasContainer = null
    lifecycleOwner?.destroy()
    lifecycleOwner = null
  }

  companion object {
    const val ACTION_STOP = "com.example.overlay.ACTION_STOP"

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

private class OverlayCanvasContainer(
  context: Context,
  private val repository: DrawingRepository,
  private val onCanvasTouchDown: () -> Unit,
  private val onGestureAction: (MultiTouchAsyncGesture) -> Unit,
) : FrameLayout(context) {

  init {
    isHapticFeedbackEnabled = true
  }

  private val multiTouchTracker =
    MultiTouchGestureTracker(
      pinchThresholdPx = 28f * context.resources.displayMetrics.density,
      onAsyncAction = { gesture ->
        cancelSingleStrokeTracking()
        onGestureAction(gesture)
      },
    )
  private val holdJitterRadiusPx = 10f * context.resources.displayMetrics.density
  private val holdHandler = Handler(Looper.getMainLooper())

  private var trackingSingleStroke = false
  private var shapeCorrectedThisStroke = false
  private var holdAnchorPoint: Offset? = null

  private val holdRefineRunnable = Runnable {
    if (
      trackingSingleStroke &&
        !shapeCorrectedThisStroke &&
        !repository.state.value.isScreenInteractable
    ) {
      if (repository.refineActiveStroke()) {
        shapeCorrectedThisStroke = true
      }
    }
  }

  private fun scheduleHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
    holdHandler.postDelayed(holdRefineRunnable, SHAPE_CORRECTION_HOLD_MS)
  }

  private fun cancelHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
  }

  private fun cancelSingleStrokeTracking() {
    cancelHoldCheck()
    trackingSingleStroke = false
    shapeCorrectedThisStroke = false
    holdAnchorPoint = null
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    cancelSingleStrokeTracking()
    multiTouchTracker.reset()
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
      onCanvasTouchDown()
    }

    if (repository.state.value.isScreenInteractable) {
      cancelSingleStrokeTracking()
      multiTouchTracker.reset()
      return false
    }

    val mtResult =
      multiTouchTracker.onMotionEvent(
        ev = ev,
        bindings = repository.state.value.gestureBindings,
        detectPinch = true,
      )
    if (mtResult.action != GestureAction.NONE) {
      cancelSingleStrokeTracking()
      onGestureAction(
        MultiTouchAsyncGesture(
          action = mtResult.action,
          kind = mtResult.kind,
          fingerPositions = mtResult.fingerPositions,
          tapCount = mtResult.tapCount,
          swipeDeltaY = mtResult.swipeDeltaY,
          swipeDeltaX = mtResult.swipeDeltaX,
        )
      )
      return true
    }

    if (ev.pointerCount >= 2 || mtResult.consumedChord) {
      cancelSingleStrokeTracking()
      repository.cancelActiveStroke()
      return true
    }

    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        val startPt = Offset(ev.x, ev.y)
        trackingSingleStroke = true
        shapeCorrectedThisStroke = false
        holdAnchorPoint = startPt
        repository.startStroke(startPt)
        scheduleHoldCheck()
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        if (trackingSingleStroke && !shapeCorrectedThisStroke) {
          val points = ArrayList<Offset>(ev.historySize + 1)
          for (h in 0 until ev.historySize) {
            points.add(Offset(ev.getHistoricalX(h), ev.getHistoricalY(h)))
          }
          val currentPt = Offset(ev.x, ev.y)
          points.add(currentPt)
          repository.appendPoints(points)

          val anchor = holdAnchorPoint
          if (anchor == null || (currentPt - anchor).getDistance() > holdJitterRadiusPx) {
            holdAnchorPoint = currentPt
            scheduleHoldCheck()
          }
        }
        return true
      }
      MotionEvent.ACTION_UP -> {
        cancelHoldCheck()
        holdAnchorPoint = null
        shapeCorrectedThisStroke = false
        if (trackingSingleStroke) {
          trackingSingleStroke = false
          repository.finishStroke()
        }
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        cancelHoldCheck()
        holdAnchorPoint = null
        shapeCorrectedThisStroke = false
        trackingSingleStroke = false
        repository.cancelActiveStroke()
        return true
      }
    }
    return super.dispatchTouchEvent(ev)
  }
}

@Composable
internal fun OverlayCanvasLayer(uiState: DrawingUiState) {
  var showHudBanner by remember { mutableStateOf(false) }
  val sparkleAnim = remember { Animatable(1f) }
  val gestureFeedbackAnim = remember { Animatable(1f) }
  val strokesAlpha by
    animateFloatAsState(
      targetValue = if (uiState.isScreenInteractable) 0.35f else 1f,
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "touchModeStrokesAlpha",
    )

  LaunchedEffect(uiState.gestureHudTimestamp) {
    if (uiState.gestureHudTimestamp > 0L && uiState.gestureHudMessage != null) {
      showHudBanner = true
      delay(1200)
      showHudBanner = false
    }
  }

  LaunchedEffect(uiState.shapeCorrectionSparkle?.id) {
    if (uiState.shapeCorrectionSparkle != null) {
      sparkleAnim.snapTo(0f)
      sparkleAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
    } else {
      sparkleAnim.snapTo(1f)
    }
  }

  LaunchedEffect(uiState.gestureFeedback?.id) {
    if (uiState.gestureFeedback != null) {
      gestureFeedbackAnim.snapTo(0f)
      gestureFeedbackAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
    } else {
      gestureFeedbackAnim.snapTo(1f)
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    DrawingStrokesCanvas(
      strokes = uiState.strokes,
      activeStroke = uiState.activeStroke,
      strokesAlpha = strokesAlpha,
      eraserCursorPosition = uiState.eraserCursorPosition,
      eraserCursorDiameterPx = uiState.currentThicknessPx,
    )

    val activeSparkle = uiState.shapeCorrectionSparkle
    val progress = sparkleAnim.value
    if (activeSparkle != null && progress < 0.99f && !uiState.isScreenInteractable) {
      Canvas(modifier = Modifier.fillMaxSize().testTag("shape_correction_sparkle_canvas")) {
        val anchors = activeSparkle.points
        if (anchors.isNotEmpty()) {
          val maxRadiusPx = 9.dp.toPx()
          val driftPx = 8.dp.toPx()
          val haloStrokePx = 1.4.dp.toPx()
          anchors.forEachIndexed { index, center ->
            val stagger = (index.coerceAtMost(4) * 0.055f)
            val localT = ((progress - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            if (localT > 0f && localT < 1f) {
              val alpha = sin(localT * PI.toFloat()).coerceIn(0f, 1f)
              val starScale =
                if (localT < 0.32f) {
                  0.35f + (localT / 0.32f) * 0.80f
                } else {
                  1.15f - ((localT - 0.32f) / 0.68f) * 0.70f
                }
              val radius = maxRadiusPx * starScale
              val innerR = radius * 0.28f
              val rotationDeg = (index * 22f) + (localT * 36f)

              rotate(degrees = rotationDeg, pivot = center) {
                val starPath =
                  Path().apply {
                    for (k in 0 until 8) {
                      val r = if (k % 2 == 0) radius else innerR
                      val angle = (k * PI.toFloat() / 4f) - (PI.toFloat() / 2f)
                      val x = center.x + cos(angle) * r
                      val y = center.y + sin(angle) * r
                      if (k == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                  }
                drawPath(
                  path = starPath,
                  color = Color.White.copy(alpha = alpha * 0.95f),
                )
                drawPath(
                  path = starPath,
                  color = activeSparkle.accentColor.copy(alpha = alpha * 0.85f),
                  style = Stroke(width = haloStrokePx),
                )
              }

              // Two tiny twinkling glint dots radiating gently from each anchor
              val glintAngleA = (index * 1.1f) + 0.4f
              val glintAngleB = glintAngleA + PI.toFloat() * 0.85f
              val dist = localT * driftPx
              drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = 1.7.dp.toPx() * (1f - localT * 0.4f),
                center =
                  Offset(
                    x = center.x + cos(glintAngleA) * dist,
                    y = center.y + sin(glintAngleA) * dist,
                  ),
              )
              drawCircle(
                color = activeSparkle.accentColor.copy(alpha = alpha * 0.78f),
                radius = 1.4.dp.toPx() * (1f - localT * 0.4f),
                center =
                  Offset(
                    x = center.x + cos(glintAngleB) * (dist * 0.8f),
                    y = center.y + sin(glintAngleB) * (dist * 0.8f),
                  ),
              )
            }
          }
        }
      }
    }

    val activeFeedback = uiState.gestureFeedback
    val feedbackProgress = gestureFeedbackAnim.value
    if (activeFeedback != null && feedbackProgress < 0.99f && activeFeedback.points.isNotEmpty()) {
      val feedbackAccent =
        when (activeFeedback.action) {
          GestureAction.SELECT_BRUSH -> uiState.selectedColor.copy(alpha = 1f)
          GestureAction.SELECT_HIGHLIGHTER -> uiState.selectedHighlightColor.copy(alpha = 1f)
          GestureAction.SELECT_ERASER,
          GestureAction.TOGGLE_STROKE_ERASER -> MaterialTheme.colorScheme.tertiary
          GestureAction.TOGGLE_TOUCH_MODE -> MaterialTheme.colorScheme.secondary
          GestureAction.CLEAR_CANVAS,
          GestureAction.CLOSE_OVERLAY -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.primary
        }
      Canvas(modifier = Modifier.fillMaxSize().testTag("gesture_feedback_canvas")) {
        drawFingerGestureFeedback(
          event = activeFeedback,
          progress = feedbackProgress,
          accentColor = feedbackAccent,
        )
      }
    }

    AnimatedVisibility(
      visible = showHudBanner && uiState.gestureHudMessage != null,
      enter =
        fadeIn(tween(ANIM_MS, easing = FastOutSlowInEasing)) +
          scaleIn(
            initialScale = 0.9f,
            animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
          ) +
          slideInVertically(
            initialOffsetY = { -it / 2 },
            animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
          ),
      exit =
        fadeOut(tween(140, easing = FastOutSlowInEasing)) +
          scaleOut(
            targetScale = 0.9f,
            animationSpec = tween(140, easing = FastOutSlowInEasing),
          ) +
          slideOutVertically(
            targetOffsetY = { -it / 2 },
            animationSpec = tween(140, easing = FastOutSlowInEasing),
          ),
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
    ) {
      val hudAlpha = hudToastContainerAlpha(uiState.overlayTransparency)
      val hudContainerColor by
        animateColorAsState(
          targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = hudAlpha),
          animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
          label = "hudToastContainerColor",
        )
      val hudBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = hudAlpha)
      val hudShadowElevation = hudToastShadowElevation(uiState.overlayTransparency)

      Surface(
        shape = CircleShape,
        color = hudContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = hudShadowElevation,
        border = BorderStroke(1.dp, hudBorderColor),
        modifier = Modifier.testTag("overlay_gesture_hud_toast"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val hudMsg = uiState.gestureHudMessage.orEmpty()
          when {
            hudMsg == "Undo" ->
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg == "Redo" ->
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg == "Canvas Cleared" ->
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Overlay: ") ->
              Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Left-to-Right") ->
              Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Stroke Eraser") ->
              Icon(
                imageVector = Icons.Rounded.LayersClear,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Shape Correction") ->
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Overlay ") ->
              Icon(
                imageVector = Icons.Rounded.UnfoldLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            uiState.isScreenInteractable ->
              Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
            uiState.selectedTool == DrawingTool.BRUSH ->
              Icon(
                imageVector = Icons.Rounded.Brush,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            uiState.selectedTool == DrawingTool.HIGHLIGHTER ->
              Icon(
                painter = painterResource(id = R.drawable.ic_highlighter_tool),
                contentDescription = null,
                tint = uiState.selectedHighlightColor,
                modifier = Modifier.size(16.dp),
              )
            else ->
              Icon(
                painter = painterResource(id = R.drawable.ic_eraser_tool),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
              )
          }
          Text(
            text = uiState.gestureHudMessage.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

internal fun DrawScope.drawFingerGestureFeedback(
  event: GestureFeedbackEvent,
  progress: Float,
  accentColor: Color,
) {
  val pts = event.points
  if (pts.isEmpty()) return

  val t = progress.coerceIn(0f, 1f)
  val easedT = 1f - (1f - t) * (1f - t)
  val envelope = sin(t * PI.toFloat()).coerceIn(0f, 1f)
  val strokeThin = 2.dp.toPx()
  val strokeBold = 3.dp.toPx()

  var cx = 0f
  var cy = 0f
  for (pt in pts) {
    cx += pt.x
    cy += pt.y
  }
  val centroid = Offset(cx / pts.size, cy / pts.size)

  fun drawFingerAnchorDot(center: Offset, scale: Float, alpha: Float) {
    drawCircle(
      color = accentColor.copy(alpha = alpha * 0.42f),
      radius = 12.dp.toPx() * scale,
      center = center,
    )
    drawCircle(
      color = Color.White.copy(alpha = alpha * 0.92f),
      radius = 5.dp.toPx() * scale,
      center = center,
    )
  }

  fun drawChevron(tip: Offset, dirX: Float, dirY: Float, sizePx: Float, alpha: Float) {
    val len = hypot(dirX, dirY).coerceAtLeast(1e-3f)
    val ux = dirX / len
    val uy = dirY / len
    val px = -uy
    val py = ux
    val wing = sizePx * 0.72f
    val back = sizePx * 0.65f
    val path =
      Path().apply {
        moveTo(tip.x - ux * back + px * wing, tip.y - uy * back + py * wing)
        lineTo(tip.x, tip.y)
        lineTo(tip.x - ux * back - px * wing, tip.y - uy * back - py * wing)
      }
    drawPath(
      path = path,
      color = accentColor.copy(alpha = alpha),
      style = Stroke(width = strokeBold, cap = StrokeCap.Round),
    )
  }

  when (event.kind) {
    GestureFeedbackKind.PINCH_IN -> {
      pts.forEach { finger ->
        val vx = centroid.x - finger.x
        val vy = centroid.y - finger.y
        val vLen = hypot(vx, vy).coerceAtLeast(1f)
        val ux = vx / vLen
        val uy = vy / vLen
        val travel = minOf(vLen * 0.42f, 28.dp.toPx()) * easedT
        val orb = Offset(finger.x + ux * travel, finger.y + uy * travel)
        val shrinkRadius = (32.dp.toPx() * (1f - easedT * 0.68f)).coerceAtLeast(6.dp.toPx())

        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.85f),
          radius = shrinkRadius,
          center = orb,
          style = Stroke(width = strokeBold),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.70f),
          radius = shrinkRadius * 0.65f,
          center = orb,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(orb, scale = 1.05f - easedT * 0.3f, alpha = envelope)
        drawChevron(
          tip = Offset(orb.x + ux * 16.dp.toPx(), orb.y + uy * 16.dp.toPx()),
          dirX = ux,
          dirY = uy,
          sizePx = 9.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.PINCH_OUT -> {
      pts.forEach { finger ->
        val vx = finger.x - centroid.x
        val vy = finger.y - centroid.y
        val vLen = hypot(vx, vy).coerceAtLeast(1f)
        val ux = vx / vLen
        val uy = vy / vLen
        val push = 24.dp.toPx() * easedT
        val orb = Offset(finger.x + ux * push, finger.y + uy * push)
        val expandRadius = 10.dp.toPx() + 30.dp.toPx() * easedT

        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = expandRadius,
          center = orb,
          style = Stroke(width = strokeBold),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.75f),
          radius = expandRadius * 0.55f,
          center = finger,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(orb, scale = 0.85f + 0.3f * envelope, alpha = envelope)
        drawChevron(
          tip = Offset(orb.x + ux * 18.dp.toPx(), orb.y + uy * 18.dp.toPx()),
          dirX = ux,
          dirY = uy,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.SWIPE_VERTICAL -> {
      val dirY = if (event.swipeDeltaY <= 0f) -1f else 1f
      val streakLen = 44.dp.toPx()
      pts.forEach { finger ->
        val glide = dirY * 22.dp.toPx() * (easedT - 0.35f)
        val center = Offset(finger.x, finger.y + glide)
        drawLine(
          color = accentColor.copy(alpha = envelope * 0.60f),
          start = Offset(finger.x, center.y - dirY * streakLen * 0.55f),
          end = Offset(finger.x, center.y + dirY * streakLen * 0.35f),
          strokeWidth = 6.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = 12.dp.toPx() + 18.dp.toPx() * easedT,
          center = center,
          style = Stroke(width = strokeBold),
        )
        drawFingerAnchorDot(center, scale = 1f, alpha = envelope)
        drawChevron(
          tip = Offset(center.x, center.y + dirY * 20.dp.toPx()),
          dirX = 0f,
          dirY = dirY,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.SWIPE_HORIZONTAL -> {
      val dirX = if (event.swipeDeltaX <= 0f) -1f else 1f
      val streakLen = 44.dp.toPx()
      pts.forEach { finger ->
        val glide = dirX * 22.dp.toPx() * (easedT - 0.35f)
        val center = Offset(finger.x + glide, finger.y)
        drawLine(
          color = accentColor.copy(alpha = envelope * 0.60f),
          start = Offset(center.x - dirX * streakLen * 0.55f, finger.y),
          end = Offset(center.x + dirX * streakLen * 0.35f, finger.y),
          strokeWidth = 6.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = 12.dp.toPx() + 18.dp.toPx() * easedT,
          center = center,
          style = Stroke(width = strokeBold),
        )
        drawFingerAnchorDot(center, scale = 1f, alpha = envelope)
        drawChevron(
          tip = Offset(center.x + dirX * 20.dp.toPx(), center.y),
          dirX = dirX,
          dirY = 0f,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.HOLD_CHORD -> {
      pts.forEachIndexed { idx, finger ->
        val haloRadius = 16.dp.toPx() + 22.dp.toPx() * easedT
        val sweep = (220f + 140f * easedT).coerceAtMost(360f)
        val startDeg = -90f + idx * 45f + easedT * 90f
        drawArc(
          color = accentColor.copy(alpha = envelope * 0.92f),
          startAngle = startDeg,
          sweepAngle = sweep,
          useCenter = false,
          topLeft = Offset(finger.x - haloRadius, finger.y - haloRadius),
          size = Size(haloRadius * 2f, haloRadius * 2f),
          style = Stroke(width = strokeBold, cap = StrokeCap.Round),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.72f),
          radius = 10.dp.toPx() + 14.dp.toPx() * easedT,
          center = finger,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(finger, scale = 1.1f * (1f - t * 0.25f), alpha = envelope)
      }
    }

    GestureFeedbackKind.TAP_CHORD -> {
      val waveCount = event.tapCount.coerceIn(1, 3)
      pts.forEach { finger ->
        for (w in 0 until waveCount) {
          val stagger = w * 0.16f
          val waveT = ((t - stagger) / (1f - stagger)).coerceIn(0f, 1f)
          if (waveT > 0f && waveT < 1f) {
            val waveAlpha = sin(waveT * PI.toFloat()).coerceIn(0f, 1f)
            val radius = 8.dp.toPx() + 30.dp.toPx() * waveT
            drawCircle(
              color = accentColor.copy(alpha = waveAlpha * 0.88f),
              radius = radius,
              center = finger,
              style = Stroke(width = strokeBold * (1f - waveT * 0.35f)),
            )
            drawCircle(
              color = Color.White.copy(alpha = waveAlpha * 0.65f),
              radius = radius * 0.76f,
              center = finger,
              style = Stroke(width = strokeThin),
            )
          }
        }
        drawFingerAnchorDot(finger, scale = 1f - easedT * 0.3f, alpha = envelope)
      }
    }
  }

  // Subtle action-tailored visual signature anchored strictly at finger touches
  when (event.action) {
    GestureAction.CLEAR_CANVAS,
    GestureAction.CLOSE_OVERLAY -> {
      val shockR = 12.dp.toPx() + 34.dp.toPx() * easedT
      pts.forEach { finger ->
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.55f),
          radius = shockR,
          center = finger,
          style = Stroke(width = strokeBold),
        )
      }
    }
    GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION -> {
      pts.forEachIndexed { idx, finger ->
        val starR = 12.dp.toPx() * envelope
        rotate(degrees = idx * 20f + easedT * 45f, pivot = finger) {
          val p =
            Path().apply {
              for (k in 0 until 8) {
                val r = if (k % 2 == 0) starR else starR * 0.3f
                val ang = (k * PI.toFloat() / 4f) - (PI.toFloat() / 2f)
                val x = finger.x + cos(ang) * r
                val y = finger.y + sin(ang) * r
                if (k == 0) moveTo(x, y) else lineTo(x, y)
              }
              close()
            }
          drawPath(path = p, color = Color.White.copy(alpha = envelope * 0.9f))
        }
      }
    }
    else -> Unit
  }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun RawScreenDragHandle(
  isHorizontal: Boolean,
  transparency: OverlayTransparency,
  spec: OverlaySizeSpec,
  onDragStart: () -> Unit,
  onDragByRaw: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val handleBg =
    if (transparency == OverlayTransparency.TRANSPARENT) {
      MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
    } else {
      Color.Transparent
    }
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .then(
          if (isHorizontal) Modifier.size(width = spec.handleMinor, height = spec.handleMajor)
          else Modifier.size(width = spec.handleMajor, height = spec.handleMinor)
        )
        .clip(RoundedCornerShape(percent = 50))
        .background(handleBg)
        .testTag("overlay_drag_handle"),
  ) {
    AndroidView(
      factory = { ctx ->
        FrameLayout(ctx).apply {
          contentDescription = ctx.getString(R.string.cd_drag_handle)
          var lastRawX = 0f
          var lastRawY = 0f
          setOnTouchListener { v, event ->
            when (event.actionMasked) {
              MotionEvent.ACTION_DOWN -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                lastRawX = event.rawX
                lastRawY = event.rawY
                onDragStart()
                true
              }
              MotionEvent.ACTION_MOVE -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                val dx = event.rawX - lastRawX
                val dy = event.rawY - lastRawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                onDragByRaw(dx, dy)
                true
              }
              MotionEvent.ACTION_UP,
              MotionEvent.ACTION_CANCEL -> {
                v.parent?.requestDisallowInterceptTouchEvent(false)
                onDragEnd()
                true
              }
              else -> false
            }
          }
        }
      },
      modifier = Modifier.fillMaxSize(),
    )
    Icon(
      imageVector = Icons.Rounded.DragHandle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.size(spec.handleIconSize)
          .graphicsLayer { rotationZ = if (isHorizontal) 90f else 0f },
    )
  }
}

@Composable
private fun Modifier.overlayScrollIndicator(
  scrollState: ScrollState,
  isHorizontal: Boolean,
  thumbColor: Color,
): Modifier {
  val canScroll = scrollState.maxValue > 2
  var showIndicator by remember { mutableStateOf(false) }

  LaunchedEffect(scrollState.isScrollInProgress, canScroll) {
    if (!canScroll) {
      showIndicator = false
    } else if (scrollState.isScrollInProgress) {
      showIndicator = true
    } else if (showIndicator) {
      delay(SCROLLBAR_IDLE_HIDE_MS)
      showIndicator = false
    }
  }

  val indicatorAlphaState =
    animateFloatAsState(
      targetValue = if (showIndicator && canScroll) 0.68f else 0f,
      animationSpec =
        tween(
          durationMillis = if (showIndicator) 110 else 360,
          easing = FastOutSlowInEasing,
        ),
      label = "overlayScrollbarAlpha",
    )

  return drawWithContent {
    drawContent()
    val indicatorAlpha = indicatorAlphaState.value
    if (indicatorAlpha > 0.01f && scrollState.maxValue > 2 && scrollState.viewportSize > 0) {
      val thickness = 2.5.dp.toPx()
      val edgeInset = 1.dp.toPx()
      val cornerPad = 4.dp.toPx()
      val minThumbLen = 18.dp.toPx()
      val viewport = scrollState.viewportSize.toFloat()
      val totalContent = viewport + scrollState.maxValue.toFloat()
      val visibleFraction = (viewport / totalContent).coerceIn(0.15f, 1f)
      val scrollFraction =
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)

      if (isHorizontal) {
        val trackLen = (size.width - cornerPad * 2f).coerceAtLeast(thickness * 2f)
        val thumbLen = (trackLen * visibleFraction).coerceAtLeast(minThumbLen).coerceAtMost(trackLen)
        val thumbX = cornerPad + (trackLen - thumbLen) * scrollFraction
        drawRoundRect(
          color = thumbColor.copy(alpha = indicatorAlpha),
          topLeft = Offset(thumbX, size.height - edgeInset - thickness),
          size = Size(thumbLen, thickness),
          cornerRadius = CornerRadius(thickness / 2f, thickness / 2f),
        )
      } else {
        val trackLen = (size.height - cornerPad * 2f).coerceAtLeast(thickness * 2f)
        val thumbLen = (trackLen * visibleFraction).coerceAtLeast(minThumbLen).coerceAtMost(trackLen)
        val thumbY = cornerPad + (trackLen - thumbLen) * scrollFraction
        drawRoundRect(
          color = thumbColor.copy(alpha = indicatorAlpha),
          topLeft = Offset(size.width - edgeInset - thickness, thumbY),
          size = Size(thickness, thumbLen),
          cornerRadius = CornerRadius(thickness / 2f, thickness / 2f),
        )
      }
    }
  }
}

@Composable
internal fun OverlayPillCard(
  uiState: DrawingUiState,
  isCollapsed: Boolean,
  isDragging: Boolean,
  maxAllowedWidth: Dp,
  maxAllowedHeight: Dp,
  onBrushTopYChanged: (Int) -> Unit,
  onHighlightTopYChanged: (Int) -> Unit,
  onEraserTopYChanged: (Int) -> Unit,
  onSelectTool: (DrawingTool) -> Unit,
  onLongPressBrush: () -> Unit,
  onLongPressHighlight: () -> Unit,
  onLongPressEraser: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleTouchMode: () -> Unit,
  onToggleCollapse: () -> Unit,
  onDragStart: () -> Unit,
  onDragByRaw: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  onCloseOverlay: () -> Unit,
  onDesiredContentSizeChanged: (IntSize) -> Unit = {},
) {
  val dragScale by
    animateFloatAsState(
      targetValue = if (isDragging) 0.90f else 1f,
      animationSpec = tween(130, easing = FastOutSlowInEasing),
      label = "pillDragScale",
    )

  val isHorizontal = uiState.overlayDirection == OverlayDirection.HORIZONTAL
  val ltr = uiState.horizontalLeftToRight
  val spec = overlaySizeSpec(uiState.overlaySize)
  val transparency = uiState.overlayTransparency

  val containerColor by
    animateColorAsState(
      targetValue =
        when (transparency) {
          OverlayTransparency.OPAQUE ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
          OverlayTransparency.SEMI_TRANSPARENT ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
          OverlayTransparency.TRANSPARENT -> Color.Transparent
        },
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "pillContainerColor",
    )
  val containerBorder =
    when (transparency) {
      OverlayTransparency.OPAQUE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      OverlayTransparency.SEMI_TRANSPARENT ->
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
      OverlayTransparency.TRANSPARENT -> null
    }
  val containerShadow = 0.dp
  val dividerColor =
    when (transparency) {
      OverlayTransparency.OPAQUE -> MaterialTheme.colorScheme.outlineVariant
      OverlayTransparency.SEMI_TRANSPARENT ->
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
      OverlayTransparency.TRANSPARENT -> Color.Transparent
    }

  val density = LocalDensity.current
  val padMajorPx = with(density) { spec.padMajor.roundToPx() }
  val padMinorPx = with(density) { spec.padMinor.roundToPx() }
  val spacingPx = with(density) { spec.spacing.roundToPx() }
  val maxAllowedWidthPx = with(density) { maxAllowedWidth.roundToPx().coerceAtLeast(1) }
  val maxAllowedHeightPx = with(density) { maxAllowedHeight.roundToPx().coerceAtLeast(1) }

  Surface(
    shape = RoundedCornerShape(spec.cornerRadius),
    color = containerColor,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = containerShadow,
    border = containerBorder,
    modifier =
      Modifier.scale(dragScale)
        .widthIn(max = maxAllowedWidth)
        .heightIn(max = maxAllowedHeight)
        .pillSwipeToCollapse(
          isHorizontal = isHorizontal,
          horizontalLeftToRight = ltr,
          isCollapsed = isCollapsed,
          isDragging = isDragging,
          onToggleCollapse = onToggleCollapse,
        )
        .layout { measurable, constraints ->
          val childConstraints =
            Constraints(
              minWidth = 0,
              maxWidth = maxAllowedWidthPx,
              minHeight = 0,
              maxHeight = maxAllowedHeightPx,
            )
          val placeable = measurable.measure(childConstraints)
          val layoutW = placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
          val layoutH = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
          layout(layoutW, layoutH) { placeable.placeRelative(0, 0) }
        }
        .testTag(if (isHorizontal) "overlay_horizontal_pill" else "overlay_vertical_pill"),
  ) {
    var startFixedSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }
    var scrollableToolsSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }
    var endFixedSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }

    fun reportTotalDesiredSize(
      start: IntSize = startFixedSize,
      middle: IntSize = scrollableToolsSize,
      end: IntSize = endFixedSize,
    ) {
      if (start.width <= 0 || middle.width <= 0 || end.width <= 0) return
      if (start.height <= 0 || middle.height <= 0 || end.height <= 0) return
      val desired =
        if (!isHorizontal) {
          IntSize(
            width = padMinorPx * 2 + maxOf(start.width, middle.width, end.width),
            height =
              padMajorPx * 2 + start.height + spacingPx + middle.height + spacingPx + end.height,
          )
        } else {
          IntSize(
            width =
              padMajorPx * 2 + start.width + spacingPx + middle.width + spacingPx + end.width,
            height = padMinorPx * 2 + maxOf(start.height, middle.height, end.height),
          )
        }
      onDesiredContentSizeChanged(desired)
    }

    if (!isHorizontal) {
      val verticalScrollState = rememberScrollState()
      Column(
        modifier = Modifier.padding(horizontal = spec.padMinor, vertical = spec.padMajor),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spec.spacing),
      ) {
        RawScreenDragHandle(
          isHorizontal = false,
          transparency = transparency,
          spec = spec,
          onDragStart = onDragStart,
          onDragByRaw = onDragByRaw,
          onDragEnd = onDragEnd,
          modifier =
            Modifier.onSizeChanged {
              startFixedSize = it
              reportTotalDesiredSize(start = it)
            },
        )

        Box(
          modifier =
            Modifier.weight(1f, fill = false)
              .overlayScrollIndicator(
                scrollState = verticalScrollState,
                isHorizontal = false,
                thumbColor = MaterialTheme.colorScheme.onSurface,
              )
        ) {
          Column(
            modifier =
              Modifier.verticalScroll(verticalScrollState, enabled = !isDragging)
                .onSizeChanged {
                  scrollableToolsSize = it
                  reportTotalDesiredSize(middle = it)
                }
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spec.spacing),
          ) {
            // Group 1: Brush, Highlight, Eraser, Touch
            PillBrushButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.BRUSH) },
              onLongClick = onLongPressBrush,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onBrushTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillHighlightButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
              onLongClick = onLongPressHighlight,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onHighlightTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillEraserButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.ERASER) },
              onLongClick = onLongPressEraser,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onEraserTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)

            // Group 2: Undo & Redo (collapsible vertically)
            AnimatedVisibility(
              visible = !isCollapsed,
              enter =
                fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                  expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                  ),
              exit =
                fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                  shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                  ),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spec.spacing),
                modifier = Modifier.testTag("overlay_group_history"),
              ) {
                if (transparency != OverlayTransparency.TRANSPARENT) {
                  HorizontalDivider(
                    color = dividerColor,
                    thickness = 1.dp,
                    modifier = Modifier.width(spec.dividerLength).padding(vertical = 1.dp),
                  )
                }
                PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
              }
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(spec.spacing),
          modifier =
            Modifier.onSizeChanged {
              endFixedSize = it
              reportTotalDesiredSize(end = it)
            },
        ) {
          if (transparency != OverlayTransparency.TRANSPARENT) {
            HorizontalDivider(
              color = dividerColor,
              thickness = 1.dp,
              modifier = Modifier.width(spec.dividerLength).padding(vertical = 1.dp),
            )
          }

          CollapseCloseGroup(
            isHorizontal = false,
            reverseOrder = false,
            isCollapsed = isCollapsed,
            baseRotation = 0f,
            transparency = transparency,
            spec = spec,
            onToggleCollapse = onToggleCollapse,
            onCloseOverlay = onCloseOverlay,
          )
        }
      }
    } else {
      val horizontalScrollState = rememberScrollState()
      var wasCollapsed by remember { mutableStateOf(isCollapsed) }

      LaunchedEffect(isCollapsed, ltr) {
        if (wasCollapsed && !isCollapsed) {
          // Wait for expand animation + window resize to settle before checking overflow scroll
          delay(310)
          if (horizontalScrollState.maxValue > 2) {
            horizontalScrollState.animateScrollTo(if (ltr) horizontalScrollState.maxValue else 0)
          }
        }
        wasCollapsed = isCollapsed
      }

      Row(
        modifier = Modifier.padding(horizontal = spec.padMajor, vertical = spec.padMinor),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spec.spacing),
      ) {
        if (ltr) {
          RawScreenDragHandle(
            isHorizontal = true,
            transparency = transparency,
            spec = spec,
            onDragStart = onDragStart,
            onDragByRaw = onDragByRaw,
            onDragEnd = onDragEnd,
            modifier =
              Modifier.onSizeChanged {
                startFixedSize = it
                reportTotalDesiredSize(start = it)
              },
          )

          Box(
            modifier =
              Modifier.weight(1f, fill = false)
                .overlayScrollIndicator(
                  scrollState = horizontalScrollState,
                  isHorizontal = true,
                  thumbColor = MaterialTheme.colorScheme.onSurface,
                )
          ) {
            Row(
              modifier =
                Modifier.horizontalScroll(horizontalScrollState, enabled = !isDragging)
                  .onSizeChanged {
                    scrollableToolsSize = it
                    reportTotalDesiredSize(middle = it)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            ) {
              PillBrushButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.BRUSH) },
                onLongClick = onLongPressBrush,
              )
              PillHighlightButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                onLongClick = onLongPressHighlight,
              )
              PillEraserButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                onLongClick = onLongPressEraser,
              )
              PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)

              AnimatedVisibility(
                visible = !isCollapsed,
                enter =
                  fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                    expandHorizontally(
                      expandFrom = Alignment.Start,
                      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                    ),
                exit =
                  fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                    shrinkHorizontally(
                      shrinkTowards = Alignment.Start,
                      animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(spec.spacing),
                  modifier = Modifier.testTag("overlay_group_history"),
                ) {
                  if (transparency != OverlayTransparency.TRANSPARENT) {
                    VerticalDivider(
                      color = dividerColor,
                      thickness = 1.dp,
                      modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
                    )
                  }
                  PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                  PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            modifier =
              Modifier.onSizeChanged {
                endFixedSize = it
                reportTotalDesiredSize(end = it)
              },
          ) {
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
            CollapseCloseGroup(
              isHorizontal = true,
              reverseOrder = false,
              isCollapsed = isCollapsed,
              baseRotation = -90f,
              transparency = transparency,
              spec = spec,
              onToggleCollapse = onToggleCollapse,
              onCloseOverlay = onCloseOverlay,
            )
          }
        } else {
          // Mirror LTR layout while keeping [Undo, Redo] in standard left-to-right order
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            modifier =
              Modifier.onSizeChanged {
                startFixedSize = it
                reportTotalDesiredSize(start = it)
              },
          ) {
            CollapseCloseGroup(
              isHorizontal = true,
              reverseOrder = true,
              isCollapsed = isCollapsed,
              baseRotation = 90f,
              transparency = transparency,
              spec = spec,
              onToggleCollapse = onToggleCollapse,
              onCloseOverlay = onCloseOverlay,
            )
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
          }

          Box(
            modifier =
              Modifier.weight(1f, fill = false)
                .overlayScrollIndicator(
                  scrollState = horizontalScrollState,
                  isHorizontal = true,
                  thumbColor = MaterialTheme.colorScheme.onSurface,
                )
          ) {
            Row(
              modifier =
                Modifier.horizontalScroll(horizontalScrollState, enabled = !isDragging)
                  .onSizeChanged {
                    scrollableToolsSize = it
                    reportTotalDesiredSize(middle = it)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            ) {
              AnimatedVisibility(
                visible = !isCollapsed,
                enter =
                  fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                    expandHorizontally(
                      expandFrom = Alignment.End,
                      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                    ),
                exit =
                  fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                    shrinkHorizontally(
                      shrinkTowards = Alignment.End,
                      animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(spec.spacing),
                  modifier = Modifier.testTag("overlay_group_history"),
                ) {
                  PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                  PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
                  if (transparency != OverlayTransparency.TRANSPARENT) {
                    VerticalDivider(
                      color = dividerColor,
                      thickness = 1.dp,
                      modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
                    )
                  }
                }
              }

              PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)
              PillEraserButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                onLongClick = onLongPressEraser,
              )
              PillHighlightButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                onLongClick = onLongPressHighlight,
              )
              PillBrushButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.BRUSH) },
                onLongClick = onLongPressBrush,
              )
            }
          }

          RawScreenDragHandle(
            isHorizontal = true,
            transparency = transparency,
            spec = spec,
            onDragStart = onDragStart,
            onDragByRaw = onDragByRaw,
            onDragEnd = onDragEnd,
            modifier =
              Modifier.onSizeChanged {
                endFixedSize = it
                reportTotalDesiredSize(end = it)
              },
          )
        }
      }
    }
  }
}

@Composable
private fun CollapseCloseGroup(
  isHorizontal: Boolean,
  reverseOrder: Boolean,
  isCollapsed: Boolean,
  baseRotation: Float,
  transparency: OverlayTransparency,
  spec: OverlaySizeSpec,
  onToggleCollapse: () -> Unit,
  onCloseOverlay: () -> Unit,
) {
  val wrapWithHalfTransparentPill = transparency != OverlayTransparency.OPAQUE
  val content: @Composable () -> Unit = {
    if (isHorizontal) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (wrapWithHalfTransparentPill) 2.dp else spec.spacing),
        modifier = if (wrapWithHalfTransparentPill) Modifier.padding(3.dp) else Modifier,
      ) {
        if (reverseOrder) {
          PillCloseButton(spec = spec, onClick = onCloseOverlay)
          PillCollapseButton(
            isCollapsed = isCollapsed,
            baseRotation = baseRotation,
            spec = spec,
            onClick = onToggleCollapse,
          )
        } else {
          PillCollapseButton(
            isCollapsed = isCollapsed,
            baseRotation = baseRotation,
            spec = spec,
            onClick = onToggleCollapse,
          )
          PillCloseButton(spec = spec, onClick = onCloseOverlay)
        }
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (wrapWithHalfTransparentPill) 2.dp else spec.spacing),
        modifier = if (wrapWithHalfTransparentPill) Modifier.padding(3.dp) else Modifier,
      ) {
        PillCollapseButton(
          isCollapsed = isCollapsed,
          baseRotation = baseRotation,
          spec = spec,
          onClick = onToggleCollapse,
        )
        PillCloseButton(spec = spec, onClick = onCloseOverlay)
      }
    }
  }

  if (wrapWithHalfTransparentPill) {
    val capsuleAlpha = popoverContainerAlpha(transparency)
    Surface(
      shape = RoundedCornerShape(percent = 50),
      color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = capsuleAlpha),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = capsuleAlpha)),
      modifier = Modifier.testTag("overlay_collapse_close_pill"),
    ) {
      content()
    }
  } else {
    content()
  }
}

@Composable
private fun PillBrushButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val brushSelected = uiState.selectedTool == DrawingTool.BRUSH && !uiState.isScreenInteractable
  PillIconButton(
    selected = brushSelected,
    accentColor = uiState.selectedColor,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_brush),
    testTag = "overlay_brush_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      imageVector = Icons.Rounded.Brush,
      contentDescription = stringResource(R.string.tool_brush),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
private fun PillHighlightButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val highlightSelected =
    uiState.selectedTool == DrawingTool.HIGHLIGHTER && !uiState.isScreenInteractable
  PillIconButton(
    selected = highlightSelected,
    accentColor = uiState.selectedHighlightColor,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_highlighter),
    testTag = "overlay_highlight_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      painter = painterResource(id = R.drawable.ic_highlighter_tool),
      contentDescription = stringResource(R.string.tool_highlighter),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
private fun PillEraserButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val eraserSelected = uiState.selectedTool == DrawingTool.ERASER && !uiState.isScreenInteractable
  PillIconButton(
    selected = eraserSelected,
    accentColor = MaterialTheme.colorScheme.tertiary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_eraser),
    testTag = "overlay_eraser_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      painter = painterResource(id = R.drawable.ic_eraser_tool),
      contentDescription = stringResource(R.string.tool_eraser),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
private fun PillTouchButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = uiState.isScreenInteractable,
    accentColor = MaterialTheme.colorScheme.secondary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.PULSE_POP,
    contentDescription = stringResource(R.string.tool_touch),
    testTag = "overlay_touch_toggle_button",
    onClick = onClick,
  ) { tint ->
    Icon(
      imageVector = Icons.Rounded.TouchApp,
      contentDescription = stringResource(R.string.tool_touch),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
internal fun PillUndoButton(
  enabled: Boolean,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = false,
    enabled = enabled,
    accentColor = MaterialTheme.colorScheme.primary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.KICK_CCW,
    contentDescription = stringResource(R.string.action_undo),
    testTag = "overlay_undo_button",
    onClick = onClick,
  ) { tint ->
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.Undo,
      contentDescription = stringResource(R.string.action_undo),
      tint = tint,
      modifier = Modifier.size(spec.historyIconSize),
    )
  }
}

@Composable
internal fun PillRedoButton(
  enabled: Boolean,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = false,
    enabled = enabled,
    accentColor = MaterialTheme.colorScheme.primary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.KICK_CW,
    contentDescription = stringResource(R.string.action_redo),
    testTag = "overlay_redo_button",
    onClick = onClick,
  ) { tint ->
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.Redo,
      contentDescription = stringResource(R.string.action_redo),
      tint = tint,
      modifier = Modifier.size(spec.historyIconSize),
    )
  }
}

@Composable
internal fun PillCollapseButton(
  isCollapsed: Boolean,
  baseRotation: Float,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  val chevronRotation by
    animateFloatAsState(
      targetValue = baseRotation + (if (isCollapsed) 180f else 0f),
      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
      label = "collapseChevronRotation",
    )
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.88f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(spec.compactBtnSize)
        .tactileScale(tactile)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          role = Role.Button,
        ) {
          tactile.triggerClickBounce(performHaptic = false)
          AppHaptics.performExpandCollapse(view, expanded = isCollapsed)
          onClick()
        }
        .testTag("overlay_collapse_button"),
  ) {
    Icon(
      imageVector = Icons.Rounded.KeyboardArrowUp,
      contentDescription =
        if (isCollapsed) stringResource(R.string.cd_expand_palette)
        else stringResource(R.string.cd_collapse_palette),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.size(spec.chevronIconSize).graphicsLayer { rotationZ = chevronRotation },
    )
  }
}

@Composable
private fun PillCloseButton(
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.88f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(spec.compactBtnSize)
        .tactileScale(tactile)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          role = Role.Button,
        ) {
          tactile.triggerClickBounce()
          onClick()
        }
        .testTag("overlay_close_button"),
  ) {
    Icon(
      imageVector = Icons.Rounded.Close,
      contentDescription = stringResource(R.string.cd_close_overlay),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(spec.closeIconSize),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PillIconButton(
  selected: Boolean,
  enabled: Boolean = true,
  accentColor: Color,
  spec: OverlaySizeSpec,
  clickAnimStyle: ClickAnimStyle,
  contentDescription: String,
  testTag: String,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  iconContent: @Composable (Color) -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val animScope = rememberCoroutineScope()
  val iconRotation = remember { Animatable(0f) }
  val iconScale = remember { Animatable(1f) }
  var clickAnimJob by remember { mutableStateOf<Job?>(null) }

  fun launchClickIconAnim() {
    clickAnimJob?.cancel()
    clickAnimJob =
      animScope.launch {
        when (clickAnimStyle) {
          ClickAnimStyle.TILT_WIGGLE -> {
            iconScale.snapTo(1.1f)
            launch { iconScale.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
            iconRotation.animateTo(-16f, tween(50, easing = FastOutSlowInEasing))
            iconRotation.animateTo(12f, tween(55, easing = FastOutSlowInEasing))
            iconRotation.animateTo(-6f, tween(50, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(45, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.KICK_CCW -> {
            iconScale.snapTo(0.92f)
            launch {
              iconScale.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
              iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            }
            iconRotation.animateTo(-32f, tween(90, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.KICK_CW -> {
            iconScale.snapTo(0.92f)
            launch {
              iconScale.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
              iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            }
            iconRotation.animateTo(32f, tween(90, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.PULSE_POP -> {
            iconScale.animateTo(1.22f, tween(70, easing = FastOutSlowInEasing))
            iconScale.animateTo(0.93f, tween(65, easing = FastOutSlowInEasing))
            iconScale.animateTo(1f, tween(65, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.POP_TEXT -> {
            launch {
              iconRotation.animateTo(-8f, tween(65, easing = FastOutSlowInEasing))
              iconRotation.animateTo(6f, tween(70, easing = FastOutSlowInEasing))
              iconRotation.animateTo(0f, tween(65, easing = FastOutSlowInEasing))
            }
            iconScale.animateTo(1.24f, tween(80, easing = FastOutSlowInEasing))
            iconScale.animateTo(0.95f, tween(60, easing = FastOutSlowInEasing))
            iconScale.animateTo(1f, tween(60, easing = FastOutSlowInEasing))
          }
        }
      }
  }

  val idleBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
  val idleTint = MaterialTheme.colorScheme.onSurface
  val activeTint =
    remember(accentColor) {
      if (accentColor.luminance() > 0.55f) Color(0xFF14111D) else Color.White
    }
  val selectProgressState =
    animateFloatAsState(
      targetValue = if (selected) 1f else 0f,
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "pillBtnSelect",
    )
  val tintColor = if (selected) activeTint else idleTint

  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.91f)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(spec.buttonSize)
        .graphicsLayer {
          val s = 1f + 0.05f * selectProgressState.value
          scaleX = s
          scaleY = s
        }
        .tactileScale(tactile)
        .alpha(if (enabled) 1f else 0.35f)
        .clip(CircleShape)
        .drawBehind {
          drawCircle(color = lerp(idleBg, accentColor, selectProgressState.value))
        }
        .combinedClickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          enabled = enabled,
          role = Role.Button,
          onClick = {
            tactile.triggerClickBounce()
            launchClickIconAnim()
            onClick()
          },
          onLongClick =
            if (onLongClick != null) {
              {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                tactile.triggerClickBounce(performHaptic = false)
                launchClickIconAnim()
                onLongClick()
              }
            } else {
              null
            },
        )
        .semantics { this.contentDescription = contentDescription }
        .testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier.graphicsLayer {
          rotationZ = iconRotation.value
          scaleX = iconScale.value
          scaleY = iconScale.value
        }
    ) {
      iconContent(tintColor)
    }
  }
}

internal fun popoverContainerAlpha(transparency: OverlayTransparency): Float =
  if (transparency == OverlayTransparency.OPAQUE) 1f else 0.80f

internal fun hudToastContainerAlpha(transparency: OverlayTransparency): Float =
  if (transparency == OverlayTransparency.OPAQUE) 1f else 0.90f

internal fun hudToastShadowElevation(transparency: OverlayTransparency): Dp =
  if (transparency == OverlayTransparency.OPAQUE) 6.dp else 0.dp

@Composable
internal fun FloatingBrushSettingsMenu(
  thicknessPx: Float,
  selectedColor: Color,
  paletteColors: List<Color>,
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onThicknessChange: (Float) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "brushMenuContainerColor",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val swipeState = rememberSwipeDownDismissState(dismissThreshold = 56.dp, onDismiss = onDismiss)
  val menuShape = RoundedCornerShape(22.dp)
  Surface(
    shape = menuShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(220.dp)
        .applySwipeDownDismiss(swipeState)
        .testTag("overlay_brush_settings_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
        )
          .background(containerColor)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        PopupDragHandleBar(width = 30.dp, verticalPadding = 2.dp)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.brush_thickness_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${thicknessPx.roundToInt()} px",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            val closeInteraction = remember { MutableInteractionSource() }
            val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(24.dp)
                  .tactileScale(closeTactile)
                  .clip(CircleShape)
                  .clickable(
                    interactionSource = closeInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                  ) {
                    closeTactile.triggerClickBounce()
                    onDismiss()
                  }
                  .testTag("overlay_brush_settings_close"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_overlay),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }

      val sliderInteraction = remember { MutableInteractionSource() }
      val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
      val sliderHaptics =
        rememberSliderHaptics(
          currentStep = thicknessPx.roundToInt(),
          isActive = sliderMotion.isActive,
        )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val previewDp =
          with(LocalDensity.current) {
            thicknessPx
              .coerceIn(
                DrawingRepository.MIN_THICKNESS_PX,
                DrawingRepository.MAX_THICKNESS_PX,
              )
              .toDp()
          }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(26.dp).graphicsLayer {
              val s = sliderMotion.dotScale()
              scaleX = s
              scaleY = s
            },
        ) {
          Box(
            modifier =
              Modifier.size(previewDp.coerceIn(2.dp, 24.dp))
                .clip(CircleShape)
                .background(selectedColor)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
        }

        Slider(
          value = thicknessPx,
          onValueChange = { newValue ->
            sliderHaptics.onStepCandidate(newValue.roundToInt())
            onThicknessChange(newValue)
          },
          valueRange = DrawingRepository.MIN_THICKNESS_PX..DrawingRepository.MAX_THICKNESS_PX,
          interactionSource = sliderInteraction,
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = selectedColor,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
          modifier =
            Modifier.weight(1f)
              .height(28.dp)
              .graphicsLayer {
                scaleX = sliderMotion.trackScaleX()
                scaleY = sliderMotion.trackScaleY()
              }
              .testTag("overlay_thickness_slider"),
        )
      }

      HorizontalDivider(color = dividerColor, thickness = 1.dp)

      val rows = remember(paletteColors) { paletteColors.chunked(5) }
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEachIndexed { rowIndex, rowColors ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            rowColors.forEachIndexed { colIndex, swatchColor ->
              val slotIndex = rowIndex * 5 + colIndex
              val swatchName =
                CanvasPalette.colors.getOrNull(slotIndex)?.name ?: "Color ${slotIndex + 1}"
              val isSelected = selectedColor == swatchColor
              val scale by
                animateFloatAsState(
                  targetValue = if (isSelected) 1.12f else 1f,
                  animationSpec = tween(140, easing = FastOutSlowInEasing),
                  label = "swatchScale",
                )
              val checkTint =
                if (swatchColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
              val swatchInteraction = remember { MutableInteractionSource() }
              val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.86f)

              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(30.dp)
                    .scale(scale)
                    .tactileScale(swatchTactile)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                      width = if (isSelected) 2.5.dp else 1.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.outlineVariant,
                      shape = CircleShape,
                    )
                    .clickable(
                      interactionSource = swatchInteraction,
                      indication = LocalIndication.current,
                      role = Role.RadioButton,
                    ) {
                      swatchTactile.triggerClickBounce()
                      onSelectColor(swatchColor)
                    }
                    .semantics { contentDescription = "$swatchName color" }
                    .testTag("overlay_swatch_${swatchName.lowercase().replace(" ", "_")}"),
              ) {
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun FloatingHighlightSettingsMenu(
  thicknessPx: Float,
  opacityAlpha: Float,
  selectedColor: Color,
  paletteColors: List<Color>,
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onThicknessChange: (Float) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "highlightMenuContainerColor",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val swipeState = rememberSwipeDownDismissState(dismissThreshold = 56.dp, onDismiss = onDismiss)
  val menuShape = RoundedCornerShape(22.dp)
  Surface(
    shape = menuShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(220.dp)
        .applySwipeDownDismiss(swipeState)
        .testTag("overlay_highlight_settings_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
        )
          .background(containerColor)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        PopupDragHandleBar(width = 30.dp, verticalPadding = 2.dp)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.highlight_size_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${thicknessPx.roundToInt()} px",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            val closeInteraction = remember { MutableInteractionSource() }
            val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(24.dp)
                  .tactileScale(closeTactile)
                  .clip(CircleShape)
                  .clickable(
                    interactionSource = closeInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                  ) {
                    closeTactile.triggerClickBounce()
                    onDismiss()
                  }
                  .testTag("overlay_highlight_settings_close"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_overlay),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }

      val sliderInteraction = remember { MutableInteractionSource() }
      val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
      val sliderHaptics =
        rememberSliderHaptics(
          currentStep = thicknessPx.roundToInt(),
          isActive = sliderMotion.isActive,
        )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val previewDp =
          with(LocalDensity.current) {
            thicknessPx
              .coerceIn(
                DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
                DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
              )
              .toDp()
          }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(26.dp).graphicsLayer {
              val s = sliderMotion.dotScale()
              scaleX = s
              scaleY = s
            },
        ) {
          Box(
            modifier =
              Modifier.size(width = 20.dp, height = (previewDp * 0.42f).coerceIn(3.dp, 24.dp))
                .background(selectedColor.copy(alpha = opacityAlpha))
                .border(1.dp, MaterialTheme.colorScheme.outline)
          )
        }

        Slider(
          value = thicknessPx,
          onValueChange = { newValue ->
            sliderHaptics.onStepCandidate(newValue.roundToInt())
            onThicknessChange(newValue)
          },
          valueRange =
            DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX..DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
          interactionSource = sliderInteraction,
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = selectedColor.copy(alpha = opacityAlpha.coerceAtLeast(0.35f)),
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
          modifier =
            Modifier.weight(1f)
              .height(28.dp)
              .graphicsLayer {
                scaleX = sliderMotion.trackScaleX()
                scaleY = sliderMotion.trackScaleY()
              }
              .testTag("overlay_highlight_thickness_slider"),
        )
      }

      HorizontalDivider(color = dividerColor, thickness = 1.dp)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        paletteColors.forEachIndexed { slotIndex, swatchColor ->
          val swatchName =
            CanvasHighlightPalette.colors.getOrNull(slotIndex)?.name ?: "Slot ${slotIndex + 1}"
          val isSelected = selectedColor == swatchColor
          val scale by
            animateFloatAsState(
              targetValue = if (isSelected) 1.12f else 1f,
              animationSpec = tween(140, easing = FastOutSlowInEasing),
              label = "hlSwatchScale",
            )
          val checkTint =
            if (swatchColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
          val swatchInteraction = remember { MutableInteractionSource() }
          val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.86f)

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(32.dp)
                .scale(scale)
                .tactileScale(swatchTactile)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                )
                .clickable(
                  interactionSource = swatchInteraction,
                  indication = LocalIndication.current,
                  role = Role.RadioButton,
                ) {
                  swatchTactile.triggerClickBounce()
                  onSelectColor(swatchColor)
                }
                .semantics { contentDescription = "Highlight $swatchName color" }
                .testTag("overlay_highlight_swatch_${swatchName.lowercase().replace(" ", "_")}"),
          ) {
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun FloatingTextSettingsMenu(
  fontSizeWorld: Float,
  selectedColorIndex: Int,
  paletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onFontSizeChange: (Float) -> Unit,
  onSelectColorIndex: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "textMenuContainerColor",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val swipeState = rememberSwipeDownDismissState(dismissThreshold = 56.dp, onDismiss = onDismiss)
  val menuShape = RoundedCornerShape(22.dp)
  Surface(
    shape = menuShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(220.dp)
        .applySwipeDownDismiss(swipeState)
        .testTag("overlay_text_settings_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
        )
          .background(containerColor)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        PopupDragHandleBar(width = 30.dp, verticalPadding = 2.dp)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.text_font_size_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${fontSizeWorld.roundToInt()} px",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("overlay_text_size_value"),
            )
            val closeInteraction = remember { MutableInteractionSource() }
            val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(24.dp)
                  .tactileScale(closeTactile)
                  .clip(CircleShape)
                  .clickable(
                    interactionSource = closeInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                  ) {
                    closeTactile.triggerClickBounce()
                    onDismiss()
                  }
                  .testTag("overlay_text_settings_close"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_overlay),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }

      val sliderInteraction = remember { MutableInteractionSource() }
      val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
      val sliderHaptics =
        rememberSliderHaptics(
          currentStep = fontSizeWorld.roundToInt(),
          isActive = sliderMotion.isActive,
        )
      Slider(
        value =
          fontSizeWorld.coerceIn(
            FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD,
            FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
          ),
        onValueChange = { newValue ->
          sliderHaptics.onStepCandidate(newValue.roundToInt())
          onFontSizeChange(newValue)
        },
        valueRange =
          FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD..FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
        interactionSource = sliderInteraction,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier =
          Modifier.fillMaxWidth()
            .height(28.dp)
            .graphicsLayer {
              scaleX = sliderMotion.trackScaleX()
              scaleY = sliderMotion.trackScaleY()
            }
            .testTag("overlay_text_size_slider"),
      )

      HorizontalDivider(color = dividerColor, thickness = 1.dp)

      val autoColorLabel = stringResource(R.string.text_color_auto)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        paletteColors.forEachIndexed { slotIndex, paletteColor ->
          val isSelected = selectedColorIndex == slotIndex
          val scale by
            animateFloatAsState(
              targetValue = if (isSelected) 1.12f else 1f,
              animationSpec = tween(140, easing = FastOutSlowInEasing),
              label = "textSwatchScale",
            )
          val swatchInteraction = remember { MutableInteractionSource() }
          val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.86f)

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(32.dp)
                .scale(scale)
                .tactileScale(swatchTactile)
                .clip(CircleShape)
                .then(
                  if (paletteColor != null) Modifier.background(paletteColor)
                  else Modifier
                )
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                )
                .clickable(
                  interactionSource = swatchInteraction,
                  indication = LocalIndication.current,
                  role = Role.RadioButton,
                ) {
                  swatchTactile.triggerClickBounce()
                  onSelectColorIndex(slotIndex)
                }
                .semantics {
                  contentDescription =
                    if (paletteColor == null) autoColorLabel else "Text color ${slotIndex + 1}"
                }
                .testTag("overlay_text_color_swatch_$slotIndex"),
          ) {
            if (paletteColor == null) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val triLight =
                  Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(0f, size.height)
                    close()
                  }
                val triDark =
                  Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                  }
                drawPath(triLight, FreeCanvasTextPalette.DARK_BG_AUTO_TEXT_COLOR)
                drawPath(triDark, FreeCanvasTextPalette.LIGHT_BG_AUTO_TEXT_COLOR)
              }
              if (isSelected) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(18.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
            } else if (isSelected) {
              val checkTint =
                if (paletteColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun Modifier.pillSwipeToCollapse(
  isHorizontal: Boolean,
  horizontalLeftToRight: Boolean,
  isCollapsed: Boolean,
  isDragging: Boolean,
  onToggleCollapse: () -> Unit,
): Modifier {
  val density = LocalDensity.current
  val thresholdPx = with(density) { 30.dp.toPx() }
  val latestIsCollapsed by rememberUpdatedState(isCollapsed)
  val latestIsDragging by rememberUpdatedState(isDragging)
  val latestOnToggle by rememberUpdatedState(onToggleCollapse)

  val nestedAccum = remember { floatArrayOf(0f) }
  val nestedTriggered = remember { booleanArrayOf(false) }

  fun matchesCollapseOrExpand(delta: Float): Boolean {
    return if (!isHorizontal) {
      (!latestIsCollapsed && delta <= -thresholdPx) ||
        (latestIsCollapsed && delta >= thresholdPx)
    } else if (horizontalLeftToRight) {
      (!latestIsCollapsed && delta <= -thresholdPx) ||
        (latestIsCollapsed && delta >= thresholdPx)
    } else {
      (!latestIsCollapsed && delta >= thresholdPx) ||
        (latestIsCollapsed && delta <= -thresholdPx)
    }
  }

  val nestedConnection =
    remember(isHorizontal, horizontalLeftToRight) {
      object : NestedScrollConnection {
        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (source != NestedScrollSource.UserInput || latestIsDragging || nestedTriggered[0]) {
            return Offset.Zero
          }
          val axisAvail = if (isHorizontal) available.x else available.y
          if (abs(axisAvail) > 0.5f) {
            nestedAccum[0] += axisAvail
            if (matchesCollapseOrExpand(nestedAccum[0])) {
              nestedTriggered[0] = true
              latestOnToggle()
              return if (isHorizontal) Offset(available.x, 0f) else Offset(0f, available.y)
            }
          }
          return Offset.Zero
        }

        override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
          nestedAccum[0] = 0f
          nestedTriggered[0] = false
          return androidx.compose.ui.unit.Velocity.Zero
        }

        override suspend fun onPostFling(
          consumed: androidx.compose.ui.unit.Velocity,
          available: androidx.compose.ui.unit.Velocity,
        ): androidx.compose.ui.unit.Velocity {
          nestedAccum[0] = 0f
          nestedTriggered[0] = false
          return androidx.compose.ui.unit.Velocity.Zero
        }
      }
    }

  return this.nestedScroll(nestedConnection)
    .pointerInput(isHorizontal, horizontalLeftToRight) {
      val touchSlop = viewConfiguration.touchSlop
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        nestedAccum[0] = 0f
        nestedTriggered[0] = false
        var totalDx = 0f
        var totalDy = 0f
        var prevPos = down.position
        var active = true
        while (active) {
          val event = awaitPointerEvent(PointerEventPass.Main)
          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed || change.isConsumed || latestIsDragging) {
            active = false
            break
          }
          val step = change.position - prevPos
          prevPos = change.position
          totalDx += step.x
          totalDy += step.y
          val primary = if (isHorizontal) totalDx else totalDy
          val cross = if (isHorizontal) totalDy else totalDx
          if (abs(primary) > touchSlop && abs(primary) >= abs(cross) * 1.15f) {
            if (matchesCollapseOrExpand(primary)) {
              change.consume()
              latestOnToggle()
              active = false
            }
          }
        }
      }
    }
}

@Composable
internal fun FloatingClearConfirmMenu(
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onConfirmClear: () -> Unit,
  onCancel: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(ANIM_MS, easing = FastOutSlowInEasing),
      label = "clearMenuContainerColor",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val swipeState = rememberSwipeDownDismissState(dismissThreshold = 48.dp, onDismiss = onCancel)
  val menuShape = RoundedCornerShape(22.dp)
  Surface(
    shape = menuShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(196.dp)
        .applySwipeDownDismiss(swipeState)
        .testTag("overlay_clear_confirm_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
        )
          .background(containerColor)
          .swipeDownDismissHandle(swipeState)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      PopupDragHandleBar(width = 30.dp, verticalPadding = 2.dp)
      Text(
        text = stringResource(R.string.clear_confirm_title),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val noInteraction = remember { MutableInteractionSource() }
        val noTactile = rememberTactileMotion(noInteraction, pressedScale = 0.92f)
        OutlinedButton(
          onClick = {
            noTactile.triggerClickBounce()
            onCancel()
          },
          interactionSource = noInteraction,
          shape = CircleShape,
          border = BorderStroke(1.dp, borderColor),
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.onSurface
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier =
            Modifier.weight(1f)
              .height(38.dp)
              .tactileScale(noTactile)
              .testTag("overlay_clear_no_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Box(modifier = Modifier.width(4.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.action_no),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
        val yesInteraction = remember { MutableInteractionSource() }
        val yesTactile = rememberTactileMotion(yesInteraction, pressedScale = 0.92f)
        Button(
          onClick = {
            yesTactile.triggerClickBounce()
            onConfirmClear()
          },
          interactionSource = yesInteraction,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier =
            Modifier.weight(1f)
              .height(38.dp)
              .tactileScale(yesTactile)
              .testTag("overlay_clear_yes_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Box(modifier = Modifier.width(4.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.action_yes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
      }
    }
  }
}

internal fun vibrateWithFallback(
  vibrator: Vibrator,
  kind: GestureFeedbackKind,
  action: GestureAction,
  sdkInt: Int = Build.VERSION.SDK_INT,
) {
  if (sdkInt >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val effectId =
      when {
        kind == GestureFeedbackKind.HOLD_CHORD ||
          action == GestureAction.CLEAR_CANVAS ||
          action == GestureAction.CLOSE_OVERLAY -> VibrationEffect.EFFECT_HEAVY_CLICK
        kind == GestureFeedbackKind.PINCH_IN ||
          kind == GestureFeedbackKind.PINCH_OUT ||
          kind == GestureFeedbackKind.SWIPE_VERTICAL -> VibrationEffect.EFFECT_CLICK
        else -> VibrationEffect.EFFECT_TICK
      }
    vibrator.vibrate(VibrationEffect.createPredefined(effectId))
  } else {
    val durationMs =
      if (kind == GestureFeedbackKind.HOLD_CHORD || action == GestureAction.CLEAR_CANVAS) {
        28L
      } else {
        18L
      }
    if (sdkInt >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      vibrator.vibrate(
        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
      )
    } else {
      @Suppress("DEPRECATION") vibrator.vibrate(durationMs)
    }
  }
}
