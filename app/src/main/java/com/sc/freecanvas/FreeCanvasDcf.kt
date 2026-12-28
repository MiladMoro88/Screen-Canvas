package com.sc.freecanvas

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sc.BuildConfig
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

const val DCF_FILE_EXTENSION = "dcf"
const val DCF_MIME_TYPE = "application/vnd.screencanvas.dcf"
const val DCF_FORMAT_ID = "screen_canvas_dcf"
const val DCF_SCHEMA_VERSION = 1
const val DCF_METADATA_ENTRY_NAME = "metadata.xml"
const val DCF_BOOKMARKS_ENTRY_NAME = "bookmarks.xml"
const val DCF_XML_ENTRY_NAME = "modifications.xml"
const val DCF_ICON_ENTRY_NAME = "icon.png"
const val DCF_XML_VERSION = 2

data class EmbeddedDcfFontFile(
  val entryPath: String,
  val familyFolderName: String,
  val fileName: String,
  val bytes: ByteArray,
  val parsedFamilyId: String? = null,
  val parsedDisplayName: String? = null,
  val parsedRoleFileName: String? = null,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is EmbeddedDcfFontFile) return false
    return entryPath == other.entryPath &&
      familyFolderName == other.familyFolderName &&
      fileName == other.fileName &&
      (bytes contentEquals other.bytes) &&
      parsedFamilyId == other.parsedFamilyId &&
      parsedDisplayName == other.parsedDisplayName &&
      parsedRoleFileName == other.parsedRoleFileName
  }

  override fun hashCode(): Int {
    var result = entryPath.hashCode()
    result = 31 * result + familyFolderName.hashCode()
    result = 31 * result + fileName.hashCode()
    result = 31 * result + bytes.contentHashCode()
    result = 31 * result + (parsedFamilyId?.hashCode() ?: 0)
    result = 31 * result + (parsedDisplayName?.hashCode() ?: 0)
    result = 31 * result + (parsedRoleFileName?.hashCode() ?: 0)
    return result
  }
}

data class FreeCanvasDcfSlotPayload(
  val name: String,
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem> = emptyList(),
  val imageItems: List<FreeCanvasImageItem> = emptyList(),
  val lightBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultLightColor,
  val darkBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultDarkColor,
  val activeBackgroundOverride: Color? = null,
  val pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BLANK,
  val pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  val hasSavedBackground: Boolean = true,
  val hasSavedViewport: Boolean = false,
  val viewportPanX: Float = 0f,
  val viewportPanY: Float = 0f,
  val viewportZoom: Float = 1f,
  val updatedAtMs: Long = 0L,
  val schemaMetadataJson: String? = null,
  val bookmarks: List<FreeCanvasBookmark> = emptyList(),
  val embeddedPdfBytes: ByteArray? = null,
  val embeddedPdfTempFilePath: String? = null,
  val embeddedImages: Map<String, ByteArray> = emptyMap(),
) {
  fun toSaveSlot(id: Long = 0L): FreeCanvasSaveSlot =
    FreeCanvasSaveSlot(
      id = id,
      name = name,
      strokes = strokes,
      textItems = textItems,
      imageItems = imageItems,
      lightBackgroundColor = lightBackgroundColor,
      darkBackgroundColor = darkBackgroundColor,
      activeBackgroundOverride = activeBackgroundOverride,
      pageDecoration = pageDecoration,
      pageDecorationType = pageDecorationType,
      hasSavedBackground = hasSavedBackground,
      hasSavedViewport = hasSavedViewport,
      viewportPanX = viewportPanX,
      viewportPanY = viewportPanY,
      viewportZoom = viewportZoom,
      updatedAtMs = updatedAtMs,
      schemaMetadataJson = schemaMetadataJson,
      bookmarks = bookmarks,
    )

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is FreeCanvasDcfSlotPayload) return false
    return name == other.name &&
      strokes == other.strokes &&
      textItems == other.textItems &&
      imageItems == other.imageItems &&
      lightBackgroundColor == other.lightBackgroundColor &&
      darkBackgroundColor == other.darkBackgroundColor &&
      activeBackgroundOverride == other.activeBackgroundOverride &&
      pageDecoration == other.pageDecoration &&
      pageDecorationType == other.pageDecorationType &&
      hasSavedBackground == other.hasSavedBackground &&
      hasSavedViewport == other.hasSavedViewport &&
      viewportPanX == other.viewportPanX &&
      viewportPanY == other.viewportPanY &&
      viewportZoom == other.viewportZoom &&
      updatedAtMs == other.updatedAtMs &&
      schemaMetadataJson == other.schemaMetadataJson &&
      bookmarks == other.bookmarks &&
      (embeddedPdfBytes contentEquals other.embeddedPdfBytes) &&
      embeddedPdfTempFilePath == other.embeddedPdfTempFilePath &&
      embeddedImages.keys == other.embeddedImages.keys &&
      embeddedImages.all { (k, v) -> v contentEquals other.embeddedImages[k] }
  }

  override fun hashCode(): Int {
    var result = name.hashCode()
    result = 31 * result + strokes.hashCode()
    result = 31 * result + textItems.hashCode()
    result = 31 * result + imageItems.hashCode()
    result = 31 * result + lightBackgroundColor.hashCode()
    result = 31 * result + darkBackgroundColor.hashCode()
    result = 31 * result + (activeBackgroundOverride?.hashCode() ?: 0)
    result = 31 * result + pageDecoration.hashCode()
    result = 31 * result + pageDecorationType.hashCode()
    result = 31 * result + hasSavedBackground.hashCode()
    result = 31 * result + hasSavedViewport.hashCode()
    result = 31 * result + viewportPanX.hashCode()
    result = 31 * result + viewportPanY.hashCode()
    result = 31 * result + viewportZoom.hashCode()
    result = 31 * result + updatedAtMs.hashCode()
    result = 31 * result + (schemaMetadataJson?.hashCode() ?: 0)
    result = 31 * result + bookmarks.hashCode()
    result = 31 * result + (embeddedPdfBytes?.contentHashCode() ?: 0)
    result = 31 * result + (embeddedPdfTempFilePath?.hashCode() ?: 0)
    result = 31 * result + embeddedImages.size
    return result
  }
}

data class FreeCanvasDcfPackage(
  val payloads: List<FreeCanvasDcfSlotPayload>,
  val embeddedFonts: List<EmbeddedDcfFontFile> = emptyList(),
)

data class PendingDcfFontImport(
  val payloads: List<FreeCanvasDcfSlotPayload>,
  val embeddedFontsToInstall: List<EmbeddedDcfFontFile>,
  val missingFontNames: List<String>,
  val openFirst: Boolean,
)

internal fun migrateLegacyCanvasSlotToInfinite(slot: FreeCanvasSaveSlot): FreeCanvasSaveSlot {
  if (slot.isPdfDocument || slot.isPagedCanvas) return slot
  val metaObj =
    slot.schemaMetadataJson?.let { raw -> runCatching { JSONObject(raw) }.getOrNull() }
  if (metaObj?.optBoolean("migratedInfiniteOrigin", false) == true) return slot
  val dx = -LEGACY_CANVAS_HALF_SPAN
  val dy = -LEGACY_CANVAS_HALF_SPAN
  val shiftedStrokes =
    slot.strokes.map { stroke ->
      stroke.copy(points = stroke.points.map { pt -> Offset(pt.x + dx, pt.y + dy) })
    }
  val shiftedTexts =
    slot.textItems.map { item ->
      item.copy(centerX = item.centerX + dx, centerY = item.centerY + dy)
    }
  val shiftedImages =
    slot.imageItems.map { item ->
      item.copy(centerX = item.centerX + dx, centerY = item.centerY + dy)
    }
  val safeZoom =
    if (slot.viewportZoom.isFinite() && slot.viewportZoom > 0f) slot.viewportZoom
    else FREE_CANVAS_DEFAULT_ZOOM
  val scale = safeZoom * FREE_CANVAS_BASE_WORLD_SCALE
  val newPanX =
    if (slot.hasSavedViewport && slot.viewportPanX.isFinite()) slot.viewportPanX - dx * scale
    else slot.viewportPanX
  val newPanY =
    if (slot.hasSavedViewport && slot.viewportPanY.isFinite()) slot.viewportPanY - dy * scale
    else slot.viewportPanY
  val newMeta =
    buildCanvasSchemaMetadataJson(
      canvasType = FreeCanvasType.INFINITE,
      existingJson = slot.schemaMetadataJson,
      migratedInfiniteOrigin = true,
    )
  return slot.copy(
    strokes = shiftedStrokes,
    textItems = shiftedTexts,
    imageItems = shiftedImages,
    viewportPanX = newPanX,
    viewportPanY = newPanY,
    schemaMetadataJson = newMeta,
  )
}

internal fun migrateLegacyDcfPayloadToInfinite(
  payload: FreeCanvasDcfSlotPayload,
): FreeCanvasDcfSlotPayload {
  val originalSlot = payload.toSaveSlot()
  val migrated = migrateLegacyCanvasSlotToInfinite(originalSlot)
  if (migrated === originalSlot) return payload
  return payload.copy(
    strokes = migrated.strokes,
    textItems = migrated.textItems,
    imageItems = migrated.imageItems,
    viewportPanX = migrated.viewportPanX,
    viewportPanY = migrated.viewportPanY,
    schemaMetadataJson = migrated.schemaMetadataJson,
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
    if (item.checkboxEveryLine) tObj.put("checkboxEveryLine", true)
    if (item.checkedLineIndices.isNotEmpty()) {
      val checkedArr = JSONArray()
      item.checkedLineIndices.sorted().forEach { idx ->
        if (idx >= 0) checkedArr.put(idx)
      }
      tObj.put("checkedLines", checkedArr)
    }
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
      val checkboxEveryLine = tObj.optBoolean("checkboxEveryLine", false)
      val checkedLines = HashSet<Int>()
      tObj.optJSONArray("checkedLines")?.let { arr ->
        for (j in 0 until arr.length()) {
          val idx = arr.optInt(j, -1)
          if (idx >= 0) checkedLines.add(idx)
        }
      }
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
            checkboxEveryLine = checkboxEveryLine,
            checkedLineIndices = checkedLines,
            zOrder = zOrder,
          )
        )
      }
    }
    return parsed
  }

  fun encodeImageItemToJson(item: FreeCanvasImageItem): JSONObject {
    val crop = item.sanitizedCrop()
    return JSONObject().apply {
      put("id", item.id)
      put("fileId", FreeCanvasImageStorage.sanitizeFileId(item.imageFileId))
      put("cx", item.centerX.toDouble())
      put("cy", item.centerY.toDouble())
      put("widthWorld", item.safeWidthWorld.toDouble())
      put("heightWorld", item.safeHeightWorld.toDouble())
      if (crop.left > 0f) put("cropLeft", crop.left.toDouble())
      if (crop.top > 0f) put("cropTop", crop.top.toDouble())
      if (crop.right > 0f) put("cropRight", crop.right.toDouble())
      if (crop.bottom > 0f) put("cropBottom", crop.bottom.toDouble())
      put("rotationDeg", item.rotationDegrees.toDouble())
      put("roundedCorners", item.roundedCorners)
      if (item.zOrder > 0L) put("zOrder", item.zOrder)
    }
  }

  fun decodeImageItemsArray(
    imagesArr: JSONArray?,
    onAllocateImageId: (parsedId: Long) -> Long = { it },
  ): List<FreeCanvasImageItem> {
    if (imagesArr == null) return emptyList()
    val parsed = ArrayList<FreeCanvasImageItem>(imagesArr.length())
    for (i in 0 until imagesArr.length()) {
      val obj = imagesArr.optJSONObject(i) ?: continue
      val rawFileId = obj.optString("fileId", "").trim()
      if (rawFileId.isBlank()) continue
      val rawId = obj.optLong("id", (i + 1).toLong())
      val id = onAllocateImageId(rawId)
      val cx = obj.optDouble("cx", FREE_CANVAS_WORLD_WIDTH * 0.5).toFloat()
      val cy = obj.optDouble("cy", FREE_CANVAS_WORLD_HEIGHT * 0.5).toFloat()
      val widthWorld = obj.optDouble("widthWorld", 320.0).toFloat()
      val heightWorld = obj.optDouble("heightWorld", 240.0).toFloat()
      val cropLeft = obj.optDouble("cropLeft", 0.0).toFloat()
      val cropTop = obj.optDouble("cropTop", 0.0).toFloat()
      val cropRight = obj.optDouble("cropRight", 0.0).toFloat()
      val cropBottom = obj.optDouble("cropBottom", 0.0).toFloat()
      val rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat()
      val roundedCorners = obj.optBoolean("roundedCorners", true)
      val zOrder = obj.optLong("zOrder", 0L).coerceAtLeast(0L)
      if (cx.isFinite() && cy.isFinite() && widthWorld.isFinite() && heightWorld.isFinite()) {
        val crop = FreeCanvasImageItem.sanitizeImageCrop(cropLeft, cropTop, cropRight, cropBottom)
        parsed.add(
          FreeCanvasImageItem(
            id = id,
            imageFileId = FreeCanvasImageStorage.sanitizeFileId(rawFileId),
            centerX = cx,
            centerY = cy,
            widthWorld =
              widthWorld.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE),
            heightWorld =
              heightWorld.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE),
            cropLeft = crop.left,
            cropTop = crop.top,
            cropRight = crop.right,
            cropBottom = crop.bottom,
            rotationDegrees = if (rotationDeg.isFinite()) rotationDeg else 0f,
            roundedCorners = roundedCorners,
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
    val (ns, nt, _) = normalizeInterleavedZOrdersAll(strokes, textItems, emptyList())
    return ns to nt
  }

  fun normalizeInterleavedZOrdersAll(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
    imageItems: List<FreeCanvasImageItem>,
  ): Triple<List<DrawingStroke>, List<FreeCanvasTextItem>, List<FreeCanvasImageItem>> {
    val allPositive =
      strokes.all { it.zOrder > 0L } &&
        textItems.all { it.zOrder > 0L } &&
        imageItems.all { it.zOrder > 0L }
    if (allPositive) return Triple(strokes, textItems, imageItems)
    var cursor =
      maxOf(
        strokes.maxOfOrNull { it.zOrder } ?: 0L,
        textItems.maxOfOrNull { it.zOrder } ?: 0L,
        imageItems.maxOfOrNull { it.zOrder } ?: 0L,
      )
    if (cursor < 0L) cursor = 0L
    val normalizedStrokes =
      strokes.map { s -> if (s.zOrder > 0L) s else s.copy(zOrder = ++cursor) }
    val normalizedTexts =
      textItems.map { t -> if (t.zOrder > 0L) t else t.copy(zOrder = ++cursor) }
    val normalizedImages =
      imageItems.map { img -> if (img.zOrder > 0L) img else img.copy(zOrder = ++cursor) }
    return Triple(normalizedStrokes, normalizedTexts, normalizedImages)
  }

  fun encodeDcfMetadataXml(
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
  ): String {
    val preservedMeta =
      slot.schemaMetadataJson?.let { raw -> runCatching { JSONObject(raw) }.getOrNull() }
    val parsedPdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
    val parsedPagedLayout =
      if (parsedPdfDoc == null) FreeCanvasPagedLayout.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
      else null
    val worldWidth =
      parsedPdfDoc?.totalWidth ?: parsedPagedLayout?.pageWidth ?: FREE_CANVAS_WORLD_WIDTH
    val worldHeight =
      parsedPdfDoc?.totalHeight
        ?: parsedPagedLayout?.canonicalTotalHeight
        ?: FREE_CANVAS_WORLD_HEIGHT
    val canvasTypeWire =
      when {
        parsedPdfDoc != null -> null
        parsedPagedLayout != null -> FreeCanvasType.PAGED.wireName
        else -> FreeCanvasType.INFINITE.wireName
      }
    val migratedInfiniteOrigin =
      if (parsedPdfDoc == null && parsedPagedLayout == null) {
        preservedMeta?.optBoolean("migratedInfiniteOrigin", true) ?: true
      } else {
        false
      }
    val layoutMode =
      when {
        parsedPdfDoc != null ->
          preservedMeta?.optString("layoutMode", "")?.takeIf { it.isNotBlank() } ?: "pdf_canvas"
        parsedPagedLayout != null -> "paged_canvas"
        else -> "infinite_canvas"
      }
    val safeZoom = if (slot.viewportZoom.isFinite() && slot.viewportZoom > 0f) slot.viewportZoom else 1f
    val safePanX = if (slot.viewportPanX.isFinite()) slot.viewportPanX else 0f
    val safePanY = if (slot.viewportPanY.isFinite()) slot.viewportPanY else 0f

    return buildString(2048) {
      append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
      append("<metadata")
      appendAttr("version", DCF_XML_VERSION.toString())
      appendAttr("format", DCF_FORMAT_ID)
      appendAttr("appVersionName", BuildConfig.VERSION_NAME)
      appendAttr("exportedAtMs", exportedAtMs.toString())
      append(">\n")

      append("  <slot")
      appendAttr("name", slot.name)
      appendAttr("lightBg", slot.lightBackgroundColor.toArgb().toString())
      appendAttr("darkBg", slot.darkBackgroundColor.toArgb().toString())
      slot.activeBackgroundOverride?.let { appendAttr("overrideBg", it.toArgb().toString()) }
      appendAttr("decoration", slot.pageDecoration.name)
      appendAttr("decorationType", slot.pageDecorationType.name)
      appendAttr("hasSavedBg", slot.hasSavedBackground.toString())
      appendAttr("updatedAtMs", slot.updatedAtMs.toString())
      appendAttr("worldWidth", worldWidth.toString())
      appendAttr("worldHeight", worldHeight.toString())
      appendAttr("layoutMode", layoutMode)
      canvasTypeWire?.let { appendAttr("canvasType", it) }
      if (parsedPdfDoc == null && parsedPagedLayout == null) {
        appendAttr("migratedInfiniteOrigin", migratedInfiniteOrigin.toString())
      }
      append(">\n")

      append("    <viewport")
      appendAttr("saved", slot.hasSavedViewport.toString())
      appendAttr("panX", safePanX.toString())
      appendAttr("panY", safePanY.toString())
      appendAttr("zoom", safeZoom.toString())
      append(" />\n")

      if (parsedPagedLayout != null) {
        append("    <pagedLayout")
        appendAttr("preset", parsedPagedLayout.preset.name)
        appendAttr("rotated", parsedPagedLayout.rotated.toString())
        appendAttr("pageCount", parsedPagedLayout.safePageCount.toString())
        appendAttr("pageWidth", parsedPagedLayout.pageWidth.toString())
        appendAttr("pageHeight", parsedPagedLayout.pageHeight.toString())
        append(" />\n")
        append("    <pages>\n")
        for (idx in 0 until parsedPagedLayout.safePageCount) {
          append("      <page")
          appendAttr("pageIndex", idx.toString())
          appendAttr("width", parsedPagedLayout.pageWidth.toString())
          appendAttr("height", parsedPagedLayout.pageHeight.toString())
          appendAttr("left", "0.0")
          appendAttr("top", (idx * parsedPagedLayout.pageHeight).toString())
          append(" />\n")
        }
        append("    </pages>\n")
      }

      val preservedPdfLayout = if (parsedPdfDoc == null) preservedMeta?.optJSONObject("pdfLayout") else null
      val preservedPagesArr =
        if (parsedPdfDoc == null && parsedPagedLayout == null) preservedMeta?.optJSONArray("pages")
        else null

      if (parsedPdfDoc != null) {
        append("    <pdfLayout")
        appendAttr("pdfFileId", parsedPdfDoc.pdfFileId)
        parsedPdfDoc.sourceFileName?.let { appendAttr("sourceFileName", it) }
        appendAttr("pageGap", parsedPdfDoc.pageGap.toString())
        appendAttr("totalWidth", parsedPdfDoc.totalWidth.toString())
        appendAttr("totalHeight", parsedPdfDoc.totalHeight.toString())
        appendAttr("pageCount", parsedPdfDoc.pages.size.toString())
        preservedMeta?.optJSONObject("pdfLayout")?.let { extraLayout ->
          val knownKeys = setOf("pdfFileId", "sourceFileName", "pageGap", "totalWidth", "totalHeight", "pageCount")
          val keys = extraLayout.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            if (k !in knownKeys && !extraLayout.isNull(k)) {
              appendAttr(k, extraLayout.get(k).toString())
            }
          }
        }
        append(" />\n")

        append("    <pages>\n")
        parsedPdfDoc.pages.forEach { page ->
          append("      <page")
          appendAttr("pageIndex", page.pageIndex.toString())
          appendAttr("width", page.width.toString())
          appendAttr("height", page.height.toString())
          appendAttr("left", page.left.toString())
          appendAttr("top", page.top.toString())
          if (page.isBlankAppended) {
            appendAttr("isBlankAppended", "true")
          }
          if (page.sourcePdfPageIndex != page.pageIndex) {
            appendAttr("sourcePdfPageIndex", page.sourcePdfPageIndex.toString())
          }
          append(" />\n")
        }
        append("    </pages>\n")
      } else {
        if (preservedPdfLayout != null) {
          append("    <pdfLayout")
          val keys = preservedPdfLayout.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            if (!preservedPdfLayout.isNull(k)) {
              appendAttr(k, preservedPdfLayout.get(k).toString())
            }
          }
          append(" />\n")
        }
        if (preservedPagesArr != null && preservedPagesArr.length() > 0) {
          append("    <pages>\n")
          for (i in 0 until preservedPagesArr.length()) {
            val pObj = preservedPagesArr.optJSONObject(i) ?: continue
            val pageIdx = pObj.optInt("pageIndex", i)
            val pw = pObj.optDouble("width", FREE_CANVAS_WORLD_WIDTH.toDouble()).toFloat()
            val ph = pObj.optDouble("height", FREE_CANVAS_WORLD_HEIGHT.toDouble()).toFloat()
            val pLeft = pObj.optDouble("left", 0.0).toFloat()
            val pTop = pObj.optDouble("top", 0.0).toFloat()
            append("      <page")
            appendAttr("pageIndex", pageIdx.toString())
            appendAttr("width", pw.toString())
            appendAttr("height", ph.toString())
            appendAttr("left", pLeft.toString())
            appendAttr("top", pTop.toString())
            append(" />\n")
          }
          append("    </pages>\n")
        }
      }

      if (preservedMeta != null && preservedMeta.has("extensions") && !preservedMeta.isNull("extensions")) {
        append("    <extensions>")
        append(escapeXmlText(preservedMeta.get("extensions").toString()))
        append("</extensions>\n")
      }

      append("  </slot>\n")
      append("</metadata>\n")
    }
  }

  fun encodeDcfBookmarksXml(
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
  ): String {
    return buildString(512) {
      append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
      append("<bookmarks")
      appendAttr("version", DCF_XML_VERSION.toString())
      appendAttr("format", DCF_FORMAT_ID)
      appendAttr("exportedAtMs", exportedAtMs.toString())
      if (slot.bookmarks.isEmpty()) {
        append(" />\n")
      } else {
        append(">\n")
        slot.bookmarks.forEach { bm ->
          append("  <bookmark")
          appendAttr("id", bm.id.toString())
          appendAttr("pageNumber", bm.pageNumber.toString())
          appendAttr("name", bm.name)
          if (bm.isCoordinate) {
            appendAttr("isCoordinate", "true")
            appendAttr("coordX", bm.coordX.toString())
            appendAttr("coordY", bm.coordY.toString())
          }
          append(" />\n")
        }
        append("</bookmarks>\n")
      }
    }
  }

  fun encodeDcfModificationsXml(
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
    importedFonts: List<ImportedFontFamily> = emptyList(),
  ): String {
    val fontLookup = importedFonts.associateBy { it.id }

    return buildString(4096) {
      append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
      append("<modifications")
      appendAttr("version", DCF_XML_VERSION.toString())
      appendAttr("format", DCF_FORMAT_ID)
      appendAttr("exportedAtMs", exportedAtMs.toString())
      append(">\n")

      append("  <strokes>\n")
      slot.strokes.forEach { stroke ->
        append("    <stroke")
        appendAttr("id", stroke.id.toString())
        appendAttr("color", stroke.color.toArgb().toString())
        appendAttr("width", stroke.strokeWidthPx.toString())
        appendAttr("tool", stroke.tool.name)
        appendAttr("sharp", stroke.useSharpSegments.toString())
        if (stroke.isFilled) appendAttr("filled", "true")
        appendAttr("hlGroup", stroke.highlightGroupId.toString())
        if (stroke.zOrder > 0L) appendAttr("zOrder", stroke.zOrder.toString())
        if (stroke.points.isEmpty()) {
          append(" />\n")
        } else {
          append(">\n")
          stroke.points.forEach { pt ->
            append("      <pt")
            appendAttr("x", pt.x.toString())
            appendAttr("y", pt.y.toString())
            append(" />\n")
          }
          append("    </stroke>\n")
        }
      }
      append("  </strokes>\n")

      append("  <textElements>\n")
      slot.textItems.forEach { item ->
        append("    <textElement")
        appendAttr("id", item.id.toString())
        appendAttr("cx", item.centerX.toString())
        appendAttr("cy", item.centerY.toString())
        appendAttr("fontSizeWorld", item.fontSizeWorld.toString())
        appendAttr("colorIndex", item.colorIndex.toString())
        item.customColorArgb?.let { appendAttr("customColorArgb", it.toString()) }
        appendAttr("rotationDeg", item.rotationDegrees.toString())
        appendAttr("fontId", item.effectiveFontId)
        item.customFontId?.let { cid ->
          fontLookup[cid]?.displayName?.let { fname -> appendAttr("fontFamilyName", fname) }
        }
        if (item.isBold) appendAttr("bold", "true")
        if (item.isItalic) appendAttr("italic", "true")
        if (item.isUnderline) appendAttr("underline", "true")
        if (item.isStrikethrough) appendAttr("strikethrough", "true")
        if (item.checkboxEveryLine) appendAttr("checkboxEveryLine", "true")
        if (item.checkedLineIndices.isNotEmpty()) {
          appendAttr(
            "checkedLines",
            item.checkedLineIndices.filter { it >= 0 }.sorted().joinToString(","),
          )
        }
        if (item.zOrder > 0L) appendAttr("zOrder", item.zOrder.toString())
        append(">")
        append(escapeXmlText(item.text))
        append("</textElement>\n")
      }
      append("  </textElements>\n")

      if (slot.imageItems.isNotEmpty()) {
        append("  <imageElements>\n")
        slot.imageItems.forEach { img ->
          val crop = img.sanitizedCrop()
          append("    <imageElement")
          appendAttr("id", img.id.toString())
          appendAttr("fileId", FreeCanvasImageStorage.sanitizeFileId(img.imageFileId))
          appendAttr("cx", img.centerX.toString())
          appendAttr("cy", img.centerY.toString())
          appendAttr("widthWorld", img.safeWidthWorld.toString())
          appendAttr("heightWorld", img.safeHeightWorld.toString())
          if (crop.left > 0f) appendAttr("cropLeft", crop.left.toString())
          if (crop.top > 0f) appendAttr("cropTop", crop.top.toString())
          if (crop.right > 0f) appendAttr("cropRight", crop.right.toString())
          if (crop.bottom > 0f) appendAttr("cropBottom", crop.bottom.toString())
          appendAttr("rotationDeg", img.rotationDegrees.toString())
          appendAttr("roundedCorners", img.roundedCorners.toString())
          if (img.zOrder > 0L) appendAttr("zOrder", img.zOrder.toString())
          append(" />\n")
        }
        append("  </imageElements>\n")
      }
      append("</modifications>\n")
    }
  }

  fun writeDcfZipToStream(
    outputStream: OutputStream,
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
    pdfFileProvider: ((pdfFileId: String) -> File?)? = null,
    pdfBytesProvider: ((pdfFileId: String) -> ByteArray?)? = null,
    importedFonts: List<ImportedFontFamily> = emptyList(),
    fontBytesProvider: ((familyId: String, variantFileName: String) -> ByteArray?)? = null,
    imageBytesProvider: ((imageFileId: String) -> ByteArray?)? = null,
    iconBytesProvider: (() -> ByteArray?)? = null,
    onProgress: ((Float) -> Unit)? = null,
  ) {
    onProgress?.invoke(0.05f)
    val nonClosingOut =
      object : FilterOutputStream(outputStream) {
        override fun write(b: ByteArray, off: Int, len: Int) {
          out.write(b, off, len)
        }

        override fun flush() {
          out.flush()
        }

        override fun close() {
          out.flush()
        }
      }
    ZipOutputStream(nonClosingOut).use { zos ->
      val iconBytes = runCatching { iconBytesProvider?.invoke() }.getOrNull()
      if (iconBytes != null && iconBytes.isNotEmpty()) {
        zos.putNextEntry(ZipEntry(DCF_ICON_ENTRY_NAME))
        zos.write(iconBytes)
        zos.closeEntry()
      }

      val metadataXmlBytes =
        encodeDcfMetadataXml(
          slot = slot,
          exportedAtMs = exportedAtMs,
        ).toByteArray(Charsets.UTF_8)
      zos.putNextEntry(ZipEntry(DCF_METADATA_ENTRY_NAME))
      zos.write(metadataXmlBytes)
      zos.closeEntry()

      val modificationsXmlBytes =
        encodeDcfModificationsXml(
          slot = slot,
          exportedAtMs = exportedAtMs,
          importedFonts = importedFonts,
        ).toByteArray(Charsets.UTF_8)
      zos.putNextEntry(ZipEntry(DCF_XML_ENTRY_NAME))
      zos.write(modificationsXmlBytes)
      zos.closeEntry()

      val bookmarksXmlBytes =
        encodeDcfBookmarksXml(
          slot = slot,
          exportedAtMs = exportedAtMs,
        ).toByteArray(Charsets.UTF_8)
      zos.putNextEntry(ZipEntry(DCF_BOOKMARKS_ENTRY_NAME))
      zos.write(bookmarksXmlBytes)
      zos.closeEntry()
      onProgress?.invoke(0.10f)

      val parsedPdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
      val pdfFileId = parsedPdfDoc?.pdfFileId
      if (pdfFileId != null) {
        val safePdfBase =
          sanitizeExportFileBaseName(
            rawName = parsedPdfDoc.sourceFileName ?: slot.name,
            fallback = "document",
          )
        val entryPath = "Assets/PDF/$safePdfBase.pdf"
        val pdfFile = pdfFileProvider?.invoke(pdfFileId)?.takeIf { it.isFile && it.canRead() && it.length() > 0L }
        if (pdfFile != null) {
          val buffer = ByteArray(128 * 1024)
          val totalBytes = pdfFile.length().coerceAtLeast(1L)
          val crc = CRC32()
          var crcRead = 0L
          FileInputStream(pdfFile).use { input ->
            while (true) {
              val read = input.read(buffer)
              if (read <= 0) break
              crc.update(buffer, 0, read)
              crcRead += read
              onProgress?.invoke(0.10f + 0.35f * (crcRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
            }
          }
          val entry =
            ZipEntry(entryPath).apply {
              method = ZipEntry.STORED
              size = crcRead
              compressedSize = crcRead
              this.crc = crc.value
            }
          zos.putNextEntry(entry)
          var copied = 0L
          FileInputStream(pdfFile).use { input ->
            while (true) {
              val read = input.read(buffer)
              if (read <= 0) break
              zos.write(buffer, 0, read)
              copied += read
              onProgress?.invoke(0.45f + 0.47f * (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
            }
          }
          zos.closeEntry()
        } else if (pdfBytesProvider != null) {
          val pdfBytes = pdfBytesProvider(pdfFileId)
          if (pdfBytes != null && pdfBytes.isNotEmpty()) {
            val crc = CRC32().apply { update(pdfBytes) }
            val entry =
              ZipEntry(entryPath).apply {
                method = ZipEntry.STORED
                size = pdfBytes.size.toLong()
                compressedSize = pdfBytes.size.toLong()
                this.crc = crc.value
              }
            zos.putNextEntry(entry)
            zos.write(pdfBytes)
            zos.closeEntry()
            onProgress?.invoke(0.92f)
          }
        }
      } else {
        onProgress?.invoke(0.92f)
      }

      if (fontBytesProvider != null && importedFonts.isNotEmpty()) {
        // Only bundle custom imported fonts actually referenced by text boxes in this slot.
        // Never bundle built-in / system fonts.
        val referencedCustomFontIds = slot.textItems.mapNotNull { it.customFontId }.toSet()
        if (referencedCustomFontIds.isNotEmpty()) {
          val seenEntries = HashSet<String>()
          val usedFamilyNamesLower = HashSet<String>()
          val usedFamilies = importedFonts.filter { it.id in referencedCustomFontIds }
          usedFamilies.forEach { family ->
            val rawBaseName = sanitizeZipPathSegment(family.displayName, fallback = family.id)
            var uniqueBaseName = rawBaseName
            var dupSuffix = 2
            while (uniqueBaseName.lowercase() in usedFamilyNamesLower) {
              uniqueBaseName = sanitizeZipPathSegment("$rawBaseName ($dupSuffix)", fallback = family.id)
              dupSuffix++
            }
            usedFamilyNamesLower.add(uniqueBaseName.lowercase())
            val variantNames =
              listOfNotNull(
                family.normalFileName,
                family.boldFileName,
                family.thinFileName,
                family.italicFileName,
                family.boldItalicFileName,
                family.thinItalicFileName,
              ).distinct()
            variantNames.forEach { fileName ->
              val exportedFileName =
                sanitizeZipPathSegment(
                  exportedDcfFontVariantFileName(uniqueBaseName, fileName),
                  fallback = "$uniqueBaseName.ttf",
                )
              val entryPath = "Assets/Fonts/$uniqueBaseName/$exportedFileName"
              if (entryPath !in seenEntries) {
                val fontBytes = fontBytesProvider(family.id, fileName)
                if (fontBytes != null && fontBytes.isNotEmpty()) {
                  seenEntries.add(entryPath)
                  zos.putNextEntry(ZipEntry(entryPath))
                  zos.write(fontBytes)
                  zos.closeEntry()
                }
              }
            }
          }
        }
      }
      if (imageBytesProvider != null && slot.imageItems.isNotEmpty()) {
        val seenImages = HashSet<String>()
        slot.imageItems.forEach { img ->
          val safeFileId = FreeCanvasImageStorage.sanitizeFileId(img.imageFileId)
          if (safeFileId !in seenImages) {
            val imgBytes = runCatching { imageBytesProvider(safeFileId) }.getOrNull()
            if (imgBytes != null && imgBytes.isNotEmpty()) {
              seenImages.add(safeFileId)
              val crc = CRC32().apply { update(imgBytes) }
              val entry =
                ZipEntry("${FreeCanvasImageStorage.DCF_IMAGES_DIR_PATH}$safeFileId").apply {
                  method = ZipEntry.STORED
                  size = imgBytes.size.toLong()
                  compressedSize = imgBytes.size.toLong()
                  this.crc = crc.value
                }
              zos.putNextEntry(entry)
              zos.write(imgBytes)
              zos.closeEntry()
            }
          }
        }
      }
      zos.finish()
    }
    onProgress?.invoke(1.0f)
  }

  fun encodeDcfZipBytes(
    slot: FreeCanvasSaveSlot,
    exportedAtMs: Long = System.currentTimeMillis(),
    pdfBytesProvider: ((pdfFileId: String) -> ByteArray?)? = null,
    importedFonts: List<ImportedFontFamily> = emptyList(),
    fontBytesProvider: ((familyId: String, variantFileName: String) -> ByteArray?)? = null,
    imageBytesProvider: ((imageFileId: String) -> ByteArray?)? = null,
    iconBytesProvider: (() -> ByteArray?)? = null,
  ): ByteArray {
    val baos = ByteArrayOutputStream()
    writeDcfZipToStream(
      outputStream = baos,
      slot = slot,
      exportedAtMs = exportedAtMs,
      pdfBytesProvider = pdfBytesProvider,
      importedFonts = importedFonts,
      fontBytesProvider = fontBytesProvider,
      imageBytesProvider = imageBytesProvider,
      iconBytesProvider = iconBytesProvider,
    )
    return baos.toByteArray()
  }

  private fun decodeUtfTextBytes(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
      return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
      return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
      return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }
    return bytes.toString(Charsets.UTF_8)
  }

  private data class MetadataDecodeOutput(
    val version: Int,
    val resolvedName: String,
    val lightBg: Color,
    val darkBg: Color,
    val overrideBg: Color?,
    val decoration: FreeCanvasPageDecoration,
    val decorationType: FreeCanvasPageDecorationType,
    val hasSavedBg: Boolean,
    val hasSavedViewport: Boolean,
    val viewportPanX: Float,
    val viewportPanY: Float,
    val viewportZoom: Float,
    val updatedAtMs: Long,
    val schemaMetadataJson: String?,
    val bookmarks: List<FreeCanvasBookmark> = emptyList(),
  )

  private data class ModificationsDecodeOutput(
    val version: Int,
    val strokes: List<DrawingStroke>,
    val textItems: List<FreeCanvasTextItem>,
    val imageItems: List<FreeCanvasImageItem>,
  )

  private fun decodeDcfMetadataXml(
    rawXml: String,
    fallbackSlotName: String? = null,
  ): MetadataDecodeOutput? {
    val sanitized = sanitizeXml10Input(rawXml).trimStart()
    val firstTagIdx = sanitized.indexOf('<')
    if (firstTagIdx < 0) return null
    val cleanXml = sanitized.substring(firstTagIdx)
    return runCatching {
      val factory = XmlPullParserFactory.newInstance()
      factory.isNamespaceAware = false
      val parser = factory.newPullParser()
      parser.setInput(StringReader(cleanXml))

      var sawMetadataRoot = false
      var sawSlotTag = false
      var version = 0
      var format = ""
      var slotName = ""
      var lightBg = FreeCanvasBackgroundPresets.defaultLightColor
      var darkBg = FreeCanvasBackgroundPresets.defaultDarkColor
      var overrideBg: Color? = null
      var decoration = FreeCanvasPageDecoration.BLANK
      var decorationType = FreeCanvasPageDecorationType.SOLID
      var hasSavedBg = true
      var hasSavedViewport = false
      var viewportPanX = 0f
      var viewportPanY = 0f
      var viewportZoom = 1f
      var updatedAtMs = System.currentTimeMillis()
      var layoutMode = "free_canvas"
      var canvasTypeAttr: String? = null
      var migratedInfiniteOriginAttr: Boolean? = null

      var sawPagedLayoutTag = false
      var pagedPreset = FreeCanvasPagePreset.A4
      var pagedRotated = false
      var pagedPageCount = 1

      var sawPdfLayoutTag = false
      var pdfFileId: String? = null
      var pdfSourceFileName: String? = null
      var pdfPageGap = 24f
      var pdfTotalWidth = 0f
      var pdfTotalHeight = 0f
      val pdfLayoutExtraAttrs = LinkedHashMap<String, String>()
      val parsedPages = ArrayList<FreeCanvasPdfPage>()
      val parsedBookmarks = ArrayList<FreeCanvasBookmark>()
      var extensionsRaw: String? = null

      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.START_TAG) {
          when (parser.name) {
            "metadata" -> {
              sawMetadataRoot = true
              format = parser.getAttributeValue(null, "format").orEmpty().trim()
              val rawVersion =
                (parser.getAttributeValue(null, "version")
                  ?: parser.getAttributeValue(null, "schemaVersion"))
                  ?.trim()
              version =
                rawVersion?.toIntOrNull()
                  ?: rawVersion?.toFloatOrNull()?.toInt()
                  ?: if (format.equals(DCF_FORMAT_ID, ignoreCase = true)) 1 else 0
              if (!format.equals(DCF_FORMAT_ID, ignoreCase = true) || version < 1) return null
            }
            "slot" -> {
              if (!sawMetadataRoot) return null
              sawSlotTag = true
              slotName = parser.getAttributeValue(null, "name").orEmpty().trim()
              parser.getAttributeValue(null, "lightBg")?.toIntOrNull()?.let { lightBg = Color(it) }
              parser.getAttributeValue(null, "darkBg")?.toIntOrNull()?.let { darkBg = Color(it) }
              overrideBg = parser.getAttributeValue(null, "overrideBg")?.toIntOrNull()?.let { Color(it) }
              decoration =
                runCatching {
                  FreeCanvasPageDecoration.valueOf(
                    parser.getAttributeValue(null, "decoration") ?: "BLANK"
                  )
                }.getOrDefault(FreeCanvasPageDecoration.BLANK)
              decorationType =
                runCatching {
                  FreeCanvasPageDecorationType.valueOf(
                    parser.getAttributeValue(null, "decorationType") ?: "SOLID"
                  )
                }.getOrDefault(FreeCanvasPageDecorationType.SOLID)
              hasSavedBg = parser.getAttributeValue(null, "hasSavedBg")?.toBooleanStrictOrNull() ?: true
              updatedAtMs =
                parser.getAttributeValue(null, "updatedAtMs")?.toLongOrNull()
                  ?: System.currentTimeMillis()
              layoutMode =
                parser.getAttributeValue(null, "layoutMode")?.takeIf { it.isNotBlank() }
                  ?: "free_canvas"
              canvasTypeAttr =
                parser.getAttributeValue(null, "canvasType")?.takeIf { it.isNotBlank() }
              migratedInfiniteOriginAttr =
                parser.getAttributeValue(null, "migratedInfiniteOrigin")?.toBooleanStrictOrNull()
            }
            "viewport" -> {
              val rawSaved = parser.getAttributeValue(null, "saved")?.toBooleanStrictOrNull() ?: false
              val rawPanX = parser.getAttributeValue(null, "panX")?.toFloatOrNull()
              val rawPanY = parser.getAttributeValue(null, "panY")?.toFloatOrNull()
              val rawZoom = parser.getAttributeValue(null, "zoom")?.toFloatOrNull()
              if (
                rawSaved &&
                  rawPanX != null &&
                  rawPanY != null &&
                  rawZoom != null &&
                  rawPanX.isFinite() &&
                  rawPanY.isFinite() &&
                  rawZoom.isFinite() &&
                  rawZoom > 0f
              ) {
                hasSavedViewport = true
                viewportPanX = rawPanX
                viewportPanY = rawPanY
                viewportZoom = rawZoom
              } else {
                hasSavedViewport = false
                viewportPanX = 0f
                viewportPanY = 0f
                viewportZoom = 1f
              }
            }
            "pagedLayout" -> {
              sawPagedLayoutTag = true
              pagedPreset = FreeCanvasPagePreset.fromName(parser.getAttributeValue(null, "preset"))
              pagedRotated = parser.getAttributeValue(null, "rotated")?.toBooleanStrictOrNull() ?: false
              pagedPageCount = (parser.getAttributeValue(null, "pageCount")?.toIntOrNull() ?: 1).coerceAtLeast(1)
            }
            "pdfLayout" -> {
              sawPdfLayoutTag = true
              pdfFileId = parser.getAttributeValue(null, "pdfFileId")?.takeIf { it.isNotBlank() }
              pdfSourceFileName =
                parser.getAttributeValue(null, "sourceFileName")?.takeIf { it.isNotBlank() }
              pdfPageGap =
                parser.getAttributeValue(null, "pageGap")?.toFloatOrNull()?.coerceAtLeast(0f) ?: 24f
              pdfTotalWidth =
                parser.getAttributeValue(null, "totalWidth")?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
              pdfTotalHeight =
                parser.getAttributeValue(null, "totalHeight")?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
              val knownPdfAttrs = setOf("pdfFileId", "sourceFileName", "pageGap", "totalWidth", "totalHeight", "pageCount")
              for (idx in 0 until parser.attributeCount) {
                val attrName = parser.getAttributeName(idx)
                if (attrName !in knownPdfAttrs) {
                  pdfLayoutExtraAttrs[attrName] = parser.getAttributeValue(idx)
                }
              }
            }
            "page" -> {
              val pageIdx =
                parser.getAttributeValue(null, "pageIndex")?.toIntOrNull() ?: parsedPages.size
              val pw = parser.getAttributeValue(null, "width")?.toFloatOrNull()?.coerceAtLeast(32f) ?: 612f
              val ph = parser.getAttributeValue(null, "height")?.toFloatOrNull()?.coerceAtLeast(32f) ?: 792f
              val pLeft = parser.getAttributeValue(null, "left")?.toFloatOrNull() ?: 0f
              val pTop = parser.getAttributeValue(null, "top")?.toFloatOrNull() ?: 0f
              val isBlankAppended =
                parser.getAttributeValue(null, "isBlankAppended")?.toBooleanStrictOrNull() ?: false
              val sourcePdfPageIndex =
                parser.getAttributeValue(null, "sourcePdfPageIndex")?.toIntOrNull()
                  ?: if (isBlankAppended) -1 else pageIdx
              parsedPages.add(
                FreeCanvasPdfPage(
                  pageIndex = pageIdx,
                  width = pw,
                  height = ph,
                  left = pLeft,
                  top = pTop,
                  isBlankAppended = isBlankAppended,
                  sourcePdfPageIndex = sourcePdfPageIndex,
                )
              )
            }
            "extensions" -> {
              extensionsRaw = safeReadNextText(parser)
            }
            "bookmark" -> {
              val isCoord =
                parser.getAttributeValue(null, "isCoordinate")?.equals("true", ignoreCase = true) == true
              val coordX = parser.getAttributeValue(null, "coordX")?.toIntOrNull() ?: 0
              val coordY = parser.getAttributeValue(null, "coordY")?.toIntOrNull() ?: 0
              val pageNumber =
                parser.getAttributeValue(null, "pageNumber")?.toIntOrNull()?.coerceAtLeast(1)
                  ?: if (isCoord) 1 else null
              if (pageNumber != null) {
                val bmId =
                  parser.getAttributeValue(null, "id")?.toLongOrNull()
                    ?: (parsedBookmarks.size + 1).toLong()
                val fallbackName = if (isCoord) "($coordX,$coordY)" else "Page $pageNumber"
                val bmName =
                  parser.getAttributeValue(null, "name")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: fallbackName
                val alreadyPresent =
                  if (isCoord) {
                    parsedBookmarks.any { it.isCoordinate && it.coordX == coordX && it.coordY == coordY }
                  } else {
                    parsedBookmarks.any { !it.isCoordinate && it.pageNumber == pageNumber }
                  }
                if (!alreadyPresent) {
                  parsedBookmarks.add(
                    FreeCanvasBookmark(
                      id = bmId,
                      pageNumber = pageNumber,
                      name = bmName,
                      isCoordinate = isCoord,
                      coordX = coordX,
                      coordY = coordY,
                    )
                  )
                }
              }
            }
          }
        }
        eventType = parser.next()
      }

      if (!sawMetadataRoot || !sawSlotTag || !format.equals(DCF_FORMAT_ID, ignoreCase = true) || version < 1) {
        return null
      }

      val schemaMetadataJson =
        buildSchemaMetadataJsonFromXml(
          layoutMode = layoutMode,
          canvasTypeAttr = canvasTypeAttr,
          migratedInfiniteOriginAttr = migratedInfiniteOriginAttr,
          sawPagedLayoutTag = sawPagedLayoutTag,
          pagedPreset = pagedPreset,
          pagedRotated = pagedRotated,
          pagedPageCount = pagedPageCount,
          sawPdfLayoutTag = sawPdfLayoutTag,
          pdfFileId = pdfFileId,
          pdfSourceFileName = pdfSourceFileName,
          pdfPageGap = pdfPageGap,
          pdfTotalWidth = pdfTotalWidth,
          pdfTotalHeight = pdfTotalHeight,
          pdfLayoutExtraAttrs = pdfLayoutExtraAttrs,
          pages = parsedPages,
          extensionsRaw = extensionsRaw,
        )

      val preferredFileName = fallbackSlotName?.trim()?.takeIf { it.isNotEmpty() }
      val resolvedName = preferredFileName ?: slotName.ifBlank { "Canvas" }

      MetadataDecodeOutput(
        version = version,
        resolvedName = resolvedName,
        lightBg = lightBg,
        darkBg = darkBg,
        overrideBg = overrideBg,
        decoration = decoration,
        decorationType = decorationType,
        hasSavedBg = hasSavedBg,
        hasSavedViewport = hasSavedViewport,
        viewportPanX = viewportPanX,
        viewportPanY = viewportPanY,
        viewportZoom = viewportZoom,
        updatedAtMs = updatedAtMs,
        schemaMetadataJson = schemaMetadataJson,
        bookmarks = parsedBookmarks.toList(),
      )
    }.getOrNull()
  }

  private fun decodeDcfModificationsXml(rawXml: String): ModificationsDecodeOutput? {
    val sanitized = sanitizeXml10Input(rawXml).trimStart()
    val firstTagIdx = sanitized.indexOf('<')
    if (firstTagIdx < 0) return null
    val cleanXml = sanitized.substring(firstTagIdx)
    return runCatching {
      val factory = XmlPullParserFactory.newInstance()
      factory.isNamespaceAware = false
      val parser = factory.newPullParser()
      parser.setInput(StringReader(cleanXml))

      var sawModificationsRoot = false
      var version = DCF_XML_VERSION
      var format = DCF_FORMAT_ID

      val parsedStrokes = ArrayList<DrawingStroke>()
      var currentStrokeId = 0L
      var currentStrokeColor = CanvasPalette.defaultColor
      var currentStrokeWidth = 15f
      var currentStrokeTool = DrawingTool.BRUSH
      var currentStrokeSharp = false
      var currentStrokeFilled = false
      var currentStrokeHlGroup = 0L
      var currentStrokeZOrder = 0L
      var currentStrokePoints: MutableList<Offset>? = null

      val parsedTexts = ArrayList<FreeCanvasTextItem>()
      val parsedImages = ArrayList<FreeCanvasImageItem>()

      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        when (eventType) {
          XmlPullParser.START_TAG -> {
            when (parser.name) {
              "modifications" -> {
                sawModificationsRoot = true
                format = parser.getAttributeValue(null, "format").orEmpty().trim().ifBlank { DCF_FORMAT_ID }
                val rawVersion =
                  (parser.getAttributeValue(null, "version")
                    ?: parser.getAttributeValue(null, "schemaVersion"))
                    ?.trim()
                version =
                  rawVersion?.toIntOrNull()
                    ?: rawVersion?.toFloatOrNull()?.toInt()
                    ?: DCF_XML_VERSION
                if (!format.equals(DCF_FORMAT_ID, ignoreCase = true) || version < 1) return null
              }
              "stroke" -> {
                currentStrokeId =
                  parser.getAttributeValue(null, "id")?.toLongOrNull()
                    ?: (parsedStrokes.size + 1).toLong()
                currentStrokeColor =
                  parser.getAttributeValue(null, "color")?.toIntOrNull()?.let { Color(it) }
                    ?: CanvasPalette.defaultColor
                currentStrokeWidth =
                  parser.getAttributeValue(null, "width")?.toFloatOrNull() ?: 15f
                currentStrokeTool =
                  runCatching {
                    DrawingTool.valueOf(parser.getAttributeValue(null, "tool") ?: "BRUSH")
                  }.getOrDefault(DrawingTool.BRUSH)
                currentStrokeSharp =
                  parser.getAttributeValue(null, "sharp")?.toBooleanStrictOrNull() ?: false
                currentStrokeFilled =
                  parser.getAttributeValue(null, "filled")?.toBooleanStrictOrNull() ?: false
                currentStrokeHlGroup =
                  parser.getAttributeValue(null, "hlGroup")?.toLongOrNull() ?: 0L
                currentStrokeZOrder =
                  (parser.getAttributeValue(null, "zOrder")?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                currentStrokePoints = ArrayList()
              }
              "pt" -> {
                val x = parser.getAttributeValue(null, "x")?.toFloatOrNull()
                val y = parser.getAttributeValue(null, "y")?.toFloatOrNull()
                if (x != null && y != null && x.isFinite() && y.isFinite()) {
                  currentStrokePoints?.add(Offset(x, y))
                }
              }
              "textElement" -> {
                val rawId =
                  parser.getAttributeValue(null, "id")?.toLongOrNull()
                    ?: (parsedTexts.size + 1).toLong()
                val cx =
                  parser.getAttributeValue(null, "cx")?.toFloatOrNull()
                    ?: (FREE_CANVAS_WORLD_WIDTH * 0.5f)
                val cy =
                  parser.getAttributeValue(null, "cy")?.toFloatOrNull()
                    ?: (FREE_CANVAS_WORLD_HEIGHT * 0.5f)
                val fontSizeWorld =
                  (parser.getAttributeValue(null, "fontSizeWorld")?.toFloatOrNull()
                    ?: FreeCanvasTextPalette.DEFAULT_FONT_SIZE_WORLD)
                    .coerceIn(
                      FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD,
                      FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD,
                    )
                val colorIndex =
                  (parser.getAttributeValue(null, "colorIndex")?.toIntOrNull() ?: 0)
                    .coerceIn(0, FreeCanvasTextPalette.defaultPaletteColors.lastIndex)
                val customColorArgb =
                  parser.getAttributeValue(null, "customColorArgb")?.toIntOrNull()
                val rotationDeg =
                  parser.getAttributeValue(null, "rotationDeg")?.toFloatOrNull() ?: 0f
                val rawFontId = parser.getAttributeValue(null, "fontId").orEmpty()
                val isImportedFont = rawFontId.startsWith(IMPORTED_FONT_ID_PREFIX)
                val fontOption =
                  if (isImportedFont) FreeCanvasFontOption.SYSTEM_FONT
                  else FreeCanvasFontOption.fromId(rawFontId)
                val customFontId = if (isImportedFont) rawFontId else null
                val isBold =
                  parser.getAttributeValue(null, "bold")?.toBooleanStrictOrNull() ?: false
                val isItalic =
                  parser.getAttributeValue(null, "italic")?.toBooleanStrictOrNull() ?: false
                val isUnderline =
                  parser.getAttributeValue(null, "underline")?.toBooleanStrictOrNull() ?: false
                val isStrikethrough =
                  parser.getAttributeValue(null, "strikethrough")?.toBooleanStrictOrNull() ?: false
                val checkboxEveryLine =
                  parser.getAttributeValue(null, "checkboxEveryLine")?.toBooleanStrictOrNull()
                    ?: false
                val checkedLines =
                  parser.getAttributeValue(null, "checkedLines")
                    ?.split(',')
                    ?.mapNotNull { token -> token.trim().toIntOrNull()?.takeIf { it >= 0 } }
                    ?.toSet()
                    .orEmpty()
                val zOrder =
                  (parser.getAttributeValue(null, "zOrder")?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                val textBody = safeReadNextText(parser)
                if (cx.isFinite() && cy.isFinite() && fontSizeWorld.isFinite()) {
                  parsedTexts.add(
                    FreeCanvasTextItem(
                      id = rawId,
                      text = textBody,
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
                      checkboxEveryLine = checkboxEveryLine,
                      checkedLineIndices = checkedLines,
                      zOrder = zOrder,
                    )
                  )
                }
              }
              "image", "imageElement" -> {
                val rawFileId =
                  parser.getAttributeValue(null, "fileId")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                if (rawFileId != null) {
                  val rawId =
                    parser.getAttributeValue(null, "id")?.toLongOrNull()
                      ?: (parsedImages.size + 1).toLong()
                  val cx =
                    parser.getAttributeValue(null, "cx")?.toFloatOrNull()
                      ?: (FREE_CANVAS_WORLD_WIDTH * 0.5f)
                  val cy =
                    parser.getAttributeValue(null, "cy")?.toFloatOrNull()
                      ?: (FREE_CANVAS_WORLD_HEIGHT * 0.5f)
                  val widthWorld =
                    parser.getAttributeValue(null, "widthWorld")?.toFloatOrNull() ?: 320f
                  val heightWorld =
                    parser.getAttributeValue(null, "heightWorld")?.toFloatOrNull() ?: 240f
                  val cropLeft =
                    parser.getAttributeValue(null, "cropLeft")?.toFloatOrNull() ?: 0f
                  val cropTop =
                    parser.getAttributeValue(null, "cropTop")?.toFloatOrNull() ?: 0f
                  val cropRight =
                    parser.getAttributeValue(null, "cropRight")?.toFloatOrNull() ?: 0f
                  val cropBottom =
                    parser.getAttributeValue(null, "cropBottom")?.toFloatOrNull() ?: 0f
                  val rotationDeg =
                    parser.getAttributeValue(null, "rotationDeg")?.toFloatOrNull() ?: 0f
                  val roundedCorners =
                    parser.getAttributeValue(null, "roundedCorners")?.toBooleanStrictOrNull() ?: true
                  val zOrder =
                    (parser.getAttributeValue(null, "zOrder")?.toLongOrNull() ?: 0L)
                      .coerceAtLeast(0L)
                  if (
                    cx.isFinite() &&
                      cy.isFinite() &&
                      widthWorld.isFinite() &&
                      heightWorld.isFinite()
                  ) {
                    val crop =
                      FreeCanvasImageItem.sanitizeImageCrop(cropLeft, cropTop, cropRight, cropBottom)
                    parsedImages.add(
                      FreeCanvasImageItem(
                        id = rawId,
                        imageFileId = FreeCanvasImageStorage.sanitizeFileId(rawFileId),
                        centerX = cx,
                        centerY = cy,
                        widthWorld =
                          widthWorld.coerceIn(
                            FREE_CANVAS_IMAGE_MIN_WORLD_SIZE,
                            FREE_CANVAS_IMAGE_MAX_WORLD_SIZE,
                          ),
                        heightWorld =
                          heightWorld.coerceIn(
                            FREE_CANVAS_IMAGE_MIN_WORLD_SIZE,
                            FREE_CANVAS_IMAGE_MAX_WORLD_SIZE,
                          ),
                        cropLeft = crop.left,
                        cropTop = crop.top,
                        cropRight = crop.right,
                        cropBottom = crop.bottom,
                        rotationDegrees = if (rotationDeg.isFinite()) rotationDeg else 0f,
                        roundedCorners = roundedCorners,
                        zOrder = zOrder,
                      )
                    )
                  }
                }
              }
            }
          }
          XmlPullParser.END_TAG -> {
            if (parser.name == "stroke") {
              val pts = currentStrokePoints
              if (!pts.isNullOrEmpty()) {
                parsedStrokes.add(
                  DrawingStroke(
                    id = currentStrokeId,
                    points = pts,
                    color = currentStrokeColor,
                    strokeWidthPx = currentStrokeWidth,
                    tool = currentStrokeTool,
                    useSharpSegments = currentStrokeSharp,
                    highlightGroupId = currentStrokeHlGroup,
                    zOrder = currentStrokeZOrder,
                    isFilled = currentStrokeFilled,
                  )
                )
              }
              currentStrokePoints = null
            }
          }
        }
        eventType = parser.next()
      }

      if (!sawModificationsRoot) return null

      val (normalizedStrokes, normalizedTexts, normalizedImages) =
        normalizeInterleavedZOrdersAll(parsedStrokes, parsedTexts, parsedImages)

      ModificationsDecodeOutput(
        version = version,
        strokes = normalizedStrokes,
        textItems = normalizedTexts,
        imageItems = normalizedImages,
      )
    }.getOrNull()
  }

  internal fun decodeDcfBookmarksXml(rawXml: String): List<FreeCanvasBookmark>? {
    val sanitized = sanitizeXml10Input(rawXml).trimStart()
    val firstTagIdx = sanitized.indexOf('<')
    if (firstTagIdx < 0) return null
    val cleanXml = sanitized.substring(firstTagIdx)
    return runCatching {
      val factory = XmlPullParserFactory.newInstance()
      factory.isNamespaceAware = false
      val parser = factory.newPullParser()
      parser.setInput(StringReader(cleanXml))

      var sawBookmarksRoot = false
      val parsedBookmarks = ArrayList<FreeCanvasBookmark>()
      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.START_TAG) {
          when (parser.name) {
            "bookmarks" -> sawBookmarksRoot = true
            "bookmark" -> {
              val isCoord =
                parser.getAttributeValue(null, "isCoordinate")?.equals("true", ignoreCase = true) == true
              val coordX = parser.getAttributeValue(null, "coordX")?.toIntOrNull() ?: 0
              val coordY = parser.getAttributeValue(null, "coordY")?.toIntOrNull() ?: 0
              val pageNumber =
                parser.getAttributeValue(null, "pageNumber")?.toIntOrNull()?.coerceAtLeast(1)
                  ?: if (isCoord) 1 else null
              if (pageNumber != null) {
                val bmId =
                  parser.getAttributeValue(null, "id")?.toLongOrNull()
                    ?: (parsedBookmarks.size + 1).toLong()
                val fallbackName = if (isCoord) "($coordX,$coordY)" else "Page $pageNumber"
                val bmName =
                  parser.getAttributeValue(null, "name")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: fallbackName
                val alreadyPresent =
                  if (isCoord) {
                    parsedBookmarks.any { it.isCoordinate && it.coordX == coordX && it.coordY == coordY }
                  } else {
                    parsedBookmarks.any { !it.isCoordinate && it.pageNumber == pageNumber }
                  }
                if (!alreadyPresent) {
                  parsedBookmarks.add(
                    FreeCanvasBookmark(
                      id = bmId,
                      pageNumber = pageNumber,
                      name = bmName,
                      isCoordinate = isCoord,
                      coordX = coordX,
                      coordY = coordY,
                    )
                  )
                }
              }
            }
          }
        }
        eventType = parser.next()
      }
      if (!sawBookmarksRoot) return null
      parsedBookmarks.toList()
    }.getOrNull()
  }

  private fun buildSchemaMetadataJsonFromXml(
    layoutMode: String,
    canvasTypeAttr: String?,
    migratedInfiniteOriginAttr: Boolean?,
    sawPagedLayoutTag: Boolean,
    pagedPreset: FreeCanvasPagePreset,
    pagedRotated: Boolean,
    pagedPageCount: Int,
    sawPdfLayoutTag: Boolean,
    pdfFileId: String?,
    pdfSourceFileName: String?,
    pdfPageGap: Float,
    pdfTotalWidth: Float,
    pdfTotalHeight: Float,
    pdfLayoutExtraAttrs: Map<String, String>,
    pages: List<FreeCanvasPdfPage>,
    extensionsRaw: String?,
  ): String? {
    val isPaged =
      !sawPdfLayoutTag &&
        (sawPagedLayoutTag ||
          canvasTypeAttr.equals("paged", ignoreCase = true) ||
          layoutMode.equals("paged_canvas", ignoreCase = true))
    val hasSchemaContent =
      sawPdfLayoutTag ||
        !pdfFileId.isNullOrBlank() ||
        isPaged ||
        !canvasTypeAttr.isNullOrBlank() ||
        migratedInfiniteOriginAttr != null ||
        pages.isNotEmpty() ||
        !extensionsRaw.isNullOrBlank() ||
        layoutMode != "free_canvas"
    if (!hasSchemaContent) return null
    val meta = JSONObject()
    if (layoutMode != "free_canvas") {
      meta.put("layoutMode", layoutMode)
    }
    if (!canvasTypeAttr.isNullOrBlank()) {
      meta.put("canvasType", canvasTypeAttr.lowercase())
    }
    if (migratedInfiniteOriginAttr != null) {
      meta.put("migratedInfiniteOrigin", migratedInfiniteOriginAttr)
    }
    if (isPaged) {
      val resolvedCount = maxOf(pagedPageCount, pages.size).coerceAtLeast(1)
      val layout =
        FreeCanvasPagedLayout(
          preset = pagedPreset,
          rotated = pagedRotated,
          pageCount = resolvedCount,
        )
      meta.put("canvasType", FreeCanvasType.PAGED.wireName)
      meta.put("layoutMode", "paged_canvas")
      meta.put("pagedLayout", layout.toJson())
    }
    if (pages.isNotEmpty()) {
      val pagesArr = JSONArray()
      pages.sortedBy { it.pageIndex }.forEach { page ->
        pagesArr.put(
          JSONObject().apply {
            put("pageIndex", page.pageIndex)
            put("width", page.width.toDouble())
            put("height", page.height.toDouble())
            put("left", page.left.toDouble())
            put("top", page.top.toDouble())
            if (page.isBlankAppended) {
              put("isBlankAppended", true)
            }
            if (page.sourcePdfPageIndex != page.pageIndex) {
              put("sourcePdfPageIndex", page.sourcePdfPageIndex)
            }
          }
        )
      }
      meta.put("pages", pagesArr)
    }
    if (sawPdfLayoutTag || !pdfFileId.isNullOrBlank()) {
      val pdfLayoutObj = JSONObject()
      if (!pdfFileId.isNullOrBlank()) {
        pdfLayoutObj.put("pdfFileId", pdfFileId)
      }
      pdfSourceFileName?.let { pdfLayoutObj.put("sourceFileName", it) }
      if (!pdfFileId.isNullOrBlank() || pdfTotalWidth > 0f || pdfTotalHeight > 0f) {
        pdfLayoutObj.put("pageGap", pdfPageGap.toDouble())
      }
      if (pdfTotalWidth > 0f) pdfLayoutObj.put("totalWidth", pdfTotalWidth.toDouble())
      if (pdfTotalHeight > 0f) pdfLayoutObj.put("totalHeight", pdfTotalHeight.toDouble())
      pdfLayoutObj.put("pageCount", pages.size)
      pdfLayoutExtraAttrs.forEach { (k, v) ->
        pdfLayoutObj.put(k, v)
      }
      meta.put("pdfLayout", pdfLayoutObj)
    }
    if (!extensionsRaw.isNullOrBlank()) {
      val parsedExt = runCatching { JSONObject(extensionsRaw) }.getOrNull()
      meta.put("extensions", parsedExt ?: extensionsRaw)
    }
    return if (meta.length() > 0) meta.toString() else null
  }

  private fun safeReadNextText(parser: XmlPullParser): String {
    val sb = StringBuilder()
    var depth = 1
    while (depth > 0) {
      when (parser.next()) {
        XmlPullParser.TEXT,
        XmlPullParser.CDSECT -> sb.append(parser.text.orEmpty())
        XmlPullParser.ENTITY_REF -> sb.append(parser.text.orEmpty())
        XmlPullParser.START_TAG -> depth++
        XmlPullParser.END_TAG -> depth--
        XmlPullParser.END_DOCUMENT -> break
      }
    }
    return sb.toString()
  }

  private fun isIgnoredArchivePath(cleanPath: String): Boolean {
    if (cleanPath.isBlank()) return true
    val lower = cleanPath.lowercase()
    if (lower == "__macosx" || lower.startsWith("__macosx/")) return true
    return cleanPath.split('/').any { seg -> seg.startsWith("._") }
  }

  private const val MAX_RAW_TEXT_DCF_BYTES = 32L * 1024L * 1024L

  internal fun cleanupTempPdfFiles(payloads: List<FreeCanvasDcfSlotPayload>) {
    payloads.forEach { payload ->
      val path = payload.embeddedPdfTempFilePath ?: return@forEach
      runCatching { File(path).delete() }
    }
  }

  private class ZipAccumulator(
    private val fallbackSlotName: String?,
    private val tempPdfDir: File? = null,
  ) {
    var metadataXmlText: String? = null
    var metadataXmlIsExact: Boolean = false
    var modificationsXmlText: String? = null
    var modificationsXmlIsExact: Boolean = false
    var bookmarksXmlText: String? = null
    var bookmarksXmlIsExact: Boolean = false
    var preferredPdfBytes: ByteArray? = null
    var fallbackPdfBytes: ByteArray? = null
    var preferredPdfTempFile: File? = null
    var fallbackPdfTempFile: File? = null
    val embeddedFonts = ArrayList<EmbeddedDcfFontFile>()
    val embeddedImages = LinkedHashMap<String, ByteArray>()

    private fun copyStreamToTempPdfFile(stream: InputStream): File? {
      val dir = tempPdfDir ?: return null
      val tmp = runCatching { File.createTempFile("dcf_pdf_", ".pdf", dir) }.getOrNull() ?: return null
      val ok =
        runCatching {
          tmp.outputStream().use { out ->
            stream.copyTo(out, bufferSize = 64 * 1024)
            out.flush()
          }
          tmp.isFile && tmp.length() > 0L
        }.getOrDefault(false)
      return if (ok) {
        tmp
      } else {
        runCatching { tmp.delete() }
        null
      }
    }

    private fun hasAnyStreamByte(stream: InputStream): Boolean =
      runCatching { stream.read() >= 0 }.getOrDefault(false)

    fun processEntry(rawEntryName: String, openStream: () -> InputStream) {
      val cleanPath = rawEntryName.replace('\\', '/').trimStart('/')
      if (isIgnoredArchivePath(cleanPath)) return
      val lowerPath = cleanPath.lowercase()
      runCatching {
        when {
          lowerPath == DCF_ICON_ENTRY_NAME || lowerPath.endsWith("/$DCF_ICON_ENTRY_NAME") -> {
            // Exported package thumbnail/icon at archive root; ignored during import.
          }
          lowerPath == DCF_METADATA_ENTRY_NAME || lowerPath.endsWith("/$DCF_METADATA_ENTRY_NAME") -> {
            val isExact = lowerPath == DCF_METADATA_ENTRY_NAME
            if (metadataXmlText == null || (isExact && !metadataXmlIsExact)) {
              val text = decodeUtfTextBytes(openStream().readBytes())
              if (text.isNotBlank()) {
                metadataXmlText = text
                metadataXmlIsExact = isExact
              }
            }
          }
          lowerPath == DCF_XML_ENTRY_NAME || lowerPath.endsWith("/$DCF_XML_ENTRY_NAME") -> {
            val isExact = lowerPath == DCF_XML_ENTRY_NAME
            if (modificationsXmlText == null || (isExact && !modificationsXmlIsExact)) {
              val text = decodeUtfTextBytes(openStream().readBytes())
              if (text.isNotBlank()) {
                modificationsXmlText = text
                modificationsXmlIsExact = isExact
              }
            }
          }
          lowerPath == DCF_BOOKMARKS_ENTRY_NAME || lowerPath.endsWith("/$DCF_BOOKMARKS_ENTRY_NAME") -> {
            val isExact = lowerPath == DCF_BOOKMARKS_ENTRY_NAME
            if (bookmarksXmlText == null || (isExact && !bookmarksXmlIsExact)) {
              val text = decodeUtfTextBytes(openStream().readBytes())
              if (text.isNotBlank()) {
                bookmarksXmlText = text
                bookmarksXmlIsExact = isExact
              }
            }
          }
          (lowerPath.startsWith("assets/pdf/") || lowerPath.contains("/assets/pdf/")) &&
            lowerPath.endsWith(".pdf") -> {
            if (preferredPdfTempFile == null && preferredPdfBytes == null) {
              val stream = openStream()
              if (tempPdfDir != null) {
                val tmp = copyStreamToTempPdfFile(stream)
                if (tmp != null) {
                  preferredPdfTempFile = tmp
                  fallbackPdfTempFile?.let { unused ->
                    runCatching { unused.delete() }
                    fallbackPdfTempFile = null
                  }
                }
              } else {
                val bytes = stream.readBytes()
                if (bytes.isNotEmpty()) preferredPdfBytes = bytes
              }
            }
          }
          lowerPath.endsWith(".pdf") -> {
            val hasPreferred = preferredPdfTempFile != null || preferredPdfBytes != null
            val hasFallback = fallbackPdfTempFile != null || fallbackPdfBytes != null
            if (!hasPreferred && !hasFallback) {
              val stream = openStream()
              if (tempPdfDir != null) {
                val tmp = copyStreamToTempPdfFile(stream)
                if (tmp != null) fallbackPdfTempFile = tmp
              } else {
                val bytes = stream.readBytes()
                if (bytes.isNotEmpty()) fallbackPdfBytes = bytes
              }
            }
          }
          lowerPath.startsWith("assets/fonts/") || lowerPath.contains("/assets/fonts/") -> {
            val bytes = openStream().readBytes()
            if (bytes.isNotEmpty()) {
              val fontsIdx = lowerPath.indexOf("assets/fonts/")
              val rel = cleanPath.substring(fontsIdx + "assets/fonts/".length)
              val familyFolder = rel.substringBefore('/', missingDelimiterValue = "")
              val fileName = cleanPath.substringAfterLast('/')
              val parsedMeta = SfntFontMetadataParser.parseAndNormalize(bytes, fileName)
              if (parsedMeta != null) {
                val roleFileName = "${parsedMeta.role.fileBaseName}.${parsedMeta.extension}"
                embeddedFonts.add(
                  EmbeddedDcfFontFile(
                    entryPath = cleanPath,
                    familyFolderName = familyFolder.ifBlank { parsedMeta.familyName },
                    fileName = fileName,
                    bytes = bytes,
                    parsedFamilyId = FreeCanvasFontStorage.familyIdForName(parsedMeta.familyName),
                    parsedDisplayName = parsedMeta.familyName,
                    parsedRoleFileName = roleFileName,
                  )
                )
              }
            }
          }
          lowerPath.startsWith("assets/images/") || lowerPath.contains("/assets/images/") -> {
            val bytes = openStream().readBytes()
            if (bytes.isNotEmpty()) {
              val fileName = FreeCanvasImageStorage.sanitizeFileId(cleanPath.substringAfterLast('/'))
              if (fileName.isNotBlank() && bytes.size <= FREE_CANVAS_IMAGE_MAX_IMPORT_BYTES) {
                embeddedImages[fileName] = bytes
              }
            }
          }
        }
      }
    }

    fun cleanupUnusedTempFiles() {
      preferredPdfTempFile?.let { runCatching { it.delete() } }
      fallbackPdfTempFile?.let { runCatching { it.delete() } }
      preferredPdfTempFile = null
      fallbackPdfTempFile = null
    }

    fun buildPackage(): FreeCanvasDcfPackage? {
      val chosenTempPdf = preferredPdfTempFile ?: fallbackPdfTempFile
      if (chosenTempPdf === preferredPdfTempFile) {
        fallbackPdfTempFile?.let { runCatching { it.delete() } }
        fallbackPdfTempFile = null
      }
      val pdfBytes = preferredPdfBytes ?: fallbackPdfBytes
      val rawMetaXml = metadataXmlText
      val decodedMeta = rawMetaXml?.let { decodeDcfMetadataXml(it, fallbackSlotName) }
      if (decodedMeta == null) {
        cleanupUnusedTempFiles()
        return null
      }
      val rawModsXml = modificationsXmlText
      val decodedMods =
        if (rawModsXml != null) {
          decodeDcfModificationsXml(rawModsXml) ?: run {
            cleanupUnusedTempFiles()
            return null
          }
        } else {
          ModificationsDecodeOutput(
            version = decodedMeta.version,
            strokes = emptyList(),
            textItems = emptyList(),
            imageItems = emptyList(),
          )
        }

      val decodedBookmarks =
        bookmarksXmlText?.let { decodeDcfBookmarksXml(it) } ?: decodedMeta.bookmarks

      val basePayload =
        FreeCanvasDcfSlotPayload(
          name = decodedMeta.resolvedName,
          strokes = decodedMods.strokes,
          textItems = decodedMods.textItems,
          imageItems = decodedMods.imageItems,
          lightBackgroundColor = decodedMeta.lightBg,
          darkBackgroundColor = decodedMeta.darkBg,
          activeBackgroundOverride = decodedMeta.overrideBg,
          pageDecoration = decodedMeta.decoration,
          pageDecorationType = decodedMeta.decorationType,
          hasSavedBackground = decodedMeta.hasSavedBg,
          hasSavedViewport = decodedMeta.hasSavedViewport,
          viewportPanX = decodedMeta.viewportPanX,
          viewportPanY = decodedMeta.viewportPanY,
          viewportZoom = decodedMeta.viewportZoom,
          updatedAtMs = decodedMeta.updatedAtMs,
          schemaMetadataJson = decodedMeta.schemaMetadataJson,
          bookmarks = decodedBookmarks,
          embeddedImages = embeddedImages,
        )
      val migratedPayload = migrateLegacyDcfPayloadToInfinite(basePayload)
      val payloadWithPdf =
        when {
          chosenTempPdf != null && chosenTempPdf.isFile && chosenTempPdf.length() > 0L ->
            migratedPayload.copy(embeddedPdfTempFilePath = chosenTempPdf.absolutePath)
          pdfBytes != null && pdfBytes.isNotEmpty() ->
            migratedPayload.copy(embeddedPdfBytes = pdfBytes)
          else -> migratedPayload
        }
      return FreeCanvasDcfPackage(
        payloads = listOf(payloadWithPdf),
        embeddedFonts = embeddedFonts,
      )
    }
  }

  private fun decodeZipStreamEntries(
    inputStream: InputStream,
    fallbackSlotName: String?,
    tempPdfDir: File? = null,
  ): FreeCanvasDcfPackage? {
    val acc = ZipAccumulator(fallbackSlotName, tempPdfDir)
    runCatching {
      ZipInputStream(inputStream).use { zis ->
        var entry = runCatching { zis.nextEntry }.getOrNull()
        while (entry != null) {
          if (!entry.isDirectory) {
            acc.processEntry(entry.name) {
              object : InputStream() {
                override fun read(): Int = zis.read()
                override fun read(b: ByteArray, off: Int, len: Int): Int = zis.read(b, off, len)
              }
            }
          }
          runCatching { zis.closeEntry() }
          entry = runCatching { zis.nextEntry }.getOrNull()
        }
      }
    }
    return acc.buildPackage()
  }

  private fun hasZipHeader(header: ByteArray, length: Int): Boolean =
    length >= 4 &&
      header[0] == 0x50.toByte() &&
      header[1] == 0x4B.toByte() &&
      (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())

  fun decodeDcfPackageFile(
    file: File,
    fallbackSlotName: String? = null,
    tempPdfDir: File? = null,
  ): FreeCanvasDcfPackage? {
    if (!file.isFile || !file.canRead() || file.length() <= 0L) return null
    val header = ByteArray(4)
    val headerLen =
      runCatching {
        FileInputStream(file).use { it.read(header) }
      }.getOrDefault(0)
    if (!hasZipHeader(header, headerLen)) return null

    val viaZipFile =
      runCatching {
        ZipFile(file).use { zipFile ->
          val acc = ZipAccumulator(fallbackSlotName, tempPdfDir)
          val entries = zipFile.entries()
          while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (!entry.isDirectory) {
              zipFile.getInputStream(entry).use { entryStream ->
                acc.processEntry(entry.name) { entryStream }
              }
            }
          }
          acc.buildPackage()
        }
      }.getOrNull()
    if (viaZipFile != null) return viaZipFile

    return runCatching {
      BufferedInputStream(FileInputStream(file)).use { bis ->
        decodeZipStreamEntries(bis, fallbackSlotName, tempPdfDir)
      }
    }.getOrNull()
  }

  fun decodeDcfPackage(
    rawBytes: ByteArray,
    fallbackSlotName: String? = null,
  ): FreeCanvasDcfPackage? {
    if (rawBytes.isEmpty()) return null
    if (!hasZipHeader(rawBytes, rawBytes.size)) return null
    return runCatching {
      decodeZipStreamEntries(ByteArrayInputStream(rawBytes), fallbackSlotName)
    }.getOrNull()
  }

  internal fun extractFutureSchemaMetadata(slotObj: JSONObject): String? {
    val meta = JSONObject()
    val layoutMode = slotObj.optString("layoutMode", "free_canvas")
    val hasPdfLayout = slotObj.has("pdfLayout") && !slotObj.isNull("pdfLayout")
    val hasPagedLayout = slotObj.has("pagedLayout") && !slotObj.isNull("pagedLayout")
    val canvasType = slotObj.optString("canvasType", "")
    if (layoutMode != "free_canvas") {
      meta.put("layoutMode", layoutMode)
    }
    if (canvasType.isNotBlank()) {
      meta.put("canvasType", canvasType)
    }
    if (slotObj.has("migratedInfiniteOrigin") && !slotObj.isNull("migratedInfiniteOrigin")) {
      meta.put("migratedInfiniteOrigin", slotObj.optBoolean("migratedInfiniteOrigin", false))
    }
    val pages = slotObj.optJSONArray("pages")
    if (pages != null && (pages.length() > 1 || hasPdfLayout || hasPagedLayout || layoutMode != "free_canvas")) {
      meta.put("pages", pages)
    }
    if (hasPdfLayout) {
      meta.put("pdfLayout", slotObj.get("pdfLayout"))
    }
    if (hasPagedLayout) {
      meta.put("pagedLayout", slotObj.get("pagedLayout"))
    }
    if (slotObj.has("extensions") && !slotObj.isNull("extensions")) {
      meta.put("extensions", slotObj.get("extensions"))
    }
    return if (meta.length() > 0) meta.toString() else null
  }

  private fun sanitizeZipPathSegment(raw: String, fallback: String): String {
    val cleaned =
      raw.trim()
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        .replace(Regex("\\.\\."), "_")
        .trim('.')
    return cleaned.ifBlank { fallback }
  }

  internal fun exportedDcfFontVariantFileName(
    familyBaseName: String,
    internalVariantFileName: String,
  ): String {
    val dotIdx = internalVariantFileName.lastIndexOf('.')
    val stem =
      if (dotIdx > 0) internalVariantFileName.substring(0, dotIdx) else internalVariantFileName
    val ext =
      (if (dotIdx in 1 until internalVariantFileName.length - 1) {
        internalVariantFileName.substring(dotIdx + 1)
      } else {
        "ttf"
      }).ifBlank { "ttf" }
    val variantSuffix =
      when (stem.lowercase()) {
        "normal" -> "Regular"
        "bold" -> "Bold"
        "thin" -> "Thin"
        "italic" -> "Italic"
        "bold_italic" -> "BoldItalic"
        "thin_italic" -> "ThinItalic"
        else -> null
      }
    return if (variantSuffix != null) {
      "$familyBaseName-$variantSuffix.$ext"
    } else if (stem.startsWith(familyBaseName, ignoreCase = true) && stem.length > familyBaseName.length) {
      "$stem.$ext"
    } else {
      "$familyBaseName-${stem.ifBlank { "Regular" }}.$ext"
    }
  }

  private fun isValidXml10Char(ch: Char): Boolean {
    val code = ch.code
    return code == 0x9 ||
      code == 0xA ||
      code == 0xD ||
      (code in 0x20..0xD7FF) ||
      (code in 0xE000..0xFFFD)
  }

  private fun sanitizeXml10Input(value: String): String {
    if (value.isEmpty()) return value
    val startIdx = if (value[0] == '\uFEFF') 1 else 0
    var needsFilter = startIdx > 0
    if (!needsFilter) {
      for (i in startIdx until value.length) {
        if (!isValidXml10Char(value[i])) {
          needsFilter = true
          break
        }
      }
    }
    if (!needsFilter) return value
    return buildString(value.length) {
      for (i in startIdx until value.length) {
        val ch = value[i]
        if (isValidXml10Char(ch)) append(ch)
      }
    }
  }

  private fun StringBuilder.appendAttr(name: String, value: String) {
    append(' ').append(name).append("=\"").append(escapeXmlAttr(value)).append('"')
  }

  private fun escapeXmlAttr(value: String): String =
    buildString(value.length + 8) {
      for (ch in value) {
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          '"' -> append("&quot;")
          '\'' -> append("&apos;")
          '\n' -> append("&#10;")
          '\r' -> append("&#13;")
          '\t' -> append("&#9;")
          else -> if (isValidXml10Char(ch)) append(ch)
        }
      }
    }

  private fun escapeXmlText(value: String): String =
    buildString(value.length + 8) {
      for (ch in value) {
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          else -> if (isValidXml10Char(ch)) append(ch)
        }
      }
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

object FreeCanvasDcfCacheCleaner {
  private const val STALE_AGE_MS = 10L * 60L * 1000L

  fun pruneStaleCacheFiles(
    cacheDir: File?,
    minAgeMs: Long = STALE_AGE_MS,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    if (cacheDir == null || !cacheDir.isDirectory) return
    val children = cacheDir.listFiles() ?: return
    for (child in children) {
      val name = child.name
      val isDcfTemp = name.startsWith("dcf_import_") || name.startsWith("dcf_pdf_")
      if (isDcfTemp && (minAgeMs <= 0L || (nowMs - child.lastModified()) >= minAgeMs)) {
        runCatching { child.delete() }
      } else if (child.isDirectory && name == "exports") {
        child.listFiles()?.forEach { exp ->
          if (minAgeMs <= 0L || (nowMs - exp.lastModified()) >= minAgeMs) {
            runCatching { exp.deleteRecursively() }
          }
        }
      }
    }
  }
}

fun readAndDecodeDcfPackageUri(context: Context, uri: Uri): FreeCanvasDcfPackage? {
  val baseName = extractUriDisplayBaseName(context, uri)
  FreeCanvasDcfCacheCleaner.pruneStaleCacheFiles(context.cacheDir)
  val tempFile =
    runCatching { File.createTempFile("dcf_import_", ".tmp", context.cacheDir) }.getOrNull()
  if (tempFile != null) {
    try {
      val copied =
        runCatching {
          context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { out ->
              input.copyTo(out, bufferSize = 64 * 1024)
            }
            true
          } ?: false
        }.getOrDefault(false)
      if (!copied || tempFile.length() <= 0L) return null
      return FreeCanvasDcfCodec.decodeDcfPackageFile(
        file = tempFile,
        fallbackSlotName = baseName,
        tempPdfDir = context.cacheDir,
      )
    } finally {
      tempFile.delete()
    }
  }
  val rawBytes =
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream -> stream.readBytes() }
    }.getOrNull() ?: return null
  return FreeCanvasDcfCodec.decodeDcfPackage(rawBytes, fallbackSlotName = baseName)
}

fun readAndDecodeDcfUri(context: Context, uri: Uri): FreeCanvasDcfSlotPayload? =
  readAndDecodeDcfPackageUri(context, uri)?.payloads?.firstOrNull()
