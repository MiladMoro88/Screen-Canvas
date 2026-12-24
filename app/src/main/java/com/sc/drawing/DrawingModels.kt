package com.sc.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

enum class DrawingTool {
  BRUSH,
  HIGHLIGHTER,
  ERASER,
}

enum class OverlayDirection {
  VERTICAL,
  HORIZONTAL,
}

enum class OverlaySize {
  SMALL,
  MEDIUM,
  BIG,
}

enum class OverlayTransparency {
  OPAQUE,
  SEMI_TRANSPARENT,
  TRANSPARENT,
}

enum class GestureFingerGroup(val fingerCount: Int, val label: String) {
  TWO_FINGERS(2, "2 Fingers"),
  THREE_FINGERS(3, "3 Fingers"),
  FOUR_FINGERS(4, "4 Fingers"),
}

enum class GestureTrigger(
  val group: GestureFingerGroup,
  val label: String,
) {
  TWO_FINGER_PINCH_IN(GestureFingerGroup.TWO_FINGERS, "Pinch In"),
  TWO_FINGER_PINCH_OUT(GestureFingerGroup.TWO_FINGERS, "Pinch Out"),
  TWO_FINGER_TAP(GestureFingerGroup.TWO_FINGERS, "Tap"),
  TWO_FINGER_DOUBLE_TAP(GestureFingerGroup.TWO_FINGERS, "Double Tap"),
  TWO_FINGER_TRIPLE_TAP(GestureFingerGroup.TWO_FINGERS, "Triple Tap"),
  TWO_FINGER_HOLD(GestureFingerGroup.TWO_FINGERS, "Hold"),
  TWO_FINGER_DOUBLE_TAP_HOLD(GestureFingerGroup.TWO_FINGERS, "Double Tap & Hold"),
  TWO_FINGER_TRIPLE_TAP_HOLD(GestureFingerGroup.TWO_FINGERS, "Triple Tap & Hold"),
  TWO_FINGER_SWIPE_UP(GestureFingerGroup.TWO_FINGERS, "Swipe Up"),
  TWO_FINGER_SWIPE_DOWN(GestureFingerGroup.TWO_FINGERS, "Swipe Down"),
  TWO_FINGER_SWIPE_LEFT(GestureFingerGroup.TWO_FINGERS, "Swipe Left"),
  TWO_FINGER_SWIPE_RIGHT(GestureFingerGroup.TWO_FINGERS, "Swipe Right"),

  THREE_FINGER_TAP(GestureFingerGroup.THREE_FINGERS, "Tap"),
  THREE_FINGER_DOUBLE_TAP(GestureFingerGroup.THREE_FINGERS, "Double Tap"),
  THREE_FINGER_TRIPLE_TAP(GestureFingerGroup.THREE_FINGERS, "Triple Tap"),
  THREE_FINGER_HOLD(GestureFingerGroup.THREE_FINGERS, "Hold"),
  THREE_FINGER_DOUBLE_TAP_HOLD(GestureFingerGroup.THREE_FINGERS, "Double Tap & Hold"),
  THREE_FINGER_TRIPLE_TAP_HOLD(GestureFingerGroup.THREE_FINGERS, "Triple Tap & Hold"),
  THREE_FINGER_SWIPE_UP(GestureFingerGroup.THREE_FINGERS, "Swipe Up"),
  THREE_FINGER_SWIPE_DOWN(GestureFingerGroup.THREE_FINGERS, "Swipe Down"),
  THREE_FINGER_SWIPE_LEFT(GestureFingerGroup.THREE_FINGERS, "Swipe Left"),
  THREE_FINGER_SWIPE_RIGHT(GestureFingerGroup.THREE_FINGERS, "Swipe Right"),

  FOUR_FINGER_TAP(GestureFingerGroup.FOUR_FINGERS, "Tap"),
  FOUR_FINGER_DOUBLE_TAP(GestureFingerGroup.FOUR_FINGERS, "Double Tap"),
  FOUR_FINGER_TRIPLE_TAP(GestureFingerGroup.FOUR_FINGERS, "Triple Tap"),
  FOUR_FINGER_HOLD(GestureFingerGroup.FOUR_FINGERS, "Hold"),
  FOUR_FINGER_DOUBLE_TAP_HOLD(GestureFingerGroup.FOUR_FINGERS, "Double Tap & Hold"),
  FOUR_FINGER_TRIPLE_TAP_HOLD(GestureFingerGroup.FOUR_FINGERS, "Triple Tap & Hold"),
  FOUR_FINGER_SWIPE_UP(GestureFingerGroup.FOUR_FINGERS, "Swipe Up"),
  FOUR_FINGER_SWIPE_DOWN(GestureFingerGroup.FOUR_FINGERS, "Swipe Down"),
  FOUR_FINGER_SWIPE_LEFT(GestureFingerGroup.FOUR_FINGERS, "Swipe Left"),
  FOUR_FINGER_SWIPE_RIGHT(GestureFingerGroup.FOUR_FINGERS, "Swipe Right"),
  ;

  companion object {
    private val groupedTriggers: Map<GestureFingerGroup, List<GestureTrigger>> =
      GestureFingerGroup.entries.associateWith { group -> entries.filter { it.group == group } }

    fun forGroup(group: GestureFingerGroup): List<GestureTrigger> =
      groupedTriggers.getValue(group)
  }
}

enum class GestureAction(val label: String) {
  NONE("None (Disabled)"),
  SELECT_BRUSH("Select Brush"),
  SELECT_HIGHLIGHTER("Select Highlighter"),
  SELECT_ERASER("Select Eraser"),
  TOGGLE_TOUCH_MODE("Toggle Touch Mode"),
  UNDO("Undo"),
  REDO("Redo"),
  CLEAR_CANVAS("Clear Canvas"),
  TOGGLE_OVERLAY_COLLAPSE("Collapse / Expand Overlay"),
  CLOSE_OVERLAY("Close Overlay"),

  // Overlay Settings
  TOGGLE_OVERLAY_DIRECTION("Switch Overlay Direction"),
  TOGGLE_HORIZONTAL_LTR("Toggle Left-to-Right Arrangement"),
  OPEN_OVERLAY_SIZE_PICKER("Overlay Size"),
  OPEN_OVERLAY_TRANSPARENCY_PICKER("Overlay Transparency"),

  // Brush Settings
  OPEN_BRUSH_SIZE_SLIDER("Brush Size"),
  OPEN_BRUSH_COLOR_PICKER("Brush Palette"),

  // Highlighter Settings
  OPEN_HIGHLIGHT_SIZE_SLIDER("Highlight Size"),
  OPEN_HIGHLIGHT_OPACITY_SLIDER("Highlight Opacity"),
  OPEN_HIGHLIGHT_COLOR_PICKER("Highlight Palette"),

  // Eraser Settings
  OPEN_ERASER_SIZE_SLIDER("Eraser Size"),
  TOGGLE_STROKE_ERASER("Toggle Stroke Eraser"),

  // Tools Settings
  OPEN_GESTURE_SETTINGS("Configure Gestures"),
  TOGGLE_SHAPE_AUTO_CORRECTION("Toggle Shape Auto-Correction"),
}

enum class GestureFeedbackKind {
  TAP_CHORD,
  HOLD_CHORD,
  PINCH_IN,
  PINCH_OUT,
  SWIPE_VERTICAL,
  SWIPE_HORIZONTAL,
}

data class GestureFeedbackEvent(
  val id: Long,
  val points: List<Offset>,
  val kind: GestureFeedbackKind,
  val action: GestureAction,
  val tapCount: Int = 1,
  val swipeDeltaY: Float = 0f,
  val swipeDeltaX: Float = 0f,
  val timestampMs: Long,
)

object GestureDefaults {
  val beta11DefaultMigrations: Map<GestureTrigger, GestureAction> =
    mapOf(
      GestureTrigger.FOUR_FINGER_TAP to GestureAction.OPEN_GESTURE_SETTINGS,
    )

  val defaultBindings: Map<GestureTrigger, GestureAction> =
    GestureTrigger.entries.associateWith { trigger ->
      when (trigger) {
        GestureTrigger.TWO_FINGER_PINCH_IN -> GestureAction.SELECT_BRUSH
        GestureTrigger.TWO_FINGER_PINCH_OUT -> GestureAction.SELECT_ERASER
        GestureTrigger.TWO_FINGER_SWIPE_UP -> GestureAction.SELECT_HIGHLIGHTER
        GestureTrigger.TWO_FINGER_SWIPE_DOWN -> GestureAction.SELECT_HIGHLIGHTER
        GestureTrigger.TWO_FINGER_SWIPE_LEFT -> GestureAction.UNDO
        GestureTrigger.TWO_FINGER_SWIPE_RIGHT -> GestureAction.REDO
        GestureTrigger.THREE_FINGER_TAP -> GestureAction.TOGGLE_TOUCH_MODE
        GestureTrigger.FOUR_FINGER_TAP -> GestureAction.OPEN_GESTURE_SETTINGS
        else -> GestureAction.NONE
      }
    }
}

data class SwatchColor(
  val name: String,
  val color: Color,
)

object CanvasPalette {
  val colors: List<SwatchColor> =
    listOf(
      SwatchColor("Slot 1", Color(0xFFFF5D3A)),
      SwatchColor("Slot 2", Color(0xFFCD6711)),
      SwatchColor("Slot 3", Color(0xFF3B82F6)),
      SwatchColor("Slot 4", Color(0xFFFFB800)),
      SwatchColor("Slot 5", Color(0xFF8B5CF6)),
      SwatchColor("Slot 6", Color(0xFFEC4899)),
      SwatchColor("Slot 7", Color(0xFF06B6D4)),
      SwatchColor("Slot 8", Color(0xFF84CC16)),
      SwatchColor("Slot 9", Color(0xFF18181B)),
      SwatchColor("Slot 10", Color(0xFFFFFFFF)),
    )

  val defaultColors: List<Color> = colors.map { it.color }

  val defaultColor: Color = colors.first().color
}

object CanvasHighlightPalette {
  val colors: List<SwatchColor> =
    listOf(
      SwatchColor("Slot 1", Color(0xFFFFEA00)),
      SwatchColor("Slot 2", Color(0xFF00E676)),
      SwatchColor("Slot 3", Color(0xFF00E5FF)),
      SwatchColor("Slot 4", Color(0xFFFF4081)),
    )

  val defaultColors: List<Color> = colors.map { it.color }

  val defaultColor: Color = colors.first().color
}

internal data class StrokePointBounds(
  val minX: Float,
  val maxX: Float,
  val minY: Float,
  val maxY: Float,
)

data class DrawingStroke(
  val id: Long,
  val points: List<Offset>,
  val color: Color,
  val strokeWidthPx: Float,
  val tool: DrawingTool = DrawingTool.BRUSH,
  val useSharpSegments: Boolean = false,
  val highlightGroupId: Long = id,
  val zOrder: Long = 0L,
  val isFilled: Boolean = false,
) {
  @Volatile
  @Transient
  private var cachedPointBounds: StrokePointBounds? = null

  internal fun pointBounds(): StrokePointBounds? {
    cachedPointBounds?.let { return it }
    val pts = points
    if (pts.isEmpty()) return null
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (i in pts.indices) {
      val pt = pts[i]
      if (pt.x < minX) minX = pt.x
      if (pt.x > maxX) maxX = pt.x
      if (pt.y < minY) minY = pt.y
      if (pt.y > maxY) maxY = pt.y
    }
    val resolved = StrokePointBounds(minX, maxX, minY, maxY)
    cachedPointBounds = resolved
    return resolved
  }

  val isEraser: Boolean
    get() = tool == DrawingTool.ERASER

  val isHighlighter: Boolean
    get() = tool == DrawingTool.HIGHLIGHTER
}

data class ShapeCorrectionSparkle(
  val id: Long,
  val points: List<Offset>,
  val accentColor: Color,
  val timestampMs: Long,
)

enum class AppLanguage(val code: String) {
  ENGLISH("en"),
  PERSIAN("fa");

  val isRtl: Boolean
    get() = this == PERSIAN

  companion object {
    fun fromCode(raw: String?): AppLanguage =
      when (raw?.trim()?.lowercase()) {
        "fa", "persian", "farsi" -> PERSIAN
        else -> ENGLISH
      }
  }
}

data class DrawingUiState(
  val strokes: List<DrawingStroke> = emptyList(),
  val undoHistory: List<List<DrawingStroke>> = emptyList(),
  val redoHistory: List<List<DrawingStroke>> = emptyList(),
  val activeStroke: DrawingStroke? = null,
  val selectedTool: DrawingTool = DrawingTool.BRUSH,
  val previousToolBeforeTouch: DrawingTool = DrawingTool.BRUSH,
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
  val isOverlayActive: Boolean = false,
  val isScreenInteractable: Boolean = false,
  val screenAlwaysOn: Boolean = true,
  val autoHideTopBarInFreeCanvas: Boolean = true,
  val rotateScreenIndependently: Boolean = false,
  val disableBlur: Boolean = false,
  val enhancedBlurEnabled: Boolean = false,
  val overlayDirection: OverlayDirection = OverlayDirection.VERTICAL,
  val horizontalLeftToRight: Boolean = false,
  val overlaySize: OverlaySize = OverlaySize.MEDIUM,
  val overlayTransparency: OverlayTransparency = OverlayTransparency.SEMI_TRANSPARENT,
  val doubleClickToCollapseEnabled: Boolean = true,
  val autoCollapseOverlayEnabled: Boolean = false,
  val fastStartupEnabled: Boolean = true,
  val appLanguage: AppLanguage = AppLanguage.ENGLISH,
  val strokeEraserEnabled: Boolean = true,
  val shapeAutoCorrectionEnabled: Boolean = true,
  val alignToEightAxisEnabled: Boolean = true,
  val syncSettingsEnabled: Boolean = false,
  val easterEggDiscovered: Boolean = false,
  val easterEggEnabled: Boolean = false,
  val gestureBindings: Map<GestureTrigger, GestureAction> = GestureDefaults.defaultBindings,
  val shapeCorrectionSparkle: ShapeCorrectionSparkle? = null,
  val eraserCursorPosition: Offset? = null,
  val gestureFeedback: GestureFeedbackEvent? = null,
  val gestureHudMessage: String? = null,
  val gestureHudTimestamp: Long = 0L,
) {
  val highlightOpacityAlpha: Float
    get() = highlightOpacityPercent.coerceIn(10, 100) / 100f

  val currentThicknessPx: Float
    get() =
      when (selectedTool) {
        DrawingTool.BRUSH -> brushThicknessPx
        DrawingTool.HIGHLIGHTER -> highlightThicknessPx
        DrawingTool.ERASER -> eraserThicknessPx
      }

  val canUndo: Boolean
    get() = undoHistory.isNotEmpty()

  val canRedo: Boolean
    get() = redoHistory.isNotEmpty()

  val hasAnyDrawing: Boolean
    get() = strokes.isNotEmpty() || activeStroke != null
}

data class SharedCanvasSettings(
  val overlayDirection: OverlayDirection,
  val horizontalLeftToRight: Boolean,
  val overlaySize: OverlaySize,
  val overlayTransparency: OverlayTransparency,
  val doubleClickToCollapseEnabled: Boolean = true,
  val autoCollapseOverlayEnabled: Boolean = false,
  val savedBrushThicknessPx: Float,
  val paletteColors: List<Color>,
  val selectedColor: Color,
  val savedHighlightThicknessPx: Float,
  val highlightOpacityPercent: Int,
  val highlightPaletteColors: List<Color>,
  val selectedHighlightColor: Color,
  val eraserThicknessPx: Float,
  val strokeEraserEnabled: Boolean,
  val shapeAutoCorrectionEnabled: Boolean,
  val alignToEightAxisEnabled: Boolean,
)

