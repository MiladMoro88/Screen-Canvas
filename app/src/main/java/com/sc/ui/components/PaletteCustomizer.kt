package com.sc.ui.components

import android.graphics.Color as AndroidColor
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ColorPickerDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ColorPickerAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)
private val SvValueShadeBrush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
private val HueSpectrumBrush =
  Brush.horizontalGradient(
    listOf(
      Color(0xFFFF0000),
      Color(0xFFFFFF00),
      Color(0xFF00FF00),
      Color(0xFF00FFFF),
      Color(0xFF0000FF),
      Color(0xFFFF00FF),
      Color(0xFFFF0000),
    )
  )

sealed interface PaletteEditTarget {
  val slotIndex: Int

  data class Brush(override val slotIndex: Int) : PaletteEditTarget

  data class Highlight(override val slotIndex: Int) : PaletteEditTarget

  data class CanvasBackground(
    val initialColor: Color,
    val defaultColor: Color = Color(0xFFFBF8FF),
  ) : PaletteEditTarget {
    override val slotIndex: Int = -1
  }

  data class TextPalette(
    override val slotIndex: Int,
    val autoContrastColor: Color,
  ) : PaletteEditTarget

  data class PlacedTextCustom(
    val textId: Long,
    val initialColor: Color,
    val defaultColor: Color,
  ) : PaletteEditTarget {
    override val slotIndex: Int = -1
  }

  data class WaterBrushCustom(
    override val slotIndex: Int,
    val initialColor: Color,
    val defaultColor: Color,
  ) : PaletteEditTarget
}

/**
 * Resolves which palette slot matches [selectedColor], falling back to slot 0 (first slot)
 * when no match is present or [selectedColor] is null.
 */
fun resolveSelectedPaletteSlot(paletteColors: List<Color>, selectedColor: Color?): Int {
  if (paletteColors.isEmpty() || selectedColor == null) return 0
  val targetArgb = selectedColor.toArgb()
  val idx = paletteColors.indexOfFirst { it.toArgb() == targetArgb }
  return if (idx >= 0) idx else 0
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrushPaletteSection(
  paletteColors: List<Color>,
  selectedColor: Color? = null,
  onClickSlot: (Int) -> Unit,
  onLongPressSlot: ((Int) -> Unit)? = null,
) {
  val isDarkTheme = isSystemInDarkTheme()
  val selectedBorderColor = if (isDarkTheme) Color.White else Color.Black
  val haptics = LocalHapticFeedback.current
  val selectedSlotIndex =
    remember(paletteColors, selectedColor) {
      resolveSelectedPaletteSlot(paletteColors, selectedColor)
    }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("brush_palette_card"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Palette,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = stringResource(R.string.brush_palette_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.brush_palette_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    val rows = remember(paletteColors) { paletteColors.chunked(5) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      rows.forEachIndexed { rowIndex, rowColors ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          rowColors.forEachIndexed { colIndex, color ->
            val slotIndex = rowIndex * 5 + colIndex
            val defaultSwatch = CanvasPalette.colors.getOrNull(slotIndex)
            val isModified =
              defaultSwatch != null && color.toArgb() != defaultSwatch.color.toArgb()
            val isSelectedSlot = slotIndex == selectedSlotIndex
            val slotLabel = defaultSwatch?.name ?: "Slot ${slotIndex + 1}"

            val swatchInteraction = remember { MutableInteractionSource() }
            val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.88f)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .tactileScale(swatchTactile)
                  .clip(CircleShape)
                  .combinedClickable(
                    interactionSource = swatchInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                      swatchTactile.triggerClickBounce()
                      onClickSlot(slotIndex)
                    },
                    onLongClick =
                      if (onLongPressSlot != null) {
                        {
                          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                          swatchTactile.triggerClickBounce()
                          onLongPressSlot(slotIndex)
                        }
                      } else {
                        null
                      },
                  )
                  .semantics {
                    contentDescription = "Customize $slotLabel color"
                    selected = isSelectedSlot
                  }
                  .testTag("app_palette_circle_$slotIndex"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(46.dp)
                    .then(
                      if (isSelectedSlot) {
                        Modifier.border(
                          width = 2.dp,
                          color = selectedBorderColor,
                          shape = CircleShape,
                        )
                      } else {
                        Modifier
                      }
                    ),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .background(color)
                      .border(
                        width = if (isModified) 2.dp else 1.5.dp,
                        color =
                          if (isModified) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                      ),
                ) {
                  if (isModified) {
                    val badgeTint =
                      if (color.luminance() > 0.5f) Color(0xFF18181B) else Color.White
                    Icon(
                      imageVector = Icons.Rounded.Edit,
                      contentDescription = null,
                      tint = badgeTint.copy(alpha = 0.88f),
                      modifier = Modifier.size(14.dp),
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HighlightPaletteSection(
  paletteColors: List<Color>,
  selectedColor: Color? = null,
  onClickSlot: (Int) -> Unit,
  onLongPressSlot: ((Int) -> Unit)? = null,
) {
  val isDarkTheme = isSystemInDarkTheme()
  val selectedBorderColor = if (isDarkTheme) Color.White else Color.Black
  val haptics = LocalHapticFeedback.current
  val selectedSlotIndex =
    remember(paletteColors, selectedColor) {
      resolveSelectedPaletteSlot(paletteColors, selectedColor)
    }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("highlight_palette_card"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.ColorLens,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = stringResource(R.string.highlight_palette_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.highlight_palette_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      paletteColors.forEachIndexed { slotIndex, color ->
        val defaultSwatch = CanvasHighlightPalette.colors.getOrNull(slotIndex)
        val isModified =
          defaultSwatch != null && color.toArgb() != defaultSwatch.color.toArgb()
        val isSelectedSlot = slotIndex == selectedSlotIndex
        val slotLabel = defaultSwatch?.name ?: "Slot ${slotIndex + 1}"

        val swatchInteraction = remember { MutableInteractionSource() }
        val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.88f)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(swatchTactile)
              .clip(CircleShape)
              .combinedClickable(
                interactionSource = swatchInteraction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                  swatchTactile.triggerClickBounce()
                  onClickSlot(slotIndex)
                },
                onLongClick =
                  if (onLongPressSlot != null) {
                    {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      swatchTactile.triggerClickBounce()
                      onLongPressSlot(slotIndex)
                    }
                  } else {
                    null
                  },
              )
              .semantics {
                contentDescription = "Customize highlight $slotLabel color"
                selected = isSelectedSlot
              }
              .testTag("app_highlight_palette_circle_$slotIndex"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(46.dp)
                .then(
                  if (isSelectedSlot) {
                    Modifier.border(
                      width = 2.dp,
                      color = selectedBorderColor,
                      shape = CircleShape,
                    )
                  } else {
                    Modifier
                  }
                ),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(40.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(
                    width = if (isModified) 2.dp else 1.5.dp,
                    color =
                      if (isModified) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape,
                  ),
            ) {
              if (isModified) {
                val badgeTint =
                  if (color.luminance() > 0.5f) Color(0xFF18181B) else Color.White
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = null,
                  tint = badgeTint.copy(alpha = 0.88f),
                  modifier = Modifier.size(14.dp),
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
fun AnimatedColorPickerModal(
  editingTarget: PaletteEditTarget?,
  brushPaletteColors: List<Color>,
  highlightPaletteColors: List<Color>,
  textPaletteColors: List<Color?> = emptyList(),
  disableBlur: Boolean = false,
  screenBackdrop: BackdropCaptureState? = null,
  visibleState: MutableTransitionState<Boolean>? = null,
  onDismiss: () -> Unit,
  onApplyColor: (PaletteEditTarget, Color) -> Unit,
  onResetColor: (PaletteEditTarget) -> Unit,
) {
  val effectiveVisibleState = visibleState ?: remember { MutableTransitionState(false) }.apply {
    targetState = editingTarget != null
  }
  val dialogShowing =
    effectiveVisibleState.currentState || effectiveVisibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }

  var lastTarget by remember { mutableStateOf<PaletteEditTarget>(PaletteEditTarget.Brush(0)) }
  if (editingTarget != null) {
    lastTarget = editingTarget
  }
  val activeTarget = editingTarget ?: lastTarget
  val activeSlotIndex = activeTarget.slotIndex
  val initialColor =
    when (activeTarget) {
      is PaletteEditTarget.Brush ->
        brushPaletteColors.getOrElse(activeSlotIndex) { CanvasPalette.defaultColor }
      is PaletteEditTarget.Highlight ->
        highlightPaletteColors.getOrElse(activeSlotIndex) { CanvasHighlightPalette.defaultColor }
      is PaletteEditTarget.CanvasBackground -> activeTarget.initialColor
      is PaletteEditTarget.TextPalette ->
        textPaletteColors.getOrNull(activeSlotIndex) ?: activeTarget.autoContrastColor
      is PaletteEditTarget.PlacedTextCustom -> activeTarget.initialColor
      is PaletteEditTarget.WaterBrushCustom -> activeTarget.initialColor
    }
  val defaultColor =
    when (activeTarget) {
      is PaletteEditTarget.Brush ->
        CanvasPalette.colors.getOrNull(activeSlotIndex)?.color ?: CanvasPalette.defaultColor
      is PaletteEditTarget.Highlight ->
        CanvasHighlightPalette.colors.getOrNull(activeSlotIndex)?.color
          ?: CanvasHighlightPalette.defaultColor
      is PaletteEditTarget.CanvasBackground -> activeTarget.defaultColor
      is PaletteEditTarget.TextPalette ->
        if (activeSlotIndex == 0) activeTarget.autoContrastColor
        else {
          val fallbackColors = listOf(0xFFE53935, 0xFF1E88E5, 0xFF2E7D32, 0xFF8E24AA)
          Color(fallbackColors.getOrElse(activeSlotIndex - 1) { 0xFF1E88E5 })
        }
      is PaletteEditTarget.PlacedTextCustom -> activeTarget.defaultColor
      is PaletteEditTarget.WaterBrushCustom -> activeTarget.defaultColor
    }

  var hue by remember { mutableFloatStateOf(0f) }
  var saturation by remember { mutableFloatStateOf(1f) }
  var value by remember { mutableFloatStateOf(1f) }
  var syncedTargetKey by remember { mutableStateOf<Pair<PaletteEditTarget, Int>?>(null) }

  if (editingTarget != null) {
    val currentKey = editingTarget to initialColor.toArgb()
    if (syncedTargetKey != currentKey) {
      val hsv = FloatArray(3)
      AndroidColor.colorToHSV(initialColor.toArgb(), hsv)
      hue = hsv[0]
      saturation = hsv[1]
      value = hsv[2]
      syncedTargetKey = currentKey
    }
  } else if (!dialogShowing && syncedTargetKey != null) {
    syncedTargetKey = null
  }

  LaunchedEffect(editingTarget, initialColor) {
    if (editingTarget != null) {
      backProgress.snapTo(0f)
    }
  }
  LaunchedEffect(dialogShowing) {
    if (!dialogShowing) {
      backProgress.snapTo(0f)
    }
  }

  val pendingColor =
    Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
  val animatedPreviewState =
    animateColorAsState(
      targetValue = pendingColor,
      animationSpec = tween(90, easing = FastOutSlowInEasing),
      label = "pickerPreview",
    )
  val isModified = pendingColor.toArgb() != defaultColor.toArgb()
  val blurEnabled = !disableBlur
  val pickerTransitioning =
    effectiveVisibleState.currentState != effectiveVisibleState.targetState
  val swipeState = rememberSwipeDownDismissState(resetKey = editingTarget != null, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)
  val predictiveBackRunning =
    backProgress.isRunning || swipeState.isDragging || swipeState.offsetPx > 0.5f

  LaunchedEffect(blurEnabled, pickerTransitioning, predictiveBackRunning) {
    if (blurEnabled && (pickerTransitioning || predictiveBackRunning)) {
      while (true) {
        withFrameNanos { screenBackdrop?.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = editingTarget != null) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) {
            screenBackdrop?.invalidateConsumers()
          }
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = ColorPickerAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = ColorPickerDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = effectiveVisibleState,
      enter = fadeIn(tween(140, easing = FastOutSlowInEasing)),
      exit = fadeOut(tween(120, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value.coerceIn(0f, 1f), swipeFrac)
      val scrimAlpha = (0.52f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.52f)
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
      visibleState = effectiveVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { fullHeight -> fullHeight },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 380f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { fullHeight -> fullHeight },
          animationSpec = tween(200, easing = ColorPickerAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val pickerShape = RoundedCornerShape(32.dp)
      val dialogTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = pickerShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
              Modifier.widthIn(max = 360.dp)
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
                .testTag("color_picker_dialog"),
        ) {
        CompositionLocalProvider(
          LocalStaticBlurInsetMode provides StaticBlurInsetMode.SYSTEM_BARS_AND_CUTOUT
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = pickerShape,
                scrollOffsetProvider = {
                  (swipeState.offsetPx + backProgress.value * 1000f).roundToInt()
                },
              scrimOverlayAlpha =
                run {
                  val swipeFrac =
                    (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
                  val dismissFrac = maxOf(backProgress.value.coerceIn(0f, 1f), swipeFrac)
                  (0.52f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.52f)
                },
            )
              .background(dialogTint)
              .nestedScroll(swipeNestedScroll)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 20.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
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
            ) {
              Box(
                modifier =
                  Modifier.size(42.dp)
                    .clip(CircleShape)
                    .drawBehind { drawCircle(animatedPreviewState.value) }
                    .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
              )
              Column {
                val slotName =
                  when (activeTarget) {
                    is PaletteEditTarget.Brush ->
                      CanvasPalette.colors.getOrNull(activeSlotIndex)?.name
                        ?: "Slot ${activeSlotIndex + 1}"
                    is PaletteEditTarget.Highlight ->
                      CanvasHighlightPalette.colors.getOrNull(activeSlotIndex)?.name
                        ?: "Slot ${activeSlotIndex + 1}"
                    is PaletteEditTarget.CanvasBackground ->
                      stringResource(R.string.canvas_background_title)
                    is PaletteEditTarget.TextPalette ->
                      "${stringResource(R.string.settings_group_text)} • Slot ${activeSlotIndex + 1}"
                    is PaletteEditTarget.PlacedTextCustom ->
                      stringResource(R.string.placed_text_options_title)
                    is PaletteEditTarget.WaterBrushCustom ->
                      stringResource(R.string.water_canvas_brush_color_title)
                  }
                Text(
                  text = stringResource(R.string.color_picker_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                val hex =
                  "#${Integer.toHexString(pendingColor.toArgb()).uppercase().padStart(8, '0').takeLast(6)}"
                Text(
                  text = "$slotName • $hex",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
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
                Modifier.size(40.dp)
                  .tactileScale(closeTactile)
                  .testTag("color_picker_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_cancel),
              )
            }
          }
          }

          // 2D Saturation & Value Pad
          SaturationValuePad(
            hue = hue,
            saturation = saturation,
            value = value,
            onUpdateSv = { s, v ->
              saturation = s
              value = v
            },
          )

          // Rainbow Hue Bar
          HueSpectrumBar(
            hue = hue,
            onHueChange = { hue = it },
          )

          ExpressiveExpandableSection(
            expanded = isModified,
            slideUpFraction = 0.16f,
          ) {
            val resetInteraction = remember { MutableInteractionSource() }
            val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.94f)
            OutlinedButton(
              onClick = {
                resetTactile.triggerClickBounce()
                val defaultHsv = FloatArray(3)
                AndroidColor.colorToHSV(defaultColor.toArgb(), defaultHsv)
                hue = defaultHsv[0]
                saturation = defaultHsv[1]
                value = defaultHsv[2]
                onResetColor(activeTarget)
              },
              interactionSource = resetInteraction,
              shape = CircleShape,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .height(44.dp)
                  .tactileScale(resetTactile)
                  .testTag("color_picker_reset_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_reset_color),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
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
                cancelTactile.triggerClickBounce()
                onDismiss()
              },
              interactionSource = cancelInteraction,
              shape = CircleShape,
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .tactileScale(cancelTactile)
                  .testTag("color_picker_cancel_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
            val applyInteraction = remember { MutableInteractionSource() }
            val applyTactile = rememberTactileMotion(applyInteraction, pressedScale = 0.94f)
            Button(
              onClick = {
                applyTactile.triggerClickBounce()
                onApplyColor(activeTarget, pendingColor)
                onDismiss()
              },
              interactionSource = applyInteraction,
              shape = CircleShape,
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .tactileScale(applyTactile)
                  .testTag("color_picker_apply_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_apply_color),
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
      }
    }
  }
}

@Composable
internal fun SaturationValuePad(
  hue: Float,
  saturation: Float,
  value: Float,
  onUpdateSv: (Float, Float) -> Unit,
) {
  val pureHue = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
  val hueBrush = remember(pureHue) { Brush.horizontalGradient(listOf(Color.White, pureHue)) }
  val borderColor = MaterialTheme.colorScheme.outlineVariant

  Canvas(
    modifier =
      Modifier.fillMaxWidth()
        .height(176.dp)
        .clip(RoundedCornerShape(18.dp))
        .border(1.dp, borderColor, RoundedCornerShape(18.dp))
        .pointerInput(Unit) {
          detectTapGestures { pos ->
            val s = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
            val v = (1f - (pos.y / size.height.toFloat())).coerceIn(0f, 1f)
            onUpdateSv(s, v)
          }
        }
        .pointerInput(Unit) {
          detectDragGestures { change, _ ->
            change.consume()
            val s = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
            val v = (1f - (change.position.y / size.height.toFloat())).coerceIn(0f, 1f)
            onUpdateSv(s, v)
          }
        }
        .testTag("color_picker_sv_pad")
  ) {
    drawRect(brush = hueBrush)
    drawRect(brush = SvValueShadeBrush)

    val selectorX = (saturation.coerceIn(0f, 1f) * size.width)
    val selectorY = ((1f - value.coerceIn(0f, 1f)) * size.height)
    val center = Offset(selectorX, selectorY)
    drawCircle(
      color = Color.Black.copy(alpha = 0.45f),
      radius = 11.dp.toPx(),
      center = center,
      style = Stroke(width = 2.dp.toPx()),
    )
    drawCircle(
      color = Color.White,
      radius = 9.dp.toPx(),
      center = center,
      style = Stroke(width = 2.5.dp.toPx()),
    )
  }
}

@Composable
internal fun HueSpectrumBar(
  hue: Float,
  onHueChange: (Float) -> Unit,
) {
  val borderColor = MaterialTheme.colorScheme.outlineVariant
  val hueHaptics = rememberSliderHaptics(currentStep = (hue / 5f).toInt())

  Canvas(
    modifier =
      Modifier.fillMaxWidth()
        .height(28.dp)
        .clip(CircleShape)
        .border(1.dp, borderColor, CircleShape)
        .pointerInput(hueHaptics) {
          detectTapGestures { pos ->
            val newHue = ((pos.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
            hueHaptics.onStepCandidate((newHue / 5f).toInt())
            onHueChange(newHue)
          }
        }
        .pointerInput(hueHaptics) {
          detectDragGestures { change, _ ->
            change.consume()
            val newHue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
            hueHaptics.onStepCandidate((newHue / 5f).toInt())
            onHueChange(newHue)
          }
        }
        .testTag("color_picker_hue_bar")
  ) {
    drawRoundRect(
      brush = HueSpectrumBrush,
      cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
    )

    val thumbX = (hue.coerceIn(0f, 360f) / 360f) * size.width
    val thumbCenter = Offset(thumbX.coerceIn(size.height / 2f, size.width - size.height / 2f), size.height / 2f)
    drawCircle(
      color = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f),
      radius = (size.height / 2f) - 2.dp.toPx(),
      center = thumbCenter,
    )
    drawCircle(
      color = Color.White,
      radius = (size.height / 2f) - 2.dp.toPx(),
      center = thumbCenter,
      style = Stroke(width = 2.5.dp.toPx()),
    )
  }
}
