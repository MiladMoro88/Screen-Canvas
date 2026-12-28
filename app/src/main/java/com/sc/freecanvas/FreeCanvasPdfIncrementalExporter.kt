package com.sc.freecanvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.sc.drawing.DrawingStroke
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.roundToInt

/**
 * High-performance ISO 32000-1 incremental PDF exporter for annotated PDF saves.
 *
 * Streams the original PDF bytes untouched (preserving all unmodified pages, vector text, links,
 * bookmarks, and original resolution with near-zero RAM) and appends compact Flate+SMask
 * annotation overlays strictly for pages that actually have strokes or text items.
 *
 * Supports both classic ASCII xref tables and PDF 1.5+ compressed `/Type /XRef` / `/ObjStm`
 * structures. Returns `false` before writing to [outputStream] if the source PDF is encrypted
 * or structurally unsupported so the caller can fall back safely.
 */
internal object FreeCanvasPdfIncrementalExporter {
  private const val COPY_BUFFER_BYTES = 64 * 1024
  private const val MAX_OVERLAY_DIM_PX = 2048
  private const val MAX_TAIL_SCAN_BYTES = 8192

  private data class XrefEntry(
    val type: Int, // 0 = free, 1 = uncompressed offset, 2 = compressed in ObjStm
    val field1: Long, // byte offset (type 1) or ObjStm object number (type 2)
    val field2: Int, // generation (type 1) or index inside ObjStm (type 2)
  )

  private data class PdfPageNode(
    val objNum: Int,
    val resourcesRaw: String?,
    val mediaBox: FloatArray?,
    val cropBox: FloatArray?,
    val rotate: Int,
  )

  private class PdfIndex(
    val raf: RandomAccessFile,
    val fileLen: Long,
    val prevXrefOffset: Long,
    val rootObjNum: Int,
    val initialSize: Int,
    val usesXRefStream: Boolean,
    val xref: HashMap<Int, XrefEntry>,
  ) {
    private val objStmCache = HashMap<Long, HashMap<Int, String>>()

    fun readObjectRaw(objNum: Int): String? {
      val entry = xref[objNum] ?: return null
      return when (entry.type) {
        1 -> readUncompressedObject(entry.field1)
        2 -> readCompressedObject(entry.field1, entry.field2)
        else -> null
      }
    }

    private fun readUncompressedObject(offset: Long): String? {
      if (offset < 0L || offset >= fileLen) return null
      val headerBuf = ByteArray(minOf(fileLen - offset, 256L).toInt())
      raf.seek(offset)
      raf.readFully(headerBuf)
      val header = headerBuf.toString(Charsets.ISO_8859_1)
      val objMarker = header.indexOf("obj")
      if (objMarker < 0) return null
      val bodyStart = offset + objMarker + 3
      val maxRead = minOf(fileLen - bodyStart, 512L * 1024L).toInt()
      if (maxRead <= 0) return null
      val buf = ByteArray(maxRead)
      raf.seek(bodyStart)
      raf.readFully(buf)
      val text = buf.toString(Charsets.ISO_8859_1)
      val endIdx = findTopLevelEndObj(text)
      return if (endIdx >= 0) text.substring(0, endIdx).trim() else text.trim()
    }

    private fun readStreamObject(offset: Long): Pair<String, ByteArray>? {
      if (offset < 0L || offset >= fileLen) return null
      val chunkLen = minOf(fileLen - offset, 4L * 1024L * 1024L).toInt()
      if (chunkLen <= 0) return null
      val rawBytes = ByteArray(chunkLen)
      raf.seek(offset)
      raf.readFully(rawBytes)
      val text = rawBytes.toString(Charsets.ISO_8859_1)
      val objMarker = text.indexOf("obj")
      if (objMarker < 0) return null
      val dictStart = text.indexOf("<<", objMarker)
      if (dictStart < 0) return null
      val dictEnd = findMatchingDictEnd(text, dictStart)
      if (dictEnd < 0) return null
      val dictStr = text.substring(dictStart, dictEnd + 2)
      val streamKw = text.indexOf("stream", dictEnd + 2)
      if (streamKw < 0) return null
      var dataStart = streamKw + 6
      if (dataStart < rawBytes.size && rawBytes[dataStart] == '\r'.code.toByte()) {
        dataStart++
        if (dataStart < rawBytes.size && rawBytes[dataStart] == '\n'.code.toByte()) dataStart++
      } else if (dataStart < rawBytes.size && rawBytes[dataStart] == '\n'.code.toByte()) {
        dataStart++
      }
      val declaredLen = extractDirectInt(dictStr, "/Length")
      val rawStream =
        if (declaredLen != null && declaredLen >= 0 && dataStart + declaredLen <= rawBytes.size) {
          rawBytes.copyOfRange(dataStart, dataStart + declaredLen)
        } else {
          val endStream = text.indexOf("endstream", dataStart)
          if (endStream < 0) return null
          var endPos = endStream
          if (endPos > dataStart && rawBytes[endPos - 1] == '\n'.code.toByte()) endPos--
          if (endPos > dataStart && rawBytes[endPos - 1] == '\r'.code.toByte()) endPos--
          rawBytes.copyOfRange(dataStart, endPos)
        }
      val filter = extractDirectName(dictStr, "/Filter")
      val decoded =
        when (filter) {
          null -> rawStream
          "/FlateDecode", "/Fl" -> inflateBytes(rawStream) ?: return null
          else -> return null
        }
      return dictStr to decoded
    }

    private fun readCompressedObject(objStmNum: Long, indexInStm: Int): String? {
      val cached = objStmCache[objStmNum]
      if (cached != null) return cached[indexInStm]
      val stmEntry = xref[objStmNum.toInt()] ?: return null
      if (stmEntry.type != 1) return null
      val (dict, bytes) = readStreamObject(stmEntry.field1) ?: return null
      val n = extractDirectInt(dict, "/N") ?: return null
      val first = extractDirectInt(dict, "/First") ?: return null
      if (n <= 0 || first < 0 || first > bytes.size) return null
      val headerText = bytes.copyOfRange(0, first).toString(Charsets.ISO_8859_1)
      val nums = headerText.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
      if (nums.size < n * 2) return null
      val pairs = ArrayList<Pair<Int, Int>>(n)
      for (i in 0 until n) {
        pairs.add(nums[i * 2] to nums[i * 2 + 1])
      }
      val parsed = HashMap<Int, String>(n)
      for (i in 0 until n) {
        val start = first + pairs[i].second
        val end = if (i + 1 < n) first + pairs[i + 1].second else bytes.size
        if (start in 0..end && end <= bytes.size) {
          parsed[i] = bytes.copyOfRange(start, end).toString(Charsets.ISO_8859_1).trim()
        }
      }
      objStmCache[objStmNum] = parsed
      return parsed[indexInStm]
    }
  }

  private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
    var bytesWritten: Long = 0L
      private set

    override fun write(b: Int) {
      delegate.write(b)
      bytesWritten++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
      delegate.write(b, off, len)
      bytesWritten += len
    }

    override fun flush() = delegate.flush()
  }

  /**
   * Attempts fast incremental PDF export. Returns `true` if the full valid PDF was written to
   * [outputStream], or `false` if the caller should use the fallback rasterizer (guaranteed zero
   * bytes written to [outputStream] when returning `false`).
   */
  fun tryExportIncremental(
    pdfFile: File,
    outputStream: OutputStream,
    pdfDoc: FreeCanvasPdfDocument,
    perPageContent: List<Triple<FreeCanvasPdfPage, List<DrawingStroke>, List<FreeCanvasTextItem>>>,
    bgColor: Color,
    context: Context?,
    uiState: FreeCanvasUiState,
    onProgress: ((Float) -> Unit)? = null,
    imageItems: List<FreeCanvasImageItem> = emptyList(),
  ): Boolean {
    if (!pdfFile.isFile || pdfFile.length() <= 0L) return false
    if (
      pdfDoc.pages.any { it.isBlankAppended } ||
        pdfDoc.pages.withIndex().any { (i, p) -> p.sourcePdfPageIndex != i }
    ) {
      return false
    }

    val modifiedEntries =
      perPageContent.filter { (page, strokes, texts) ->
        strokes.isNotEmpty() ||
          texts.isNotEmpty() ||
          imageItems.any { item ->
            val b = item.worldBounds(includeCrop = true)
            b.right >= page.left && b.left <= page.right && b.bottom >= page.top && b.top <= page.bottom
          }
      }

    // Pure passthrough when no page has annotations: stream file bytes directly in <50ms.
    if (modifiedEntries.isEmpty()) {
      streamFileToOutput(pdfFile, outputStream) { frac ->
        onProgress?.invoke(0.10f + frac * 0.88f)
      }
      outputStream.flush()
      onProgress?.invoke(1f)
      return true
    }

    // Parse & validate PDF structure BEFORE writing a single byte to outputStream.
    val index: PdfIndex
    val orderedPages: List<PdfPageNode>
    val pageDictSnapshots = HashMap<Int, String>()
    val indirectResourceSnapshots = HashMap<Int, String>()
    val indirectXObjectSnapshots = HashMap<Int, String>()
    val indirectContentsArrays = HashMap<Int, String>()
    val raf = runCatching { RandomAccessFile(pdfFile, "r") }.getOrNull() ?: return false
    try {
      index = buildPdfIndex(raf) ?: run {
        runCatching { raf.close() }
        return false
      }
      orderedPages = collectOrderedPages(index) ?: run {
        runCatching { raf.close() }
        return false
      }
      if (pdfDoc.pages.size != orderedPages.size) {
        runCatching { raf.close() }
        return false
      }
      val maxNeededPage = modifiedEntries.maxOf { it.first.pageIndex }
      if (maxNeededPage < 0 || maxNeededPage >= orderedPages.size) {
        runCatching { raf.close() }
        return false
      }
      // Pre-snapshot dicts for all modified pages so validation fails before writing bytes.
      for ((page, _, _) in modifiedEntries) {
        val node = orderedPages[page.pageIndex]
        val rawObj = index.readObjectRaw(node.objNum) ?: run {
          runCatching { raf.close() }
          return false
        }
        val dictStart = rawObj.indexOf("<<")
        val dictEnd = if (dictStart >= 0) findMatchingDictEnd(rawObj, dictStart) else -1
        if (dictStart < 0 || dictEnd < 0) {
          runCatching { raf.close() }
          return false
        }
        val dict = rawObj.substring(dictStart, dictEnd + 2)
        pageDictSnapshots[node.objNum] = dict
        val contentsRaw = extractValueRaw(dict, "/Contents")?.trim()
        val contentsRefNum = contentsRaw?.let { parseIndirectRefObjNum(it) }
        if (contentsRefNum != null && contentsRefNum !in indirectContentsArrays) {
          val contentsObjRaw = index.readObjectRaw(contentsRefNum)?.trim()
          if (contentsObjRaw != null && contentsObjRaw.startsWith("[") && contentsObjRaw.endsWith("]")) {
            indirectContentsArrays[contentsRefNum] =
              contentsObjRaw.substring(1, contentsObjRaw.length - 1).trim()
          }
        }
        val resVal = extractValueRaw(dict, "/Resources") ?: node.resourcesRaw
        if (resVal != null) {
          val refNum = parseIndirectRefObjNum(resVal)
          if (refNum != null) {
            val resRaw = index.readObjectRaw(refNum) ?: run {
              runCatching { raf.close() }
              return false
            }
            val rs = resRaw.indexOf("<<")
            val re = if (rs >= 0) findMatchingDictEnd(resRaw, rs) else -1
            if (rs < 0 || re < 0) {
              runCatching { raf.close() }
              return false
            }
            val resDict = resRaw.substring(rs, re + 2)
            indirectResourceSnapshots[refNum] = resDict
            val xoRef = extractValueRaw(resDict, "/XObject")?.let { parseIndirectRefObjNum(it) }
            if (xoRef != null && xoRef !in indirectXObjectSnapshots) {
              val xoRaw = index.readObjectRaw(xoRef) ?: run {
                runCatching { raf.close() }
                return false
              }
              val xs = xoRaw.indexOf("<<")
              val xe = if (xs >= 0) findMatchingDictEnd(xoRaw, xs) else -1
              if (xs < 0 || xe < 0) {
                runCatching { raf.close() }
                return false
              }
              indirectXObjectSnapshots[xoRef] = xoRaw.substring(xs, xe + 2)
            }
          } else {
            val xoRef = extractValueRaw(resVal, "/XObject")?.let { parseIndirectRefObjNum(it) }
            if (xoRef != null && xoRef !in indirectXObjectSnapshots) {
              val xoRaw = index.readObjectRaw(xoRef) ?: run {
                runCatching { raf.close() }
                return false
              }
              val xs = xoRaw.indexOf("<<")
              val xe = if (xs >= 0) findMatchingDictEnd(xoRaw, xs) else -1
              if (xs < 0 || xe < 0) {
                runCatching { raf.close() }
                return false
              }
              indirectXObjectSnapshots[xoRef] = xoRaw.substring(xs, xe + 2)
            }
          }
        }
      }
    } finally {
      runCatching { raf.close() }
    }

    // Stream original PDF bytes straight to outputStream (unmodified pages untouched!).
    val out = CountingOutputStream(outputStream)
    streamFileToOutput(pdfFile, out) { frac ->
      onProgress?.invoke(0.08f + frac * 0.30f)
    }
    // Ensure appended objects begin cleanly on a newline.
    out.write('\n'.code)

    val newObjOffsets = ArrayList<Pair<Int, Long>>()
    var nextObjNum = index.initialSize.coerceAtLeast(index.xref.keys.maxOrNull()?.plus(1) ?: 1)

    fun writeObj(objNum: Int, bodyBytes: ByteArray) {
      newObjOffsets.add(objNum to out.bytesWritten)
      out.write("$objNum 0 obj\n".toByteArray(Charsets.ISO_8859_1))
      out.write(bodyBytes)
      out.write("\nendobj\n".toByteArray(Charsets.ISO_8859_1))
    }

    fun writeStreamObj(objNum: Int, dictWithoutLength: String, data: ByteArray) {
      val header = "$objNum 0 obj\n$dictWithoutLength\nstream\n"
      newObjOffsets.add(objNum to out.bytesWritten)
      out.write(header.toByteArray(Charsets.ISO_8859_1))
      out.write(data)
      out.write("\nendstream\nendobj\n".toByteArray(Charsets.ISO_8859_1))
    }

    // Shared `q` graphics-state save stream for wrapping existing page content safely.
    val qWrapBytes = "q\n".toByteArray(Charsets.ISO_8859_1)
    val qWrapObjNum = nextObjNum++
    writeStreamObj(qWrapObjNum, "<< /Length ${qWrapBytes.size} >>", qWrapBytes)

    // Render & append overlays strictly for modified pages.
    modifiedEntries.forEachIndexed { idx, (page, pageStrokes, pageTexts) ->
      val node = orderedPages[page.pageIndex]
      val overlay =
        renderAnnotationOverlayStreamData(
          page = page,
          pageStrokes = pageStrokes,
          pageTexts = pageTexts,
          pdfDoc = pdfDoc,
          bgColor = bgColor,
          context = context,
          uiState = uiState,
          imageItems = imageItems,
        )
      if (overlay != null) {
        val (widthPx, heightPx, rgbDeflated, alphaDeflated) = overlay
        val smaskObjNum = nextObjNum++
        writeStreamObj(
          smaskObjNum,
          "<< /Type /XObject /Subtype /Image /Width $widthPx /Height $heightPx " +
            "/ColorSpace /DeviceGray /BitsPerComponent 8 /Filter /FlateDecode /Length ${alphaDeflated.size} >>",
          alphaDeflated,
        )
        val imgObjNum = nextObjNum++
        writeStreamObj(
          imgObjNum,
          "<< /Type /XObject /Subtype /Image /Width $widthPx /Height $heightPx " +
            "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode " +
            "/SMask $smaskObjNum 0 R /Length ${rgbDeflated.size} >>",
          rgbDeflated,
        )

        val xObjName = "/SCAnn$imgObjNum"
        val origPageDict = pageDictSnapshots.getValue(node.objNum)
        val origContentsRaw = extractValueRaw(origPageDict, "/Contents")?.trim()
        val hasOrigContents = !origContentsRaw.isNullOrEmpty()
        val box = node.cropBox ?: node.mediaBox ?: floatArrayOf(0f, 0f, page.width, page.height)
        val drawCmd =
          buildOverlayDrawCommand(box, node.rotate, xObjName, wrapQ = hasOrigContents)
            .toByteArray(Charsets.ISO_8859_1)
        val overlayStreamObjNum = nextObjNum++
        writeStreamObj(overlayStreamObjNum, "<< /Length ${drawCmd.size} >>", drawCmd)

        // Merge /XObject cleanly into a new /Resources dict (leaving shared dicts untouched).
        val baseResValue = extractValueRaw(origPageDict, "/Resources") ?: node.resourcesRaw
        val resDict =
          when {
            baseResValue == null -> "<< >>"
            parseIndirectRefObjNum(baseResValue) != null ->
              indirectResourceSnapshots[parseIndirectRefObjNum(baseResValue)] ?: "<< >>"
            else -> baseResValue
          }
        val existingXoValue = extractValueRaw(resDict, "/XObject")
        val mergedXoRefOrDict: String =
          when {
            existingXoValue == null -> "<< $xObjName $imgObjNum 0 R >>"
            parseIndirectRefObjNum(existingXoValue) != null -> {
              val baseXoDict =
                indirectXObjectSnapshots[parseIndirectRefObjNum(existingXoValue)] ?: "<< >>"
              val newXoObjNum = nextObjNum++
              writeObj(
                newXoObjNum,
                appendEntryToDict(baseXoDict, "$xObjName $imgObjNum 0 R")
                  .toByteArray(Charsets.ISO_8859_1),
              )
              "$newXoObjNum 0 R"
            }
            existingXoValue.startsWith("<<") -> appendEntryToDict(existingXoValue, "$xObjName $imgObjNum 0 R")
            else -> "<< $xObjName $imgObjNum 0 R >>"
          }
        val updatedResDict = setDictEntry(resDict, "/XObject", mergedXoRefOrDict)
        val newResObjNum = nextObjNum++
        writeObj(newResObjNum, updatedResDict.toByteArray(Charsets.ISO_8859_1))

        // Wrap original /Contents with q ... Q so annotations always draw in clean graphics state.
        val updatedContents =
          when {
            origContentsRaw.isNullOrEmpty() -> "[ $overlayStreamObjNum 0 R ]"
            origContentsRaw.startsWith("[") && origContentsRaw.endsWith("]") -> {
              val inner = origContentsRaw.substring(1, origContentsRaw.length - 1).trim()
              if (inner.isEmpty()) "[ $overlayStreamObjNum 0 R ]"
              else "[ $qWrapObjNum 0 R $inner $overlayStreamObjNum 0 R ]"
            }
            parseIndirectRefObjNum(origContentsRaw) in indirectContentsArrays -> {
              val flattened = indirectContentsArrays[parseIndirectRefObjNum(origContentsRaw)].orEmpty()
              if (flattened.isEmpty()) "[ $overlayStreamObjNum 0 R ]"
              else "[ $qWrapObjNum 0 R $flattened $overlayStreamObjNum 0 R ]"
            }
            else -> "[ $qWrapObjNum 0 R $origContentsRaw $overlayStreamObjNum 0 R ]"
          }

        val withRes = setDictEntry(origPageDict, "/Resources", "$newResObjNum 0 R")
        val updatedPageDict = setDictEntry(withRes, "/Contents", updatedContents)
        writeObj(node.objNum, updatedPageDict.toByteArray(Charsets.ISO_8859_1))
      }

      val frac = (idx + 1).toFloat() / modifiedEntries.size.toFloat()
      onProgress?.invoke(0.38f + frac * 0.54f)
    }

    onProgress?.invoke(0.94f)
    if (index.usesXRefStream) {
      writeIncrementalXRefStream(
        out = out,
        xrefObjNum = nextObjNum++,
        newSize = nextObjNum,
        rootObjNum = index.rootObjNum,
        prevXrefOffset = index.prevXrefOffset,
        entries = newObjOffsets,
      )
    } else {
      writeIncrementalAsciiXRef(
        out = out,
        newSize = nextObjNum,
        rootObjNum = index.rootObjNum,
        prevXrefOffset = index.prevXrefOffset,
        entries = newObjOffsets,
      )
    }
    out.flush()
    onProgress?.invoke(1f)
    return true
  }

  private fun streamFileToOutput(
    file: File,
    outputStream: OutputStream,
    onFraction: (Float) -> Unit,
  ) {
    val total = file.length().coerceAtLeast(1L)
    var copied = 0L
    val buf = ByteArray(COPY_BUFFER_BYTES)
    var lastReportedStep = -1
    FileInputStream(file).use { input ->
      while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        outputStream.write(buf, 0, read)
        copied += read
        val frac = (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val step = (frac * 40f).toInt()
        if (step != lastReportedStep) {
          lastReportedStep = step
          onFraction(frac)
        }
      }
    }
  }

  private data class OverlayStreamData(
    val widthPx: Int,
    val heightPx: Int,
    val rgbDeflated: ByteArray,
    val alphaDeflated: ByteArray,
  )

  private fun renderAnnotationOverlayStreamData(
    page: FreeCanvasPdfPage,
    pageStrokes: List<DrawingStroke>,
    pageTexts: List<FreeCanvasTextItem>,
    pdfDoc: FreeCanvasPdfDocument,
    bgColor: Color,
    context: Context?,
    uiState: FreeCanvasUiState,
    imageItems: List<FreeCanvasImageItem> = emptyList(),
  ): OverlayStreamData? {
    val cropW = page.width.coerceAtLeast(1f)
    val cropH = page.height.coerceAtLeast(1f)
    val maxDim = maxOf(cropW, cropH)
    val scale =
      if (maxDim > MAX_OVERLAY_DIM_PX) MAX_OVERLAY_DIM_PX.toFloat() / maxDim
      else minOf(2.0f, MAX_OVERLAY_DIM_PX.toFloat() / maxDim)
    val outW = (cropW * scale).roundToInt().coerceIn(1, MAX_OVERLAY_DIM_PX)
    val outH = (cropH * scale).roundToInt().coerceIn(1, MAX_OVERLAY_DIM_PX)

    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    try {
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(bitmap.asImageBitmap()),
        size = Size(outW.toFloat(), outH.toFloat()),
      ) {
        withTransform({
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
          translate(left = -page.left, top = -page.top)
        }) {
          val pageImages =
            imageItems.filter { item ->
              val b = item.worldBounds(includeCrop = true)
              b.right >= page.left && b.left <= page.right && b.bottom >= page.top && b.top <= page.bottom
            }
          drawInterleavedFreeCanvasContent(
            drawScope = this,
            strokes = pageStrokes,
            activeStroke = null,
            textItems = pageTexts,
            imageItems = pageImages,
            imageBitmapProvider = { fileId ->
              context?.let { FreeCanvasImageStorage.decodeBitmapCached(it, fileId) }
            },
            canvasBackgroundColor = bgColor,
            context = context,
            textPaletteColors = uiState.textPaletteColors,
            importedFonts = uiState.importedFonts,
            defaultTextFont = uiState.defaultTextFont,
            defaultCustomFontId = uiState.defaultCustomFontId,
            pathCache = null,
            cullBounds = null,
            worldWidth = pdfDoc.totalWidth,
            worldHeight = pdfDoc.totalHeight,
            pdfDocument = pdfDoc,
            pdfPageBitmapProvider = { null },
            checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
          )
        }
      }

      val pixelCount = outW * outH
      val pixels = IntArray(pixelCount)
      bitmap.getPixels(pixels, 0, outW, 0, 0, outW, outH)
      val rgb = ByteArray(pixelCount * 3)
      val alpha = ByteArray(pixelCount)
      var anyVisible = false
      var rgbIdx = 0
      for (i in 0 until pixelCount) {
        val c = pixels[i]
        val a = AndroidColor.alpha(c)
        alpha[i] = a.toByte()
        if (a > 0) {
          anyVisible = true
          rgb[rgbIdx++] = AndroidColor.red(c).toByte()
          rgb[rgbIdx++] = AndroidColor.green(c).toByte()
          rgb[rgbIdx++] = AndroidColor.blue(c).toByte()
        } else {
          rgb[rgbIdx++] = 0
          rgb[rgbIdx++] = 0
          rgb[rgbIdx++] = 0
        }
      }
      if (!anyVisible) return null
      return OverlayStreamData(
        widthPx = outW,
        heightPx = outH,
        rgbDeflated = deflateBytes(rgb),
        alphaDeflated = deflateBytes(alpha),
      )
    } finally {
      if (!bitmap.isRecycled) bitmap.recycle()
    }
  }

  private fun buildOverlayDrawCommand(
    box: FloatArray,
    rotate: Int,
    xObjName: String,
    wrapQ: Boolean,
  ): String {
    val x0 = box[0]
    val y0 = box[1]
    val x1 = box[2]
    val y1 = box[3]
    val minX = minOf(x0, x1)
    val maxX = maxOf(x0, x1)
    val minY = minOf(y0, y1)
    val maxY = maxOf(y0, y1)
    val bw = (maxX - minX).coerceAtLeast(1f)
    val bh = (maxY - minY).coerceAtLeast(1f)
    val fmt: (Float) -> String = { String.format(Locale.US, "%.4f", it) }
    val matrix =
      when (((rotate % 360) + 360) % 360) {
        90 -> "0 ${fmt(bh)} ${fmt(-bw)} 0 ${fmt(maxX)} ${fmt(minY)}"
        180 -> "${fmt(-bw)} 0 0 ${fmt(-bh)} ${fmt(maxX)} ${fmt(maxY)}"
        270 -> "0 ${fmt(-bh)} ${fmt(bw)} 0 ${fmt(minX)} ${fmt(maxY)}"
        else -> "${fmt(bw)} 0 0 ${fmt(bh)} ${fmt(minX)} ${fmt(minY)}"
      }
    return if (wrapQ) "Q\nq\n$matrix cm\n$xObjName Do\nQ\n" else "q\n$matrix cm\n$xObjName Do\nQ\n"
  }

  private fun writeIncrementalAsciiXRef(
    out: CountingOutputStream,
    newSize: Int,
    rootObjNum: Int,
    prevXrefOffset: Long,
    entries: List<Pair<Int, Long>>,
  ) {
    val xrefOffset = out.bytesWritten
    val sb = StringBuilder()
    sb.append("xref\n")
    val sorted = entries.sortedBy { it.first }
    var i = 0
    while (i < sorted.size) {
      val startNum = sorted[i].first
      var endIdx = i
      while (endIdx + 1 < sorted.size && sorted[endIdx + 1].first == sorted[endIdx].first + 1) {
        endIdx++
      }
      val count = endIdx - i + 1
      sb.append("$startNum $count\n")
      for (k in i..endIdx) {
        sb.append(String.format(Locale.US, "%010d 00000 n \n", sorted[k].second))
      }
      i = endIdx + 1
    }
    sb.append(
      "trailer\n<< /Size $newSize /Root $rootObjNum 0 R /Prev $prevXrefOffset >>\n" +
        "startxref\n$xrefOffset\n%%EOF\n"
    )
    out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
  }

  private fun writeIncrementalXRefStream(
    out: CountingOutputStream,
    xrefObjNum: Int,
    newSize: Int,
    rootObjNum: Int,
    prevXrefOffset: Long,
    entries: List<Pair<Int, Long>>,
  ) {
    val xrefOffset = out.bytesWritten
    val allEntries = (entries + (xrefObjNum to xrefOffset)).sortedBy { it.first }
    val indexPairs = StringBuilder()
    val rawBuf = ByteArrayOutputStream()
    var i = 0
    while (i < allEntries.size) {
      val startNum = allEntries[i].first
      var endIdx = i
      while (
        endIdx + 1 < allEntries.size &&
          allEntries[endIdx + 1].first == allEntries[endIdx].first + 1
      ) {
        endIdx++
      }
      val count = endIdx - i + 1
      if (indexPairs.isNotEmpty()) indexPairs.append(' ')
      indexPairs.append("$startNum $count")
      for (k in i..endIdx) {
        val offset = allEntries[k].second
        rawBuf.write(1) // type 1: in-use uncompressed
        // 5-byte big-endian offset handles files up to 1 TB
        rawBuf.write(((offset ushr 32) and 0xFFL).toInt())
        rawBuf.write(((offset ushr 24) and 0xFFL).toInt())
        rawBuf.write(((offset ushr 16) and 0xFFL).toInt())
        rawBuf.write(((offset ushr 8) and 0xFFL).toInt())
        rawBuf.write((offset and 0xFFL).toInt())
        rawBuf.write(0) // generation 0 (2 bytes)
        rawBuf.write(0)
      }
      i = endIdx + 1
    }
    val compressed = deflateBytes(rawBuf.toByteArray())
    val header =
      "$xrefObjNum 0 obj\n<< /Type /XRef /Size $newSize /Root $rootObjNum 0 R " +
        "/Prev $prevXrefOffset /W [1 5 2] /Index [$indexPairs] /Filter /FlateDecode " +
        "/Length ${compressed.size} >>\nstream\n"
    out.write(header.toByteArray(Charsets.ISO_8859_1))
    out.write(compressed)
    out.write("\nendstream\nendobj\nstartxref\n$xrefOffset\n%%EOF\n".toByteArray(Charsets.ISO_8859_1))
  }

  private fun buildPdfIndex(raf: RandomAccessFile): PdfIndex? {
    val fileLen = raf.length()
    if (fileLen < 32L) return null
    val tailLen = minOf(fileLen, MAX_TAIL_SCAN_BYTES.toLong()).toInt()
    val tail = ByteArray(tailLen)
    raf.seek(fileLen - tailLen)
    raf.readFully(tail)
    val tailStr = tail.toString(Charsets.ISO_8859_1)
    val startXrefIdx = tailStr.lastIndexOf("startxref")
    if (startXrefIdx < 0) return null
    val numMatch = Regex("startxref\\s+(\\d+)").find(tailStr, startXrefIdx) ?: return null
    val topXrefOffset = numMatch.groupValues[1].toLongOrNull() ?: return null
    if (topXrefOffset < 0L || topXrefOffset >= fileLen) return null

    val xref = HashMap<Int, XrefEntry>()
    val visited = HashSet<Long>()
    var curOffset: Long? = topXrefOffset
    var rootObjNum: Int? = null
    var maxSize = 0
    var topUsesXRefStream = false
    var isFirst = true

    while (curOffset != null && curOffset in 0L until fileLen && visited.add(curOffset)) {
      val peekLen = minOf(fileLen - curOffset, 64L).toInt()
      val peekBytes = ByteArray(peekLen)
      raf.seek(curOffset)
      raf.readFully(peekBytes)
      val peek = peekBytes.toString(Charsets.ISO_8859_1).trimStart()
      if (peek.startsWith("xref")) {
        val parsed = parseAsciiXRefSection(raf, fileLen, curOffset, xref) ?: return null
        if (parsed.hasEncrypt) return null
        if (rootObjNum == null) rootObjNum = parsed.rootObjNum
        if (parsed.size > maxSize) maxSize = parsed.size
        curOffset = parsed.prevOffset
      } else {
        if (isFirst) topUsesXRefStream = true
        val parsed = parseXRefStreamSection(raf, fileLen, curOffset, xref) ?: return null
        if (parsed.hasEncrypt) return null
        if (rootObjNum == null) rootObjNum = parsed.rootObjNum
        if (parsed.size > maxSize) maxSize = parsed.size
        curOffset = parsed.prevOffset
      }
      isFirst = false
    }

    val resolvedRoot = rootObjNum ?: return null
    if (maxSize <= 0) maxSize = (xref.keys.maxOrNull() ?: 0) + 1
    return PdfIndex(
      raf = raf,
      fileLen = fileLen,
      prevXrefOffset = topXrefOffset,
      rootObjNum = resolvedRoot,
      initialSize = maxSize,
      usesXRefStream = topUsesXRefStream,
      xref = xref,
    )
  }

  private data class ParsedTrailer(
    val rootObjNum: Int?,
    val size: Int,
    val prevOffset: Long?,
    val hasEncrypt: Boolean,
  )

  private fun parseAsciiXRefSection(
    raf: RandomAccessFile,
    fileLen: Long,
    offset: Long,
    outXref: HashMap<Int, XrefEntry>,
  ): ParsedTrailer? {
    val maxRead = minOf(fileLen - offset, 8L * 1024L * 1024L).toInt()
    val buf = ByteArray(maxRead)
    raf.seek(offset)
    raf.readFully(buf)
    val text = buf.toString(Charsets.ISO_8859_1)
    val trailerIdx = text.indexOf("trailer")
    if (trailerIdx < 0) return null
    val xrefText = text.substring(0, trailerIdx)
    val lines = xrefText.split(Regex("\\r?\\n"))
    var i = 0
    while (i < lines.size) {
      val line = lines[i].trim()
      i++
      if (line.isEmpty() || line == "xref") continue
      val headerParts = line.split(Regex("\\s+"))
      if (headerParts.size == 2) {
        val startObj = headerParts[0].toIntOrNull() ?: return null
        val count = headerParts[1].toIntOrNull() ?: return null
        for (k in 0 until count) {
          if (i >= lines.size) break
          val entryLine = lines[i].trim()
          i++
          val parts = entryLine.split(Regex("\\s+"))
          if (parts.size >= 3) {
            val objNum = startObj + k
            if (objNum !in outXref) {
              val off = parts[0].toLongOrNull() ?: continue
              val gen = parts[1].toIntOrNull() ?: 0
              val flag = parts[2]
              if (flag == "n") {
                outXref[objNum] = XrefEntry(type = 1, field1 = off, field2 = gen)
              } else {
                outXref[objNum] = XrefEntry(type = 0, field1 = off, field2 = gen)
              }
            }
          }
        }
      }
    }
    val dictStart = text.indexOf("<<", trailerIdx)
    val dictEnd = if (dictStart >= 0) findMatchingDictEnd(text, dictStart) else -1
    if (dictStart < 0 || dictEnd < 0) return null
    val trailerDict = text.substring(dictStart, dictEnd + 2)
    return ParsedTrailer(
      rootObjNum = extractValueRaw(trailerDict, "/Root")?.let { parseIndirectRefObjNum(it) },
      size = extractDirectInt(trailerDict, "/Size") ?: 0,
      prevOffset = extractDirectLong(trailerDict, "/Prev"),
      hasEncrypt = hasDictKey(trailerDict, "/Encrypt"),
    )
  }

  private fun parseXRefStreamSection(
    raf: RandomAccessFile,
    fileLen: Long,
    offset: Long,
    outXref: HashMap<Int, XrefEntry>,
  ): ParsedTrailer? {
    val maxRead = minOf(fileLen - offset, 4L * 1024L * 1024L).toInt()
    val rawBytes = ByteArray(maxRead)
    raf.seek(offset)
    raf.readFully(rawBytes)
    val text = rawBytes.toString(Charsets.ISO_8859_1)
    val dictStart = text.indexOf("<<")
    val dictEnd = if (dictStart >= 0) findMatchingDictEnd(text, dictStart) else -1
    if (dictStart < 0 || dictEnd < 0) return null
    val dict = text.substring(dictStart, dictEnd + 2)
    if (extractDirectName(dict, "/Type") != "/XRef") return null
    val size = extractDirectInt(dict, "/Size") ?: return null
    val wArray = extractIntArray(dict, "/W") ?: return null
    if (wArray.size != 3) return null
    val w0 = wArray[0]
    val w1 = wArray[1]
    val w2 = wArray[2]
    val entryLen = w0 + w1 + w2
    if (entryLen <= 0) return null
    val indexArray = extractIntArray(dict, "/Index") ?: listOf(0, size)
    if (indexArray.size % 2 != 0) return null

    val streamKw = text.indexOf("stream", dictEnd + 2)
    if (streamKw < 0) return null
    var dataStart = streamKw + 6
    if (dataStart < rawBytes.size && rawBytes[dataStart] == '\r'.code.toByte()) {
      dataStart++
      if (dataStart < rawBytes.size && rawBytes[dataStart] == '\n'.code.toByte()) dataStart++
    } else if (dataStart < rawBytes.size && rawBytes[dataStart] == '\n'.code.toByte()) {
      dataStart++
    }
    val declaredLen = extractDirectInt(dict, "/Length") ?: return null
    if (declaredLen < 0 || dataStart + declaredLen > rawBytes.size) return null
    val streamBytes = rawBytes.copyOfRange(dataStart, dataStart + declaredLen)
    val filter = extractDirectName(dict, "/Filter")
    val inflated =
      when (filter) {
        null -> streamBytes
        "/FlateDecode", "/Fl" -> inflateBytes(streamBytes) ?: return null
        else -> return null
      }
    val decoded =
      applyPngPredictorIfNeeded(dict, inflated, entryLen) ?: return null

    var pos = 0
    var p = 0
    while (p < indexArray.size) {
      val firstObj = indexArray[p]
      val count = indexArray[p + 1]
      p += 2
      for (k in 0 until count) {
        if (pos + entryLen > decoded.size) break
        val type = if (w0 == 0) 1 else readBigEndianLong(decoded, pos, w0).toInt()
        val f1 = if (w1 == 0) 0L else readBigEndianLong(decoded, pos + w0, w1)
        val f2 = if (w2 == 0) 0 else readBigEndianLong(decoded, pos + w0 + w1, w2).toInt()
        pos += entryLen
        val objNum = firstObj + k
        if (objNum !in outXref) {
          outXref[objNum] = XrefEntry(type = type, field1 = f1, field2 = f2)
        }
      }
    }

    return ParsedTrailer(
      rootObjNum = extractValueRaw(dict, "/Root")?.let { parseIndirectRefObjNum(it) },
      size = size,
      prevOffset = extractDirectLong(dict, "/Prev"),
      hasEncrypt = hasDictKey(dict, "/Encrypt"),
    )
  }

  private fun applyPngPredictorIfNeeded(dict: String, data: ByteArray, defaultRowBytes: Int): ByteArray? {
    val decodeParms = extractValueRaw(dict, "/DecodeParms") ?: return data
    val predictor = extractDirectInt(decodeParms, "/Predictor") ?: return data
    if (predictor == 1) return data
    if (predictor !in 10..15) return null
    val cols = extractDirectInt(decodeParms, "/Columns") ?: defaultRowBytes
    if (cols <= 0) return null
    val stride = cols + 1
    if (data.size % stride != 0) return null
    val rows = data.size / stride
    val out = ByteArray(rows * cols)
    for (r in 0 until rows) {
      val filterByte = data[r * stride].toInt() and 0xFF
      val srcOff = r * stride + 1
      val dstOff = r * cols
      for (c in 0 until cols) {
        val raw = data[srcOff + c].toInt() and 0xFF
        val up = if (r > 0) out[dstOff - cols + c].toInt() and 0xFF else 0
        val left = if (c > 0) out[dstOff + c - 1].toInt() and 0xFF else 0
        val upLeft = if (r > 0 && c > 0) out[dstOff - cols + c - 1].toInt() and 0xFF else 0
        val value =
          when (filterByte) {
            0 -> raw
            1 -> (raw + left) and 0xFF
            2 -> (raw + up) and 0xFF
            3 -> (raw + ((left + up) ushr 1)) and 0xFF
            4 -> (raw + paethPredictor(left, up, upLeft)) and 0xFF
            else -> return null
          }
        out[dstOff + c] = value.toByte()
      }
    }
    return out
  }

  private fun paethPredictor(a: Int, b: Int, c: Int): Int {
    val p = a + b - c
    val pa = kotlin.math.abs(p - a)
    val pb = kotlin.math.abs(p - b)
    val pc = kotlin.math.abs(p - c)
    return when {
      pa <= pb && pa <= pc -> a
      pb <= pc -> b
      else -> c
    }
  }

  private fun readBigEndianLong(bytes: ByteArray, offset: Int, len: Int): Long {
    var acc = 0L
    for (i in 0 until len) {
      acc = (acc shl 8) or (bytes[offset + i].toLong() and 0xFFL)
    }
    return acc
  }

  private fun collectOrderedPages(index: PdfIndex): List<PdfPageNode>? {
    val catalogRaw = index.readObjectRaw(index.rootObjNum) ?: return null
    val pagesRef = extractValueRaw(catalogRaw, "/Pages")?.let { parseIndirectRefObjNum(it) } ?: return null
    data class WalkFrame(
      val objNum: Int,
      val resRaw: String?,
      val mediaBox: FloatArray?,
      val cropBox: FloatArray?,
      val rotate: Int,
    )
    val stack = ArrayDeque<WalkFrame>()
    stack.addLast(WalkFrame(pagesRef, null, null, null, 0))
    val result = ArrayList<PdfPageNode>()
    val visited = HashSet<Int>()
    while (stack.isNotEmpty()) {
      val frame = stack.removeLast()
      if (!visited.add(frame.objNum)) continue
      val raw = index.readObjectRaw(frame.objNum) ?: return null
      val ds = raw.indexOf("<<")
      val de = if (ds >= 0) findMatchingDictEnd(raw, ds) else -1
      if (ds < 0 || de < 0) return null
      val dict = raw.substring(ds, de + 2)
      val type = extractDirectName(dict, "/Type")
      val res = extractValueRaw(dict, "/Resources") ?: frame.resRaw
      val mediaBox = extractFloatArray(dict, "/MediaBox") ?: frame.mediaBox
      val cropBox = extractFloatArray(dict, "/CropBox") ?: frame.cropBox
      val rotate = extractDirectInt(dict, "/Rotate") ?: frame.rotate
      if (type == "/Page") {
        result.add(PdfPageNode(frame.objNum, res, mediaBox, cropBox, rotate))
      } else {
        val kidsRaw = extractValueRaw(dict, "/Kids") ?: continue
        val kidRefs = Regex("(\\d+)\\s+\\d+\\s+R").findAll(kidsRaw).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        for (k in kidRefs.asReversed()) {
          stack.addLast(WalkFrame(k, res, mediaBox, cropBox, rotate))
        }
      }
    }
    return result
  }

  private fun deflateBytes(input: ByteArray): ByteArray {
    val deflater = Deflater(Deflater.DEFAULT_COMPRESSION)
    deflater.setInput(input)
    deflater.finish()
    val out = ByteArrayOutputStream(minOf(input.size, 64 * 1024).coerceAtLeast(64))
    val buf = ByteArray(16 * 1024)
    while (!deflater.finished()) {
      val n = deflater.deflate(buf)
      if (n <= 0) break
      out.write(buf, 0, n)
    }
    deflater.end()
    return out.toByteArray()
  }

  private fun inflateBytes(input: ByteArray): ByteArray? {
    return runCatching {
      val inflater = Inflater()
      inflater.setInput(input)
      val out = ByteArrayOutputStream(input.size * 2 + 64)
      val buf = ByteArray(16 * 1024)
      while (!inflater.finished()) {
        val n = inflater.inflate(buf)
        if (n == 0) {
          if (inflater.needsInput() || inflater.needsDictionary()) break
        } else {
          out.write(buf, 0, n)
        }
      }
      inflater.end()
      out.toByteArray()
    }.getOrNull()
  }

  // --- Lightweight ISO 32000-1 dictionary scanner helpers ---

  private fun findTopLevelEndObj(text: String): Int {
    var i = 0
    val n = text.length
    var dictDepth = 0
    while (i < n) {
      val ch = text[i]
      when {
        ch == '%' -> {
          while (i < n && text[i] != '\n' && text[i] != '\r') i++
        }
        ch == '(' -> {
          i = skipLiteralString(text, i)
        }
        ch == '<' && i + 1 < n && text[i + 1] == '<' -> {
          dictDepth++
          i += 2
        }
        ch == '>' && i + 1 < n && text[i + 1] == '>' -> {
          dictDepth = (dictDepth - 1).coerceAtLeast(0)
          i += 2
        }
        dictDepth == 0 && text.startsWith("endobj", i) -> return i
        else -> i++
      }
    }
    return -1
  }

  private fun findMatchingDictEnd(text: String, start: Int): Int {
    var i = start
    val n = text.length
    var depth = 0
    while (i < n) {
      val ch = text[i]
      when {
        ch == '%' -> while (i < n && text[i] != '\n' && text[i] != '\r') i++
        ch == '(' -> i = skipLiteralString(text, i)
        ch == '<' && i + 1 < n && text[i + 1] == '<' -> {
          depth++
          i += 2
        }
        ch == '>' && i + 1 < n && text[i + 1] == '>' -> {
          depth--
          if (depth == 0) return i
          i += 2
        }
        else -> i++
      }
    }
    return -1
  }

  private fun skipLiteralString(text: String, start: Int): Int {
    var i = start + 1
    var parenDepth = 1
    val n = text.length
    while (i < n && parenDepth > 0) {
      when (text[i]) {
        '\\' -> i += 2
        '(' -> {
          parenDepth++
          i++
        }
        ')' -> {
          parenDepth--
          i++
        }
        else -> i++
      }
    }
    return i
  }

  private fun findTopLevelKeyRange(dict: String, key: String): Pair<Int, Int>? {
    val start = dict.indexOf("<<")
    val end = if (start >= 0) findMatchingDictEnd(dict, start) else -1
    if (start < 0 || end < 0) return null
    var i = start + 2
    var dictDepth = 0
    var arrDepth = 0
    while (i < end) {
      val ch = dict[i]
      when {
        ch == '%' -> while (i < end && dict[i] != '\n' && dict[i] != '\r') i++
        ch == '(' -> i = skipLiteralString(dict, i)
        ch == '<' && i + 1 < end && dict[i + 1] == '<' -> {
          dictDepth++
          i += 2
        }
        ch == '>' && i + 1 < end && dict[i + 1] == '>' -> {
          dictDepth--
          i += 2
        }
        ch == '[' -> {
          arrDepth++
          i++
        }
        ch == ']' -> {
          arrDepth--
          i++
        }
        dictDepth == 0 && arrDepth == 0 && ch == '/' -> {
          val kStart = i
          var kEnd = i + 1
          while (kEnd < end && !isPdfDelimiterOrWhitespace(dict[kEnd])) kEnd++
          val token = dict.substring(kStart, kEnd)
          if (token == key) {
            var vStart = kEnd
            while (vStart < end && dict[vStart].isWhitespace()) vStart++
            val vEnd = skipPdfValue(dict, vStart, end)
            return kStart to vEnd
          }
          i = kEnd
        }
        else -> i++
      }
    }
    return null
  }

  private fun skipPdfValue(dict: String, start: Int, limit: Int): Int {
    if (start >= limit) return limit
    val ch = dict[start]
    return when {
      ch == '<' && start + 1 < limit && dict[start + 1] == '<' -> {
        val close = findMatchingDictEnd(dict, start)
        if (close >= 0) (close + 2).coerceAtMost(limit) else limit
      }
      ch == '[' -> {
        var i = start + 1
        var depth = 1
        while (i < limit && depth > 0) {
          when {
            dict[i] == '(' -> i = skipLiteralString(dict, i)
            dict[i] == '[' -> {
              depth++
              i++
            }
            dict[i] == ']' -> {
              depth--
              i++
            }
            else -> i++
          }
        }
        i
      }
      ch == '(' -> skipLiteralString(dict, start).coerceAtMost(limit)
      ch == '<' -> {
        val gt = dict.indexOf('>', start + 1)
        if (gt >= 0) (gt + 1).coerceAtMost(limit) else limit
      }
      else -> {
        // Handle indirect reference `12 0 R` as a single value.
        val refMatch = Regex("^(\\d+)\\s+(\\d+)\\s+R(?=\\s|/|\\]|>|\\(|%|\$)").find(dict.substring(start, limit))
        if (refMatch != null) {
          start + refMatch.value.length
        } else {
          var i = start + 1
          while (i < limit && !isPdfDelimiterOrWhitespace(dict[i])) i++
          i
        }
      }
    }
  }

  private fun isPdfDelimiterOrWhitespace(ch: Char): Boolean =
    ch.isWhitespace() ||
      ch == '/' || ch == '<' || ch == '>' || ch == '[' || ch == ']' ||
      ch == '(' || ch == ')' || ch == '{' || ch == '}' || ch == '%'

  private fun hasDictKey(dict: String, key: String): Boolean = findTopLevelKeyRange(dict, key) != null

  private fun extractValueRaw(dict: String, key: String): String? {
    val (kStart, vEnd) = findTopLevelKeyRange(dict, key) ?: return null
    var vStart = kStart + key.length
    while (vStart < vEnd && dict[vStart].isWhitespace()) vStart++
    return dict.substring(vStart, vEnd).trim().takeIf { it.isNotEmpty() }
  }

  private fun parseIndirectRefObjNum(value: String): Int? =
    Regex("^(\\d+)\\s+\\d+\\s+R$").matchEntire(value.trim())?.groupValues?.get(1)?.toIntOrNull()

  private fun extractDirectInt(dict: String, key: String): Int? =
    extractValueRaw(dict, key)?.toIntOrNull()

  private fun extractDirectLong(dict: String, key: String): Long? =
    extractValueRaw(dict, key)?.toLongOrNull()

  private fun extractDirectName(dict: String, key: String): String? =
    extractValueRaw(dict, key)?.takeIf { it.startsWith("/") }

  private fun extractIntArray(dict: String, key: String): List<Int>? {
    val raw = extractValueRaw(dict, key) ?: return null
    if (!raw.startsWith("[") || !raw.endsWith("]")) return null
    return raw.substring(1, raw.length - 1).trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
  }

  private fun extractFloatArray(dict: String, key: String): FloatArray? {
    val raw = extractValueRaw(dict, key) ?: return null
    if (!raw.startsWith("[") || !raw.endsWith("]")) return null
    val vals = raw.substring(1, raw.length - 1).trim().split(Regex("\\s+")).mapNotNull { it.toFloatOrNull() }
    return if (vals.size == 4) vals.toFloatArray() else null
  }

  private fun setDictEntry(dict: String, key: String, newValue: String): String {
    val range = findTopLevelKeyRange(dict, key)
    return if (range != null) {
      dict.substring(0, range.first) + "$key $newValue" + dict.substring(range.second)
    } else {
      appendEntryToDict(dict, "$key $newValue")
    }
  }

  private fun appendEntryToDict(dict: String, entry: String): String {
    val start = dict.indexOf("<<")
    val end = if (start >= 0) findMatchingDictEnd(dict, start) else -1
    if (start < 0 || end < 0) return "<< $entry >>"
    return dict.substring(0, end) + " $entry " + dict.substring(end)
  }
}
