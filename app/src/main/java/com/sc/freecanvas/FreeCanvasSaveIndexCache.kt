package com.sc.freecanvas

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sc.BuildConfig
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

internal data class SaveSlotCacheEntry(
  val id: Long,
  val name: String,
  val updatedAtMs: Long,
  val isPdfDocument: Boolean,
  val contentSignature: String,
  val lightBgArgb: Int = FreeCanvasBackgroundPresets.defaultLightColor.toArgb(),
  val darkBgArgb: Int = FreeCanvasBackgroundPresets.defaultDarkColor.toArgb(),
  val overrideBgArgb: Int? = null,
  val decoration: String = FreeCanvasPageDecoration.BIG_GRID.name,
  val decorationType: String = FreeCanvasPageDecorationType.SOLID.name,
  val hasSavedBackground: Boolean = true,
  val pdfFileId: String? = null,
)

internal data class SaveSlotDiffResult(
  val unchanged: List<SaveSlotCacheEntry>,
  val addedOrChanged: List<SaveSlotCacheEntry>,
  val removedIds: List<Long>,
) {
  val hasChanges: Boolean
    get() = addedOrChanged.isNotEmpty() || removedIds.isNotEmpty()
}

internal object FreeCanvasSaveIndexCache {
  internal const val CACHE_FILE_NAME = "free_canvas_menu_cache.json"
  internal const val CACHE_SCHEMA_VERSION = 2

  fun computeContentSignature(slot: FreeCanvasSaveSlot): String {
    var h = -0x340d631b7bdddcdbL // FNV-1a 64-bit offset basis
    fun mixLong(value: Long) {
      h = (h xor value) * 0x100000001b3L
    }
    fun mixInt(value: Int) = mixLong(value.toLong())
    fun mixString(value: String?) {
      if (value == null) {
        mixInt(0)
        return
      }
      mixInt(value.length)
      for (ch in value) {
        mixInt(ch.code)
      }
    }

    mixLong(slot.id)
    mixString(slot.name)
    mixLong(slot.updatedAtMs)
    mixInt(if (slot.isPdfDocument) 1 else 0)
    mixString(slot.pdfFileId)
    mixInt(slot.lightBackgroundColor.toArgb())
    mixInt(slot.darkBackgroundColor.toArgb())
    mixInt(slot.activeBackgroundOverride?.toArgb() ?: 0)
    mixString(slot.pageDecoration.name)
    mixString(slot.pageDecorationType.name)
    mixInt(if (slot.hasSavedBackground) 1 else 0)
    mixString(slot.schemaMetadataJson)

    mixInt(slot.strokes.size)
    for (stroke in slot.strokes) {
      mixLong(stroke.id)
      mixLong(stroke.zOrder)
      mixInt(stroke.tool.ordinal)
      mixInt(stroke.color.toArgb())
      mixInt(stroke.strokeWidthPx.toRawBits())
      mixInt(if (stroke.isEraser) 1 else 0)
      mixInt(stroke.points.size)
      val first = stroke.points.firstOrNull()
      if (first != null) {
        mixInt(first.x.toRawBits())
        mixInt(first.y.toRawBits())
      }
      val last = stroke.points.lastOrNull()
      if (last != null) {
        mixInt(last.x.toRawBits())
        mixInt(last.y.toRawBits())
      }
    }

    mixInt(slot.textItems.size)
    for (item in slot.textItems) {
      mixLong(item.id)
      mixLong(item.zOrder)
      mixString(item.text)
      mixInt(item.centerX.toRawBits())
      mixInt(item.centerY.toRawBits())
      mixInt(item.fontSizeWorld.toRawBits())
      mixInt(item.rotationDegrees.toRawBits())
      mixInt(item.colorIndex)
      mixInt(item.customColorArgb ?: 0)
      mixInt(
        (if (item.isBold) 1 else 0) or
          (if (item.isItalic) 2 else 0) or
          (if (item.isUnderline) 4 else 0) or
          (if (item.isStrikethrough) 8 else 0) or
          (if (item.checkboxEveryLine) 16 else 0)
      )
      mixInt(item.checkedLineIndices.size)
      for (checkedIdx in item.checkedLineIndices.sorted()) {
        mixInt(checkedIdx)
      }
    }

    mixInt(slot.imageItems.size)
    for (img in slot.imageItems) {
      mixLong(img.id)
      mixLong(img.zOrder)
      mixString(img.imageFileId)
      mixInt(img.centerX.toRawBits())
      mixInt(img.centerY.toRawBits())
      mixInt(img.widthWorld.toRawBits())
      mixInt(img.heightWorld.toRawBits())
      mixInt(img.cropLeft.toRawBits())
      mixInt(img.cropTop.toRawBits())
      mixInt(img.cropRight.toRawBits())
      mixInt(img.cropBottom.toRawBits())
      mixInt(img.rotationDegrees.toRawBits())
      mixInt(if (img.roundedCorners) 1 else 0)
    }

    mixInt(slot.bookmarks.size)
    for (bm in slot.bookmarks) {
      mixLong(bm.id)
      mixInt(bm.pageNumber)
      mixString(bm.name)
      mixInt(if (bm.isCoordinate) 1 else 0)
      mixInt(bm.coordX)
      mixInt(bm.coordY)
    }

    return java.lang.Long.toHexString(h)
  }

  fun toCacheEntry(slot: FreeCanvasSaveSlot): SaveSlotCacheEntry {
    return SaveSlotCacheEntry(
      id = slot.id,
      name = slot.name,
      updatedAtMs = slot.updatedAtMs,
      isPdfDocument = slot.isPdfDocument,
      contentSignature = computeContentSignature(slot),
      lightBgArgb = slot.lightBackgroundColor.toArgb(),
      darkBgArgb = slot.darkBackgroundColor.toArgb(),
      overrideBgArgb = slot.activeBackgroundOverride?.toArgb(),
      decoration = slot.pageDecoration.name,
      decorationType = slot.pageDecorationType.name,
      hasSavedBackground = slot.hasSavedBackground,
      pdfFileId = slot.pdfFileId,
    )
  }

  fun toStubSaveSlot(entry: SaveSlotCacheEntry): FreeCanvasSaveSlot {
    val decoration =
      runCatching { FreeCanvasPageDecoration.valueOf(entry.decoration) }
        .getOrDefault(FreeCanvasPageDecoration.BIG_GRID)
    val decorationType =
      runCatching { FreeCanvasPageDecorationType.valueOf(entry.decorationType) }
        .getOrDefault(FreeCanvasPageDecorationType.SOLID)
    val stubMeta =
      if (entry.isPdfDocument) {
        JSONObject()
          .apply {
            put("layoutMode", "pdf")
            if (!entry.pdfFileId.isNullOrBlank()) {
              put("pdfFileId", entry.pdfFileId)
            }
          }
          .toString()
      } else {
        null
      }
    return FreeCanvasSaveSlot(
      id = entry.id,
      name = entry.name,
      strokes = emptyList(),
      textItems = emptyList(),
      lightBackgroundColor = Color(entry.lightBgArgb),
      darkBackgroundColor = Color(entry.darkBgArgb),
      activeBackgroundOverride = entry.overrideBgArgb?.let { Color(it) },
      pageDecoration = decoration,
      pageDecorationType = decorationType,
      hasSavedBackground = entry.hasSavedBackground,
      updatedAtMs = entry.updatedAtMs,
      schemaMetadataJson = stubMeta,
    )
  }

  fun computeSaveSlotCacheDiff(
    cached: List<SaveSlotCacheEntry>,
    incoming: List<SaveSlotCacheEntry>,
  ): SaveSlotDiffResult {
    val cachedById = cached.associateBy { it.id }
    val incomingIds = HashSet<Long>(incoming.size)
    val unchanged = ArrayList<SaveSlotCacheEntry>()
    val addedOrChanged = ArrayList<SaveSlotCacheEntry>()
    for (entry in incoming) {
      incomingIds.add(entry.id)
      val existing = cachedById[entry.id]
      if (
        existing != null &&
          existing.contentSignature == entry.contentSignature &&
          existing.updatedAtMs == entry.updatedAtMs &&
          existing.name == entry.name &&
          existing.isPdfDocument == entry.isPdfDocument
      ) {
        unchanged.add(existing)
      } else {
        addedOrChanged.add(entry)
      }
    }
    val removedIds = cached.asSequence().map { it.id }.filterNot { it in incomingIds }.toList()
    return SaveSlotDiffResult(
      unchanged = unchanged,
      addedOrChanged = addedOrChanged,
      removedIds = removedIds,
    )
  }

  fun mergeCacheEntries(
    diff: SaveSlotDiffResult,
    orderedIncomingIds: List<Long>,
  ): List<SaveSlotCacheEntry> {
    val byId = HashMap<Long, SaveSlotCacheEntry>(diff.unchanged.size + diff.addedOrChanged.size)
    for (e in diff.unchanged) byId[e.id] = e
    for (e in diff.addedOrChanged) byId[e.id] = e
    return orderedIncomingIds.mapNotNull { byId[it] }
  }

  fun encodeIndexJson(
    entries: List<SaveSlotCacheEntry>,
    appVersionCode: Int = BuildConfig.VERSION_CODE,
    appVersionName: String = BuildConfig.VERSION_NAME,
  ): String {
    val root = JSONObject()
    root.put("version", CACHE_SCHEMA_VERSION)
    root.put("appVersionCode", appVersionCode)
    root.put("appVersionName", appVersionName)
    val arr = JSONArray()
    for (entry in entries) {
      arr.put(
        JSONObject().apply {
          put("id", entry.id)
          put("name", entry.name)
          put("updatedAtMs", entry.updatedAtMs)
          put("isPdf", entry.isPdfDocument)
          put("sig", entry.contentSignature)
          put("lightBg", entry.lightBgArgb)
          put("darkBg", entry.darkBgArgb)
          entry.overrideBgArgb?.let { put("overrideBg", it) }
          put("decoration", entry.decoration)
          put("decorationType", entry.decorationType)
          put("hasSavedBg", entry.hasSavedBackground)
          entry.pdfFileId?.let { put("pdfFileId", it) }
        }
      )
    }
    root.put("entries", arr)
    return root.toString()
  }

  fun decodeIndexJson(
    raw: String?,
    expectedVersionCode: Int = BuildConfig.VERSION_CODE,
    expectedVersionName: String = BuildConfig.VERSION_NAME,
  ): List<SaveSlotCacheEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val root = JSONObject(raw)
      if (root.optInt("version", 0) != CACHE_SCHEMA_VERSION) return emptyList()
      if (root.optInt("appVersionCode", -1) != expectedVersionCode) return emptyList()
      if (root.optString("appVersionName", "") != expectedVersionName) return emptyList()
      val arr = root.optJSONArray("entries") ?: return emptyList()
      val result = ArrayList<SaveSlotCacheEntry>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optLong("id", 0L)
        if (id <= 0L) continue
        val sig = obj.optString("sig", "")
        if (sig.isBlank()) continue
        result.add(
          SaveSlotCacheEntry(
            id = id,
            name = obj.optString("name", "Save ${i + 1}").ifBlank { "Save ${i + 1}" },
            updatedAtMs = obj.optLong("updatedAtMs", 0L),
            isPdfDocument = obj.optBoolean("isPdf", false),
            contentSignature = sig,
            lightBgArgb =
              obj.optInt("lightBg", FreeCanvasBackgroundPresets.defaultLightColor.toArgb()),
            darkBgArgb =
              obj.optInt("darkBg", FreeCanvasBackgroundPresets.defaultDarkColor.toArgb()),
            overrideBgArgb =
              if (obj.has("overrideBg") && !obj.isNull("overrideBg")) obj.getInt("overrideBg")
              else null,
            decoration =
              obj.optString("decoration", FreeCanvasPageDecoration.BIG_GRID.name),
            decorationType =
              obj.optString("decorationType", FreeCanvasPageDecorationType.SOLID.name),
            hasSavedBackground = obj.optBoolean("hasSavedBg", true),
            pdfFileId = obj.optString("pdfFileId", "").takeIf { it.isNotBlank() },
          )
        )
      }
      result
    }.getOrDefault(emptyList())
  }

  fun loadCachedEntries(context: Context): List<SaveSlotCacheEntry> {
    return runCatching {
      val file = File(context.filesDir, CACHE_FILE_NAME)
      if (!file.exists()) return emptyList()
      decodeIndexJson(file.readText())
    }.getOrDefault(emptyList())
  }

  fun saveCachedEntries(
    context: Context,
    entries: List<SaveSlotCacheEntry>,
    appVersionCode: Int = BuildConfig.VERSION_CODE,
    appVersionName: String = BuildConfig.VERSION_NAME,
  ) {
    runCatching {
      val target = File(context.filesDir, CACHE_FILE_NAME)
      val tmp = File(context.filesDir, "$CACHE_FILE_NAME.tmp")
      tmp.writeText(encodeIndexJson(entries, appVersionCode, appVersionName))
      if (!tmp.renameTo(target)) {
        target.writeText(tmp.readText())
        tmp.delete()
      }
    }
  }

  fun invalidate(context: Context) {
    runCatching {
      File(context.filesDir, CACHE_FILE_NAME).delete()
      File(context.filesDir, "$CACHE_FILE_NAME.tmp").delete()
    }
  }
}
