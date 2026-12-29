package com.sc.freecanvas

import android.content.Context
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SettingTitleRow
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.drawWorldRegionPageDecoration
import com.sc.ui.components.freeCanvasPageDecorationColor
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private val PlacedTextDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PlacedTextAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun fontOptionDisplayLabel(fontOption: FreeCanvasFontOption): String =
  fontOptionDisplayLabel(LocalContext.current, fontOption)

internal fun fontOptionDisplayLabel(context: Context, fontOption: FreeCanvasFontOption): String =
  when (fontOption) {
    FreeCanvasFontOption.SYSTEM_FONT -> context.getString(R.string.font_system)
    FreeCanvasFontOption.COMIC_SANS -> context.getString(R.string.font_comic_sans)
    FreeCanvasFontOption.VERDANA -> context.getString(R.string.font_verdana)
    FreeCanvasFontOption.MONTSERRAT -> context.getString(R.string.font_montserrat)
    FreeCanvasFontOption.PLAYFAIR_DISPLAY -> context.getString(R.string.font_playfair)
    FreeCanvasFontOption.ROBOTO_MONO -> context.getString(R.string.font_roboto_mono)
    FreeCanvasFontOption.LOBSTER_TWO -> context.getString(R.string.font_lobster_two)
    FreeCanvasFontOption.RUBIK -> context.getString(R.string.font_rubik)
  }

@Composable
internal fun FreeCanvasFontDropdown(
  selectedFont: FreeCanvasFontOption,
  selectedCustomFontId: String? = null,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = selectedFont,
  fallbackCustomFontId: String? = null,
  onSelectFont: (FreeCanvasFontOption, String?) -> Unit,
  onDeleteCustomFont: ((ImportedFontFamily) -> Unit)? = null,
  triggerTestTag: String,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var expanded by remember { mutableStateOf(false) }
  val normalImportedFonts = remember(importedFonts) { importedFonts.filter { it.hasNormal } }
  val directCustomFamily =
    remember(selectedCustomFontId, normalImportedFonts, context) {
      selectedCustomFontId?.let { id ->
        normalImportedFonts.firstOrNull { it.id == id }?.takeIf { fam ->
          FreeCanvasFontStorage.tryComposeFontFamily(context, fam) != null
        }
      }
    }
  val usingFallback = !selectedCustomFontId.isNullOrBlank() && directCustomFamily == null
  val fallbackCustomFamily =
    remember(usingFallback, fallbackCustomFontId, normalImportedFonts, context) {
      if (!usingFallback) null
      else {
        fallbackCustomFontId?.let { id ->
          normalImportedFonts.firstOrNull { it.id == id }?.takeIf { fam ->
            FreeCanvasFontStorage.tryComposeFontFamily(context, fam) != null
          }
        }
      }
    }
  val effectiveCustomFamily = directCustomFamily ?: fallbackCustomFamily
  val effectiveFontOption = if (usingFallback) fallbackFontOption else selectedFont
  val selectedLabel = effectiveCustomFamily?.displayName ?: fontOptionDisplayLabel(effectiveFontOption)
  val selectedFamily =
    remember(effectiveFontOption, effectiveCustomFamily, context) {
      if (effectiveCustomFamily != null) {
        FreeCanvasFontStorage.tryComposeFontFamily(context, effectiveCustomFamily)
          ?: effectiveFontOption.composeFontFamily()
      } else {
        effectiveFontOption.composeFontFamily()
      }
    }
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
        val selected = effectiveCustomFamily == null && fontOption == effectiveFontOption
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
            onSelectFont(fontOption, null)
          },
          modifier = Modifier.testTag("text_font_option_${fontOption.id}"),
        )
      }

      if (normalImportedFonts.isNotEmpty()) {
        HorizontalDivider(
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
          modifier = Modifier.padding(vertical = 4.dp),
        )
        normalImportedFonts.forEach { customFamily ->
          val selected = effectiveCustomFamily?.id == customFamily.id
          val itemFontFamily =
            remember(customFamily, context) {
              FreeCanvasFontStorage.composeFontFamily(context, customFamily)
            }
          DropdownMenuItem(
            text = {
              Text(
                text = customFamily.displayName,
                style =
                  MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = itemFontFamily,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            trailingIcon =
              if (selected || onDeleteCustomFont != null) {
                {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    if (onDeleteCustomFont != null) {
                      val deleteFontCd = stringResource(R.string.cd_delete_custom_font, customFamily.displayName)
                      IconButton(
                        onClick = {
                          expanded = false
                          onDeleteCustomFont(customFamily)
                        },
                        modifier =
                          Modifier.size(48.dp)
                            .testTag("text_font_delete_${customFamily.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = deleteFontCd,
                          tint = MaterialTheme.colorScheme.error,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }
                }
              } else null,
            onClick = {
              expanded = false
              onSelectFont(FreeCanvasFontOption.SYSTEM_FONT, customFamily.id)
            },
            modifier = Modifier.testTag("text_font_option_${customFamily.id}"),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FreeCanvasPlacedTextModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  item: FreeCanvasTextItem?,
  textPaletteColors: List<Color?>,
  canvasBackgroundColor: Color,
  pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BLANK,
  pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  defaultCustomFontId: String? = null,
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onFontSizeSliderStart: (Long) -> Unit,
  onFontSizeChange: (Long, Float) -> Unit,
  onFontSizeSliderEnd: () -> Unit,
  onSelectFont: (Long, FreeCanvasFontOption, String?) -> Unit,
  onToggleBold: (Long) -> Unit = {},
  onToggleItalic: (Long) -> Unit = {},
  onToggleUnderline: (Long) -> Unit = {},
  onToggleStrikethrough: (Long) -> Unit = {},
  onToggleCheckboxEveryLine: (Long) -> Unit = {},
  onUnavailableStyleClick: (String) -> Unit = {},
  onSelectPaletteColor: (Long, Int) -> Unit,
  onOpenCustomColorPicker: (FreeCanvasTextItem) -> Unit,
  onStartHandwrite: (Long) -> Unit = {},
  onLongPressHandwrite: (Long) -> Unit = {},
  onDeleteText: (Long) -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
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
  val supportsBold =
    activeItem.supportsBoldStyle(
      importedFonts = importedFonts,
      fallbackFontOption = defaultTextFont,
      fallbackCustomFontId = defaultCustomFontId,
      context = context,
    )
  val supportsItalic =
    activeItem.supportsItalicStyle(
      importedFonts = importedFonts,
      fallbackFontOption = defaultTextFont,
      fallbackCustomFontId = defaultCustomFontId,
      context = context,
    )
  val activeFontDisplayName =
    activeItem.resolveEffectiveDisplayName(
      importedFonts = importedFonts,
      fallbackFontOption = defaultTextFont,
      fallbackCustomFontId = defaultCustomFontId,
      context = context,
      optionLabel = { fontOptionDisplayLabel(context, it) },
    )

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
      val modalShape = RoundedCornerShape(28.dp)
      val modalTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = modalShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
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
              .testTag("placed_text_options_modal"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(
                  backdrop = canvasBackdrop,
                  enabled = blurEnabled,
                  shape = modalShape,
                  scrollOffsetProvider = {
                    scrollState.value +
                      (swipeState.offsetPx * 10f).toInt() +
                      (backProgress.value * 1000f).toInt()
                  },
                )
                .background(modalTint)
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
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (activeItem.text.isNotBlank()) {
                      val previewDecoration =
                        when {
                          activeItem.isUnderline && activeItem.isStrikethrough ->
                            TextDecoration.combine(
                              listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                            )
                          activeItem.isUnderline -> TextDecoration.Underline
                          activeItem.isStrikethrough -> TextDecoration.LineThrough
                          else -> TextDecoration.None
                        }
                      Text(
                        text = activeItem.text.replace('\n', ' '),
                        style =
                          MaterialTheme.typography.bodySmall.copy(
                            fontFamily =
                              activeItem.resolveComposeFontFamily(
                                context = context,
                                importedFonts = importedFonts,
                                fallbackFontOption = defaultTextFont,
                                fallbackCustomFontId = defaultCustomFontId,
                              ),
                            fontWeight =
                              if (activeItem.isBold && supportsBold) FontWeight.Bold
                              else FontWeight.Normal,
                            fontStyle =
                              if (activeItem.isItalic && supportsItalic) FontStyle.Italic
                              else FontStyle.Normal,
                            textDecoration = previewDecoration,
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

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              thickness = 1.dp,
              modifier = Modifier.testTag("placed_text_header_divider"),
            )

            Column(
              modifier =
                Modifier.weight(1f, fill = false)
                  .fillMaxWidth()
                  .nestedScroll(swipeNestedScroll)
                  .verticalScrollEdgeFade(scrollState)
                  .verticalScroll(scrollState)
                  .padding(top = 4.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              PlacedTextPreviewCard(
                item = activeItem,
                canvasBackgroundColor = canvasBackgroundColor,
                pageDecoration = pageDecoration,
                pageDecorationType = pageDecorationType,
                textPaletteColors = textPaletteColors,
                importedFonts = importedFonts,
                defaultTextFont = defaultTextFont,
                defaultCustomFontId = defaultCustomFontId,
                checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              )

              // Font Size Slider (max 250px by default; latches to opened size when > 250px so sliding down is smooth)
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
                      text = stringResource(R.string.unit_px_value, activeItem.fontSizeWorld.roundToInt()),
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier =
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                          .testTag("placed_text_size_value"),
                    )
                  }
                }

                var latchedSessionItemId by remember { mutableStateOf<Long?>(null) }
                var latchedSessionWasVisible by remember { mutableStateOf(false) }
                var minSize by remember {
                  mutableFloatStateOf(
                    minOf(FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD, activeItem.fontSizeWorld)
                      .coerceAtLeast(FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD)
                  )
                }
                var maxSize by remember {
                  mutableFloatStateOf(
                    maxOf(
                      FreeCanvasTextPalette.MAX_PLACED_TEXT_SLIDER_FONT_SIZE_WORLD,
                      activeItem.fontSizeWorld,
                    )
                  )
                }
                if (visible && (!latchedSessionWasVisible || latchedSessionItemId != activeItem.id)) {
                  latchedSessionItemId = activeItem.id
                  latchedSessionWasVisible = true
                  minSize =
                    minOf(FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD, activeItem.fontSizeWorld)
                      .coerceAtLeast(FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD)
                  maxSize =
                    maxOf(
                      FreeCanvasTextPalette.MAX_PLACED_TEXT_SLIDER_FONT_SIZE_WORLD,
                      activeItem.fontSizeWorld,
                    )
                } else if (!visible && latchedSessionWasVisible) {
                  latchedSessionWasVisible = false
                }
                if (visible && activeItem.fontSizeWorld > maxSize) {
                  maxSize = activeItem.fontSizeWorld
                }
                if (visible && activeItem.fontSizeWorld < minSize) {
                  minSize =
                    activeItem.fontSizeWorld.coerceAtLeast(
                      FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD
                    )
                }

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

              // Font Family Dropdown + Style Toggle Row (B, I, U, S)
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingTitleRow(
                  icon = Icons.Rounded.TextFields,
                  title = stringResource(R.string.placed_text_font_label),
                )
                FreeCanvasFontDropdown(
                  selectedFont = activeItem.fontOption,
                  selectedCustomFontId = activeItem.customFontId,
                  importedFonts = importedFonts,
                  fallbackFontOption = defaultTextFont,
                  fallbackCustomFontId = defaultCustomFontId,
                  onSelectFont = { font, customId -> onSelectFont(activeItem.id, font, customId) },
                  triggerTestTag = "placed_text_font_dropdown",
                )

                val boldUnavailableMsg =
                  stringResource(R.string.text_style_bold_unavailable_toast, activeFontDisplayName)
                val italicUnavailableMsg =
                  stringResource(R.string.text_style_italic_unavailable_toast, activeFontDisplayName)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  PlacedTextStyleToggleButton(
                    icon = Icons.Rounded.FormatBold,
                    label = stringResource(R.string.cd_text_style_bold),
                    selected = activeItem.isBold && supportsBold,
                    available = supportsBold,
                    testTag = "placed_text_bold_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                      if (supportsBold) onToggleBold(activeItem.id)
                      else onUnavailableStyleClick(boldUnavailableMsg)
                    },
                  )
                  PlacedTextStyleToggleButton(
                    icon = Icons.Rounded.FormatItalic,
                    label = stringResource(R.string.cd_text_style_italic),
                    selected = activeItem.isItalic && supportsItalic,
                    available = supportsItalic,
                    testTag = "placed_text_italic_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                      if (supportsItalic) onToggleItalic(activeItem.id)
                      else onUnavailableStyleClick(italicUnavailableMsg)
                    },
                  )
                  PlacedTextStyleToggleButton(
                    icon = Icons.Rounded.FormatUnderlined,
                    label = stringResource(R.string.cd_text_style_underline),
                    selected = activeItem.isUnderline,
                    available = true,
                    testTag = "placed_text_underline_button",
                    modifier = Modifier.weight(1f),
                    onClick = { onToggleUnderline(activeItem.id) },
                  )
                  PlacedTextStyleToggleButton(
                    icon = Icons.Rounded.FormatStrikethrough,
                    label = stringResource(R.string.cd_text_style_strikethrough),
                    selected = activeItem.isStrikethrough,
                    available = true,
                    testTag = "placed_text_strikethrough_button",
                    modifier = Modifier.weight(1f),
                    onClick = { onToggleStrikethrough(activeItem.id) },
                  )
                }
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
                        Modifier.weight(1f)
                          .heightIn(min = 48.dp)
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
                          Modifier.size(34.dp)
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
                                Modifier.size(18.dp)
                                  .clip(CircleShape)
                                  .background(MaterialTheme.colorScheme.primaryContainer),
                            ) {
                              Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp),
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
                            modifier = Modifier.size(15.dp),
                          )
                        }
                      }
                    }
                  }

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
                          onOpenCustomColorPicker(activeItem)
                        }
                        .semantics { contentDescription = customLabel }
                        .testTag("placed_text_custom_color_button"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(34.dp)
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
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }

              // Behavior Group: per-textbox checkbox toggle (no surrounding dividers)
              Column(
                modifier = Modifier.fillMaxWidth().testTag("placed_text_group_behavior"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                SettingTitleRow(
                  icon = Icons.Rounded.Tune,
                  title = stringResource(R.string.placed_text_group_behavior),
                )
                com.sc.ui.components.SettingsToggleCard(
                  title = stringResource(R.string.checkbox_every_line_title),
                  subtitle = stringResource(R.string.checkbox_every_line_subtitle),
                  checked = activeItem.checkboxEveryLine,
                  cardTag = "placed_text_checkbox_every_line_card",
                  switchTag = "placed_text_checkbox_every_line_switch",
                  onToggle = { onToggleCheckboxEveryLine(activeItem.id) },
                  iconContent = {
                    Icon(
                      imageVector = Icons.Rounded.Checklist,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                )
              }
            }

            // Pinned bottom actions (excluded from the scrollable area for easy access)
            Column(
              modifier = Modifier.fillMaxWidth().testTag("placed_text_pinned_actions"),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val handwriteInteraction = remember { MutableInteractionSource() }
              val handwriteTactile = rememberTactileMotion(handwriteInteraction, pressedScale = 0.96f)
              val handwriteShape = RoundedCornerShape(18.dp)
              Surface(
                shape = handwriteShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
                shadowElevation = 3.dp,
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(handwriteTactile)
                    .clip(handwriteShape)
                    .combinedClickable(
                      interactionSource = handwriteInteraction,
                      indication = LocalIndication.current,
                      role = Role.Button,
                      onClick = {
                        handwriteTactile.triggerClickBounce()
                        onStartHandwrite(activeItem.id)
                      },
                      onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressHandwrite(activeItem.id)
                      },
                    )
                    .testTag("placed_text_handwrite_button"),
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Draw,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  SingleLineAutoSizeText(
                    text = stringResource(R.string.free_canvas_action_handwrite),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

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

@Composable
private fun PlacedTextStyleToggleButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  selected: Boolean,
  available: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.92f)
  val containerColor =
    when {
      !available -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
      selected -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
  val iconTint =
    when {
      !available -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
      selected -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val borderColor =
    when {
      !available -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
      selected -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outlineVariant
    }
  val stateDesc =
    when {
      !available -> "Unavailable"
      selected -> "On"
      else -> "Off"
    }

  Surface(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interactionSource,
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    contentColor = iconTint,
    border = BorderStroke(width = if (selected && available) 1.5.dp else 1.dp, color = borderColor),
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .tactileScale(tactile)
        .graphicsLayer { alpha = if (available) 1f else 0.55f }
        .semantics {
          contentDescription = label
          this.selected = selected && available
          stateDescription = stateDesc
        }
        .testTag(testTag),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
private fun PlacedTextPreviewCard(
  item: FreeCanvasTextItem,
  canvasBackgroundColor: Color,
  pageDecoration: FreeCanvasPageDecoration,
  pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  textPaletteColors: List<Color?>,
  importedFonts: List<ImportedFontFamily>,
  defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  defaultCustomFontId: String? = null,
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
) {
  val context = LocalContext.current
  val patternColor = freeCanvasPageDecorationColor(canvasBackgroundColor)
  val previewDesc = stringResource(R.string.cd_placed_text_preview)
  val previewShape = RoundedCornerShape(18.dp)
  val displayItem =
    remember(item) {
      if (item.text.isEmpty()) item.copy(text = FreeCanvasTextPalette.DEFAULT_TEXT_PLACEHOLDER) else item
    }

  Surface(
    shape = previewShape,
    color = canvasBackgroundColor,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
    modifier =
      Modifier.fillMaxWidth()
        .height(88.dp)
        .clip(previewShape)
        .clipToBounds()
        .semantics { contentDescription = previewDesc }
        .testTag("placed_text_preview_box"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      clipRect(0f, 0f, size.width, size.height) {
        drawRect(color = canvasBackgroundColor)
        val box =
          measureTextItemWorldBox(
            item = displayItem,
            context = context,
            importedFonts = importedFonts,
            fallbackFontOption = defaultTextFont,
            fallbackCustomFontId = defaultCustomFontId,
          )
        val rad = displayItem.rotationDegrees * (PI.toFloat() / 180f)
        val absC = abs(cos(rad))
        val absS = abs(sin(rad))
        val rotatedW = box.widthWorld * absC + box.heightWorld * absS
        val rotatedH = box.widthWorld * absS + box.heightWorld * absC
        val padX = max(24f, displayItem.fontSizeWorld * 0.55f)
        val padY = max(18f, displayItem.fontSizeWorld * 0.42f)
        val cropW = (rotatedW + padX * 2f).coerceAtLeast(1f)
        val cropH = (rotatedH + padY * 2f).coerceAtLeast(1f)
        val fitScale = minOf(size.width / cropW, size.height / cropH).coerceIn(0.12f, 3.0f)

        val panX = size.width * 0.5f - displayItem.centerX * fitScale
        val panY = size.height * 0.5f - displayItem.centerY * fitScale

        val visLeft =
          (displayItem.centerX - (size.width * 0.5f) / fitScale).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
        val visRight =
          (displayItem.centerX + (size.width * 0.5f) / fitScale).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
        val visTop =
          (displayItem.centerY - (size.height * 0.5f) / fitScale).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)
        val visBottom =
          (displayItem.centerY + (size.height * 0.5f) / fitScale).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)

        withTransform({
          translate(left = panX, top = panY)
          scale(scaleX = fitScale, scaleY = fitScale, pivot = Offset.Zero)
        }) {
          if (pageDecoration != FreeCanvasPageDecoration.BLANK) {
            drawWorldRegionPageDecoration(
              decoration = pageDecoration,
              lineColor = patternColor,
              visLeft = visLeft,
              visTop = visTop,
              visRight = visRight,
              visBottom = visBottom,
              patternStrokeWidth = (1.dp.toPx() / fitScale).coerceAtMost(2.5f),
              clampToFreeCanvasSheet = true,
              decorationType = pageDecorationType,
            )
          }
          drawSingleFreeCanvasTextItemOnAndroidCanvas(
            canvas = drawContext.canvas.nativeCanvas,
            item = displayItem,
            canvasBackgroundColor = canvasBackgroundColor,
            context = context,
            textPaletteColors = textPaletteColors,
            importedFonts = importedFonts,
            fallbackFontOption = defaultTextFont,
            fallbackCustomFontId = defaultCustomFontId,
            checkboxCheckedLineStyle = checkboxCheckedLineStyle,
          )
        }
      }
    }
  }
}
