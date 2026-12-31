package com.sc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.AutoSaveSection
import com.sc.freecanvas.CanvasBackgroundSection
import com.sc.freecanvas.CheckboxCheckedLineStyle
import com.sc.freecanvas.CheckboxCheckedLineStyleSection
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.ImportedFontFamily
import com.sc.freecanvas.InfiniteCanvasViewpointMarkerToggleSection
import com.sc.freecanvas.PageDecorationSection
import com.sc.freecanvas.PagedCanvasAutoAddToggleSection
import com.sc.freecanvas.PagedCanvasAutoRemoveToggleSection
import com.sc.freecanvas.PagedCanvasSeparationSection
import com.sc.freecanvas.PagedCanvasSizeSection
import com.sc.freecanvas.PreserveCanvasBackgroundSection
import com.sc.freecanvas.RelativeSizeScalingSection
import com.sc.freecanvas.SaveExportLocationSection
import com.sc.freecanvas.TextDefaultFontSection
import com.sc.freecanvas.TextPaletteSection
import com.sc.freecanvas.TextSizeSettingsSection
import com.sc.ui.components.AutoCollapseOverlaySection
import com.sc.ui.components.BrushPaletteSection
import com.sc.ui.components.BrushSizeSection
import com.sc.ui.components.DoubleClickToCollapseSection
import com.sc.ui.components.EraserSizeSection
import com.sc.ui.components.GesturesSection
import com.sc.ui.components.HighlightOpacitySection
import com.sc.ui.components.HighlightPaletteSection
import com.sc.ui.components.HighlightSizeSection
import com.sc.ui.components.OverlayDirectionSection
import com.sc.ui.components.OverlaySizeSection
import com.sc.ui.components.OverlayTransparencySection
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.SettingsToggleCard
import com.sc.ui.components.ShapeAutoCorrectionSection
import com.sc.ui.components.StrokeEraserSection

internal enum class MenuSettingsScope {
  OVERLAY,
  FREE_CANVAS,
}

internal data class MenuPaletteEditRequest(
  val target: PaletteEditTarget,
  val scope: MenuSettingsScope,
)

internal data class MenuSettingsCallbacks(
  val onToggleScreenAlwaysOn: (Boolean) -> Unit,
  val onToggleAutoHideTopBarInFreeCanvas: (Boolean) -> Unit,
  val onToggleRotateScreenIndependently: (Boolean) -> Unit,
  val onToggleDisableBlur: (Boolean) -> Unit,
  val onToggleEnhancedBlur: (Boolean) -> Unit,
  val onToggleFastStartup: (Boolean) -> Unit = {},
  val onSelectAppLanguage: (com.sc.drawing.AppLanguage) -> Unit = {},
  val onToggleEasterEgg: (Boolean) -> Unit,
  val onSelectOverlayDirection: (OverlayDirection) -> Unit,
  val onToggleOverlayHorizontalLtr: (Boolean) -> Unit,
  val onSelectOverlaySize: (OverlaySize) -> Unit,
  val onSelectOverlayTransparency: (OverlayTransparency) -> Unit,
  val onToggleOverlayDoubleClickToCollapse: (Boolean) -> Unit = {},
  val onToggleOverlayAutoCollapseOverlay: (Boolean) -> Unit = {},
  val onOverlayBrushSizeChange: (Float) -> Unit,
  val onOverlayHighlightSizeChange: (Float) -> Unit,
  val onOverlayHighlightOpacityChange: (Int) -> Unit,
  val onOverlayEraserSizeChange: (Float) -> Unit,
  val onToggleOverlayStrokeEraser: (Boolean) -> Unit,
  val onToggleOverlayShapeAutoCorrection: (Boolean) -> Unit,
  val onToggleOverlayAlignToEightAxis: (Boolean) -> Unit,
  val onToggleOverlayMathFunctionsDetection: (Boolean) -> Unit = {},
  val onOpenOverlayGestures: () -> Unit,
  val onSelectFreeCanvasBg: (Color) -> Unit,
  val onOpenFreeCanvasBgPicker: () -> Unit,
  val onSelectFreeCanvasPageDecoration: (FreeCanvasPageDecoration) -> Unit,
  val onSelectFreeCanvasPageDecorationType: (FreeCanvasPageDecorationType) -> Unit,
  val onSelectFreeCanvasPagePreset: (FreeCanvasPagePreset) -> Unit = {},
  val onToggleFreeCanvasPageRotated: (Boolean) -> Unit = {},
  val onSelectFreeCanvasSeamlessPages: (Boolean) -> Unit = {},
  val onToggleFreeCanvasAutoAddPages: (Boolean) -> Unit = {},
  val onToggleFreeCanvasAutoRemoveEmptyPages: (Boolean) -> Unit = {},
  val onToggleFreeCanvasViewpointChangeMarker: (Boolean) -> Unit = {},
  val onSelectFreeCanvasDirection: (OverlayDirection) -> Unit,
  val onToggleFreeCanvasHorizontalLtr: (Boolean) -> Unit,
  val onSelectFreeCanvasSize: (OverlaySize) -> Unit,
  val onSelectFreeCanvasTransparency: (OverlayTransparency) -> Unit,
  val onToggleFreeCanvasDoubleClickToCollapse: (Boolean) -> Unit = {},
  val onToggleFreeCanvasAutoCollapseOverlay: (Boolean) -> Unit = {},
  val onFreeCanvasBrushSizeChange: (Float) -> Unit,
  val onFreeCanvasHighlightSizeChange: (Float) -> Unit,
  val onFreeCanvasHighlightOpacityChange: (Int) -> Unit,
  val onFreeCanvasTextSizeChange: (Float) -> Unit,
  val onSelectFreeCanvasFont: (FreeCanvasFontOption, String?) -> Unit,
  val onImportFontClick: () -> Unit,
  val onRequestDeleteFont: (ImportedFontFamily) -> Unit,
  val onFreeCanvasEraserSizeChange: (Float) -> Unit,
  val onToggleFreeCanvasStrokeEraser: (Boolean) -> Unit,
  val onToggleAutoSave: (Boolean) -> Unit,
  val onToggleAutoSaveManualOnly: (Boolean) -> Unit,
  val onToggleSaveViewpointLocation: (Boolean) -> Unit,
  val onTogglePreserveCanvasBg: (Boolean) -> Unit,
  val onBrowseExportLocation: () -> Unit,
  val onResetExportLocation: () -> Unit,
  val onOpenFreeCanvasGestures: () -> Unit,
  val onToggleFreeCanvasShapeAutoCorrection: (Boolean) -> Unit,
  val onToggleFreeCanvasAlignToEightAxis: (Boolean) -> Unit,
  val onToggleRelativeSizeScaling: (Boolean) -> Unit,
  val onToggleMathFunctionsDetection: (Boolean) -> Unit = {},
  val onRequestDownloadHandwritingModel: (com.sc.freecanvas.HandwritingLanguage) -> Unit = {},
  val onRequestDeleteHandwritingModel: (com.sc.freecanvas.HandwritingLanguage) -> Unit = {},
  val onOpenPalettePicker: (MenuPaletteEditRequest) -> Unit,
  val onToggleSyncSettings: (Boolean) -> Unit,
  val onSelectOverlayBrushSlot: (Int) -> Unit = {},
  val onSelectOverlayHighlightSlot: (Int) -> Unit = {},
  val onSelectFreeCanvasBrushSlot: (Int) -> Unit = {},
  val onSelectFreeCanvasHighlightSlot: (Int) -> Unit = {},
  val onSelectFreeCanvasTextSlot: (Int) -> Unit = {},
  val onSelectCheckboxCheckedLineStyle: (CheckboxCheckedLineStyle) -> Unit = {},
  val onClickAdaptiveTextColorInfo: () -> Unit = {},
)

internal data class MainMenuSettingSearchItem(
  val id: String,
  val breadcrumb: String,
  val title: String,
  val subtitle: String,
  val keywords: String,
  val content: @Composable () -> Unit,
)

internal fun buildHighlightedSearchText(
  text: String,
  query: String,
): AnnotatedString {
  val trimmed = query.trim()
  if (trimmed.isEmpty()) return AnnotatedString(text)
  val lowerText = text.lowercase()
  val lowerQuery = trimmed.lowercase()
  return buildAnnotatedString {
    var cursor = 0
    while (cursor < text.length) {
      val matchIdx = lowerText.indexOf(lowerQuery, startIndex = cursor)
      if (matchIdx < 0) {
        append(text.substring(cursor))
        break
      }
      if (matchIdx > cursor) {
        append(text.substring(cursor, matchIdx))
      }
      withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
        append(text.substring(matchIdx, matchIdx + trimmed.length))
      }
      cursor = matchIdx + trimmed.length
    }
  }
}

@Composable
internal fun rememberFilteredMainMenuSettings(
  query: String,
  uiState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
): List<MainMenuSettingSearchItem> {
  val appBreadcrumb = stringResource(R.string.settings_group_app)
  val overlayRoot = stringResource(R.string.settings_group_overlay)
  val freeCanvasRoot = stringResource(R.string.settings_group_free_canvas)
  val generalRoot = stringResource(R.string.settings_group_general)
  val subGeneral = stringResource(R.string.settings_subsection_general)
  val subOverlay = stringResource(R.string.settings_subsection_overlay)
  val subFreeCanvas = stringResource(R.string.settings_subsection_free_canvas)

  val grpCanvas = stringResource(R.string.settings_group_canvas)
  val grpOverlay = stringResource(R.string.settings_group_appearance)
  val grpBrush = stringResource(R.string.settings_group_brush)
  val grpHighlighter = stringResource(R.string.settings_group_highlighter)
  val grpText = stringResource(R.string.settings_group_text)
  val grpEraser = stringResource(R.string.settings_group_eraser)
  val grpSaves = stringResource(R.string.settings_group_saves)
  val grpTools = stringResource(R.string.settings_group_tools)

  val synced = uiState.syncSettingsEnabled
  val overlaySharedPrefix =
    if (synced) "$generalRoot > $subGeneral" else overlayRoot
  val overlayGesturesBreadcrumb =
    if (synced) "$generalRoot > $subOverlay" else "$overlayRoot > $grpTools"
  val freeCanvasBreadcrumbPrefix =
    if (synced) "$generalRoot > $subFreeCanvas" else freeCanvasRoot

  val appScreenAlwaysOnTitle = stringResource(R.string.screen_always_on_title)
  val appScreenAlwaysOnSub = stringResource(R.string.screen_always_on_subtitle)
  val appAutoHideTitle = stringResource(R.string.auto_hide_topbar_title)
  val appAutoHideSub = stringResource(R.string.auto_hide_topbar_subtitle)
  val appRotateTitle = stringResource(R.string.rotate_screen_independently_title)
  val appRotateSub = stringResource(R.string.rotate_screen_independently_subtitle)
  val appBlurTitle = stringResource(R.string.disable_blur_title)
  val appBlurSub = stringResource(R.string.disable_blur_subtitle)
  val appEnhancedBlurTitle = stringResource(R.string.enhanced_blur_title)
  val appEnhancedBlurSub = stringResource(R.string.enhanced_blur_subtitle)
  val appFastStartupTitle = stringResource(R.string.fast_startup_title)
  val appFastStartupSub = stringResource(R.string.fast_startup_subtitle)
  val appLanguageTitle = stringResource(R.string.app_language_title)
  val appLanguageEnglish = stringResource(R.string.app_language_english)
  val appLanguagePersian = stringResource(R.string.app_language_persian)

  val subExpanded = stringResource(R.string.appearance_subsection_expanded_overlay)
  val subCollapsed = stringResource(R.string.appearance_subsection_collapsed_bubble)
  val dirTitle = stringResource(R.string.overlay_direction_title)
  val ltrTitle = stringResource(R.string.horizontal_ltr_title)
  val sizeTitle = stringResource(R.string.overlay_size_title)
  val transpTitle = stringResource(R.string.overlay_transparency_title)
  val doubleClickCollapseTitle = stringResource(R.string.double_click_to_collapse_title)
  val doubleClickCollapseSub = stringResource(R.string.double_click_to_collapse_subtitle)
  val autoCollapseTitle = stringResource(R.string.auto_collapse_overlay_title)
  val autoCollapseSub = stringResource(R.string.auto_collapse_overlay_subtitle)
  val brushSizeTitle = stringResource(R.string.brush_thickness_label)
  val brushPalTitle = stringResource(R.string.brush_palette_title)
  val brushPalSub = stringResource(R.string.brush_palette_subtitle)
  val hlSizeTitle = stringResource(R.string.highlight_size_label)
  val hlOpacityTitle = stringResource(R.string.highlight_opacity_label)
  val hlPalTitle = stringResource(R.string.highlight_palette_title)
  val hlPalSub = stringResource(R.string.highlight_palette_subtitle)
  val eraserSizeTitle = stringResource(R.string.eraser_size_label)
  val strokeEraserTitle = stringResource(R.string.stroke_eraser_title)
  val strokeEraserSub = stringResource(R.string.stroke_eraser_subtitle)
  val gesturesTitle = stringResource(R.string.gestures_title)
  val overlayGesturesSub = stringResource(R.string.gestures_subtitle)
  val freeCanvasGesturesSub = stringResource(R.string.free_canvas_gestures_subtitle)
  val shapeCorrectionTitle = stringResource(R.string.shape_auto_correction_title)
  val shapeCorrectionSub = stringResource(R.string.shape_auto_correction_subtitle)
  val align8Title = stringResource(R.string.align_to_eight_axis_title)

  val canvasBgTitle = stringResource(R.string.canvas_background_title)
  val canvasBgSub = stringResource(R.string.canvas_background_subtitle)
  val pageDecoTitle = stringResource(R.string.page_decoration_title)
  val canvasSubGeneral = stringResource(R.string.canvas_section_general)
  val canvasSubInfinite = stringResource(R.string.canvas_section_infinite)
  val infiniteViewpointMarkerTitle = stringResource(R.string.infinite_canvas_viewpoint_marker_title)
  val infiniteViewpointMarkerSub = stringResource(R.string.infinite_canvas_viewpoint_marker_subtitle)
  val canvasSubPaged = stringResource(R.string.canvas_section_paged)
  val pagedSizeTitle = stringResource(R.string.paged_canvas_size_title)
  val pagedLayoutTitle = stringResource(R.string.paged_canvas_page_layout_title)
  val pagedAutoAddTitle = stringResource(R.string.paged_canvas_auto_add_title)
  val pagedAutoAddSub = stringResource(R.string.paged_canvas_auto_add_subtitle)
  val pagedAutoRemoveTitle = stringResource(R.string.paged_canvas_auto_remove_title)
  val pagedAutoRemoveSub = stringResource(R.string.paged_canvas_auto_remove_subtitle)
  val textSizeTitle = stringResource(R.string.text_font_size_label)
  val textPalTitle = stringResource(R.string.text_palette_title)
  val textPalSub = stringResource(R.string.text_palette_subtitle)
  val textFontTitle = stringResource(R.string.text_default_font_label)
  val autoSaveTitle = stringResource(R.string.auto_save_title)
  val autoSaveSub = stringResource(R.string.auto_save_subtitle)
  val saveViewTitle = stringResource(R.string.save_viewpoint_location_title)
  val saveViewSub = stringResource(R.string.save_viewpoint_location_subtitle)
  val preserveBgTitle = stringResource(R.string.preserve_canvas_background_title)
  val preserveBgSub = stringResource(R.string.preserve_canvas_background_subtitle)
  val exportLocTitle = stringResource(R.string.save_export_location_title)
  val relScalingTitle = stringResource(R.string.relative_size_scaling_title)
  val relScalingSub = stringResource(R.string.relative_size_scaling_subtitle)
  val handwritingModelsTitle = stringResource(R.string.free_canvas_handwriting_detection_title)
  val handwritingModelsSub = stringResource(R.string.free_canvas_handwriting_models_list_title)
  val mathDetectionTitle = stringResource(R.string.math_functions_detection_title)
  val mathDetectionSub = stringResource(R.string.math_functions_detection_subtitle)
  val syncTitle = stringResource(R.string.sync_settings_title)
  val syncSub = stringResource(R.string.sync_settings_subtitle)
  val settingsRootLabel = stringResource(R.string.settings_title)

  val trimmedQuery = query.trim().lowercase()
  if (trimmedQuery.isEmpty()) return emptyList()

  val overlayBrushSizeSub = stringResource(R.string.unit_px_value, uiState.savedBrushThicknessPx.toInt())
  val overlayHighlightSizeSub = stringResource(R.string.unit_px_value, uiState.savedHighlightThicknessPx.toInt())
  val overlayEraserSizeSub = stringResource(R.string.unit_px_value, uiState.eraserThicknessPx.toInt())
  val fcBrushSizeSub = stringResource(R.string.unit_px_value, freeCanvasState.savedBrushThicknessPx.toInt())
  val fcHighlightSizeSub = stringResource(R.string.unit_px_value, freeCanvasState.savedHighlightThicknessPx.toInt())
  val fcTextSizeSub = stringResource(R.string.unit_px_value, freeCanvasState.textFontSizeWorld.toInt())
  val fcEraserSizeSub = stringResource(R.string.unit_px_value, freeCanvasState.eraserThicknessPx.toInt())

  // Note: Water Canvas settings are intentionally never indexed in search.
  val allItems =
    remember(uiState, freeCanvasState, callbacks, synced, overlaySharedPrefix, overlayGesturesBreadcrumb, freeCanvasBreadcrumbPrefix, overlayBrushSizeSub, overlayHighlightSizeSub, overlayEraserSizeSub, fcBrushSizeSub, fcHighlightSizeSub, fcTextSizeSub, fcEraserSizeSub, handwritingModelsTitle, handwritingModelsSub, mathDetectionTitle, mathDetectionSub) {
    buildList {
      // App Settings
      add(
        MainMenuSettingSearchItem(
          id = "app_screen_always_on",
          breadcrumb = appBreadcrumb,
          title = appScreenAlwaysOnTitle,
          subtitle = appScreenAlwaysOnSub,
          keywords = "screen always on awake keep display",
        ) {
          ScreenAlwaysOnSection(
            enabled = uiState.screenAlwaysOn,
            onToggle = callbacks.onToggleScreenAlwaysOn,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "app_auto_hide_topbar",
          breadcrumb = appBreadcrumb,
          title = appAutoHideTitle,
          subtitle = appAutoHideSub,
          keywords = "auto hide topbar top bar free canvas idle",
        ) {
          AutoHideTopBarSection(
            enabled = uiState.autoHideTopBarInFreeCanvas,
            onToggle = callbacks.onToggleAutoHideTopBarInFreeCanvas,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "app_rotate_independently",
          breadcrumb = appBreadcrumb,
          title = appRotateTitle,
          subtitle = appRotateSub,
          keywords = "rotate screen independently orientation sensor auto-rotate",
        ) {
          RotateScreenIndependentlySection(
            enabled = uiState.rotateScreenIndependently,
            onToggle = callbacks.onToggleRotateScreenIndependently,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "app_enable_blur",
          breadcrumb = appBreadcrumb,
          title = appBlurTitle,
          subtitle = "$appBlurSub • $appEnhancedBlurTitle",
          keywords = "enable disable blur backdrop popup glass performance enhanced live static real-time $appEnhancedBlurTitle $appEnhancedBlurSub",
        ) {
          EnableBlurSection(
            enabled = !uiState.disableBlur,
            enhancedBlurEnabled = uiState.enhancedBlurEnabled,
            onToggleEnableBlur = { enabled -> callbacks.onToggleDisableBlur(!enabled) },
            onToggleEnhancedBlur = callbacks.onToggleEnhancedBlur,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "app_fast_startup",
          breadcrumb = appBreadcrumb,
          title = appFastStartupTitle,
          subtitle = appFastStartupSub,
          keywords = "fast startup background service launch speed warm memory",
        ) {
          com.sc.ui.components.SettingsToggleCard(
            title = appFastStartupTitle,
            subtitle = appFastStartupSub,
            checked = uiState.fastStartupEnabled,
            cardTag = "search_fast_startup_card",
            switchTag = "search_fast_startup_switch",
            onToggle = callbacks.onToggleFastStartup,
            iconContent = {
              androidx.compose.material3.Icon(
                imageVector = Icons.Rounded.FlashOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            },
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "app_language",
          breadcrumb = appBreadcrumb,
          title = appLanguageTitle,
          subtitle = "$appLanguageEnglish • $appLanguagePersian",
          keywords = "app settings language english persian farsi rtl زبان فارسی انگلیسی",
        ) {
          AppLanguageSection(
            selectedLanguage = uiState.appLanguage,
            onSelectLanguage = callbacks.onSelectAppLanguage,
          )
        }
      )

      // Overlay (or Shared General) Settings
      add(
        MainMenuSettingSearchItem(
          id = "overlay_direction",
          breadcrumb = "$overlaySharedPrefix > $grpOverlay > $subExpanded",
          title = dirTitle,
          subtitle = "$ltrTitle • Vertical • Horizontal",
          keywords = "overlay direction vertical horizontal left to right pill expanded",
        ) {
          OverlayDirectionSection(
            selectedDirection = uiState.overlayDirection,
            horizontalLeftToRight = uiState.horizontalLeftToRight,
            onSelectDirection = callbacks.onSelectOverlayDirection,
            onToggleHorizontalLtr = callbacks.onToggleOverlayHorizontalLtr,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_size",
          breadcrumb = "$overlaySharedPrefix > $grpOverlay > $subExpanded",
          title = sizeTitle,
          subtitle = "Small • Medium • Big",
          keywords = "overlay size small medium big pill expanded",
        ) {
          OverlaySizeSection(
            selectedSize = uiState.overlaySize,
            onSelectSize = callbacks.onSelectOverlaySize,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_transparency",
          breadcrumb = "$overlaySharedPrefix > $grpOverlay > $subExpanded",
          title = transpTitle,
          subtitle = "Opaque • Semi-Transparent • Transparent",
          keywords = "overlay transparency opaque semi transparent glass pill expanded",
        ) {
          OverlayTransparencySection(
            selectedTransparency = uiState.overlayTransparency,
            onSelectTransparency = callbacks.onSelectOverlayTransparency,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_double_click_collapse",
          breadcrumb = "$overlaySharedPrefix > $grpOverlay > $subCollapsed",
          title = doubleClickCollapseTitle,
          subtitle = doubleClickCollapseSub,
          keywords = "double click tap collapse bubble overlay minimize",
        ) {
          DoubleClickToCollapseSection(
            enabled = uiState.doubleClickToCollapseEnabled,
            onToggle = callbacks.onToggleOverlayDoubleClickToCollapse,
            cardTag = "search_overlay_double_click_collapse_card",
            switchTag = "search_overlay_double_click_collapse_switch",
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_auto_collapse",
          breadcrumb = "$overlaySharedPrefix > $grpOverlay > $subCollapsed",
          title = autoCollapseTitle,
          subtitle = autoCollapseSub,
          keywords = "auto collapse bubble timer 5 seconds inactivity overlay",
        ) {
          AutoCollapseOverlaySection(
            enabled = uiState.autoCollapseOverlayEnabled,
            onToggle = callbacks.onToggleOverlayAutoCollapseOverlay,
            cardTag = "search_overlay_auto_collapse_card",
            switchTag = "search_overlay_auto_collapse_switch",
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_brush_size",
          breadcrumb = "$overlaySharedPrefix > $grpBrush",
          title = brushSizeTitle,
          subtitle = overlayBrushSizeSub,
          keywords = "brush size thickness pen width stroke",
        ) {
          BrushSizeSection(
            thicknessPx = uiState.savedBrushThicknessPx,
            selectedColor = uiState.selectedColor,
            onThicknessChange = callbacks.onOverlayBrushSizeChange,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_brush_palette",
          breadcrumb = "$overlaySharedPrefix > $grpBrush",
          title = brushPalTitle,
          subtitle = brushPalSub,
          keywords = "brush palette color colors swatch customize",
        ) {
          BrushPaletteSection(
            paletteColors = uiState.paletteColors,
            selectedColor = uiState.selectedColor,
            onClickSlot = { slot ->
              callbacks.onOpenPalettePicker(
                MenuPaletteEditRequest(PaletteEditTarget.Brush(slot), MenuSettingsScope.OVERLAY)
              )
            },
            onLongPressSlot = callbacks.onSelectOverlayBrushSlot,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_highlight_size",
          breadcrumb = "$overlaySharedPrefix > $grpHighlighter",
          title = hlSizeTitle,
          subtitle = overlayHighlightSizeSub,
          keywords = "highlight highlighter size thickness marker",
        ) {
          HighlightSizeSection(
            thicknessPx = uiState.savedHighlightThicknessPx,
            selectedColor = uiState.selectedHighlightColor,
            opacityAlpha = uiState.highlightOpacityAlpha,
            onThicknessChange = callbacks.onOverlayHighlightSizeChange,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_highlight_opacity",
          breadcrumb = "$overlaySharedPrefix > $grpHighlighter",
          title = hlOpacityTitle,
          subtitle = "${uiState.highlightOpacityPercent}%",
          keywords = "highlight highlighter opacity transparency alpha",
        ) {
          HighlightOpacitySection(
            opacityPercent = uiState.highlightOpacityPercent,
            selectedColor = uiState.selectedHighlightColor,
            onOpacityChange = callbacks.onOverlayHighlightOpacityChange,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_highlight_palette",
          breadcrumb = "$overlaySharedPrefix > $grpHighlighter",
          title = hlPalTitle,
          subtitle = hlPalSub,
          keywords = "highlight highlighter palette color colors swatch",
        ) {
          HighlightPaletteSection(
            paletteColors = uiState.highlightPaletteColors,
            selectedColor = uiState.selectedHighlightColor,
            onClickSlot = { slot ->
              callbacks.onOpenPalettePicker(
                MenuPaletteEditRequest(PaletteEditTarget.Highlight(slot), MenuSettingsScope.OVERLAY)
              )
            },
            onLongPressSlot = callbacks.onSelectOverlayHighlightSlot,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_eraser_size",
          breadcrumb = "$overlaySharedPrefix > $grpEraser",
          title = eraserSizeTitle,
          subtitle = overlayEraserSizeSub,
          keywords = "eraser size thickness delete",
        ) {
          EraserSizeSection(
            thicknessPx = uiState.eraserThicknessPx,
            onThicknessChange = callbacks.onOverlayEraserSizeChange,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_stroke_eraser",
          breadcrumb = "$overlaySharedPrefix > $grpEraser",
          title = strokeEraserTitle,
          subtitle = strokeEraserSub,
          keywords = "stroke eraser delete entire shape line",
        ) {
          StrokeEraserSection(
            enabled = uiState.strokeEraserEnabled,
            onToggle = callbacks.onToggleOverlayStrokeEraser,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_gestures",
          breadcrumb = overlayGesturesBreadcrumb,
          title = gesturesTitle,
          subtitle = overlayGesturesSub,
          keywords = "gestures multi touch 2 3 4 finger overlay",
        ) {
          GesturesSection(
            activeGestureCount = uiState.gestureBindings.values.count { it != GestureAction.NONE },
            subtitle = overlayGesturesSub,
            onOpenConfigurator = callbacks.onOpenOverlayGestures,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_shape_correction",
          breadcrumb = "$overlaySharedPrefix > $grpTools",
          title = shapeCorrectionTitle,
          subtitle = "$shapeCorrectionSub • $align8Title",
          keywords = "shape auto correction snap lines curves align 8 axis 45",
        ) {
          ShapeAutoCorrectionSection(
            enabled = uiState.shapeAutoCorrectionEnabled,
            onToggle = callbacks.onToggleOverlayShapeAutoCorrection,
            alignToEightAxisEnabled = uiState.alignToEightAxisEnabled,
            onToggleAlignToEightAxis = callbacks.onToggleOverlayAlignToEightAxis,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "overlay_math_functions_detection",
          breadcrumb = "$overlaySharedPrefix > $grpTools",
          title = mathDetectionTitle,
          subtitle = mathDetectionSub,
          keywords = "mathematical functions detection math solver sqrt sin cos tan fraction radical equation x overlay",
        ) {
          com.sc.freecanvas.MathematicalFunctionsDetectionSection(
            enabled = uiState.mathFunctionsDetectionEnabled,
            cardTag = if (synced) "math_functions_detection_card" else "overlay_math_functions_detection_card",
            switchTag = if (synced) "math_functions_detection_switch" else "overlay_math_functions_detection_switch",
            onToggle = callbacks.onToggleOverlayMathFunctionsDetection,
          )
        }
      )

      // Free Canvas Exclusive Settings (always visible)
      add(
        MainMenuSettingSearchItem(
          id = "fc_canvas_background",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubGeneral",
          title = canvasBgTitle,
          subtitle = canvasBgSub,
          keywords = "canvas background color sheet preset custom free canvas general",
        ) {
          CanvasBackgroundSection(
            selectedColor = freeCanvasState.canvasBackgroundColor,
            onSelectPreset = callbacks.onSelectFreeCanvasBg,
            onOpenCustomPicker = callbacks.onOpenFreeCanvasBgPicker,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_page_decoration",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubGeneral",
          title = pageDecoTitle,
          subtitle = "Blank • Lines • Grid • Dotted • Solid • Dashed",
          keywords = "page decoration grid lines dotted dashed solid decoration type free canvas general",
        ) {
          PageDecorationSection(
            selectedDecoration = freeCanvasState.pageDecoration,
            selectedDecorationType = freeCanvasState.pageDecorationType,
            canvasBackgroundColor = freeCanvasState.canvasBackgroundColor,
            onSelectDecoration = callbacks.onSelectFreeCanvasPageDecoration,
            onSelectDecorationType = callbacks.onSelectFreeCanvasPageDecorationType,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_infinite_viewpoint_marker",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubInfinite",
          title = infiniteViewpointMarkerTitle,
          subtitle = infiniteViewpointMarkerSub,
          keywords = "infinite canvas viewpoint change marker border viewport previous location accessibility",
        ) {
          InfiniteCanvasViewpointMarkerToggleSection(
            enabled = freeCanvasState.viewpointChangeMarkerEnabled,
            onToggle = callbacks.onToggleFreeCanvasViewpointChangeMarker,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_paged_size",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubPaged",
          title = pagedSizeTitle,
          subtitle = "A3 • A4 • A5",
          keywords = "paged canvas size preset a3 a4 a5 rotate landscape portrait orientation",
        ) {
          PagedCanvasSizeSection(
            selectedPreset = freeCanvasState.pagePreset,
            rotated = freeCanvasState.pageRotated,
            onSelectPreset = callbacks.onSelectFreeCanvasPagePreset,
            onToggleRotated = callbacks.onToggleFreeCanvasPageRotated,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_paged_layout",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubPaged",
          title = pagedLayoutTitle,
          subtitle = "Separated • Seamless",
          keywords = "paged canvas separated seamless gap pages layout display",
        ) {
          PagedCanvasSeparationSection(
            seamlessPages = freeCanvasState.seamlessPages,
            canvasBackgroundColor = freeCanvasState.canvasBackgroundColor,
            onSelectSeamless = callbacks.onSelectFreeCanvasSeamlessPages,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_paged_auto_add",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubPaged",
          title = pagedAutoAddTitle,
          subtitle = pagedAutoAddSub,
          keywords = "paged canvas auto add pages automatic new page",
        ) {
          PagedCanvasAutoAddToggleSection(
            enabled = freeCanvasState.autoAddPagesEnabled,
            onToggle = callbacks.onToggleFreeCanvasAutoAddPages,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_paged_auto_remove",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpCanvas > $canvasSubPaged",
          title = pagedAutoRemoveTitle,
          subtitle = pagedAutoRemoveSub,
          keywords = "paged canvas auto remove delete empty pages trim beginning end",
        ) {
          PagedCanvasAutoRemoveToggleSection(
            enabled = freeCanvasState.autoRemoveEmptyPagesEnabled,
            onToggle = callbacks.onToggleFreeCanvasAutoRemoveEmptyPages,
          )
        }
      )

      // Free Canvas Shared Settings (only separate in search when NOT synced)
      if (!synced) {
        add(
          MainMenuSettingSearchItem(
            id = "fc_overlay_direction",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpOverlay > $subExpanded",
            title = dirTitle,
            subtitle = "$ltrTitle • Vertical • Horizontal",
            keywords = "free canvas overlay direction vertical horizontal left right expanded",
          ) {
            OverlayDirectionSection(
              selectedDirection = freeCanvasState.overlayDirection,
              horizontalLeftToRight = freeCanvasState.horizontalLeftToRight,
              onSelectDirection = callbacks.onSelectFreeCanvasDirection,
              onToggleHorizontalLtr = callbacks.onToggleFreeCanvasHorizontalLtr,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_overlay_size",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpOverlay > $subExpanded",
            title = sizeTitle,
            subtitle = "Small • Medium • Big",
            keywords = "free canvas overlay size small medium big expanded",
          ) {
            OverlaySizeSection(
              selectedSize = freeCanvasState.overlaySize,
              onSelectSize = callbacks.onSelectFreeCanvasSize,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_overlay_transparency",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpOverlay > $subExpanded",
            title = transpTitle,
            subtitle = "Opaque • Semi-Transparent • Transparent",
            keywords = "free canvas overlay transparency opaque semi transparent expanded",
          ) {
            OverlayTransparencySection(
              selectedTransparency = freeCanvasState.overlayTransparency,
              onSelectTransparency = callbacks.onSelectFreeCanvasTransparency,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_double_click_collapse",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpOverlay > $subCollapsed",
            title = doubleClickCollapseTitle,
            subtitle = doubleClickCollapseSub,
            keywords = "free canvas double click tap collapse bubble overlay minimize",
          ) {
            DoubleClickToCollapseSection(
              enabled = freeCanvasState.doubleClickToCollapseEnabled,
              onToggle = callbacks.onToggleFreeCanvasDoubleClickToCollapse,
              cardTag = "search_fc_double_click_collapse_card",
              switchTag = "search_fc_double_click_collapse_switch",
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_auto_collapse",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpOverlay > $subCollapsed",
            title = autoCollapseTitle,
            subtitle = autoCollapseSub,
            keywords = "free canvas auto collapse bubble timer 5 seconds inactivity overlay",
          ) {
            AutoCollapseOverlaySection(
              enabled = freeCanvasState.autoCollapseOverlayEnabled,
              onToggle = callbacks.onToggleFreeCanvasAutoCollapseOverlay,
              cardTag = "search_fc_auto_collapse_card",
              switchTag = "search_fc_auto_collapse_switch",
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_brush_size",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpBrush",
            title = brushSizeTitle,
            subtitle = fcBrushSizeSub,
            keywords = "free canvas brush size thickness pen",
          ) {
            BrushSizeSection(
              thicknessPx = freeCanvasState.savedBrushThicknessPx,
              selectedColor = freeCanvasState.selectedColor,
              onThicknessChange = callbacks.onFreeCanvasBrushSizeChange,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_brush_palette",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpBrush",
            title = brushPalTitle,
            subtitle = brushPalSub,
            keywords = "free canvas brush palette colors swatch",
          ) {
            BrushPaletteSection(
              paletteColors = freeCanvasState.paletteColors,
              selectedColor = freeCanvasState.selectedColor,
              onClickSlot = { slot ->
                callbacks.onOpenPalettePicker(
                  MenuPaletteEditRequest(
                    PaletteEditTarget.Brush(slot),
                    MenuSettingsScope.FREE_CANVAS,
                  )
                )
              },
              onLongPressSlot = callbacks.onSelectFreeCanvasBrushSlot,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_highlight_size",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpHighlighter",
            title = hlSizeTitle,
            subtitle = fcHighlightSizeSub,
            keywords = "free canvas highlight highlighter size thickness",
          ) {
            HighlightSizeSection(
              thicknessPx = freeCanvasState.savedHighlightThicknessPx,
              selectedColor = freeCanvasState.selectedHighlightColor,
              opacityAlpha = freeCanvasState.highlightOpacityAlpha,
              onThicknessChange = callbacks.onFreeCanvasHighlightSizeChange,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_highlight_opacity",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpHighlighter",
            title = hlOpacityTitle,
            subtitle = "${freeCanvasState.highlightOpacityPercent}%",
            keywords = "free canvas highlight highlighter opacity",
          ) {
            HighlightOpacitySection(
              opacityPercent = freeCanvasState.highlightOpacityPercent,
              selectedColor = freeCanvasState.selectedHighlightColor,
              onOpacityChange = callbacks.onFreeCanvasHighlightOpacityChange,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_highlight_palette",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpHighlighter",
            title = hlPalTitle,
            subtitle = hlPalSub,
            keywords = "free canvas highlight highlighter palette colors",
          ) {
            HighlightPaletteSection(
              paletteColors = freeCanvasState.highlightPaletteColors,
              selectedColor = freeCanvasState.selectedHighlightColor,
              onClickSlot = { slot ->
                callbacks.onOpenPalettePicker(
                  MenuPaletteEditRequest(
                    PaletteEditTarget.Highlight(slot),
                    MenuSettingsScope.FREE_CANVAS,
                  )
                )
              },
              onLongPressSlot = callbacks.onSelectFreeCanvasHighlightSlot,
            )
          }
        )
      }

      // Free Canvas Text Settings
      add(
        MainMenuSettingSearchItem(
          id = "fc_text_size",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpText",
          title = textSizeTitle,
          subtitle = fcTextSizeSub,
          keywords = "text size font size px free canvas",
        ) {
          TextSizeSettingsSection(
            fontSizeWorld = freeCanvasState.textFontSizeWorld,
            onFontSizeChange = callbacks.onFreeCanvasTextSizeChange,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_text_palette",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpText",
          title = textPalTitle,
          subtitle = textPalSub,
          keywords = "text palette color auto swatch free canvas",
        ) {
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
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_checkbox_checked_line_style",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpText",
          title = "Checkbox Checked Line Style",
          subtitle =
            when (freeCanvasState.checkboxCheckedLineStyle) {
              CheckboxCheckedLineStyle.SQUIGGLY -> "Squiggly"
              CheckboxCheckedLineStyle.STRAIGHT -> "Straight"
              CheckboxCheckedLineStyle.DASHED -> "Dashed"
            },
          keywords = "checkbox checked line style squiggly straight dashed strikethrough text",
        ) {
          CheckboxCheckedLineStyleSection(
            selectedStyle = freeCanvasState.checkboxCheckedLineStyle,
            onSelectStyle = callbacks.onSelectCheckboxCheckedLineStyle,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_text_font",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpText",
          title = textFontTitle,
          subtitle = "Import Font • Font Family",
          keywords = "default font import font typeface family ttf otf",
        ) {
          TextDefaultFontSection(
            selectedFont = freeCanvasState.defaultTextFont,
            selectedCustomFontId = freeCanvasState.defaultCustomFontId,
            importedFonts = freeCanvasState.importedFonts,
            onSelectFont = callbacks.onSelectFreeCanvasFont,
            onImportFontClick = callbacks.onImportFontClick,
            onRequestDeleteFont = callbacks.onRequestDeleteFont,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_handwriting_models",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpText",
          title = handwritingModelsTitle,
          subtitle = handwritingModelsSub,
          keywords = "handwriting detection models list english persian download delete ml kit digital ink",
        ) {
          val downloaded by com.sc.freecanvas.HandwritingModelStatusStore.downloaded.collectAsState()
          com.sc.freecanvas.HandwritingDetectionModelsSection(
            downloadedLanguages = downloaded,
            onDownloadModel = callbacks.onRequestDownloadHandwritingModel,
            onDeleteModel = callbacks.onRequestDeleteHandwritingModel,
          )
        }
      )

      if (!synced) {
        add(
          MainMenuSettingSearchItem(
            id = "fc_eraser_size",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpEraser",
            title = eraserSizeTitle,
            subtitle = fcEraserSizeSub,
            keywords = "free canvas eraser size thickness",
          ) {
            EraserSizeSection(
              thicknessPx = freeCanvasState.eraserThicknessPx,
              onThicknessChange = callbacks.onFreeCanvasEraserSizeChange,
            )
          }
        )
        add(
          MainMenuSettingSearchItem(
            id = "fc_stroke_eraser",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpEraser",
            title = strokeEraserTitle,
            subtitle = strokeEraserSub,
            keywords = "free canvas stroke eraser",
          ) {
            StrokeEraserSection(
              enabled = freeCanvasState.strokeEraserEnabled,
              onToggle = callbacks.onToggleFreeCanvasStrokeEraser,
            )
          }
        )
      }

      // Free Canvas Saves Settings
      add(
        MainMenuSettingSearchItem(
          id = "fc_auto_save",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpSaves",
          title = autoSaveTitle,
          subtitle = autoSaveSub,
          keywords = "auto save manual saves only timer 30 seconds",
        ) {
          AutoSaveSection(
            autoSaveEnabled = freeCanvasState.autoSaveEnabled,
            onToggleAutoSave = callbacks.onToggleAutoSave,
            manualSavesOnlyEnabled = freeCanvasState.autoSaveManualSavesOnly,
            onToggleManualSavesOnly = callbacks.onToggleAutoSaveManualOnly,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_save_viewpoint",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpSaves",
          title = saveViewTitle,
          subtitle = saveViewSub,
          keywords = "save viewpoint location pan zoom restore position",
        ) {
          SettingsToggleCard(
            title = saveViewTitle,
            subtitle = saveViewSub,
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
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_preserve_bg",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpSaves",
          title = preserveBgTitle,
          subtitle = preserveBgSub,
          keywords = "preserve canvas background save slot",
        ) {
          PreserveCanvasBackgroundSection(
            enabled = freeCanvasState.preserveCanvasBackground,
            interactive = true,
            onToggle = callbacks.onTogglePreserveCanvasBg,
          )
        }
      )
      add(
        MainMenuSettingSearchItem(
          id = "fc_export_location",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpSaves",
          title = exportLocTitle,
          subtitle = freeCanvasState.exportLocationDisplay,
          keywords = "save export location folder directory browse downloads",
        ) {
          SaveExportLocationSection(
            exportLocationDisplay = freeCanvasState.exportLocationDisplay,
            hasCustomLocation = freeCanvasState.exportTreeUri != null,
            onBrowse = callbacks.onBrowseExportLocation,
            onResetToDefault = callbacks.onResetExportLocation,
          )
        }
      )

      // Free Canvas Tools
      add(
        MainMenuSettingSearchItem(
          id = "fc_gestures",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpTools",
          title = gesturesTitle,
          subtitle = freeCanvasGesturesSub,
          keywords = "free canvas gestures 3 4 finger multi touch",
        ) {
          GesturesSection(
            activeGestureCount =
              freeCanvasState.gestureBindings.values.count { it != GestureAction.NONE },
            subtitle = freeCanvasGesturesSub,
            onOpenConfigurator = callbacks.onOpenFreeCanvasGestures,
          )
        }
      )
      if (!synced) {
        add(
          MainMenuSettingSearchItem(
            id = "fc_shape_correction",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpTools",
            title = shapeCorrectionTitle,
            subtitle = "$shapeCorrectionSub • $align8Title",
            keywords = "free canvas shape auto correction align 8 axis",
          ) {
            ShapeAutoCorrectionSection(
              enabled = freeCanvasState.shapeAutoCorrectionEnabled,
              onToggle = callbacks.onToggleFreeCanvasShapeAutoCorrection,
              alignToEightAxisEnabled = freeCanvasState.alignToEightAxisEnabled,
              onToggleAlignToEightAxis = callbacks.onToggleFreeCanvasAlignToEightAxis,
            )
          }
        )
      }
      if (!synced) {
        add(
          MainMenuSettingSearchItem(
            id = "fc_math_functions_detection",
            breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpTools",
            title = mathDetectionTitle,
            subtitle = mathDetectionSub,
            keywords = "mathematical functions detection math solver sqrt sin cos tan fraction radical equation x",
          ) {
            com.sc.freecanvas.MathematicalFunctionsDetectionSection(
              enabled = freeCanvasState.mathFunctionsDetectionEnabled,
              cardTag = "math_functions_detection_card",
              switchTag = "math_functions_detection_switch",
              onToggle = callbacks.onToggleMathFunctionsDetection,
            )
          }
        )
      }
      add(
        MainMenuSettingSearchItem(
          id = "fc_relative_scaling",
          breadcrumb = "$freeCanvasBreadcrumbPrefix > $grpTools",
          title = relScalingTitle,
          subtitle = relScalingSub,
          keywords = "relative size scaling zoom visual width",
        ) {
          RelativeSizeScalingSection(
            enabled = freeCanvasState.relativeSizeScaling,
            cardTag = "relative_size_scaling_card",
            switchTag = "relative_size_scaling_switch",
            onToggle = callbacks.onToggleRelativeSizeScaling,
          )
        }
      )

      // Sync Settings toggle itself
      add(
        MainMenuSettingSearchItem(
          id = "sync_settings",
          breadcrumb = settingsRootLabel,
          title = syncTitle,
          subtitle = syncSub,
          keywords = "sync settings merge share overlay free canvas general",
        ) {
          SettingsToggleCard(
            title = syncTitle,
            subtitle = syncSub,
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
        }
      )
    }
    }

  val searchBlobs =
    remember(allItems) {
      allItems.map { item ->
        "${item.title}\n${item.subtitle}\n${item.breadcrumb}\n${item.keywords}".lowercase()
      }
    }

  return remember(trimmedQuery, allItems, searchBlobs) {
    buildList {
      val seenIds = HashSet<String>(allItems.size)
      for (i in allItems.indices) {
        if (searchBlobs[i].contains(trimmedQuery)) {
          val item = allItems[i]
          if (seenIds.add(item.id)) {
            add(item)
          }
        }
      }
    }
  }
}

@Composable
internal fun MainMenuSearchResultCard(
  item: MainMenuSettingSearchItem,
  query: String,
) {
  val isDark = isSystemInDarkTheme()
  val breadcrumbColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)

  val highlightedBreadcrumb =
    remember(item.breadcrumb, query) { buildHighlightedSearchText(item.breadcrumb, query) }
  val highlightedTitle =
    remember(item.title, query) { buildHighlightedSearchText(item.title, query) }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    modifier = Modifier.fillMaxWidth().testTag("search_result_card_${item.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = highlightedBreadcrumb,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = breadcrumbColor,
          modifier = Modifier.testTag("search_result_breadcrumb_${item.id}"),
        )
        Text(
          text = highlightedTitle,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("search_result_title_${item.id}"),
        )
      }
      HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
      )
      item.content()
    }
  }
}
