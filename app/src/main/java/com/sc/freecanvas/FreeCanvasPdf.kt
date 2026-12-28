package com.sc.freecanvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class FreeCanvasPdfPage(
  val pageIndex: Int,
  val width: Float,
  val height: Float,
  val left: Float,
  val top: Float,
  val isBlankAppended: Boolean = false,
  val sourcePdfPageIndex: Int = pageIndex,
) {
  val right: Float
    get() = left + width

  val bottom: Float
    get() = top + height
}

data class PdfScrollMetrics(
  val minPanY: Float,
  val maxPanY: Float,
  val scrollableSpanPx: Float,
  val currentFraction: Float,
  val currentPage: Int,
  val pageCount: Int,
) {
  val isScrollable: Boolean
    get() = scrollableSpanPx > 1f
}

data class FreeCanvasPdfDocument(
  val pdfFileId: String,
  val sourceFileName: String? = null,
  val pages: List<FreeCanvasPdfPage>,
  val pageGap: Float,
  val totalWidth: Float,
  val totalHeight: Float,
) {
  val pageCount: Int
    get() = pages.size

  private val hasMonotonicVerticalOrder: Boolean by lazy(LazyThreadSafetyMode.NONE) {
    if (pages.size <= 1) {
      true
    } else {
      var monotonic = true
      for (i in 1 until pages.size) {
        if (pages[i].top < pages[i - 1].top || pages[i].bottom < pages[i - 1].bottom) {
          monotonic = false
          break
        }
      }
      monotonic
    }
  }

  fun currentPageNumberAtWorldY(worldY: Float): Int {
    if (pages.isEmpty()) return 1
    val safeY = if (worldY.isFinite()) worldY else 0f
    val halfGap = pageGap * 0.5f
    if (!hasMonotonicVerticalOrder) {
      for (page in pages) {
        if (safeY <= page.bottom + halfGap) {
          return page.pageIndex + 1
        }
      }
      return pages.last().pageIndex + 1
    }
    var low = 0
    var high = pages.lastIndex
    var resultIndex = pages.lastIndex
    while (low <= high) {
      val mid = (low + high) ushr 1
      val page = pages[mid]
      if (safeY <= page.bottom + halfGap) {
        resultIndex = mid
        high = mid - 1
      } else {
        low = mid + 1
      }
    }
    return pages[resultIndex].pageIndex + 1
  }

  fun visiblePagesInWorldYRange(
    minWorldY: Float,
    maxWorldY: Float,
    minWorldX: Float = Float.NEGATIVE_INFINITY,
    maxWorldX: Float = Float.POSITIVE_INFINITY,
  ): List<FreeCanvasPdfPage> {
    if (pages.isEmpty()) return emptyList()
    if (!hasMonotonicVerticalOrder) {
      return pages.filter { page ->
        page.right >= minWorldX &&
          page.left <= maxWorldX &&
          page.bottom >= minWorldY &&
          page.top <= maxWorldY
      }
    }
    var low = 0
    var high = pages.lastIndex
    var firstCandidate = pages.size
    while (low <= high) {
      val mid = (low + high) ushr 1
      if (pages[mid].bottom >= minWorldY) {
        firstCandidate = mid
        high = mid - 1
      } else {
        low = mid + 1
      }
    }
    if (firstCandidate >= pages.size) return emptyList()
    val visible = ArrayList<FreeCanvasPdfPage>(8)
    for (i in firstCandidate until pages.size) {
      val page = pages[i]
      if (page.top > maxWorldY) break
      if (page.right >= minWorldX && page.left <= maxWorldX && page.bottom >= minWorldY) {
        visible.add(page)
      }
    }
    return visible
  }

  fun toSchemaMetadataJson(): String {
    val root = JSONObject()
    root.put("layoutMode", "pdf_canvas")

    val pdfLayout = JSONObject()
    pdfLayout.put("pdfFileId", pdfFileId)
    sourceFileName?.takeIf { it.isNotBlank() }?.let { pdfLayout.put("sourceFileName", it) }
    pdfLayout.put("pageGap", pageGap.toDouble())
    pdfLayout.put("totalWidth", totalWidth.toDouble())
    pdfLayout.put("totalHeight", totalHeight.toDouble())
    pdfLayout.put("pageCount", pages.size)
    root.put("pdfLayout", pdfLayout)

    val pagesArr = JSONArray()
    pages.forEach { page ->
      val pObj = JSONObject()
      pObj.put("pageIndex", page.pageIndex)
      pObj.put("width", page.width.toDouble())
      pObj.put("height", page.height.toDouble())
      pObj.put("left", page.left.toDouble())
      pObj.put("top", page.top.toDouble())
      if (page.isBlankAppended) {
        pObj.put("isBlankAppended", true)
      }
      if (page.sourcePdfPageIndex != page.pageIndex) {
        pObj.put("sourcePdfPageIndex", page.sourcePdfPageIndex)
      }
      pagesArr.put(pObj)
    }
    root.put("pages", pagesArr)
    return root.toString()
  }

  companion object {
    fun buildFromPageSizes(
      pdfFileId: String,
      pageSizes: List<Pair<Float, Float>>,
      sourceFileName: String? = null,
    ): FreeCanvasPdfDocument {
      val sanitizedSizes =
        if (pageSizes.isEmpty()) {
          listOf(612f to 792f)
        } else {
          pageSizes.map { (w, h) ->
            (w.takeIf { it.isFinite() && it >= 32f } ?: 612f) to
              (h.takeIf { it.isFinite() && it >= 32f } ?: 792f)
          }
        }
      val totalWidth = sanitizedSizes.maxOf { it.first }.coerceAtLeast(32f)
      val pageGap =
        if (sanitizedSizes.size <= 1) 0f
        else (totalWidth * 0.03f).coerceIn(16f, 64f)
      val pages = ArrayList<FreeCanvasPdfPage>(sanitizedSizes.size)
      var cursorY = 0f
      sanitizedSizes.forEachIndexed { idx, (w, h) ->
        val leftOffset = ((totalWidth - w) * 0.5f).coerceAtLeast(0f)
        pages.add(
          FreeCanvasPdfPage(
            pageIndex = idx,
            width = w,
            height = h,
            left = leftOffset,
            top = cursorY,
          )
        )
        cursorY += h
        if (idx < sanitizedSizes.lastIndex) {
          cursorY += pageGap
        }
      }
      return FreeCanvasPdfDocument(
        pdfFileId = pdfFileId,
        sourceFileName = sourceFileName,
        pages = pages,
        pageGap = pageGap,
        totalWidth = totalWidth,
        totalHeight = cursorY.coerceAtLeast(32f),
      )
    }

    fun rebuildLayout(
      pdfFileId: String,
      pages: List<FreeCanvasPdfPage>,
      sourceFileName: String? = null,
      preferredGap: Float? = null,
    ): FreeCanvasPdfDocument {
      val sanitized =
        if (pages.isEmpty()) {
          listOf(
            FreeCanvasPdfPage(
              pageIndex = 0,
              width = 612f,
              height = 792f,
              left = 0f,
              top = 0f,
              isBlankAppended = true,
              sourcePdfPageIndex = -1,
            )
          )
        } else {
          pages.map { p ->
            p.copy(
              width = p.width.takeIf { it.isFinite() && it >= 32f } ?: 612f,
              height = p.height.takeIf { it.isFinite() && it >= 32f } ?: 792f,
            )
          }
        }
      val totalWidth = sanitized.maxOf { it.width }.coerceAtLeast(32f)
      val pageGap =
        if (sanitized.size <= 1) {
          0f
        } else {
          (preferredGap?.takeIf { it.isFinite() && it > 0f } ?: (totalWidth * 0.03f))
            .coerceIn(16f, 64f)
        }
      val laidOut = ArrayList<FreeCanvasPdfPage>(sanitized.size)
      var cursorY = 0f
      sanitized.forEachIndexed { idx, p ->
        val leftOffset = ((totalWidth - p.width) * 0.5f).coerceAtLeast(0f)
        laidOut.add(
          p.copy(
            pageIndex = idx,
            left = leftOffset,
            top = cursorY,
          )
        )
        cursorY += p.height
        if (idx < sanitized.lastIndex) {
          cursorY += pageGap
        }
      }
      return FreeCanvasPdfDocument(
        pdfFileId = pdfFileId,
        sourceFileName = sourceFileName,
        pages = laidOut,
        pageGap = pageGap,
        totalWidth = totalWidth,
        totalHeight = cursorY.coerceAtLeast(32f),
      )
    }

    fun parseFromSchemaMetadataJson(raw: String?): FreeCanvasPdfDocument? {
      if (raw.isNullOrBlank()) return null
      return runCatching {
        val root = JSONObject(raw)
        val pdfLayout = root.optJSONObject("pdfLayout") ?: return null
        val pdfFileId = pdfLayout.optString("pdfFileId", "").trim()
        if (pdfFileId.isEmpty()) return null
        val sourceFileName =
          pdfLayout.optString("sourceFileName", "").trim().takeIf { it.isNotEmpty() }
        val pageGap = pdfLayout.optDouble("pageGap", 24.0).toFloat().coerceAtLeast(0f)
        val pagesArr = root.optJSONArray("pages")
        val parsedPages = ArrayList<FreeCanvasPdfPage>()
        var cursorY = 0f
        if (pagesArr != null) {
          for (i in 0 until pagesArr.length()) {
            val pObj = pagesArr.optJSONObject(i) ?: continue
            val pageIndex = pObj.optInt("pageIndex", i)
            val width = pObj.optDouble("width", 612.0).toFloat().coerceAtLeast(32f)
            val height = pObj.optDouble("height", 792.0).toFloat().coerceAtLeast(32f)
            val left =
              if (pObj.has("left")) pObj.optDouble("left", 0.0).toFloat()
              else 0f
            val top =
              if (pObj.has("top")) pObj.optDouble("top", cursorY.toDouble()).toFloat()
              else cursorY
            val isBlankAppended = pObj.optBoolean("isBlankAppended", false)
            val sourcePdfPageIndex =
              if (pObj.has("sourcePdfPageIndex")) pObj.optInt("sourcePdfPageIndex", if (isBlankAppended) -1 else pageIndex)
              else if (isBlankAppended) -1 else pageIndex
            parsedPages.add(
              FreeCanvasPdfPage(
                pageIndex = pageIndex,
                width = width,
                height = height,
                left = left,
                top = top,
                isBlankAppended = isBlankAppended,
                sourcePdfPageIndex = sourcePdfPageIndex,
              )
            )
            cursorY = maxOf(cursorY, top + height) + if (i < pagesArr.length() - 1) pageGap else 0f
          }
        }
        if (parsedPages.isEmpty()) return null
        val derivedTotalW = parsedPages.maxOf { it.right }.coerceAtLeast(32f)
        val derivedTotalH = parsedPages.maxOf { it.bottom }.coerceAtLeast(32f)
        val totalWidth =
          pdfLayout.optDouble("totalWidth", derivedTotalW.toDouble()).toFloat().coerceAtLeast(derivedTotalW)
        val totalHeight =
          pdfLayout.optDouble("totalHeight", derivedTotalH.toDouble()).toFloat().coerceAtLeast(derivedTotalH)
        FreeCanvasPdfDocument(
          pdfFileId = pdfFileId,
          sourceFileName = sourceFileName,
          pages = parsedPages.sortedBy { it.pageIndex },
          pageGap = pageGap,
          totalWidth = totalWidth,
          totalHeight = totalHeight,
        )
      }.getOrNull()
    }

    fun withReplacedPdfFileId(rawSchemaJson: String?, newPdfFileId: String): String? {
      if (rawSchemaJson.isNullOrBlank()) return rawSchemaJson
      return runCatching {
        val root = JSONObject(rawSchemaJson)
        val pdfLayout = root.optJSONObject("pdfLayout") ?: return rawSchemaJson
        pdfLayout.put("pdfFileId", newPdfFileId)
        root.put("pdfLayout", pdfLayout)
        root.toString()
      }.getOrDefault(rawSchemaJson)
    }
  }
}

internal fun computePdfVerticalPanBounds(
  doc: FreeCanvasPdfDocument,
  zoom: Float,
  viewportSize: IntSize,
  minZoom: Float,
  maxZoom: Float,
): Pair<Float, Float> {
  if (viewportSize.width <= 0 || viewportSize.height <= 0) {
    return 0f to 0f
  }
  val safeZoom = if (zoom.isFinite()) zoom.coerceIn(minZoom, maxZoom) else minZoom
  val vh = viewportSize.height.toFloat()
  val scaledH = doc.totalHeight * safeZoom
  val marginY = (vh * 0.14f).coerceAtMost(140f)
  val rawMinY = vh - scaledH - marginY
  val rawMaxY = marginY
  return minOf(rawMinY, rawMaxY) to maxOf(rawMinY, rawMaxY)
}

internal fun computePdfScrollMetrics(
  doc: FreeCanvasPdfDocument,
  panOffset: Offset,
  zoom: Float,
  viewportSize: IntSize,
  minZoom: Float,
  maxZoom: Float,
): PdfScrollMetrics {
  if (viewportSize.width <= 0 || viewportSize.height <= 0 || doc.pages.isEmpty()) {
    return PdfScrollMetrics(
      minPanY = 0f,
      maxPanY = 0f,
      scrollableSpanPx = 0f,
      currentFraction = 0f,
      currentPage = 1,
      pageCount = doc.pageCount.coerceAtLeast(1),
    )
  }
  val (minPanY, maxPanY) =
    computePdfVerticalPanBounds(
      doc = doc,
      zoom = zoom,
      viewportSize = viewportSize,
      minZoom = minZoom,
      maxZoom = maxZoom,
    )
  val span = (maxPanY - minPanY).coerceAtLeast(0f)
  val safePanY = if (panOffset.y.isFinite()) panOffset.y else maxPanY
  val fraction =
    if (span > 1f) ((maxPanY - safePanY) / span).coerceIn(0f, 1f)
    else 0f
  val safeZoom = if (zoom.isFinite()) zoom.coerceIn(minZoom, maxZoom) else minZoom
  val centerWorldY = ((viewportSize.height * 0.5f) - safePanY) / safeZoom
  val pageNum = doc.currentPageNumberAtWorldY(centerWorldY)
  return PdfScrollMetrics(
    minPanY = minPanY,
    maxPanY = maxPanY,
    scrollableSpanPx = span,
    currentFraction = fraction,
    currentPage = pageNum,
    pageCount = doc.pageCount.coerceAtLeast(1),
  )
}

internal fun computePdfInitialPanAndZoom(
  doc: FreeCanvasPdfDocument,
  viewportSize: IntSize,
  topClearancePx: Float = 0f,
): Pair<Offset, Float> {
  if (viewportSize.width <= 0 || viewportSize.height <= 0) {
    return Offset.Zero to 1f
  }
  val vw = viewportSize.width.toFloat()
  val vh = viewportSize.height.toFloat()
  val horizontalPadding = (vw * 0.06f).coerceIn(16f, 48f)
  val availableW = (vw - horizontalPadding).coerceAtLeast(48f)
  val fitZoom = (availableW / doc.totalWidth.coerceAtLeast(1f)).coerceIn(0.03f, 20f)
  val minZoom = minOf(FREE_CANVAS_MIN_ZOOM, fitZoom * 0.5f).coerceAtLeast(0.02f)
  val maxZoom = maxOf(FREE_CANVAS_MAX_ZOOM, fitZoom * 20f)
  val clampedZoom = fitZoom.coerceIn(minZoom, maxZoom)
  val scaledW = doc.totalWidth * clampedZoom
  val panX = (vw - scaledW) * 0.5f
  val defaultTopAnchor = (vh * 0.14f).coerceIn(24f, 180f)
  val preferredTopY =
    if (topClearancePx > 0f) (topClearancePx + 14f).coerceAtMost(240f)
    else defaultTopAnchor
  val pan =
    clampFreeCanvasPan(
      pan = Offset(panX, preferredTopY),
      zoom = clampedZoom,
      viewportSize = viewportSize,
      canvasWidth = doc.totalWidth,
      canvasHeight = doc.totalHeight,
      minZoom = minZoom,
      maxZoom = maxZoom,
      isPdf = true,
    )
  return pan to clampedZoom
}

object FreeCanvasPdfStorage {
  private const val PDF_DIR_NAME = "pdf_slots"
  private const val PDF_VIEW_CACHE_DIR_NAME = "pdf_view_cache"
  const val CACHE_VIEW_PDF_PREFIX = "cache_view_"
  private const val MAX_OPEN_RENDERER_SESSIONS = 2
  private const val MAX_FALLBACK_TEXT_SCAN_BYTES = 32L * 1024L * 1024L

  private data class OpenPdfRendererSession(
    val path: String,
    val fileLength: Long,
    val lastModified: Long,
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
  ) {
    fun closeQuietly() {
      runCatching { renderer.close() }
      runCatching { pfd.close() }
    }
  }

  private val rendererLock = Any()
  private val openSessions = ArrayDeque<OpenPdfRendererSession>()

  private fun <T> withPdfRendererLocked(file: File, block: (PdfRenderer) -> T): T? {
    if (!file.isFile || !file.canRead() || file.length() <= 0L) return null
    val path = file.absolutePath
    val fileLen = file.length()
    val modTime = file.lastModified()
    synchronized(rendererLock) {
      for (attempt in 0 until 2) {
        var session =
          openSessions.firstOrNull {
            it.path == path && it.fileLength == fileLen && it.lastModified == modTime
          }
        if (session == null) {
          val stale = openSessions.firstOrNull { it.path == path }
          if (stale != null) {
            openSessions.remove(stale)
            stale.closeQuietly()
          }
          while (openSessions.size >= MAX_OPEN_RENDERER_SESSIONS) {
            openSessions.removeFirst().closeQuietly()
          }
          val pfd =
            runCatching {
              ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }.getOrNull() ?: return null
          val renderer =
            runCatching { PdfRenderer(pfd) }.getOrElse {
              runCatching { pfd.close() }
              return null
            }
          session = OpenPdfRendererSession(path, fileLen, modTime, pfd, renderer)
          openSessions.addLast(session)
        } else {
          openSessions.remove(session)
          openSessions.addLast(session)
        }
        try {
          return block(session.renderer)
        } catch (_: Throwable) {
          openSessions.remove(session)
          session.closeQuietly()
        }
      }
      return null
    }
  }

  fun closeRendererForFile(file: File) {
    val path = file.absolutePath
    synchronized(rendererLock) {
      val matches = openSessions.filter { it.path == path }
      matches.forEach {
        openSessions.remove(it)
        it.closeQuietly()
      }
    }
  }

  fun closeAllRenderers() {
    synchronized(rendererLock) {
      while (openSessions.isNotEmpty()) {
        openSessions.removeFirst().closeQuietly()
      }
    }
  }

  fun pdfDirectory(context: Context): File =
    File(context.filesDir, PDF_DIR_NAME).apply { mkdirs() }

  fun pdfViewCacheDirectory(context: Context): File =
    File(context.cacheDir, PDF_VIEW_CACHE_DIR_NAME).apply { mkdirs() }

  fun isCacheViewPdfId(pdfFileId: String): Boolean = pdfFileId.startsWith(CACHE_VIEW_PDF_PREFIX)

  fun allocatePdfFileId(): String = UUID.randomUUID().toString().replace("-", "")

  fun allocateCacheViewPdfId(): String = "$CACHE_VIEW_PDF_PREFIX${allocatePdfFileId()}"

  fun sanitizePdfFileId(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { allocatePdfFileId() }

  fun pdfFileForId(context: Context, pdfFileId: String): File {
    val safeId = sanitizePdfFileId(pdfFileId)
    val dir =
      if (isCacheViewPdfId(safeId)) pdfViewCacheDirectory(context)
      else pdfDirectory(context)
    return File(dir, "$safeId.pdf")
  }

  fun clearPdfViewCache(context: Context) {
    val dir = File(context.cacheDir, PDF_VIEW_CACHE_DIR_NAME)
    if (!dir.exists()) return
    dir.listFiles()?.forEach { file ->
      closeRendererForFile(file)
      runCatching { file.delete() }
    }
    runCatching { dir.delete() }
  }

  fun promoteCachePdfToPersistentFile(
    context: Context,
    cachePdfFileId: String,
    persistentPdfFileId: String,
  ): File? {
    val srcFile = pdfFileForId(context, cachePdfFileId)
    if (!srcFile.isFile || srcFile.length() < 8L) return null
    val destFile = pdfFileForId(context, persistentPdfFileId)
    closeRendererForFile(srcFile)
    closeRendererForFile(destFile)
    destFile.parentFile?.mkdirs()
    val copied =
      runCatching {
        FileInputStream(srcFile).use { input ->
          FileOutputStream(destFile).use { output ->
            input.copyTo(output, bufferSize = 64 * 1024)
            output.flush()
          }
        }
        destFile.isFile && destFile.length() >= 8L
      }.getOrDefault(false)
    if (!copied) {
      runCatching { destFile.delete() }
      return null
    }
    runCatching { srcFile.delete() }
    return destFile
  }

  fun writePdfBytes(context: Context, pdfFileId: String, bytes: ByteArray): File {
    val file = pdfFileForId(context, pdfFileId)
    closeRendererForFile(file)
    file.parentFile?.mkdirs()
    FileOutputStream(file).use { out ->
      out.write(bytes)
      out.flush()
    }
    return file
  }

  fun importTempPdfFile(context: Context, srcFile: File, pdfFileId: String): File? {
    if (!srcFile.isFile || srcFile.length() < 8L) {
      runCatching { srcFile.delete() }
      return null
    }
    val destFile = pdfFileForId(context, pdfFileId)
    closeRendererForFile(destFile)
    destFile.parentFile?.mkdirs()
    if (destFile.exists()) {
      runCatching { destFile.delete() }
    }
    if (runCatching { srcFile.renameTo(destFile) }.getOrDefault(false) && destFile.isFile) {
      return destFile
    }
    val copied =
      runCatching {
        FileInputStream(srcFile).use { input ->
          FileOutputStream(destFile).use { output ->
            input.copyTo(output, bufferSize = 64 * 1024)
            output.flush()
          }
        }
        destFile.isFile && destFile.length() >= 8L
      }.getOrDefault(false)
    runCatching { srcFile.delete() }
    if (!copied) {
      runCatching { destFile.delete() }
      return null
    }
    return destFile
  }

  fun readPdfBytes(context: Context, pdfFileId: String): ByteArray? {
    val file = pdfFileForId(context, pdfFileId)
    if (!file.isFile || !file.canRead()) return null
    return runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }
  }

  fun deletePdfFileIfExists(context: Context, pdfFileId: String): Boolean {
    val file = pdfFileForId(context, pdfFileId)
    closeRendererForFile(file)
    return if (file.exists()) runCatching { file.delete() }.getOrDefault(false) else false
  }

  fun copyUriToPdfFile(
    context: Context,
    uri: Uri,
    pdfFileId: String,
  ): File? {
    val destFile = pdfFileForId(context, pdfFileId)
    closeRendererForFile(destFile)
    destFile.parentFile?.mkdirs()
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(destFile).use { output ->
          input.copyTo(output, bufferSize = 64 * 1024)
          output.flush()
        }
      } ?: return null
      if (!destFile.isFile || destFile.length() < 8L) {
        destFile.delete()
        return null
      }
      destFile
    }.getOrElse {
      destFile.delete()
      null
    }
  }

  fun extractUriDisplayName(context: Context, uri: Uri): String? {
    val queriedName =
      runCatching {
        context.contentResolver
          .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
          }
      }.getOrNull()
    val rawName = queriedName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment
    return rawName?.let { stripPdfExtension(it).takeIf { clean -> clean.isNotBlank() } }
  }

  fun extractUriRawFileName(context: Context, uri: Uri): String? {
    val queriedName =
      runCatching {
        context.contentResolver
          .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
          }
      }.getOrNull()
    return queriedName?.takeIf { it.isNotBlank() }
      ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
  }

  fun extractUriStoragePath(context: Context, uri: Uri): String? {
    if (uri.scheme.equals("file", ignoreCase = true)) {
      return uri.path?.takeIf { it.isNotBlank() }
    }
    val dataColumnPath =
      runCatching {
        context.contentResolver
          .query(uri, arrayOf("_data"), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
          }
      }.getOrNull()?.takeIf { it.isNotBlank() }
    if (dataColumnPath != null) return dataColumnPath
    val decodedLast = Uri.decode(uri.lastPathSegment.orEmpty()).trim()
    if (decodedLast.startsWith("primary:", ignoreCase = true)) {
      val rel = decodedLast.substringAfter(':').trimStart('/')
      if (rel.isNotBlank()) return "/storage/emulated/0/$rel"
    }
    if (decodedLast.contains('/')) {
      return decodedLast
    }
    val decodedPath = Uri.decode(uri.path.orEmpty()).trim()
    if (decodedPath.startsWith("/document/primary:", ignoreCase = true)) {
      val rel = decodedPath.substringAfter(':').trimStart('/')
      if (rel.isNotBlank()) return "/storage/emulated/0/$rel"
    }
    val fileName = extractUriRawFileName(context, uri)
    return if (decodedPath.isNotBlank()) decodedPath else fileName
  }

  fun stripPdfExtension(fileName: String): String {
    val baseSegment = fileName.substringAfterLast('/').substringAfterLast(':')
    val trimmed = baseSegment.trim()
    return if (trimmed.lowercase().endsWith(".pdf") && trimmed.length > 4) {
      trimmed.dropLast(4).trim()
    } else {
      trimmed
    }
  }

  fun parsePdfPageSizes(file: File): List<Pair<Float, Float>>? {
    if (!file.isFile || file.length() <= 0L) return null
    val rendererResult =
      withPdfRendererLocked(file) { renderer ->
        val count = renderer.pageCount
        if (count <= 0) return@withPdfRendererLocked null
        val sizes = ArrayList<Pair<Float, Float>>(count)
        for (i in 0 until count) {
          renderer.openPage(i).use { page ->
            sizes.add(
              page.width.toFloat().coerceAtLeast(32f) to
                page.height.toFloat().coerceAtLeast(32f)
            )
          }
        }
        sizes
      }
    if (!rendererResult.isNullOrEmpty()) return rendererResult
    return parsePdfPageSizesFallback(file)
  }

  private fun parsePdfPageSizesFallback(file: File): List<Pair<Float, Float>>? {
    if (file.length() > MAX_FALLBACK_TEXT_SCAN_BYTES) return null
    val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
    if (bytes.size < 8) return null
    val header = String(bytes, 0, minOf(16, bytes.size), Charsets.US_ASCII)
    if (!header.startsWith("%PDF-")) return null
    val text = String(bytes, Charsets.ISO_8859_1)
    val pageDictRegex = Regex("<<(?:(?!>>).)*?/Type\\s*/Page(?!s)\\b(?:(?!>>).)*?>>", setOf(RegexOption.DOT_MATCHES_ALL))
    val mediaBoxRegex = Regex("/(?:CropBox|MediaBox)\\s*\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)\\s*]")
    val rotateRegex = Regex("/Rotate\\s+(\\d+)")
    val sizes = ArrayList<Pair<Float, Float>>()
    for (match in pageDictRegex.findAll(text)) {
      val dict = match.value
      val box = mediaBoxRegex.find(dict) ?: continue
      val x1 = box.groupValues[1].toFloatOrNull() ?: continue
      val y1 = box.groupValues[2].toFloatOrNull() ?: continue
      val x2 = box.groupValues[3].toFloatOrNull() ?: continue
      val y2 = box.groupValues[4].toFloatOrNull() ?: continue
      var w = kotlin.math.abs(x2 - x1).coerceAtLeast(32f)
      var h = kotlin.math.abs(y2 - y1).coerceAtLeast(32f)
      val rotate = (rotateRegex.find(dict)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0) % 360
      if (rotate == 90 || rotate == 270) {
        val tmp = w
        w = h
        h = tmp
      }
      sizes.add(w to h)
    }
    return sizes.takeIf { it.isNotEmpty() }
  }

  fun renderPdfPageToBitmapSync(
    file: File,
    pageIndex: Int,
    targetWidthPx: Int,
    targetHeightPx: Int,
  ): Bitmap? {
    if (!file.isFile || pageIndex < 0) return null
    val safeW = targetWidthPx.coerceIn(32, 2048)
    val safeH = targetHeightPx.coerceIn(32, FreeCanvasPdfBitmapCache.MAX_SINGLE_PAGE_HEIGHT_PX)
    return withPdfRendererLocked(file) { renderer ->
      if (pageIndex >= renderer.pageCount) return@withPdfRendererLocked null
      val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
      try {
        bitmap.eraseColor(AndroidColor.WHITE)
        renderer.openPage(pageIndex).use { page ->
          page.render(
            bitmap,
            Rect(0, 0, safeW, safeH),
            null,
            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
          )
        }
        bitmap
      } catch (t: Throwable) {
        bitmap.recycle()
        throw t
      }
    }
  }

  fun renderPdfPageTileToBitmapSync(
    file: File,
    pageIndex: Int,
    fullWidthPx: Int,
    fullHeightPx: Int,
    tileTopPx: Int,
    tileHeightPx: Int,
  ): Bitmap? {
    if (!file.isFile || pageIndex < 0) return null
    val safeW = fullWidthPx.coerceIn(32, 2048)
    val safeFullH = fullHeightPx.coerceIn(32, FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX)
    val safeTileTop = tileTopPx.coerceIn(0, (safeFullH - 1).coerceAtLeast(0))
    val maxTileH = (safeFullH - safeTileTop).coerceAtLeast(1)
    val safeTileH = tileHeightPx.coerceIn(1, minOf(FreeCanvasPdfBitmapCache.MAX_SINGLE_PAGE_HEIGHT_PX, maxTileH))
    return withPdfRendererLocked(file) { renderer ->
      if (pageIndex >= renderer.pageCount) return@withPdfRendererLocked null
      val bitmap = Bitmap.createBitmap(safeW, safeTileH, Bitmap.Config.ARGB_8888)
      try {
        bitmap.eraseColor(AndroidColor.WHITE)
        renderer.openPage(pageIndex).use { page ->
          val matrix =
            Matrix().apply {
              setScale(
                safeW.toFloat() / page.width.toFloat().coerceAtLeast(1f),
                safeFullH.toFloat() / page.height.toFloat().coerceAtLeast(1f),
              )
              postTranslate(0f, -safeTileTop.toFloat())
            }
          page.render(
            bitmap,
            Rect(0, 0, safeW, safeTileH),
            matrix,
            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
          )
        }
        bitmap
      } catch (t: Throwable) {
        bitmap.recycle()
        throw t
      }
    }
  }

  internal fun createTestPdfBytes(pageSizes: List<Pair<Int, Int>>): ByteArray {
    val safePages =
      if (pageSizes.isEmpty()) listOf(612 to 792)
      else pageSizes.map { (w, h) -> w.coerceAtLeast(64) to h.coerceAtLeast(64) }
    val out = ByteArrayOutputStream()
    fun writeAscii(s: String) {
      out.write(s.toByteArray(Charsets.US_ASCII))
    }
    writeAscii("%PDF-1.4\n")
    val offsets = ArrayList<Int>(2 + safePages.size + 1)
    offsets.add(0) // object 0 unused

    offsets.add(out.size())
    writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

    val kidsRefs = (0 until safePages.size).joinToString(" ") { "${it + 3} 0 R" }
    offsets.add(out.size())
    writeAscii("2 0 obj\n<< /Type /Pages /Kids [$kidsRefs] /Count ${safePages.size} >>\nendobj\n")

    safePages.forEachIndexed { idx, (w, h) ->
      offsets.add(out.size())
      writeAscii("${idx + 3} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] >>\nendobj\n")
    }

    val xrefOffset = out.size()
    val totalObjects = 2 + safePages.size + 1
    writeAscii("xref\n0 $totalObjects\n")
    writeAscii("0000000000 65535 f \n")
    for (i in 1 until totalObjects) {
      writeAscii(String.format(java.util.Locale.US, "%010d 00000 n \n", offsets[i]))
    }
    writeAscii("trailer\n<< /Size $totalObjects /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
    return out.toByteArray()
  }
}

internal object FreeCanvasPdfBitmapCache {
  private const val CACHE_SIZE_BYTES = 128 * 1024 * 1024 // 128 MB LRU cap
  private const val THUMBNAIL_CACHE_SIZE_BYTES = 8 * 1024 * 1024 // 8 MB LRU cap for slot card previews
  const val DEFAULT_THUMBNAIL_MAX_PX = 192
  private const val THUMB_DISK_CACHE_DIR = "pdf_thumbs"
  private const val THUMB_DISK_CACHE_WEBP_QUALITY = 78
  @Volatile private var lastThumbCacheDir: File? = null
  const val MAX_SINGLE_PAGE_HEIGHT_PX = 4096
  const val TILE_HEIGHT_PX = 1440
  const val MAX_TALL_FULL_HEIGHT_PX = 40000
  private val WIDTH_TIERS = intArrayOf(400, 720, 1080, 1440, 2048)
  private val renderDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
  private val renderScope = CoroutineScope(SupervisorJob() + renderDispatcher)
  private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

  data class FallbackTileSlicePiece(
    val bitmap: Bitmap,
    val srcOffsetX: Int,
    val srcOffsetY: Int,
    val srcWidth: Int,
    val srcHeight: Int,
    val worldTop: Float,
    val worldBottom: Float,
  )

  private data class InFlightRender(
    val pdfFileId: String,
    val pageIndex: Int,
    val tileIndex: Int?,
    val job: Job,
  )

  private val lruCache =
    object : LruCache<String, Bitmap>(CACHE_SIZE_BYTES) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
  private val thumbnailLruCache =
    object : LruCache<String, Bitmap>(THUMBNAIL_CACHE_SIZE_BYTES) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
  private val inFlightRenders = HashMap<String, InFlightRender>()
  private val inFlightThumbnails = HashMap<String, Job>()
  private val failedThumbnails = HashSet<String>()
  private val visiblePagesByPdf = HashMap<String, Set<Int>>()
  private val visibleTileRangesByPdf = HashMap<String, Map<Int, IntRange>>()
  private val failedPagesByPdf = HashMap<String, MutableSet<Int>>()
  private val lock = Any()

  private fun cacheKey(pdfFileId: String, pageIndex: Int, bucketWidthPx: Int): String =
    "$pdfFileId|$pageIndex|$bucketWidthPx"

  private fun thumbnailCacheKey(pdfFileId: String, maxSidePx: Int): String =
    "$pdfFileId|thumb|$maxSidePx"

  private fun tileCacheKey(
    pdfFileId: String,
    pageIndex: Int,
    bucketWidthPx: Int,
    tileIndex: Int,
  ): String = "$pdfFileId|$pageIndex|tile|$bucketWidthPx|$tileIndex"

  fun hasFailedPage(pdfFileId: String, pageIndex: Int): Boolean =
    synchronized(lock) { failedPagesByPdf[pdfFileId]?.contains(pageIndex) == true }

  private fun quantizeTierWidth(desiredWidthPx: Float): Int {
    val safeDesired = desiredWidthPx.takeIf { it.isFinite() } ?: 720f
    return WIDTH_TIERS.firstOrNull { it >= safeDesired } ?: WIDTH_TIERS.last()
  }

  fun quantizeRenderWidth(desiredWidthPx: Float, pageWidth: Float, pageHeight: Float): Pair<Int, Int> {
    val aspect = (pageHeight / pageWidth.coerceAtLeast(1f)).coerceIn(0.15f, 8f)
    val bucketW = quantizeTierWidth(desiredWidthPx)
    val rawH = (bucketW * aspect).toInt().coerceAtLeast(64)
    return if (rawH > MAX_SINGLE_PAGE_HEIGHT_PX) {
      val adjustedW = (MAX_SINGLE_PAGE_HEIGHT_PX / aspect).toInt().coerceIn(64, WIDTH_TIERS.last())
      adjustedW to MAX_SINGLE_PAGE_HEIGHT_PX
    } else {
      bucketW to rawH
    }
  }

  /**
   * Computes full-resolution width & total height without crushing narrow/tall single-page PDFs
   * down to MAX_SINGLE_PAGE_HEIGHT_PX; callers tile vertically when shouldUseTiledRendering returns true.
   */
  fun computeFullTargetSize(
    desiredWidthPx: Float,
    pageWidth: Float,
    pageHeight: Float,
  ): Pair<Int, Int> {
    val bucketW = quantizeTierWidth(desiredWidthPx)
    val aspect = (pageHeight / pageWidth.coerceAtLeast(1f)).coerceAtLeast(0.05f)
    val rawH = (bucketW * aspect).roundToInt().coerceAtLeast(64)
    return if (rawH > MAX_TALL_FULL_HEIGHT_PX) {
      val adjustedW = (MAX_TALL_FULL_HEIGHT_PX / aspect).roundToInt().coerceIn(64, bucketW)
      adjustedW to MAX_TALL_FULL_HEIGHT_PX
    } else {
      bucketW to rawH
    }
  }

  fun shouldUseTiledRendering(
    pageWidth: Float,
    pageHeight: Float,
    fullHeightPx: Int,
  ): Boolean {
    val aspect = pageHeight / pageWidth.coerceAtLeast(1f)
    return fullHeightPx > MAX_SINGLE_PAGE_HEIGHT_PX && aspect > 2.2f
  }

  fun tileCountForFullHeight(fullHeightPx: Int): Int =
    ceil(fullHeightPx / TILE_HEIGHT_PX.toFloat()).toInt().coerceAtLeast(1)

  fun visibleTileRange(
    page: FreeCanvasPdfPage,
    fullHeightPx: Int,
    visTopWorld: Float,
    visBotWorld: Float,
    padTiles: Int = 1,
  ): IntRange {
    val tileCount = tileCountForFullHeight(fullHeightPx)
    val pageH = page.height.coerceAtLeast(1f)
    val fracTop = ((visTopWorld - page.top) / pageH).coerceIn(0f, 1f)
    val fracBot = ((visBotWorld - page.top) / pageH).coerceIn(fracTop, 1f)
    val firstRaw = ((fracTop * fullHeightPx) / TILE_HEIGHT_PX).toInt()
    val lastRaw = ((fracBot * fullHeightPx) / TILE_HEIGHT_PX).toInt()
    val firstTile = (firstRaw - padTiles).coerceIn(0, tileCount - 1)
    val lastTile = (lastRaw + padTiles).coerceIn(firstTile, tileCount - 1)
    return firstTile..lastTile
  }

  fun findFallbackTileSlices(
    pdfFileId: String,
    page: FreeCanvasPdfPage,
    excludeFullWidthPx: Int,
    fracTop: Float,
    fracBot: Float,
  ): List<FallbackTileSlicePiece> {
    if (page.isBlankAppended || page.sourcePdfPageIndex < 0) return emptyList()
    val srcPageIndex = page.sourcePdfPageIndex
    val safeFracTop = fracTop.coerceIn(0f, 1f)
    val safeFracBot = fracBot.coerceIn(safeFracTop, 1f)
    if (safeFracBot <= safeFracTop) return emptyList()

    // Check any cached full-page bitmap first (covers zooming from whole-page view into tiled view)
    getCachedFullPageBitmap(pdfFileId, srcPageIndex)?.let { fullBmp ->
      val bmpW = fullBmp.width.coerceAtLeast(1)
      val bmpH = fullBmp.height.coerceAtLeast(1)
      val srcY = (safeFracTop * bmpH).toInt().coerceIn(0, (bmpH - 1).coerceAtLeast(0))
      val srcBotY = kotlin.math.ceil(safeFracBot * bmpH).toInt().coerceIn(srcY + 1, bmpH)
      val srcH = (srcBotY - srcY).coerceAtLeast(1)
      return listOf(
        FallbackTileSlicePiece(
          bitmap = fullBmp,
          srcOffsetX = 0,
          srcOffsetY = srcY,
          srcWidth = bmpW,
          srcHeight = srcH,
          worldTop = page.top + safeFracTop * page.height,
          worldBottom = page.top + safeFracBot * page.height,
        )
      )
    }

    // Check alternate width tiers (highest tier first) for contiguous cached tile coverage
    for (i in WIDTH_TIERS.lastIndex downTo 0) {
      val altTierW = WIDTH_TIERS[i]
      val (altW, altFullH) =
        computeFullTargetSize(
          desiredWidthPx = altTierW.toFloat(),
          pageWidth = page.width,
          pageHeight = page.height,
        )
      if (altW == excludeFullWidthPx && altFullH > MAX_SINGLE_PAGE_HEIGHT_PX) continue
      if (!shouldUseTiledRendering(page.width, page.height, altFullH)) {
        val altFullBmp = lruCache.get(cacheKey(pdfFileId, srcPageIndex, quantizeTierWidth(altTierW.toFloat())))
        if (altFullBmp != null && !altFullBmp.isRecycled) {
          val bmpW = altFullBmp.width.coerceAtLeast(1)
          val bmpH = altFullBmp.height.coerceAtLeast(1)
          val srcY = (safeFracTop * bmpH).toInt().coerceIn(0, (bmpH - 1).coerceAtLeast(0))
          val srcBotY = kotlin.math.ceil(safeFracBot * bmpH).toInt().coerceIn(srcY + 1, bmpH)
          return listOf(
            FallbackTileSlicePiece(
              bitmap = altFullBmp,
              srcOffsetX = 0,
              srcOffsetY = srcY,
              srcWidth = bmpW,
              srcHeight = (srcBotY - srcY).coerceAtLeast(1),
              worldTop = page.top + safeFracTop * page.height,
              worldBottom = page.top + safeFracBot * page.height,
            )
          )
        }
        continue
      }

      val altTileCount = tileCountForFullHeight(altFullH)
      val firstAltTile = ((safeFracTop * altFullH) / TILE_HEIGHT_PX).toInt().coerceIn(0, altTileCount - 1)
      val lastAltTile =
        (((safeFracBot * altFullH) - 1e-3f).coerceAtLeast(safeFracTop * altFullH) / TILE_HEIGHT_PX)
          .toInt()
          .coerceIn(firstAltTile, altTileCount - 1)
      val pieces = ArrayList<FallbackTileSlicePiece>(lastAltTile - firstAltTile + 1)
      var allPresent = true
      for (altIdx in firstAltTile..lastAltTile) {
        val altBmp = lruCache.get(tileCacheKey(pdfFileId, srcPageIndex, altW, altIdx))
        if (altBmp == null || altBmp.isRecycled) {
          allPresent = false
          break
        }
        val altTopPx = altIdx * TILE_HEIGHT_PX
        val altH = minOf(TILE_HEIGHT_PX, altFullH - altTopPx).coerceAtLeast(1)
        val altFracTop = altTopPx.toFloat() / altFullH.toFloat()
        val altFracBot = (altTopPx + altH).toFloat() / altFullH.toFloat()
        val overlapTopFrac = maxOf(safeFracTop, altFracTop)
        val overlapBotFrac = minOf(safeFracBot, altFracBot)
        if (overlapBotFrac <= overlapTopFrac) continue
        val localTopFrac = ((overlapTopFrac - altFracTop) / (altFracBot - altFracTop)).coerceIn(0f, 1f)
        val localBotFrac = ((overlapBotFrac - altFracTop) / (altFracBot - altFracTop)).coerceIn(localTopFrac, 1f)
        val srcY = (localTopFrac * altBmp.height).toInt().coerceIn(0, (altBmp.height - 1).coerceAtLeast(0))
        val srcBotY = kotlin.math.ceil(localBotFrac * altBmp.height).toInt().coerceIn(srcY + 1, altBmp.height)
        pieces.add(
          FallbackTileSlicePiece(
            bitmap = altBmp,
            srcOffsetX = 0,
            srcOffsetY = srcY,
            srcWidth = altBmp.width.coerceAtLeast(1),
            srcHeight = (srcBotY - srcY).coerceAtLeast(1),
            worldTop = page.top + overlapTopFrac * page.height,
            worldBottom = page.top + overlapBotFrac * page.height,
          )
        )
      }
      if (allPresent && pieces.isNotEmpty()) {
        return pieces
      }
    }
    return emptyList()
  }

  fun hasCachedRenderForVisibleSlice(
    pdfFileId: String,
    page: FreeCanvasPdfPage,
    desiredWidthPx: Float,
    visTopWorld: Float,
    visBotWorld: Float,
  ): Boolean {
    if (page.isBlankAppended || page.sourcePdfPageIndex < 0) return true
    val srcPageIndex = page.sourcePdfPageIndex
    val (fullW, fullH) = computeFullTargetSize(desiredWidthPx, page.width, page.height)
    if (!shouldUseTiledRendering(page.width, page.height, fullH)) {
      return getCachedBitmapForPage(pdfFileId, srcPageIndex) != null
    }
    val range = visibleTileRange(page, fullH, visTopWorld, visBotWorld, padTiles = 0)
    for (tileIdx in range) {
      val bmp = lruCache.get(tileCacheKey(pdfFileId, srcPageIndex, fullW, tileIdx))
      if (bmp != null && !bmp.isRecycled) return true
      val tileTopPx = tileIdx * TILE_HEIGHT_PX
      val tileH = minOf(TILE_HEIGHT_PX, fullH - tileTopPx).coerceAtLeast(1)
      val fracTop = tileTopPx.toFloat() / fullH.toFloat()
      val fracBot = (tileTopPx + tileH).toFloat() / fullH.toFloat()
      if (findFallbackTileSlices(pdfFileId, page, fullW, fracTop, fracBot).isNotEmpty()) {
        return true
      }
    }
    return false
  }

  fun updateVisiblePages(
    pdfFileId: String,
    visibleIndices: Set<Int>,
    visibleTileRanges: Map<Int, IntRange> = emptyMap(),
  ) {
    val toCancel = ArrayList<Job>()
    synchronized(lock) {
      visiblePagesByPdf[pdfFileId] = visibleIndices
      visibleTileRangesByPdf[pdfFileId] = visibleTileRanges
      val it = inFlightRenders.entries.iterator()
      while (it.hasNext()) {
        val entry = it.next()
        val info = entry.value
        if (info.pdfFileId != pdfFileId) continue
        val pageOffscreen = info.pageIndex !in visibleIndices
        val tileRange = visibleTileRanges[info.pageIndex]
        val tileOffscreen =
          info.tileIndex != null && tileRange != null && info.tileIndex !in tileRange
        if (pageOffscreen || tileOffscreen) {
          toCancel.add(info.job)
          it.remove()
        }
      }
    }
    toCancel.forEach { it.cancel() }
  }

  fun getCachedFullPageBitmap(pdfFileId: String, pageIndex: Int): Bitmap? {
    for (i in WIDTH_TIERS.lastIndex downTo 0) {
      val bmp = lruCache.get(cacheKey(pdfFileId, pageIndex, WIDTH_TIERS[i]))
      if (bmp != null && !bmp.isRecycled) {
        return bmp
      }
    }
    return null
  }

  fun getCachedBitmapForPage(pdfFileId: String, pageIndex: Int): Bitmap? {
    getCachedFullPageBitmap(pdfFileId, pageIndex)?.let { return it }
    val tilePrefix = "$pdfFileId|$pageIndex|tile|"
    val snapshot = lruCache.snapshot()
    for ((k, bmp) in snapshot) {
      if (k.startsWith(tilePrefix) && !bmp.isRecycled) {
        return bmp
      }
    }
    return null
  }

  fun getCachedPdfThumbnail(
    pdfFileId: String,
    maxSidePx: Int = DEFAULT_THUMBNAIL_MAX_PX,
  ): Bitmap? {
    val bmp = thumbnailLruCache.get(thumbnailCacheKey(pdfFileId, maxSidePx))
    return if (bmp != null && !bmp.isRecycled) bmp else null
  }

  internal fun seedPdfThumbnailForTesting(
    pdfFileId: String,
    bitmap: Bitmap,
    maxSidePx: Int = DEFAULT_THUMBNAIL_MAX_PX,
  ) {
    val key = thumbnailCacheKey(pdfFileId, maxSidePx)
    synchronized(lock) { failedThumbnails.remove(key) }
    thumbnailLruCache.put(key, bitmap)
  }

  fun cropBitmapToTopSquare(source: Bitmap, sidePx: Int): Bitmap {
    val safeSide = sidePx.coerceAtLeast(1)
    val srcW = source.width.coerceAtLeast(1)
    val srcH = source.height.coerceAtLeast(1)
    if (srcW == safeSide && srcH == safeSide && source.config == Bitmap.Config.RGB_565) {
      return source
    }
    val cropSide = minOf(srcW, srcH)
    val srcLeft = ((srcW - cropSide) / 2).coerceAtLeast(0)
    // Top-center crop matches ContentScale.Crop + Alignment.TopCenter on save slot preview plates.
    val srcRect = Rect(srcLeft, 0, srcLeft + cropSide, cropSide)
    val dstRect = Rect(0, 0, safeSide, safeSide)
    val out = Bitmap.createBitmap(safeSide, safeSide, Bitmap.Config.RGB_565)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(AndroidColor.WHITE)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, srcRect, dstRect, paint)
    return out
  }

  private fun safeThumbId(pdfFileId: String): String =
    pdfFileId.replace(Regex("[^A-Za-z0-9._-]"), "_")

  private fun thumbDiskCacheDir(context: Context): File {
    val dir = File(context.cacheDir, THUMB_DISK_CACHE_DIR)
    lastThumbCacheDir = dir
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  private fun thumbDiskFile(context: Context, pdfFileId: String, safeMax: Int): File =
    File(thumbDiskCacheDir(context), "${safeThumbId(pdfFileId)}_${safeMax}.webp")

  private fun readThumbFromDisk(context: Context, pdfFileId: String, safeMax: Int): Bitmap? {
    val file = thumbDiskFile(context, pdfFileId, safeMax)
    if (!file.isFile || file.length() <= 0L) return null
    return runCatching {
      val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
      val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
      if (decoded.isRecycled || decoded.width != safeMax || decoded.height != safeMax) {
        if (!decoded.isRecycled) decoded.recycle()
        return null
      }
      decoded
    }.getOrNull()
  }

  private fun writeThumbToDisk(context: Context, pdfFileId: String, safeMax: Int, bitmap: Bitmap) {
    runCatching {
      val file = thumbDiskFile(context, pdfFileId, safeMax)
      val tmp = File(file.parentFile, "${file.name}.tmp")
      val format =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          Bitmap.CompressFormat.WEBP_LOSSY
        } else {
          @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        }
      FileOutputStream(tmp).use { out ->
        if (!bitmap.compress(format, THUMB_DISK_CACHE_WEBP_QUALITY, out)) {
          tmp.delete()
          return
        }
      }
      if (!tmp.renameTo(file)) {
        tmp.copyTo(file, overwrite = true)
        tmp.delete()
      }
    }
  }

  fun renderPdfPage1ThumbnailSync(
    context: Context,
    pdfDoc: FreeCanvasPdfDocument,
    maxSidePx: Int = DEFAULT_THUMBNAIL_MAX_PX,
  ): Bitmap? {
    val page0 = pdfDoc.pages.firstOrNull() ?: return null
    val safeMax = maxSidePx.coerceIn(96, 512)
    val key = thumbnailCacheKey(pdfDoc.pdfFileId, safeMax)
    thumbnailLruCache.get(key)?.let { cached ->
      if (!cached.isRecycled) return cached
    }

    // Fast path: compact square WebP disk cache avoids re-opening PdfRenderer across launches
    readThumbFromDisk(context, pdfDoc.pdfFileId, safeMax)?.let { diskCached ->
      thumbnailLruCache.put(key, diskCached)
      return diskCached
    }

    if (page0.isBlankAppended || page0.sourcePdfPageIndex < 0) {
      val blank = Bitmap.createBitmap(safeMax, safeMax, Bitmap.Config.RGB_565)
      blank.eraseColor(AndroidColor.WHITE)
      thumbnailLruCache.put(key, blank)
      return blank
    }
    val srcPageIndex = page0.sourcePdfPageIndex
    val pageW = page0.width.coerceAtLeast(1f)
    val pageH = page0.height.coerceAtLeast(1f)
    val isTall = pageH > pageW * 1.6f

    // Reuse already-rendered full page 0 bitmap from RAM when available (non-tall pages)
    if (!isTall) {
      getCachedFullPageBitmap(pdfDoc.pdfFileId, srcPageIndex)?.let { fullCached ->
        val squared = runCatching { cropBitmapToTopSquare(fullCached, safeMax) }.getOrNull()
        if (squared != null && !squared.isRecycled) {
          thumbnailLruCache.put(key, squared)
          writeThumbToDisk(context, pdfDoc.pdfFileId, safeMax, squared)
          return squared
        }
      }
    }

    val pdfFile = FreeCanvasPdfStorage.pdfFileForId(context, pdfDoc.pdfFileId)
    val targetW: Int
    val targetH: Int
    if (pageW <= pageH) {
      targetW = safeMax
      targetH = (safeMax * (pageH / pageW)).roundToInt().coerceIn(safeMax, (safeMax * 2))
    } else {
      targetH = safeMax
      targetW = (safeMax * (pageW / pageH)).roundToInt().coerceIn(safeMax, (safeMax * 2))
    }

    val rendered =
      if (isTall) {
        val fullTargetH = (targetW * (pageH / pageW)).roundToInt().coerceIn(safeMax, MAX_TALL_FULL_HEIGHT_PX)
        FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
          file = pdfFile,
          pageIndex = srcPageIndex,
          fullWidthPx = targetW,
          fullHeightPx = fullTargetH,
          tileTopPx = 0,
          tileHeightPx = safeMax,
        ) ?: FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
          file = pdfFile,
          pageIndex = srcPageIndex,
          targetWidthPx = targetW,
          targetHeightPx = targetH,
        )
      } else {
        FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
          file = pdfFile,
          pageIndex = srcPageIndex,
          targetWidthPx = targetW,
          targetHeightPx = targetH,
        ) ?: FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
          file = pdfFile,
          pageIndex = srcPageIndex,
          fullWidthPx = targetW,
          fullHeightPx = targetH,
          tileTopPx = 0,
          tileHeightPx = safeMax,
        )
      }
    if (rendered != null && !rendered.isRecycled) {
      val squared = runCatching { cropBitmapToTopSquare(rendered, safeMax) }.getOrNull()
      if (squared !== rendered && !rendered.isRecycled) {
        rendered.recycle()
      }
      if (squared != null && !squared.isRecycled) {
        thumbnailLruCache.put(key, squared)
        writeThumbToDisk(context, pdfDoc.pdfFileId, safeMax, squared)
        return squared
      }
    }
    return null
  }

  fun getOrRequestPdfThumbnail(
    context: Context,
    pdfDoc: FreeCanvasPdfDocument,
    maxSidePx: Int = DEFAULT_THUMBNAIL_MAX_PX,
    onThumbnailReady: () -> Unit,
  ): Bitmap? {
    val page0 = pdfDoc.pages.firstOrNull() ?: return null
    val safeMax = maxSidePx.coerceIn(96, 512)
    val key = thumbnailCacheKey(pdfDoc.pdfFileId, safeMax)
    thumbnailLruCache.get(key)?.let { cached ->
      if (!cached.isRecycled) return cached
    }

    // Fast path: if full page 0 is already in RAM for a standard-aspect PDF, crop to square in <1ms
    val pageW = page0.width.coerceAtLeast(1f)
    val pageH = page0.height.coerceAtLeast(1f)
    if (!page0.isBlankAppended && page0.sourcePdfPageIndex >= 0 && pageH <= pageW * 1.6f) {
      getCachedFullPageBitmap(pdfDoc.pdfFileId, page0.sourcePdfPageIndex)?.let { fullCached ->
        val squared = runCatching { cropBitmapToTopSquare(fullCached, safeMax) }.getOrNull()
        if (squared != null && !squared.isRecycled) {
          thumbnailLruCache.put(key, squared)
          return squared
        }
      }
    }

    var shouldLaunch = false
    synchronized(lock) {
      if (key !in failedThumbnails && key !in inFlightThumbnails) {
        shouldLaunch = true
      }
    }
    if (shouldLaunch) {
      val appCtx = context.applicationContext
      val job =
        renderScope.launch {
          try {
            if (!isActive) return@launch
            val thumb = renderPdfPage1ThumbnailSync(appCtx, pdfDoc, maxSidePx)
            if (thumb != null) {
              runCatching { mainHandler.post { onThumbnailReady() } }
                .onFailure { onThumbnailReady() }
            } else if (isActive) {
              synchronized(lock) { failedThumbnails.add(key) }
            }
          } finally {
            synchronized(lock) {
              if (inFlightThumbnails[key] === coroutineContext[Job]) {
                inFlightThumbnails.remove(key)
              }
            }
          }
        }
      synchronized(lock) {
        if (key !in inFlightThumbnails) {
          inFlightThumbnails[key] = job
        } else {
          job.cancel()
        }
      }
    }
    return null
  }

  fun getOrRequestPageBitmap(
    context: Context,
    pdfFileId: String,
    page: FreeCanvasPdfPage,
    desiredWidthPx: Float,
    onBitmapReady: () -> Unit,
  ): Bitmap? {
    if (page.isBlankAppended || page.sourcePdfPageIndex < 0) return null
    val srcPageIndex = page.sourcePdfPageIndex
    val tierW = quantizeTierWidth(desiredWidthPx)
    val (targetW, targetH) = quantizeRenderWidth(desiredWidthPx, page.width, page.height)
    val key = cacheKey(pdfFileId, srcPageIndex, tierW)
    val cachedExact = lruCache.get(key)
    if (cachedExact != null && !cachedExact.isRecycled) {
      return cachedExact
    }

    // Prefer highest-resolution already-rendered copy of this page while the sharper copy renders
    val fallbackBitmap = getCachedBitmapForPage(pdfFileId, srcPageIndex)

    var jobToLaunch = false
    synchronized(lock) {
      val allowedVisible = visiblePagesByPdf[pdfFileId]
      val pageIsVisible = allowedVisible == null || srcPageIndex in allowedVisible
      val alreadyFailed = failedPagesByPdf[pdfFileId]?.contains(srcPageIndex) == true
      if (pageIsVisible && !alreadyFailed && key !in inFlightRenders) {
        jobToLaunch = true
      }
    }

    if (jobToLaunch) {
      val appCtx = context.applicationContext
      val job =
        renderScope.launch {
          try {
            if (!isActive) return@launch
            val isStillVisible =
              synchronized(lock) {
                val allowedVisible = visiblePagesByPdf[pdfFileId]
                allowedVisible == null || srcPageIndex in allowedVisible
              }
            if (!isStillVisible || !isActive) return@launch

            val file = FreeCanvasPdfStorage.pdfFileForId(appCtx, pdfFileId)
            val rendered =
              FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
                file = file,
                pageIndex = srcPageIndex,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
              )
            if (rendered != null) {
              val keep =
                isActive &&
                  synchronized(lock) {
                    val allowedVisible = visiblePagesByPdf[pdfFileId]
                    allowedVisible == null || srcPageIndex in allowedVisible
                  }
              if (keep) {
                lruCache.put(key, rendered)
                runCatching { mainHandler.post { onBitmapReady() } }
                  .onFailure { onBitmapReady() }
              } else {
                rendered.recycle()
              }
            } else if (isActive) {
              synchronized(lock) {
                failedPagesByPdf.getOrPut(pdfFileId) { HashSet() }.add(srcPageIndex)
              }
              runCatching { mainHandler.post { onBitmapReady() } }
                .onFailure { onBitmapReady() }
            }
          } finally {
            synchronized(lock) {
              if (inFlightRenders[key]?.job === coroutineContext[Job]) {
                inFlightRenders.remove(key)
              }
            }
          }
        }
      synchronized(lock) {
        if (key !in inFlightRenders) {
          inFlightRenders[key] = InFlightRender(pdfFileId, srcPageIndex, tileIndex = null, job = job)
        } else {
          job.cancel()
        }
      }
    }

    return fallbackBitmap
  }

  fun getOrRequestPageTileBitmap(
    context: Context,
    pdfFileId: String,
    page: FreeCanvasPdfPage,
    fullWidthPx: Int,
    fullHeightPx: Int,
    tileIndex: Int,
    tileTopPx: Int,
    tileHeightPx: Int,
    onBitmapReady: () -> Unit,
  ): Bitmap? {
    if (page.isBlankAppended || page.sourcePdfPageIndex < 0) return null
    val srcPageIndex = page.sourcePdfPageIndex
    val key = tileCacheKey(pdfFileId, srcPageIndex, fullWidthPx, tileIndex)
    val cachedExact = lruCache.get(key)
    if (cachedExact != null && !cachedExact.isRecycled) {
      return cachedExact
    }

    var jobToLaunch = false
    synchronized(lock) {
      val allowedVisible = visiblePagesByPdf[pdfFileId]
      val pageIsVisible = allowedVisible == null || srcPageIndex in allowedVisible
      val allowedTiles = visibleTileRangesByPdf[pdfFileId]?.get(srcPageIndex)
      val tileIsVisible = allowedTiles == null || tileIndex in allowedTiles
      val alreadyFailed = failedPagesByPdf[pdfFileId]?.contains(srcPageIndex) == true
      if (pageIsVisible && tileIsVisible && !alreadyFailed && key !in inFlightRenders) {
        jobToLaunch = true
      }
    }

    if (jobToLaunch) {
      val appCtx = context.applicationContext
      val job =
        renderScope.launch {
          try {
            if (!isActive) return@launch
            val isStillVisible =
              synchronized(lock) {
                val allowedVisible = visiblePagesByPdf[pdfFileId]
                val allowedTiles = visibleTileRangesByPdf[pdfFileId]?.get(srcPageIndex)
                (allowedVisible == null || srcPageIndex in allowedVisible) &&
                  (allowedTiles == null || tileIndex in allowedTiles)
              }
            if (!isStillVisible || !isActive) return@launch

            val file = FreeCanvasPdfStorage.pdfFileForId(appCtx, pdfFileId)
            val rendered =
              FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
                file = file,
                pageIndex = srcPageIndex,
                fullWidthPx = fullWidthPx,
                fullHeightPx = fullHeightPx,
                tileTopPx = tileTopPx,
                tileHeightPx = tileHeightPx,
              )
            if (!isActive) {
              rendered?.recycle()
              return@launch
            }
            if (rendered != null) {
              val keep =
                isActive &&
                  synchronized(lock) {
                    val allowedVisible = visiblePagesByPdf[pdfFileId]
                    val allowedTiles = visibleTileRangesByPdf[pdfFileId]?.get(srcPageIndex)
                    (allowedVisible == null || srcPageIndex in allowedVisible) &&
                      (allowedTiles == null || tileIndex in allowedTiles)
                  }
              if (keep) {
                lruCache.put(key, rendered)
                runCatching { mainHandler.post { onBitmapReady() } }
                  .onFailure { onBitmapReady() }
              } else {
                rendered.recycle()
              }
            } else if (isActive) {
              synchronized(lock) {
                failedPagesByPdf.getOrPut(pdfFileId) { HashSet() }.add(srcPageIndex)
              }
              runCatching { mainHandler.post { onBitmapReady() } }
                .onFailure { onBitmapReady() }
            }
          } finally {
            synchronized(lock) {
              if (inFlightRenders[key]?.job === coroutineContext[Job]) {
                inFlightRenders.remove(key)
              }
            }
          }
        }
      synchronized(lock) {
        if (key !in inFlightRenders) {
          inFlightRenders[key] =
            InFlightRender(pdfFileId, srcPageIndex, tileIndex = tileIndex, job = job)
        } else {
          job.cancel()
        }
      }
    }

    return null
  }

  fun clearForPdf(pdfFileId: String, context: Context? = null) {
    val prefix = "$pdfFileId|"
    val toCancel = ArrayList<Job>()
    synchronized(lock) {
      visiblePagesByPdf.remove(pdfFileId)
      visibleTileRangesByPdf.remove(pdfFileId)
      failedPagesByPdf.remove(pdfFileId)
      failedThumbnails.removeAll { it.startsWith(prefix) }
      val it = inFlightRenders.entries.iterator()
      while (it.hasNext()) {
        val entry = it.next()
        if (entry.value.pdfFileId == pdfFileId) {
          toCancel.add(entry.value.job)
          it.remove()
        }
      }
      val thumbIt = inFlightThumbnails.entries.iterator()
      while (thumbIt.hasNext()) {
        val entry = thumbIt.next()
        if (entry.key.startsWith(prefix)) {
          toCancel.add(entry.value)
          thumbIt.remove()
        }
      }
    }
    toCancel.forEach { it.cancel() }
    for (k in lruCache.snapshot().keys) {
      if (k.startsWith(prefix)) {
        lruCache.remove(k)
      }
    }
    for (k in thumbnailLruCache.snapshot().keys) {
      if (k.startsWith(prefix)) {
        thumbnailLruCache.remove(k)
      }
    }
    val dir = context?.let { File(it.cacheDir, THUMB_DISK_CACHE_DIR) } ?: lastThumbCacheDir
    if (dir != null && dir.isDirectory) {
      val safePrefix = "${safeThumbId(pdfFileId)}_"
      runCatching {
        dir.listFiles()?.forEach { file ->
          if (file.name.startsWith(safePrefix)) {
            file.delete()
          }
        }
      }
    }
  }

  fun trimForBackground(keepThumbnails: Boolean) {
    val toCancel = ArrayList<Job>()
    synchronized(lock) {
      inFlightRenders.values.forEach { toCancel.add(it.job) }
      inFlightRenders.clear()
      if (!keepThumbnails) {
        inFlightThumbnails.values.forEach { toCancel.add(it) }
        inFlightThumbnails.clear()
      }
    }
    toCancel.forEach { it.cancel() }
    lruCache.evictAll()
    if (!keepThumbnails) {
      thumbnailLruCache.evictAll()
    }
  }

  fun clearAllThumbnailsAndDiskCache(context: Context? = null) {
    trimForBackground(keepThumbnails = false)
    synchronized(lock) {
      visiblePagesByPdf.clear()
      visibleTileRangesByPdf.clear()
      failedPagesByPdf.clear()
      failedThumbnails.clear()
    }
    val dir = context?.let { File(it.cacheDir, THUMB_DISK_CACHE_DIR) } ?: lastThumbCacheDir
    if (dir != null && dir.isDirectory) {
      runCatching {
        dir.listFiles()?.forEach { file ->
          file.delete()
        }
      }
    }
  }
}
