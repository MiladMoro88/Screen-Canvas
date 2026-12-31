package com.sc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.AppLanguage
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.freecanvas.AutoSaveSection
import com.sc.freecanvas.CanvasBackgroundSection
import com.sc.freecanvas.CanvasGeneralSubsectionHeader
import com.sc.freecanvas.CheckboxCheckedLineStyleSection
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.HandwritingDetectionModelsSection
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelStatusStore
import com.sc.freecanvas.InfiniteCanvasSubsectionHeader
import com.sc.freecanvas.InfiniteCanvasViewpointMarkerToggleSection
import com.sc.freecanvas.MathematicalFunctionsDetectionSection
import com.sc.freecanvas.PageDecorationSection
import com.sc.freecanvas.PagedCanvasAutoAddToggleSection
import com.sc.freecanvas.PagedCanvasAutoRemoveToggleSection
import com.sc.freecanvas.PagedCanvasSeparationSection
import com.sc.freecanvas.PagedCanvasSizeSection
import com.sc.freecanvas.PagedCanvasSubsectionHeader
import com.sc.freecanvas.PreserveCanvasBackgroundSection
import com.sc.freecanvas.RelativeSizeScalingSection
import com.sc.freecanvas.SaveExportLocationSection
import com.sc.freecanvas.TextDefaultFontSection
import com.sc.freecanvas.TextPaletteSection
import com.sc.freecanvas.TextSizeSettingsSection
import com.sc.ui.components.AutoCollapseOverlaySection
import com.sc.ui.components.BrushPaletteSection
import com.sc.ui.components.BrushSizeSection
import com.sc.ui.components.CollapsedBubbleSubsectionHeader
import com.sc.ui.components.DoubleClickToCollapseSection
import com.sc.ui.components.EraserSizeSection
import com.sc.ui.components.ExpandedOverlaySubsectionHeader
import com.sc.ui.components.ExpressiveExpandableSection
import com.sc.ui.components.GesturesSection
import com.sc.ui.components.HighlightOpacitySection
import com.sc.ui.components.HighlightPaletteSection
import com.sc.ui.components.HighlightSizeSection
import com.sc.ui.components.OverlayDirectionSection
import com.sc.ui.components.OverlaySizeSection
import com.sc.ui.components.OverlayTransparencySection
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.SettingsDivider
import com.sc.ui.components.SettingsGroupBox
import com.sc.ui.components.SettingsGroupIconAnim
import com.sc.ui.components.SettingTitleRow
import com.sc.ui.components.SettingsToggleCard
import com.sc.ui.components.ShapeAutoCorrectionSection
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.StrokeEraserSection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import com.sc.ui.theme.PlusJakartaSansFontFamily
import com.sc.ui.theme.RubikFontFamily
import kotlinx.coroutines.launch

@Composable
internal fun MainMenuSettingsCard(
  uiState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
  onClickResetSettings: () -> Unit,
  onClickImportExportSettings: () -> Unit = {},
  searchQueryPreview: String = "",
  searchPillHidden: Boolean = false,
  onOpenSearch: (pillBoundsInRoot: Rect?) -> Unit = {},
  onSearchPillBoundsChanged: (Rect) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var pillBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth().testTag("settings_box"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      CardSectionHeader(
        icon = Icons.Rounded.Settings,
        title = stringResource(R.string.settings_title),
      )

      SettingsSearchPill(
        queryPreview = searchQueryPreview,
        hidden = searchPillHidden,
        onClick = { onOpenSearch(pillBoundsInRoot) },
        modifier =
          Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            pillBoundsInRoot = bounds
            onSearchPillBoundsChanged(bounds)
          },
      )

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
            // 1. App Settings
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
              EnableBlurSection(
                enabled = !uiState.disableBlur,
                enhancedBlurEnabled = uiState.enhancedBlurEnabled,
                onToggleEnableBlur = { enabled -> callbacks.onToggleDisableBlur(!enabled) },
                onToggleEnhancedBlur = callbacks.onToggleEnhancedBlur,
              )
              SettingsDivider()
              ScreenAlwaysOnSection(
                enabled = uiState.screenAlwaysOn,
                onToggle = callbacks.onToggleScreenAlwaysOn,
              )
              SettingsDivider()
              AutoHideTopBarSection(
                enabled = uiState.autoHideTopBarInFreeCanvas,
                onToggle = callbacks.onToggleAutoHideTopBarInFreeCanvas,
              )
              SettingsDivider()
              RotateScreenIndependentlySection(
                enabled = uiState.rotateScreenIndependently,
                onToggle = callbacks.onToggleRotateScreenIndependently,
              )
              ExpressiveExpandableSection(
                expanded = uiState.easterEggDiscovered,
                slideUpFraction = 0.14f,
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  SettingsDivider()
                  ToggleEasterEggSection(
                    enabled = uiState.easterEggEnabled,
                    onToggle = callbacks.onToggleEasterEgg,
                  )
                }
              }
              SettingsDivider()
              SettingsToggleCard(
                title = stringResource(R.string.fast_startup_title),
                subtitle = stringResource(R.string.fast_startup_subtitle),
                checked = uiState.fastStartupEnabled,
                cardTag = "fast_startup_card",
                switchTag = "fast_startup_switch",
                onToggle = callbacks.onToggleFastStartup,
                iconContent = {
                  Icon(
                    imageVector = Icons.Rounded.FlashOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                },
              )
              SettingsDivider()
              AppLanguageSection(
                selectedLanguage = uiState.appLanguage,
                onSelectLanguage = callbacks.onSelectAppLanguage,
              )
            }

            // 2. Overlay + Free Canvas Settings OR merged General Settings
            AnimatedContent(
              targetState = uiState.syncSettingsEnabled,
              transitionSpec = {
                if (targetState) {
                  // Merging: Overlay & Free Canvas pull together (via animateEnterExit), General Settings pops up
                  (fadeIn(tween(180, delayMillis = 120, easing = LinearOutSlowInEasing)) +
                    scaleIn(
                      initialScale = 0.72f,
                      animationSpec = spring(dampingRatio = 0.48f, stiffness = 340f),
                    ))
                    .togetherWith(
                      fadeOut(tween(170, delayMillis = 40, easing = FastOutSlowInEasing)) +
                        scaleOut(
                          targetScale = 0.88f,
                          animationSpec = tween(210, easing = FastOutSlowInEasing),
                        )
                    )
                    .using(
                      SizeTransform(clip = false) { _, _ ->
                        spring(dampingRatio = 0.62f, stiffness = 290f)
                      }
                    )
                } else {
                  // Splitting: General Settings shrinks away, Overlay & Free Canvas spring outward
                  (fadeIn(tween(190, delayMillis = 70, easing = LinearOutSlowInEasing)) +
                    scaleIn(
                      initialScale = 0.90f,
                      animationSpec = spring(dampingRatio = 0.56f, stiffness = 340f),
                    ))
                    .togetherWith(
                      fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                        scaleOut(
                          targetScale = 0.78f,
                          animationSpec = tween(160, easing = FastOutSlowInEasing),
                        )
                    )
                    .using(
                      SizeTransform(clip = false) { _, _ ->
                        spring(dampingRatio = 0.68f, stiffness = 310f)
                      }
                    )
                }
              },
              contentAlignment = Alignment.Center,
              label = "syncSettingsCategoriesMorph",
            ) { synced ->
              if (synced) {
                SyncedGeneralSettingsCategory(
                  uiState = uiState,
                  freeCanvasState = freeCanvasState,
                  callbacks = callbacks,
                )
              } else {
                val mergeTopModifier =
                  Modifier.animateEnterExit(
                    enter =
                      slideInVertically(
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = 330f),
                        initialOffsetY = { it / 2 },
                      ),
                    exit =
                      slideOutVertically(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        targetOffsetY = { it / 2 + 18 },
                      ),
                  )
                val mergeBottomModifier =
                  Modifier.animateEnterExit(
                    enter =
                      slideInVertically(
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = 330f),
                        initialOffsetY = { -it / 2 },
                      ),
                    exit =
                      slideOutVertically(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        targetOffsetY = { -(it / 2 + 18) },
                      ),
                  )
                UnsyncedCanvasCategories(
                  uiState = uiState,
                  freeCanvasState = freeCanvasState,
                  callbacks = callbacks,
                  overlayGroupModifier = mergeTopModifier,
                  freeCanvasGroupModifier = mergeBottomModifier,
                )
              }
            }

            // 3. Sync Settings Toggle
            SettingsToggleCard(
              title = stringResource(R.string.sync_settings_title),
              subtitle = stringResource(R.string.sync_settings_subtitle),
              checked = uiState.syncSettingsEnabled,
              cardTag = "sync_settings_card",
              switchTag = "sync_settings_switch",
              onToggle = callbacks.onToggleSyncSettings,
              iconContent = {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
              },
            )

        // 4. Import/Export Settings
        ImportExportSettingsButton(onClickImportExportSettings = onClickImportExportSettings)

        // 5. Reset Settings
        ResetSettingsButton(onClickResetSettings = onClickResetSettings)
      }
    }
  }
}

@Composable
private fun SettingsSearchPill(
  queryPreview: String,
  hidden: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier =
      modifier.fillMaxWidth()
        .heightIn(min = 50.dp)
        .graphicsLayer { alpha = if (hidden) 0f else 1f }
        .testTag("settings_search_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = stringResource(R.string.settings_search_placeholder),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = queryPreview.ifBlank { stringResource(R.string.settings_search_placeholder) },
        style = MaterialTheme.typography.bodyLarge,
        color =
          if (queryPreview.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun UnsyncedCanvasCategories(
  uiState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
  overlayGroupModifier: Modifier = Modifier,
  freeCanvasGroupModifier: Modifier = Modifier,
) {
  val nestedBg =
    MaterialTheme.colorScheme.surfaceContainer.copy(
      alpha = if (!uiState.disableBlur) 0.86f else 1f
    )
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Overlay Settings Category -> nested Overlay, Brush, Highlighter, Eraser, Tools
    SettingsGroupBox(
      title = stringResource(R.string.settings_group_overlay),
      testTag = "settings_group_overlay",
      iconAnimKind = SettingsGroupIconAnim.OVERLAY,
      modifier = overlayGroupModifier,
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.Layers,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
      },
    ) {
      SharedOverlaySubgroup(
        testTag = "overlay_settings_group_overlay",
        containerColor = nestedBg,
        direction = uiState.overlayDirection,
        horizontalLeftToRight = uiState.horizontalLeftToRight,
        size = uiState.overlaySize,
        transparency = uiState.overlayTransparency,
        doubleClickToCollapseEnabled = uiState.doubleClickToCollapseEnabled,
        autoCollapseOverlayEnabled = uiState.autoCollapseOverlayEnabled,
        onSelectDirection = callbacks.onSelectOverlayDirection,
        onToggleHorizontalLtr = callbacks.onToggleOverlayHorizontalLtr,
        onSelectSize = callbacks.onSelectOverlaySize,
        onSelectTransparency = callbacks.onSelectOverlayTransparency,
        onToggleDoubleClickToCollapse = callbacks.onToggleOverlayDoubleClickToCollapse,
        onToggleAutoCollapseOverlay = callbacks.onToggleOverlayAutoCollapseOverlay,
      )
      SharedBrushSubgroup(
        testTag = "overlay_settings_group_brush",
        containerColor = nestedBg,
        thicknessPx = uiState.savedBrushThicknessPx,
        selectedColor = uiState.selectedColor,
        paletteColors = uiState.paletteColors,
        onThicknessChange = callbacks.onOverlayBrushSizeChange,
        onClickSlot = { slot ->
          callbacks.onOpenPalettePicker(
            MenuPaletteEditRequest(PaletteEditTarget.Brush(slot), MenuSettingsScope.OVERLAY)
          )
        },
        onLongPressSlot = callbacks.onSelectOverlayBrushSlot,
      )
      SharedHighlighterSubgroup(
        testTag = "overlay_settings_group_highlighter",
        containerColor = nestedBg,
        thicknessPx = uiState.savedHighlightThicknessPx,
        opacityPercent = uiState.highlightOpacityPercent,
        opacityAlpha = uiState.highlightOpacityAlpha,
        selectedColor = uiState.selectedHighlightColor,
        paletteColors = uiState.highlightPaletteColors,
        onThicknessChange = callbacks.onOverlayHighlightSizeChange,
        onOpacityChange = callbacks.onOverlayHighlightOpacityChange,
        onClickSlot = { slot ->
          callbacks.onOpenPalettePicker(
            MenuPaletteEditRequest(PaletteEditTarget.Highlight(slot), MenuSettingsScope.OVERLAY)
          )
        },
        onLongPressSlot = callbacks.onSelectOverlayHighlightSlot,
      )
      SharedEraserSubgroup(
        testTag = "overlay_settings_group_eraser",
        containerColor = nestedBg,
        thicknessPx = uiState.eraserThicknessPx,
        strokeEraserEnabled = uiState.strokeEraserEnabled,
        onThicknessChange = callbacks.onOverlayEraserSizeChange,
        onToggleStrokeEraser = callbacks.onToggleOverlayStrokeEraser,
      )
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_tools),
        testTag = "overlay_settings_group_tools",
        containerColor = nestedBg,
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
          subtitle = stringResource(R.string.gestures_subtitle),
          onOpenConfigurator = callbacks.onOpenOverlayGestures,
        )
        SettingsDivider()
        ShapeAutoCorrectionSection(
          enabled = uiState.shapeAutoCorrectionEnabled,
          onToggle = callbacks.onToggleOverlayShapeAutoCorrection,
          alignToEightAxisEnabled = uiState.alignToEightAxisEnabled,
          onToggleAlignToEightAxis = callbacks.onToggleOverlayAlignToEightAxis,
        )
        SettingsDivider()
        MathematicalFunctionsDetectionSection(
          enabled = uiState.mathFunctionsDetectionEnabled,
          cardTag = "overlay_math_functions_detection_card",
          switchTag = "overlay_math_functions_detection_switch",
          onToggle = callbacks.onToggleOverlayMathFunctionsDetection,
        )
      }
    }

    // Free Canvas Settings Category -> nested Canvas, Overlay, Brush, Highlighter, Text, Eraser, Saves, Tools
    SettingsGroupBox(
      title = stringResource(R.string.settings_group_free_canvas),
      testTag = "settings_group_free_canvas",
      iconAnimKind = SettingsGroupIconAnim.CANVAS,
      modifier = freeCanvasGroupModifier,
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.Brush,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
      },
    ) {
      FreeCanvasCanvasSubgroup(
        testTag = "free_canvas_menu_group_canvas",
        containerColor = nestedBg,
        freeCanvasState = freeCanvasState,
        callbacks = callbacks,
      )
      SharedOverlaySubgroup(
        testTag = "free_canvas_menu_group_overlay",
        containerColor = nestedBg,
        direction = freeCanvasState.overlayDirection,
        horizontalLeftToRight = freeCanvasState.horizontalLeftToRight,
        size = freeCanvasState.overlaySize,
        transparency = freeCanvasState.overlayTransparency,
        doubleClickToCollapseEnabled = freeCanvasState.doubleClickToCollapseEnabled,
        autoCollapseOverlayEnabled = freeCanvasState.autoCollapseOverlayEnabled,
        onSelectDirection = callbacks.onSelectFreeCanvasDirection,
        onToggleHorizontalLtr = callbacks.onToggleFreeCanvasHorizontalLtr,
        onSelectSize = callbacks.onSelectFreeCanvasSize,
        onSelectTransparency = callbacks.onSelectFreeCanvasTransparency,
        onToggleDoubleClickToCollapse = callbacks.onToggleFreeCanvasDoubleClickToCollapse,
        onToggleAutoCollapseOverlay = callbacks.onToggleFreeCanvasAutoCollapseOverlay,
      )
      SharedBrushSubgroup(
        testTag = "free_canvas_menu_group_brush",
        containerColor = nestedBg,
        thicknessPx = freeCanvasState.savedBrushThicknessPx,
        selectedColor = freeCanvasState.selectedColor,
        paletteColors = freeCanvasState.paletteColors,
        onThicknessChange = callbacks.onFreeCanvasBrushSizeChange,
        onClickSlot = { slot ->
          callbacks.onOpenPalettePicker(
            MenuPaletteEditRequest(PaletteEditTarget.Brush(slot), MenuSettingsScope.FREE_CANVAS)
          )
        },
        onLongPressSlot = callbacks.onSelectFreeCanvasBrushSlot,
      )
      SharedHighlighterSubgroup(
        testTag = "free_canvas_menu_group_highlighter",
        containerColor = nestedBg,
        thicknessPx = freeCanvasState.savedHighlightThicknessPx,
        opacityPercent = freeCanvasState.highlightOpacityPercent,
        opacityAlpha = freeCanvasState.highlightOpacityAlpha,
        selectedColor = freeCanvasState.selectedHighlightColor,
        paletteColors = freeCanvasState.highlightPaletteColors,
        onThicknessChange = callbacks.onFreeCanvasHighlightSizeChange,
        onOpacityChange = callbacks.onFreeCanvasHighlightOpacityChange,
        onClickSlot = { slot ->
          callbacks.onOpenPalettePicker(
            MenuPaletteEditRequest(PaletteEditTarget.Highlight(slot), MenuSettingsScope.FREE_CANVAS)
          )
        },
        onLongPressSlot = callbacks.onSelectFreeCanvasHighlightSlot,
      )
      FreeCanvasTextSubgroup(
        testTag = "free_canvas_menu_group_text",
        containerColor = nestedBg,
        freeCanvasState = freeCanvasState,
        callbacks = callbacks,
      )
      SharedEraserSubgroup(
        testTag = "free_canvas_menu_group_eraser",
        containerColor = nestedBg,
        thicknessPx = freeCanvasState.eraserThicknessPx,
        strokeEraserEnabled = freeCanvasState.strokeEraserEnabled,
        onThicknessChange = callbacks.onFreeCanvasEraserSizeChange,
        onToggleStrokeEraser = callbacks.onToggleFreeCanvasStrokeEraser,
      )
      FreeCanvasSavesSubgroup(
        testTag = "free_canvas_menu_group_saves",
        containerColor = nestedBg,
        freeCanvasState = freeCanvasState,
        callbacks = callbacks,
      )
      SettingsGroupBox(
        title = stringResource(R.string.settings_group_tools),
        testTag = "free_canvas_menu_group_tools",
        containerColor = nestedBg,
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
          activeGestureCount =
            freeCanvasState.gestureBindings.values.count { it != GestureAction.NONE },
          subtitle = stringResource(R.string.free_canvas_gestures_subtitle),
          onOpenConfigurator = callbacks.onOpenFreeCanvasGestures,
        )
        SettingsDivider()
        ShapeAutoCorrectionSection(
          enabled = freeCanvasState.shapeAutoCorrectionEnabled,
          onToggle = callbacks.onToggleFreeCanvasShapeAutoCorrection,
          alignToEightAxisEnabled = freeCanvasState.alignToEightAxisEnabled,
          onToggleAlignToEightAxis = callbacks.onToggleFreeCanvasAlignToEightAxis,
        )
        SettingsDivider()
        MathematicalFunctionsDetectionSection(
          enabled = freeCanvasState.mathFunctionsDetectionEnabled,
          cardTag = "math_functions_detection_card",
          switchTag = "math_functions_detection_switch",
          onToggle = callbacks.onToggleMathFunctionsDetection,
        )
        SettingsDivider()
        RelativeSizeScalingSection(
          enabled = freeCanvasState.relativeSizeScaling,
          cardTag = "relative_size_scaling_card",
          switchTag = "relative_size_scaling_switch",
          onToggle = callbacks.onToggleRelativeSizeScaling,
        )
      }
    }
  }
}

@Composable
private fun SyncedGeneralSettingsCategory(
  uiState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
) {
  val nestedBg =
    MaterialTheme.colorScheme.surfaceContainer.copy(
      alpha = if (!uiState.disableBlur) 0.86f else 1f
    )
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_general),
    testTag = "settings_group_general",
    iconAnimKind = SettingsGroupIconAnim.APP,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.Tune,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
    },
  ) {
    // Subsection 1: General (Overlay, Brush, Highlighter, Eraser, Tools without Gestures/Scaling)
    SubsectionHeader(
      icon = Icons.Rounded.Tune,
      title = stringResource(R.string.settings_subsection_general),
      testTag = "settings_subsection_general",
    )
    SharedOverlaySubgroup(
      testTag = "general_settings_group_overlay",
      containerColor = nestedBg,
      direction = uiState.overlayDirection,
      horizontalLeftToRight = uiState.horizontalLeftToRight,
      size = uiState.overlaySize,
      transparency = uiState.overlayTransparency,
      doubleClickToCollapseEnabled = uiState.doubleClickToCollapseEnabled,
      autoCollapseOverlayEnabled = uiState.autoCollapseOverlayEnabled,
      onSelectDirection = callbacks.onSelectOverlayDirection,
      onToggleHorizontalLtr = callbacks.onToggleOverlayHorizontalLtr,
      onSelectSize = callbacks.onSelectOverlaySize,
      onSelectTransparency = callbacks.onSelectOverlayTransparency,
      onToggleDoubleClickToCollapse = callbacks.onToggleOverlayDoubleClickToCollapse,
      onToggleAutoCollapseOverlay = callbacks.onToggleOverlayAutoCollapseOverlay,
    )
    SharedBrushSubgroup(
      testTag = "general_settings_group_brush",
      containerColor = nestedBg,
      thicknessPx = uiState.savedBrushThicknessPx,
      selectedColor = uiState.selectedColor,
      paletteColors = uiState.paletteColors,
      onThicknessChange = callbacks.onOverlayBrushSizeChange,
      onClickSlot = { slot ->
        callbacks.onOpenPalettePicker(
          MenuPaletteEditRequest(PaletteEditTarget.Brush(slot), MenuSettingsScope.OVERLAY)
        )
      },
      onLongPressSlot = callbacks.onSelectOverlayBrushSlot,
    )
    SharedHighlighterSubgroup(
      testTag = "general_settings_group_highlighter",
      containerColor = nestedBg,
      thicknessPx = uiState.savedHighlightThicknessPx,
      opacityPercent = uiState.highlightOpacityPercent,
      opacityAlpha = uiState.highlightOpacityAlpha,
      selectedColor = uiState.selectedHighlightColor,
      paletteColors = uiState.highlightPaletteColors,
      onThicknessChange = callbacks.onOverlayHighlightSizeChange,
      onOpacityChange = callbacks.onOverlayHighlightOpacityChange,
      onClickSlot = { slot ->
        callbacks.onOpenPalettePicker(
          MenuPaletteEditRequest(PaletteEditTarget.Highlight(slot), MenuSettingsScope.OVERLAY)
        )
      },
      onLongPressSlot = callbacks.onSelectOverlayHighlightSlot,
    )
    SharedEraserSubgroup(
      testTag = "general_settings_group_eraser",
      containerColor = nestedBg,
      thicknessPx = uiState.eraserThicknessPx,
      strokeEraserEnabled = uiState.strokeEraserEnabled,
      onThicknessChange = callbacks.onOverlayEraserSizeChange,
      onToggleStrokeEraser = callbacks.onToggleOverlayStrokeEraser,
    )
    SettingsGroupBox(
      title = stringResource(R.string.settings_group_tools),
      testTag = "general_settings_group_tools",
      containerColor = nestedBg,
      iconAnimKind = SettingsGroupIconAnim.TOOLS,
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.AutoFixHigh,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
      },
    ) {
      ShapeAutoCorrectionSection(
        enabled = uiState.shapeAutoCorrectionEnabled,
        onToggle = callbacks.onToggleOverlayShapeAutoCorrection,
        alignToEightAxisEnabled = uiState.alignToEightAxisEnabled,
        onToggleAlignToEightAxis = callbacks.onToggleOverlayAlignToEightAxis,
      )
      SettingsDivider()
      MathematicalFunctionsDetectionSection(
        enabled = uiState.mathFunctionsDetectionEnabled,
        cardTag = "math_functions_detection_card",
        switchTag = "math_functions_detection_switch",
        onToggle = callbacks.onToggleOverlayMathFunctionsDetection,
      )
    }

    // Subsection 2: Overlay (Gestures only)
    SubsectionHeader(
      icon = Icons.Rounded.Layers,
      title = stringResource(R.string.settings_subsection_overlay),
      testTag = "settings_subsection_overlay",
    )
    SettingsGroupBox(
      title = stringResource(R.string.settings_group_tools),
      testTag = "general_overlay_group_tools",
      containerColor = nestedBg,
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
        subtitle = stringResource(R.string.gestures_subtitle),
        onOpenConfigurator = callbacks.onOpenOverlayGestures,
      )
    }

    // Subsection 3: Free Canvas (Canvas, Text, Saves, Tools with FC Gestures & Relative Size Scaling)
    SubsectionHeader(
      icon = Icons.Rounded.Brush,
      title = stringResource(R.string.settings_subsection_free_canvas),
      testTag = "settings_subsection_free_canvas",
    )
    FreeCanvasCanvasSubgroup(
      testTag = "general_free_canvas_group_canvas",
      containerColor = nestedBg,
      freeCanvasState = freeCanvasState,
      callbacks = callbacks,
    )
    FreeCanvasTextSubgroup(
      testTag = "general_free_canvas_group_text",
      containerColor = nestedBg,
      freeCanvasState = freeCanvasState,
      callbacks = callbacks,
    )
    FreeCanvasSavesSubgroup(
      testTag = "general_free_canvas_group_saves",
      containerColor = nestedBg,
      freeCanvasState = freeCanvasState,
      callbacks = callbacks,
    )
    SettingsGroupBox(
      title = stringResource(R.string.settings_group_tools),
      testTag = "general_free_canvas_group_tools",
      containerColor = nestedBg,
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
        activeGestureCount =
          freeCanvasState.gestureBindings.values.count { it != GestureAction.NONE },
        subtitle = stringResource(R.string.free_canvas_gestures_subtitle),
        onOpenConfigurator = callbacks.onOpenFreeCanvasGestures,
      )
      SettingsDivider()
      RelativeSizeScalingSection(
        enabled = freeCanvasState.relativeSizeScaling,
        cardTag = "relative_size_scaling_card",
        switchTag = "relative_size_scaling_switch",
        onToggle = callbacks.onToggleRelativeSizeScaling,
      )
    }
  }
}

@Composable
private fun SubsectionHeader(
  icon: ImageVector,
  title: String,
  testTag: String,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 4.dp).width(IntrinsicSize.Max),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = accentColor,
        )
      }
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(1.5.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.72f))
      )
    }
  }
}

@Composable
private fun SharedOverlaySubgroup(
  testTag: String,
  containerColor: Color,
  direction: com.sc.drawing.OverlayDirection,
  horizontalLeftToRight: Boolean,
  size: com.sc.drawing.OverlaySize,
  transparency: com.sc.drawing.OverlayTransparency,
  doubleClickToCollapseEnabled: Boolean,
  autoCollapseOverlayEnabled: Boolean,
  onSelectDirection: (com.sc.drawing.OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
  onSelectSize: (com.sc.drawing.OverlaySize) -> Unit,
  onSelectTransparency: (com.sc.drawing.OverlayTransparency) -> Unit,
  onToggleDoubleClickToCollapse: (Boolean) -> Unit,
  onToggleAutoCollapseOverlay: (Boolean) -> Unit,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_appearance),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.OVERLAY,
    iconContent = {
      Icon(imageVector = Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(20.dp))
    },
  ) {
    ExpandedOverlaySubsectionHeader(testTag = "${testTag}_expanded_header")
    OverlayDirectionSection(
      selectedDirection = direction,
      horizontalLeftToRight = horizontalLeftToRight,
      onSelectDirection = onSelectDirection,
      onToggleHorizontalLtr = onToggleHorizontalLtr,
    )
    SettingsDivider()
    OverlaySizeSection(selectedSize = size, onSelectSize = onSelectSize)
    SettingsDivider()
    OverlayTransparencySection(selectedTransparency = transparency, onSelectTransparency = onSelectTransparency)
    SettingsDivider()
    CollapsedBubbleSubsectionHeader(testTag = "${testTag}_collapsed_header")
    DoubleClickToCollapseSection(
      enabled = doubleClickToCollapseEnabled,
      onToggle = onToggleDoubleClickToCollapse,
      cardTag = "${testTag}_double_click_collapse_card",
      switchTag = "${testTag}_double_click_collapse_switch",
    )
    SettingsDivider()
    AutoCollapseOverlaySection(
      enabled = autoCollapseOverlayEnabled,
      onToggle = onToggleAutoCollapseOverlay,
      cardTag = "${testTag}_auto_collapse_card",
      switchTag = "${testTag}_auto_collapse_switch",
    )
  }
}

@Composable
private fun SharedBrushSubgroup(
  testTag: String,
  containerColor: Color,
  thicknessPx: Float,
  selectedColor: Color,
  paletteColors: List<Color>,
  onThicknessChange: (Float) -> Unit,
  onClickSlot: (Int) -> Unit,
  onLongPressSlot: ((Int) -> Unit)? = null,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_brush),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.BRUSH,
    iconContent = {
      Icon(imageVector = Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(20.dp))
    },
  ) {
    BrushSizeSection(
      thicknessPx = thicknessPx,
      selectedColor = selectedColor,
      onThicknessChange = onThicknessChange,
    )
    SettingsDivider()
    BrushPaletteSection(
      paletteColors = paletteColors,
      selectedColor = selectedColor,
      onClickSlot = onClickSlot,
      onLongPressSlot = onLongPressSlot,
    )
  }
}

@Composable
private fun SharedHighlighterSubgroup(
  testTag: String,
  containerColor: Color,
  thicknessPx: Float,
  opacityPercent: Int,
  opacityAlpha: Float,
  selectedColor: Color,
  paletteColors: List<Color>,
  onThicknessChange: (Float) -> Unit,
  onOpacityChange: (Int) -> Unit,
  onClickSlot: (Int) -> Unit,
  onLongPressSlot: ((Int) -> Unit)? = null,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_highlighter),
    testTag = testTag,
    containerColor = containerColor,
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
      thicknessPx = thicknessPx,
      selectedColor = selectedColor,
      opacityAlpha = opacityAlpha,
      onThicknessChange = onThicknessChange,
    )
    SettingsDivider()
    HighlightOpacitySection(
      opacityPercent = opacityPercent,
      selectedColor = selectedColor,
      onOpacityChange = onOpacityChange,
    )
    SettingsDivider()
    HighlightPaletteSection(
      paletteColors = paletteColors,
      selectedColor = selectedColor,
      onClickSlot = onClickSlot,
      onLongPressSlot = onLongPressSlot,
    )
  }
}

@Composable
private fun SharedEraserSubgroup(
  testTag: String,
  containerColor: Color,
  thicknessPx: Float,
  strokeEraserEnabled: Boolean,
  onThicknessChange: (Float) -> Unit,
  onToggleStrokeEraser: (Boolean) -> Unit,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_eraser),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.ERASER,
    iconContent = {
      Icon(
        painter = painterResource(id = R.drawable.ic_eraser_tool),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
    },
  ) {
    EraserSizeSection(thicknessPx = thicknessPx, onThicknessChange = onThicknessChange)
    SettingsDivider()
    StrokeEraserSection(enabled = strokeEraserEnabled, onToggle = onToggleStrokeEraser)
  }
}

@Composable
private fun FreeCanvasCanvasSubgroup(
  testTag: String,
  containerColor: Color,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_canvas),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.CANVAS,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.FormatColorFill,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
    },
  ) {
    CanvasGeneralSubsectionHeader(testTag = "${testTag}_general_header")
    CanvasBackgroundSection(
      selectedColor = freeCanvasState.canvasBackgroundColor,
      onSelectPreset = callbacks.onSelectFreeCanvasBg,
      onOpenCustomPicker = callbacks.onOpenFreeCanvasBgPicker,
    )
    SettingsDivider()
    PageDecorationSection(
      selectedDecoration = freeCanvasState.pageDecoration,
      selectedDecorationType = freeCanvasState.pageDecorationType,
      canvasBackgroundColor = freeCanvasState.canvasBackgroundColor,
      onSelectDecoration = callbacks.onSelectFreeCanvasPageDecoration,
      onSelectDecorationType = callbacks.onSelectFreeCanvasPageDecorationType,
    )
    SettingsDivider()
    InfiniteCanvasSubsectionHeader(testTag = "${testTag}_infinite_header")
    InfiniteCanvasViewpointMarkerToggleSection(
      enabled = freeCanvasState.viewpointChangeMarkerEnabled,
      onToggle = callbacks.onToggleFreeCanvasViewpointChangeMarker,
    )
    SettingsDivider()
    PagedCanvasSubsectionHeader(testTag = "${testTag}_paged_header")
    PagedCanvasSizeSection(
      selectedPreset = freeCanvasState.pagePreset,
      rotated = freeCanvasState.pageRotated,
      onSelectPreset = callbacks.onSelectFreeCanvasPagePreset,
      onToggleRotated = callbacks.onToggleFreeCanvasPageRotated,
    )
    SettingsDivider()
    PagedCanvasSeparationSection(
      seamlessPages = freeCanvasState.seamlessPages,
      canvasBackgroundColor = freeCanvasState.canvasBackgroundColor,
      onSelectSeamless = callbacks.onSelectFreeCanvasSeamlessPages,
    )
    SettingsDivider()
    PagedCanvasAutoAddToggleSection(
      enabled = freeCanvasState.autoAddPagesEnabled,
      onToggle = callbacks.onToggleFreeCanvasAutoAddPages,
    )
    SettingsDivider()
    PagedCanvasAutoRemoveToggleSection(
      enabled = freeCanvasState.autoRemoveEmptyPagesEnabled,
      onToggle = callbacks.onToggleFreeCanvasAutoRemoveEmptyPages,
    )
  }
}

@Composable
private fun FreeCanvasTextSubgroup(
  testTag: String,
  containerColor: Color,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_text),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.TEXT,
    iconContent = {
      Icon(imageVector = Icons.Rounded.Title, contentDescription = null, modifier = Modifier.size(20.dp))
    },
  ) {
    TextSizeSettingsSection(
      fontSizeWorld = freeCanvasState.textFontSizeWorld,
      onFontSizeChange = callbacks.onFreeCanvasTextSizeChange,
    )
    SettingsDivider()
    TextPaletteSection(
      paletteColors = freeCanvasState.textPaletteColors,
      selectedColorIndex = freeCanvasState.selectedTextColorIndex,
      onClickSlot = { slot ->
        if (slot == 0) {
          callbacks.onClickAdaptiveTextColorInfo()
        } else {
          callbacks.onOpenPalettePicker(
            MenuPaletteEditRequest(
              PaletteEditTarget.TextPalette(
                slotIndex = slot,
                autoContrastColor =
                  FreeCanvasTextPalette.resolveContrastAutoColor(
                    freeCanvasState.canvasBackgroundColor
                  ),
              ),
              MenuSettingsScope.FREE_CANVAS,
            )
          )
        }
      },
      onLongPressSlot = callbacks.onSelectFreeCanvasTextSlot,
    )
    SettingsDivider()
    CheckboxCheckedLineStyleSection(
      selectedStyle = freeCanvasState.checkboxCheckedLineStyle,
      onSelectStyle = callbacks.onSelectCheckboxCheckedLineStyle,
    )
    SettingsDivider()
    TextDefaultFontSection(
      selectedFont = freeCanvasState.defaultTextFont,
      selectedCustomFontId = freeCanvasState.defaultCustomFontId,
      importedFonts = freeCanvasState.importedFonts,
      onSelectFont = callbacks.onSelectFreeCanvasFont,
      onImportFontClick = callbacks.onImportFontClick,
      onRequestDeleteFont = callbacks.onRequestDeleteFont,
    )
    val downloadedHandwriting by HandwritingModelStatusStore.downloaded.collectAsState()
    SettingsDivider()
    HandwritingDetectionModelsSection(
      downloadedLanguages = downloadedHandwriting,
      onDownloadModel = callbacks.onRequestDownloadHandwritingModel,
      onDeleteModel = callbacks.onRequestDeleteHandwritingModel,
    )
  }
}

@Composable
private fun FreeCanvasSavesSubgroup(
  testTag: String,
  containerColor: Color,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
) {
  SettingsGroupBox(
    title = stringResource(R.string.settings_group_saves),
    testTag = testTag,
    containerColor = containerColor,
    iconAnimKind = SettingsGroupIconAnim.SAVES,
    iconContent = {
      Icon(
        painter = painterResource(id = R.drawable.ic_save_load_page),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
    },
  ) {
    AutoSaveSection(
      autoSaveEnabled = freeCanvasState.autoSaveEnabled,
      onToggleAutoSave = callbacks.onToggleAutoSave,
      manualSavesOnlyEnabled = freeCanvasState.autoSaveManualSavesOnly,
      onToggleManualSavesOnly = callbacks.onToggleAutoSaveManualOnly,
    )
    SettingsDivider()
    SettingsToggleCard(
      title = stringResource(R.string.save_viewpoint_location_title),
      subtitle = stringResource(R.string.save_viewpoint_location_subtitle),
      checked = freeCanvasState.saveViewpointLocationEnabled,
      cardTag = "save_viewpoint_location_card",
      switchTag = "save_viewpoint_location_switch",
      onToggle = callbacks.onToggleSaveViewpointLocation,
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.MyLocation,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      },
    )
    SettingsDivider()
    PreserveCanvasBackgroundSection(
      enabled = freeCanvasState.preserveCanvasBackground,
      interactive = true,
      onToggle = callbacks.onTogglePreserveCanvasBg,
    )
    SettingsDivider()
    SaveExportLocationSection(
      exportLocationDisplay = freeCanvasState.exportLocationDisplay,
      hasCustomLocation = freeCanvasState.exportTreeUri != null,
      onBrowse = callbacks.onBrowseExportLocation,
      onResetToDefault = callbacks.onResetExportLocation,
    )
  }
}

@Composable
private fun ImportExportSettingsButton(onClickImportExportSettings: () -> Unit) {
  val accentBg = MaterialTheme.colorScheme.primaryContainer
  val accentContent = MaterialTheme.colorScheme.onPrimaryContainer
  val interaction = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interaction, pressedScale = 0.965f)

  Button(
    onClick = {
      tactile.triggerClickBounce()
      onClickImportExportSettings()
    },
    interactionSource = interaction,
    shape = RoundedCornerShape(22.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = accentBg,
        contentColor = accentContent,
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 50.dp)
        .tactileScale(tactile)
        .testTag("import_export_settings_button"),
  ) {
    Icon(
      imageVector = Icons.Rounded.ImportExport,
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    SingleLineAutoSizeText(
      text = stringResource(R.string.import_export_settings_button),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      modifier = Modifier.weight(1f, fill = false),
    )
  }
}

@Composable
private fun ResetSettingsButton(onClickResetSettings: () -> Unit) {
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

@Composable
internal fun AppLanguageSection(
  selectedLanguage: AppLanguage,
  onSelectLanguage: (AppLanguage) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().testTag("app_language_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.Language,
      title = stringResource(R.string.app_language_title),
    )
    Row(
      modifier = Modifier.fillMaxWidth().testTag("app_language_selector"),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val languages = AppLanguage.entries
      languages.forEachIndexed { index, language ->
        val selected = language == selectedLanguage
        val isFirst = index == 0
        val isLast = index == languages.lastIndex
        val startCorner by
          animateDpAsState(
            targetValue = if (selected || isFirst) 24.dp else 8.dp,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
            label = "appLangStartCorner",
          )
        val endCorner by
          animateDpAsState(
            targetValue = if (selected || isLast) 24.dp else 8.dp,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
            label = "appLangEndCorner",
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
            label = "appLangBg",
          )
        val contentColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(durationMillis = 170),
            label = "appLangFg",
          )
        val labelRes =
          when (language) {
            AppLanguage.ENGLISH -> R.string.app_language_english
            AppLanguage.PERSIAN -> R.string.app_language_persian
          }
        val labelText = stringResource(labelRes)
        val labelFontFamily =
          when (language) {
            AppLanguage.ENGLISH -> PlusJakartaSansFontFamily
            AppLanguage.PERSIAN -> RubikFontFamily
          }
        val interaction = remember { MutableInteractionSource() }
        val tactile = rememberTactileMotion(interaction, pressedScale = 0.93f)

        Surface(
          onClick = {
            tactile.triggerClickBounce()
            onSelectLanguage(language)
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
              .testTag("app_language_${language.name.lowercase()}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            SingleLineAutoSizeText(
              text = labelText,
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = labelFontFamily),
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }
      }
    }
  }
}
