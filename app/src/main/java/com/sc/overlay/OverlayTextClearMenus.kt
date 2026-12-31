package com.sc.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.applySwipeDownDismiss
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSliderHaptics
import com.sc.ui.components.rememberSliderTouchMotion
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import kotlin.math.roundToInt

@Composable
internal fun FloatingTextSettingsMenu(
  fontSizeWorld: Float,
  selectedColorIndex: Int,
  paletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  checkboxEveryLine: Boolean = false,
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  enableEdgeFadeout: Boolean = false,
  onFontSizeChange: (Float) -> Unit,
  onSelectColorIndex: (Int) -> Unit,
  onToggleCheckboxEveryLine: (Boolean) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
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
        .overlayPopupBottomFade(enabled = enableEdgeFadeout, swipeOffsetPx = swipeState.offsetPx)
        .testTag("overlay_text_settings_menu"),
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
            text = stringResource(R.string.text_font_size_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = stringResource(R.string.unit_px_value, fontSizeWorld.roundToInt()),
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

      HorizontalDivider(color = dividerColor, thickness = 1.dp)

      val checkboxRowInteraction = remember { MutableInteractionSource() }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
              interactionSource = checkboxRowInteraction,
              indication = LocalIndication.current,
              role = Role.Switch,
            ) {
              onToggleCheckboxEveryLine(!checkboxEveryLine)
            }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("overlay_text_checkbox_every_line_row"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f).padding(end = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Checklist,
            contentDescription = null,
            tint =
              if (checkboxEveryLine) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          SingleLineAutoSizeText(
            text = stringResource(R.string.checkbox_every_line_title),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Switch(
          checked = checkboxEveryLine,
          onCheckedChange = onToggleCheckboxEveryLine,
          colors =
            SwitchDefaults.colors(
              checkedTrackColor = MaterialTheme.colorScheme.primary,
              checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier.height(24.dp)
              .scale(0.76f)
              .testTag("overlay_text_checkbox_every_line_switch"),
        )
      }
    }
  }
}

@Composable
internal fun FloatingClearConfirmMenu(
  transparency: OverlayTransparency = OverlayTransparency.OPAQUE,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  enableEdgeFadeout: Boolean = false,
  onConfirmClear: () -> Unit,
  onCancel: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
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
        .overlayPopupBottomFade(enabled = enableEdgeFadeout, swipeOffsetPx = swipeState.offsetPx)
        .testTag("overlay_clear_confirm_menu"),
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
