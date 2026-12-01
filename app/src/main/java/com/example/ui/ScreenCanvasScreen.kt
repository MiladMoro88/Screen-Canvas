package com.example.ui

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.unit.dp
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
import kotlin.coroutines.cancellation.CancellationException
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
  onResetAllSettings: () -> Unit = {},
  onStopActiveOverlay: () -> Unit = {},
  openFreeCanvasShortcutTrigger: Int = 0,
  freeCanvasUiState: FreeCanvasUiState = FreeCanvasUiState(),
  freeCanvasRepository: FreeCanvasRepository? = null,
) {
  var editingPaletteTarget by remember { mutableStateOf<PaletteEditTarget?>(null) }
  var showGestureConfigurator by remember { mutableStateOf(false) }
  var showResetConfirm by remember { mutableStateOf(false) }
  val gestureModalVisibleState = remember { MutableTransitionState(false) }
  val colorPickerVisibleState = remember { MutableTransitionState(false) }
  val resetConfirmVisibleState = remember { MutableTransitionState(false) }
  gestureModalVisibleState.targetState = showGestureConfigurator
  colorPickerVisibleState.targetState = editingPaletteTarget != null
  resetConfirmVisibleState.targetState = showResetConfirm

  val effectiveFreeCanvasRepo =
    freeCanvasRepository ?: remember { FreeCanvasRepository.createForTesting() }
  val systemDarkTheme = isSystemInDarkTheme()
  LaunchedEffect(systemDarkTheme, effectiveFreeCanvasRepo) {
    effectiveFreeCanvasRepo.updateSystemDarkTheme(systemDarkTheme)
  }
  val collectedFreeCanvasState by effectiveFreeCanvasRepo.state.collectAsStateWithLifecycle()
  val activeFreeCanvasState =
    if (freeCanvasRepository != null) freeCanvasUiState else collectedFreeCanvasState
  var freeCanvasVisible by rememberSaveable { mutableStateOf(false) }
  var freeCanvasOpenDirectToken by rememberSaveable { mutableIntStateOf(0) }
  var handledShortcutTrigger by rememberSaveable { mutableIntStateOf(0) }
  var freeCanvasButtonBounds by remember { mutableStateOf<Rect?>(null) }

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
  val stickyTopBarActive =
    stickyTopBarVisibleState.currentState || stickyTopBarVisibleState.targetState
  val modalConsumerRefreshRunning =
    !uiState.disableBlur &&
      ((gestureModalVisibleState.currentState != gestureModalVisibleState.targetState) ||
        (colorPickerVisibleState.currentState != colorPickerVisibleState.targetState) ||
        (resetConfirmVisibleState.currentState != resetConfirmVisibleState.targetState) ||
        (stickyTopBarVisibleState.currentState != stickyTopBarVisibleState.targetState))

  val captureScreenForOverlayChrome =
    !uiState.disableBlur &&
      (gestureModalActive || colorPickerActive || resetConfirmActive || stickyTopBarActive)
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

  Surface(
    color = backgroundColor,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier.fillMaxSize()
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
      CompositionLocalProvider(LocalBringIntoViewSpec provides stickyTopBringIntoViewSpec) {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .captureBackdrop(
                state = screenBackdrop,
                active = captureScreenForOverlayChrome,
                scrollOffsetProvider = scrollOffsetProvider,
              )
              .background(screenGradientBrush)
              .verticalScroll(mainScrollState)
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

          Text(
            text = stringResource(R.string.app_version_text, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = 2.dp, bottom = 6.dp)
                .testTag("app_version_text"),
          )
          }
        }
      }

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
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        ScrolledTopAppBar(
          isOverlayActive = uiState.isOverlayActive,
          hasOverlayPermission = hasOverlayPermission,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          scrollOffsetProvider = scrollOffsetProvider,
          onToggleOverlay = onToggleOverlay,
          onRequestOverlayPermission = onRequestOverlayPermission,
        )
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
              is PaletteEditTarget.PlacedTextCustom -> Unit
            }
          },
          onResetColor = { target ->
            when (target) {
              is PaletteEditTarget.Brush -> onResetPaletteColor(target.slotIndex)
              is PaletteEditTarget.Highlight -> onResetHighlightPaletteColor(target.slotIndex)
              is PaletteEditTarget.CanvasBackground,
              is PaletteEditTarget.TextPalette,
              is PaletteEditTarget.PlacedTextCustom -> Unit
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
  screenBackdrop: com.example.ui.components.BackdropCaptureState?,
  scrollOffsetProvider: () -> Int,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
) {
  val blurEnabled = !disableBlur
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
          .padding(horizontal = 14.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(38.dp).testTag("scrolled_top_bar_icon"),
          ) {
            Icon(
              painter = painterResource(id = R.drawable.ic_launcher_monochrome),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.fillMaxSize().padding(2.dp),
            )
          }
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("scrolled_top_bar_title"),
          )
        }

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
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .tactileScale(buttonTactile)
              .testTag("scrolled_top_bar_overlay_button"),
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
          Icon(
            painter = painterResource(id = R.drawable.ic_launcher_monochrome),
            contentDescription = stringResource(R.string.app_name),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxSize().padding(2.dp),
          )
        }
        Column {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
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
        Icon(
          imageVector = Icons.Rounded.Brush,
          contentDescription = null,
          modifier =
            Modifier.size(22.dp).graphicsLayer { rotationZ = brushWiggleRot.value },
        )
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
              .testTag("reset_settings_dialog"),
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
              text = stringResource(R.string.reset_settings_confirm_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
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
                    .testTag("reset_settings_no_button"),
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
                  onConfirmReset()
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
                    .testTag("reset_settings_yes_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.RestartAlt,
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
