package com.sc.ui

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.BrushPaletteSection
import com.sc.ui.components.BrushSizeSection
import com.sc.ui.components.EraserSizeSection
import com.sc.ui.components.ExpressiveChevronSpring
import com.sc.ui.components.ExpressiveCollapseOffsetSpec
import com.sc.ui.components.ExpressiveCollapseSizeSpec
import com.sc.ui.components.ExpressiveExpandOffsetSpring
import com.sc.ui.components.ExpressiveExpandSizeSpring
import com.sc.ui.components.expressiveCollapseFadeOut
import com.sc.ui.components.GesturesSection
import com.sc.ui.components.HighlightOpacitySection
import com.sc.ui.components.HighlightPaletteSection
import com.sc.ui.components.HighlightSizeSection
import com.sc.ui.components.OverlayDirectionSection
import com.sc.ui.components.OverlaySizeSection
import com.sc.ui.components.OverlayTransparencySection
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SettingsDivider
import com.sc.ui.components.SettingsGroupBox
import com.sc.ui.components.SettingsGroupIconAnim
import com.sc.ui.components.ShapeAutoCorrectionSection
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.StrokeEraserSection
import com.sc.ui.components.iconForGestureAction
import com.sc.ui.components.iconForGestureTrigger
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

private val SectionExpandEasing = CubicBezierEasing(0.18f, 0.9f, 0.28f, 1f)
private val SectionCollapseEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun SettingsContainerCard(
  uiState: DrawingUiState,
  onToggleScreenAlwaysOn: (Boolean) -> Unit = {},
  onToggleAutoHideTopBarInFreeCanvas: (Boolean) -> Unit = {},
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
  onToggleAlignToEightAxis: (Boolean) -> Unit = {},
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
        ScreenAlwaysOnSection(
          enabled = uiState.screenAlwaysOn,
          onToggle = onToggleScreenAlwaysOn,
        )
        SettingsDivider()
        AutoHideTopBarSection(
          enabled = uiState.autoHideTopBarInFreeCanvas,
          onToggle = onToggleAutoHideTopBarInFreeCanvas,
        )
        SettingsDivider()
        DisableBlurSection(
          disabled = uiState.disableBlur,
          onToggle = onToggleDisableBlur,
        )
        AnimatedVisibility(
          visible = uiState.easterEggDiscovered,
          enter =
            fadeIn(tween(150)) +
              expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = ExpressiveExpandSizeSpring,
              ),
          exit =
            expressiveCollapseFadeOut() +
              shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = ExpressiveCollapseSizeSpec,
              ),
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
          alignToEightAxisEnabled = uiState.alignToEightAxisEnabled,
          onToggleAlignToEightAxis = onToggleAlignToEightAxis,
        )
      }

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
internal fun ResetSettingsConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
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
internal fun ForgetEasterEggConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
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
  screenBackdrop: BackdropCaptureState?,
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

@Composable
internal fun OverlayGestureGuideCard(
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
      animationSpec = ExpressiveChevronSpring,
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
            animationSpec = ExpressiveExpandSizeSpring,
            expandFrom = Alignment.Top,
          ) +
            slideInVertically(
              initialOffsetY = { -it / 6 },
              animationSpec = ExpressiveExpandOffsetSpring,
            ) +
            fadeIn(animationSpec = tween(durationMillis = 140, easing = LinearOutSlowInEasing)),
        exit =
          shrinkVertically(
            animationSpec = ExpressiveCollapseSizeSpec,
            shrinkTowards = Alignment.Top,
          ) +
            slideOutVertically(
              targetOffsetY = { -it / 5 },
              animationSpec = ExpressiveCollapseOffsetSpec,
            ) +
            expressiveCollapseFadeOut(),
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
