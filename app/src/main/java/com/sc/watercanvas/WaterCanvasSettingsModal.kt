package com.sc.watercanvas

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
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.freecanvas.CanvasBackgroundSection
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.PageDecorationSection
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SettingTitleRow
import com.sc.ui.components.SettingsDivider
import com.sc.ui.components.SettingsGroupBox
import com.sc.ui.components.SettingsGroupIconAnim
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSliderHaptics
import com.sc.ui.components.rememberSliderTouchMotion
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import com.sc.ui.components.verticalScrollEdgeFade
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val WaterModalDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val WaterModalAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun WaterCanvasSettingsModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  uiState: WaterCanvasUiState,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  isChildModalOpen: Boolean = false,
  onOpenDifficultyInfo: () -> Unit = {},
  onDismiss: () -> Unit,
  onSelectCanvasBackground: (Color) -> Unit,
  onOpenCustomBackgroundPicker: () -> Unit,
  onSelectPageDecoration: (FreeCanvasPageDecoration) -> Unit,
  onSelectPageDecorationType: (FreeCanvasPageDecorationType) -> Unit = {},
  onSelectBrushSlot: (Int) -> Unit,
  onOpenCustomBrushColorPicker: () -> Unit,
  onSelectDifficulty: (WaterCanvasDifficulty) -> Unit,
  onBackgroundMusicVolumeChange: (Int) -> Unit = {},
  onToggleBackgroundMusicMute: () -> Unit = {},
  onSoundEffectsVolumeChange: (Int) -> Unit = {},
  onToggleSoundEffectsMute: () -> Unit = {},
) {
  val blurEnabled = !disableBlur && canvasBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val listScrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)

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
    listScrollState.isScrollInProgress,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f ||
          listScrollState.isScrollInProgress)
    ) {
      while (true) {
        withFrameNanos {
          canvasBackdrop.invalidateConsumers()
        }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible && !isChildModalOpen) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) canvasBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = WaterModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = WaterModalDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)),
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
          animationSpec = tween(200, easing = WaterModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val popupShape = RoundedCornerShape(30.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = popupShape,
          color = Color.Transparent,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 680.dp)
              .fillMaxWidth()
              .heightIn(max = 640.dp)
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
              .testTag("water_canvas_settings_popup"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(
                  backdrop = canvasBackdrop,
                  enabled = blurEnabled,
                  shape = popupShape,
                  scrollOffsetProvider = {
                    (swipeState.offsetPx + backProgress.value * 1000f).roundToInt()
                  },
                )
                .background(popupTint)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              PopupDragHandleBar(verticalPadding = 2.dp)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                  Text(
                    text = stringResource(R.string.water_canvas_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                val closeInteraction = remember { MutableInteractionSource() }
                val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
                IconButton(
                  onClick = {
                    closeTactile.triggerClickBounce()
                    onDismiss()
                  },
                  interactionSource = closeInteraction,
                  modifier =
                    Modifier.size(48.dp)
                      .tactileScale(closeTactile)
                      .testTag("water_canvas_settings_close_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              thickness = 1.dp,
            )

            Box(
              modifier =
                Modifier.weight(1f, fill = false)
                  .fillMaxWidth()
                  .verticalScrollEdgeFade(listScrollState)
                  .nestedScroll(swipeNestedScroll)
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .verticalScroll(listScrollState)
                    .testTag("water_canvas_settings_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Group 1: Canvas (Background color & Page decorations)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_canvas),
                  testTag = "water_canvas_settings_group_canvas",
                  initiallyExpanded = false,
                  iconAnimKind = SettingsGroupIconAnim.CANVAS,
                  iconContent = {
                    Icon(
                      imageVector = Icons.Rounded.FormatColorFill,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  CanvasBackgroundSection(
                    selectedColor = uiState.canvasBackgroundColor,
                    onSelectPreset = onSelectCanvasBackground,
                    onOpenCustomPicker = onOpenCustomBackgroundPicker,
                  )
                  SettingsDivider()
                  PageDecorationSection(
                    selectedDecoration = uiState.pageDecoration,
                    selectedDecorationType = uiState.pageDecorationType,
                    canvasBackgroundColor = uiState.canvasBackgroundColor,
                    onSelectDecoration = onSelectPageDecoration,
                    onSelectDecorationType = onSelectPageDecorationType,
                  )
                }

                // Group 2: Brush (Color customization ONLY — no thickness slider)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_brush),
                  testTag = "water_canvas_settings_group_brush",
                  initiallyExpanded = false,
                  iconAnimKind = SettingsGroupIconAnim.BRUSH,
                  iconContent = {
                    Icon(
                      imageVector = Icons.Rounded.Brush,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  WaterBrushColorOnlySection(
                    paletteColors = uiState.brushPaletteColors,
                    selectedSlotIndex = uiState.selectedBrushSlotIndex,
                    customColor = uiState.customBrushColor,
                    onSelectSlot = onSelectBrushSlot,
                    onOpenCustomPicker = onOpenCustomBrushColorPicker,
                  )
                }

                // Group 3: Game (Difficulty: Easy, Normal default, Hard, Extreme — each with icon)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_game),
                  testTag = "water_canvas_settings_group_game",
                  initiallyExpanded = false,
                  iconAnimKind = SettingsGroupIconAnim.TOOLS,
                  iconContent = {
                    Icon(
                      imageVector = Icons.Rounded.SportsEsports,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  WaterDifficultySection(
                    selectedDifficulty = uiState.difficulty,
                    onSelectDifficulty = onSelectDifficulty,
                    onOpenLearnMore = onOpenDifficultyInfo,
                  )
                }

                // Group 4: Sound (Background Music & Sound Effects sliders with mute/unmute buttons)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_sound),
                  testTag = "water_canvas_settings_group_sound",
                  initiallyExpanded = false,
                  iconAnimKind = SettingsGroupIconAnim.SOUND,
                  iconContent = {
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  WaterSoundVolumeControl(
                    title = stringResource(R.string.water_canvas_sound_bg_music_title),
                    leadingIcon = Icons.Rounded.MusicNote,
                    percent = uiState.backgroundMusicVolumePercent,
                    cardTag = "water_sound_bg_music_card",
                    muteButtonTag = "water_sound_bg_music_mute_button",
                    sliderTag = "water_sound_bg_music_slider",
                    percentBadgeTag = "water_sound_bg_music_percent",
                    onToggleMute = onToggleBackgroundMusicMute,
                    onPercentChange = onBackgroundMusicVolumeChange,
                  )
                  SettingsDivider()
                  WaterSoundVolumeControl(
                    title = stringResource(R.string.water_canvas_sound_sfx_title),
                    leadingIcon = Icons.Rounded.GraphicEq,
                    percent = uiState.soundEffectsVolumePercent,
                    cardTag = "water_sound_sfx_card",
                    muteButtonTag = "water_sound_sfx_mute_button",
                    sliderTag = "water_sound_sfx_slider",
                    percentBadgeTag = "water_sound_sfx_percent",
                    onToggleMute = onToggleSoundEffectsMute,
                    onPercentChange = onSoundEffectsVolumeChange,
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
private fun WaterBrushColorOnlySection(
  paletteColors: List<Color>,
  selectedSlotIndex: Int,
  customColor: Color?,
  onSelectSlot: (Int) -> Unit,
  onOpenCustomPicker: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("water_brush_color_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.ColorLens,
      title = stringResource(R.string.water_canvas_brush_color_title),
    )
    Text(
      text = stringResource(R.string.water_canvas_brush_color_subtitle),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val customActive = customColor != null
    val customBrush =
      remember {
        Brush.sweepGradient(
          listOf(
            Color(0xFFEF4444),
            Color(0xFFF59E0B),
            Color(0xFF10B981),
            Color(0xFF3B82F6),
            Color(0xFF8B5CF6),
            Color(0xFFEF4444),
          )
        )
      }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      paletteColors.forEachIndexed { slotIndex, color ->
        val selected = !customActive && selectedSlotIndex == slotIndex
        val interaction = remember { MutableInteractionSource() }
        val tactile = rememberTactileMotion(interaction, pressedScale = 0.88f)
        val checkTint = if (color.luminance() > 0.5f) Color(0xFF18181B) else Color.White

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .tactileScale(tactile)
              .clip(CircleShape)
              .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
              ) {
                tactile.triggerClickBounce()
                onSelectSlot(slotIndex)
              }
              .semantics {
                contentDescription = "Water brush color ${slotIndex + 1}"
                this.selected = selected
              }
              .testTag("water_brush_color_swatch_$slotIndex"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                  width = if (selected) 2.5.dp else 1.2.dp,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                ),
          ) {
            if (selected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      val customInteraction = remember { MutableInteractionSource() }
      val customTactile = rememberTactileMotion(customInteraction, pressedScale = 0.88f)
      val displayCustomColor = customColor ?: paletteColors.getOrElse(selectedSlotIndex) { WaterCanvasBrushPalette.defaultColor }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.weight(1f)
            .heightIn(min = 48.dp)
            .tactileScale(customTactile)
            .clip(CircleShape)
            .clickable(
              interactionSource = customInteraction,
              indication = LocalIndication.current,
              role = Role.Button,
            ) {
              customTactile.triggerClickBounce()
              onOpenCustomPicker()
            }
            .semantics { contentDescription = "Custom brush color" }
            .testTag("water_brush_custom_color_button"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .then(
                if (customActive) Modifier.background(displayCustomColor)
                else Modifier.background(customBrush)
              )
              .border(
                width = if (customActive) 2.5.dp else 1.2.dp,
                color =
                  if (customActive) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
              ),
        ) {
          val iconTint =
            if (customActive) {
              if (displayCustomColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
            } else {
              Color.White
            }
          Icon(
            imageVector = if (customActive) Icons.Rounded.Check else Icons.Rounded.Palette,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun waterDifficultyLabel(diff: WaterCanvasDifficulty): String =
  when (diff) {
    WaterCanvasDifficulty.EASY -> stringResource(R.string.water_canvas_difficulty_easy)
    WaterCanvasDifficulty.MEDIUM -> stringResource(R.string.water_canvas_difficulty_medium)
    WaterCanvasDifficulty.HARD -> stringResource(R.string.water_canvas_difficulty_hard)
    WaterCanvasDifficulty.EXTREME -> stringResource(R.string.water_canvas_difficulty_extreme)
    WaterCanvasDifficulty.IMPOSSIBLE -> stringResource(R.string.water_canvas_difficulty_impossible)
  }

private fun waterDifficultyIcon(diff: WaterCanvasDifficulty) =
  when (diff) {
    WaterCanvasDifficulty.EASY -> Icons.Rounded.Spa
    WaterCanvasDifficulty.MEDIUM -> Icons.Rounded.Balance
    WaterCanvasDifficulty.HARD -> Icons.Rounded.LocalFireDepartment
    WaterCanvasDifficulty.EXTREME -> Icons.Rounded.Bolt
    WaterCanvasDifficulty.IMPOSSIBLE -> Icons.Rounded.Dangerous
  }

@Composable
private fun WaterDifficultySection(
  selectedDifficulty: WaterCanvasDifficulty,
  onSelectDifficulty: (WaterCanvasDifficulty) -> Unit,
  onOpenLearnMore: () -> Unit,
) {
  val selectedLabel = waterDifficultyLabel(selectedDifficulty)
  val selectedIcon = waterDifficultyIcon(selectedDifficulty)
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = selectedDifficulty.ordinal,
      isActive = sliderMotion.isActive,
    )

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().testTag("water_difficulty_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(modifier = Modifier.weight(1f)) {
        SettingTitleRow(
          icon = Icons.Rounded.Balance,
          title = stringResource(R.string.water_canvas_difficulty_title),
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          shape = CircleShape,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier =
            Modifier.graphicsLayer {
              val s = sliderMotion.badgeScale()
              scaleX = s
              scaleY = s
            }
              .semantics(mergeDescendants = true) {
                contentDescription = selectedLabel
              }
              .testTag("water_difficulty_selected_badge"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
          ) {
            Icon(
              imageVector = selectedIcon,
              contentDescription = null,
              tint =
                if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = selectedLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color =
                if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
        val infoInteraction = remember { MutableInteractionSource() }
        val infoTactile = rememberTactileMotion(infoInteraction, pressedScale = 0.88f)
        val learnMoreDesc = stringResource(R.string.cd_water_difficulty_learn_more)
        IconButton(
          onClick = {
            infoTactile.triggerClickBounce()
            onOpenLearnMore()
          },
          interactionSource = infoInteraction,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(infoTactile)
              .semantics { contentDescription = learnMoreDesc }
              .testTag("water_difficulty_learn_more_button"),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(30.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 180f },
              )
            }
          }
        }
      }
    }

    Slider(
      value = selectedDifficulty.ordinal.toFloat(),
      onValueChange = { rawValue ->
        val nextIndex = rawValue.roundToInt().coerceIn(0, WaterCanvasDifficulty.entries.lastIndex)
        sliderHaptics.onStepCandidate(nextIndex)
        onSelectDifficulty(WaterCanvasDifficulty.entries[nextIndex])
      },
      valueRange = 0f..WaterCanvasDifficulty.entries.lastIndex.toFloat(),
      steps = WaterCanvasDifficulty.entries.size - 2,
      interactionSource = sliderInteraction,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
          inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        ),
      modifier =
        Modifier.fillMaxWidth()
          .graphicsLayer {
            scaleX = sliderMotion.trackScaleX()
            scaleY = sliderMotion.trackScaleY()
          }
          .semantics {
            stateDescription = selectedLabel
          }
          .testTag("water_difficulty_slider"),
    )
  }
}

@Composable
internal fun WaterDifficultyInfoDialog(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val infoShowing = visibleState.currentState || visibleState.targetState
  val infoTransitioning = visibleState.currentState != visibleState.targetState
  val popupShape = RoundedCornerShape(28.dp)
  val popupTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val infoScrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }

  LaunchedEffect(visible) {
    if (visible) backProgress.snapTo(0f)
  }
  LaunchedEffect(infoShowing) {
    if (!infoShowing) backProgress.snapTo(0f)
  }

  LaunchedEffect(
    blurEnabled,
    infoShowing,
    infoTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
    infoScrollState.isScrollInProgress,
  ) {
    if (
      blurEnabled &&
        infoShowing &&
        (infoTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f ||
          infoScrollState.isScrollInProgress)
    ) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) backdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = WaterModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = WaterModalDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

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
          initialOffsetY = { it / 2 },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 400f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ) + scaleIn(initialScale = 0.94f, animationSpec = tween(180, easing = LinearOutSlowInEasing)),
      exit =
        slideOutVertically(
          targetOffsetY = { it / 2 },
          animationSpec = tween(170, easing = WaterModalAccelerateEasing),
        ) + fadeOut(tween(140, easing = FastOutSlowInEasing)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = popupShape,
          color = Color.Transparent,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 520.dp)
              .fillMaxWidth()
              .heightIn(max = 580.dp)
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
              .testTag("water_difficulty_info_dialog"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = blurEnabled,
                  shape = popupShape,
                  scrollOffsetProvider = {
                    (swipeState.offsetPx + backProgress.value * 1000f).roundToInt()
                  },
                )
                .background(popupTint)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              PopupDragHandleBar(verticalPadding = 2.dp)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.Info,
                      contentDescription = null,
                      modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = 180f },
                    )
                  }
                }
                Text(
                  text = stringResource(R.string.water_difficulty_info_title),
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              thickness = 1.dp,
            )

            Column(
              modifier =
                Modifier.weight(1f, fill = false)
                  .fillMaxWidth()
                  .nestedScroll(swipeNestedScroll)
                  .verticalScroll(infoScrollState),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              WaterDifficultyInfoRow(
                icon = Icons.Rounded.Spa,
                title = stringResource(R.string.water_canvas_difficulty_easy),
                body = stringResource(R.string.water_difficulty_info_easy_body),
              )
              WaterDifficultyInfoRow(
                icon = Icons.Rounded.Balance,
                title = stringResource(R.string.water_canvas_difficulty_medium),
                body = stringResource(R.string.water_difficulty_info_medium_body),
              )
              WaterDifficultyInfoRow(
                icon = Icons.Rounded.LocalFireDepartment,
                title = stringResource(R.string.water_canvas_difficulty_hard),
                body = stringResource(R.string.water_difficulty_info_hard_body),
              )
              WaterDifficultyInfoRow(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.water_canvas_difficulty_extreme),
                body = stringResource(R.string.water_difficulty_info_extreme_body),
              )
              WaterDifficultyInfoRow(
                icon = Icons.Rounded.Dangerous,
                title = stringResource(R.string.water_canvas_difficulty_impossible),
                body = stringResource(R.string.water_difficulty_info_impossible_body),
              )
            }

            val okInteraction = remember { MutableInteractionSource() }
            val okTactile = rememberTactileMotion(okInteraction, pressedScale = 0.95f)
            Button(
              onClick = {
                okTactile.triggerClickBounce()
                onDismiss()
              },
              interactionSource = okInteraction,
              shape = CircleShape,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .tactileScale(okTactile)
                  .testTag("water_difficulty_info_ok_button"),
            ) {
              Text(
                text = stringResource(R.string.water_canvas_intro_ok),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WaterDifficultyInfoRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  body: String,
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(34.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun WaterSoundVolumeControl(
  title: String,
  leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
  percent: Int,
  cardTag: String,
  muteButtonTag: String,
  sliderTag: String,
  percentBadgeTag: String,
  onToggleMute: () -> Unit,
  onPercentChange: (Int) -> Unit,
) {
  val safePercent = percent.coerceIn(0, 100)
  val isMuted = safePercent <= 0
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = safePercent,
      isActive = sliderMotion.isActive,
    )
  val muteInteraction = remember { MutableInteractionSource() }
  val muteTactile = rememberTactileMotion(muteInteraction, pressedScale = 0.88f)
  val muteContentDesc =
    stringResource(
      id = if (isMuted) R.string.cd_unmute_sound else R.string.cd_mute_sound,
      title,
    )

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().testTag(cardTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SettingTitleRow(
          icon = leadingIcon,
          title = title,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier =
            Modifier.graphicsLayer {
              val s = sliderMotion.badgeScale()
              scaleX = s
              scaleY = s
            }
              .semantics(mergeDescendants = true) {}
              .testTag(percentBadgeTag),
        ) {
          Text(
            text = "$safePercent%",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color =
              if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
        FilledTonalIconButton(
          onClick = {
            muteTactile.triggerClickBounce()
            onToggleMute()
          },
          interactionSource = muteInteraction,
          colors =
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor =
                if (isMuted) MaterialTheme.colorScheme.surfaceContainerHighest
                else MaterialTheme.colorScheme.primaryContainer,
              contentColor =
                if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          modifier =
            Modifier.size(48.dp)
              .tactileScale(muteTactile)
              .semantics {
                selected = isMuted
                contentDescription = muteContentDesc
                stateDescription = if (isMuted) "Muted" else "Unmuted"
              }
              .testTag(muteButtonTag),
        ) {
          Icon(
            imageVector =
              if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
              else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    Slider(
      value = safePercent.toFloat(),
      onValueChange = { value ->
        val next = value.roundToInt().coerceIn(0, 100)
        sliderHaptics.onStepCandidate(next)
        onPercentChange(next)
      },
      valueRange = 0f..100f,
      interactionSource = sliderInteraction,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .graphicsLayer {
            scaleX = sliderMotion.trackScaleX()
            scaleY = sliderMotion.trackScaleY()
          }
          .testTag(sliderTag),
    )
  }
}
