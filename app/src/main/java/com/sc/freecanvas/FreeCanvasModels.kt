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
const val FREE_CANVAS_BASE_WORLD_SCALE = 1.5f
const val FREE_CANVAS_MIN_ZOOM = 0.125f
const val FREE_CANVAS_MAX_ZOOM = 40.0f
const val FREE_CANVAS_DEFAULT_ZOOM = 1.0f
const val DEFAULT_EXPORT_LOCATION_DISPLAY = "Downloads/ScreenCanvas"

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
)

data class FreeCanvasDeletingText(
  val animId: Long,
  val item: FreeCanvasTextItem,
  val targetWorldPos: Offset? = null,
)

data class FreeCanvasBookmark(
  val id: Long,
  val pageNumber: Int,
  val name: String,
)

data class FreeCanvasSaveSlot(
  val id: Long,
  val name: String,
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem> = emptyList(),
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

  val beta11DefaultMigrations: Map<GestureTrigger, GestureAction> =
    mapOf(
      GestureTrigger.THREE_FINGER_SWIPE_UP to GestureAction.SELECT_BRUSH,
      GestureTrigger.THREE_FINGER_SWIPE_DOWN to GestureAction.SELECT_ERASER,
      GestureTrigger.THREE_FINGER_SWIPE_LEFT to GestureAction.UNDO,
      GestureTrigger.THREE_FINGER_SWIPE_RIGHT to GestureAction.REDO,
      GestureTrigger.THREE_FINGER_TAP to GestureAction.SELECT_HIGHLIGHTER,
      GestureTrigger.THREE_FINGER_HOLD to GestureAction.TOGGLE_TOUCH_MODE,
      GestureTrigger.FOUR_FINGER_TAP to GestureAction.OPEN_GESTURE_SETTINGS,
    )

  val defaultBindings: Map<GestureTrigger, GestureAction> =
    GestureTrigger.entries
      .filter { it.group != GestureFingerGroup.TWO_FINGERS }
      .associateWith { trigger -> beta11DefaultMigrations[trigger] ?: GestureAction.NONE }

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
  val selectedTextId: Long? = null,
  val editingTextId: Long? = null,
  val textFocusRequestToken: Long = 0L,
  val isDraggingText: Boolean = false,
  val isTextOverTrash: Boolean = false,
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
  val activePdfDocument: FreeCanvasPdfDocument? = null,
  val isPdfViewMode: Boolean = false,
  val pdfViewDisplayName: String? = null,
  val pdfViewStoragePath: String? = null,
  val pdfViewBookmarks: List<FreeCanvasBookmark> = emptyList(),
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

  val worldBaseScale: Float
    get() = if (isViewingPdf) 1f else FREE_CANVAS_BASE_WORLD_SCALE

  val renderScale: Float
    get() {
      val safeZoom = if (zoom.isFinite()) zoom.coerceIn(minZoom, maxZoom) else 1f
      return safeZoom * worldBaseScale
    }

  val worldWidth: Float
    get() = activePdfDocument?.totalWidth ?: FREE_CANVAS_WORLD_WIDTH

  val worldHeight: Float
    get() = activePdfDocument?.totalHeight ?: FREE_CANVAS_WORLD_HEIGHT

  val minZoom: Float
    get() {
      val pdfDoc = activePdfDocument ?: return FREE_CANVAS_MIN_ZOOM
      if (viewportSize.width <= 0) return 0.03f
      val fitZoom =
        ((viewportSize.width.toFloat() * 0.94f) / pdfDoc.totalWidth.coerceAtLeast(1f))
          .coerceAtLeast(0.03f)
      return minOf(FREE_CANVAS_MIN_ZOOM, fitZoom * 0.5f).coerceAtLeast(0.02f)
    }

  val maxZoom: Float
    get() {
      val pdfDoc = activePdfDocument ?: return FREE_CANVAS_MAX_ZOOM
      if (viewportSize.width <= 0) return FREE_CANVAS_MAX_ZOOM
      val fitZoom =
        ((viewportSize.width.toFloat() * 0.94f) / pdfDoc.totalWidth.coerceAtLeast(1f))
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
        textItems.any { it.text.isNotEmpty() || it.id == selectedTextId || it.id == editingTextId }

  fun viewToCanvas(viewPoint: Offset): Offset {
    val w = worldWidth
    val h = worldHeight
    if (!viewPoint.x.isFinite() || !viewPoint.y.isFinite()) {
      return Offset(w * 0.5f, h * 0.5f)
    }
    val safeScale = renderScale
    val safePanX = if (panOffset.x.isFinite()) panOffset.x else 0f
    val safePanY = if (panOffset.y.isFinite()) panOffset.y else 0f
    val rawX = (viewPoint.x - safePanX) / safeScale
    val rawY = (viewPoint.y - safePanY) / safeScale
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
  baseScale: Float = if (isPdf) 1f else FREE_CANVAS_BASE_WORLD_SCALE,
): Offset {
  val safePanX = if (pan.x.isFinite()) pan.x else 0f
  val safePanY = if (pan.y.isFinite()) pan.y else 0f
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
  val maxY = marginY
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
): Offset =
  if (viewportSize.width > 0 && viewportSize.height > 0) {
    val effectiveScale = zoom * baseScale
    Offset(
      x = viewportSize.width / 2f - (canvasWidth / 2f) * effectiveScale,
      y = viewportSize.height / 2f - (canvasHeight / 2f) * effectiveScale,
    )
  } else {
    Offset.Zero
  }
