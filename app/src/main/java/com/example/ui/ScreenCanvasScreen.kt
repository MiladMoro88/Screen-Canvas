package com.example.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.drawing.DrawingUiState
import com.example.drawing.GestureAction
import com.example.drawing.GestureTrigger
import com.example.drawing.OverlayDirection
import com.example.drawing.OverlaySize
import com.example.drawing.OverlayTransparency
import com.example.freecanvas.FreeCanvasHost
import com.example.freecanvas.FreeCanvasRepository
import com.example.freecanvas.FreeCanvasUiState
import com.example.ui.components.AnimatedColorPickerModal
import com.example.ui.components.AppHaptics
import com.example.ui.components.BrushPaletteSection
import com.example.ui.components.BrushSizeSection
import com.example.ui.components.EraserSizeSection
import com.example.ui.components.GestureConfiguratorModal
import com.example.ui.components.GesturesSection
import com.example.ui.components.HighlightOpacitySection
import com.example.ui.components.HighlightPaletteSection
import com.example.ui.components.HighlightSizeSection
import com.example.ui.components.OverlayDirectionSection
import com.example.ui.components.OverlaySizeSection
import com.example.ui.components.OverlayTransparencySection
import com.example.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.example.ui.components.PaletteEditTarget
import com.example.ui.components.PopupDragHandleBar
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsGroupBox
import com.example.ui.components.SettingsGroupIconAnim
import com.example.ui.components.SettingsToggleCard
import com.example.ui.components.ShapeAutoCorrectionSection
import com.example.ui.components.SingleLineAutoSizeText
import com.example.ui.components.StrokeEraserSection
import com.example.ui.components.captureBackdrop
import com.example.ui.components.iconForGestureAction
import com.example.ui.components.iconForGestureTrigger
import com.example.ui.components.liveBackdropBlur
import com.example.ui.components.rememberBackdropCaptureState
import com.example.ui.components.rememberSwipeDownDismissState
import com.example.ui.components.rememberTactileMotion
import com.example.ui.components.swipeDownDismissHandle
import com.example.ui.components.tactileScale
import com.example.ui.theme.OverlayStatusActiveBgDark
import com.example.ui.theme.OverlayStatusActiveBgLight
import com.example.ui.theme.OverlayStatusActiveBorderDark
import com.example.ui.theme.OverlayStatusActiveBorderLight
import com.example.ui.theme.OverlayStatusActiveDotDark
import com.example.ui.theme.OverlayStatusActiveDotLight
import com.example.ui.theme.OverlayStatusActiveTextDark
import com.example.ui.theme.OverlayStatusActiveTextLight
import com.example.ui.theme.OverlayStatusInactiveBgDark
import com.example.ui.theme.OverlayStatusInactiveBgLight
import com.example.ui.theme.OverlayStatusInactiveBorderDark
import com.example.ui.theme.OverlayStatusInactiveBorderLight
import com.example.ui.theme.OverlayStatusInactiveDotDark
import com.example.ui.theme.OverlayStatusInactiveDotLight
import com.example.ui.theme.OverlayStatusInactiveTextDark
import com.example.ui.theme.OverlayStatusInactiveTextLight
import com.example.watercanvas.WaterCanvasHost
import com.example.watercanvas.WaterCanvasRepository
import com.example.watercanvas.WaterCanvasUiState
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun scrolledTopBarBackgroundAlpha(disableBlur: Boolean): Float =
  if (disableBlur) 1f else POPUP_BLUR_ACTIVE_ALPHA

private val StickyBarDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val StickyBarAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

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

  val showWaterCanvasLayer = waterCanvasVisible || waterCanvasLaunching || waterCanvasClosing
  val waterCanvasInteractive = waterCanvasVisible && !waterCanvasLaunching && !waterCanvasClosing

  // Easter egg states & bottom overscroll morph transition states
  val context = LocalContext.current
  val view = LocalView.current

  val easterEggActive = uiState.easterEggDiscovered && uiState.easterEggEnabled
  var versionTapCount by remember(uiState.easterEggDiscovered) { mutableIntStateOf(0) }
  var lastVersionTapElapsedMs by remember(uiState.easterEggDiscovered) { mutableLongStateOf(0L) }
  var activeEasterEggToast by remember { mutableStateOf<Toast?>(null) }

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
  val density = LocalDensity.current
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
        (stickyTopBarVisibleState.currentState != stickyTopBarVisibleState.targetState) ||
        waterCanvasLaunching ||
        waterCanvasClosing)

  val captureScreenForOverlayChrome =
    !uiState.disableBlur &&
      (gestureModalActive ||
        colorPickerActive ||
        resetConfirmActive ||
        forgetConfirmActive ||
        stickyTopBarActive ||
        waterCanvasLaunching ||
        waterCanvasClosing)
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
  val scrollOffsetProvider = remember(mainScrollState) { { mainScrollState.value } }
  val onClickBrushPaletteSlot = remember {
    { slotIndex: Int -> editingPaletteTarget = PaletteEditTarget.Brush(slotIndex) }
  }
  val onClickHighlightPaletteSlot = remember {
    { slotIndex: Int -> editingPaletteTarget = PaletteEditTarget.Highlight(slotIndex) }
  }
  val onOpenGestureConfigurator = remember { { showGestureConfigurator = true } }

  val triggerThresholdPx = with(density) { 92.dp.toPx() }
  val maxRawPullPx = with(density) { 340.dp.toPx() }
  val maxBayHeightPx = with(density) { 164.dp.toPx() }
  val stiffnessPullPx = with(density) { 180.dp.toPx() }

  // Single continuous pull value prevents 1-frame 0px jumps between drag and release animation
  var pullOffsetRawPx by remember { mutableFloatStateOf(0f) }
  var isUserDraggingPull by remember { mutableStateOf(false) }
  var isEggReady by remember { mutableStateOf(false) }
  var releaseReturnSeq by remember { mutableIntStateOf(0) }
  val releaseReturnAnim = remember { Animatable(0f) }
  val menuSlideUpProgress = remember { Animatable(0f) }
  val topBarWaterBlend = remember { Animatable(0f) }
  val launchBarFadeAlpha = remember { Animatable(1f) }
  val closeBarFadeAlpha = remember { Animatable(1f) }
  var rootHeightPx by remember { mutableIntStateOf(0) }

  val currentPullRaw = pullOffsetRawPx.coerceAtLeast(0f)
  val visualBayHeightPx =
    if (currentPullRaw <= 0.5f) 0f
    else maxBayHeightPx * (1f - exp(-currentPullRaw / stiffnessPullPx))

  LaunchedEffect(easterEggActive) {
    if (!easterEggActive) {
      pullOffsetRawPx = 0f
      isUserDraggingPull = false
      isEggReady = false
      releaseReturnAnim.snapTo(0f)
    }
  }

  LaunchedEffect(releaseReturnSeq) {
    if (releaseReturnSeq > 0) {
      val startPull = pullOffsetRawPx.coerceAtLeast(0f)
      if (startPull > 0.5f && !isUserDraggingPull && !waterCanvasLaunching) {
        releaseReturnAnim.snapTo(startPull)
        releaseReturnAnim.animateTo(
          targetValue = 0f,
          animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
        ) {
          if (!isUserDraggingPull && !waterCanvasLaunching) {
            pullOffsetRawPx = value.coerceAtLeast(0f)
          }
        }
      }
      if (!isUserDraggingPull && !waterCanvasLaunching) {
        pullOffsetRawPx = 0f
      }
    }
  }

  val handlePullRelease: () -> Unit = {
    val activePull = pullOffsetRawPx
    val wasReady = isEggReady || activePull >= triggerThresholdPx
    if (wasReady && easterEggActive && !waterCanvasLaunching && !waterCanvasClosing && !waterCanvasVisible) {
      isUserDraggingPull = false
      onStopActiveOverlay()
      waterCanvasLaunching = true
    } else if (activePull > 0f || isUserDraggingPull) {
      isUserDraggingPull = false
      isEggReady = false
      releaseReturnSeq++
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
      topBarWaterBlend.snapTo(0f)
      val barFadeJob = launch {
        if (latestShowStickyTopBar) {
          launchBarFadeAlpha.snapTo(1f)
        } else {
          launchBarFadeAlpha.snapTo(0f)
          launchBarFadeAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
          )
        }
      }
      val barMorphJob = launch {
        topBarWaterBlend.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        )
      }
      menuSlideUpProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 380, easing = StickyBarDecelerateEasing),
      )
      barFadeJob.join()
      barMorphJob.join()
      waterCanvasVisible = true
      pullOffsetRawPx = 0f
      releaseReturnAnim.snapTo(0f)
      isEggReady = false
      waterCanvasLaunching = false
    }
  }

  LaunchedEffect(waterCanvasClosing) {
    if (waterCanvasClosing) {
      topBarWaterBlend.snapTo(1f)
      closeBarFadeAlpha.snapTo(1f)
      menuSlideUpProgress.snapTo(1f)
      val barMorphJob = launch {
        topBarWaterBlend.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        )
      }
      val barFadeJob = launch {
        delay(140L)
        if (!latestShowStickyTopBar) {
          closeBarFadeAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
          )
        }
      }
      menuSlideUpProgress.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 380, easing = StickyBarDecelerateEasing),
      )
      barMorphJob.join()
      barFadeJob.join()
      morphToWaterCanvas = false
      waterCanvasVisible = false
      waterCanvasClosing = false
      closeBarFadeAlpha.snapTo(1f)
    }
  }

  val easterEggNestedScroll =
    remember(triggerThresholdPx, maxRawPullPx) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (
            !latestEasterEggActive ||
              latestWaterLaunching ||
              latestWaterClosing ||
              latestWaterVisible
          ) {
            return Offset.Zero
          }
          if (source == NestedScrollSource.UserInput && pullOffsetRawPx > 0f && available.y > 0f) {
            val consumedY = minOf(available.y, pullOffsetRawPx)
            pullOffsetRawPx = (pullOffsetRawPx - consumedY).coerceAtLeast(0f)
            isUserDraggingPull = true
            if (pullOffsetRawPx < triggerThresholdPx * 0.85f && isEggReady) {
              isEggReady = false
            }
            return Offset(0f, consumedY)
          }
          return Offset.Zero
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (
            !latestEasterEggActive ||
              latestWaterLaunching ||
              latestWaterClosing ||
              latestWaterVisible
          ) {
            return Offset.Zero
          }
          if (source == NestedScrollSource.UserInput && available.y < 0f) {
            pullOffsetRawPx = (pullOffsetRawPx - available.y).coerceIn(0f, maxRawPullPx)
            isUserDraggingPull = true
            if (pullOffsetRawPx >= triggerThresholdPx && !isEggReady) {
              isEggReady = true
              view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            return Offset(0f, available.y)
          }
          return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          if (pullOffsetRawPx > 0f || isUserDraggingPull) {
            latestHandlePullRelease()
            return available
          }
          return Velocity.Zero
        }
      }
    }

  Surface(
    color = backgroundColor,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .onSizeChanged { rootHeightPx = it.height }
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
      val safeRootHeightPx = rootHeightPx.takeIf { it > 0 }?.toFloat() ?: 1800f
      val slideUpProgress = menuSlideUpProgress.value.coerceIn(0f, 1f)
      val remainingPullOffsetPx = visualBayHeightPx * (1f - slideUpProgress)
      val menuTranslationY = -remainingPullOffsetPx - (slideUpProgress * safeRootHeightPx)
      val stageScrollOffsetProvider =
        remember(mainScrollState) {
          { mainScrollState.value - menuTranslationY.roundToInt() }
        }
      val bayDismissAlpha =
        if (waterCanvasLaunching || slideUpProgress > 0.001f) {
          (1f - slideUpProgress * 2.8f).coerceIn(0f, 1f)
        } else {
          1f
        }
      val showOverscrollBay =
        !waterCanvasClosing &&
          !waterCanvasVisible &&
          ((visualBayHeightPx > 0.5f && easterEggActive) ||
            (waterCanvasLaunching && bayDismissAlpha > 0.01f))
      val bayHeightPx = visualBayHeightPx.coerceAtLeast(0f)

      // Captured stage containing WaterCanvas reveal layer, temporary egg bay, and sliding main menu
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
          WaterCanvasHost(
            visible = true,
            disableBlur = uiState.disableBlur,
            animateHostVisibility = false,
            externalTopBarActive = !waterCanvasInteractive,
            introAllowed = waterCanvasInteractive,
            repository = effectiveWaterCanvasRepo,
            onRequestClose = {
              if (!waterCanvasClosing && !waterCanvasLaunching) {
                waterCanvasClosing = true
              }
            },
            modifier =
              Modifier.fillMaxSize()
                .zIndex(if (waterCanvasInteractive) 2f else 0f),
          )
        }

        if (showOverscrollBay && bayHeightPx > 0.5f) {
          EasterEggOverscrollBay(
            pullPx = currentPullRaw,
            thresholdPx = triggerThresholdPx,
            eggReady = isEggReady || waterCanvasLaunching,
            slideUpProgress = slideUpProgress,
            bayHeightDp = with(density) { bayHeightPx.toDp() },
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .zIndex(0.5f)
                .graphicsLayer { alpha = bayDismissAlpha },
          )
        }

        // Stationary scroll viewport keeps nestedScroll pointer coordinates 1:1 over every card & group;
        // only the inner sheet Column translates upward during overscroll/launch/close.
        // Keeping BoxWithConstraints mounted preserves SettingsGroupBox rememberSaveable expand state.
        CompositionLocalProvider(LocalBringIntoViewSpec provides stickyTopBringIntoViewSpec) {
          BoxWithConstraints(
            modifier =
              Modifier.fillMaxSize()
                .zIndex(if (waterCanvasInteractive) 0f else 1f)
                .graphicsLayer { alpha = if (waterCanvasInteractive) 0f else 1f }
                .pointerInput(Unit) {
                  awaitPointerEventScope {
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Final)
                      if (
                        latestEasterEggActive &&
                          !event.changes.any { it.pressed } &&
                          (pullOffsetRawPx > 0f || isUserDraggingPull)
                      ) {
                        latestHandlePullRelease()
                      }
                    }
                  }
                }
                .nestedScroll(easterEggNestedScroll)
                .verticalScroll(mainScrollState, enabled = !showWaterCanvasLayer),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = maxHeight)
                  .graphicsLayer { translationY = menuTranslationY }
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

      // Pinned top bar outside menuTranslationY so overscroll never shifts or wobbles it.
      // During WaterCanvas launch/close it cross-fades cleanly in place with the WaterCanvas header.
      if (!waterCanvasInteractive) {
        if (waterCanvasLaunching || waterCanvasClosing) {
          val transitionBarAlpha =
            if (waterCanvasLaunching) launchBarFadeAlpha.value else closeBarFadeAlpha.value
          Box(
            modifier =
              Modifier.align(Alignment.TopCenter)
                .zIndex(3f)
                .graphicsLayer { alpha = transitionBarAlpha },
          ) {
            ScrolledTopAppBar(
              isOverlayActive = uiState.isOverlayActive,
              hasOverlayPermission = hasOverlayPermission,
              disableBlur = uiState.disableBlur,
              waterBlend = topBarWaterBlend.value,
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
              waterBlend = 0f,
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

@Composable
private fun ScrolledTopAppBar(
  isOverlayActive: Boolean,
  hasOverlayPermission: Boolean,
  disableBlur: Boolean,
  waterBlend: Float = 0f,
  waterLevelNumber: Int = 1,
  waterScore: Int = 0,
  screenBackdrop: com.example.ui.components.BackdropCaptureState?,
  scrollOffsetProvider: () -> Int,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
) {
  val blurEnabled = !disableBlur
  val clampedBlend = waterBlend.coerceIn(0f, 1f)
  val screenAlpha = (1f - clampedBlend).coerceIn(0f, 1f)
  val barShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val barTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = scrolledTopBarBackgroundAlpha(disableBlur)
    )
  val buttonColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "topBarOverlayBtnBg",
    )
  val buttonContentColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.onSecondary
        else MaterialTheme.colorScheme.onPrimary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "topBarOverlayBtnContent",
    )
  val buttonInteraction = remember { MutableInteractionSource() }
  val buttonTactile = rememberTactileMotion(buttonInteraction, pressedScale = 0.94f)
  val horizPad = lerpDp(14.dp, 12.dp, clampedBlend)
  val badgeSize = lerpDp(38.dp, 36.dp, clampedBlend)

  Surface(
    shape = barShape,
    color = Color.Transparent,
    border =
      BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
      ),
    tonalElevation = if (blurEnabled) 0.dp else 6.dp,
    shadowElevation = if (blurEnabled) 0.dp else 6.dp,
    modifier = Modifier.fillMaxWidth().testTag("scrolled_top_bar"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .liveBackdropBlur(
            backdrop = screenBackdrop,
            enabled = blurEnabled,
            shape = barShape,
            scrollOffsetProvider = scrollOffsetProvider,
          )
          .background(barTint)
          .statusBarsPadding()
          .padding(horizontal = horizPad, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        // Left: Icon + Title pure cross-fade between Screen Canvas and WaterCanvas
        Row(
          modifier = Modifier.align(Alignment.CenterStart),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(lerpDp(10.dp, 8.dp, clampedBlend)),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(badgeSize).testTag("scrolled_top_bar_icon"),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              if (screenAlpha > 0.01f) {
                Icon(
                  painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier =
                    Modifier.fillMaxSize()
                      .padding(2.dp)
                      .graphicsLayer { alpha = screenAlpha },
                )
              }
              if (clampedBlend > 0.01f) {
                Icon(
                  imageVector = Icons.Rounded.WaterDrop,
                  contentDescription = stringResource(R.string.water_canvas_title),
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier =
                    Modifier.fillMaxSize()
                      .padding(7.dp)
                      .graphicsLayer { alpha = clampedBlend },
                )
              }
            }
          }
          Box(contentAlignment = Alignment.CenterStart) {
            if (screenAlpha > 0.01f) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  Modifier.graphicsLayer { alpha = screenAlpha }
                    .let { if (clampedBlend < 0.5f) it.testTag("scrolled_top_bar_title") else it },
              )
            }
            if (clampedBlend > 0.01f) {
              Text(
                text = stringResource(R.string.water_canvas_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer { alpha = clampedBlend },
              )
            }
          }
        }

        // Center: WaterCanvas Level & Score fade cleanly in/out
        if (clampedBlend > 0.01f) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
            modifier =
              Modifier.align(Alignment.Center)
                .padding(horizontal = 4.dp)
                .graphicsLayer { alpha = clampedBlend },
          ) {
            Text(
              text = stringResource(R.string.water_canvas_level_label, waterLevelNumber),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
            Text(
              text = stringResource(R.string.water_canvas_score_label, waterScore),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
          }
        }

        // Right: Show/Hide Overlay pill pure cross-fades with Settings + ArrowUpward Close buttons
        Box(
          contentAlignment = Alignment.CenterEnd,
          modifier = Modifier.align(Alignment.CenterEnd),
        ) {
          if (screenAlpha > 0.01f) {
            Button(
              onClick = {
                buttonTactile.triggerClickBounce()
                if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
              },
              enabled = clampedBlend < 0.5f,
              interactionSource = buttonInteraction,
              shape = CircleShape,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = buttonColor,
                  contentColor = buttonContentColor,
                  disabledContainerColor = buttonColor,
                  disabledContentColor = buttonContentColor,
                ),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              modifier =
                Modifier.heightIn(min = 48.dp)
                  .tactileScale(buttonTactile)
                  .graphicsLayer { alpha = (1f - clampedBlend * 1.45f).coerceIn(0f, 1f) }
                  .let {
                    if (clampedBlend < 0.5f) it.testTag("scrolled_top_bar_overlay_button") else it
                  },
            ) {
              AnimatedPlayStopIcon(isOverlayActive = isOverlayActive, iconSize = 18.dp)
              Spacer(modifier = Modifier.width(6.dp))
              SingleLineAutoSizeText(
                text =
                  if (isOverlayActive) stringResource(R.string.hide_overlay)
                  else stringResource(R.string.show_overlay),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          }

          if (clampedBlend > 0.01f) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.graphicsLayer {
                  alpha = ((clampedBlend - 0.15f) / 0.85f).coerceIn(0f, 1f)
                },
            ) {
              FilledTonalIconButton(
                onClick = {},
                enabled = false,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
              FilledTonalIconButton(
                onClick = {},
                enabled = false,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.secondary,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondary,
                  ),
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowUpward,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AnimatedPlayStopIcon(
  isOverlayActive: Boolean,
  iconSize: androidx.compose.ui.unit.Dp,
) {
  AnimatedContent(
    targetState = isOverlayActive,
    transitionSpec = {
      (slideInHorizontally(
        initialOffsetX = { -it },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      ) + fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)))
        .togetherWith(
          slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
          ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing))
        )
        .using(SizeTransform(clip = false) { _, _ -> snap() })
    },
    label = "playStopIconTransition",
  ) { active ->
    Icon(
      imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
private fun StudioHeaderCard(
  isOverlayActive: Boolean,
  hasOverlayPermission: Boolean,
  morphToWaterCanvas: Boolean = false,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onOpenFreeCanvas: () -> Unit,
  onFreeCanvasBoundsChanged: (Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val buttonColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnBg",
    )
  val buttonContentColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.onSecondary
        else MaterialTheme.colorScheme.onPrimary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnContent",
    )
  val buttonInteraction = remember { MutableInteractionSource() }
  val buttonTactile = rememberTactileMotion(buttonInteraction, pressedScale = 0.95f)
  val freeCanvasInteraction = remember { MutableInteractionSource() }
  val freeCanvasTactile = rememberTactileMotion(freeCanvasInteraction, pressedScale = 0.95f)

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(54.dp),
        ) {
          AnimatedContent(
            targetState = morphToWaterCanvas,
            transitionSpec = {
              fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "studioHeaderIconMorph",
          ) { isWater ->
            if (isWater) {
              Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = stringResource(R.string.water_canvas_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(11.dp).testTag("water_canvas_launch_transition"),
              )
            } else {
              Icon(
                painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                contentDescription = stringResource(R.string.app_name),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
          }
        }
        Column {
          AnimatedContent(
            targetState = morphToWaterCanvas,
            transitionSpec = {
              (slideInVertically { it / 2 } + fadeIn(tween(180)))
                .togetherWith(slideOutVertically { -it / 2 } + fadeOut(tween(140)))
            },
            label = "studioHeaderTitleMorph",
          ) { isWater ->
            Text(
              text =
                if (isWater) stringResource(R.string.water_canvas_title)
                else stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("studio_header_title"),
            )
          }
          Text(
            text = stringResource(R.string.studio_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      val animScope = rememberCoroutineScope()
      val brushWiggleRot = remember { Animatable(0f) }

      Button(
        onClick = {
          buttonTactile.triggerClickBounce()
          if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
        },
        interactionSource = buttonInteraction,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = buttonColor,
            contentColor = buttonContentColor,
          ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .tactileScale(buttonTactile)
            .testTag("launch_overlay_button"),
      ) {
        AnimatedPlayStopIcon(isOverlayActive = isOverlayActive, iconSize = 22.dp)
        Spacer(modifier = Modifier.width(8.dp))
        SingleLineAutoSizeText(
          text =
            if (isOverlayActive) stringResource(R.string.stop_overlay)
            else stringResource(R.string.launch_overlay),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f, fill = false),
        )
      }

      Button(
        onClick = {
          freeCanvasTactile.triggerClickBounce()
          animScope.launch {
            brushWiggleRot.animateTo(-18f, tween(55, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(14f, tween(55, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(-7f, tween(45, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(0f, tween(45, easing = FastOutSlowInEasing))
          }
          onOpenFreeCanvas()
        },
        interactionSource = freeCanvasInteraction,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
          ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .onGloballyPositioned { coords -> onFreeCanvasBoundsChanged(coords.boundsInRoot()) }
            .tactileScale(freeCanvasTactile)
            .testTag("free_canvas_button"),
      ) {
        AnimatedContent(
          targetState = morphToWaterCanvas,
          transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
          label = "freeCanvasBtnIconMorph",
        ) { isWater ->
          Icon(
            imageVector = if (isWater) Icons.Rounded.WaterDrop else Icons.Rounded.Brush,
            contentDescription = null,
            modifier =
              Modifier.size(22.dp).graphicsLayer { rotationZ = brushWiggleRot.value },
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        SingleLineAutoSizeText(
          text = stringResource(R.string.free_canvas_button),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f, fill = false),
        )
      }

      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        OverlayStatusPill(isOverlayActive = isOverlayActive)
      }
    }
  }
}

@Composable
private fun OverlayStatusPill(isOverlayActive: Boolean) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val targetBg =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveBgDark
      isOverlayActive -> OverlayStatusActiveBgLight
      isDark -> OverlayStatusInactiveBgDark
      else -> OverlayStatusInactiveBgLight
    }
  val targetBorder =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveBorderDark
      isOverlayActive -> OverlayStatusActiveBorderLight
      isDark -> OverlayStatusInactiveBorderDark
      else -> OverlayStatusInactiveBorderLight
    }
  val targetDot =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveDotDark
      isOverlayActive -> OverlayStatusActiveDotLight
      isDark -> OverlayStatusInactiveDotDark
      else -> OverlayStatusInactiveDotLight
    }
  val targetText =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveTextDark
      isOverlayActive -> OverlayStatusActiveTextLight
      isDark -> OverlayStatusInactiveTextDark
      else -> OverlayStatusInactiveTextLight
    }

  val bgColor by
    animateColorAsState(
      targetValue = targetBg,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillBg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = targetBorder,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillBorder",
    )
  val dotColor by
    animateColorAsState(
      targetValue = targetDot,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillDot",
    )
  val textColor by
    animateColorAsState(
      targetValue = targetText,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillText",
    )

  Surface(
    shape = CircleShape,
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier.testTag("overlay_status_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
      Box(
        modifier =
          Modifier.size(8.dp)
            .clip(CircleShape)
            .background(dotColor)
            .testTag("overlay_status_dot")
      )
      Text(
        text =
          if (isOverlayActive) stringResource(R.string.overlay_status_active)
          else stringResource(R.string.overlay_status_inactive),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
      )
    }
  }
}

@Composable
private fun SettingsContainerCard(
  uiState: DrawingUiState,
  onToggleDisableBlur: (Boolean) -> Unit,
  onToggleEasterEgg: (Boolean) -> Unit,
  onSelectDirection: (OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
  onSelectSize: (OverlaySize) -> Unit,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  onBrushSizeChange: (Float) -> Unit,
  onHighlightSizeChange: (Float) -> Unit,
  onHighlightOpacityChange: (Int) -> Unit,
  onClickBrushPaletteSlot: (Int) -> Unit,
  onClickHighlightPaletteSlot: (Int) -> Unit,
  onEraserSizeChange: (Float) -> Unit,
  onToggleStrokeEraser: (Boolean) -> Unit,
  onOpenGestureConfigurator: () -> Unit,
  onToggleShapeAutoCorrection: (Boolean) -> Unit,
  onClickResetSettings: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 3.dp,
    modifier = Modifier.fillMaxWidth().testTag("settings_box"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Big Settings Header with Gear Icon
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      // Group 0: App Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_app),
        testTag = "settings_group_app",
        iconAnimKind = SettingsGroupIconAnim.APP,
        iconContent = {
          Icon(
            imageVector = Icons.Rounded.DisplaySettings,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        DisableBlurSection(
          disabled = uiState.disableBlur,
          onToggle = onToggleDisableBlur,
        )
        AnimatedVisibility(
          visible = uiState.easterEggDiscovered,
          enter = fadeIn(tween(180)) + expandVertically(tween(200)),
          exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsDivider()
            ToggleEasterEggSection(
              enabled = uiState.easterEggEnabled,
              onToggle = onToggleEasterEgg,
            )
          }
        }
      }

      // Group 1: Overlay Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_overlay),
        testTag = "settings_group_overlay",
        iconAnimKind = SettingsGroupIconAnim.OVERLAY,
        iconContent = {
          Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        OverlayDirectionSection(
          selectedDirection = uiState.overlayDirection,
          horizontalLeftToRight = uiState.horizontalLeftToRight,
          onSelectDirection = onSelectDirection,
          onToggleHorizontalLtr = onToggleHorizontalLtr,
        )

        SettingsDivider()

        OverlaySizeSection(
          selectedSize = uiState.overlaySize,
          onSelectSize = onSelectSize,
        )

        SettingsDivider()

        OverlayTransparencySection(
          selectedTransparency = uiState.overlayTransparency,
          onSelectTransparency = onSelectTransparency,
        )
      }

      // Group 2: Brush Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_brush),
        testTag = "settings_group_brush",
        iconAnimKind = SettingsGroupIconAnim.BRUSH,
        iconContent = {
          Icon(
            imageVector = Icons.Rounded.Brush,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        BrushSizeSection(
          thicknessPx = uiState.savedBrushThicknessPx,
          selectedColor = uiState.selectedColor,
          onThicknessChange = onBrushSizeChange,
        )

        SettingsDivider()

        BrushPaletteSection(
          paletteColors = uiState.paletteColors,
          onClickSlot = onClickBrushPaletteSlot,
        )
      }

      // Group 3: Highlighter Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_highlighter),
        testTag = "settings_group_highlighter",
        iconAnimKind = SettingsGroupIconAnim.HIGHLIGHTER,
        iconContent = {
          Icon(
            painter = painterResource(id = R.drawable.ic_highlighter_tool),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        HighlightSizeSection(
          thicknessPx = uiState.savedHighlightThicknessPx,
          selectedColor = uiState.selectedHighlightColor,
          opacityAlpha = uiState.highlightOpacityAlpha,
          onThicknessChange = onHighlightSizeChange,
        )

        SettingsDivider()

        HighlightOpacitySection(
          opacityPercent = uiState.highlightOpacityPercent,
          selectedColor = uiState.selectedHighlightColor,
          onOpacityChange = onHighlightOpacityChange,
        )

        SettingsDivider()

        HighlightPaletteSection(
          paletteColors = uiState.highlightPaletteColors,
          onClickSlot = onClickHighlightPaletteSlot,
        )
      }

      // Group 4: Eraser Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_eraser),
        testTag = "settings_group_eraser",
        iconAnimKind = SettingsGroupIconAnim.ERASER,
        iconContent = {
          Icon(
            painter = painterResource(id = R.drawable.ic_eraser_tool),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        EraserSizeSection(
          thicknessPx = uiState.eraserThicknessPx,
          onThicknessChange = onEraserSizeChange,
        )

        SettingsDivider()

        StrokeEraserSection(
          enabled = uiState.strokeEraserEnabled,
          onToggle = onToggleStrokeEraser,
        )
      }

      // Group 5: Tools Settings
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_tools),
        testTag = "settings_group_tools",
        iconAnimKind = SettingsGroupIconAnim.TOOLS,
        iconContent = {
          Icon(
            imageVector = Icons.Rounded.AutoFixHigh,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        },
      ) {
        GesturesSection(
          activeGestureCount = uiState.gestureBindings.values.count { it != GestureAction.NONE },
          onOpenConfigurator = onOpenGestureConfigurator,
        )

        SettingsDivider()

        ShapeAutoCorrectionSection(
          enabled = uiState.shapeAutoCorrectionEnabled,
          onToggle = onToggleShapeAutoCorrection,
        )
      }

      // Muted red Reset Settings action below Tools group, inside full settings box
      val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
      val mutedRedBg = if (isDarkSurface) Color(0xFF472729) else Color(0xFFF3D9DA)
      val mutedRedContent = if (isDarkSurface) Color(0xFFF1B2B4) else Color(0xFF93272B)
      val resetInteraction = remember { MutableInteractionSource() }
      val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.965f)
      val resetAnimScope = rememberCoroutineScope()
      val resetSpinRot = remember { Animatable(0f) }
      Button(
        onClick = {
          resetTactile.triggerClickBounce()
          resetAnimScope.launch {
            resetSpinRot.snapTo(0f)
            resetSpinRot.animateTo(-360f, tween(200, easing = FastOutSlowInEasing))
          }
          onClickResetSettings()
        },
        interactionSource = resetInteraction,
        shape = RoundedCornerShape(22.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = mutedRedBg,
            contentColor = mutedRedContent,
          ),
        border = BorderStroke(1.dp, mutedRedContent.copy(alpha = 0.28f)),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 50.dp)
            .tactileScale(resetTactile)
            .testTag("reset_settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.RestartAlt,
          contentDescription = null,
          modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = resetSpinRot.value },
        )
        Spacer(modifier = Modifier.width(8.dp))
        SingleLineAutoSizeText(
          text = stringResource(R.string.reset_settings_button),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
    }
  }
}

@Composable
private fun ResetSettingsConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: com.example.ui.components.BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmReset: () -> Unit,
) {
  ConfirmActionModal(
    visible = visible,
    visibleState = visibleState,
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    title = stringResource(R.string.reset_settings_confirm_title),
    subtitle = null,
    yesIcon = Icons.Rounded.RestartAlt,
    dialogTag = "reset_settings_dialog",
    noButtonTag = "reset_settings_no_button",
    yesButtonTag = "reset_settings_yes_button",
    onDismiss = onDismiss,
    onConfirm = onConfirmReset,
  )
}

@Composable
private fun ForgetEasterEggConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: com.example.ui.components.BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmForget: () -> Unit,
) {
  ConfirmActionModal(
    visible = visible,
    visibleState = visibleState,
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    title = stringResource(R.string.forget_easter_egg_title),
    subtitle = stringResource(R.string.forget_easter_egg_subtitle),
    yesIcon = Icons.Rounded.DeleteOutline,
    dialogTag = "forget_easter_egg_dialog",
    noButtonTag = "forget_easter_egg_no_button",
    yesButtonTag = "forget_easter_egg_yes_button",
    onDismiss = onDismiss,
    onConfirm = onConfirmForget,
  )
}

@Composable
private fun ConfirmActionModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: com.example.ui.components.BackdropCaptureState?,
  title: String,
  subtitle: String?,
  yesIcon: ImageVector,
  dialogTag: String,
  noButtonTag: String,
  yesButtonTag: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val blurEnabled = !disableBlur && screenBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)

  LaunchedEffect(visible) {
    if (visible) backProgress.snapTo(0f)
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) backProgress.snapTo(0f)
  }

  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f)
    ) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) screenBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = StickyBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val mutedRedYesBg = if (isDarkSurface) Color(0xFF8C3B3E) else Color(0xFFB3261E)
  val mutedRedYesContent = if (isDarkSurface) Color(0xFFFFDAD9) else Color.White

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFrac)
      val scrimAlpha = (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            )
      )
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 380f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(190, easing = StickyBarAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val dialogShape = RoundedCornerShape(24.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )
      val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.75f
        )

      Box(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 310.dp)
              .fillMaxWidth()
              .graphicsLayer {
                val p = backProgress.value.coerceIn(0f, 1f)
                val dy = swipeState.offsetPx
                if (p > 0f || dy > 0.01f) {
                  translationY = (p * size.height * 0.45f) + dy
                }
                if (dy > 0.01f) {
                  val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                  alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                }
              }
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag(dialogTag),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = dialogShape,
              )
                .background(popupTint)
                .swipeDownDismissHandle(swipeState)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            PopupDragHandleBar(verticalPadding = 2.dp)
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            if (subtitle != null) {
              Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val noInteraction = remember { MutableInteractionSource() }
              val noTactile = rememberTactileMotion(noInteraction, pressedScale = 0.92f)
              OutlinedButton(
                onClick = {
                  noTactile.triggerClickBounce()
                  onDismiss()
                },
                interactionSource = noInteraction,
                shape = CircleShape,
                border = BorderStroke(1.dp, borderColor),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                  ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 44.dp)
                    .tactileScale(noTactile)
                    .testTag(noButtonTag),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.action_no),
                  style = MaterialTheme.typography.labelLarge,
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
                  onConfirm()
                },
                interactionSource = yesInteraction,
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = mutedRedYesBg,
                    contentColor = mutedRedYesContent,
                  ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 44.dp)
                    .tactileScale(yesTactile)
                    .testTag(yesButtonTag),
              ) {
                Icon(
                  imageVector = yesIcon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.action_yes),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VersionLabelPillButton(
  versionName: String,
  easterEggDiscovered: Boolean,
  canForgetEasterEgg: Boolean,
  onClickUnlock: () -> Unit,
  onLongPressForget: () -> Unit,
) {
  val clickPillAlpha = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  val latestOnClickUnlock by rememberUpdatedState(onClickUnlock)
  val latestOnLongPressForget by rememberUpdatedState(onLongPressForget)

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
  ) {
    // Keying the combinedClickable subtree prevents Compose from keeping a stale long-click or click
    // gesture node when transitioning between discovered / toggled-off / reset states.
    androidx.compose.runtime.key(easterEggDiscovered, canForgetEasterEgg) {
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val pillTactile = rememberTactileMotion(interactionSource, pressedScale = 0.94f)
      val highlightAlpha = maxOf(if (isPressed) 1f else 0f, clickPillAlpha.value).coerceIn(0f, 1f)
      val pillBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f * highlightAlpha)
      val labelColor =
        lerp(
          MaterialTheme.colorScheme.onSurfaceVariant,
          MaterialTheme.colorScheme.onSecondaryContainer,
          highlightAlpha,
        )

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.heightIn(min = 48.dp)
            .tactileScale(pillTactile)
            .clip(CircleShape)
            .background(pillBg)
            .combinedClickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Button,
              onClick = {
                pillTactile.triggerClickBounce()
                scope.launch {
                  clickPillAlpha.snapTo(1f)
                  clickPillAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
                  )
                }
                latestOnClickUnlock()
              },
              onLongClick = {
                if (canForgetEasterEgg) {
                  latestOnLongPressForget()
                }
              },
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("app_version_text"),
      ) {
        Text(
          text = stringResource(R.string.app_version_text, versionName),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Medium,
          color = labelColor,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun DisableBlurSection(
  disabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.disable_blur_title),
    subtitle = stringResource(R.string.disable_blur_subtitle),
    checked = disabled,
    cardTag = "disable_blur_card",
    switchTag = "disable_blur_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.BlurOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
private fun ToggleEasterEggSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.toggle_easter_egg_title),
    subtitle = stringResource(R.string.toggle_easter_egg_subtitle),
    checked = enabled,
    cardTag = "toggle_easter_egg_card",
    switchTag = "toggle_easter_egg_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.WaterDrop,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

private val SectionExpandEasing = CubicBezierEasing(0.18f, 0.9f, 0.28f, 1f)
private val SectionCollapseEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
private fun OverlayPermissionCard(
  visible: Boolean,
  onRequestOverlayPermission: () -> Unit,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(150)) + expandVertically(tween(150)),
    exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
  ) {
    val permInteraction = remember { MutableInteractionSource() }
    val permTactile = rememberTactileMotion(permInteraction, pressedScale = 0.94f)
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = Modifier.fillMaxWidth().testTag("overlay_permission_card"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.overlay_permission_title),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = stringResource(R.string.overlay_permission_body),
          style = MaterialTheme.typography.bodyMedium,
        )
        Button(
          onClick = {
            permTactile.triggerClickBounce()
            onRequestOverlayPermission()
          },
          interactionSource = permInteraction,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.tertiary,
              contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
          modifier =
            Modifier.height(48.dp)
              .tactileScale(permTactile)
              .testTag("grant_overlay_permission_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.grant_overlay_permission),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
      }
    }
  }
}

@Composable
private fun OverlayGestureGuideCard(
  gestureBindings: Map<GestureTrigger, GestureAction>,
) {
  val activeBindings =
    remember(gestureBindings) {
      GestureTrigger.entries.mapNotNull { trigger ->
        val action = gestureBindings[trigger] ?: GestureAction.NONE
        if (action != GestureAction.NONE) trigger to action else null
      }
    }
  var expanded by rememberSaveable("overlay_gesture_guide") { mutableStateOf(false) }
  val view = LocalView.current
  val headerInteraction = remember { MutableInteractionSource() }
  val headerTactile = rememberTactileMotion(headerInteraction, pressedScale = 0.97f)
  val chevronRotation =
    animateFloatAsState(
      targetValue = if (expanded) 180f else 0f,
      animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
      label = "gestureGuideChevron",
    )

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("overlay_gesture_guide_card"),
  ) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .tactileScale(headerTactile)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
              interactionSource = headerInteraction,
              indication = LocalIndication.current,
              role = Role.Button,
              onClick = {
                val nextExpanded = !expanded
                headerTactile.triggerClickBounce(performHaptic = false)
                AppHaptics.performExpandCollapse(view, expanded = nextExpanded)
                expanded = nextExpanded
              },
            )
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("overlay_gesture_guide_header"),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.TouchApp,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = "Overlay Quick Controls",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.Rounded.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = chevronRotation.value },
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter =
          expandVertically(
            animationSpec = tween(durationMillis = 220, easing = SectionExpandEasing),
            expandFrom = Alignment.Top,
          ) +
            slideInVertically(
              initialOffsetY = { -it / 4 },
              animationSpec = tween(durationMillis = 220, easing = SectionExpandEasing),
            ) +
            fadeIn(animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)),
        exit =
          shrinkVertically(
            animationSpec = tween(durationMillis = 180, easing = SectionCollapseEasing),
            shrinkTowards = Alignment.Top,
          ) +
            slideOutVertically(
              targetOffsetY = { -it / 4 },
              animationSpec = tween(durationMillis = 180, easing = SectionCollapseEasing),
            ) +
            fadeOut(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          GuideRow(
            icon = Icons.Rounded.Brush,
            title = "Hold Brush for Colors & Size",
            subtitle = "Long-press the brush icon to pick from 10 colors and 1–50 px size.",
          )
          GuideRow(
            icon = Icons.Rounded.BorderColor,
            title = "Hold Highlight for Size & Colors",
            subtitle = "Long-press the highlight icon to pick 5–70 px size and 4 colors.",
          )
          GuideRow(
            icon = Icons.Rounded.DeleteOutline,
            title = "Hold Eraser to Clear Screen",
            subtitle = "Long-press the eraser icon to confirm clearing all drawings.",
          )
          if (activeBindings.isEmpty()) {
            GuideRow(
              icon = Icons.Rounded.BackHand,
              title = "No Custom Multi-Touch Gestures Active",
              subtitle = "Configure gestures in Settings to assign 2, 3, or 4-finger shortcuts.",
              rowTag = "gesture_guide_empty_custom",
            )
          } else {
            activeBindings.forEach { (trigger, action) ->
              GuideRow(
                icon = iconForGestureTrigger(trigger),
                trailingBadgeIcon = iconForGestureAction(action),
                title = "${trigger.group.label} • ${trigger.label}",
                subtitle = action.label,
                rowTag = "gesture_guide_row_${trigger.name.lowercase()}",
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GuideRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  trailingBadgeIcon: ImageVector? = null,
  rowTag: String? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = if (rowTag != null) Modifier.fillMaxWidth().testTag(rowTag) else Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.size(40.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (trailingBadgeIcon != null) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = Modifier.size(30.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = trailingBadgeIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

private fun desaturateColor(color: Color, saturationScale: Float): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  hsv[1] = (hsv[1] * saturationScale).coerceIn(0f, 1f)
  return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
private fun EasterEggOverscrollBay(
  pullPx: Float,
  thresholdPx: Float,
  eggReady: Boolean,
  slideUpProgress: Float,
  bayHeightDp: androidx.compose.ui.unit.Dp,
  modifier: Modifier = Modifier,
) {
  val progress = (pullPx / thresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
  val primaryColor = MaterialTheme.colorScheme.primary
  val desaturatedPrimary = remember(primaryColor) { desaturateColor(primaryColor, 0.80f) }
  val softerPrimary = remember(primaryColor) { desaturateColor(primaryColor, 0.70f) }
  val pullingBg = lerp(softerPrimary, desaturatedPrimary, 0.35f + 0.65f * progress)
  val bayColor by
    animateColorAsState(
      targetValue = if (eggReady) desaturatedPrimary else pullingBg,
      animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
      label = "easterEggBayBg",
    )

  val eggTilt = remember { Animatable(0f) }
  val eggCrackProgress = remember { Animatable(0f) }

  LaunchedEffect(eggReady) {
    if (eggReady) {
      val crackJob = launch {
        eggCrackProgress.animateTo(
          targetValue = 1f,
          animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        )
      }
      eggTilt.animateTo(-5.5f, tween(65, easing = FastOutSlowInEasing))
      eggTilt.animateTo(4.5f, tween(65, easing = FastOutSlowInEasing))
      eggTilt.animateTo(0f, tween(80, easing = FastOutSlowInEasing))
      crackJob.join()
    } else {
      eggTilt.snapTo(0f)
      eggCrackProgress.snapTo(0f)
    }
  }

  val eggShellColor = Color(0xFFFFF8EB)
  val eggShellOutline = Color(0xFFD5C5A7)
  val chickHeadColor = Color(0xFFFACC15)
  val chickBeakColor = Color(0xFFF97316)
  val chickEyeColor = Color(0xFF1E293B)
  val eggOpacity = (1f - slideUpProgress * 1.6f).coerceIn(0f, 1f)

  Box(
    contentAlignment = Alignment.BottomCenter,
    modifier =
      modifier.fillMaxWidth()
        .height(bayHeightDp)
        .background(bayColor)
        .testTag("easter_egg_overscroll_bay"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (eggOpacity <= 0.01f) return@Canvas
      val cx = size.width * 0.5f
      val cy = size.height - min(size.height * 0.44f, 76.dp.toPx())
      val eggScale = (0.52f + 0.48f * progress).coerceIn(0.52f, 1.02f)
      val eggW = 46.dp.toPx() * eggScale
      val eggH = 60.dp.toPx() * eggScale
      val crackT = eggCrackProgress.value.coerceIn(0f, 1f)
      val tiltDeg = eggTilt.value
      val eggLeft = cx - eggW * 0.5f
      val eggTop = cy - eggH * 0.5f
      val strokePx = 2.dp.toPx()

      rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
        if (crackT > 0.02f) {
          val chickPopY = cy - eggH * 0.11f - crackT * eggH * 0.17f
          val headR = eggW * 0.33f
          drawCircle(
            color = chickHeadColor.copy(alpha = eggOpacity),
            radius = headR,
            center = Offset(cx, chickPopY),
          )
          // Minimal curved head tuft
          val tuftPath =
            Path().apply {
              moveTo(cx - headR * 0.10f, chickPopY - headR * 0.90f)
              quadraticTo(
                cx - headR * 0.02f,
                chickPopY - headR * 1.24f,
                cx + headR * 0.16f,
                chickPopY - headR * 1.12f,
              )
            }
          drawPath(
            tuftPath,
            color = chickHeadColor.copy(alpha = eggOpacity),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawCircle(
            color = chickEyeColor.copy(alpha = eggOpacity),
            radius = headR * 0.11f,
            center = Offset(cx - headR * 0.34f, chickPopY - headR * 0.10f),
          )
          drawCircle(
            color = chickEyeColor.copy(alpha = eggOpacity),
            radius = headR * 0.11f,
            center = Offset(cx + headR * 0.34f, chickPopY - headR * 0.10f),
          )
          val beakW = headR * 0.42f
          val beakH = headR * 0.24f
          drawRoundRect(
            color = chickBeakColor.copy(alpha = eggOpacity),
            topLeft = Offset(cx - beakW * 0.5f, chickPopY + headR * 0.06f),
            size = Size(beakW, beakH),
            cornerRadius = CornerRadius(beakH * 0.5f, beakH * 0.5f),
          )
        }

        val eggFullPath =
          Path().apply {
            addOval(Rect(eggLeft, eggTop, eggLeft + eggW, eggTop + eggH))
          }

        if (crackT <= 0.02f) {
          drawPath(eggFullPath, color = eggShellColor.copy(alpha = eggOpacity))
          drawPath(
            eggFullPath,
            color = eggShellOutline.copy(alpha = eggOpacity),
            style = Stroke(width = strokePx),
          )
          if (progress > 0.72f) {
            // Rounded gentle S-curve hairline preview crack
            val hairline =
              Path().apply {
                moveTo(cx - eggW * 0.24f, cy - eggH * 0.03f)
                quadraticTo(cx - eggW * 0.08f, cy + eggH * 0.06f, cx, cy - eggH * 0.01f)
                quadraticTo(cx + eggW * 0.09f, cy - eggH * 0.07f, cx + eggW * 0.20f, cy + eggH * 0.02f)
              }
            drawPath(
              hairline,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        } else {
          val seamY = cy - eggH * 0.01f
          val amp = eggH * 0.065f
          val roundedSeamStroke =
            Path().apply {
              moveTo(cx - eggW * 0.52f, seamY)
              quadraticTo(cx - eggW * 0.26f, seamY + amp, cx, seamY)
              quadraticTo(cx + eggW * 0.26f, seamY - amp, cx + eggW * 0.52f, seamY)
            }
          val bottomClipPath =
            Path().apply {
              moveTo(eggLeft - 8f, seamY)
              quadraticTo(cx - eggW * 0.26f, seamY + amp, cx, seamY)
              quadraticTo(cx + eggW * 0.26f, seamY - amp, eggLeft + eggW + 8f, seamY)
              lineTo(eggLeft + eggW + 8f, eggTop + eggH + 8f)
              lineTo(eggLeft - 8f, eggTop + eggH + 8f)
              close()
            }
          clipPath(bottomClipPath) {
            drawPath(eggFullPath, color = eggShellColor.copy(alpha = eggOpacity))
            drawPath(
              eggFullPath,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = strokePx),
            )
          }
          drawPath(
            roundedSeamStroke,
            color = eggShellOutline.copy(alpha = eggOpacity),
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )

          // Smooth rounded top shell lifts & tilts away cleanly
          val capLiftY = -crackT * eggH * 0.34f
          val capTilt = -crackT * 18f
          rotate(degrees = capTilt, pivot = Offset(cx - eggW * 0.22f, cy + capLiftY)) {
            val topSeamY = seamY + capLiftY
            val topClipPath =
              Path().apply {
                moveTo(eggLeft - 8f, eggTop + capLiftY - 8f)
                lineTo(eggLeft + eggW + 8f, eggTop + capLiftY - 8f)
                lineTo(eggLeft + eggW + 8f, topSeamY)
                quadraticTo(cx + eggW * 0.26f, topSeamY - amp, cx, topSeamY)
                quadraticTo(cx - eggW * 0.26f, topSeamY + amp, eggLeft - 8f, topSeamY)
                close()
              }
            clipPath(topClipPath) {
              drawOval(
                color = eggShellColor.copy(alpha = eggOpacity),
                topLeft = Offset(eggLeft, eggTop + capLiftY),
                size = Size(eggW, eggH),
              )
              drawOval(
                color = eggShellOutline.copy(alpha = eggOpacity),
                topLeft = Offset(eggLeft, eggTop + capLiftY),
                size = Size(eggW, eggH),
                style = Stroke(width = strokePx),
              )
            }
            val topSeamStroke =
              Path().apply {
                moveTo(cx - eggW * 0.50f, topSeamY)
                quadraticTo(cx - eggW * 0.26f, topSeamY + amp, cx, topSeamY)
                quadraticTo(cx + eggW * 0.26f, topSeamY - amp, cx + eggW * 0.50f, topSeamY)
              }
            drawPath(
              topSeamStroke,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }
      }
    }
  }
}
