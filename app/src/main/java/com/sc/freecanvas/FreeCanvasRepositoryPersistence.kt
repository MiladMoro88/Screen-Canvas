package com.sc.freecanvas

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal val Context.freeCanvasDataStore by preferencesDataStore(name = "free_canvas_prefs")

internal object FreeCanvasPrefKeys {
  val LIGHT_BG_COLOR = intPreferencesKey("free_canvas_light_bg_color_argb")
  val DARK_BG_COLOR = intPreferencesKey("free_canvas_dark_bg_color_argb")
  val BG_OVERRIDE_COLOR = intPreferencesKey("free_canvas_bg_override_color_argb")
  val PAGE_DECORATION = stringPreferencesKey("free_canvas_page_decoration")
  val PAGE_DECORATION_TYPE = stringPreferencesKey("free_canvas_page_decoration_type")
  val BRUSH_THICKNESS = floatPreferencesKey("free_canvas_brush_thickness_px")
  val HIGHLIGHT_THICKNESS = floatPreferencesKey("free_canvas_highlight_thickness_px")
  val HIGHLIGHT_OPACITY_PERCENT = intPreferencesKey("free_canvas_highlight_opacity_percent")
  val ERASER_THICKNESS = floatPreferencesKey("free_canvas_eraser_thickness_px")
  val RELATIVE_SIZE_SCALING = booleanPreferencesKey("free_canvas_relative_size_scaling")
  val RELATIVE_BRUSH_SCALING = booleanPreferencesKey("free_canvas_relative_brush_scaling")
  val RELATIVE_HIGHLIGHT_SCALING =
    booleanPreferencesKey("free_canvas_relative_highlight_scaling")
  val RELATIVE_ERASER_SCALING = booleanPreferencesKey("free_canvas_relative_eraser_scaling")
  val SELECTED_COLOR = intPreferencesKey("free_canvas_selected_color_argb")
  val SELECTED_HIGHLIGHT_COLOR = intPreferencesKey("free_canvas_selected_highlight_color_argb")
  val OVERLAY_DIRECTION = stringPreferencesKey("free_canvas_overlay_direction")
  val HORIZONTAL_LTR = booleanPreferencesKey("free_canvas_horizontal_ltr")
  val OVERLAY_SIZE = stringPreferencesKey("free_canvas_overlay_size")
  val OVERLAY_TRANSPARENCY = stringPreferencesKey("free_canvas_overlay_transparency")
  val DOUBLE_CLICK_TO_COLLAPSE =
    booleanPreferencesKey("free_canvas_double_click_to_collapse_enabled")
  val AUTO_COLLAPSE_OVERLAY = booleanPreferencesKey("free_canvas_auto_collapse_overlay_enabled")
  val STROKE_ERASER = booleanPreferencesKey("free_canvas_stroke_eraser_enabled")
  val SHAPE_AUTO_CORRECTION = booleanPreferencesKey("free_canvas_shape_auto_correction_enabled")
  val GESTURE_BINDINGS = stringPreferencesKey("free_canvas_gesture_bindings_v1")
  val BETA11_GESTURE_DEFAULTS_MIGRATED =
    booleanPreferencesKey("free_canvas_beta11_gesture_defaults_migrated")
  val PALETTE_COLORS = stringPreferencesKey("free_canvas_palette_colors_argb")
  val HIGHLIGHT_PALETTE_COLORS = stringPreferencesKey("free_canvas_highlight_palette_colors_argb")
  val SAVE_SLOTS_JSON = stringPreferencesKey("free_canvas_save_slots_v1")
  val LAST_THEME_IS_DARK = booleanPreferencesKey("free_canvas_last_theme_is_dark")
  val EXPORT_TREE_URI = stringPreferencesKey("free_canvas_export_tree_uri")
  val EXPORT_LOCATION_DISPLAY = stringPreferencesKey("free_canvas_export_location_display")
  val PRESERVE_CANVAS_BACKGROUND =
    booleanPreferencesKey("free_canvas_preserve_canvas_background")
  val TEXT_FONT_SIZE = floatPreferencesKey("free_canvas_text_font_size_world")
  val TEXT_COLOR_INDEX = intPreferencesKey("free_canvas_text_color_index")
  val TEXT_PALETTE_COLORS = stringPreferencesKey("free_canvas_text_palette_colors_argb")
  val TEXT_FONT_OPTION = stringPreferencesKey("free_canvas_text_font_option")
  val TEXT_CUSTOM_FONT_ID = stringPreferencesKey("free_canvas_text_custom_font_id")
  val CHECKBOX_CHECKED_LINE_STYLE =
    stringPreferencesKey("free_canvas_checkbox_checked_line_style")
  val IMPORTED_FONTS_JSON = stringPreferencesKey("free_canvas_imported_fonts_v1")
  val AUTO_SAVE_ENABLED = booleanPreferencesKey("free_canvas_auto_save_enabled")
  val AUTO_SAVE_MANUAL_SAVES_ONLY =
    booleanPreferencesKey("free_canvas_auto_save_manual_saves_only")
  val SAVE_VIEWPOINT_LOCATION = booleanPreferencesKey("free_canvas_save_viewpoint_location")
  val ALIGN_TO_EIGHT_AXIS = booleanPreferencesKey("free_canvas_align_to_eight_axis_enabled")
  val V210_TOUCH_MODE_GESTURE_MIGRATED =
    booleanPreferencesKey("free_canvas_v210_touch_mode_gesture_migrated")
  val PAGE_PRESET = stringPreferencesKey("free_canvas_page_preset")
  val PAGE_ROTATED = booleanPreferencesKey("free_canvas_page_rotated")
  val SEAMLESS_PAGES = booleanPreferencesKey("free_canvas_seamless_pages")
  val AUTO_ADD_PAGES = booleanPreferencesKey("free_canvas_auto_add_pages")
  val AUTO_REMOVE_EMPTY_PAGES = booleanPreferencesKey("free_canvas_auto_remove_empty_pages")
  val VIEWPOINT_CHANGE_MARKER = booleanPreferencesKey("free_canvas_viewpoint_change_marker")
}

internal object FreeCanvasRepositoryPersistence {

  fun parseTextPaletteColors(raw: String?): List<Color?>? {
    if (raw.isNullOrBlank()) return null
    val tokens = raw.split(",")
    if (tokens.size != FreeCanvasTextPalette.defaultPaletteColors.size) return null
    return tokens.map { token ->
      val trimmed = token.trim()
      if (trimmed == "null") null else Color(trimmed.toIntOrNull() ?: return null)
    }
  }

  fun serializeTextPaletteColors(colors: List<Color?>): String =
    colors.joinToString(",") { color -> color?.toArgb()?.toString() ?: "null" }

  fun adaptBrushStrokeColors(
    strokes: List<DrawingStroke>,
    fromDark: Boolean,
    toDark: Boolean,
  ): List<DrawingStroke> {
    if (fromDark == toDark || strokes.isEmpty()) return strokes
    return strokes.map { stroke ->
      if (stroke.tool == DrawingTool.BRUSH && !stroke.isEraser) {
        val adapted = adaptStrokeColorForThemeChange(stroke.color, fromDark = fromDark, toDark = toDark)
        if (adapted != stroke.color) stroke.copy(color = adapted) else stroke
      } else {
        stroke
      }
    }
  }

  fun serializeGestureBindings(bindings: Map<GestureTrigger, GestureAction>): String =
    bindings.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }

  fun parseFreeCanvasGestureBindings(raw: String?): Map<GestureTrigger, GestureAction>? {
    if (raw.isNullOrBlank()) return null
    val merged = FreeCanvasGestureDefaults.defaultBindings.toMutableMap()
    raw.split(";").forEach { entry ->
      val parts = entry.split("=")
      if (parts.size == 2) {
        val trigger = runCatching { GestureTrigger.valueOf(parts[0]) }.getOrNull()
        val action = runCatching { GestureAction.valueOf(parts[1]) }.getOrNull()
        if (
          trigger != null &&
            action != null &&
            trigger.group != GestureFingerGroup.TWO_FINGERS
        ) {
          merged[trigger] = action
        }
      }
    }
    return merged
  }

  fun encodeSaveSlotsJson(slots: List<FreeCanvasSaveSlot>): String {
    val arr = JSONArray()
    slots.forEach { slot ->
      val obj = JSONObject()
      obj.put("schemaVersion", DCF_SCHEMA_VERSION)
      obj.put("id", slot.id)
      obj.put("name", slot.name)
      obj.put("lightBg", slot.lightBackgroundColor.toArgb())
      obj.put("darkBg", slot.darkBackgroundColor.toArgb())
      slot.activeBackgroundOverride?.let { obj.put("overrideBg", it.toArgb()) }
      obj.put("decoration", slot.pageDecoration.name)
      obj.put("decorationType", slot.pageDecorationType.name)
      obj.put("hasSavedBg", slot.hasSavedBackground)
      if (slot.hasSavedViewport) {
        obj.put("hasSavedViewport", true)
        obj.put("viewportPanX", slot.viewportPanX.toDouble())
        obj.put("viewportPanY", slot.viewportPanY.toDouble())
        obj.put("viewportZoom", slot.viewportZoom.toDouble())
      }
      obj.put("updatedAtMs", slot.updatedAtMs)
      val strokesArr = JSONArray()
      slot.strokes.forEach { stroke ->
        strokesArr.put(FreeCanvasDcfCodec.encodeStrokeToJson(stroke))
      }
      obj.put("strokes", strokesArr)
      val textArr = JSONArray()
      slot.textItems.forEach { item ->
        textArr.put(FreeCanvasDcfCodec.encodeTextItemToJson(item))
      }
      obj.put("textElements", textArr)
      if (slot.imageItems.isNotEmpty()) {
        val imageArr = JSONArray()
        slot.imageItems.forEach { img ->
          imageArr.put(FreeCanvasDcfCodec.encodeImageItemToJson(img))
        }
        obj.put("imageElements", imageArr)
      }
      if (slot.bookmarks.isNotEmpty()) {
        val bookmarksArr = JSONArray()
        slot.bookmarks.forEach { bm ->
          bookmarksArr.put(
            JSONObject().apply {
              put("id", bm.id)
              put("pageNumber", bm.pageNumber)
              put("name", bm.name)
              if (bm.isCoordinate) {
                put("isCoordinate", true)
                put("coordX", bm.coordX)
                put("coordY", bm.coordY)
              }
            }
          )
        }
        obj.put("bookmarks", bookmarksArr)
      }
      slot.schemaMetadataJson?.let { rawMeta ->
        runCatching { JSONObject(rawMeta) }.getOrNull()?.let { meta ->
          val keys = meta.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            obj.put(k, meta.get(k))
          }
        }
      }
      arr.put(obj)
    }
    return arr.toString()
  }

  internal data class ParsedSaveSlotResult(
    val slot: FreeCanvasSaveSlot,
    val maxSlotId: Long,
    val maxStrokeId: Long,
    val maxTextId: Long,
    val maxImageId: Long,
    val maxZOrder: Long,
  )

  private fun parseSingleSaveSlot(obj: JSONObject, index: Int): ParsedSaveSlotResult {
    val slotId = obj.optLong("id", (index + 1).toLong())
    var maxStrokeId = 0L
    var maxTextId = 0L
    var maxImageId = 0L
    val name = obj.optString("name", "Save ${index + 1}").ifBlank { "Save ${index + 1}" }
    val lightBg =
      if (obj.has("lightBg")) Color(obj.getInt("lightBg"))
      else FreeCanvasBackgroundPresets.defaultLightColor
    val darkBg =
      if (obj.has("darkBg")) Color(obj.getInt("darkBg"))
      else FreeCanvasBackgroundPresets.defaultDarkColor
    val overrideBg =
      if (obj.has("overrideBg") && !obj.isNull("overrideBg")) {
        Color(obj.getInt("overrideBg"))
      } else null
    val decoration =
      runCatching {
        FreeCanvasPageDecoration.valueOf(obj.optString("decoration", "BLANK"))
      }.getOrDefault(FreeCanvasPageDecoration.BLANK)
    val decorationType =
      runCatching {
        FreeCanvasPageDecorationType.valueOf(obj.optString("decorationType", "SOLID"))
      }.getOrDefault(FreeCanvasPageDecorationType.SOLID)
    val updatedAtMs = obj.optLong("updatedAtMs", 0L)
    val hasSavedBg = obj.optBoolean("hasSavedBg", true)
    val rawHasSavedViewport = obj.optBoolean("hasSavedViewport", false)
    val rawVpPanX = obj.optDouble("viewportPanX", 0.0).toFloat()
    val rawVpPanY = obj.optDouble("viewportPanY", 0.0).toFloat()
    val rawVpZoom = obj.optDouble("viewportZoom", 1.0).toFloat()
    val validViewport =
      rawHasSavedViewport &&
        rawVpPanX.isFinite() &&
        rawVpPanY.isFinite() &&
        rawVpZoom.isFinite() &&
        rawVpZoom > 0f
    val parsedStrokes =
      FreeCanvasDcfCodec.decodeStrokesArray(obj.optJSONArray("strokes")) { rawStrokeId ->
        if (rawStrokeId > maxStrokeId) maxStrokeId = rawStrokeId
        rawStrokeId
      }
    val parsedTextItems =
      FreeCanvasDcfCodec.decodeTextItemsArray(obj.optJSONArray("textElements")) { rawTextId ->
        if (rawTextId > maxTextId) maxTextId = rawTextId
        rawTextId
      }
    val parsedImageItems =
      FreeCanvasDcfCodec.decodeImageItemsArray(obj.optJSONArray("imageElements")) { rawImageId ->
        if (rawImageId > maxImageId) maxImageId = rawImageId
        rawImageId
      }
    val (normalizedSlotStrokes, normalizedSlotTexts, normalizedSlotImages) =
      FreeCanvasDcfCodec.normalizeInterleavedZOrdersAll(
        parsedStrokes,
        parsedTextItems,
        parsedImageItems,
      )
    val maxZOrder =
      maxOf(
        normalizedSlotStrokes.maxOfOrNull { it.zOrder } ?: 0L,
        normalizedSlotTexts.maxOfOrNull { it.zOrder } ?: 0L,
        normalizedSlotImages.maxOfOrNull { it.zOrder } ?: 0L,
      )
    val futureMeta = FreeCanvasDcfCodec.extractFutureSchemaMetadata(obj)
    val parsedBookmarks =
      obj.optJSONArray("bookmarks")?.let { bmArr ->
        val bms = ArrayList<FreeCanvasBookmark>(bmArr.length())
        for (b in 0 until bmArr.length()) {
          val bObj = bmArr.optJSONObject(b) ?: continue
          val bmPage = bObj.optInt("pageNumber", 0).coerceAtLeast(1)
          val bmId = bObj.optLong("id", (b + 1).toLong())
          val isCoord = bObj.optBoolean("isCoordinate", false)
          val coordX = bObj.optInt("coordX", 0)
          val coordY = bObj.optInt("coordY", 0)
          val fallbackName = if (isCoord) "($coordX,$coordY)" else "Page $bmPage"
          val bmName = bObj.optString("name", fallbackName).ifBlank { fallbackName }
          bms.add(
            FreeCanvasBookmark(
              id = bmId,
              pageNumber = bmPage,
              name = bmName,
              isCoordinate = isCoord,
              coordX = coordX,
              coordY = coordY,
            )
          )
        }
        bms
      } ?: emptyList()
    val rawSlot =
      FreeCanvasSaveSlot(
        id = slotId,
        name = name,
        strokes = normalizedSlotStrokes,
        textItems = normalizedSlotTexts,
        imageItems = normalizedSlotImages,
        lightBackgroundColor = lightBg,
        darkBackgroundColor = darkBg,
        activeBackgroundOverride = overrideBg,
        pageDecoration = decoration,
        pageDecorationType = decorationType,
        hasSavedBackground = hasSavedBg,
        hasSavedViewport = validViewport,
        viewportPanX = if (validViewport) rawVpPanX else 0f,
        viewportPanY = if (validViewport) rawVpPanY else 0f,
        viewportZoom = if (validViewport) rawVpZoom else 1f,
        updatedAtMs = updatedAtMs,
        schemaMetadataJson = futureMeta,
        bookmarks = parsedBookmarks,
      )
    val migratedSlot = migrateLegacyCanvasSlotToInfinite(rawSlot)
    return ParsedSaveSlotResult(
      slot = migratedSlot,
      maxSlotId = slotId,
      maxStrokeId = maxStrokeId,
      maxTextId = maxTextId,
      maxImageId = maxImageId,
      maxZOrder = maxZOrder,
    )
  }

  private fun applyParsedSlotResults(
    parsed: List<ParsedSaveSlotResult>,
    onSlotIdObserved: (Long) -> Unit,
    onStrokeIdObserved: (Long) -> Unit,
    onTextIdObserved: (Long) -> Unit,
    onImageIdObserved: (Long) -> Unit = {},
    onZOrderSync: (List<DrawingStroke>, List<FreeCanvasTextItem>, List<FreeCanvasImageItem>) -> Unit,
  ): List<FreeCanvasSaveSlot> {
    var maxSlotId = Long.MIN_VALUE
    var maxStrokeId = Long.MIN_VALUE
    var maxTextId = Long.MIN_VALUE
    var maxImageId = Long.MIN_VALUE
    val slots = ArrayList<FreeCanvasSaveSlot>(parsed.size)
    parsed.forEach { entry ->
      if (entry.maxSlotId > maxSlotId) maxSlotId = entry.maxSlotId
      if (entry.maxStrokeId > maxStrokeId) maxStrokeId = entry.maxStrokeId
      if (entry.maxTextId > maxTextId) maxTextId = entry.maxTextId
      if (entry.maxImageId > maxImageId) maxImageId = entry.maxImageId
      slots.add(entry.slot)
    }
    if (maxSlotId != Long.MIN_VALUE) onSlotIdObserved(maxSlotId)
    if (maxStrokeId > 0L) onStrokeIdObserved(maxStrokeId)
    if (maxTextId > 0L) onTextIdObserved(maxTextId)
    if (maxImageId > 0L) onImageIdObserved(maxImageId)
    parsed.maxByOrNull { it.maxZOrder }?.let { top ->
      if (top.maxZOrder > 0L) {
        onZOrderSync(top.slot.strokes, top.slot.textItems, top.slot.imageItems)
      }
    }
    return slots
  }

  suspend fun parseSaveSlotsJsonParallel(
    raw: String?,
    onSlotIdObserved: (Long) -> Unit,
    onStrokeIdObserved: (Long) -> Unit,
    onTextIdObserved: (Long) -> Unit,
    onImageIdObserved: (Long) -> Unit = {},
    onZOrderSync: (List<DrawingStroke>, List<FreeCanvasTextItem>, List<FreeCanvasImageItem>) -> Unit,
  ): List<FreeCanvasSaveSlot> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val parsed =
        withContext(Dispatchers.Default) {
          val arr = JSONArray(raw)
          val count = arr.length()
          if (count == 0) return@withContext emptyList()
          if (count == 1) {
            val obj = arr.optJSONObject(0) ?: return@withContext emptyList()
            return@withContext listOf(parseSingleSaveSlot(obj, 0))
          }
          val slotObjects =
            ArrayList<Pair<Int, JSONObject>>(count).apply {
              for (i in 0 until count) {
                arr.optJSONObject(i)?.let { add(i to it) }
              }
            }
          coroutineScope {
            slotObjects
              .map { (index, obj) ->
                async(Dispatchers.Default) { parseSingleSaveSlot(obj, index) }
              }
              .awaitAll()
          }
        }
      applyParsedSlotResults(
        parsed = parsed,
        onSlotIdObserved = onSlotIdObserved,
        onStrokeIdObserved = onStrokeIdObserved,
        onTextIdObserved = onTextIdObserved,
        onImageIdObserved = onImageIdObserved,
        onZOrderSync = onZOrderSync,
      )
    }.getOrDefault(emptyList())
  }

  fun parseSaveSlotsJson(
    raw: String?,
    onSlotIdObserved: (Long) -> Unit,
    onStrokeIdObserved: (Long) -> Unit,
    onTextIdObserved: (Long) -> Unit,
    onImageIdObserved: (Long) -> Unit = {},
    onZOrderSync: (List<DrawingStroke>, List<FreeCanvasTextItem>, List<FreeCanvasImageItem>) -> Unit,
  ): List<FreeCanvasSaveSlot> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      val parsed = ArrayList<ParsedSaveSlotResult>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        parsed.add(parseSingleSaveSlot(obj, i))
      }
      applyParsedSlotResults(
        parsed = parsed,
        onSlotIdObserved = onSlotIdObserved,
        onStrokeIdObserved = onStrokeIdObserved,
        onTextIdObserved = onTextIdObserved,
        onImageIdObserved = onImageIdObserved,
        onZOrderSync = onZOrderSync,
      )
    }.getOrDefault(emptyList())
  }
}
