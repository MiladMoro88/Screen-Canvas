package com.example.freecanvas

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.BackdropCaptureState
import com.example.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.example.ui.components.PopupDragHandleBar
import com.example.ui.components.SettingTitleRow
import com.example.ui.components.SingleLineAutoSizeText
import com.example.ui.components.liveBackdropBlur
import com.example.ui.components.rememberSliderHaptics
import com.example.ui.components.rememberSliderTouchMotion
import com.example.ui.components.rememberSwipeDownDismissState
import com.example.ui.components.rememberSwipeDownNestedScrollConnection
import com.example.ui.components.rememberTactileMotion
import com.example.ui.components.swipeDownDismissHandle
import com.example.ui.components.tactileScale
import com.example.ui.components.verticalScrollEdgeFade
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val PlacedTextDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PlacedTextAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun fontOptionDisplayLabel(fontOption: FreeCanvasFontOption): String =
  when (fontOption) {
    FreeCanvasFontOption.SYSTEM_FONT -> stringResource(R.string.font_system)
    FreeCanvasFontOption.COMIC_SANS -> stringResource(R.string.font_comic_sans)
    FreeCanvasFontOption.VERDANA -> stringResource(R.string.font_verdana)
    FreeCanvasFontOption.MONTSERRAT -> stringResource(R.string.font_montserrat)
    FreeCanvasFontOption.PLAYFAIR_DISPLAY -> stringResource(R.string.font_playfair)
    FreeCanvasFontOption.ROBOTO_MONO -> stringResource(R.string.font_roboto_mono)
    FreeCanvasFontOption.PACIFICO -> stringResource(R.string.font_pacifico)
  }

@Composable
internal fun FreeCanvasFontDropdown(
  selectedFont: FreeCanvasFontOption,
  onSelectFont: (FreeCanvasFontOption) -> Unit,
  triggerTestTag: String,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val selectedLabel = fontOptionDisplayLabel(selectedFont)
  val selectedFamily = remember(selectedFont) { selectedFont.composeFontFamily() }
  val triggerInteraction = remember { MutableInteractionSource() }
  val triggerTactile = rememberTactileMotion(triggerInteraction, pressedScale = 0.97f)
  val dropdownDesc = stringResource(R.string.cd_font_dropdown)

  Box(modifier = modifier.fillMaxWidth()) {
    Surface(
      onClick = {
        triggerTactile.triggerClickBounce()
        expanded = true
      },
      interactionSource = triggerInteraction,
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border =
        BorderStroke(
          width = 1.dp,
          color =
            if (expanded) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 52.dp)
          .tactileScale(triggerTactile)
          .semantics { contentDescription = dropdownDesc }
          .testTag(triggerTestTag),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = selectedLabel,
          style =
            MaterialTheme.typography.bodyLarge.copy(
              fontFamily = selectedFamily,
              fontWeight = FontWeight.SemiBold,
            ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowDown,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier =
            Modifier.size(22.dp).graphicsLayer {
              rotationZ = if (expanded) 180f else 0f
            },
        )
      }
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      shape = RoundedCornerShape(18.dp),
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.widthIn(min = 220.dp, max = 320.dp),
    ) {
      FreeCanvasFontOption.entries.forEach { fontOption ->
        val selected = fontOption == selectedFont
        val labelText = fontOptionDisplayLabel(fontOption)
        val itemFontFamily = remember(fontOption) { fontOption.composeFontFamily() }
        DropdownMenuItem(
          text = {
            Text(
              text = labelText,
              style =
                MaterialTheme.typography.bodyLarge.copy(
                  fontFamily = itemFontFamily,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
          },
          trailingIcon =
            if (selected) {
              {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else null,
          onClick = {
            expanded = false
            onSelectFont(fontOption)
          },
          modifier = Modifier.testTag("text_font_option_${fontOption.id}"),
        )
      }
    }
  }
}

@Composable
internal fun FreeCanvasPlacedTextModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  item: FreeCanvasTextItem?,
  textPaletteColors: List<Color?>,
  canvasBackgroundColor: Color,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onFontSizeSliderStart: (Long) -> Unit,
  onFontSizeChange: (Long, Float) -> Unit,
  onFontSizeSliderEnd: () -> Unit,
  onSelectFont: (Long, FreeCanvasFontOption) -> Unit,
  onSelectPaletteColor: (Long, Int) -> Unit,
  onOpenCustomColorPicker: (FreeCanvasTextItem) -> Unit,
  onDeleteText: (Long) -> Unit,
) {
  val blurEnabled = !disableBlur && canvasBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val scrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)

  var lastItem by remember { mutableStateOf<FreeCanvasTextItem?>(null) }
  if (item != null) {
    lastItem = item
  }
  val activeItem = item ?: lastItem ?: return

  LaunchedEffect(visible) {
    if (visible) {
      backProgress.snapTo(0f)
    }
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) {
      backProgress.snapTo(0f)
    }
  }

  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
    scrollState.isScrollInProgress,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f ||
          scrollState.isScrollInProgress)
    ) {
      while (true) {
        withFrameNanos { canvasBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) {
            canvasBackdrop.invalidateConsumers()
          }
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = PlacedTextAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = PlacedTextDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value.coerceIn(0f, 1f), swipeFrac)
      val scrimAlpha = (0.38f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.38f)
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
          initialOffsetY = { fullHeight -> fullHeight },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 400f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { fullHeight -> fullHeight },
          animationSpec = tween(190, easing = PlacedTextAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val modalShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
      val modalTint =
        MaterialTheme.colorScheme.surfaceContainerLow.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .padding(top = 56.dp),
        contentAlignment = Alignment.BottomCenter,
      ) {
        Surface(
          shape = modalShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          shadowElevation = if (blurEnabled) 0.dp else 14.dp,
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          modifier =
            Modifier.widthIn(max = 520.dp)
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
              .testTag("placed_text_options_modal"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(
                  backdrop = canvasBackdrop,
                  enabled = blurEnabled,
                  shape = modalShape,
                  scrollOffsetProvider = { scrollState.value },
                )
                .background(modalTint)
                .navigationBarsPadding(),
          ) {
            Column(modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState)) {
              PopupDragHandleBar()

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                      Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.placed_text_options_title),
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (activeItem.text.isNotBlank()) {
                      Text(
                        text = activeItem.text.replace('\n', ' '),
                        style =
                          MaterialTheme.typography.bodySmall.copy(
                            fontFamily = activeItem.fontOption.composeFontFamily(),
                          ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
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
                    Modifier.size(48.dp)
                      .tactileScale(closeTactile)
                      .testTag("placed_text_options_close"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.free_canvas_close),
                  )
                }
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .nestedScroll(swipeNestedScroll)
                  .verticalScrollEdgeFade(scrollState)
                  .verticalScroll(scrollState)
                  .padding(horizontal = 20.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              // Font Size Slider
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  SettingTitleRow(
                    icon = Icons.Rounded.FormatSize,
                    title = stringResource(R.string.text_font_size_label),
                  )
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                  ) {
                    Text(
                      text = "${activeItem.fontSizeWorld.roundToInt()} px",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier =
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                          .testTag("placed_text_size_value"),
                    )
                  }
                }

                val minSize =
                  minOf(FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD, activeItem.fontSizeWorld)
                    .coerceAtLeast(FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD)
                val maxSize =
                  maxOf(FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD, activeItem.fontSizeWorld)
                    .coerceAtMost(FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD)
                val sliderInteraction = remember { MutableInteractionSource() }
                val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
                val sliderHaptics =
                  rememberSliderHaptics(
                    currentStep = activeItem.fontSizeWorld.roundToInt(),
                    isActive = sliderMotion.isActive,
                  )
                Slider(
                  value = activeItem.fontSizeWorld.coerceIn(minSize, maxSize),
                  onValueChange = { newVal ->
                    onFontSizeSliderStart(activeItem.id)
                    sliderHaptics.onStepCandidate(newVal.roundToInt())
                    onFontSizeChange(activeItem.id, newVal)
                  },
                  onValueChangeFinished = { onFontSizeSliderEnd() },
                  valueRange = minSize..maxSize,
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
                      .testTag("placed_text_size_slider"),
                )
              }

              // Font Family Dropdown
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingTitleRow(
                  icon = Icons.Rounded.TextFields,
                  title = stringResource(R.string.placed_text_font_label),
                )
                FreeCanvasFontDropdown(
                  selectedFont = activeItem.fontOption,
                  onSelectFont = { font -> onSelectFont(activeItem.id, font) },
                  triggerTestTag = "placed_text_font_dropdown",
                )
              }

              // Color Selector: 5 palette circles + 1 Custom color picker button
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingTitleRow(
                  icon = Icons.Rounded.ColorLens,
                  title = stringResource(R.string.placed_text_color_label),
                )
                val autoColorLabel = stringResource(R.string.text_color_auto)
                val customLabel = stringResource(R.string.text_custom_color)
                val customActive = activeItem.customColorArgb != null
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  textPaletteColors.forEachIndexed { slotIndex, paletteColor ->
                    val selected = !customActive && activeItem.colorIndex == slotIndex
                    val swatchInteraction = remember { MutableInteractionSource() }
                    val swatchTactile = rememberTactileMotion(swatchInteraction, pressedScale = 0.88f)
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(48.dp)
                          .tactileScale(swatchTactile)
                          .clip(CircleShape)
                          .clickable(
                            interactionSource = swatchInteraction,
                            indication = LocalIndication.current,
                            role = Role.RadioButton,
                          ) {
                            swatchTactile.triggerClickBounce()
                            onSelectPaletteColor(activeItem.id, slotIndex)
                          }
                          .semantics {
                            contentDescription =
                              if (paletteColor == null) autoColorLabel
                              else "Text color ${slotIndex + 1}"
                          }
                          .testTag("placed_text_color_swatch_$slotIndex"),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.size(38.dp)
                            .clip(CircleShape)
                            .then(
                              if (paletteColor != null) Modifier.background(paletteColor) else Modifier
                            )
                            .border(
                              width = if (selected) 2.5.dp else 1.2.dp,
                              color =
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                              shape = CircleShape,
                            ),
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
                          if (selected) {
                            Box(
                              contentAlignment = Alignment.Center,
                              modifier =
                                Modifier.size(20.dp)
                                  .clip(CircleShape)
                                  .background(MaterialTheme.colorScheme.primaryContainer),
                            ) {
                              Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp),
                              )
                            }
                          }
                        } else if (selected) {
                          val checkTint =
                            if (paletteColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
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

                  // +1 Custom Color option
                  val customInteraction = remember { MutableInteractionSource() }
                  val customTactile = rememberTactileMotion(customInteraction, pressedScale = 0.88f)
                  val activeCustomColor =
                    activeItem.customColorArgb?.let { Color(it) }
                      ?: activeItem.resolvedColor(canvasBackgroundColor, textPaletteColors)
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
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.size(48.dp)
                        .tactileScale(customTactile)
                        .clip(CircleShape)
                        .clickable(
                          interactionSource = customInteraction,
                          indication = LocalIndication.current,
                          role = Role.Button,
                        ) {
                          customTactile.triggerClickBounce()
                          onOpenCustomColorPicker(activeItem)
                        }
                        .semantics { contentDescription = customLabel }
                        .testTag("placed_text_custom_color_button"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(38.dp)
                          .clip(CircleShape)
                          .then(
                            if (customActive) Modifier.background(activeCustomColor)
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
                          if (activeCustomColor.luminance() > 0.5f) Color(0xFF18181B)
                          else Color.White
                        } else {
                          Color.White
                        }
                      Icon(
                        imageVector =
                          if (customActive) Icons.Rounded.Check else Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              // Delete option
              val deleteInteraction = remember { MutableInteractionSource() }
              val deleteTactile = rememberTactileMotion(deleteInteraction, pressedScale = 0.96f)
              FilledTonalButton(
                onClick = {
                  deleteTactile.triggerClickBounce()
                  onDeleteText(activeItem.id)
                  onDismiss()
                },
                interactionSource = deleteInteraction,
                shape = RoundedCornerShape(18.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                  ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(deleteTactile)
                    .testTag("placed_text_delete_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.free_canvas_action_delete),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }
  }
}
