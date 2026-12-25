package com.sc.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingRepository
import com.sc.drawing.OverlayTransparency
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.applySwipeDownDismiss
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSliderHaptics
import com.sc.ui.components.rememberSliderTouchMotion
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import kotlin.math.roundToInt

internal fun popoverContainerAlpha(transparency: OverlayTransparency): Float =
  if (transparency == OverlayTransparency.OPAQUE) 1f else 0.80f

internal fun hudToastContainerAlpha(transparency: OverlayTransparency): Float =
  if (transparency == OverlayTransparency.OPAQUE) 1f else 0.90f

internal fun hudToastShadowElevation(transparency: OverlayTransparency): Dp =
  if (transparency == OverlayTransparency.OPAQUE) 6.dp else 0.dp

internal fun Modifier.overlayPopupBottomFade(
  enabled: Boolean,
  swipeOffsetPx: Float,
  fadeHeight: Dp = 28.dp,
): Modifier {
  if (!enabled) return this
  return this.composed {
    val entryStrength = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(Unit) {
      entryStrength.snapTo(1f)
      entryStrength.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      )
    }
    this.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
      .drawWithContent {
        drawContent()
        val swipeStrength = (swipeOffsetPx / 16f).coerceIn(0f, 1f)
        val strength = maxOf(entryStrength.value.coerceIn(0f, 1f), swipeStrength)
        if (strength > 0.005f && size.height > 1f) {
          val fadePx = fadeHeight.toPx().coerceIn(1f, size.height * 0.45f)
          val bottomEdgeY = (size.height - swipeOffsetPx.coerceAtLeast(0f)).coerceIn(0f, size.height)
          val startY = (bottomEdgeY - fadePx).coerceAtLeast(0f)
          if (bottomEdgeY < size.height - 0.5f) {
            drawRect(
              color = Color.Transparent,
              topLeft = Offset(0f, bottomEdgeY),
              size = Size(size.width, size.height - bottomEdgeY),
              blendMode = BlendMode.Clear,
            )
          }
          if (bottomEdgeY > startY + 0.5f) {
            drawRect(
              brush =
                Brush.verticalGradient(
                  colors = listOf(Color.Black, Color.Black.copy(alpha = 1f - strength)),
                  startY = startY,
                  endY = bottomEdgeY,
                ),
              topLeft = Offset(0f, startY),
              size = Size(size.width, bottomEdgeY - startY),
              blendMode = BlendMode.DstIn,
            )
          }
        }
      }
  }
}

@Composable
internal fun FloatingBrushSettingsMenu(
  thicknessPx: Float,
  selectedColor: Color,
  paletteColors: List<Color>,
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  enableEdgeFadeout: Boolean = false,
  onThicknessChange: (Float) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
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
        .overlayPopupBottomFade(enabled = enableEdgeFadeout, swipeOffsetPx = swipeState.offsetPx)
        .testTag("overlay_brush_settings_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
          alwaysLive = true,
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
              text = stringResource(R.string.unit_px_value, thicknessPx.roundToInt()),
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
  enableEdgeFadeout: Boolean = false,
  onThicknessChange: (Float) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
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
        .overlayPopupBottomFade(enabled = enableEdgeFadeout, swipeOffsetPx = swipeState.offsetPx)
        .testTag("overlay_highlight_settings_menu"),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = menuShape,
          alwaysLive = true,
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
              text = stringResource(R.string.unit_px_value, thicknessPx.roundToInt()),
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
