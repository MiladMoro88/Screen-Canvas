package com.sc.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sc.BuildConfig
import com.sc.R
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.FreeCanvasHost
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.components.AnimatedColorPickerModal
import com.sc.ui.components.GestureConfiguratorModal
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.watercanvas.WaterCanvasAudio
import com.sc.watercanvas.WaterCanvasHost
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScreenCanvasScreen(
  uiState: DrawingUiState,
  hasOverlayPermission: Boolean,
  onRequestOverlayPermission: () -> Unit,
  onToggleOverlay: () -> Unit,
  onSelectDirection: (OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
  onSelectSize: (OverlaySize) -> Unit,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  onBrushSizeChange: (Float) -> Unit,
  onHighlightSizeChange: (Float) -> Unit,
  onHighlightOpacityChange: (Int) -> Unit,
  onUpdatePaletteColor: (Int, Color) -> Unit,
  onResetPaletteColor: (Int) -> Unit,
  onUpdateHighlightPaletteColor: (Int, Color) -> Unit,
  onResetHighlightPaletteColor: (Int) -> Unit,
  onToggleStrokeEraser: (Boolean) -> Unit = {},
  onEraserSizeChange: (Float) -> Unit = {},
  onSaveGestureBindings: (Map<GestureTrigger, GestureAction>) -> Unit = {},
  onToggleShapeAutoCorrection: (Boolean) -> Unit = {},
  onToggleDisableBlur: (Boolean) -> Unit = {},
  onUnlockEasterEgg: () -> Unit = {},
  onToggleEasterEgg: (Boolean) -> Unit = {},
  onForgetEasterEgg: () -> Unit = {},
  onResetAllSettings: () -> Unit = {},
  onStopActiveOverlay: () -> Unit = {},
  openFreeCanvasShortcutTrigger: Int = 0,
  freeCanvasUiState: FreeCanvasUiState = FreeCanvasUiState(),
  freeCanvasRepository: FreeCanvasRepository? = null,
  waterCanvasUiState: WaterCanvasUiState = WaterCanvasUiState(),
  waterCanvasRepository: WaterCanvasRepository? = null,
) {
  var editingPaletteTarget by remember { mutableStateOf<PaletteEditTarget?>(null) }
  var showGestureConfigurator by remember { mutableStateOf(false) }
  var showResetConfirm by remember { mutableStateOf(false) }
  var showForgetEasterEggConfirm by remember { mutableStateOf(false) }
  val gestureModalVisibleState = remember { MutableTransitionState(false) }
  val colorPickerVisibleState = remember { MutableTransitionState(false) }
  val resetConfirmVisibleState = remember { MutableTransitionState(false) }
  val forgetConfirmVisibleState = remember { MutableTransitionState(false) }
  gestureModalVisibleState.targetState = showGestureConfigurator
  colorPickerVisibleState.targetState = editingPaletteTarget != null
  resetConfirmVisibleState.targetState = showResetConfirm
  forgetConfirmVisibleState.targetState = showForgetEasterEggConfirm

  val effectiveFreeCanvasRepo =
    freeCanvasRepository ?: remember { FreeCanvasRepository.createForTesting() }
  val effectiveWaterCanvasRepo =
    waterCanvasRepository ?: remember { WaterCanvasRepository.createForTesting() }
  val systemDarkTheme = isSystemInDarkTheme()
  LaunchedEffect(systemDarkTheme, effectiveFreeCanvasRepo) {
    effectiveFreeCanvasRepo.updateSystemDarkTheme(systemDarkTheme)
  }
  val collectedFreeCanvasState by effectiveFreeCanvasRepo.state.collectAsStateWithLifecycle()
  val activeFreeCanvasState =
    if (freeCanvasRepository != null) freeCanvasUiState else collectedFreeCanvasState
  val collectedWaterCanvasState by effectiveWaterCanvasRepo.state.collectAsStateWithLifecycle()
  val activeWaterCanvasState =
    if (waterCanvasRepository != null) waterCanvasUiState else collectedWaterCanvasState
  var freeCanvasVisible by rememberSaveable { mutableStateOf(false) }
  var waterCanvasVisible by rememberSaveable { mutableStateOf(false) }
  var waterCanvasLaunching by remember { mutableStateOf(false) }
  var waterCanvasClosing by remember { mutableStateOf(false) }
  var morphToWaterCanvas by remember { mutableStateOf(false) }
  var freeCanvasOpenDirectToken by rememberSaveable { mutableIntStateOf(0) }
  var handledShortcutTrigger by rememberSaveable { mutableIntStateOf(0) }
  var freeCanvasButtonBounds by remember { mutableStateOf<Rect?>(null) }

  val context = LocalContext.current
  val view = LocalView.current
  val density = LocalDensity.current
  val animScope = rememberCoroutineScope()

  val triggerThresholdPx = with(density) { 92.dp.toPx() }
  val maxRawPullPx = with(density) { 340.dp.toPx() }
  val maxBayHeightDp = 164.dp
  val maxBayHeightPx = with(density) { maxBayHeightDp.toPx() }
  val stiffnessPullPx = with(density) { 180.dp.toPx() }

  val overscrollMotion =
    remember(triggerThresholdPx, maxRawPullPx, maxBayHeightPx, stiffnessPullPx) {
      OverscrollMotionState(
        triggerThresholdPx = triggerThresholdPx,
        maxRawPullPx = maxRawPullPx,
        maxBayHeightPx = maxBayHeightPx,
        stiffnessPullPx = stiffnessPullPx,
      )
    }

  val easterEggActive = uiState.easterEggDiscovered && uiState.easterEggEnabled
  var versionTapCount by remember(uiState.easterEggDiscovered) { mutableIntStateOf(0) }
  var lastVersionTapElapsedMs by remember(uiState.easterEggDiscovered) { mutableLongStateOf(0L) }
  var activeEasterEggToast by remember { mutableStateOf<Toast?>(null) }

  val showWaterCanvasLayer =
    (easterEggActive && overscrollMotion.hasOverscrollPull) ||
      waterCanvasVisible ||
      waterCanvasLaunching ||
      waterCanvasClosing
  val waterCanvasInteractive = waterCanvasVisible && !waterCanvasLaunching && !waterCanvasClosing
  val isWaterPredictiveBacking =
    waterCanvasInteractive && overscrollMotion.predictiveBackAnim.value > 0.001f

  LaunchedEffect(openFreeCanvasShortcutTrigger) {
    if (openFreeCanvasShortcutTrigger > handledShortcutTrigger) {
      handledShortcutTrigger = openFreeCanvasShortcutTrigger
      onStopActiveOverlay()
      freeCanvasOpenDirectToken++
      freeCanvasVisible = true
    }
  }

  val mainScrollState = rememberScrollState()
  var headerHeightPx by remember { mutableIntStateOf(0) }
  val defaultTopBarTriggerPx = with(density) { 150.dp.toPx() }
  val topBarReservePx = with(density) { 84.dp.toPx() }
  val showStickyTopBar by remember(mainScrollState, headerHeightPx, defaultTopBarTriggerPx) {
    derivedStateOf {
      val threshold =
        if (headerHeightPx > 0) headerHeightPx * 0.80f else defaultTopBarTriggerPx
      mainScrollState.value.toFloat() >= threshold
    }
  }
  val stickyTopBarVisibleState = remember { MutableTransitionState(false) }
  stickyTopBarVisibleState.targetState = showStickyTopBar

  val gestureModalActive =
    gestureModalVisibleState.currentState || gestureModalVisibleState.targetState
  val colorPickerActive =
    colorPickerVisibleState.currentState || colorPickerVisibleState.targetState
  val resetConfirmActive =
    resetConfirmVisibleState.currentState || resetConfirmVisibleState.targetState
  val forgetConfirmActive =
    forgetConfirmVisibleState.currentState || forgetConfirmVisibleState.targetState
  val stickyTopBarActive =
    stickyTopBarVisibleState.currentState || stickyTopBarVisibleState.targetState
  val modalConsumerRefreshRunning =
    !uiState.disableBlur &&
      ((gestureModalVisibleState.currentState != gestureModalVisibleState.targetState) ||
        (colorPickerVisibleState.currentState != colorPickerVisibleState.targetState) ||
        (resetConfirmVisibleState.currentState != resetConfirmVisibleState.targetState) ||
        (forgetConfirmVisibleState.currentState != forgetConfirmVisibleState.targetState) ||
        (stickyTopBarVisibleState.currentState != stickyTopBarVisibleState.targetState))

  val captureScreenForOverlayChrome =
    !uiState.disableBlur &&
      (gestureModalActive ||
        colorPickerActive ||
        resetConfirmActive ||
        forgetConfirmActive ||
        stickyTopBarActive ||
        waterCanvasLaunching ||
        waterCanvasClosing ||
        isWaterPredictiveBacking)
  var backdropRequested by remember(uiState.disableBlur) { mutableStateOf(false) }
  if (captureScreenForOverlayChrome && !backdropRequested) {
    backdropRequested = true
  }
  val screenBackdrop =
    if (backdropRequested) rememberBackdropCaptureState() else null

  LaunchedEffect(modalConsumerRefreshRunning, screenBackdrop) {
    if (modalConsumerRefreshRunning && screenBackdrop != null) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  val backgroundColor = MaterialTheme.colorScheme.background
  val surfaceContainerLowColor = MaterialTheme.colorScheme.surfaceContainerLow
  val screenGradientBrush =
    remember(backgroundColor, surfaceContainerLowColor) {
      Brush.verticalGradient(colors = listOf(backgroundColor, surfaceContainerLowColor))
    }
  val onClickBrushPaletteSlot = remember {
    { slotIndex: Int -> editingPaletteTarget = PaletteEditTarget.Brush(slotIndex) }
  }
  val onClickHighlightPaletteSlot = remember {
    { slotIndex: Int -> editingPaletteTarget = PaletteEditTarget.Highlight(slotIndex) }
  }
  val onOpenGestureConfigurator = remember { { showGestureConfigurator = true } }
  var rootHeightPx by remember { mutableIntStateOf(0) }

  LaunchedEffect(easterEggActive) {
    if (!easterEggActive) {
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.releaseReturnAnim.snapTo(0f)
    }
  }

  LaunchedEffect(overscrollMotion.releaseReturnSeq) {
    if (overscrollMotion.releaseReturnSeq > 0) {
      val startPull = overscrollMotion.pullRawPx.floatValue.coerceAtLeast(0f)
      if (
        startPull > 0.5f &&
          !overscrollMotion.isUserDraggingPullFlag &&
          !waterCanvasLaunching
      ) {
        overscrollMotion.releaseReturnAnim.snapTo(startPull)
        overscrollMotion.releaseReturnAnim.animateTo(
          targetValue = 0f,
          animationSpec =
            spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        ) {
          if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
            overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
          }
        }
      }
      if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
        overscrollMotion.pullRawPx.floatValue = 0f
      }
    }
  }

  LaunchedEffect(overscrollMotion.flingPeekSeq) {
    if (overscrollMotion.flingPeekSeq > 0) {
      val velMag = overscrollMotion.pendingFlingPeekVelocityY.coerceAtLeast(0f)
      val peekTarget = (velMag * 0.024f).coerceIn(12f, triggerThresholdPx * 0.62f)
      if (
        !overscrollMotion.isUserDraggingPullFlag &&
          !waterCanvasLaunching &&
          !waterCanvasClosing &&
          !waterCanvasVisible &&
          easterEggActive
      ) {
        overscrollMotion.releaseReturnAnim.snapTo(overscrollMotion.pullRawPx.floatValue)
        overscrollMotion.releaseReturnAnim.animateTo(
          targetValue = peekTarget,
          animationSpec = tween(durationMillis = 120, easing = LinearOutSlowInEasing),
        ) {
          if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
            overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
          }
        }
        if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
          overscrollMotion.releaseReturnAnim.animateTo(
            targetValue = 0f,
            animationSpec =
              spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
          ) {
            if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
              overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
            }
          }
          if (!overscrollMotion.isUserDraggingPullFlag && !waterCanvasLaunching) {
            overscrollMotion.pullRawPx.floatValue = 0f
          }
        }
      }
    }
  }

  val handlePullRelease: () -> Unit = {
    val activePull = overscrollMotion.pullRawPx.floatValue
    val wasReady = overscrollMotion.isEggReady || activePull >= triggerThresholdPx
    if (
      wasReady &&
        easterEggActive &&
        !waterCanvasLaunching &&
        !waterCanvasClosing &&
        !waterCanvasVisible
    ) {
      overscrollMotion.isUserDraggingPullFlag = false
      onStopActiveOverlay()
      waterCanvasLaunching = true
    } else if (overscrollMotion.isUserDraggingPullFlag || (activePull > 0.5f && !overscrollMotion.releaseReturnAnim.isRunning)) {
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.releaseReturnSeq++
    } else {
      overscrollMotion.isUserDraggingPullFlag = false
    }
  }

  val latestEasterEggActive by rememberUpdatedState(easterEggActive)
  val latestWaterLaunching by rememberUpdatedState(waterCanvasLaunching)
  val latestWaterClosing by rememberUpdatedState(waterCanvasClosing)
  val latestWaterVisible by rememberUpdatedState(waterCanvasVisible)
  val latestHandlePullRelease by rememberUpdatedState(handlePullRelease)
  val latestShowStickyTopBar by rememberUpdatedState(showStickyTopBar)

  LaunchedEffect(waterCanvasLaunching) {
    if (waterCanvasLaunching) {
      morphToWaterCanvas = true
      WaterCanvasAudio.setPredictiveBackProgress(0f)
      overscrollMotion.predictiveBackAnim.snapTo(0f)
      overscrollMotion.topBarWaterBlendAnim.snapTo(0f)
      val barFadeJob = launch {
        if (latestShowStickyTopBar) {
          overscrollMotion.launchBarFadeAnim.snapTo(1f)
        } else {
          overscrollMotion.launchBarFadeAnim.snapTo(0f)
          overscrollMotion.launchBarFadeAnim.animateTo(
            targetValue = 1f,
            animationSpec =
              tween(durationMillis = WATER_LAUNCH_BAR_FADE_MS, easing = LinearOutSlowInEasing),
          )
        }
      }
      val barMorphJob = launch {
        overscrollMotion.topBarWaterBlendAnim.animateTo(
          targetValue = 1f,
          animationSpec =
            tween(durationMillis = WATER_LAUNCH_MORPH_MS, easing = FastOutSlowInEasing),
        )
      }
      overscrollMotion.slideUpAnim.animateTo(
        targetValue = 1f,
        animationSpec =
          tween(durationMillis = WATER_LAUNCH_SLIDE_MS, easing = WaterCanvasSlideEasing),
      )
      barFadeJob.join()
      barMorphJob.join()
      waterCanvasVisible = true
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.releaseReturnAnim.snapTo(0f)
      overscrollMotion.isEggReady = false
      waterCanvasLaunching = false
    }
  }

  LaunchedEffect(waterCanvasClosing) {
    if (waterCanvasClosing) {
      val backStart = overscrollMotion.predictiveBackAnim.value.coerceIn(0f, 1f)
      val initialSlide =
        if (backStart > 0.001f) (1f - backStart * WATER_PREDICTIVE_BACK_SLIDE_FACTOR).coerceIn(0f, 1f)
        else 1f
      val initialBlend =
        if (backStart > 0.001f) waterTopBarMorphBlend(backStart)
        else 1f
      overscrollMotion.predictiveBackAnim.snapTo(0f)
      overscrollMotion.topBarWaterBlendAnim.snapTo(initialBlend)
      overscrollMotion.closeBarFadeAnim.snapTo(1f)
      overscrollMotion.slideUpAnim.snapTo(initialSlide)
      val remainingMorphMs = (WATER_CLOSE_MORPH_MS * initialBlend).roundToInt().coerceAtLeast(1)
      val remainingSlideMs =
        (WATER_CLOSE_SLIDE_MS * initialSlide).roundToInt().coerceAtLeast(
          if (initialSlide <= 0.02f) 1 else 100
        )
      val barMorphJob = launch {
        if (initialBlend > 0.001f) {
          overscrollMotion.topBarWaterBlendAnim.animateTo(
            targetValue = 0f,
            animationSpec =
              tween(durationMillis = remainingMorphMs, easing = FastOutSlowInEasing),
          )
        }
      }
      val barFadeJob = launch {
        delay((WATER_CLOSE_BAR_FADE_DELAY_MS * initialSlide).toLong())
        if (!latestShowStickyTopBar) {
          overscrollMotion.closeBarFadeAnim.animateTo(
            targetValue = 0f,
            animationSpec =
              tween(durationMillis = WATER_CLOSE_BAR_FADE_MS, easing = FastOutSlowInEasing),
          )
        }
      }
      overscrollMotion.slideUpAnim.animateTo(
        targetValue = 0f,
        animationSpec =
          tween(durationMillis = remainingSlideMs, easing = WaterCanvasSlideEasing),
      )
      barMorphJob.join()
      barFadeJob.join()
      morphToWaterCanvas = false
      waterCanvasVisible = false
      waterCanvasClosing = false
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.closeBarFadeAnim.snapTo(1f)
    }
  }

  val easterEggNestedScroll =
    remember(overscrollMotion, view) {
      createEasterEggNestedScrollConnection(
        motion = overscrollMotion,
        view = view,
        isEnabledProvider = {
          latestEasterEggActive &&
            !latestWaterLaunching &&
            !latestWaterClosing &&
            !latestWaterVisible
        },
        onHandleRelease = { latestHandlePullRelease() },
      )
    }

  val stageScrollOffsetProvider =
    remember(mainScrollState, overscrollMotion) {
      {
        val safeRoot = rootHeightPx.takeIf { it > 0 }?.toFloat() ?: 1800f
        mainScrollState.value - overscrollMotion.menuTranslationY(safeRoot).roundToInt()
      }
    }

  Surface(
    color = backgroundColor,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .onSizeChanged { rootHeightPx = it.height },
    ) {
      val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
      val stickyTopBringIntoViewSpec =
        remember(defaultBringIntoViewSpec, topBarReservePx) {
          object : BringIntoViewSpec {
            override fun calculateScrollDistance(
              offset: Float,
              size: Float,
              containerSize: Float,
            ): Float {
              val trailing = offset + size
              return when {
                offset < 0f && trailing > containerSize -> 0f
                offset < topBarReservePx -> {
                  val shifted = offset - topBarReservePx
                  if (trailing - shifted <= containerSize) shifted
                  else defaultBringIntoViewSpec.calculateScrollDistance(offset, size, containerSize)
                }
                trailing > containerSize -> trailing - containerSize
                else -> 0f
              }
            }
          }
        }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .captureBackdrop(
              state = screenBackdrop,
              active = captureScreenForOverlayChrome,
              scrollOffsetProvider = stageScrollOffsetProvider,
            ),
      ) {
        if (showWaterCanvasLayer) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .zIndex(if (waterCanvasInteractive && !isWaterPredictiveBacking) 2f else 0f)
                .graphicsLayer {
                  val overlayFrac =
                    overscrollMotion.backdropOverlayFraction(
                      isLaunching = waterCanvasLaunching,
                      isClosing = waterCanvasClosing,
                      isSettledVisible = waterCanvasInteractive,
                    )
                  applyWaterBackdropBlur(
                    disableBlur = uiState.disableBlur,
                    backdropFraction = overlayFrac,
                  )
                },
          ) {
            val activeWaterBackProgress =
              if (waterCanvasInteractive) overscrollMotion.predictiveBackAnim.value.coerceIn(0f, 1f)
              else 0f
            LaunchedEffect(waterCanvasInteractive, activeWaterBackProgress) {
              if (waterCanvasInteractive) {
                WaterCanvasAudio.setPredictiveBackProgress(activeWaterBackProgress)
              }
            }
            WaterCanvasHost(
              visible = true,
              disableBlur = uiState.disableBlur,
              animateHostVisibility = false,
              externalTopBarActive = !waterCanvasInteractive || isWaterPredictiveBacking,
              introAllowed = waterCanvasInteractive,
              musicActive = (waterCanvasVisible || waterCanvasLaunching) && !waterCanvasClosing,
              repository = effectiveWaterCanvasRepo,
              onRequestClose = {
                if (!waterCanvasClosing && !waterCanvasLaunching) {
                  waterCanvasClosing = true
                }
              },
              onPredictiveBackProgress = { p ->
                WaterCanvasAudio.setPredictiveBackProgress(p)
                animScope.launch { overscrollMotion.predictiveBackAnim.snapTo(p) }
              },
              onPredictiveBackCancel = {
                animScope.launch {
                  overscrollMotion.predictiveBackAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 210, easing = WaterCanvasSlideEasing),
                  )
                }
              },
              modifier = Modifier.fillMaxSize(),
            )
          }

          if (!waterCanvasInteractive || isWaterPredictiveBacking) {
            WaterBackdropOverlayScrim(
              motion = overscrollMotion,
              fractionProvider = {
                overscrollMotion.backdropOverlayFraction(
                  isLaunching = waterCanvasLaunching,
                  isClosing = waterCanvasClosing,
                  isSettledVisible = waterCanvasInteractive,
                )
              },
              modifier = Modifier.zIndex(0.25f),
            )
          }
        }

        if (
          !waterCanvasClosing &&
            !waterCanvasVisible &&
            ((easterEggActive && overscrollMotion.hasOverscrollPull) || waterCanvasLaunching)
        ) {
          EasterEggOverscrollBay(
            motion = overscrollMotion,
            eggReady = overscrollMotion.isEggReady || waterCanvasLaunching,
            maxBayHeightDp = maxBayHeightDp,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(0.5f),
          )
        }

        // Disable platform stretch overscroll when easterEggActive so Android EdgeEffect never
        // swallows bottom drag deltas/fling velocity or locks scrolling after release.
        val activeOverscrollConfig =
          if (easterEggActive) null else LocalOverscrollConfiguration.current
        val isWaterTransitionRunning = waterCanvasVisible || waterCanvasLaunching || waterCanvasClosing

        CompositionLocalProvider(
          LocalBringIntoViewSpec provides stickyTopBringIntoViewSpec,
          LocalOverscrollConfiguration provides activeOverscrollConfig,
        ) {
          BoxWithConstraints(
            modifier =
              Modifier.fillMaxSize()
                .zIndex(if (waterCanvasInteractive && !isWaterPredictiveBacking) 0f else 1f)
                .graphicsLayer {
                  alpha = if (waterCanvasInteractive && !isWaterPredictiveBacking) 0f else 1f
                }
                .pointerInput(easterEggActive) {
                  if (!easterEggActive) return@pointerInput
                  awaitPointerEventScope {
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Final)
                      if (
                        !event.changes.any { it.pressed } &&
                          (overscrollMotion.pullRawPx.floatValue > 0.5f ||
                            overscrollMotion.isUserDraggingPullFlag)
                      ) {
                        latestHandlePullRelease()
                      }
                    }
                  }
                }
                .nestedScroll(easterEggNestedScroll)
                .verticalScroll(mainScrollState, enabled = !isWaterTransitionRunning),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = maxHeight)
                  .graphicsLayer {
                    val safeRoot = rootHeightPx.takeIf { it > 0 }?.toFloat() ?: 1800f
                    translationY = overscrollMotion.menuTranslationY(safeRoot)
                  }
                  .background(screenGradientBrush)
                  .statusBarsPadding()
                  .navigationBarsPadding()
                  .padding(horizontal = 10.dp, vertical = 18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              Column(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
              ) {
                StudioHeaderCard(
                  isOverlayActive = uiState.isOverlayActive,
                  hasOverlayPermission = hasOverlayPermission,
                  morphToWaterCanvas = morphToWaterCanvas,
                  onToggleOverlay = onToggleOverlay,
                  onRequestOverlayPermission = onRequestOverlayPermission,
                  onOpenFreeCanvas = {
                    onStopActiveOverlay()
                    freeCanvasVisible = true
                  },
                  onFreeCanvasBoundsChanged = { freeCanvasButtonBounds = it },
                  modifier = Modifier.onSizeChanged { headerHeightPx = it.height },
                )

                OverlayPermissionCard(
                  visible = !hasOverlayPermission,
                  onRequestOverlayPermission = onRequestOverlayPermission,
                )

                SettingsContainerCard(
                  uiState = uiState,
                  onToggleDisableBlur = onToggleDisableBlur,
                  onToggleEasterEgg = onToggleEasterEgg,
                  onSelectDirection = onSelectDirection,
                  onToggleHorizontalLtr = onToggleHorizontalLtr,
                  onSelectSize = onSelectSize,
                  onSelectTransparency = onSelectTransparency,
                  onBrushSizeChange = onBrushSizeChange,
                  onHighlightSizeChange = onHighlightSizeChange,
                  onHighlightOpacityChange = onHighlightOpacityChange,
                  onClickBrushPaletteSlot = onClickBrushPaletteSlot,
                  onClickHighlightPaletteSlot = onClickHighlightPaletteSlot,
                  onEraserSizeChange = onEraserSizeChange,
                  onToggleStrokeEraser = onToggleStrokeEraser,
                  onOpenGestureConfigurator = onOpenGestureConfigurator,
                  onToggleShapeAutoCorrection = onToggleShapeAutoCorrection,
                  onClickResetSettings = { showResetConfirm = true },
                )

                OverlayGestureGuideCard(gestureBindings = uiState.gestureBindings)

                VersionLabelPillButton(
                  versionName = BuildConfig.VERSION_NAME,
                  easterEggDiscovered = uiState.easterEggDiscovered,
                  canForgetEasterEgg = uiState.easterEggDiscovered,
                  onClickUnlock = {
                    if (!uiState.easterEggDiscovered) {
                      val now = SystemClock.elapsedRealtime()
                      val nextCount =
                        if (
                          lastVersionTapElapsedMs > 0L &&
                            now - lastVersionTapElapsedMs > 3_500L
                        ) {
                          1
                        } else {
                          versionTapCount + 1
                        }
                      lastVersionTapElapsedMs = now
                      versionTapCount = nextCount
                      when {
                        nextCount in 4..6 -> {
                          val stepsAway = 7 - nextCount
                          val message =
                            if (stepsAway == 1) {
                              context.getString(R.string.easter_egg_steps_away_singular)
                            } else {
                              context.getString(R.string.easter_egg_steps_away_plural, stepsAway)
                            }
                          activeEasterEggToast?.cancel()
                          activeEasterEggToast =
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).also { it.show() }
                        }
                        nextCount >= 7 -> {
                          versionTapCount = 0
                          lastVersionTapElapsedMs = 0L
                          activeEasterEggToast?.cancel()
                          activeEasterEggToast =
                            Toast.makeText(
                                context,
                                context.getString(R.string.easter_egg_unlocked_toast),
                                Toast.LENGTH_SHORT,
                              )
                              .also { it.show() }
                          onUnlockEasterEgg()
                        }
                      }
                    }
                  },
                  onLongPressForget = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showForgetEasterEggConfirm = true
                  },
                )
              }
            }
          }
        }
      }

      if (!waterCanvasInteractive || isWaterPredictiveBacking) {
        if (waterCanvasLaunching || waterCanvasClosing || isWaterPredictiveBacking) {
          Box(
            modifier =
              Modifier.align(Alignment.TopCenter)
                .zIndex(3f)
                .graphicsLayer {
                  alpha =
                    when {
                      isWaterPredictiveBacking -> 1f
                      waterCanvasLaunching -> overscrollMotion.launchBarFadeAnim.value
                      else -> overscrollMotion.closeBarFadeAnim.value
                    }
                },
          ) {
            ScrolledTopAppBar(
              isOverlayActive = uiState.isOverlayActive,
              hasOverlayPermission = hasOverlayPermission,
              disableBlur = uiState.disableBlur,
              waterMorphActive = true,
              waterBlendProvider = {
                if (isWaterPredictiveBacking) {
                  waterTopBarMorphBlend(overscrollMotion.predictiveBackAnim.value)
                } else {
                  overscrollMotion.topBarWaterBlendAnim.value
                }
              },
              waterLevelNumber = activeWaterCanvasState.levelNumber,
              waterScore = activeWaterCanvasState.score,
              screenBackdrop = screenBackdrop,
              scrollOffsetProvider = stageScrollOffsetProvider,
              onToggleOverlay = onToggleOverlay,
              onRequestOverlayPermission = onRequestOverlayPermission,
            )
          }
        } else {
          AnimatedVisibility(
            visibleState = stickyTopBarVisibleState,
            enter =
              slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(durationMillis = 260, easing = StickyBarDecelerateEasing),
              ) + fadeIn(tween(durationMillis = 200, easing = LinearOutSlowInEasing)),
            exit =
              slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(durationMillis = 200, easing = StickyBarAccelerateEasing),
              ) + fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopCenter).zIndex(3f),
          ) {
            ScrolledTopAppBar(
              isOverlayActive = uiState.isOverlayActive,
              hasOverlayPermission = hasOverlayPermission,
              disableBlur = uiState.disableBlur,
              waterMorphActive = false,
              waterLevelNumber = activeWaterCanvasState.levelNumber,
              waterScore = activeWaterCanvasState.score,
              screenBackdrop = screenBackdrop,
              scrollOffsetProvider = stageScrollOffsetProvider,
              onToggleOverlay = onToggleOverlay,
              onRequestOverlayPermission = onRequestOverlayPermission,
            )
          }
        }
      }

      if (colorPickerActive) {
        AnimatedColorPickerModal(
          editingTarget = editingPaletteTarget,
          visibleState = colorPickerVisibleState,
          brushPaletteColors = uiState.paletteColors,
          highlightPaletteColors = uiState.highlightPaletteColors,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { editingPaletteTarget = null },
          onApplyColor = { target, color ->
            when (target) {
              is PaletteEditTarget.Brush -> onUpdatePaletteColor(target.slotIndex, color)
              is PaletteEditTarget.Highlight ->
                onUpdateHighlightPaletteColor(target.slotIndex, color)
              is PaletteEditTarget.CanvasBackground,
              is PaletteEditTarget.TextPalette,
              is PaletteEditTarget.PlacedTextCustom,
              is PaletteEditTarget.WaterBrushCustom -> Unit
            }
          },
          onResetColor = { target ->
            when (target) {
              is PaletteEditTarget.Brush -> onResetPaletteColor(target.slotIndex)
              is PaletteEditTarget.Highlight -> onResetHighlightPaletteColor(target.slotIndex)
              is PaletteEditTarget.CanvasBackground,
              is PaletteEditTarget.TextPalette,
              is PaletteEditTarget.PlacedTextCustom,
              is PaletteEditTarget.WaterBrushCustom -> Unit
            }
          },
        )
      }

      if (gestureModalActive) {
        GestureConfiguratorModal(
          visible = showGestureConfigurator,
          visibleState = gestureModalVisibleState,
          savedBindings = uiState.gestureBindings,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showGestureConfigurator = false },
          onSave = onSaveGestureBindings,
        )
      }

      if (resetConfirmActive) {
        ResetSettingsConfirmModal(
          visible = showResetConfirm,
          visibleState = resetConfirmVisibleState,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showResetConfirm = false },
          onConfirmReset = {
            onResetAllSettings()
            effectiveFreeCanvasRepo.resetAllSettings()
            showResetConfirm = false
          },
        )
      }

      if (forgetConfirmActive) {
        ForgetEasterEggConfirmModal(
          visible = showForgetEasterEggConfirm,
          visibleState = forgetConfirmVisibleState,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showForgetEasterEggConfirm = false },
          onConfirmForget = {
            onForgetEasterEgg()
            effectiveWaterCanvasRepo.forgetAndResetProgress()
            showForgetEasterEggConfirm = false
          },
        )
      }

      FreeCanvasHost(
        visible = freeCanvasVisible,
        originBoundsInRoot = freeCanvasButtonBounds,
        uiState = activeFreeCanvasState,
        disableBlur = uiState.disableBlur,
        openDirectlyToken = freeCanvasOpenDirectToken,
        repository = effectiveFreeCanvasRepo,
        onRequestClose = { freeCanvasVisible = false },
      )
    }
  }
}
