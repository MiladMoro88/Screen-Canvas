package com.sc.freecanvas

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.sc.R
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.components.drawWorldRegionPageDecoration
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal data class FreeCanvasExportResult(
  val success: Boolean,
  val displayName: String? = null,
  val destinationDisplay: String? = null,
  val fileUri: Uri? = null,
  val mimeType: String = DCF_MIME_TYPE,
  val isImage: Boolean = false,
  val errorMessage: String? = null,
)

internal fun formatExportDateBaseName(timestampMs: Long = System.currentTimeMillis()): String {
  val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  return formatter.format(Date(timestampMs))
}

internal fun resolveUniqueExportFileName(
  baseName: String,
  existingNames: Set<String>,
  extension: String = "png",
): String {
  val cleanExt = extension.trim().trimStart('.').ifEmpty { "png" }
  val lowerExisting = existingNames.mapTo(HashSet(existingNames.size)) { it.lowercase(Locale.ROOT) }
  val primary = "$baseName.$cleanExt"
  if (primary.lowercase(Locale.ROOT) !in lowerExisting) return primary
  var counter = 1
  while (true) {
    val candidate = "$baseName ($counter).$cleanExt"
    if (candidate.lowercase(Locale.ROOT) !in lowerExisting) return candidate
    counter++
  }
}

internal fun deriveDisplayPathFromTreeUri(uri: Uri): String {
  val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
  if (!docId.isNullOrBlank()) {
    val colonIdx = docId.indexOf(':')
    val cleaned =
      if (colonIdx >= 0 && colonIdx + 1 < docId.length) {
        val root = docId.substring(0, colonIdx)
        val subPath = docId.substring(colonIdx + 1).trim('/')
        when {
          root.equals("primary", ignoreCase = true) && subPath.isNotEmpty() -> subPath
          root.equals("primary", ignoreCase = true) -> "Internal Storage"
          subPath.isNotEmpty() -> "$root/$subPath"
          else -> root
        }
      } else {
        docId
      }
    if (cleaned.isNotBlank()) return cleaned
  }
  return uri.lastPathSegment?.substringAfter(':')?.takeIf { it.isNotBlank() }
    ?: DEFAULT_EXPORT_LOCATION_DISPLAY
}

internal fun renderSlotToBitmap(
  slot: FreeCanvasSaveSlot,
  fallbackBackgroundColor: Color,
  fallbackDecoration: FreeCanvasPageDecoration,
  isDarkTheme: Boolean,
  preserveBackground: Boolean,
  context: Context? = null,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  fallbackDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  targetPdfPageIndex: Int? = null,
): Bitmap =
  renderSlotToBitmapInternal(
    slot = slot,
    fallbackBackgroundColor = fallbackBackgroundColor,
    fallbackDecoration = fallbackDecoration,
    isDarkTheme = isDarkTheme,
    preserveBackground = preserveBackground,
    context = context,
    textPaletteColors = textPaletteColors,
    importedFonts = importedFonts,
    fallbackTextFont = fallbackTextFont,
    fallbackCustomFontId = fallbackCustomFontId,
    fallbackDecorationType = fallbackDecorationType,
    targetPdfPageIndex = targetPdfPageIndex,
    maxOutputPx = 2048,
    failIfPdfPageMissing = false,
  )!!

private fun renderSlotToBitmapInternal(
  slot: FreeCanvasSaveSlot,
  fallbackBackgroundColor: Color,
  fallbackDecoration: FreeCanvasPageDecoration,
  isDarkTheme: Boolean,
  preserveBackground: Boolean,
  context: Context? = null,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  fallbackDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  targetPdfPageIndex: Int? = null,
  maxOutputPx: Int = 2048,
  failIfPdfPageMissing: Boolean = false,
): Bitmap? {
  val useSavedBg = preserveBackground && slot.hasSavedBackground
  val bgColor =
    if (useSavedBg) slot.resolvedBackgroundColor(isDarkTheme) else fallbackBackgroundColor
  val decoration = if (useSavedBg) slot.pageDecoration else fallbackDecoration
  val decorationType = if (useSavedBg) slot.pageDecorationType else fallbackDecorationType

  val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
  val worldW = pdfDoc?.totalWidth ?: FREE_CANVAS_WORLD_WIDTH
  val worldH = pdfDoc?.totalHeight ?: FREE_CANVAS_WORLD_HEIGHT

  val defaultSize = 1200f
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  var hasPoint = false

  val targetPdfPage =
    if (pdfDoc != null && pdfDoc.pages.isNotEmpty()) {
      val safeIdx = (targetPdfPageIndex ?: 0).coerceIn(0, pdfDoc.pages.lastIndex)
      pdfDoc.pages[safeIdx]
    } else {
      null
    }

  val cropLeft: Float
  val cropTop: Float
  val cropRight: Float
  val cropBottom: Float
  val strokesForRender: List<com.sc.drawing.DrawingStroke>
  val visibleTextItemsForRender: List<FreeCanvasTextItem>

  if (pdfDoc != null && targetPdfPage != null) {
    val idx = targetPdfPage.pageIndex
    val prevBottom = pdfDoc.pages.firstOrNull { it.pageIndex == idx - 1 }?.bottom
    val nextTop = pdfDoc.pages.firstOrNull { it.pageIndex == idx + 1 }?.top
    val bandTop =
      if (prevBottom != null) (prevBottom + targetPdfPage.top) * 0.5f
      else Float.NEGATIVE_INFINITY
    val bandBottom =
      if (nextTop != null) (targetPdfPage.bottom + nextTop) * 0.5f
      else Float.POSITIVE_INFINITY

    strokesForRender =
      slot.strokes.filter { stroke ->
        val pad = stroke.strokeWidthPx * 0.5f + 24f
        var sMinY = Float.POSITIVE_INFINITY
        var sMaxY = Float.NEGATIVE_INFINITY
        for (pt in stroke.points) {
          if (!pt.x.isFinite() || !pt.y.isFinite()) continue
          if (pt.y - pad < sMinY) sMinY = pt.y - pad
          if (pt.y + pad > sMaxY) sMaxY = pt.y + pad
        }
        sMinY.isFinite() && sMaxY >= bandTop && sMinY <= bandBottom
      }

    visibleTextItemsForRender =
      slot.textItems.filter { item ->
        if (item.text.isEmpty()) return@filter false
        val itemBounds =
          computeTextItemsWorldBounds(
            items = listOf(item),
            context = context,
            importedFonts = importedFonts,
            fallbackFontOption = fallbackTextFont,
            fallbackCustomFontId = fallbackCustomFontId,
          )
        if (itemBounds != null) {
          itemBounds.bottom >= bandTop && itemBounds.top <= bandBottom
        } else {
          item.centerY in bandTop..bandBottom
        }
      }

    var pMinX = targetPdfPage.left
    var pMinY = targetPdfPage.top
    var pMaxX = targetPdfPage.right
    var pMaxY = targetPdfPage.bottom

    for (stroke in strokesForRender) {
      val pad = (stroke.strokeWidthPx * 0.5f) + 40f
      for (pt in stroke.points) {
        if (!pt.x.isFinite() || !pt.y.isFinite()) continue
        pMinX = minOf(pMinX, pt.x - pad)
        pMaxX = maxOf(pMaxX, pt.x + pad)
        pMinY = minOf(pMinY, pt.y - pad)
        pMaxY = maxOf(pMaxY, pt.y + pad)
      }
    }
    val bandTextBounds =
      computeTextItemsWorldBounds(
        items = visibleTextItemsForRender,
        context = context,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackTextFont,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    if (bandTextBounds != null) {
      pMinX = minOf(pMinX, bandTextBounds.left - 32f)
      pMaxX = maxOf(pMaxX, bandTextBounds.right + 32f)
      pMinY = minOf(pMinY, bandTextBounds.top - 32f)
      pMaxY = maxOf(pMaxY, bandTextBounds.bottom + 32f)
    }

    cropLeft = pMinX
    cropTop = maxOf(pMinY, bandTop).let { if (it.isFinite()) it else pMinY }
    cropRight = pMaxX
    cropBottom = minOf(pMaxY, bandBottom).let { if (it.isFinite()) it else pMaxY }
  } else {
    strokesForRender = slot.strokes
    visibleTextItemsForRender = slot.textItems.filter { it.text.isNotEmpty() }

    for (stroke in strokesForRender) {
      val pad = (stroke.strokeWidthPx * 0.5f) + 120f
      for (pt in stroke.points) {
        if (!pt.x.isFinite() || !pt.y.isFinite()) continue
        hasPoint = true
        if (pt.x - pad < minX) minX = pt.x - pad
        if (pt.y - pad < minY) minY = pt.y - pad
        if (pt.x + pad > maxX) maxX = pt.x + pad
        if (pt.y + pad > maxY) maxY = pt.y + pad
      }
    }
    val textBounds =
      computeTextItemsWorldBounds(
        items = visibleTextItemsForRender,
        context = context,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackTextFont,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    if (textBounds != null) {
      hasPoint = true
      minX = minOf(minX, textBounds.left - 80f)
      minY = minOf(minY, textBounds.top - 80f)
      maxX = maxOf(maxX, textBounds.right + 80f)
      maxY = maxOf(maxY, textBounds.bottom + 80f)
    }

    if (!hasPoint) {
      val cx = worldW * 0.5f
      val cy = worldH * 0.5f
      cropLeft = (cx - defaultSize * 0.5f).coerceIn(0f, worldW)
      cropTop = (cy - defaultSize * 0.5f).coerceIn(0f, worldH)
      cropRight = (cropLeft + defaultSize).coerceAtMost(worldW)
      cropBottom = (cropTop + defaultSize).coerceAtMost(worldH)
    } else {
      val rawW = (maxX - minX).coerceAtLeast(defaultSize)
      val rawH = (maxY - minY).coerceAtLeast(defaultSize)
      val cx = (minX + maxX) * 0.5f
      val cy = (minY + maxY) * 0.5f
      val targetLeft =
        (cx - rawW * 0.5f).coerceIn(0f, (worldW - rawW).coerceAtLeast(0f))
      val targetTop =
        (cy - rawH * 0.5f).coerceIn(0f, (worldH - rawH).coerceAtLeast(0f))
      cropLeft = targetLeft
      cropTop = targetTop
      cropRight = (targetLeft + rawW).coerceAtMost(worldW)
      cropBottom = (targetTop + rawH).coerceAtMost(worldH)
    }
  }

  val safeMaxOut = maxOutputPx.coerceIn(128, 2048)
  val safeMinOut = minOf(256, safeMaxOut)
  val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
  val cropH = (cropBottom - cropTop).coerceAtLeast(1f)
  val scale = minOf(if (pdfDoc != null) 2.5f else 1f, safeMaxOut.toFloat() / maxOf(cropW, cropH))
  val outW = (cropW * scale).roundToInt().coerceIn(safeMinOut, safeMaxOut)
  val outH = (cropH * scale).roundToInt().coerceIn(safeMinOut, safeMaxOut)

  val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
  val baseComposeBitmap = outBitmap.asImageBitmap()
  val drawScope = CanvasDrawScope()
  val size = Size(outW.toFloat(), outH.toFloat())
  val density = Density(1f)

  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(bgColor)
  val surroundColor = if (isLightBg) Color(0xFFE6E8EC) else Color(0xFF0A0C10)
  val patternColor =
    when {
      isLightBg -> Color(0xFF64748B).copy(alpha = 0.24f)
      bgColor.luminance() < 0.1f -> Color(0xFF9CA3AF).copy(alpha = 0.24f)
      else -> Color(0xFFE2E8F0).copy(alpha = 0.26f)
    }

  drawScope.draw(
    density = density,
    layoutDirection = LayoutDirection.Ltr,
    canvas = androidx.compose.ui.graphics.Canvas(baseComposeBitmap),
    size = size,
  ) {
    drawRect(color = if (pdfDoc != null) surroundColor else bgColor, size = size)
    if (pdfDoc == null && decoration != FreeCanvasPageDecoration.BLANK) {
      val lineStroke = (2.2f / scale).coerceIn(1.5f, 4f)
      withTransform({
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        translate(left = -cropLeft, top = -cropTop)
      }) {
        drawWorldRegionPageDecoration(
          decoration = decoration,
          lineColor = patternColor,
          visLeft = cropLeft,
          visTop = cropTop,
          visRight = cropRight,
          visBottom = cropBottom,
          patternStrokeWidth = lineStroke,
          clampToFreeCanvasSheet = true,
          decorationType = decorationType,
        )
      }
    }
  }

  val renderedPdfPages = HashMap<Int, Bitmap>()
  try {
    if (targetPdfPage != null) {
      val dstLeft = ((targetPdfPage.left - cropLeft) * scale).roundToInt()
      val dstTop = ((targetPdfPage.top - cropTop) * scale).roundToInt()
      val dstRight = ((targetPdfPage.right - cropLeft) * scale).roundToInt()
      val dstBottom = ((targetPdfPage.bottom - cropTop) * scale).roundToInt()
      val dstRect = android.graphics.Rect(dstLeft, dstTop, dstRight, dstBottom)
      val androidCanvas = AndroidCanvas(outBitmap)
      val renderedPage =
        if (context != null && pdfDoc != null) {
          val pdfFile = FreeCanvasPdfStorage.pdfFileForId(context, pdfDoc.pdfFileId)
          FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
            file = pdfFile,
            pageIndex = targetPdfPage.pageIndex,
            targetWidthPx = (dstRight - dstLeft).coerceIn(64, 1600),
            targetHeightPx = (dstBottom - dstTop).coerceIn(64, 2200),
          )
        } else {
          null
        }
      if (renderedPage != null) {
        renderedPdfPages[targetPdfPage.pageIndex] = renderedPage
        androidCanvas.drawBitmap(renderedPage, null, dstRect, null)
      } else if (failIfPdfPageMissing) {
        outBitmap.recycle()
        return null
      } else {
        val fallbackPaint =
          android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
          }
        androidCanvas.drawRect(dstRect, fallbackPaint)
      }
    }

    if (strokesForRender.isNotEmpty() || visibleTextItemsForRender.isNotEmpty()) {
      val contentBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      try {
        drawScope.draw(
          density = density,
          layoutDirection = LayoutDirection.Ltr,
          canvas = androidx.compose.ui.graphics.Canvas(contentBitmap.asImageBitmap()),
          size = size,
        ) {
          withTransform({
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            translate(left = -cropLeft, top = -cropTop)
          }) {
            drawInterleavedFreeCanvasContent(
              drawScope = this,
              strokes = strokesForRender,
              activeStroke = null,
              textItems = visibleTextItemsForRender,
              canvasBackgroundColor = bgColor,
              context = context,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = fallbackTextFont,
              defaultCustomFontId = fallbackCustomFontId,
              pathCache = null,
              cullBounds = null,
              worldWidth = worldW,
              worldHeight = worldH,
              pdfDocument = pdfDoc,
              pdfPageBitmapProvider = { pageIndex -> renderedPdfPages[pageIndex] },
            )
          }
        }
        AndroidCanvas(outBitmap).drawBitmap(contentBitmap, 0f, 0f, null)
      } finally {
        contentBitmap.recycle()
      }
    }
  } finally {
    renderedPdfPages.values.forEach { bmp ->
      if (!bmp.isRecycled) bmp.recycle()
    }
  }

  return outBitmap
}

internal fun exportFreeCanvasSlotToPng(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  timestampMs: Long = System.currentTimeMillis(),
  targetPdfPageIndex: Int? = null,
): FreeCanvasExportResult {
  val baseName = formatExportDateBaseName(timestampMs)
  val bitmap =
    renderSlotToBitmap(
      slot = slot,
      fallbackBackgroundColor = uiState.canvasBackgroundColor,
      fallbackDecoration = uiState.pageDecoration,
      isDarkTheme = uiState.isDarkTheme,
      preserveBackground = uiState.preserveCanvasBackground,
      context = context,
      textPaletteColors = uiState.textPaletteColors,
      importedFonts = uiState.importedFonts,
      fallbackTextFont = uiState.defaultTextFont,
      fallbackCustomFontId = uiState.defaultCustomFontId,
      fallbackDecorationType = uiState.pageDecorationType,
      targetPdfPageIndex = targetPdfPageIndex,
    )

  return try {
    exportBytesToDestination(
      context = context,
      uiState = uiState,
      baseName = baseName,
      extension = "png",
      mimeType = "image/png",
      writeContent = { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
          throw IllegalStateException("PNG compression failed")
        }
      },
    ).copy(mimeType = "image/png", isImage = true)
  } finally {
    bitmap.recycle()
  }
}

internal fun generatePdfDcfIconPngBytes(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
): ByteArray? {
  if (!slot.isPdfDocument) return null
  val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson) ?: return null
  if (pdfDoc.pages.isEmpty()) return null
  val bmp =
    runCatching {
      renderSlotToBitmapInternal(
        slot = slot,
        fallbackBackgroundColor = uiState.canvasBackgroundColor,
        fallbackDecoration = uiState.pageDecoration,
        isDarkTheme = uiState.isDarkTheme,
        preserveBackground = false,
        context = context,
        textPaletteColors = uiState.textPaletteColors,
        importedFonts = uiState.importedFonts,
        fallbackTextFont = uiState.defaultTextFont,
        fallbackCustomFontId = uiState.defaultCustomFontId,
        fallbackDecorationType = uiState.pageDecorationType,
        targetPdfPageIndex = 0,
        maxOutputPx = 384,
        failIfPdfPageMissing = true,
      )
    }.getOrNull() ?: return null
  return try {
    val out = ByteArrayOutputStream()
    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) return null
    out.toByteArray().takeIf { it.isNotEmpty() }
  } catch (_: Throwable) {
    null
  } finally {
    if (!bmp.isRecycled) bmp.recycle()
  }
}

private fun readFallbackPdfIconBytes(context: Context): ByteArray? =
  runCatching {
    context.resources.openRawResource(R.raw.pdf_icon).use { it.readBytes() }
  }.getOrNull()

internal fun exportFreeCanvasSlotToDcf(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  timestampMs: Long = System.currentTimeMillis(),
  onProgress: ((Float) -> Unit)? = null,
): FreeCanvasExportResult {
  val baseName = sanitizeExportFileBaseName(slot.name, fallback = "Canvas")
  return exportBytesToDestination(
    context = context,
    uiState = uiState,
    baseName = baseName,
    extension = DCF_FILE_EXTENSION,
    mimeType = DCF_MIME_TYPE,
    fallbackMimeType = "application/octet-stream",
    writeContent = { out ->
      FreeCanvasDcfCodec.writeDcfZipToStream(
        outputStream = out,
        slot = slot,
        exportedAtMs = timestampMs,
        pdfFileProvider = { pdfFileId -> FreeCanvasPdfStorage.pdfFileForId(context, pdfFileId) },
        pdfBytesProvider = { pdfFileId -> FreeCanvasPdfStorage.readPdfBytes(context, pdfFileId) },
        importedFonts = uiState.importedFonts,
        fontBytesProvider = { familyId, variantFileName ->
          FreeCanvasFontStorage.variantFile(context.filesDir, familyId, variantFileName)
            .takeIf { it.isFile && it.canRead() }
            ?.let { file -> runCatching { file.readBytes() }.getOrNull() }
        },
        iconBytesProvider = {
          if (slot.isPdfDocument) {
            generatePdfDcfIconPngBytes(context, slot, uiState) ?: readFallbackPdfIconBytes(context)
          } else {
            readFallbackPdfIconBytes(context)
          }
        },
        onProgress = onProgress,
      )
    },
  )
}

private fun exportBytesToDestination(
  context: Context,
  uiState: FreeCanvasUiState,
  baseName: String,
  extension: String,
  mimeType: String,
  fallbackMimeType: String? = null,
  writeContent: (OutputStream) -> Unit,
): FreeCanvasExportResult {
  return try {
    val treeUriStr = uiState.exportTreeUri
    if (!treeUriStr.isNullOrBlank()) {
      exportToSafTree(
        context = context,
        treeUri = Uri.parse(treeUriStr),
        displayPath = uiState.exportLocationDisplay,
        baseName = baseName,
        extension = extension,
        mimeType = mimeType,
        fallbackMimeType = fallbackMimeType,
        writeContent = writeContent,
      )
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val mediaResult =
        exportToMediaStoreDownloads(
          context = context,
          baseName = baseName,
          extension = extension,
          mimeType = mimeType,
          fallbackMimeType = fallbackMimeType,
          writeContent = writeContent,
        )
      if (mediaResult.success) {
        mediaResult
      } else {
        runCatching {
          exportToLegacyDownloads(
            context = context,
            baseName = baseName,
            extension = extension,
            mimeType = mimeType,
            writeContent = writeContent,
          )
        }.getOrElse { mediaResult }
      }
    } else {
      exportToLegacyDownloads(
        context = context,
        baseName = baseName,
        extension = extension,
        mimeType = mimeType,
        writeContent = writeContent,
      )
    }
  } catch (e: Throwable) {
    FreeCanvasExportResult(
      success = false,
      errorMessage = e.message ?: "Export failed",
    )
  }
}

private fun exportToSafTree(
  context: Context,
  treeUri: Uri,
  displayPath: String,
  baseName: String,
  extension: String,
  mimeType: String,
  fallbackMimeType: String?,
  writeContent: (OutputStream) -> Unit,
): FreeCanvasExportResult {
  val resolver = context.contentResolver
  val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
  val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
  val existingNames = HashSet<String>()
  runCatching {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
    resolver
      .query(
        childrenUri,
        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
        null,
        null,
        null,
      )
      ?.use { cursor ->
        while (cursor.moveToNext()) {
          val existing = cursor.getString(0)
          if (!existing.isNullOrBlank()) existingNames.add(existing)
        }
      }
  }
  val fileName = resolveUniqueExportFileName(baseName, existingNames, extension = extension)
  val createdUri =
    runCatching { DocumentsContract.createDocument(resolver, parentDocUri, mimeType, fileName) }
      .getOrNull()
      ?: fallbackMimeType?.let { alt ->
        runCatching { DocumentsContract.createDocument(resolver, parentDocUri, alt, fileName) }
          .getOrNull()
      }
      ?: return FreeCanvasExportResult(success = false, errorMessage = "Unable to create file")

  resolver.openOutputStream(createdUri)?.use { out ->
    writeContent(out)
    out.flush()
  } ?: return FreeCanvasExportResult(success = false, errorMessage = "Unable to open output stream")

  return FreeCanvasExportResult(
    success = true,
    displayName = fileName,
    destinationDisplay = displayPath,
    fileUri = createdUri,
    mimeType = mimeType,
  )
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun queryMediaStoreDownloadsExistingNames(context: Context): Set<String> {
  val resolver = context.contentResolver
  val existing = HashSet<String>()
  runCatching {
    val projection =
      arrayOf(
        MediaStore.Downloads.DISPLAY_NAME,
        MediaStore.Downloads.RELATIVE_PATH,
      )
    resolver
      .query(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        null,
      )
      ?.use { cursor ->
        val nameCol = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
        val relCol = cursor.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
        while (cursor.moveToNext()) {
          val name = if (nameCol >= 0) cursor.getString(nameCol) else null
          val rel = if (relCol >= 0) cursor.getString(relCol) else null
          val inScreenCanvasDir =
            rel == null ||
              rel.trimEnd('/').endsWith("ScreenCanvas", ignoreCase = true)
          if (!name.isNullOrBlank() && inScreenCanvasDir) {
            existing.add(name)
          }
        }
      }
  }
  @Suppress("DEPRECATION")
  runCatching {
    val publicDir =
      File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "ScreenCanvas",
      )
    publicDir.listFiles()?.forEach { file ->
      if (file.isFile) existing.add(file.name)
    }
  }
  return existing
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun exportToMediaStoreDownloads(
  context: Context,
  baseName: String,
  extension: String,
  mimeType: String,
  fallbackMimeType: String?,
  writeContent: (OutputStream) -> Unit,
): FreeCanvasExportResult {
  val resolver = context.contentResolver
  val existingNames = queryMediaStoreDownloadsExistingNames(context)
  val fileName = resolveUniqueExportFileName(baseName, existingNames, extension = extension)
  val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/ScreenCanvas"
  val candidateMimes: List<String?> =
    listOf(mimeType, null, fallbackMimeType, "application/octet-stream").distinct()
  var itemUri: Uri? = null
  var lastInsertError: String? = null
  for (candidateMime in candidateMimes) {
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        if (candidateMime != null) {
          put(MediaStore.Downloads.MIME_TYPE, candidateMime)
        }
        put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val attempt = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }
    val inserted = attempt.getOrNull()
    if (inserted != null) {
      itemUri = inserted
      break
    }
    lastInsertError = attempt.exceptionOrNull()?.message ?: lastInsertError
  }
  if (itemUri == null) {
    return FreeCanvasExportResult(
      success = false,
      errorMessage = lastInsertError ?: "MediaStore insert failed",
    )
  }
  return try {
    resolver.openOutputStream(itemUri)?.use { out ->
      writeContent(out)
      out.flush()
    } ?: throw IllegalStateException("Unable to open output stream")
    val publishValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
    resolver.update(itemUri, publishValues, null, null)
    val queriedName =
      resolver
        .query(itemUri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    val resolvedName =
      queriedName?.takeIf { it.isNotBlank() && it.endsWith(".$extension", ignoreCase = true) }
    if (queriedName != null && resolvedName == null) {
      runCatching { resolver.delete(itemUri, null, null) }
      return FreeCanvasExportResult(
        success = false,
        errorMessage = "MediaStore altered file extension: $queriedName",
      )
    }
    val finalName = resolvedName ?: fileName
    val shareableUri =
      if (itemUri.scheme == "content") itemUri
      else {
        runCatching {
          val id = ContentUris.parseId(itemUri)
          ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
        }.getOrDefault(itemUri)
      }
    FreeCanvasExportResult(
      success = true,
      displayName = finalName,
      destinationDisplay = DEFAULT_EXPORT_LOCATION_DISPLAY,
      fileUri = shareableUri,
      mimeType = mimeType,
    )
  } catch (e: Throwable) {
    runCatching { resolver.delete(itemUri, null, null) }
    FreeCanvasExportResult(success = false, errorMessage = e.message)
  }
}

@Suppress("DEPRECATION")
private fun exportToLegacyDownloads(
  context: Context,
  baseName: String,
  extension: String,
  mimeType: String,
  writeContent: (OutputStream) -> Unit,
): FreeCanvasExportResult {
  val publicDir =
    File(
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
      "ScreenCanvas",
    )
  val targetDir =
    if (runCatching { (publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite() }.getOrDefault(false)) {
      publicDir
    } else {
      File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ScreenCanvas").apply {
        mkdirs()
      }
    }
  val existingNames = targetDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
  val fileName = resolveUniqueExportFileName(baseName, existingNames, extension = extension)
  val outFile = File(targetDir, fileName)
  FileOutputStream(outFile).use { out ->
    writeContent(out)
    out.flush()
  }
  val authority = "${context.packageName}.fileprovider"
  val fileUri =
    runCatching { FileProvider.getUriForFile(context, authority, outFile) }
      .getOrElse {
        runCatching {
          val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
          cacheDir.listFiles()?.forEach { oldFile ->
            if (oldFile.name != fileName) {
              runCatching { oldFile.deleteRecursively() }
            }
          }
          val cacheFile = File(cacheDir, fileName)
          outFile.copyTo(cacheFile, overwrite = true)
          FileProvider.getUriForFile(context, authority, cacheFile)
        }.getOrNull()
      }
  return FreeCanvasExportResult(
    success = true,
    displayName = fileName,
    destinationDisplay = DEFAULT_EXPORT_LOCATION_DISPLAY,
    fileUri = fileUri,
    mimeType = mimeType,
  )
}
