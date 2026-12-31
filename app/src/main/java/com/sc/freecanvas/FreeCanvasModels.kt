package com.sc.freecanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntSize
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackEvent
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.ShapeCorrectionSparkle
import com.sc.drawing.SwatchColor

const val FREE_CANVAS_WORLD_WIDTH = 8000f
const val FREE_CANVAS_WORLD_HEIGHT = 8000f
const val LEGACY_CANVAS_HALF_SPAN = 4000f
const val PAGED_CANVAS_SEPARATED_GAP = 48f
const val INFINITE_CANVAS_MAX_EXPORT_PX = 8000
const val FREE_CANVAS_BASE_WORLD_SCALE = 1.5f
const val FREE_CANVAS_MIN_ZOOM = 0.125f
const val FREE_CANVAS_MAX_ZOOM = 40.0f
const val FREE_CANVAS_DEFAULT_ZOOM = 1.0f
const val DEFAULT_EXPORT_LOCATION_DISPLAY = "Downloads/ScreenCanvas"

enum class FreeCanvasType(val wireName: String) {
  INFINITE("infinite"),
  PAGED("paged");

  companion object {
    fun fromWire(raw: String?): FreeCanvasType =
      if (raw.equals("paged", ignoreCase = true)) PAGED else INFINITE
  }
}

enum class FreeCanvasPagePreset(
  val label: String,
  val baseWidth: Float,
  val baseHeight: Float,
) {
  A3("A3", 1684f, 2384f),
  A4("A4", 1190f, 1684f),
  A5("A5", 842f, 1190f);

  fun resolvedSize(rotated: Boolean): Pair<Float, Float> =
    if (rotated) baseHeight to baseWidth else baseWidth to baseHeight

  companion object {
    fun fromName(raw: String?): FreeCanvasPagePreset =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: A4
  }
}

data class FreeCanvasPagedLayout(
  val preset: FreeCanvasPagePreset = FreeCanvasPagePreset.A4,
  val rotated: Boolean = false,
  val pageCount: Int = 1,
  val userAppendedPages: Set<Int> = emptySet(),
) {
  val safePageCount: Int
    get() = pageCount.coerceAtLeast(1)

  val pageWidth: Float
    get() = preset.resolvedSize(rotated).first

  val pageHeight: Float
    get() = preset.resolvedSize(rotated).second

  val canonicalTotalHeight: Float
    get() = pageHeight * safePageCount

  fun pageGap(seamless: Boolean): Float = if (seamless) 0f else PAGED_CANVAS_SEPARATED_GAP

  fun visualTotalHeight(seamless: Boolean): Float {
    val gap = pageGap(seamless)
    return pageHeight * safePageCount + gap * (safePageCount - 1)
  }

  fun pageTopDoc(pageIndex: Int): Float =
    pageIndex.coerceIn(0, safePageCount - 1) * pageHeight

  fun pageBottomDoc(pageIndex: Int): Float = pageTopDoc(pageIndex) + pageHeight

  fun pageTopVisual(pageIndex: Int, seamless: Boolean): Float {
    val idx = pageIndex.coerceIn(0, safePageCount - 1)
    return idx * (pageHeight + pageGap(seamless))
  }

  fun pageBottomVisual(pageIndex: Int, seamless: Boolean): Float =
    pageTopVisual(pageIndex, seamless) + pageHeight

  fun pageIndexAtVisualY(visualY: Float, seamless: Boolean): Int {
    val stride = pageHeight + pageGap(seamless)
    if (stride <= 0f) return 0
    return kotlin.math.floor(visualY / stride).toInt().coerceIn(0, safePageCount - 1)
  }

  fun pageIndexAtDocY(docY: Float): Int {
    if (pageHeight <= 0f) return 0
    return kotlin.math.floor(docY / pageHeight).toInt().coerceIn(0, safePageCount - 1)
  }

  fun isVisualYOnPage(visualY: Float, pageIndex: Int, seamless: Boolean): Boolean {
    val top = pageTopVisual(pageIndex, seamless)
    return visualY in top..(top + pageHeight)
  }

  fun visualYToPageLocalY(visualY: Float, pageIndex: Int, seamless: Boolean): Float {
    val idx = pageIndex.coerceIn(0, safePageCount - 1)
    return (visualY - pageTopVisual(idx, seamless)).coerceIn(0f, pageHeight)
  }

  fun pageLocalYToDocY(pageIndex: Int, localY: Float): Float {
    val idx = pageIndex.coerceIn(0, safePageCount - 1)
    return pageTopDoc(idx) + localY.coerceIn(0f, pageHeight)
  }

  fun docYToPageIndexAndLocalY(docY: Float): Pair<Int, Float> {
    val idx = pageIndexAtDocY(docY)
    val localY = (docY - pageTopDoc(idx)).coerceIn(0f, pageHeight)
    return idx to localY
  }

  fun visualYToDocY(visualY: Float, pageIndex: Int, seamless: Boolean): Float {
    val idx = pageIndex.coerceIn(0, safePageCount - 1)
    val localY = visualYToPageLocalY(visualY, idx, seamless)
    return pageLocalYToDocY(idx, localY)
  }

  fun docYToVisualY(docY: Float, seamless: Boolean): Float {
    val (idx, localY) = docYToPageIndexAndLocalY(docY)
    return pageTopVisual(idx, seamless) + localY
  }

  fun toPdfDocumentEquivalent(seamless: Boolean): FreeCanvasPdfDocument {
    val gap = pageGap(seamless)
    val pages =
      (0 until safePageCount).map { idx ->
        FreeCanvasPdfPage(
          pageIndex = idx,
          width = pageWidth,
          height = pageHeight,
          left = 0f,
          top = idx * (pageHeight + gap),
        )
      }
    return FreeCanvasPdfDocument(
      pdfFileId = "__paged_canvas__",
      pages = pages,
      pageGap = gap,
      totalWidth = pageWidth,
      totalHeight = visualTotalHeight(seamless),
    )
  }

  fun toJson(): org.json.JSONObject =
    org.json.JSONObject().apply {
      put("preset", preset.name)
      put("rotated", rotated)
      put("pageCount", safePageCount)
      put("pageWidth", pageWidth.toDouble())
      put("pageHeight", pageHeight.toDouble())
      val cleanAppended =
        userAppendedPages.filter { it in 0 until safePageCount }.sorted()
      if (cleanAppended.isNotEmpty()) {
        val arr = org.json.JSONArray()
        cleanAppended.forEach { arr.put(it) }
        put("userAppendedPages", arr)
      }
    }

  companion object {
    fun parseFromSchemaMetadataJson(raw: String?): FreeCanvasPagedLayout? {
      if (raw.isNullOrBlank()) return null
      return runCatching {
        val obj = org.json.JSONObject(raw)
        val layoutMode = obj.optString("layoutMode", "")
        val canvasType = obj.optString("canvasType", "")
        val pagedObj = obj.optJSONObject("pagedLayout")
        val isPaged =
          pagedObj != null ||
            canvasType.equals("paged", ignoreCase = true) ||
            layoutMode.equals("paged_canvas", ignoreCase = true)
        if (!isPaged) return@runCatching null
        val preset = FreeCanvasPagePreset.fromName(pagedObj?.optString("preset"))
        val rotated = pagedObj?.optBoolean("rotated", false) ?: false
        val pageCount = (pagedObj?.optInt("pageCount", 1) ?: 1).coerceAtLeast(1)
        val appendedArr = pagedObj?.optJSONArray("userAppendedPages")
        val userAppendedPages =
          if (appendedArr != null) {
            buildSet {
              for (i in 0 until appendedArr.length()) {
                val idx = appendedArr.optInt(i, -1)
                if (idx in 0 until pageCount) add(idx)
              }
            }
          } else {
            emptySet()
          }
        FreeCanvasPagedLayout(
          preset = preset,
          rotated = rotated,
          pageCount = pageCount,
          userAppendedPages = userAppendedPages,
        )
      }.getOrNull()
    }
  }
}

internal fun buildCanvasSchemaMetadataJson(
  canvasType: FreeCanvasType,
  pagedLayout: FreeCanvasPagedLayout? = null,
  existingJson: String? = null,
  migratedInfiniteOrigin: Boolean = (canvasType == FreeCanvasType.INFINITE),
): String {
  val obj =
    existingJson?.let { raw -> runCatching { org.json.JSONObject(raw) }.getOrNull() }
      ?: org.json.JSONObject()
  obj.put("canvasType", canvasType.wireName)
  when (canvasType) {
    FreeCanvasType.INFINITE -> {
      obj.put("layoutMode", "infinite_canvas")
      obj.put("migratedInfiniteOrigin", migratedInfiniteOrigin)
      obj.remove("pagedLayout")
      obj.remove("pages")
    }
    FreeCanvasType.PAGED -> {
      val layout = pagedLayout ?: FreeCanvasPagedLayout()
      obj.put("layoutMode", "paged_canvas")
      obj.put("pagedLayout", layout.toJson())
      val pagesArr = org.json.JSONArray()
      for (i in 0 until layout.safePageCount) {
        pagesArr.put(
          org.json.JSONObject().apply {
            put("pageIndex", i)
            put("width", layout.pageWidth.toDouble())
            put("height", layout.pageHeight.toDouble())
            put("left", 0.0)
            put("top", (i * layout.pageHeight).toDouble())
          }
        )
      }
      obj.put("pages", pagesArr)
    }
  }
  return obj.toString()
}

enum class FreeCanvasPageDecoration {
  BLANK,
  CLOSE_LINES,
  NORMAL_LINES,
  FAR_LINES,
  SMALL_GRID,
  BIG_GRID,
  DOTTED,
  DENSELY_DOTTED,
  LARGE_DOTTED,
  DENSELY_LARGE_DOTTED;

  val isDotGrid: Boolean
    get() =
      this == DOTTED ||
        this == DENSELY_DOTTED ||
        this == LARGE_DOTTED ||
        this == DENSELY_LARGE_DOTTED
}

enum class FreeCanvasPageDecorationType {
  SOLID,
  DASHED,
  DOTTED,
}

enum class CheckboxCheckedLineStyle {
  SQUIGGLY,
  STRAIGHT,
  DASHED,
}

data class FreeCanvasHistorySnapshot(
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem> = emptyList(),
  val imageItems: List<FreeCanvasImageItem> = emptyList(),
)

data class FreeCanvasDeletingText(
  val animId: Long,
  val item: FreeCanvasTextItem,
  val targetWorldPos: Offset? = null,
)

data class FreeCanvasBookmark(
  val id: Long,
  val pageNumber: Int = 1,
  val name: String,
  val isCoordinate: Boolean = false,
  val coordX: Int = 0,
  val coordY: Int = 0,
) {
  fun formatCoordTag(): String = "($coordX,$coordY)"
}

data class FreeCanvasSaveSlot(
  val id: Long,
  val name: String,
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem> = emptyList(),
  val imageItems: List<FreeCanvasImageItem> = emptyList(),
  val lightBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultLightColor,
  val darkBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultDarkColor,
  val activeBackgroundOverride: Color? = null,
  val pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BIG_GRID,
  val pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  val hasSavedBackground: Boolean = true,
  val hasSavedViewport: Boolean = false,
  val viewportPanX: Float = 0f,
  val viewportPanY: Float = 0f,
  val viewportZoom: Float = FREE_CANVAS_DEFAULT_ZOOM,
  val updatedAtMs: Long = 0L,
  val schemaMetadataJson: String? = null,
  val bookmarks: List<FreeCanvasBookmark> = emptyList(),
) {
  fun resolvedBackgroundColor(isDarkTheme: Boolean): Color =
    activeBackgroundOverride ?: if (isDarkTheme) darkBackgroundColor else lightBackgroundColor

  val isPdfDocument: Boolean
    get() {
      val raw = schemaMetadataJson ?: return false
      return runCatching {
        val obj = org.json.JSONObject(raw)
        val hasPdfLayout = obj.has("pdfLayout") && !obj.isNull("pdfLayout")
        val layoutMode = obj.optString("layoutMode", "")
        hasPdfLayout || layoutMode.contains("pdf", ignoreCase = true)
      }.getOrDefault(false)
    }

  val pdfFileId: String?
    get() = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(schemaMetadataJson)?.pdfFileId

  val pagedLayout: FreeCanvasPagedLayout?
    get() =
      if (isPdfDocument) null
      else FreeCanvasPagedLayout.parseFromSchemaMetadataJson(schemaMetadataJson)

  val canvasType: FreeCanvasType
    get() = if (pagedLayout != null) FreeCanvasType.PAGED else FreeCanvasType.INFINITE

  val isPagedCanvas: Boolean
    get() = !isPdfDocument && pagedLayout != null

  val isInfiniteCanvas: Boolean
    get() = !isPdfDocument && pagedLayout == null
}

object FreeCanvasBackgroundPresets {
  val defaultLightColor: Color = Color(0xFFFBF8FF)
  val defaultDarkColor: Color = Color(0xFF000000)

  fun isLightColor(color: Color): Boolean = color.luminance() >= 0.5f

  val presets: List<SwatchColor> =
    listOf(
      SwatchColor("Almost White", defaultLightColor),
      SwatchColor("Light Blue", Color(0xFFE9F2FF)),
      SwatchColor("Light Green", Color(0xFFE9F7EE)),
      SwatchColor("Light Purple", Color(0xFFF2ECFF)),
      SwatchColor("Cream", Color(0xFFFAF3DF)),
      SwatchColor("Gray", Color(0xFF7E848E)),
      SwatchColor("Dark Gray", Color(0xFF282B30)),
      SwatchColor("Black", defaultDarkColor),
    )
}

object FreeCanvasGestureDefaults {
  val supportedFingerGroups: List<GestureFingerGroup> =
    listOf(GestureFingerGroup.THREE_FINGERS, GestureFingerGroup.FOUR_FINGERS)

  val supportedActions: List<GestureAction> = GestureAction.entries

  val defaultBindings: Map<GestureTrigger, GestureAction> =
    GestureTrigger.entries
      .filter { it.group != GestureFingerGroup.TWO_FINGERS }
      .associateWith { trigger ->
        when (trigger) {
          GestureTrigger.THREE_FINGER_SWIPE_UP -> GestureAction.SELECT_BRUSH
          GestureTrigger.THREE_FINGER_SWIPE_DOWN -> GestureAction.SELECT_ERASER
          GestureTrigger.THREE_FINGER_SWIPE_LEFT -> GestureAction.UNDO
          GestureTrigger.THREE_FINGER_SWIPE_RIGHT -> GestureAction.REDO
          GestureTrigger.THREE_FINGER_TAP -> GestureAction.SELECT_HIGHLIGHTER
          GestureTrigger.THREE_FINGER_HOLD -> GestureAction.TOGGLE_TOUCH_MODE
          GestureTrigger.FOUR_FINGER_TAP -> GestureAction.OPEN_GESTURE_SETTINGS
          else -> GestureAction.NONE
        }
      }

  fun sanitizeBindings(
    raw: Map<GestureTrigger, GestureAction>,
  ): Map<GestureTrigger, GestureAction> =
    defaultBindings.keys.associateWith { trigger ->
      raw[trigger] ?: GestureAction.NONE
    }
}

data class PendingFreeCanvasViewportRestore(
  val panX: Float,
  val panY: Float,
  val zoom: Float,
)

data class FreeCanvasUiState(
  val lightBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultLightColor,
  val darkBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultDarkColor,
  val isDarkTheme: Boolean = false,
  val activeBackgroundOverride: Color? = null,
  val pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BIG_GRID,
  val pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  val strokes: List<DrawingStroke> = emptyList(),
  val textItems: List<FreeCanvasTextItem> = emptyList(),
  val imageItems: List<FreeCanvasImageItem> = emptyList(),
  val selectedTextId: Long? = null,
  val selectedImageId: Long? = null,
  val editingTextId: Long? = null,
  val textFocusRequestToken: Long = 0L,
  val isDraggingText: Boolean = false,
  val isTextOverTrash: Boolean = false,
  val isDraggingImage: Boolean = false,
  val isImageOverTrash: Boolean = false,
  val deletingText: FreeCanvasDeletingText? = null,
  val textFontSizeWorld: Float = FreeCanvasTextPalette.DEFAULT_FONT_SIZE_WORLD,
  val selectedTextColorIndex: Int = 0,
  val newTextCheckboxEveryLine: Boolean = false,
  val checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  val textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  val defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  val defaultCustomFontId: String? = null,
  val importedFonts: List<ImportedFontFamily> = emptyList(),
  val undoHistory: List<FreeCanvasHistorySnapshot> = emptyList(),
  val redoHistory: List<FreeCanvasHistorySnapshot> = emptyList(),
  val activeStroke: DrawingStroke? = null,
  val saveSlots: List<FreeCanvasSaveSlot> = emptyList(),
  val activeSaveSlotId: Long? = null,
  val hasUnsavedChanges: Boolean = false,
  val autoSaveEnabled: Boolean = true,
  val autoSaveManualSavesOnly: Boolean = false,
  val isActiveSlotAutoSaveEligible: Boolean = false,
  val saveViewpointLocationEnabled: Boolean = true,
  val canvasType: FreeCanvasType = FreeCanvasType.INFINITE,
  val pagedLayout: FreeCanvasPagedLayout? = null,
  val pagePreset: FreeCanvasPagePreset = FreeCanvasPagePreset.A4,
  val pageRotated: Boolean = false,
  val seamlessPages: Boolean = false,
  val autoAddPagesEnabled: Boolean = true,
  val autoRemoveEmptyPagesEnabled: Boolean = true,
  val viewpointChangeMarkerEnabled: Boolean = false,
  val lastAutoAddedPageIndex: Int? = null,
  val lastAutoAddedPageToken: Long = 0L,
  val lastTrimFadeLeading: Boolean = false,
  val lastTrimFadeTrailing: Boolean = false,
  val lastTrimFadeToken: Long = 0L,
  val activePdfDocument: FreeCanvasPdfDocument? = null,
  val isPdfViewMode: Boolean = false,
  val pdfViewOpenedFromInAppSave: Boolean = false,
  val pdfViewDisplayName: String? = null,
  val pdfViewStoragePath: String? = null,
  val pdfViewBookmarks: List<FreeCanvasBookmark> = emptyList(),
  val temporaryBookmarks: List<FreeCanvasBookmark> = emptyList(),
  val temporarySaveName: String? = null,
  val exportTreeUri: String? = null,
  val exportLocationDisplay: String = DEFAULT_EXPORT_LOCATION_DISPLAY,
  val preserveCanvasBackground: Boolean = true,
  val selectedTool: DrawingTool = DrawingTool.BRUSH,
  val previousToolBeforeTouch: DrawingTool = DrawingTool.BRUSH,
  val isTouchMode: Boolean = false,
  val selectedColor: Color = CanvasPalette.defaultColor,
  val paletteColors: List<Color> = CanvasPalette.defaultColors,
  val selectedHighlightColor: Color = CanvasHighlightPalette.defaultColor,
  val highlightPaletteColors: List<Color> = CanvasHighlightPalette.defaultColors,
  val brushThicknessPx: Float = 15f,
  val savedBrushThicknessPx: Float = 15f,
  val highlightThicknessPx: Float = 50f,
  val savedHighlightThicknessPx: Float = 50f,
  val highlightOpacityPercent: Int = 50,
  val eraserThicknessPx: Float = 50f,
  val mathFunctionsDetectionEnabled: Boolean = false,
  val relativeSizeScaling: Boolean = true,
  val overlayDirection: OverlayDirection = OverlayDirection.VERTICAL,
  val horizontalLeftToRight: Boolean = false,
  val overlaySize: OverlaySize = OverlaySize.MEDIUM,
  val overlayTransparency: OverlayTransparency = OverlayTransparency.SEMI_TRANSPARENT,
  val doubleClickToCollapseEnabled: Boolean = true,
  val autoCollapseOverlayEnabled: Boolean = false,
  val strokeEraserEnabled: Boolean = true,
  val shapeAutoCorrectionEnabled: Boolean = true,
  val alignToEightAxisEnabled: Boolean = true,
  val gestureBindings: Map<GestureTrigger, GestureAction> = FreeCanvasGestureDefaults.defaultBindings,
  val panOffset: Offset = Offset.Zero,
  val zoom: Float = FREE_CANVAS_DEFAULT_ZOOM,
  val viewportSize: IntSize = IntSize.Zero,
  val viewportCentered: Boolean = false,
  val pendingRestoreViewport: PendingFreeCanvasViewportRestore? = null,
  val pendingAnimatedPanTarget: Offset? = null,
  val pendingAnimatedZoomTarget: Float? = null,
  val pendingAnimatedPanToken: Long = 0L,
  val panZoomRevision: Long = 0L,
  val shapeCorrectionSparkle: ShapeCorrectionSparkle? = null,
  val eraserCursorCanvasPosition: Offset? = null,
  val gestureFeedback: GestureFeedbackEvent? = null,
  val gestureHudMessage: String? = null,
  val gestureHudTimestamp: Long = 0L,
  val isExternalImportLoading: Boolean = false,
  val pendingDcfFontImport: PendingDcfFontImport? = null,
) {
  val canvasBackgroundColor: Color
    get() =
      activeBackgroundOverride
        ?: if (isDarkTheme) darkBackgroundColor else lightBackgroundColor

  val highlightOpacityAlpha: Float
    get() = highlightOpacityPercent.coerceIn(10, 100) / 100f

  val currentThicknessPx: Float
    get() =
      when (selectedTool) {
        DrawingTool.BRUSH -> brushThicknessPx
        DrawingTool.HIGHLIGHTER -> highlightThicknessPx
        DrawingTool.ERASER -> eraserThicknessPx
      }

  val relativeBrushScaling: Boolean
    get() = relativeSizeScaling

  val relativeHighlightScaling: Boolean
    get() = relativeSizeScaling

  val relativeEraserScaling: Boolean
    get() = relativeSizeScaling

  val isViewingPdf: Boolean
    get() = activePdfDocument != null

  val isPagedCanvas: Boolean
    get() = !isViewingPdf && canvasType == FreeCanvasType.PAGED && pagedLayout != null

  val isInfiniteCanvas: Boolean
    get() = !isViewingPdf && !isPagedCanvas

  val effectivePagedLayout: FreeCanvasPagedLayout?
    get() = if (isPagedCanvas) pagedLayout else null

  val effectivePageGap: Float
    get() = effectivePagedLayout?.pageGap(seamlessPages) ?: 0f

  val worldBaseScale: Float
    get() = if (isViewingPdf || isPagedCanvas) 1f else FREE_CANVAS_BASE_WORLD_SCALE

  val renderScale: Float
    get() {
      val safeZoom = if (zoom.isFinite()) zoom.coerceIn(minZoom, maxZoom) else 1f
      return safeZoom * worldBaseScale
    }

  val worldWidth: Float
    get() =
      activePdfDocument?.totalWidth
        ?: effectivePagedLayout?.pageWidth
        ?: FREE_CANVAS_WORLD_WIDTH

  val worldHeight: Float
    get() =
      activePdfDocument?.totalHeight
        ?: effectivePagedLayout?.visualTotalHeight(seamlessPages)
        ?: FREE_CANVAS_WORLD_HEIGHT

  val minZoom: Float
    get() {
      val targetW =
        activePdfDocument?.totalWidth
          ?: effectivePagedLayout?.pageWidth
      if (targetW == null) return FREE_CANVAS_MIN_ZOOM
      if (viewportSize.width <= 0) return 0.03f
      val fitZoom =
        ((viewportSize.width.toFloat() * 0.94f) / targetW.coerceAtLeast(1f))
          .coerceAtLeast(0.03f)
      return minOf(FREE_CANVAS_MIN_ZOOM, fitZoom * 0.5f).coerceAtLeast(0.02f)
    }

  val maxZoom: Float
    get() {
      val targetW =
        activePdfDocument?.totalWidth
          ?: effectivePagedLayout?.pageWidth
      if (targetW == null) return FREE_CANVAS_MAX_ZOOM
      if (viewportSize.width <= 0) return FREE_CANVAS_MAX_ZOOM
      val fitZoom =
        ((viewportSize.width.toFloat() * 0.94f) / targetW.coerceAtLeast(1f))
          .coerceAtLeast(0.03f)
      return maxOf(FREE_CANVAS_MAX_ZOOM, fitZoom * 20f)
    }

  fun isRelativeScalingEnabled(tool: DrawingTool): Boolean = relativeSizeScaling

  fun effectiveToolWorldThicknessPx(tool: DrawingTool = selectedTool): Float {
    val base =
      when (tool) {
        DrawingTool.BRUSH -> brushThicknessPx
        DrawingTool.HIGHLIGHTER -> highlightThicknessPx
        DrawingTool.ERASER -> eraserThicknessPx
      }
    if (!isRelativeScalingEnabled(tool)) return base
    return (base / renderScale).coerceAtLeast(0.35f)
  }

  val eraserCursorViewportPosition: Offset?
    get() =
      eraserCursorCanvasPosition?.let { pt ->
        Offset(pt.x * renderScale + panOffset.x, pt.y * renderScale + panOffset.y)
      }

  val canUndo: Boolean
    get() = undoHistory.isNotEmpty()

  val canRedo: Boolean
    get() = redoHistory.isNotEmpty()

  val hasAnyDrawing: Boolean
    get() =
      strokes.isNotEmpty() ||
        activeStroke != null ||
        imageItems.isNotEmpty() ||
        textItems.any { it.text.isNotEmpty() || it.id == selectedTextId || it.id == editingTextId }

  fun viewToCanvas(viewPoint: Offset): Offset {
    val w = worldWidth
    val h = worldHeight
    if (!viewPoint.x.isFinite() || !viewPoint.y.isFinite()) {
      return if (isInfiniteCanvas) Offset.Zero else Offset(w * 0.5f, h * 0.5f)
    }
    val safeScale = renderScale
    val safePanX = if (panOffset.x.isFinite()) panOffset.x else 0f
    val safePanY = if (panOffset.y.isFinite()) panOffset.y else 0f
    val rawX = (viewPoint.x - safePanX) / safeScale
    val rawY = (viewPoint.y - safePanY) / safeScale
    if (isInfiniteCanvas) {
      return Offset(x = rawX, y = rawY)
    }
    val paged = effectivePagedLayout
    if (paged != null) {
      val clampedX = rawX.coerceIn(0f, paged.pageWidth)
      val clampedVisY = rawY.coerceIn(0f, paged.visualTotalHeight(seamlessPages))
      val pageIdx = paged.pageIndexAtVisualY(clampedVisY, seamlessPages)
      return Offset(
        x = clampedX,
        y = paged.visualYToDocY(clampedVisY, pageIdx, seamlessPages),
      )
    }
    if (isViewingPdf) {
      if (viewportSize.width > 0 && viewportSize.height > 0) {
        val visMinX = minOf(0f, (-safePanX) / safeScale)
        val visMaxX = maxOf(w, (viewportSize.width.toFloat() - safePanX) / safeScale)
        val visMinY = minOf(0f, (-safePanY) / safeScale)
        val visMaxY = maxOf(h, (viewportSize.height.toFloat() - safePanY) / safeScale)
        return Offset(
          x = rawX.coerceIn(visMinX, visMaxX),
          y = rawY.coerceIn(visMinY, visMaxY),
        )
      }
      return Offset(x = rawX, y = rawY)
    }
    return Offset(
      x = rawX.coerceIn(0f, w),
      y = rawY.coerceIn(0f, h),
    )
  }

  fun viewToVisualWorld(viewPoint: Offset): Offset {
    if (!viewPoint.x.isFinite() || !viewPoint.y.isFinite()) return Offset.Zero
    val safeScale = renderScale
    val safePanX = if (panOffset.x.isFinite()) panOffset.x else 0f
    val safePanY = if (panOffset.y.isFinite()) panOffset.y else 0f
    return Offset((viewPoint.x - safePanX) / safeScale, (viewPoint.y - safePanY) / safeScale)
  }
}

internal fun adaptStrokeColorForThemeChange(
  color: Color,
  fromDark: Boolean,
  toDark: Boolean,
): Color {
  if (fromDark == toDark) return color
  val r = color.red.coerceIn(0f, 1f)
  val g = color.green.coerceIn(0f, 1f)
  val b = color.blue.coerceIn(0f, 1f)
  val alpha = color.alpha
  val max = maxOf(r, g, b)
  val min = minOf(r, g, b)
  val delta = max - min
  val l = (max + min) * 0.5f
  val s =
    if (delta < 1e-5f) 0f
    else delta / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(1e-5f)
  val h =
    when {
      delta < 1e-5f -> 0f
      max == r -> 60f * (((g - b) / delta) % 6f)
      max == g -> 60f * (((b - r) / delta) + 2f)
      else -> 60f * (((r - g) / delta) + 4f)
    }.let { raw -> if (raw < 0f) raw + 360f else raw }
  val lum = color.luminance()

  val targetL: Float? =
    when {
      l >= 0.66f -> (1f - l).coerceIn(0f, 0.34f)
      lum >= 0.62f -> (0.86f - lum * 0.56f).coerceIn(0.22f, 0.35f)
      l <= 0.34f -> (1f - l).coerceIn(0.66f, 1f)
      lum <= 0.10f && l < 0.50f -> (1f - l).coerceIn(0.66f, 0.90f)
      else -> null
    }

  if (targetL == null) return color
  return hslToComposeColor(h = h, s = s, l = targetL, alpha = alpha)
}

private fun hslToComposeColor(h: Float, s: Float, l: Float, alpha: Float): Color {
  val clampedS = s.coerceIn(0f, 1f)
  val clampedL = l.coerceIn(0f, 1f)
  if (clampedS <= 1e-5f) {
    return Color(red = clampedL, green = clampedL, blue = clampedL, alpha = alpha)
  }
  val c = (1f - kotlin.math.abs(2f * clampedL - 1f)) * clampedS
  val hPrime = ((h % 360f) + 360f) % 360f / 60f
  val x = c * (1f - kotlin.math.abs(hPrime % 2f - 1f))
  val (r1, g1, b1) =
    when {
      hPrime < 1f -> Triple(c, x, 0f)
      hPrime < 2f -> Triple(x, c, 0f)
      hPrime < 3f -> Triple(0f, c, x)
      hPrime < 4f -> Triple(0f, x, c)
      hPrime < 5f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
  val m = clampedL - c * 0.5f
  return Color(
    red = (r1 + m).coerceIn(0f, 1f),
    green = (g1 + m).coerceIn(0f, 1f),
    blue = (b1 + m).coerceIn(0f, 1f),
    alpha = alpha,
  )
}

internal fun clampFreeCanvasPan(
  pan: Offset,
  zoom: Float,
  viewportSize: IntSize,
  canvasWidth: Float = FREE_CANVAS_WORLD_WIDTH,
  canvasHeight: Float = FREE_CANVAS_WORLD_HEIGHT,
  minZoom: Float = FREE_CANVAS_MIN_ZOOM,
  maxZoom: Float = FREE_CANVAS_MAX_ZOOM,
  isPdf: Boolean = false,
  isInfinite: Boolean = false,
  baseScale: Float = if (isPdf) 1f else FREE_CANVAS_BASE_WORLD_SCALE,
  minTopMarginPx: Float = 0f,
): Offset {
  val safePanX = if (pan.x.isFinite()) pan.x else 0f
  val safePanY = if (pan.y.isFinite()) pan.y else 0f
  if (isInfinite) {
    val maxCoord = 1_000_000_000f
    return Offset(
      x = safePanX.coerceIn(-maxCoord, maxCoord),
      y = safePanY.coerceIn(-maxCoord, maxCoord),
    )
  }
  val safeZoom =
    if (zoom.isFinite()) zoom.coerceIn(minZoom, maxZoom)
    else minZoom
  if (viewportSize.width <= 0 || viewportSize.height <= 0) {
    return Offset(safePanX, safePanY)
  }
  val vw = viewportSize.width.toFloat()
  val vh = viewportSize.height.toFloat()
  val effectiveScale = safeZoom * baseScale
  val scaledW = canvasWidth * effectiveScale
  val scaledH = canvasHeight * effectiveScale
  val clampedX =
    if (isPdf) {
      if (scaledW <= vw) {
        (vw - scaledW) * 0.5f
      } else {
        val marginX = (vw * 0.04f).coerceAtMost(24f)
        val minX = vw - scaledW - marginX
        val maxX = marginX
        safePanX.coerceIn(minOf(minX, maxX), maxOf(minX, maxX))
      }
    } else {
      val marginX = (vw * 0.25f).coerceAtMost(220f)
      val minX = vw - scaledW - marginX
      val maxX = marginX
      safePanX.coerceIn(minOf(minX, maxX), maxOf(minX, maxX))
    }
  val marginY =
    if (isPdf) (vh * 0.14f).coerceAtMost(140f)
    else (vh * 0.25f).coerceAtMost(220f)
  val minY = vh - scaledH - marginY
  val maxY = maxOf(marginY, minTopMarginPx)
  return Offset(
    x = clampedX,
    y = safePanY.coerceIn(minOf(minY, maxY), maxOf(minY, maxY)),
  )
}

internal fun computeFreeCanvasCenteredPan(
  viewportSize: IntSize,
  zoom: Float = FREE_CANVAS_DEFAULT_ZOOM,
  canvasWidth: Float = FREE_CANVAS_WORLD_WIDTH,
  canvasHeight: Float = FREE_CANVAS_WORLD_HEIGHT,
  baseScale: Float = FREE_CANVAS_BASE_WORLD_SCALE,
  originCentered: Boolean = false,
): Offset =
  if (viewportSize.width > 0 && viewportSize.height > 0) {
    if (originCentered) {
      Offset(
        x = viewportSize.width / 2f,
        y = viewportSize.height / 2f,
      )
    } else {
      val effectiveScale = zoom * baseScale
      Offset(
        x = viewportSize.width / 2f - (canvasWidth / 2f) * effectiveScale,
        y = viewportSize.height / 2f - (canvasHeight / 2f) * effectiveScale,
      )
    }
  } else {
    Offset.Zero
  }

private fun pagedCanvasStrokePageSpan(
  stroke: DrawingStroke,
  layout: FreeCanvasPagedLayout,
): IntRange? {
  if (stroke.isEraser || stroke.points.isEmpty()) return null
  var minY = Float.POSITIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  for (pt in stroke.points) {
    if (!pt.y.isFinite()) continue
    if (pt.y < minY) minY = pt.y
    if (pt.y > maxY) maxY = pt.y
  }
  if (!minY.isFinite() || !maxY.isFinite()) return null
  val first = layout.pageIndexAtDocY(minY)
  val last = layout.pageIndexAtDocY(maxY)
  return minOf(first, last)..maxOf(first, last)
}

/**
 * Computes the inclusive page index range touched by a stroke when rendered (including half-width
 * bleed padding matching canvas culling), clamped to [minPageIndex]..[maxPageIndex].
 */
internal fun pagedCanvasStrokeRenderPageSpan(
  stroke: DrawingStroke,
  layout: FreeCanvasPagedLayout,
  minPageIndex: Int = 0,
  maxPageIndex: Int = layout.safePageCount - 1,
): IntRange? {
  if (stroke.points.isEmpty() || layout.pageHeight <= 0f) return null
  val pad = stroke.strokeWidthPx.coerceAtLeast(1f) * 0.7f + 8f
  var minY = Float.POSITIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  for (pt in stroke.points) {
    if (!pt.y.isFinite()) continue
    if (pt.y < minY) minY = pt.y
    if (pt.y > maxY) maxY = pt.y
  }
  if (!minY.isFinite() || !maxY.isFinite()) return null
  val strokeFirst = layout.pageIndexAtDocY(minY - pad)
  val strokeLast = layout.pageIndexAtDocY(maxY + pad)
  val clampedMin = minPageIndex.coerceIn(0, layout.safePageCount - 1)
  val clampedMax = maxPageIndex.coerceIn(clampedMin, layout.safePageCount - 1)
  val start = maxOf(minOf(strokeFirst, strokeLast), clampedMin)
  val end = minOf(maxOf(strokeFirst, strokeLast), clampedMax)
  return if (start <= end) start..end else null
}

private fun shiftHistorySnapshotsVertically(
  history: List<FreeCanvasHistorySnapshot>,
  deltaY: Float,
): List<FreeCanvasHistorySnapshot> {
  if (deltaY == 0f || history.isEmpty()) return history
  return history.map { snap ->
    snap.copy(
      strokes =
        snap.strokes.map { stroke ->
          stroke.copy(points = stroke.points.map { pt -> Offset(pt.x, pt.y + deltaY) })
        },
      textItems =
        snap.textItems.map { item -> item.copy(centerY = item.centerY + deltaY) },
      imageItems =
        snap.imageItems.map { item -> item.copy(centerY = item.centerY + deltaY) },
    )
  }
}

private fun shiftSlotMetadataAndBookmarks(
  saveSlots: List<FreeCanvasSaveSlot>,
  activeSlotId: Long?,
  nextLayout: FreeCanvasPagedLayout,
  pageIndexDelta: Int,
): List<FreeCanvasSaveSlot> {
  if (activeSlotId == null) return saveSlots
  val newMeta = buildCanvasSchemaMetadataJson(FreeCanvasType.PAGED, nextLayout)
  return saveSlots.map { slot ->
    if (slot.id != activeSlotId) {
      slot
    } else {
      val shiftedBookmarks =
        if (pageIndexDelta == 0) {
          slot.bookmarks.filter { it.pageNumber in 1..nextLayout.safePageCount }
        } else {
          slot.bookmarks.mapNotNull { bm ->
            val shifted = bm.pageNumber + pageIndexDelta
            if (shifted in 1..nextLayout.safePageCount) bm.copy(pageNumber = shifted) else null
          }
        }
      slot.copy(
        schemaMetadataJson = newMeta,
        bookmarks = shiftedBookmarks,
      )
    }
  }
}

/**
 * Expands a paged canvas if restored undo/redo items lie above page 0 (negative Y after an earlier
 * leading trim) or below the current last page (after an earlier trailing trim).
 */
internal fun normalizePagedCanvasBoundsForHistoryRestore(
  state: FreeCanvasUiState,
): FreeCanvasUiState {
  if (!state.isPagedCanvas || state.activePdfDocument != null) return state
  val layout = state.effectivePagedLayout ?: return state
  val pageH = layout.pageHeight
  if (pageH <= 0f) return state
  var minY = 0f
  var maxY = 0f
  var hasAny = false
  for (stroke in state.strokes) {
    if (stroke.isEraser) continue
    for (pt in stroke.points) {
      if (!pt.y.isFinite()) continue
      if (!hasAny || pt.y < minY) minY = pt.y
      if (!hasAny || pt.y > maxY) maxY = pt.y
      hasAny = true
    }
  }
  for (item in state.textItems) {
    if (item.text.isBlank() && !item.checkboxEveryLine) continue
    if (!item.centerY.isFinite()) continue
    if (!hasAny || item.centerY < minY) minY = item.centerY
    if (!hasAny || item.centerY > maxY) maxY = item.centerY
    hasAny = true
  }
  for (img in state.imageItems) {
    val b = img.worldBounds(includeCrop = true)
    if (!b.top.isFinite() || !b.bottom.isFinite()) continue
    if (!hasAny || b.top < minY) minY = b.top
    if (!hasAny || b.bottom > maxY) maxY = b.bottom
    hasAny = true
  }
  if (!hasAny) return state
  val prependPages =
    if (minY < 0f) kotlin.math.ceil((-minY / pageH).toDouble()).toInt().coerceAtLeast(0) else 0
  val shiftedMaxY = maxY + prependPages * pageH
  val requiredPageForMax = kotlin.math.floor(shiftedMaxY / pageH).toInt().coerceAtLeast(0) + 1
  val expandedCount = maxOf(layout.safePageCount + prependPages, requiredPageForMax)
  if (prependPages == 0 && expandedCount == layout.safePageCount) return state

  val shiftDocY = prependPages * pageH
  val nextLayout = layout.copy(pageCount = expandedCount)
  val nextStrokes =
    if (shiftDocY == 0f) state.strokes
    else state.strokes.map { s -> s.copy(points = s.points.map { Offset(it.x, it.y + shiftDocY) }) }
  val nextTexts =
    if (shiftDocY == 0f) state.textItems
    else state.textItems.map { it.copy(centerY = it.centerY + shiftDocY) }
  val nextImages =
    if (shiftDocY == 0f) state.imageItems
    else state.imageItems.map { it.copy(centerY = it.centerY + shiftDocY) }
  val nextUndo = shiftHistorySnapshotsVertically(state.undoHistory, shiftDocY)
  val nextRedo = shiftHistorySnapshotsVertically(state.redoHistory, shiftDocY)
  val visShiftY = prependPages * (pageH + layout.pageGap(state.seamlessPages))
  val rawPanY = state.panOffset.y - visShiftY * state.renderScale
  val nextPan =
    clampFreeCanvasPan(
      pan = Offset(state.panOffset.x, rawPanY),
      zoom = state.zoom,
      viewportSize = state.viewportSize,
      canvasWidth = nextLayout.pageWidth,
      canvasHeight = nextLayout.visualTotalHeight(state.seamlessPages),
      minZoom = state.minZoom,
      maxZoom = state.maxZoom,
      isPdf = true,
      isInfinite = false,
      baseScale = 1f,
    )
  val nextSlots =
    shiftSlotMetadataAndBookmarks(
      saveSlots = state.saveSlots,
      activeSlotId = state.activeSaveSlotId,
      nextLayout = nextLayout,
      pageIndexDelta = prependPages,
    )
  return state.copy(
    pagedLayout = nextLayout,
    strokes = nextStrokes,
    textItems = nextTexts,
    imageItems = nextImages,
    undoHistory = nextUndo,
    redoHistory = nextRedo,
    saveSlots = nextSlots,
    panOffset = nextPan,
    panZoomRevision = state.panZoomRevision + 1L,
  )
}

/**
 * Ensures at most ONE empty page remains at the beginning (leading) and at most ONE empty page
 * remains at the end (trailing) of a paged canvas. Middle empty pages are left untouched.
 * If all pages are empty, keeps exactly one page.
 */
internal fun trimPagedCanvasEdgeEmptyPages(
  state: FreeCanvasUiState,
  preservePanAnchoring: Boolean = true,
  animateTrimTransition: Boolean = false,
): FreeCanvasUiState {
  if (!state.autoRemoveEmptyPagesEnabled) return state
  if (!state.isPagedCanvas || state.activePdfDocument != null) return state
  val layout = state.effectivePagedLayout ?: return state
  val pageCount = layout.safePageCount
  if (pageCount <= 1) return state
  val pageH = layout.pageHeight
  if (pageH <= 0f) return state

  val hasContent = BooleanArray(pageCount)
  for (stroke in state.strokes) {
    val span = pagedCanvasStrokePageSpan(stroke, layout) ?: continue
    for (idx in span) {
      if (idx in hasContent.indices) hasContent[idx] = true
    }
  }
  for (item in state.textItems) {
    val countsAsContent =
      item.text.isNotBlank() || item.checkboxEveryLine || item.id == state.editingTextId
    if (!countsAsContent) continue
    val pageIdx = layout.pageIndexAtDocY(item.centerY)
    if (pageIdx in hasContent.indices) hasContent[pageIdx] = true
  }
  for (img in state.imageItems) {
    val b = img.worldBounds(includeCrop = true)
    if (!b.top.isFinite() || !b.bottom.isFinite()) continue
    val first = layout.pageIndexAtDocY(b.top)
    val last = layout.pageIndexAtDocY(b.bottom)
    for (idx in minOf(first, last)..maxOf(first, last)) {
      if (idx in hasContent.indices) hasContent[idx] = true
    }
  }

  for (idx in layout.userAppendedPages) {
    if (idx in hasContent.indices) hasContent[idx] = true
  }

  val firstNonEmpty = hasContent.indexOfFirst { it }
  val lastNonEmpty = hasContent.indexOfLast { it }
  val newStart: Int
  val newEnd: Int
  val allEmpty = firstNonEmpty < 0
  if (allEmpty) {
    newStart = 0
    newEnd = 0
  } else {
    newStart = (firstNonEmpty - 1).coerceAtLeast(0)
    newEnd = (lastNonEmpty + 1).coerceAtMost(pageCount - 1)
  }
  if (newStart == 0 && newEnd == pageCount - 1) return state

  val trimmedLeading = newStart > 0
  val trimmedTrailing = newEnd < pageCount - 1
  val newPageCount = (newEnd - newStart + 1).coerceAtLeast(1)
  val shiftedUserAppended =
    layout.userAppendedPages
      .mapNotNull { idx -> (idx - newStart).takeIf { it in 0 until newPageCount } }
      .toSet()
  val nextLayout =
    layout.copy(
      pageCount = newPageCount,
      userAppendedPages = shiftedUserAppended,
    )
  val shiftDocY = if (newStart > 0) -newStart * pageH else 0f
  val newMaxDocY = nextLayout.canonicalTotalHeight

  val nextStrokes =
    if (allEmpty) {
      emptyList()
    } else if (newStart > 0) {
      state.strokes.mapNotNull { stroke ->
        val shiftedPoints = stroke.points.map { pt -> Offset(pt.x, pt.y + shiftDocY) }
        if (stroke.isEraser && shiftedPoints.none { it.y in 0f..newMaxDocY }) {
          null
        } else {
          stroke.copy(points = shiftedPoints)
        }
      }
    } else {
      state.strokes.filterNot { stroke ->
        stroke.isEraser && stroke.points.none { it.y in 0f..newMaxDocY }
      }
    }

  val nextTexts =
    if (allEmpty) {
      state.textItems.filter { it.id == state.editingTextId }
    } else if (newStart > 0) {
      state.textItems.map { item -> item.copy(centerY = item.centerY + shiftDocY) }
    } else {
      state.textItems
    }

  val nextImages =
    if (allEmpty) {
      emptyList()
    } else if (newStart > 0) {
      state.imageItems.map { item -> item.copy(centerY = item.centerY + shiftDocY) }
    } else {
      state.imageItems
    }

  val nextUndo = shiftHistorySnapshotsVertically(state.undoHistory, shiftDocY)
  val nextRedo = shiftHistorySnapshotsVertically(state.redoHistory, shiftDocY)

  val nextSlots =
    shiftSlotMetadataAndBookmarks(
      saveSlots = state.saveSlots,
      activeSlotId = state.activeSaveSlotId,
      nextLayout = nextLayout,
      pageIndexDelta = -newStart,
    )

  val hasViewport = state.viewportSize.width > 0 && state.viewportSize.height > 0
  val targetZoom: Float
  val targetPan: Offset
  val startPan: Offset
  val startZoom: Float
  if (allEmpty && preservePanAnchoring && hasViewport) {
    val equivDoc = nextLayout.toPdfDocumentEquivalent(state.seamlessPages)
    val (fitPan, fitZoom) = computePdfInitialPanAndZoom(equivDoc, state.viewportSize)
    targetPan = fitPan
    targetZoom = fitZoom
    startPan = state.panOffset
    startZoom = state.zoom
  } else {
    val visShiftY = newStart * (pageH + layout.pageGap(state.seamlessPages))
    val rawPanY =
      if (preservePanAnchoring) state.panOffset.y + visShiftY * state.renderScale
      else state.panOffset.y
    val anchoredPan = Offset(state.panOffset.x, rawPanY)
    targetZoom = state.zoom
    targetPan =
      clampFreeCanvasPan(
        pan = anchoredPan,
        zoom = targetZoom,
        viewportSize = state.viewportSize,
        canvasWidth = nextLayout.pageWidth,
        canvasHeight = nextLayout.visualTotalHeight(state.seamlessPages),
        minZoom = state.minZoom,
        maxZoom = state.maxZoom,
        isPdf = true,
        isInfinite = false,
        baseScale = 1f,
      )
    startPan = anchoredPan
    startZoom = state.zoom
  }

  val shouldAnimateCamera =
    animateTrimTransition &&
      hasViewport &&
      preservePanAnchoring &&
      (targetPan != startPan || kotlin.math.abs(targetZoom - startZoom) > 0.0005f)

  val appliedPan = if (shouldAnimateCamera) startPan else targetPan
  val appliedZoom = if (shouldAnimateCamera) startZoom else targetZoom

  val adjustedLastAutoAdded =
    state.lastAutoAddedPageIndex?.let { oldIdx ->
      val shifted = oldIdx - newStart
      if (shifted in 0 until newPageCount) shifted else null
    }

  val adjustedPendingRestore =
    state.pendingRestoreViewport?.let { pending ->
      if (newStart <= 0 || allEmpty) {
        pending
      } else {
        val pendingScale = if (pending.zoom.isFinite() && pending.zoom > 0f) pending.zoom else 1f
        val visShiftY = newStart * (pageH + layout.pageGap(state.seamlessPages))
        pending.copy(panY = pending.panY + visShiftY * pendingScale)
      }
    }

  return state.copy(
    pagedLayout = nextLayout,
    strokes = nextStrokes,
    textItems = nextTexts,
    imageItems = nextImages,
    undoHistory = nextUndo,
    redoHistory = nextRedo,
    saveSlots = nextSlots,
    panOffset = appliedPan,
    zoom = appliedZoom,
    pendingRestoreViewport = adjustedPendingRestore,
    pendingAnimatedPanTarget = if (shouldAnimateCamera) targetPan else state.pendingAnimatedPanTarget,
    pendingAnimatedZoomTarget =
      if (shouldAnimateCamera && kotlin.math.abs(targetZoom - startZoom) > 0.0005f) targetZoom
      else if (shouldAnimateCamera) null
      else state.pendingAnimatedZoomTarget,
    pendingAnimatedPanToken =
      if (shouldAnimateCamera) state.pendingAnimatedPanToken + 1L
      else state.pendingAnimatedPanToken,
    lastAutoAddedPageIndex = adjustedLastAutoAdded,
    lastTrimFadeLeading =
      if (animateTrimTransition) (trimmedLeading || allEmpty) else state.lastTrimFadeLeading,
    lastTrimFadeTrailing =
      if (animateTrimTransition) (trimmedTrailing && !allEmpty) else state.lastTrimFadeTrailing,
    lastTrimFadeToken =
      if (animateTrimTransition) state.lastTrimFadeToken + 1L else state.lastTrimFadeToken,
    panZoomRevision = state.panZoomRevision + 1L,
  )
}

