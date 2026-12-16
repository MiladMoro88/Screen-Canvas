package com.sc.overlay

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.HueSpectrumBar
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SaturationValuePad
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.applySwipeDownDismiss
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSliderHaptics
import com.sc.ui.components.rememberSliderTouchMotion
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import com.sc.ui.components.verticalScrollEdgeFade
import kotlin.math.roundToInt

private const val OVERLAY_POPUP_ANIM_MS = 180

@Composable
internal fun OverlayGestureColorPickerPopup(
  isHighlight: Boolean,
  selectedColor: Color,
  paletteColors: List<Color>,
  transparency: OverlayTransparency,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onSelectColor: (Color) -> Unit,
  onUpdateSlotColor: (Int, Color) -> Unit,
  onResetSlotColor: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_POPUP_ANIM_MS, easing = FastOutSlowInEasing),
      label = "gestureColorPopupBg",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val initialActiveIndex =
    paletteColors.indexOfFirst { it.toArgb() == selectedColor.toArgb() }.coerceAtLeast(0)
  var editingSlotIndex by remember(isHighlight) { mutableIntStateOf(initialActiveIndex) }
  var showCustomEditor by remember(isHighlight) { mutableStateOf(false) }

  val currentSlotColor =
    paletteColors.getOrElse(editingSlotIndex) {
      if (isHighlight) CanvasHighlightPalette.defaultColor else CanvasPalette.defaultColor
    }
  val defaultSlotColor =
    if (isHighlight) {
      CanvasHighlightPalette.colors.getOrNull(editingSlotIndex)?.color
        ?: CanvasHighlightPalette.defaultColor
    } else {
      CanvasPalette.colors.getOrNull(editingSlotIndex)?.color ?: CanvasPalette.defaultColor
    }

  var hue by remember { mutableFloatStateOf(0f) }
  var saturation by remember { mutableFloatStateOf(1f) }
  var value by remember { mutableFloatStateOf(1f) }

  LaunchedEffect(editingSlotIndex, currentSlotColor, showCustomEditor) {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(currentSlotColor.toArgb(), hsv)
    hue = hsv[0]
    saturation = hsv[1]
    value = hsv[2]
  }

  val pendingColor =
    Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
  val isModified = pendingColor.toArgb() != defaultSlotColor.toArgb()

  val bodyScrollState = rememberScrollState()
  val swipeState =
    rememberSwipeDownDismissState(
      resetKey = isHighlight to selectedColor.toArgb(),
      onDismiss = onDismiss,
    )
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)

  val popupShape = RoundedCornerShape(26.dp)
  Surface(
    shape = popupShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.widthIn(max = 264.dp)
        .fillMaxWidth()
        .heightIn(max = 460.dp)
        .applySwipeDownDismiss(swipeState)
        .pointerInput(Unit) { detectTapGestures {} }
        .testTag(
          if (isHighlight) "overlay_gesture_highlight_color_popup"
          else "overlay_gesture_brush_color_popup"
        ),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = popupShape,
        )
          .background(containerColor)
          .padding(horizontal = 16.dp, vertical = 12.dp),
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = if (isHighlight) Icons.Rounded.ColorLens else Icons.Rounded.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Column {
              Text(
                text =
                  stringResource(
                    if (isHighlight) R.string.highlight_palette_title else R.string.brush_palette_title
                  ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  stringResource(
                    if (isHighlight) R.string.highlight_palette_subtitle
                    else R.string.brush_palette_subtitle
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          OverlayPopupCloseButton(
            onDismiss = onDismiss,
            testTag = "overlay_gesture_color_popup_close",
          )
        }
      }

      HorizontalDivider(color = dividerColor, thickness = 1.dp)

      Box(
        modifier =
          Modifier.weight(1f, fill = false)
            .fillMaxWidth()
            .verticalScrollEdgeFade(bodyScrollState)
            .nestedScroll(swipeNestedScroll)
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(bodyScrollState),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

      val rows = remember(paletteColors) { paletteColors.chunked(5) }
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { rowIndex, rowColors ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
              if (paletteColors.size <= 4) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
          ) {
            rowColors.forEachIndexed { colIndex, swatchColor ->
              val slotIndex = rowIndex * 5 + colIndex
              val slotName =
                if (isHighlight) {
                  CanvasHighlightPalette.colors.getOrNull(slotIndex)?.name
                    ?: "Slot ${slotIndex + 1}"
                } else {
                  CanvasPalette.colors.getOrNull(slotIndex)?.name ?: "Slot ${slotIndex + 1}"
                }
              val isSelected = selectedColor.toArgb() == swatchColor.toArgb()
              val isEditingThis = showCustomEditor && editingSlotIndex == slotIndex
              val scale by
                animateFloatAsState(
                  targetValue = if (isSelected || isEditingThis) 1.1f else 1f,
                  animationSpec = tween(140, easing = FastOutSlowInEasing),
                  label = "gestureSwatchScale",
                )
              val checkTint =
                if (swatchColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
              val interaction = remember { MutableInteractionSource() }
              val tactile = rememberTactileMotion(interaction, pressedScale = 0.86f)

              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(36.dp)
                    .scale(scale)
                    .tactileScale(tactile)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                      width = if (isSelected || isEditingThis) 2.5.dp else 1.dp,
                      color =
                        when {
                          isEditingThis -> MaterialTheme.colorScheme.primary
                          isSelected -> MaterialTheme.colorScheme.onSurface
                          else -> MaterialTheme.colorScheme.outlineVariant
                        },
                      shape = CircleShape,
                    )
                    .clickable(
                      interactionSource = interaction,
                      indication = LocalIndication.current,
                      role = Role.RadioButton,
                    ) {
                      tactile.triggerClickBounce()
                      editingSlotIndex = slotIndex
                      onSelectColor(swatchColor)
                    }
                    .semantics { contentDescription = "$slotName color" }
                    .testTag("overlay_gesture_palette_slot_$slotIndex"),
              ) {
                if (isSelected) {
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
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val view = LocalView.current
        val customizeInteraction = remember { MutableInteractionSource() }
        val customizeTactile = rememberTactileMotion(customizeInteraction, pressedScale = 0.94f)
        TextButton(
          onClick = {
            val next = !showCustomEditor
            customizeTactile.triggerClickBounce(performHaptic = false)
            AppHaptics.performExpandCollapse(view, expanded = next)
            showCustomEditor = next
          },
          interactionSource = customizeInteraction,
          modifier =
            Modifier.weight(1f, fill = false)
              .tactileScale(customizeTactile)
              .testTag("overlay_gesture_toggle_customize_color"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          SingleLineAutoSizeText(
            text =
              if (showCustomEditor) stringResource(R.string.action_cancel)
              else stringResource(R.string.color_picker_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        val hex =
          "#${Integer.toHexString(selectedColor.toArgb()).uppercase().padStart(8, '0').takeLast(6)}"
        Text(
          text = "Slot ${editingSlotIndex + 1} • $hex",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(
        visible = showCustomEditor,
        enter = fadeIn(tween(150)) + expandVertically(tween(170)),
        exit =
          com.sc.ui.components.expressiveCollapseFadeOut() +
            shrinkVertically(
              shrinkTowards = Alignment.Top,
              animationSpec = com.sc.ui.components.ExpressiveCollapseSizeSpec,
            ),
      ) {
        val editorView = LocalView.current
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor, thickness = 1.dp)

          SaturationValuePad(
            hue = hue,
            saturation = saturation,
            value = value,
            onUpdateSv = { s, v ->
              saturation = s
              value = v
            },
          )

          HueSpectrumBar(
            hue = hue,
            onHueChange = { hue = it },
          )

          if (isModified) {
            val resetInteraction = remember { MutableInteractionSource() }
            val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.94f)
            OutlinedButton(
              onClick = {
                resetTactile.triggerClickBounce()
                val defaultHsv = FloatArray(3)
                AndroidColor.colorToHSV(defaultSlotColor.toArgb(), defaultHsv)
                hue = defaultHsv[0]
                saturation = defaultHsv[1]
                value = defaultHsv[2]
                onResetSlotColor(editingSlotIndex)
              },
              interactionSource = resetInteraction,
              shape = CircleShape,
              border = BorderStroke(1.dp, borderColor),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .height(42.dp)
                  .tactileScale(resetTactile)
                  .testTag("overlay_gesture_color_reset_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_reset_color),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val cancelInteraction = remember { MutableInteractionSource() }
            val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
            OutlinedButton(
              onClick = {
                cancelTactile.triggerClickBounce(performHaptic = false)
                AppHaptics.performExpandCollapse(editorView, expanded = false)
                showCustomEditor = false
              },
              interactionSource = cancelInteraction,
              shape = CircleShape,
              border = BorderStroke(1.dp, borderColor),
              modifier =
                Modifier.weight(1f)
                  .height(44.dp)
                  .tactileScale(cancelTactile)
                  .testTag("overlay_gesture_color_cancel_button"),
            ) {
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            val applyInteraction = remember { MutableInteractionSource() }
            val applyTactile = rememberTactileMotion(applyInteraction, pressedScale = 0.94f)
            Button(
              onClick = {
                applyTactile.triggerClickBounce()
                onUpdateSlotColor(editingSlotIndex, pendingColor)
                onSelectColor(pendingColor)
                showCustomEditor = false
              },
              interactionSource = applyInteraction,
              shape = CircleShape,
              modifier =
                Modifier.weight(1f)
                  .height(44.dp)
                  .tactileScale(applyTactile)
                  .testTag("overlay_gesture_color_apply_button"),
            ) {
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_apply_color),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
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

internal enum class OverlaySliderKind {
  BRUSH_SIZE,
  HIGHLIGHT_SIZE,
  HIGHLIGHT_OPACITY,
  ERASER_SIZE,
}

@Composable
internal fun OverlayGestureSliderPopup(
  kind: OverlaySliderKind,
  uiState: DrawingUiState,
  onValueChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  OverlayGestureSliderPopup(
    kind = kind,
    transparency = uiState.overlayTransparency,
    brushThicknessPx = uiState.brushThicknessPx,
    selectedColor = uiState.selectedColor,
    highlightThicknessPx = uiState.highlightThicknessPx,
    highlightOpacityPercent = uiState.highlightOpacityPercent,
    selectedHighlightColor = uiState.selectedHighlightColor,
    eraserThicknessPx = uiState.eraserThicknessPx,
    backdrop = null,
    blurEnabled = false,
    onValueChange = onValueChange,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun OverlayGestureSliderPopup(
  kind: OverlaySliderKind,
  transparency: OverlayTransparency,
  brushThicknessPx: Float,
  selectedColor: Color,
  highlightThicknessPx: Float,
  highlightOpacityPercent: Int,
  selectedHighlightColor: Color,
  eraserThicknessPx: Float,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onValueChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val highlightOpacityAlpha = highlightOpacityPercent.coerceIn(10, 100) / 100f
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_POPUP_ANIM_MS, easing = FastOutSlowInEasing),
      label = "gestureSliderPopupBg",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val title: String
  val valueLabel: String
  val currentValue: Float
  val valueRange: ClosedFloatingPointRange<Float>
  val accentColor: Color
  val popupTag: String

  when (kind) {
    OverlaySliderKind.BRUSH_SIZE -> {
      title = stringResource(R.string.brush_thickness_label)
      valueLabel = "${brushThicknessPx.roundToInt()} px"
      currentValue = brushThicknessPx
      valueRange = DrawingRepository.MIN_THICKNESS_PX..DrawingRepository.MAX_THICKNESS_PX
      accentColor = selectedColor
      popupTag = "overlay_gesture_brush_size_popup"
    }
    OverlaySliderKind.HIGHLIGHT_SIZE -> {
      title = stringResource(R.string.highlight_size_label)
      valueLabel = "${highlightThicknessPx.roundToInt()} px"
      currentValue = highlightThicknessPx
      valueRange =
        DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX..DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX
      accentColor = selectedHighlightColor.copy(alpha = highlightOpacityAlpha)
      popupTag = "overlay_gesture_highlight_size_popup"
    }
    OverlaySliderKind.HIGHLIGHT_OPACITY -> {
      title = stringResource(R.string.highlight_opacity_label)
      valueLabel = "$highlightOpacityPercent%"
      currentValue = highlightOpacityPercent.toFloat()
      valueRange =
        DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT.toFloat()..DrawingRepository
          .MAX_HIGHLIGHT_OPACITY_PERCENT
          .toFloat()
      accentColor = selectedHighlightColor.copy(alpha = highlightOpacityAlpha)
      popupTag = "overlay_gesture_highlight_opacity_popup"
    }
    OverlaySliderKind.ERASER_SIZE -> {
      title = stringResource(R.string.eraser_size_label)
      valueLabel = "${eraserThicknessPx.roundToInt()} px"
      currentValue = eraserThicknessPx
      valueRange =
        DrawingRepository.MIN_ERASER_THICKNESS_PX..DrawingRepository.MAX_ERASER_THICKNESS_PX
      accentColor = MaterialTheme.colorScheme.tertiary
      popupTag = "overlay_gesture_eraser_size_popup"
    }
  }

  val swipeState = rememberSwipeDownDismissState(resetKey = kind, onDismiss = onDismiss)
  val popupShape = RoundedCornerShape(26.dp)
  Surface(
    shape = popupShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(244.dp)
        .applySwipeDownDismiss(swipeState)
        .pointerInput(Unit) { detectTapGestures {} }
        .testTag(popupTag),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = popupShape,
        )
          .background(containerColor)
          .padding(horizontal = 16.dp, vertical = 12.dp),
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          when (kind) {
            OverlaySliderKind.BRUSH_SIZE ->
              Icon(
                imageVector = Icons.Rounded.Brush,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            OverlaySliderKind.HIGHLIGHT_SIZE ->
              Icon(
                painter = painterResource(id = R.drawable.ic_highlighter_tool),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            OverlaySliderKind.HIGHLIGHT_OPACITY ->
              Icon(
                imageVector = Icons.Rounded.Opacity,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            OverlaySliderKind.ERASER_SIZE ->
              Icon(
                painter = painterResource(id = R.drawable.ic_eraser_tool),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
          }
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          OverlayPopupCloseButton(
            onDismiss = onDismiss,
            testTag = "overlay_gesture_slider_popup_close",
          )
        }
      }
      }

      val sliderInteraction = remember { MutableInteractionSource() }
      val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
      val sliderHaptics =
        rememberSliderHaptics(
          currentStep = currentValue.roundToInt(),
          isActive = sliderMotion.isActive,
        )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(30.dp).graphicsLayer {
              val s = sliderMotion.dotScale()
              scaleX = s
              scaleY = s
            },
        ) {
          when (kind) {
            OverlaySliderKind.BRUSH_SIZE -> {
              val previewDp =
                with(LocalDensity.current) {
                  brushThicknessPx
                    .coerceIn(
                      DrawingRepository.MIN_THICKNESS_PX,
                      DrawingRepository.MAX_THICKNESS_PX,
                    )
                    .toDp()
                }
              Box(
                modifier =
                  Modifier.size(previewDp.coerceIn(3.dp, 26.dp))
                    .clip(CircleShape)
                    .background(selectedColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
              )
            }
            OverlaySliderKind.HIGHLIGHT_SIZE -> {
              val previewDp =
                with(LocalDensity.current) {
                  highlightThicknessPx
                    .coerceIn(
                      DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
                      DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
                    )
                    .toDp()
                }
              Box(
                modifier =
                  Modifier.size(width = 22.dp, height = (previewDp * 0.42f).coerceIn(3.dp, 26.dp))
                    .background(accentColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
              )
            }
            OverlaySliderKind.HIGHLIGHT_OPACITY -> {
              Box(
                modifier =
                  Modifier.size(width = 22.dp, height = 16.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
              )
            }
            OverlaySliderKind.ERASER_SIZE -> {
              val frac =
                (eraserThicknessPx - DrawingRepository.MIN_ERASER_THICKNESS_PX) /
                  (DrawingRepository.MAX_ERASER_THICKNESS_PX -
                    DrawingRepository.MIN_ERASER_THICKNESS_PX)
              val previewDp = (4f + frac.coerceIn(0f, 1f) * 24f).dp
              Box(
                modifier =
                  Modifier.size(previewDp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.5.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
              )
            }
          }
        }

        Slider(
          value = currentValue.coerceIn(valueRange.start, valueRange.endInclusive),
          onValueChange = { newValue ->
            sliderHaptics.onStepCandidate(newValue.roundToInt())
            onValueChange(newValue)
          },
          valueRange = valueRange,
          interactionSource = sliderInteraction,
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor =
                if (kind == OverlaySliderKind.HIGHLIGHT_OPACITY) accentColor.copy(alpha = 0.65f)
                else accentColor,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
          modifier =
            Modifier.weight(1f)
              .height(32.dp)
              .graphicsLayer {
                scaleX = sliderMotion.trackScaleX()
                scaleY = sliderMotion.trackScaleY()
              }
              .testTag("overlay_gesture_slider"),
        )
      }
    }
  }
}

@Composable
internal fun OverlayGestureSizePickerPopup(
  selectedSize: OverlaySize,
  transparency: OverlayTransparency,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onSelectSize: (OverlaySize) -> Unit,
  onDismiss: () -> Unit,
) {
  OverlaySegmentedOptionPopup(
    title = stringResource(R.string.overlay_size_title),
    icon = Icons.Rounded.PhotoSizeSelectLarge,
    transparency = transparency,
    backdrop = backdrop,
    blurEnabled = blurEnabled,
    popupTag = "overlay_gesture_size_picker_popup",
    options =
      listOf(
        Triple(OverlaySize.SMALL, stringResource(R.string.size_small), "overlay_gesture_size_small"),
        Triple(OverlaySize.MEDIUM, stringResource(R.string.size_medium), "overlay_gesture_size_medium"),
        Triple(OverlaySize.BIG, stringResource(R.string.size_big), "overlay_gesture_size_big"),
      ),
    selectedOption = selectedSize,
    onSelectOption = onSelectSize,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun OverlayGestureTransparencyPickerPopup(
  selectedTransparency: OverlayTransparency,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  onDismiss: () -> Unit,
) {
  OverlaySegmentedOptionPopup(
    title = stringResource(R.string.overlay_transparency_title),
    icon = Icons.Rounded.Contrast,
    transparency = selectedTransparency,
    backdrop = backdrop,
    blurEnabled = blurEnabled,
    popupTag = "overlay_gesture_transparency_picker_popup",
    options =
      listOf(
        Triple(
          OverlayTransparency.OPAQUE,
          stringResource(R.string.transparency_opaque),
          "overlay_gesture_transparency_opaque",
        ),
        Triple(
          OverlayTransparency.SEMI_TRANSPARENT,
          stringResource(R.string.transparency_semi),
          "overlay_gesture_transparency_semi",
        ),
        Triple(
          OverlayTransparency.TRANSPARENT,
          stringResource(R.string.transparency_transparent),
          "overlay_gesture_transparency_transparent",
        ),
      ),
    selectedOption = selectedTransparency,
    onSelectOption = onSelectTransparency,
    onDismiss = onDismiss,
  )
}

@Composable
private fun <T> OverlaySegmentedOptionPopup(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  transparency: OverlayTransparency,
  backdrop: BackdropCaptureState? = null,
  blurEnabled: Boolean = false,
  popupTag: String,
  options: List<Triple<T, String, String>>,
  selectedOption: T,
  onSelectOption: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  val effectiveBlur = blurEnabled && backdrop != null && transparency != OverlayTransparency.OPAQUE
  val targetAlpha = if (effectiveBlur) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
  val containerColor by
    animateColorAsState(
      targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = targetAlpha),
      animationSpec = tween(OVERLAY_POPUP_ANIM_MS, easing = FastOutSlowInEasing),
      label = "gestureOptionPopupBg",
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = targetAlpha)

  val swipeState = rememberSwipeDownDismissState(resetKey = popupTag, onDismiss = onDismiss)
  val popupShape = RoundedCornerShape(26.dp)
  Surface(
    shape = popupShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.width(244.dp)
        .applySwipeDownDismiss(swipeState)
        .pointerInput(Unit) { detectTapGestures {} }
        .testTag(popupTag),
  ) {
    Column(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = effectiveBlur,
          shape = popupShape,
        )
          .background(containerColor)
          .padding(horizontal = 16.dp, vertical = 12.dp),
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          OverlayPopupCloseButton(
            onDismiss = onDismiss,
            testTag = "overlay_gesture_option_popup_close",
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label, tag) ->
          val selected = value == selectedOption
          val interaction = remember { MutableInteractionSource() }
          val tactile = rememberTactileMotion(interaction, pressedScale = 0.95f)
          Surface(
            onClick = {
              tactile.triggerClickBounce()
              onSelectOption(value)
            },
            interactionSource = interaction,
            shape = CircleShape,
            color =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurface,
            modifier =
              Modifier.fillMaxWidth()
                .height(44.dp)
                .tactileScale(tactile)
                .testTag(tag),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              SingleLineAutoSizeText(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f, fill = false).padding(end = if (selected) 8.dp else 0.dp),
              )
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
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
private fun OverlayPopupCloseButton(
  onDismiss: () -> Unit,
  testTag: String,
) {
  val closeInteraction = remember { MutableInteractionSource() }
  val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(28.dp)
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
        .testTag(testTag),
  ) {
    Icon(
      imageVector = Icons.Rounded.Close,
      contentDescription = stringResource(R.string.cd_close_overlay),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp),
    )
  }
}
