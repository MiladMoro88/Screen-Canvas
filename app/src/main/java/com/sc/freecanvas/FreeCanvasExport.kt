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
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.components.drawWorldRegionPageDecoration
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
  fallbackDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
): Bitmap {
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

  for (stroke in slot.strokes) {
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
      items = slot.textItems.filter { it.text.isNotEmpty() },
      context = context,
      importedFonts = importedFonts,
    )
  if (textBounds != null) {
    hasPoint = true
    minX = minOf(minX, textBounds.left - 80f)
    minY = minOf(minY, textBounds.top - 80f)
    maxX = maxOf(maxX, textBounds.right + 80f)
    maxY = maxOf(maxY, textBounds.bottom + 80f)
  }

  val cropLeft: Float
  val cropTop: Float
  val cropRight: Float
  val cropBottom: Float

  if (pdfDoc != null) {
    cropLeft = 0f
    cropTop = 0f
    cropRight = worldW
    val maxAspectHeight = if (hasPoint) maxOf(maxY, pdfDoc.pages.first().bottom) else minOf(worldH, worldW * 3.5f)
    cropBottom =
      if (worldH <= worldW * 3.5f) worldH
      else maxAspectHeight.coerceIn(pdfDoc.pages.first().bottom.coerceAtMost(worldH), worldH)
  } else if (!hasPoint) {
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

  val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
  val cropH = (cropBottom - cropTop).coerceAtLeast(1f)
  val scale = minOf(if (pdfDoc != null) 2.5f else 1f, 2048f / maxOf(cropW, cropH))
  val outW = (cropW * scale).roundToInt().coerceIn(256, 2048)
  val outH = (cropH * scale).roundToInt().coerceIn(256, 2048)

  val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
  val baseComposeBitmap = outBitmap.asImageBitmap()
  val drawScope = CanvasDrawScope()
  val size = Size(outW.toFloat(), outH.toFloat())
  val density = Density(1f)

  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(bgColor)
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
    drawRect(color = bgColor, size = size)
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

  if (pdfDoc != null && context != null) {
    val pdfFile = FreeCanvasPdfStorage.pdfFileForId(context, pdfDoc.pdfFileId)
    val androidCanvas = AndroidCanvas(outBitmap)
    for (page in pdfDoc.pages) {
      if (page.bottom < cropTop || page.top > cropBottom) continue
      val dstLeft = ((page.left - cropLeft) * scale).roundToInt()
      val dstTop = ((page.top - cropTop) * scale).roundToInt()
      val dstRight = ((page.right - cropLeft) * scale).roundToInt()
      val dstBottom = ((page.bottom - cropTop) * scale).roundToInt()
      val dstRect = android.graphics.Rect(dstLeft, dstTop, dstRight, dstBottom)
      val renderedPage =
        FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
          file = pdfFile,
          pageIndex = page.pageIndex,
          targetWidthPx = (dstRight - dstLeft).coerceIn(64, 1600),
          targetHeightPx = (dstBottom - dstTop).coerceIn(64, 2200),
        )
      if (renderedPage != null) {
        try {
          androidCanvas.drawBitmap(renderedPage, null, dstRect, null)
        } finally {
          renderedPage.recycle()
        }
      } else {
        val fallbackPaint =
          android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
          }
        androidCanvas.drawRect(dstRect, fallbackPaint)
      }
    }
  }

  val visibleTextItems = slot.textItems.filter { it.text.isNotEmpty() }
  if (slot.strokes.isNotEmpty() || visibleTextItems.isNotEmpty()) {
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
            strokes = slot.strokes,
            activeStroke = null,
            textItems = visibleTextItems,
            canvasBackgroundColor = bgColor,
            context = context,
            textPaletteColors = textPaletteColors,
            importedFonts = importedFonts,
            pathCache = null,
            cullBounds = null,
            worldWidth = worldW,
            worldHeight = worldH,
          )
        }
      }
      AndroidCanvas(outBitmap).drawBitmap(contentBitmap, 0f, 0f, null)
    } finally {
      contentBitmap.recycle()
    }
  }

  return outBitmap
}

internal fun exportFreeCanvasSlotToPng(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  timestampMs: Long = System.currentTimeMillis(),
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
      fallbackDecorationType = uiState.pageDecorationType,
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

internal fun exportFreeCanvasSlotToDcf(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  timestampMs: Long = System.currentTimeMillis(),
): FreeCanvasExportResult {
  val baseName = sanitizeExportFileBaseName(slot.name, fallback = "Canvas")
  val bytes =
    FreeCanvasDcfCodec.encodeDcfZipBytes(
      slot = slot,
      exportedAtMs = timestampMs,
      pdfBytesProvider = { pdfFileId -> FreeCanvasPdfStorage.readPdfBytes(context, pdfFileId) },
      importedFonts = uiState.importedFonts,
      fontBytesProvider = { familyId, variantFileName ->
        FreeCanvasFontStorage.variantFile(context.filesDir, familyId, variantFileName)
          .takeIf { it.isFile && it.canRead() }
          ?.let { file -> runCatching { file.readBytes() }.getOrNull() }
      },
    )
  return exportBytesToDestination(
    context = context,
    uiState = uiState,
    baseName = baseName,
    extension = DCF_FILE_EXTENSION,
    mimeType = DCF_MIME_TYPE,
    fallbackMimeType = "application/octet-stream",
    writeContent = { out -> out.write(bytes) },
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
