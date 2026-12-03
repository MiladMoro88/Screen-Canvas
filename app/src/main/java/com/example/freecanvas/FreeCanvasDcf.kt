package com.example.freecanvas

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.BuildConfig
import com.example.drawing.CanvasPalette
import com.example.drawing.DrawingStroke
import com.example.drawing.DrawingTool
import org.json.JSONArray
import org.json.JSONObject

const val DCF_FILE_EXTENSION = "dcf"
const val DCF_MIME_TYPE = "application/vnd.screencanvas.dcf"
const val DCF_FORMAT_ID = "screen_canvas_dcf"
const val DCF_SCHEMA_VERSION = 1

data class FreeCanvasDcfSlotPayload(
  val name: String,
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem> = emptyList(),
  val lightBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultLightColor,
  val darkBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultDarkColor,
  val activeBackgroundOverride: Color? = null,
  val pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BLANK,
  val pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  val hasSavedBackground: Boolean = true,
  val updatedAtMs: Long = 0L,
  val schemaMetadataJson: String? = null,
) {
  fun toSaveSlot(id: Long = 0L): FreeCanvasSaveSlot =
    FreeCanvasSaveSlot(
      id = id,
      name = name,
      strokes = strokes,
      textItems = textItems,
      lightBackgroundColor = lightBackgroundColor,
      darkBackgroundColor = darkBackgroundColor,
      activeBackgroundOverride = activeBackgroundOverride,
      pageDecoration = pageDecoration,
      pageDecorationType = pageDecorationType,
      hasSavedBackground = hasSavedBackground,
      updatedAtMs = updatedAtMs,
      schemaMetadataJson = schemaMetadataJson,
    )
}

object FreeCanvasDcfCodec {

  fun encodeStrokeToJson(stroke: DrawingStroke): JSONObject {
    val sObj = JSONObject()
    sObj.put("id", stroke.id)
    sObj.put("color", stroke.color.toArgb())
    sObj.put("width", stroke.strokeWidthPx.toDouble())
    sObj.put("tool", stroke.tool.name)
    sObj.put("sharp", stroke.useSharpSegments)
    if (stroke.isFilled) {
      sObj.put("filled", true)
    }
    sObj.put("hlGroup", stroke.highlightGroupId)
    if (stroke.zOrder > 0L) {
      sObj.put("zOrder", stroke.zOrder)
    }
    val ptsArr = JSONArray()
    stroke.points.forEach { pt ->
      val pObj = JSONArray()
      pObj.put(pt.x.toDouble())
      pObj.put(pt.y.toDouble())
      ptsArr.put(pObj)
    }
    sObj.put("points", ptsArr)
    return sObj
  }

  fun decodeStrokesArray(
    strokesArr: JSONArray?,
    onAllocateStrokeId: (parsedId: Long) -> Long = { it },
  ): List<DrawingStroke> {
    if (strokesArr == null) return emptyList()
    val parsedStrokes = ArrayList<DrawingStroke>(strokesArr.length())
    for (j in 0 until strokesArr.length()) {
      val sObj = strokesArr.optJSONObject(j) ?: continue
      val rawStrokeId = sObj.optLong("id", (j + 1).toLong())
      val strokeId = onAllocateStrokeId(rawStrokeId)
      val color = Color(sObj.optInt("color", CanvasPalette.defaultColor.toArgb()))
      val width = sObj.optDouble("width", 15.0).toFloat()
      val tool =
        runCatching { DrawingTool.valueOf(sObj.optString("tool", "BRUSH")) }
          .getOrDefault(DrawingTool.BRUSH)
      val sharp = sObj.optBoolean("sharp", false)
      val isFilled = sObj.optBoolean("filled", false)
      val hlGroup = sObj.optLong("hlGroup", 0L)
      val zOrder = sObj.optLong("zOrder", 0L).coerceAtLeast(0L)
      val ptsArr = sObj.optJSONArray("points") ?: JSONArray()
      val pts = ArrayList<Offset>(ptsArr.length())
      for (p in 0 until ptsArr.length()) {
        val pair = ptsArr.optJSONArray(p) ?: continue
        val x = pair.optDouble(0, 0.0).toFloat()
        val y = pair.optDouble(1, 0.0).toFloat()
        if (x.isFinite() && y.isFinite()) {
          pts.add(Offset(x, y))
        }
      }
      if (pts.isNotEmpty()) {
        parsedStrokes.add(
          DrawingStroke(
            id = strokeId,
            points = pts,
            color = color,
            strokeWidthPx = width,
            tool = tool,
            useSharpSegments = sharp,
            highlightGroupId = hlGroup,
            zOrder = zOrder,
            isFilled = isFilled,
          )
        )
      }
    }
    return parsedStrokes
  }

  fun encodeTextItemToJson(item: FreeCanvasTextItem): JSONObject {
    val tObj = JSONObject()
    tObj.put("id", item.id)
    tObj.put("text", item.text)
    tObj.put("cx", item.centerX.toDouble())
    tObj.put("cy", item.centerY.toDouble())
    tObj.put("fontSizeWorld", item.fontSizeWorld.toDouble())
    tObj.put("colorIndex", item.colorIndex)
    item.customColorArgb?.let { tObj.put("customColorArgb", it) }
    tObj.put("rotationDeg", item.rotationDegrees.toDouble())
    tObj.put("fontId", item.effectiveFontId)
    if (item.isBold) tObj.put("bold", true)
    if (item.isItalic) tObj.put("italic", true)
    if (item.isUnderline) tObj.put("underline", true)
    if (item.isStrikethrough) tObj.put("strikethrough", true)
    if (item.zOrder > 0L) {
      tObj.put("zOrder", item.zOrder)
    }
    return tObj
  }

  fun decodeTextItemsArray(
    textArr: JSONArray?,
    onAllocateTextId: (parsedId: Long) -> Long = { it },
  ): List<FreeCanvasTextItem> {
    if (textArr == null) return emptyList()
    val parsed = ArrayList<FreeCanvasTextItem>(textArr.length())
    for (i in 0 until textArr.length()) {
      val tObj = textArr.optJSONObject(i) ?: continue
      val rawId = tObj.optLong("id", (i + 1).toLong())
      val id = onAllocateTextId(rawId)
      val text = tObj.optString("text", "")
      val cx = tObj.optDouble("cx", FREE_CANVAS_WORLD_WIDTH * 0.5).toFloat()
      val cy = tObj.optDouble("cy", FREE_CANVAS_WORLD_HEIGHT * 0.5).toFloat()
      val fontSizeWorld =
        tObj.optDouble("fontSizeWorld", FreeCanvasTextPalette.DEFAULT_FONT_SIZE_WORLD.toDouble())
          .toFloat()
          .coerceIn(
            FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD,
            FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD,
          )
      val colorIndex =
        tObj.optInt("colorIndex", 0).coerceIn(0, FreeCanvasTextPalette.defaultPaletteColors.lastIndex)
      val customColorArgb =
        if (tObj.has("customColorArgb") && !tObj.isNull("customColorArgb")) {
          tObj.getInt("customColorArgb")
        } else {
          null
        }
      val rotationDeg = tObj.optDouble("rotationDeg", 0.0).toFloat()
      val rawFontId = tObj.optString("fontId", "")
      val isImportedFont = rawFontId.startsWith(IMPORTED_FONT_ID_PREFIX)
      val fontOption =
        if (isImportedFont) FreeCanvasFontOption.SYSTEM_FONT
        else FreeCanvasFontOption.fromId(rawFontId)
      val customFontId = if (isImportedFont) rawFontId else null
      val isBold = tObj.optBoolean("bold", false)
      val isItalic = tObj.optBoolean("italic", false)
      val isUnderline = tObj.optBoolean("underline", false)
      val isStrikethrough = tObj.optBoolean("strikethrough", false)
      val zOrder = tObj.optLong("zOrder", 0L).coerceAtLeast(0L)
      if (cx.isFinite() && cy.isFinite() && fontSizeWorld.isFinite()) {
        parsed.add(
          FreeCanvasTextItem(
            id = id,
            text = text,
            centerX = cx,
            centerY = cy,
            fontSizeWorld = fontSizeWorld,
            colorIndex = colorIndex,
            customColorArgb = customColorArgb,
            rotationDegrees = if (rotationDeg.isFinite()) rotationDeg else 0f,
            fontOption = fontOption,
            customFontId = customFontId,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            isStrikethrough = isStrikethrough,
            zOrder = zOrder,
          )
        )
      }
    }
    return parsed
  }

  fun normalizeInterleavedZOrders(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
  ): Pair<List<DrawingStroke>, List<FreeCanvasTextItem>> {
    val allPositive = strokes.all { it.zOrder > 0L } && textItems.all { it.zOrder > 0L }
    if (allPositive) return strokes to textItems
    var cursor = maxOf(strokes.maxOfOrNull { it.zOrder } ?: 0L, textItems.maxOfOrNull { it.zOrder } ?: 0L)
    if (cursor < 0L) cursor = 0L
    val normalizedStrokes =
      strokes.map { s ->
        if (s.zOrder > 0L) s else s.copy(zOrder = ++cursor)
      }
    val normalizedTexts =
      textItems.map { t ->
        if (t.zOrder > 0L) t else t.copy(zOrder = ++cursor)
      }
    return normalizedStrokes to normalizedTexts
  }

  fun encodeDcf(
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
  ): String {
    val root = JSONObject()
    root.put("format", DCF_FORMAT_ID)
    root.put("schemaVersion", DCF_SCHEMA_VERSION)
    root.put("appVersionName", BuildConfig.VERSION_NAME)
    root.put("exportedAtMs", exportedAtMs)

    val slotObj = JSONObject()
    slotObj.put("name", slot.name)
    slotObj.put("lightBg", slot.lightBackgroundColor.toArgb())
    slotObj.put("darkBg", slot.darkBackgroundColor.toArgb())
    slot.activeBackgroundOverride?.let { slotObj.put("overrideBg", it.toArgb()) }
    slotObj.put("decoration", slot.pageDecoration.name)
    slotObj.put("decorationType", slot.pageDecorationType.name)
    slotObj.put("hasSavedBg", slot.hasSavedBackground)
    slotObj.put("updatedAtMs", slot.updatedAtMs)
    slotObj.put("worldWidth", FREE_CANVAS_WORLD_WIDTH.toDouble())
    slotObj.put("worldHeight", FREE_CANVAS_WORLD_HEIGHT.toDouble())
    slotObj.put("layoutMode", "free_canvas")

    val strokesArr = JSONArray()
    slot.strokes.forEach { stroke -> strokesArr.put(encodeStrokeToJson(stroke)) }
    slotObj.put("strokes", strokesArr)

    val preservedMeta =
      slot.schemaMetadataJson?.let { raw -> runCatching { JSONObject(raw) }.getOrNull() }
    val textElements = JSONArray()
    slot.textItems.forEach { item -> textElements.put(encodeTextItemToJson(item)) }
    slotObj.put("textElements", textElements)

    val pagesArr =
      preservedMeta?.optJSONArray("pages")?.takeIf { it.length() > 0 }
        ?: JSONArray().apply {
          put(
            JSONObject().apply {
              put("pageIndex", 0)
              put("width", FREE_CANVAS_WORLD_WIDTH.toDouble())
              put("height", FREE_CANVAS_WORLD_HEIGHT.toDouble())
              put("decoration", slot.pageDecoration.name)
              put("decorationType", slot.pageDecorationType.name)
              put("lightBg", slot.lightBackgroundColor.toArgb())
              put("darkBg", slot.darkBackgroundColor.toArgb())
              slot.activeBackgroundOverride?.let { put("overrideBg", it.toArgb()) }
              put("strokes", JSONArray(strokesArr.toString()))
              put("textElements", JSONArray(textElements.toString()))
            }
          )
        }
    slotObj.put("pages", pagesArr)

    if (preservedMeta != null && preservedMeta.has("pdfLayout") && !preservedMeta.isNull("pdfLayout")) {
      slotObj.put("pdfLayout", preservedMeta.get("pdfLayout"))
    }
    if (preservedMeta != null && preservedMeta.has("extensions") && !preservedMeta.isNull("extensions")) {
      slotObj.put("extensions", preservedMeta.get("extensions"))
    }

    root.put("slot", slotObj)
    return root.toString()
  }

  fun decodeDcf(
    rawJson: String,
    fallbackSlotName: String? = null,
  ): FreeCanvasDcfSlotPayload? {
    if (rawJson.isBlank()) return null
    return runCatching {
      val root = JSONObject(rawJson)
      if (root.optString("format", "") != DCF_FORMAT_ID) return null
      val schemaVersion = root.optInt("schemaVersion", 0)
      if (schemaVersion < 1) return null

      val slotObj = root.optJSONObject("slot") ?: return null
      val preferredFileName = fallbackSlotName?.trim()?.takeIf { it.isNotEmpty() }
      val internalName = slotObj.optString("name", "").trim().takeIf { it.isNotEmpty() }
      val resolvedName = preferredFileName ?: internalName ?: "Canvas"

      val lightBg =
        if (slotObj.has("lightBg")) Color(slotObj.getInt("lightBg"))
        else FreeCanvasBackgroundPresets.defaultLightColor
      val darkBg =
        if (slotObj.has("darkBg")) Color(slotObj.getInt("darkBg"))
        else FreeCanvasBackgroundPresets.defaultDarkColor
      val overrideBg =
        if (slotObj.has("overrideBg") && !slotObj.isNull("overrideBg")) {
          Color(slotObj.getInt("overrideBg"))
        } else {
          null
        }
      val decoration =
        runCatching {
          FreeCanvasPageDecoration.valueOf(slotObj.optString("decoration", "BLANK"))
        }.getOrDefault(FreeCanvasPageDecoration.BLANK)
      val decorationType =
        runCatching {
          FreeCanvasPageDecorationType.valueOf(slotObj.optString("decorationType", "SOLID"))
        }.getOrDefault(FreeCanvasPageDecorationType.SOLID)
      val hasSavedBg = slotObj.optBoolean("hasSavedBg", true)
      val updatedAtMs = slotObj.optLong("updatedAtMs", System.currentTimeMillis())

      val topStrokes = decodeStrokesArray(slotObj.optJSONArray("strokes"))
      val pagesArr = slotObj.optJSONArray("pages")
      val resolvedStrokes =
        if (topStrokes.isNotEmpty()) {
          topStrokes
        } else {
          val firstPage = pagesArr?.optJSONObject(0)
          decodeStrokesArray(firstPage?.optJSONArray("strokes"))
        }

      val topTextItems = decodeTextItemsArray(slotObj.optJSONArray("textElements"))
      val resolvedTextItems =
        if (topTextItems.isNotEmpty()) {
          topTextItems
        } else {
          val firstPage = pagesArr?.optJSONObject(0)
          decodeTextItemsArray(firstPage?.optJSONArray("textElements"))
        }

      val (normalizedStrokes, normalizedTexts) =
        normalizeInterleavedZOrders(resolvedStrokes, resolvedTextItems)

      // Preserve any future sections (multi-page data, PDF layout, layoutMode, extensions)
      val futureMeta = extractFutureSchemaMetadata(slotObj)

      FreeCanvasDcfSlotPayload(
        name = resolvedName,
        strokes = normalizedStrokes,
        textItems = normalizedTexts,
        lightBackgroundColor = lightBg,
        darkBackgroundColor = darkBg,
        activeBackgroundOverride = overrideBg,
        pageDecoration = decoration,
        pageDecorationType = decorationType,
        hasSavedBackground = hasSavedBg,
        updatedAtMs = updatedAtMs,
        schemaMetadataJson = futureMeta,
      )
    }.getOrNull()
  }

  internal fun extractFutureSchemaMetadata(slotObj: JSONObject): String? {
    val meta = JSONObject()
    val layoutMode = slotObj.optString("layoutMode", "free_canvas")
    if (layoutMode != "free_canvas") {
      meta.put("layoutMode", layoutMode)
    }
    val pages = slotObj.optJSONArray("pages")
    if (pages != null && pages.length() > 1) {
      meta.put("pages", pages)
    }
    if (slotObj.has("pdfLayout") && !slotObj.isNull("pdfLayout")) {
      meta.put("pdfLayout", slotObj.get("pdfLayout"))
    }
    if (slotObj.has("extensions") && !slotObj.isNull("extensions")) {
      meta.put("extensions", slotObj.get("extensions"))
    }
    return if (meta.length() > 0) meta.toString() else null
  }
}

fun sanitizeExportFileBaseName(rawName: String, fallback: String = "Canvas"): String {
  var cleaned = rawName.trim()
  if (cleaned.lowercase().endsWith(".$DCF_FILE_EXTENSION") && cleaned.length > 4) {
    cleaned = cleaned.dropLast(4).trim()
  }
  cleaned = cleaned.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
  cleaned = cleaned.replace(Regex("\\s+"), " ").trim().trim('.')
  return cleaned.ifEmpty { fallback }
}

fun stripDcfExtension(fileName: String): String {
  val baseSegment = fileName.substringAfterLast('/').substringAfterLast(':')
  val trimmed = baseSegment.trim()
  return if (trimmed.lowercase().endsWith(".$DCF_FILE_EXTENSION") && trimmed.length > 4) {
    trimmed.dropLast(4).trim()
  } else {
    trimmed
  }
}

fun extractUriDisplayBaseName(context: Context, uri: Uri): String? {
  val queriedName =
    runCatching {
      context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
  val rawName = queriedName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment
  return rawName?.let { stripDcfExtension(it).takeIf { stripped -> stripped.isNotBlank() } }
}

fun readAndDecodeDcfUri(context: Context, uri: Uri): FreeCanvasDcfSlotPayload? {
  val baseName = extractUriDisplayBaseName(context, uri)
  val rawText =
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        stream.bufferedReader(Charsets.UTF_8).readText()
      }
    }.getOrNull() ?: return null
  return FreeCanvasDcfCodec.decodeDcf(rawText, fallbackSlotName = baseName)
}
