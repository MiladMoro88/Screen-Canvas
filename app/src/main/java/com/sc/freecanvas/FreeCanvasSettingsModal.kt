package com.sc.freecanvas

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.GestureAction
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.BrushPaletteSection
import com.sc.ui.components.BrushSizeSection
import com.sc.ui.components.EraserSizeSection
import com.sc.ui.components.GesturesSection
import com.sc.ui.components.HighlightOpacitySection
import com.sc.ui.components.HighlightPaletteSection
import com.sc.ui.components.HighlightSizeSection
import com.sc.ui.components.OverlayDirectionSection
import com.sc.ui.components.OverlaySizeSection
import com.sc.ui.components.OverlayTransparencySection
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SettingTitleRow
import com.sc.ui.components.SettingsDivider
import com.sc.ui.components.SettingsGroupBox
import com.sc.ui.components.SettingsGroupIconAnim
import com.sc.ui.components.SettingsToggleCard
import com.sc.ui.components.ShapeAutoCorrectionSection
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.StrokeEraserSection
import com.sc.ui.components.decorationStrokeStyle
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

private val CanvasModalDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val CanvasModalAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun FreeCanvasSettingsModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  uiState: FreeCanvasUiState,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onSelectCanvasBackground: (Color) -> Unit,
  onOpenCustomBackgroundPicker: () -> Unit,
  onSelectPageDecoration: (FreeCanvasPageDecoration) -> Unit,
  onSelectPageDecorationType: (FreeCanvasPageDecorationType) -> Unit = {},
  onSelectDirection: (OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
  onSelectSize: (OverlaySize) -> Unit,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  onBrushSizeChange: (Float) -> Unit,
  onClickBrushPaletteSlot: (Int) -> Unit,
  onHighlightSizeChange: (Float) -> Unit,
  onHighlightOpacityChange: (Int) -> Unit,
  onClickHighlightPaletteSlot: (Int) -> Unit,
  onTextFontSizeChange: (Float) -> Unit = {},
  onClickTextPaletteSlot: (Int) -> Unit = {},
  onSelectTextFont: (FreeCanvasFontOption, String?) -> Unit = { _, _ -> },
  onImportFontClick: () -> Unit = {},
  onDeleteImportedFont: (String) -> Unit = {},
  onEraserSizeChange: (Float) -> Unit,
  onToggleStrokeEraser: (Boolean) -> Unit,
  onToggleRelativeSizeScaling: (Boolean) -> Unit,
  onBrowseExportLocation: () -> Unit = {},
  onResetExportLocation: () -> Unit = {},
  onTogglePreserveCanvasBackground: (Boolean) -> Unit = {},
  onToggleAutoSave: (Boolean) -> Unit = {},
  onOpenGestureConfigurator: () -> Unit,
  onToggleShapeAutoCorrection: (Boolean) -> Unit,
) {
  val blurEnabled = !disableBlur && canvasBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val listScrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)

  var pendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  var lastPendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  if (pendingDeleteFont != null) {
    lastPendingDeleteFont = pendingDeleteFont
  }
  val deleteFontVisibleState = remember { MutableTransitionState(false) }
  deleteFontVisibleState.targetState = pendingDeleteFont != null
  val deleteFontDialogActive =
    deleteFontVisibleState.currentState || deleteFontVisibleState.targetState

  LaunchedEffect(visible) {
    if (visible) {
      backProgress.snapTo(0f)
    } else {
      pendingDeleteFont = null
    }
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) {
      backProgress.snapTo(0f)
      pendingDeleteFont = null
    }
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
        withFrameNanos { canvasBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible && pendingDeleteFont == null) { progress ->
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
            animationSpec = tween(durationMillis = 115, easing = CanvasModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = CanvasModalDecelerateEasing),
          )
        }
        throw e
      }
    }
    BackHandler(enabled = visible && pendingDeleteFont != null) {
      pendingDeleteFont = null
    }
  } else {
    BackHandler(enabled = visible) {
      if (pendingDeleteFont != null) {
        pendingDeleteFont = null
      } else {
        onDismiss()
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFraction =
        (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFraction)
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
          animationSpec = tween(200, easing = CanvasModalAccelerateEasing),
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
              .fillMaxHeight(0.86f)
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
              .testTag("free_canvas_settings_popup"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .liveBackdropBlur(
                  backdrop = canvasBackdrop,
                  enabled = blurEnabled,
                  shape = popupShape,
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
                    text = stringResource(R.string.free_canvas_settings_title),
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
                      .testTag("free_canvas_settings_close_button"),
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

            // No App Settings / Disable Blur group inside Free Canvas settings
            Box(
              modifier =
                Modifier.weight(1f)
                  .fillMaxWidth()
                  .verticalScrollEdgeFade(listScrollState)
                  .nestedScroll(swipeNestedScroll)
            ) {
              Column(
                modifier =
                  Modifier.fillMaxSize()
                    .verticalScroll(listScrollState)
                    .testTag("free_canvas_settings_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Group 0 (Free Canvas only): Canvas Background Color & Page Decoration (collapsed & locked while viewing PDF)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_canvas),
                  testTag = "free_canvas_settings_group_canvas",
                  initiallyExpanded = false,
                  enabled = !uiState.isViewingPdf,
                  forceCollapsed = uiState.isViewingPdf,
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

                // Group 1: Overlay Settings
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_overlay),
                  testTag = "free_canvas_settings_group_overlay",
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
                  testTag = "free_canvas_settings_group_brush",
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
                  testTag = "free_canvas_settings_group_highlighter",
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

                // Group 4: Text Settings (beneath Highlighter)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_text),
                  testTag = "free_canvas_settings_group_text",
                  iconAnimKind = SettingsGroupIconAnim.TEXT,
                  iconContent = {
                    Icon(
                      imageVector = Icons.Rounded.Title,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  TextSizeSettingsSection(
                    fontSizeWorld = uiState.textFontSizeWorld,
                    onFontSizeChange = onTextFontSizeChange,
                  )
                  SettingsDivider()
                  TextPaletteSection(
                    paletteColors = uiState.textPaletteColors,
                    onClickSlot = onClickTextPaletteSlot,
                  )
                  SettingsDivider()
                  TextDefaultFontSection(
                    selectedFont = uiState.defaultTextFont,
                    selectedCustomFontId = uiState.defaultCustomFontId,
                    importedFonts = uiState.importedFonts,
                    onSelectFont = onSelectTextFont,
                    onImportFontClick = onImportFontClick,
                    onRequestDeleteFont = { fam -> pendingDeleteFont = fam },
                  )
                }

                // Group 5: Eraser Settings
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_eraser),
                  testTag = "free_canvas_settings_group_eraser",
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

                // Group 6: Saves Settings (above Tools group)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_saves),
                  testTag = "free_canvas_settings_group_saves",
                  iconAnimKind = SettingsGroupIconAnim.SAVES,
                  iconContent = {
                    Icon(
                      painter = painterResource(id = R.drawable.ic_save_load_page),
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                ) {
                  SettingsToggleCard(
                    title = stringResource(R.string.auto_save_title),
                    subtitle = stringResource(R.string.auto_save_subtitle),
                    checked = uiState.autoSaveEnabled,
                    cardTag = "auto_save_card",
                    switchTag = "auto_save_switch",
                    onToggle = onToggleAutoSave,
                    iconContent = {
                      Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                      )
                    },
                  )
                  SettingsDivider()
                  SaveExportLocationSection(
                    exportLocationDisplay = uiState.exportLocationDisplay,
                    hasCustomLocation = uiState.exportTreeUri != null,
                    onBrowse = onBrowseExportLocation,
                    onResetToDefault = onResetExportLocation,
                  )
                  SettingsDivider()
                  PreserveCanvasBackgroundSection(
                    enabled = uiState.preserveCanvasBackground,
                    onToggle = onTogglePreserveCanvasBackground,
                  )
                }

                // Group 7: Tools Settings (Gestures with 3F/4F only + Shape Auto-Correction + Relative Size Scaling)
                SettingsGroupBox(
                  title = stringResource(R.string.settings_group_tools),
                  testTag = "free_canvas_settings_group_tools",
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
                    subtitle = stringResource(R.string.free_canvas_gestures_subtitle),
                    onOpenConfigurator = onOpenGestureConfigurator,
                  )
                  SettingsDivider()
                  ShapeAutoCorrectionSection(
                    enabled = uiState.shapeAutoCorrectionEnabled,
                    onToggle = onToggleShapeAutoCorrection,
                  )
                  SettingsDivider()
                  RelativeSizeScalingSection(
                    enabled = uiState.relativeSizeScaling,
                    cardTag = "relative_size_scaling_card",
                    switchTag = "relative_size_scaling_switch",
                    onToggle = onToggleRelativeSizeScaling,
                  )
                }
              }
            }
          }
        }
      }
    }

    if (deleteFontDialogActive) {
      val fontToDelete = pendingDeleteFont ?: lastPendingDeleteFont
      if (fontToDelete != null) {
        AnimatedVisibility(
          visibleState = deleteFontVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.44f))
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { pendingDeleteFont = null },
                )
          )
        }

        AnimatedVisibility(
          visibleState = deleteFontVisibleState,
          enter =
            fadeIn(tween(160, easing = LinearOutSlowInEasing)) +
              scaleIn(
                initialScale = 0.92f,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 440f,
                  ),
              ),
          exit =
            fadeOut(tween(130, easing = FastOutSlowInEasing)) +
              scaleOut(targetScale = 0.94f, animationSpec = tween(130, easing = FastOutSlowInEasing)),
          modifier = Modifier.fillMaxSize(),
        ) {
          val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
          val mutedRedYesBg = if (isDarkSurface) Color(0xFF8C3B3E) else Color(0xFFB3261E)
          val mutedRedYesContent = if (isDarkSurface) Color(0xFFFFDAD9) else Color.White
          val dialogShape = RoundedCornerShape(28.dp)
          val dialogTint =
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(
              alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
            )

          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = dialogShape,
              color = Color.Transparent,
              border =
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
              tonalElevation = if (blurEnabled) 0.dp else 8.dp,
              shadowElevation = if (blurEnabled) 0.dp else 12.dp,
              modifier =
                Modifier.widthIn(max = 350.dp)
                  .fillMaxWidth()
                  .pointerInput(Unit) { detectTapGestures {} }
                  .testTag("settings_delete_font_dialog"),
            ) {
              Column(
                modifier =
                  Modifier.liveBackdropBlur(
                    backdrop = canvasBackdrop,
                    enabled = blurEnabled,
                    shape = dialogShape,
                  )
                    .background(dialogTint)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = mutedRedYesBg.copy(alpha = 0.16f),
                    contentColor = mutedRedYesBg,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Text(
                    text = stringResource(R.string.settings_delete_font_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }

                Text(
                  text =
                    stringResource(
                      R.string.settings_delete_font_message,
                      fontToDelete.displayName,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("settings_delete_font_message"),
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  val cancelInteraction = remember { MutableInteractionSource() }
                  val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
                  OutlinedButton(
                    onClick = {
                      cancelTactile.triggerClickBounce()
                      pendingDeleteFont = null
                    },
                    interactionSource = cancelInteraction,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                      ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .tactileScale(cancelTactile)
                        .testTag("settings_delete_font_cancel_button"),
                  ) {
                    SingleLineAutoSizeText(
                      text = stringResource(R.string.action_cancel),
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }

                  val confirmInteraction = remember { MutableInteractionSource() }
                  val confirmTactile =
                    rememberTactileMotion(confirmInteraction, pressedScale = 0.94f)
                  Button(
                    onClick = {
                      confirmTactile.triggerClickBounce()
                      pendingDeleteFont = null
                      onDeleteImportedFont(fontToDelete.id)
                    },
                    interactionSource = confirmInteraction,
                    shape = CircleShape,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = mutedRedYesBg,
                        contentColor = mutedRedYesContent,
                      ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .tactileScale(confirmTactile)
                        .testTag("settings_delete_font_confirm_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SingleLineAutoSizeText(
                      text = stringResource(R.string.free_canvas_action_delete),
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
}

@Composable
private fun TextSizeSettingsSection(
  fontSizeWorld: Float,
  onFontSizeChange: (Float) -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().testTag("text_size_settings_card"),
  ) {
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
          text = "${fontSizeWorld.roundToInt()} px",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier =
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("settings_text_size_value"),
        )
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
      onValueChange = { newVal ->
        sliderHaptics.onStepCandidate(newVal.roundToInt())
        onFontSizeChange(newVal)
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
          .graphicsLayer {
            scaleX = sliderMotion.trackScaleX()
            scaleY = sliderMotion.trackScaleY()
          }
          .testTag("settings_text_size_slider"),
    )
  }
}

@Composable
private fun TextPaletteSection(
  paletteColors: List<Color?>,
  onClickSlot: (Int) -> Unit,
) {
  val autoColorLabel = stringResource(R.string.text_color_auto)
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("text_default_color_card"),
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
          text = stringResource(R.string.text_palette_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.text_palette_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      paletteColors.forEachIndexed { slotIndex, paletteColor ->
        val defaultColor = FreeCanvasTextPalette.defaultPaletteColors.getOrNull(slotIndex)
        val isModified = paletteColor?.toArgb() != defaultColor?.toArgb()
        val slotInteraction = remember { MutableInteractionSource() }
        val slotTactile = rememberTactileMotion(slotInteraction, pressedScale = 0.88f)

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(slotTactile)
              .clip(CircleShape)
              .clickable(
                interactionSource = slotInteraction,
                indication = LocalIndication.current,
                role = Role.Button,
              ) {
                slotTactile.triggerClickBounce()
                onClickSlot(slotIndex)
              }
              .semantics {
                contentDescription =
                  if (paletteColor == null) "Customize $autoColorLabel color"
                  else "Customize text slot ${slotIndex + 1} color"
              }
              .testTag("text_default_color_swatch_$slotIndex"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(40.dp)
                .clip(CircleShape)
                .then(if (paletteColor != null) Modifier.background(paletteColor) else Modifier)
                .border(
                  width = if (isModified) 2.dp else 1.5.dp,
                  color =
                    if (isModified) MaterialTheme.colorScheme.primary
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
            } else if (isModified) {
              val badgeTint =
                if (paletteColor.luminance() > 0.5f) Color(0xFF18181B) else Color.White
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

@Composable
private fun TextDefaultFontSection(
  selectedFont: FreeCanvasFontOption,
  selectedCustomFontId: String?,
  importedFonts: List<ImportedFontFamily>,
  onSelectFont: (FreeCanvasFontOption, String?) -> Unit,
  onImportFontClick: () -> Unit,
  onRequestDeleteFont: (ImportedFontFamily) -> Unit = {},
) {
  val animScope = rememberCoroutineScope()
  val importIconScale = remember { Animatable(1f) }
  val importIconLiftDp = remember { Animatable(0f) }
  val importInteraction = remember { MutableInteractionSource() }
  val importTactile = rememberTactileMotion(importInteraction, pressedScale = 0.95f)

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("text_default_font_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.TextFields,
      title = stringResource(R.string.text_default_font_label),
    )

    FreeCanvasFontDropdown(
      selectedFont = selectedFont,
      selectedCustomFontId = selectedCustomFontId,
      importedFonts = importedFonts,
      onSelectFont = onSelectFont,
      onDeleteCustomFont = onRequestDeleteFont,
      triggerTestTag = "text_default_font_dropdown",
    )

    FilledTonalButton(
      onClick = {
        importTactile.triggerClickBounce()
        animScope.launch {
          importIconLiftDp.snapTo(0f)
          importIconScale.snapTo(1f)
          launch {
            importIconLiftDp.animateTo(
              targetValue = -5f,
              animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
            )
            importIconLiftDp.animateTo(
              targetValue = 0f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
          launch {
            importIconScale.animateTo(
              targetValue = 1.24f,
              animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
            )
            importIconScale.animateTo(
              targetValue = 1f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
        }
        onImportFontClick()
      },
      interactionSource = importInteraction,
      shape = RoundedCornerShape(16.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .tactileScale(importTactile)
          .testTag("text_import_font_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.UploadFile,
        contentDescription = null,
        modifier =
          Modifier.size(18.dp).graphicsLayer {
            scaleX = importIconScale.value
            scaleY = importIconScale.value
            translationY = importIconLiftDp.value * density
          },
      )
      Spacer(modifier = Modifier.width(8.dp))
      SingleLineAutoSizeText(
        text = stringResource(R.string.text_import_font_button),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun RelativeSizeScalingSection(
  enabled: Boolean,
  cardTag: String,
  switchTag: String,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.relative_size_scaling_title),
    subtitle = stringResource(R.string.relative_size_scaling_subtitle),
    checked = enabled,
    cardTag = cardTag,
    switchTag = switchTag,
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.ZoomIn,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
private fun SaveExportLocationSection(
  exportLocationDisplay: String,
  hasCustomLocation: Boolean,
  onBrowse: () -> Unit,
  onResetToDefault: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("save_export_location_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.FolderOpen,
      title = stringResource(R.string.save_export_location_title),
    )

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = exportLocationDisplay,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("save_export_location_path"),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val browseInteraction = remember { MutableInteractionSource() }
      val browseTactile = rememberTactileMotion(browseInteraction, pressedScale = 0.95f)
      FilledTonalButton(
        onClick = {
          browseTactile.triggerClickBounce()
          onBrowse()
        },
        interactionSource = browseInteraction,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier =
          Modifier.weight(1f)
            .heightIn(min = 48.dp)
            .tactileScale(browseTactile)
            .testTag("save_export_location_browse_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.FolderOpen,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        SingleLineAutoSizeText(
          text = stringResource(R.string.save_export_browse_button),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }

      if (hasCustomLocation) {
        val resetInteraction = remember { MutableInteractionSource() }
        val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.94f)
        OutlinedButton(
          onClick = {
            resetTactile.triggerClickBounce()
            onResetToDefault()
          },
          interactionSource = resetInteraction,
          shape = CircleShape,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = Color.Transparent,
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .tactileScale(resetTactile)
              .testTag("save_export_location_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.save_export_reset_button),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun PreserveCanvasBackgroundSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.preserve_canvas_background_title),
    subtitle = stringResource(R.string.preserve_canvas_background_subtitle),
    checked = enabled,
    cardTag = "preserve_canvas_background_card",
    switchTag = "preserve_canvas_background_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.Wallpaper,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CanvasBackgroundSection(
  selectedColor: Color,
  onSelectPreset: (Color) -> Unit,
  onOpenCustomPicker: () -> Unit,
) {
  val selectedArgb = selectedColor.toArgb()
  val isPreset = FreeCanvasBackgroundPresets.presets.any { it.color.toArgb() == selectedArgb }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("canvas_background_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.ColorLens,
      title = stringResource(R.string.canvas_background_title),
    )
    Text(
      text = stringResource(R.string.canvas_background_subtitle),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FreeCanvasBackgroundPresets.presets.forEachIndexed { idx, preset ->
        val selected = preset.color.toArgb() == selectedArgb
        val interaction = remember { MutableInteractionSource() }
        val tactile = rememberTactileMotion(interaction, pressedScale = 0.88f)
        val checkTint =
          if (FreeCanvasBackgroundPresets.isLightColor(preset.color)) Color(0xFF18181B)
          else Color.White

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(tactile)
              .clip(CircleShape)
              .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
              ) {
                tactile.triggerClickBounce()
                onSelectPreset(preset.color)
              }
              .semantics { contentDescription = "${preset.name} canvas background" }
              .testTag("canvas_bg_preset_$idx"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(38.dp)
                .clip(CircleShape)
                .background(preset.color)
                .border(
                  width = if (selected) 2.5.dp else 1.dp,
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
      val customTactile = rememberTactileMotion(customInteraction, pressedScale = 0.92f)
      Surface(
        onClick = {
          customTactile.triggerClickBounce()
          onOpenCustomPicker()
        },
        interactionSource = customInteraction,
        shape = CircleShape,
        color =
          if (!isPreset) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor =
          if (!isPreset) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
          Modifier.height(48.dp)
            .tactileScale(customTactile)
            .testTag("canvas_bg_custom_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier.size(18.dp)
                .clip(CircleShape)
                .background(selectedColor)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
          Text(
            text = stringResource(R.string.canvas_background_custom),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PageDecorationSection(
  selectedDecoration: FreeCanvasPageDecoration,
  selectedDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  canvasBackgroundColor: Color,
  onSelectDecoration: (FreeCanvasPageDecoration) -> Unit,
  onSelectDecorationType: (FreeCanvasPageDecorationType) -> Unit = {},
) {
  val isLightPaper = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  val previewPatternColor =
    if (isLightPaper) Color(0xFF64748B).copy(alpha = 0.55f)
    else Color(0xFFCBD5E1).copy(alpha = 0.52f)
  val tileShape = RoundedCornerShape(14.dp)

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("page_decoration_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.GridOn,
      title = stringResource(R.string.page_decoration_title),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FreeCanvasPageDecoration.entries.forEach { deco ->
        val selected = deco == selectedDecoration
        val interaction = remember { MutableInteractionSource() }
        val tactile = rememberTactileMotion(interaction, pressedScale = 0.90f)
        val cdRes =
          when (deco) {
            FreeCanvasPageDecoration.BLANK -> R.string.cd_page_deco_blank
            FreeCanvasPageDecoration.CLOSE_LINES -> R.string.cd_page_deco_close_lines
            FreeCanvasPageDecoration.NORMAL_LINES -> R.string.cd_page_deco_normal_lines
            FreeCanvasPageDecoration.FAR_LINES -> R.string.cd_page_deco_far_lines
            FreeCanvasPageDecoration.SMALL_GRID -> R.string.cd_page_deco_small_grid
            FreeCanvasPageDecoration.BIG_GRID -> R.string.cd_page_deco_big_grid
          }
        val contentDesc = stringResource(cdRes)

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(50.dp)
              .tactileScale(tactile)
              .clip(tileShape)
              .background(canvasBackgroundColor)
              .border(
                width = if (selected) 2.5.dp else 1.dp,
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
                shape = tileShape,
              )
              .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
              ) {
                tactile.triggerClickBounce()
                onSelectDecoration(deco)
              }
              .semantics { contentDescription = contentDesc }
              .testTag("page_decoration_${deco.name.lowercase()}"),
        ) {
          Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            val w = size.width
            val h = size.height
            val strokePx = 1.2.dp.toPx()
            val strokeStyle = decorationStrokeStyle(selectedDecorationType, strokePx)
            when (deco) {
              FreeCanvasPageDecoration.BLANK -> Unit
              FreeCanvasPageDecoration.CLOSE_LINES -> {
                val count = 5
                for (i in 1..count) {
                  val y = h * i / (count + 1)
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                }
              }
              FreeCanvasPageDecoration.NORMAL_LINES -> {
                val count = 3
                for (i in 1..count) {
                  val y = h * i / (count + 1)
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                }
              }
              FreeCanvasPageDecoration.FAR_LINES -> {
                val count = 2
                for (i in 1..count) {
                  val y = h * i / (count + 1)
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                }
              }
              FreeCanvasPageDecoration.SMALL_GRID -> {
                val count = 3
                for (i in 1..count) {
                  val y = h * i / (count + 1)
                  val x = w * i / (count + 1)
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                }
              }
              FreeCanvasPageDecoration.BIG_GRID -> {
                val count = 1
                for (i in 1..count) {
                  val y = h * i / (count + 1)
                  val x = w * i / (count + 1)
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                  drawLine(
                    color = previewPatternColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = strokePx,
                    cap = strokeStyle.cap,
                    pathEffect = strokeStyle.pathEffect,
                  )
                }
              }
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = selectedDecoration != FreeCanvasPageDecoration.BLANK,
      enter =
        expandVertically(
          expandFrom = Alignment.Top,
          animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
        ) +
          slideInVertically(
            initialOffsetY = { -it / 3 },
            animationSpec = tween(durationMillis = 200, easing = CanvasModalDecelerateEasing),
          ) +
          fadeIn(animationSpec = tween(durationMillis = 170, easing = LinearOutSlowInEasing)),
      exit =
        shrinkVertically(
          shrinkTowards = Alignment.Top,
          animationSpec = tween(durationMillis = 190, easing = CanvasModalAccelerateEasing),
        ) +
          slideOutVertically(
            targetOffsetY = { -it / 3 },
            animationSpec = tween(durationMillis = 180, easing = CanvasModalAccelerateEasing),
          ) +
          fadeOut(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("page_decoration_type_section"),
      ) {
        SettingsDivider()
        SettingTitleRow(
          icon = DecorationTypeDashedIcon,
          title = stringResource(R.string.page_decoration_type_title),
        )
        Row(
          modifier = Modifier.fillMaxWidth().testTag("page_decoration_type_selector"),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val types = FreeCanvasPageDecorationType.entries
          types.forEachIndexed { index, type ->
            val selected = type == selectedDecorationType
            val isFirst = index == 0
            val isLast = index == types.lastIndex
            val startCorner by
              animateDpAsState(
                targetValue = if (selected || isFirst) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
                label = "decoTypeStartCorner",
              )
            val endCorner by
              animateDpAsState(
                targetValue = if (selected || isLast) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
                label = "decoTypeEndCorner",
              )
            val buttonShape =
              RoundedCornerShape(
                topStart = startCorner,
                bottomStart = startCorner,
                topEnd = endCorner,
                bottomEnd = endCorner,
              )
            val containerColor by
              animateColorAsState(
                targetValue =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHighest,
                animationSpec = tween(durationMillis = 170),
                label = "decoTypeBg",
              )
            val contentColor by
              animateColorAsState(
                targetValue =
                  if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 170),
                label = "decoTypeFg",
              )
            val labelRes =
              when (type) {
                FreeCanvasPageDecorationType.SOLID -> R.string.page_decoration_type_solid
                FreeCanvasPageDecorationType.DASHED -> R.string.page_decoration_type_dashed
                FreeCanvasPageDecorationType.DOTTED -> R.string.page_decoration_type_dotted
              }
            val iconVec =
              when (type) {
                FreeCanvasPageDecorationType.SOLID -> DecorationTypeSolidIcon
                FreeCanvasPageDecorationType.DASHED -> DecorationTypeDashedIcon
                FreeCanvasPageDecorationType.DOTTED -> DecorationTypeDottedIcon
              }
            val labelText = stringResource(labelRes)
            val interaction = remember { MutableInteractionSource() }
            val tactile = rememberTactileMotion(interaction, pressedScale = 0.93f)

            Surface(
              onClick = {
                tactile.triggerClickBounce()
                onSelectDecorationType(type)
              },
              interactionSource = interaction,
              shape = buttonShape,
              color = containerColor,
              contentColor = contentColor,
              border =
                BorderStroke(
                  width = if (selected) 1.5.dp else 1.dp,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .tactileScale(tactile)
                  .semantics {
                    this.selected = selected
                    contentDescription = labelText
                  }
                  .testTag("page_decoration_type_${type.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
              ) {
                Icon(
                  imageVector = iconVec,
                  contentDescription = null,
                  tint = contentColor,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = labelText,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

private val DecorationTypeSolidIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "DecorationTypeSolid",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  )
    .apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(4f, 10.75f)
        horizontalLineTo(20f)
        curveTo(20.69f, 10.75f, 21.25f, 11.31f, 21.25f, 12f)
        curveTo(21.25f, 12.69f, 20.69f, 13.25f, 20f, 13.25f)
        horizontalLineTo(4f)
        curveTo(3.31f, 13.25f, 2.75f, 12.69f, 2.75f, 12f)
        curveTo(2.75f, 11.31f, 3.31f, 10.75f, 4f, 10.75f)
        close()
      }
    }
    .build()
}

private val DecorationTypeDashedIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "DecorationTypeDashed",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  )
    .apply {
      val segments = listOf(3f to 7.5f, 9.75f to 14.25f, 16.5f to 21f)
      segments.forEach { (startX, endX) ->
        path(fill = SolidColor(Color.Black)) {
          moveTo(startX, 10.75f)
          horizontalLineTo(endX)
          curveTo(endX + 0.65f, 10.75f, endX + 1.15f, 11.31f, endX + 1.15f, 12f)
          curveTo(endX + 1.15f, 12.69f, endX + 0.65f, 13.25f, endX, 13.25f)
          horizontalLineTo(startX)
          curveTo(startX - 0.65f, 13.25f, startX - 1.15f, 12.69f, startX - 1.15f, 12f)
          curveTo(startX - 1.15f, 11.31f, startX - 0.65f, 10.75f, startX, 10.75f)
          close()
        }
      }
    }
    .build()
}

private val DecorationTypeDottedIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "DecorationTypeDotted",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  )
    .apply {
      val centers = listOf(4.2f, 9.4f, 14.6f, 19.8f)
      val r = 1.65f
      centers.forEach { cx ->
        path(fill = SolidColor(Color.Black)) {
          moveTo(cx, 12f - r)
          curveTo(cx + r * 0.55f, 12f - r, cx + r, 12f - r * 0.55f, cx + r, 12f)
          curveTo(cx + r, 12f + r * 0.55f, cx + r * 0.55f, 12f + r, cx, 12f + r)
          curveTo(cx - r * 0.55f, 12f + r, cx - r, 12f + r * 0.55f, cx - r, 12f)
          curveTo(cx - r, 12f - r * 0.55f, cx - r * 0.55f, 12f - r, cx, 12f - r)
          close()
        }
      }
    }
    .build()
}
