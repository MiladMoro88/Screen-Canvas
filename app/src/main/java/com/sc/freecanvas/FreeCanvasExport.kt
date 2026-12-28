package com.sc.freecanvas

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.sc.R
import com.sc.drawing.DrawingStroke
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.components.drawWorldRegionPageDecoration
import com.sc.ui.components.freeCanvasPageDecorationColor
import org.json.JSONObject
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

internal data class FreeCanvasViewportExportCrop(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  val width: Float get() = (right - left).coerceAtLeast(1f)
  val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

private fun drawExportPageDecoration(
  canvas: AndroidCanvas,
  decoration: FreeCanvasPageDecoration,
  decorationType: FreeCanvasPageDecorationType,
  canvasBgColor: Color,
  width: Float,
  height: Float,
  scale: Float,
) {
  if (decoration == FreeCanvasPageDecoration.BLANK) return
  val safeW = width.roundToInt().coerceAtLeast(1)
  val safeH = height.roundToInt().coerceAtLeast(1)
  val safeScale = scale.coerceAtLeast(0.01f)
  val patternColor = freeCanvasPageDecorationColor(canvasBgColor)
  val lineStroke = (2.2f / safeScale).coerceIn(1.5f, 4f)
  val tmpBmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
  try {
    val drawScope = CanvasDrawScope()
    drawScope.draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = androidx.compose.ui.graphics.Canvas(tmpBmp.asImageBitmap()),
      size = Size(safeW.toFloat(), safeH.toFloat()),
    ) {
      withTransform({
        scale(scaleX = safeScale, scaleY = safeScale, pivot = Offset.Zero)
      }) {
        drawWorldRegionPageDecoration(
          decoration = decoration,
          lineColor = patternColor,
          visLeft = 0f,
          visTop = 0f,
          visRight = safeW / safeScale,
          visBottom = safeH / safeScale,
          patternStrokeWidth = lineStroke,
          clampToFreeCanvasSheet = false,
          decorationType = decorationType,
        )
      }
    }
    canvas.drawBitmap(tmpBmp, 0f, 0f, null)
  } finally {
    if (!tmpBmp.isRecycled) tmpBmp.recycle()
  }
}

internal fun computeViewportExportCrop(uiState: FreeCanvasUiState): FreeCanvasViewportExportCrop? {
  val vw = uiState.viewportSize.width.toFloat()
  val vh = uiState.viewportSize.height.toFloat()
  if (vw <= 0f || vh <= 0f) return null
  val topLeft = uiState.viewToVisualWorld(Offset.Zero)
  val bottomRight = uiState.viewToVisualWorld(Offset(vw, vh))
  if (!topLeft.x.isFinite() || !topLeft.y.isFinite() || !bottomRight.x.isFinite() || !bottomRight.y.isFinite()) {
    return null
  }
  val left = minOf(topLeft.x, bottomRight.x)
  val right = maxOf(topLeft.x, bottomRight.x)
  val top = minOf(topLeft.y, bottomRight.y)
  val bottom = maxOf(topLeft.y, bottomRight.y)
  if (right - left < 1f || bottom - top < 1f) return null
  return FreeCanvasViewportExportCrop(left = left, top = top, right = right, bottom = bottom)
}

internal data class InfiniteCanvasExportCropDecision(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
  val usedViewportFallback: Boolean,
)

internal fun resolveInfiniteCanvasExportCrop(
  strokes: List<DrawingStroke>,
  textItems: List<FreeCanvasTextItem>,
  currentViewport: FreeCanvasViewportExportCrop?,
  isFullImageExport: Boolean,
  context: Context? = null,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  defaultSize: Float = 1200f,
  maxExportPx: Int = INFINITE_CANVAS_MAX_EXPORT_PX,
): InfiniteCanvasExportCropDecision {
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  var hasPoint = false

  for (stroke in strokes) {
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
      items = textItems,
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
    val half = defaultSize * 0.5f
    return InfiniteCanvasExportCropDecision(
      left = -half,
      top = -half,
      right = half,
      bottom = half,
      usedViewportFallback = false,
    )
  }

  val rawW = (maxX - minX).coerceAtLeast(defaultSize)
  val rawH = (maxY - minY).coerceAtLeast(defaultSize)
  if (isFullImageExport && (rawW > maxExportPx || rawH > maxExportPx) && currentViewport != null) {
    return InfiniteCanvasExportCropDecision(
      left = currentViewport.left,
      top = currentViewport.top,
      right = currentViewport.right,
      bottom = currentViewport.bottom,
      usedViewportFallback = true,
    )
  }

  val cx = (minX + maxX) * 0.5f
  val cy = (minY + maxY) * 0.5f
  return InfiniteCanvasExportCropDecision(
    left = cx - rawW * 0.5f,
    top = cy - rawH * 0.5f,
    right = cx + rawW * 0.5f,
    bottom = cy + rawH * 0.5f,
    usedViewportFallback = false,
  )
}

internal fun formatExportDateBaseName(timestampMs: Long = System.currentTimeMillis()): String {
  val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  return formatter.format(Date(timestampMs))
}

internal fun formatExportImageBaseName(
  slotName: String?,
  timestampMs: Long = System.currentTimeMillis(),
): String {
  val cleanName = sanitizeExportFileBaseName(slotName ?: "", fallback = "FreeCanvas")
  val formatter = SimpleDateFormat("MM-dd-yyyy_HH-mm-ss", Locale.US)
  return "${cleanName}_${formatter.format(Date(timestampMs))}"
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
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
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
    checkboxCheckedLineStyle = checkboxCheckedLineStyle,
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
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  currentViewport: FreeCanvasViewportExportCrop? = null,
  isFullImageExport: Boolean = false,
): Bitmap? {
  val useSavedBg = preserveBackground && slot.hasSavedBackground
  val bgColor =
    if (useSavedBg) slot.resolvedBackgroundColor(isDarkTheme) else fallbackBackgroundColor
  val decoration = if (useSavedBg) slot.pageDecoration else fallbackDecoration
  val decorationType = if (useSavedBg) slot.pageDecorationType else fallbackDecorationType

  val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
  val pagedLayout = if (pdfDoc == null) slot.pagedLayout else null
  val isInfinite = pdfDoc == null && pagedLayout == null
  val worldW = pdfDoc?.totalWidth ?: pagedLayout?.pageWidth ?: FREE_CANVAS_WORLD_WIDTH
  val worldH = pdfDoc?.totalHeight ?: pagedLayout?.canonicalTotalHeight ?: FREE_CANVAS_WORLD_HEIGHT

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
        if (item.text.isEmpty() && !item.checkboxEveryLine) return@filter false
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

    val isTallThumbnailCrop = failIfPdfPageMissing && targetPdfPage.height > targetPdfPage.width * 1.6f
    val maxThumbnailBottom = targetPdfPage.top + targetPdfPage.width * 1.6f

    cropLeft = pMinX
    cropTop = maxOf(pMinY, bandTop).let { if (it.isFinite()) it else pMinY }
    cropRight = pMaxX
    val unboundedCropBottom = minOf(pMaxY, bandBottom).let { if (it.isFinite()) it else pMaxY }
    cropBottom =
      if (isTallThumbnailCrop) {
        minOf(unboundedCropBottom, maxThumbnailBottom).coerceAtLeast(cropTop + 64f)
      } else {
        unboundedCropBottom
      }
  } else if (pagedLayout != null) {
    val safePageIdx = (targetPdfPageIndex ?: 0).coerceIn(0, pagedLayout.safePageCount - 1)
    val pageTop = safePageIdx * pagedLayout.pageHeight
    val pageBottom = pageTop + pagedLayout.pageHeight
    val pageLeft = 0f
    val pageRight = pagedLayout.pageWidth
    cropLeft = pageLeft
    cropTop = pageTop
    cropRight = pageRight
    cropBottom = pageBottom
    strokesForRender =
      slot.strokes.filter { stroke ->
        strokeIntersectsWorldRect(stroke, pageLeft, pageTop, pageRight, pageBottom)
      }
    visibleTextItemsForRender =
      slot.textItems.filter { item ->
        if (item.text.isEmpty() && !item.checkboxEveryLine) return@filter false
        val itemBounds =
          computeTextItemsWorldBounds(
            items = listOf(item),
            context = context,
            importedFonts = importedFonts,
            fallbackFontOption = fallbackTextFont,
            fallbackCustomFontId = fallbackCustomFontId,
          )
        if (itemBounds != null) {
          itemBounds.right >= pageLeft && itemBounds.left <= pageRight && itemBounds.bottom >= pageTop && itemBounds.top <= pageBottom
        } else {
          item.centerX in pageLeft..pageRight && item.centerY in pageTop..pageBottom
        }
      }
  } else {
    strokesForRender = slot.strokes
    visibleTextItemsForRender = slot.textItems.filter { it.text.isNotEmpty() }

    val cropDecision =
      resolveInfiniteCanvasExportCrop(
        strokes = strokesForRender,
        textItems = visibleTextItemsForRender,
        currentViewport = currentViewport,
        isFullImageExport = isFullImageExport,
        context = context,
        importedFonts = importedFonts,
        fallbackTextFont = fallbackTextFont,
        fallbackCustomFontId = fallbackCustomFontId,
        defaultSize = defaultSize,
      )
    cropLeft = cropDecision.left
    cropTop = cropDecision.top
    cropRight = cropDecision.right
    cropBottom = cropDecision.bottom
  }

  val safeMaxOut = maxOutputPx.coerceIn(128, if (isFullImageExport && isInfinite) 4096 else 2048)
  val safeMinOut = if (pdfDoc != null || pagedLayout != null) minOf(64, safeMaxOut) else minOf(256, safeMaxOut)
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
      if (pagedLayout != null) {
        withTransform({
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
          drawWorldRegionPageDecoration(
            decoration = decoration,
            lineColor = patternColor,
            visLeft = 0f,
            visTop = 0f,
            visRight = cropW,
            visBottom = cropH,
            patternStrokeWidth = lineStroke,
            clampToFreeCanvasSheet = false,
            decorationType = decorationType,
          )
        }
      } else {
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
            clampToFreeCanvasSheet = false,
            decorationType = decorationType,
          )
        }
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
      val fullPageTargetW = (dstRight - dstLeft).coerceIn(64, 1600)
      val fullPageTargetH = (dstBottom - dstTop).coerceIn(64, FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX)
      val isCroppedTallThumbnail =
        failIfPdfPageMissing && targetPdfPage.height > targetPdfPage.width * 1.6f
      val renderedPage =
        if (targetPdfPage.isBlankAppended || targetPdfPage.sourcePdfPageIndex < 0) {
          val blankBmp = Bitmap.createBitmap(
            (dstRight - dstLeft).coerceIn(1, 2048),
            (dstBottom - dstTop).coerceIn(1, 2048),
            Bitmap.Config.ARGB_8888,
          )
          val blankCanvas = AndroidCanvas(blankBmp)
          blankCanvas.drawColor(bgColor.toArgb())
          drawExportPageDecoration(
            canvas = blankCanvas,
            decoration = decoration,
            decorationType = decorationType,
            canvasBgColor = bgColor,
            width = blankBmp.width.toFloat(),
            height = blankBmp.height.toFloat(),
            scale = scale,
          )
          blankBmp
        } else if (context != null && pdfDoc != null) {
          val pdfFile = FreeCanvasPdfStorage.pdfFileForId(context, pdfDoc.pdfFileId)
          val srcIdx = targetPdfPage.sourcePdfPageIndex
          if (isCroppedTallThumbnail) {
            val topCropH =
              ((cropBottom - targetPdfPage.top).coerceAtLeast(64f) * scale)
                .roundToInt()
                .coerceIn(64, 2200)
            FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
              file = pdfFile,
              pageIndex = srcIdx,
              fullWidthPx = fullPageTargetW,
              fullHeightPx = fullPageTargetH,
              tileTopPx = 0,
              tileHeightPx = topCropH,
            ) ?: FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
              file = pdfFile,
              pageIndex = srcIdx,
              targetWidthPx = fullPageTargetW,
              targetHeightPx = (dstBottom - dstTop).coerceIn(64, 2200),
            )
          } else {
            FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
              file = pdfFile,
              pageIndex = srcIdx,
              targetWidthPx = fullPageTargetW,
              targetHeightPx = (dstBottom - dstTop).coerceIn(64, 2200),
            ) ?: FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
              file = pdfFile,
              pageIndex = srcIdx,
              fullWidthPx = fullPageTargetW,
              fullHeightPx = fullPageTargetH,
              tileTopPx = 0,
              tileHeightPx = (dstBottom - dstTop).coerceIn(64, 2048),
            )
          } ?: FreeCanvasPdfBitmapCache.getCachedFullPageBitmap(
            pdfDoc.pdfFileId,
            srcIdx,
          )?.let { cachedBmp ->
            runCatching {
              val copyConfig = cachedBmp.config ?: Bitmap.Config.ARGB_8888
              cachedBmp.copy(copyConfig, false)
            }.getOrNull()
          }
        } else {
          null
        }
      if (renderedPage != null) {
        renderedPdfPages[targetPdfPage.pageIndex] = renderedPage
        if (isCroppedTallThumbnail && renderedPage.height < dstBottom - dstTop) {
          val croppedDstRect =
            android.graphics.Rect(
              dstLeft,
              dstTop,
              dstRight,
              dstTop + ((cropBottom - targetPdfPage.top).coerceAtLeast(1f) * scale).roundToInt(),
            )
          androidCanvas.drawBitmap(renderedPage, null, croppedDstRect, null)
        } else {
          androidCanvas.drawBitmap(renderedPage, null, dstRect, null)
        }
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
            val renderContent: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
              drawInterleavedFreeCanvasContent(
                drawScope = this,
                strokes = strokesForRender,
                activeStroke = null,
                textItems = visibleTextItemsForRender,
                imageItems = slot.imageItems,
                imageBitmapProvider = { fileId ->
                  context?.let { FreeCanvasImageStorage.decodeBitmapCached(it, fileId) }
                },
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
                checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              )
            }
            if (pagedLayout != null) {
              clipRect(cropLeft, cropTop, cropRight, cropBottom) {
                renderContent()
              }
            } else {
              renderContent()
            }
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

private const val MAX_PNG_EXPORT_WIDTH_PX = 2048
private const val MAX_PNG_EXPORT_PIXELS = 48_000_000L
private const val PNG_EXPORT_TILE_HEIGHT_PX = 2048

internal fun computeFullResPdfPngDimensions(
  cropWidth: Float,
  cropHeight: Float,
): Pair<Int, Int> {
  val safeW = cropWidth.coerceAtLeast(1f)
  val safeH = cropHeight.coerceAtLeast(1f)
  var scale = minOf(2.5f, MAX_PNG_EXPORT_WIDTH_PX.toFloat() / safeW)
  val maxHeightScale = FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX.toFloat() / safeH
  if (scale > maxHeightScale) {
    scale = maxHeightScale
  }
  val estPixels = (safeW * scale).toDouble() * (safeH * scale).toDouble()
  if (estPixels > MAX_PNG_EXPORT_PIXELS.toDouble()) {
    val pixelScale = kotlin.math.sqrt(MAX_PNG_EXPORT_PIXELS.toDouble() / estPixels).toFloat()
    scale *= pixelScale
  }
  val outW = (safeW * scale).roundToInt().coerceIn(64, MAX_PNG_EXPORT_WIDTH_PX)
  val outH = (safeH * scale).roundToInt().coerceIn(64, FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX)
  return outW to outH
}

internal fun renderSlotToFullResPngBitmap(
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
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  currentViewport: FreeCanvasViewportExportCrop? = null,
  onProgress: ((Float) -> Unit)? = null,
): Bitmap {
  val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
  if (pdfDoc == null || pdfDoc.pages.isEmpty()) {
    onProgress?.invoke(0.15f)
    val rendered =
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
        maxOutputPx = if (slot.isInfiniteCanvas) 4096 else 2048,
        failIfPdfPageMissing = false,
        checkboxCheckedLineStyle = checkboxCheckedLineStyle,
        currentViewport = currentViewport,
        isFullImageExport = true,
      )!!
    onProgress?.invoke(1f)
    return rendered
  }

  val targetPdfPage = pdfDoc.pages[(targetPdfPageIndex ?: 0).coerceIn(0, pdfDoc.pages.lastIndex)]
  val worldW = pdfDoc.totalWidth
  val worldH = pdfDoc.totalHeight
  val useSavedBg = preserveBackground && slot.hasSavedBackground
  val bgColor =
    if (useSavedBg) slot.resolvedBackgroundColor(isDarkTheme) else fallbackBackgroundColor
  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(bgColor)
  val surroundColor = if (isLightBg) Color(0xFFE6E8EC) else Color(0xFF0A0C10)

  val idx = targetPdfPage.pageIndex
  val prevBottom = pdfDoc.pages.firstOrNull { it.pageIndex == idx - 1 }?.bottom
  val nextTop = pdfDoc.pages.firstOrNull { it.pageIndex == idx + 1 }?.top
  val bandTop =
    if (prevBottom != null) (prevBottom + targetPdfPage.top) * 0.5f else Float.NEGATIVE_INFINITY
  val bandBottom =
    if (nextTop != null) (targetPdfPage.bottom + nextTop) * 0.5f else Float.POSITIVE_INFINITY

  val strokesForRender =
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
  val visibleTextItemsForRender =
    slot.textItems.filter { item ->
      if (item.text.isEmpty() && !item.checkboxEveryLine) return@filter false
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

  val cropLeft = pMinX
  val cropTop = maxOf(pMinY, bandTop).let { if (it.isFinite()) it else pMinY }
  val cropRight = pMaxX
  val cropBottom = minOf(pMaxY, bandBottom).let { if (it.isFinite()) it else pMaxY }
  val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
  val cropH = (cropBottom - cropTop).coerceAtLeast(1f)
  val (outW, outH) = computeFullResPdfPngDimensions(cropW, cropH)
  val scaleX = outW.toFloat() / cropW
  val scaleY = outH.toFloat() / cropH
  val scale = minOf(scaleX, scaleY)

  val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
  val androidCanvas = AndroidCanvas(outBitmap)
  val density = Density(1f)
  val drawScope = CanvasDrawScope()

  androidCanvas.drawColor(
    android.graphics.Color.argb(
      (surroundColor.alpha * 255f).roundToInt(),
      (surroundColor.red * 255f).roundToInt(),
      (surroundColor.green * 255f).roundToInt(),
      (surroundColor.blue * 255f).roundToInt(),
    )
  )

  val dstLeft = ((targetPdfPage.left - cropLeft) * scale).roundToInt()
  val dstTop = ((targetPdfPage.top - cropTop) * scale).roundToInt()
  val dstRight = ((targetPdfPage.right - cropLeft) * scale).roundToInt()
  val dstBottom = ((targetPdfPage.bottom - cropTop) * scale).roundToInt()
  val fullPageW = (dstRight - dstLeft).coerceAtLeast(64)
  val fullPageH = (dstBottom - dstTop).coerceAtLeast(64)

  val pdfFile = context?.let { FreeCanvasPdfStorage.pdfFileForId(it, pdfDoc.pdfFileId) }
  var drewAnyTile = false
  onProgress?.invoke(0.08f)
  if (targetPdfPage.isBlankAppended || targetPdfPage.sourcePdfPageIndex < 0) {
    drewAnyTile = true
    val pageBgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor.toArgb() }
    androidCanvas.drawRect(dstLeft.toFloat(), dstTop.toFloat(), dstRight.toFloat(), dstBottom.toFloat(), pageBgPaint)
    androidCanvas.save()
    androidCanvas.clipRect(dstLeft.toFloat(), dstTop.toFloat(), dstRight.toFloat(), dstBottom.toFloat())
    androidCanvas.translate(dstLeft.toFloat(), dstTop.toFloat())
    val decoration = if (useSavedBg) slot.pageDecoration else fallbackDecoration
    val decorationType = if (useSavedBg) slot.pageDecorationType else fallbackDecorationType
    drawExportPageDecoration(
      canvas = androidCanvas,
      decoration = decoration,
      decorationType = decorationType,
      canvasBgColor = bgColor,
      width = fullPageW.toFloat(),
      height = fullPageH.toFloat(),
      scale = scale,
    )
    androidCanvas.restore()
    onProgress?.invoke(0.52f)
  } else if (pdfFile != null) {
    val srcIdx = targetPdfPage.sourcePdfPageIndex
    var tileTop = 0
    while (tileTop < fullPageH) {
      val tileH = minOf(PNG_EXPORT_TILE_HEIGHT_PX, fullPageH - tileTop)
      val tileBmp =
        FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
          file = pdfFile,
          pageIndex = srcIdx,
          fullWidthPx = fullPageW,
          fullHeightPx = fullPageH,
          tileTopPx = tileTop,
          tileHeightPx = tileH,
        )
      if (tileBmp != null) {
        drewAnyTile = true
        val tileDst =
          android.graphics.Rect(
            dstLeft,
            dstTop + tileTop,
            dstRight,
            dstTop + tileTop + tileH,
          )
        try {
          androidCanvas.drawBitmap(tileBmp, null, tileDst, null)
        } finally {
          if (!tileBmp.isRecycled) tileBmp.recycle()
        }
      }
      tileTop += tileH
      val frac = (tileTop.toFloat() / fullPageH.toFloat()).coerceIn(0f, 1f)
      onProgress?.invoke(0.08f + frac * 0.44f)
    }
    if (!drewAnyTile) {
      val fallbackBmp =
        FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
          file = pdfFile,
          pageIndex = srcIdx,
          targetWidthPx = fullPageW,
          targetHeightPx = fullPageH.coerceAtMost(FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX),
        ) ?: FreeCanvasPdfBitmapCache.getCachedFullPageBitmap(
          pdfDoc.pdfFileId,
          srcIdx,
        )?.let { cachedBmp ->
          runCatching {
            val copyConfig = cachedBmp.config ?: Bitmap.Config.ARGB_8888
            cachedBmp.copy(copyConfig, false)
          }.getOrNull()
        }
      if (fallbackBmp != null) {
        drewAnyTile = true
        val pageDst = android.graphics.Rect(dstLeft, dstTop, dstRight, dstBottom)
        try {
          androidCanvas.drawBitmap(fallbackBmp, null, pageDst, null)
        } finally {
          if (!fallbackBmp.isRecycled) fallbackBmp.recycle()
        }
      }
    }
  }
  if (!drewAnyTile) {
    val whitePaint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
    androidCanvas.drawRect(android.graphics.Rect(dstLeft, dstTop, dstRight, dstBottom), whitePaint)
  }

  if (strokesForRender.isNotEmpty() || visibleTextItemsForRender.isNotEmpty()) {
    val stripHeightPx = (MAX_PDF_STRIP_PIXELS / outW.coerceAtLeast(1)).coerceIn(256, outH)
    var stripY = 0
    while (stripY < outH) {
      val curStripH = minOf(stripHeightPx, outH - stripY)
      val stripWorldTop = cropTop + (stripY / scale)
      val stripWorldBottom = cropTop + ((stripY + curStripH) / scale)
      val stripStrokes =
        strokesForRender.filter { stroke ->
          strokeIntersectsWorldRect(stroke, cropLeft, stripWorldTop, cropRight, stripWorldBottom)
        }
      if (stripStrokes.isNotEmpty() || visibleTextItemsForRender.isNotEmpty()) {
        val stripBmp = Bitmap.createBitmap(outW, curStripH, Bitmap.Config.ARGB_8888)
        try {
          drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = androidx.compose.ui.graphics.Canvas(stripBmp.asImageBitmap()),
            size = Size(outW.toFloat(), curStripH.toFloat()),
          ) {
            withTransform({
              scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
              translate(left = -cropLeft, top = -stripWorldTop)
            }) {
              drawInterleavedFreeCanvasContent(
                drawScope = this,
                strokes = stripStrokes,
                activeStroke = null,
                textItems = visibleTextItemsForRender,
                imageItems = slot.imageItems,
                imageBitmapProvider = { fileId ->
                  context?.let { FreeCanvasImageStorage.decodeBitmapCached(it, fileId) }
                },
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
                pdfPageBitmapProvider = { null },
                checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              )
            }
          }
          androidCanvas.drawBitmap(stripBmp, 0f, stripY.toFloat(), null)
        } finally {
          if (!stripBmp.isRecycled) stripBmp.recycle()
        }
      }
      stripY += curStripH
      val stripFrac = (stripY.toFloat() / outH.toFloat()).coerceIn(0f, 1f)
      onProgress?.invoke(0.55f + stripFrac * 0.42f)
    }
  }
  onProgress?.invoke(1f)

  return outBitmap
}

internal fun exportFreeCanvasSlotToPng(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  timestampMs: Long = System.currentTimeMillis(),
  targetPdfPageIndex: Int? = null,
  currentViewport: FreeCanvasViewportExportCrop? = null,
  onProgress: ((Float) -> Unit)? = null,
): FreeCanvasExportResult {
  val baseName = formatExportImageBaseName(slot.name, timestampMs)
  onProgress?.invoke(0.05f)
  val bitmap =
    renderSlotToFullResPngBitmap(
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
      checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
      currentViewport = currentViewport,
      onProgress = { renderProg ->
        onProgress?.invoke(0.05f + renderProg.coerceIn(0f, 1f) * 0.75f)
      },
    )

  return try {
    onProgress?.invoke(0.85f)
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
    ).copy(mimeType = "image/png", isImage = true).also {
      onProgress?.invoke(1f)
    }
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
        maxOutputPx = 256,
        failIfPdfPageMissing = true,
        checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
      )
    }.getOrNull() ?: return null
  val squareBmp =
    runCatching {
      FreeCanvasPdfBitmapCache.cropBitmapToTopSquare(
        source = bmp,
        sidePx = FreeCanvasPdfBitmapCache.DEFAULT_THUMBNAIL_MAX_PX,
      )
    }.getOrNull() ?: bmp
  return try {
    val out = ByteArrayOutputStream()
    if (!squareBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) return null
    out.toByteArray().takeIf { it.isNotEmpty() }
  } catch (_: Throwable) {
    null
  } finally {
    if (squareBmp !== bmp && !squareBmp.isRecycled) squareBmp.recycle()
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
        imageBytesProvider = { imageFileId ->
          FreeCanvasImageStorage.readImageBytes(context.filesDir, imageFileId)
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

internal data class CanvasPdfExportPage(
  val pageIndex: Int,
  val worldLeft: Float,
  val worldTop: Float,
  val worldRight: Float,
  val worldBottom: Float,
  val lightBackgroundColor: Color,
  val darkBackgroundColor: Color,
  val activeBackgroundOverride: Color?,
  val pageDecoration: FreeCanvasPageDecoration,
  val pageDecorationType: FreeCanvasPageDecorationType,
  val hasSavedBackground: Boolean,
  val strokes: List<DrawingStroke>,
  val textItems: List<FreeCanvasTextItem>,
  val isPagedCanvas: Boolean = false,
  val imageItems: List<FreeCanvasImageItem> = emptyList(),
) {
  fun resolvedBackgroundColor(isDarkTheme: Boolean): Color =
    activeBackgroundOverride ?: if (isDarkTheme) darkBackgroundColor else lightBackgroundColor
}

private fun strokeIntersectsWorldRect(
  stroke: DrawingStroke,
  left: Float,
  top: Float,
  right: Float,
  bottom: Float,
): Boolean {
  val pad = stroke.strokeWidthPx * 0.5f + 40f
  for (pt in stroke.points) {
    if (!pt.x.isFinite() || !pt.y.isFinite()) continue
    if (pt.x + pad >= left && pt.x - pad <= right && pt.y + pad >= top && pt.y - pad <= bottom) {
      return true
    }
  }
  return false
}

internal fun buildCanvasPdfExportPages(
  slot: FreeCanvasSaveSlot,
  fallbackBackgroundColor: Color,
  fallbackDecoration: FreeCanvasPageDecoration,
  fallbackDecorationType: FreeCanvasPageDecorationType,
  preserveBackground: Boolean,
  context: Context? = null,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): List<CanvasPdfExportPage> {
  if (slot.isPdfDocument || slot.isInfiniteCanvas) return emptyList()

  val nonBlankTexts = slot.textItems.filter { it.text.isNotEmpty() }
  val pagedLayout = slot.pagedLayout
  if (pagedLayout != null) {
    val useSavedBg = preserveBackground && slot.hasSavedBackground
    val pages = ArrayList<CanvasPdfExportPage>(pagedLayout.safePageCount)
    for (i in 0 until pagedLayout.safePageCount) {
      val pLeft = 0f
      val pTop = i * pagedLayout.pageHeight
      val pRight = pagedLayout.pageWidth
      val pBottom = pTop + pagedLayout.pageHeight
      val pageStrokes =
        slot.strokes.filter { stroke ->
          strokeIntersectsWorldRect(stroke, pLeft, pTop, pRight, pBottom)
        }
      val pageTexts =
        nonBlankTexts.filter { item ->
          val bounds =
            computeTextItemsWorldBounds(
              items = listOf(item),
              context = context,
              importedFonts = importedFonts,
              fallbackFontOption = fallbackTextFont,
              fallbackCustomFontId = fallbackCustomFontId,
            )
          if (bounds != null) {
            bounds.right >= pLeft && bounds.left <= pRight && bounds.bottom >= pTop && bounds.top <= pBottom
          } else {
            item.centerX in pLeft..pRight && item.centerY in pTop..pBottom
          }
        }
      val pageImages =
        slot.imageItems.filter { item ->
          val b = item.worldBounds(includeCrop = true)
          b.right >= pLeft && b.left <= pRight && b.bottom >= pTop && b.top <= pBottom
        }
      val (normStrokes, normTexts, normImages) =
        FreeCanvasDcfCodec.normalizeInterleavedZOrdersAll(pageStrokes, pageTexts, pageImages)
      pages.add(
        CanvasPdfExportPage(
          pageIndex = i,
          worldLeft = pLeft,
          worldTop = pTop,
          worldRight = pRight,
          worldBottom = pBottom,
          lightBackgroundColor = if (useSavedBg) slot.lightBackgroundColor else fallbackBackgroundColor,
          darkBackgroundColor = if (useSavedBg) slot.darkBackgroundColor else fallbackBackgroundColor,
          activeBackgroundOverride = if (useSavedBg) slot.activeBackgroundOverride else null,
          pageDecoration = if (useSavedBg) slot.pageDecoration else fallbackDecoration,
          pageDecorationType = if (useSavedBg) slot.pageDecorationType else fallbackDecorationType,
          hasSavedBackground = useSavedBg,
          strokes = normStrokes,
          textItems = normTexts,
          isPagedCanvas = true,
          imageItems = normImages,
        )
      )
    }
    return pages
  }

  val futurePagesArr =
    slot.schemaMetadataJson?.let { raw ->
      runCatching { JSONObject(raw).optJSONArray("pages") }.getOrNull()
    }

  if (futurePagesArr != null && futurePagesArr.length() > 1) {
    val multiPages = ArrayList<CanvasPdfExportPage>(futurePagesArr.length())
    var cursorY = 0f
    for (i in 0 until futurePagesArr.length()) {
      val pageObj = futurePagesArr.optJSONObject(i) ?: continue
      val pW =
        pageObj.optDouble("width", FREE_CANVAS_WORLD_WIDTH.toDouble()).toFloat().coerceAtLeast(128f)
      val pH =
        pageObj.optDouble("height", FREE_CANVAS_WORLD_HEIGHT.toDouble()).toFloat().coerceAtLeast(128f)
      val pLeft =
        if (pageObj.has("left")) pageObj.optDouble("left", 0.0).toFloat() else 0f
      val pTop =
        if (pageObj.has("top")) pageObj.optDouble("top", cursorY.toDouble()).toFloat() else cursorY
      val pRight = pLeft + pW
      val pBottom = pTop + pH
      cursorY = maxOf(cursorY, pBottom)

      val pageLightBg =
        if (pageObj.has("lightBg")) Color(pageObj.getInt("lightBg")) else slot.lightBackgroundColor
      val pageDarkBg =
        if (pageObj.has("darkBg")) Color(pageObj.getInt("darkBg")) else slot.darkBackgroundColor
      val pageOverrideBg =
        if (pageObj.has("overrideBg") && !pageObj.isNull("overrideBg")) {
          Color(pageObj.getInt("overrideBg"))
        } else {
          slot.activeBackgroundOverride
        }
      val pageDecoration =
        runCatching {
          FreeCanvasPageDecoration.valueOf(pageObj.optString("decoration", slot.pageDecoration.name))
        }.getOrDefault(slot.pageDecoration)
      val pageDecorationType =
        runCatching {
          FreeCanvasPageDecorationType.valueOf(
            pageObj.optString("decorationType", slot.pageDecorationType.name)
          )
        }.getOrDefault(slot.pageDecorationType)

      val pageObjStrokes =
        FreeCanvasDcfCodec.decodeStrokesArray(pageObj.optJSONArray("strokes"))
          .takeIf { it.isNotEmpty() }
      val pageObjTexts =
        FreeCanvasDcfCodec.decodeTextItemsArray(pageObj.optJSONArray("textElements"))
          .filter { it.text.isNotEmpty() }
          .takeIf { it.isNotEmpty() }

      val pageStrokes =
        pageObjStrokes
          ?: slot.strokes.filter { stroke ->
            strokeIntersectsWorldRect(stroke, pLeft, pTop, pRight, pBottom)
          }
      val pageTexts =
        pageObjTexts
          ?: nonBlankTexts.filter { item ->
            val bounds =
              computeTextItemsWorldBounds(
                items = listOf(item),
                context = context,
                importedFonts = importedFonts,
                fallbackFontOption = fallbackTextFont,
                fallbackCustomFontId = fallbackCustomFontId,
              )
            if (bounds != null) {
              bounds.right >= pLeft && bounds.left <= pRight && bounds.bottom >= pTop && bounds.top <= pBottom
            } else {
              item.centerX in pLeft..pRight && item.centerY in pTop..pBottom
            }
          }

      val (normStrokes, normTexts) = FreeCanvasDcfCodec.normalizeInterleavedZOrders(pageStrokes, pageTexts)
      multiPages.add(
        CanvasPdfExportPage(
          pageIndex = pageObj.optInt("pageIndex", i),
          worldLeft = pLeft,
          worldTop = pTop,
          worldRight = pRight,
          worldBottom = pBottom,
          lightBackgroundColor = if (preserveBackground) pageLightBg else fallbackBackgroundColor,
          darkBackgroundColor = if (preserveBackground) pageDarkBg else fallbackBackgroundColor,
          activeBackgroundOverride = if (preserveBackground) pageOverrideBg else null,
          pageDecoration = if (preserveBackground && slot.hasSavedBackground) pageDecoration else fallbackDecoration,
          pageDecorationType =
            if (preserveBackground && slot.hasSavedBackground) pageDecorationType else fallbackDecorationType,
          hasSavedBackground = preserveBackground && slot.hasSavedBackground,
          strokes = normStrokes,
          textItems = normTexts,
        )
      )
    }
    if (multiPages.isNotEmpty()) {
      return multiPages.sortedBy { it.pageIndex }
    }
  }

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
      items = nonBlankTexts,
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

  val cropLeft: Float
  val cropTop: Float
  val cropRight: Float
  val cropBottom: Float
  if (!hasPoint) {
    val cx = FREE_CANVAS_WORLD_WIDTH * 0.5f
    val cy = FREE_CANVAS_WORLD_HEIGHT * 0.5f
    cropLeft = (cx - defaultSize * 0.5f).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
    cropTop = (cy - defaultSize * 0.5f).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)
    cropRight = (cropLeft + defaultSize).coerceAtMost(FREE_CANVAS_WORLD_WIDTH)
    cropBottom = (cropTop + defaultSize).coerceAtMost(FREE_CANVAS_WORLD_HEIGHT)
  } else {
    val rawW = (maxX - minX).coerceAtLeast(defaultSize)
    val rawH = (maxY - minY).coerceAtLeast(defaultSize)
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val targetLeft = (cx - rawW * 0.5f).coerceIn(0f, (FREE_CANVAS_WORLD_WIDTH - rawW).coerceAtLeast(0f))
    val targetTop = (cy - rawH * 0.5f).coerceIn(0f, (FREE_CANVAS_WORLD_HEIGHT - rawH).coerceAtLeast(0f))
    cropLeft = targetLeft
    cropTop = targetTop
    cropRight = (targetLeft + rawW).coerceAtMost(FREE_CANVAS_WORLD_WIDTH)
    cropBottom = (targetTop + rawH).coerceAtMost(FREE_CANVAS_WORLD_HEIGHT)
  }

  val useSavedBg = preserveBackground && slot.hasSavedBackground
  return listOf(
    CanvasPdfExportPage(
      pageIndex = 0,
      worldLeft = cropLeft,
      worldTop = cropTop,
      worldRight = cropRight,
      worldBottom = cropBottom,
      lightBackgroundColor = if (useSavedBg) slot.lightBackgroundColor else fallbackBackgroundColor,
      darkBackgroundColor = if (useSavedBg) slot.darkBackgroundColor else fallbackBackgroundColor,
      activeBackgroundOverride = if (useSavedBg) slot.activeBackgroundOverride else null,
      pageDecoration = if (useSavedBg) slot.pageDecoration else fallbackDecoration,
      pageDecorationType = if (useSavedBg) slot.pageDecorationType else fallbackDecorationType,
      hasSavedBackground = useSavedBg,
      strokes = slot.strokes,
      textItems = nonBlankTexts,
    )
  )
}

private const val MAX_PDF_PAGE_DIM_PX = 14400
private const val MAX_PDF_STRIP_PIXELS = 2_000_000

private data class PdfPageExportDimensions(
  val pageW: Int,
  val pageH: Int,
  val scale: Float,
  val stripHeightPx: Int,
)

private fun computePdfPageExportDimensions(page: CanvasPdfExportPage): PdfPageExportDimensions {
  val cropW = (page.worldRight - page.worldLeft).coerceAtLeast(1f)
  val cropH = (page.worldBottom - page.worldTop).coerceAtLeast(1f)
  val maxDim = maxOf(cropW, cropH)
  val scale = if (maxDim > MAX_PDF_PAGE_DIM_PX) MAX_PDF_PAGE_DIM_PX.toFloat() / maxDim else 1f
  val pageW = (cropW * scale).roundToInt().coerceIn(1, MAX_PDF_PAGE_DIM_PX)
  val pageH = (cropH * scale).roundToInt().coerceIn(1, MAX_PDF_PAGE_DIM_PX)
  val maxStripH = (MAX_PDF_STRIP_PIXELS / pageW.coerceAtLeast(1)).coerceIn(128, pageH)
  return PdfPageExportDimensions(
    pageW = pageW,
    pageH = pageH,
    scale = scale,
    stripHeightPx = maxStripH,
  )
}

private fun renderCanvasPdfExportStripToBitmap(
  page: CanvasPdfExportPage,
  dims: PdfPageExportDimensions,
  stripTopPx: Int,
  stripHeightPx: Int,
  isDarkTheme: Boolean,
  context: Context?,
  textPaletteColors: List<Color?>,
  importedFonts: List<ImportedFontFamily>,
  fallbackTextFont: FreeCanvasFontOption,
  fallbackCustomFontId: String?,
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
): Bitmap {
  val bgColor = page.resolvedBackgroundColor(isDarkTheme)
  val scale = dims.scale
  val outW = dims.pageW
  val outH = stripHeightPx.coerceAtLeast(1)
  val stripWorldTop = page.worldTop + (stripTopPx / scale)
  val stripWorldBottom = page.worldTop + ((stripTopPx + outH) / scale)

  val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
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
    canvas = androidx.compose.ui.graphics.Canvas(outBitmap.asImageBitmap()),
    size = size,
  ) {
    drawRect(color = bgColor, size = size)
    if (page.pageDecoration != FreeCanvasPageDecoration.BLANK) {
      val lineStroke = (2.2f / scale).coerceIn(1.5f, 4f)
      if (page.isPagedCanvas) {
        val localTop = stripWorldTop - page.worldTop
        val localBottom = stripWorldBottom - page.worldTop
        withTransform({
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
          translate(left = -page.worldLeft, top = -localTop)
        }) {
          drawWorldRegionPageDecoration(
            decoration = page.pageDecoration,
            lineColor = patternColor,
            visLeft = page.worldLeft,
            visTop = localTop,
            visRight = page.worldRight,
            visBottom = localBottom,
            patternStrokeWidth = lineStroke,
            clampToFreeCanvasSheet = false,
            decorationType = page.pageDecorationType,
          )
        }
      } else {
        withTransform({
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
          translate(left = -page.worldLeft, top = -stripWorldTop)
        }) {
          drawWorldRegionPageDecoration(
            decoration = page.pageDecoration,
            lineColor = patternColor,
            visLeft = page.worldLeft,
            visTop = stripWorldTop,
            visRight = page.worldRight,
            visBottom = stripWorldBottom,
            patternStrokeWidth = lineStroke,
            clampToFreeCanvasSheet = true,
            decorationType = page.pageDecorationType,
          )
        }
      }
    }
  }

  val stripStrokes =
    page.strokes.filter { stroke ->
      strokeIntersectsWorldRect(stroke, page.worldLeft, stripWorldTop, page.worldRight, stripWorldBottom)
    }
  val hasContentInStrip = stripStrokes.isNotEmpty() || page.textItems.isNotEmpty()
  if (hasContentInStrip) {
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
          translate(left = -page.worldLeft, top = -stripWorldTop)
        }) {
          val drawContent: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            drawInterleavedFreeCanvasContent(
              drawScope = this,
              strokes = stripStrokes,
              activeStroke = null,
              textItems = page.textItems,
              imageItems = page.imageItems,
              imageBitmapProvider = { fileId ->
                context?.let { FreeCanvasImageStorage.decodeBitmapCached(it, fileId) }
              },
              canvasBackgroundColor = bgColor,
              context = context,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = fallbackTextFont,
              defaultCustomFontId = fallbackCustomFontId,
              pathCache = null,
              cullBounds = null,
              worldWidth = if (page.isPagedCanvas) page.worldRight - page.worldLeft else FREE_CANVAS_WORLD_WIDTH,
              worldHeight = if (page.isPagedCanvas) page.worldBottom - page.worldTop else FREE_CANVAS_WORLD_HEIGHT,
              pdfDocument = null,
              pdfPageBitmapProvider = { null },
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
            )
          }
          if (page.isPagedCanvas) {
            clipRect(page.worldLeft, page.worldTop, page.worldRight, page.worldBottom) {
              drawContent()
            }
          } else {
            drawContent()
          }
        }
      }
      AndroidCanvas(outBitmap).drawBitmap(contentBitmap, 0f, 0f, null)
    } finally {
      contentBitmap.recycle()
    }
  }

  return outBitmap
}

private data class PdfJpegStrip(
  val topPx: Int,
  val heightPx: Int,
  val jpegBytes: ByteArray,
)

private data class PdfFallbackPage(
  val widthPx: Int,
  val heightPx: Int,
  val strips: List<PdfJpegStrip>,
)

internal fun writeSlotAsPdfToStream(
  outputStream: OutputStream,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  context: Context? = null,
  onProgress: ((Float) -> Unit)? = null,
) {
  require(!slot.isPdfDocument) { "Cannot re-export a PDF canvas via canvas-to-PDF export" }
  require(!slot.isInfiniteCanvas) { "Cannot export an infinite canvas as PDF" }
  onProgress?.invoke(0.03f)
  val pages =
    buildCanvasPdfExportPages(
      slot = slot,
      fallbackBackgroundColor = uiState.canvasBackgroundColor,
      fallbackDecoration = uiState.pageDecoration,
      fallbackDecorationType = uiState.pageDecorationType,
      preserveBackground = uiState.preserveCanvasBackground,
      context = context,
      importedFonts = uiState.importedFonts,
      fallbackTextFont = uiState.defaultTextFont,
      fallbackCustomFontId = uiState.defaultCustomFontId,
    )
  require(pages.isNotEmpty()) { "No pages to export" }
  onProgress?.invoke(0.08f)

  val pdfDocument = PdfDocument()
  var useFallbackWriter = false
  try {
    for (idx in pages.indices) {
      val page = pages[idx]
      val dims = computePdfPageExportDimensions(page)
      val pageInfo = PdfDocument.PageInfo.Builder(dims.pageW, dims.pageH, idx + 1).create()
      val pdfPage =
        try {
          pdfDocument.startPage(pageInfo)
        } catch (e: IllegalStateException) {
          if (idx == 0) {
            useFallbackWriter = true
            null
          } else {
            throw e
          }
        } catch (e: UnsatisfiedLinkError) {
          if (idx == 0) {
            useFallbackWriter = true
            null
          } else {
            throw e
          }
        }
      if (pdfPage == null) break
      var y = 0
      while (y < dims.pageH) {
        val stripH = minOf(dims.stripHeightPx, dims.pageH - y)
        val stripBitmap =
          renderCanvasPdfExportStripToBitmap(
            page = page,
            dims = dims,
            stripTopPx = y,
            stripHeightPx = stripH,
            isDarkTheme = uiState.isDarkTheme,
            context = context,
            textPaletteColors = uiState.textPaletteColors,
            importedFonts = uiState.importedFonts,
            fallbackTextFont = uiState.defaultTextFont,
            fallbackCustomFontId = uiState.defaultCustomFontId,
            checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
          )
        try {
          pdfPage.canvas.drawBitmap(stripBitmap, 0f, y.toFloat(), null)
        } finally {
          if (!stripBitmap.isRecycled) stripBitmap.recycle()
        }
        y += stripH
        val pageFrac = (y.toFloat() / dims.pageH.toFloat()).coerceIn(0f, 1f)
        val overallFrac = (idx.toFloat() + pageFrac) / pages.size.toFloat()
        onProgress?.invoke(0.08f + overallFrac * 0.82f)
      }
      pdfDocument.finishPage(pdfPage)
    }
    if (!useFallbackWriter) {
      onProgress?.invoke(0.94f)
      pdfDocument.writeTo(outputStream)
      onProgress?.invoke(1f)
    }
  } finally {
    runCatching { pdfDocument.close() }
  }

  if (useFallbackWriter) {
    val encodedPages =
      pages.mapIndexed { idx, page ->
        val dims = computePdfPageExportDimensions(page)
        val strips = ArrayList<PdfJpegStrip>()
        var y = 0
        while (y < dims.pageH) {
          val stripH = minOf(dims.stripHeightPx, dims.pageH - y)
          val bmp =
            renderCanvasPdfExportStripToBitmap(
              page = page,
              dims = dims,
              stripTopPx = y,
              stripHeightPx = stripH,
              isDarkTheme = uiState.isDarkTheme,
              context = context,
              textPaletteColors = uiState.textPaletteColors,
              importedFonts = uiState.importedFonts,
              fallbackTextFont = uiState.defaultTextFont,
              fallbackCustomFontId = uiState.defaultCustomFontId,
              checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
            )
          try {
            val jpegOut = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, jpegOut)
            strips.add(PdfJpegStrip(topPx = y, heightPx = stripH, jpegBytes = jpegOut.toByteArray()))
          } finally {
            if (!bmp.isRecycled) bmp.recycle()
          }
          y += stripH
          val pageFrac = (y.toFloat() / dims.pageH.toFloat()).coerceIn(0f, 1f)
          val overallFrac = (idx.toFloat() + pageFrac) / pages.size.toFloat()
          onProgress?.invoke(0.08f + overallFrac * 0.82f)
        }
        PdfFallbackPage(widthPx = dims.pageW, heightPx = dims.pageH, strips = strips)
      }
    onProgress?.invoke(0.94f)
    writeJpegPagesToPdfStream(encodedPages, outputStream)
    onProgress?.invoke(1f)
  }
}

private fun writeJpegPagesToPdfStream(
  pages: List<PdfFallbackPage>,
  outputStream: OutputStream,
) {
  val docOut = ByteArrayOutputStream()
  val offsets = ArrayList<Int>()
  docOut.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".toByteArray(Charsets.ISO_8859_1))

  // Object 1: Catalog, Object 2: Pages
  var nextObjId = 3
  val pageObjIds = ArrayList<Int>(pages.size)
  val pageImgIds = ArrayList<List<Int>>(pages.size)
  val pageContentIds = ArrayList<Int>(pages.size)
  pages.forEach { page ->
    pageObjIds.add(nextObjId++)
    val imgIds = page.strips.map { nextObjId++ }
    pageImgIds.add(imgIds)
    pageContentIds.add(nextObjId++)
  }

  offsets.add(docOut.size()) // obj 1
  docOut.write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".toByteArray(Charsets.ISO_8859_1))

  offsets.add(docOut.size()) // obj 2
  val kidsRef = pageObjIds.joinToString(" ") { "$it 0 R" }
  docOut.write("2 0 obj\n<< /Type /Pages /Kids [ $kidsRef ] /Count ${pages.size} >>\nendobj\n".toByteArray(Charsets.ISO_8859_1))

  pages.forEachIndexed { i, page ->
    val w = page.widthPx.coerceAtLeast(1)
    val h = page.heightPx.coerceAtLeast(1)
    val pageId = pageObjIds[i]
    val imgIds = pageImgIds[i]
    val contentId = pageContentIds[i]
    val xObjectEntries =
      imgIds.mapIndexed { sIdx, imgId -> "/Im$sIdx $imgId 0 R" }.joinToString(" ")

    offsets.add(docOut.size())
    docOut.write(
      (
        "$pageId 0 obj\n" +
          "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] " +
          "/Resources << /ProcSet [/PDF /ImageC] /XObject << $xObjectEntries >> >> " +
          "/Contents $contentId 0 R >>\nendobj\n"
      ).toByteArray(Charsets.ISO_8859_1)
    )

    page.strips.forEachIndexed { sIdx, strip ->
      val imgId = imgIds[sIdx]
      val sh = strip.heightPx.coerceAtLeast(1)
      offsets.add(docOut.size())
      docOut.write(
        (
          "$imgId 0 obj\n" +
            "<< /Type /XObject /Subtype /Image /Width $w /Height $sh " +
            "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${strip.jpegBytes.size} >>\nstream\n"
        ).toByteArray(Charsets.ISO_8859_1)
      )
      docOut.write(strip.jpegBytes)
      docOut.write("\nendstream\nendobj\n".toByteArray(Charsets.ISO_8859_1))
    }

    val contentBuilder = StringBuilder()
    page.strips.forEachIndexed { sIdx, strip ->
      val yBottom = (h - strip.topPx - strip.heightPx).coerceAtLeast(0)
      contentBuilder.append("q\n$w 0 0 ${strip.heightPx} 0 $yBottom cm\n/Im$sIdx Do\nQ\n")
    }
    val contentStream = contentBuilder.toString().toByteArray(Charsets.ISO_8859_1)
    offsets.add(docOut.size())
    docOut.write("$contentId 0 obj\n<< /Length ${contentStream.size} >>\nstream\n".toByteArray(Charsets.ISO_8859_1))
    docOut.write(contentStream)
    docOut.write("endstream\nendobj\n".toByteArray(Charsets.ISO_8859_1))
  }

  val xrefOffset = docOut.size()
  val totalObjs = offsets.size + 1
  docOut.write("xref\n0 $totalObjs\n0000000000 65535 f \n".toByteArray(Charsets.ISO_8859_1))
  offsets.forEach { offset ->
    docOut.write(String.format(java.util.Locale.US, "%010d 00000 n \n", offset).toByteArray(Charsets.ISO_8859_1))
  }
  docOut.write("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n".toByteArray(Charsets.ISO_8859_1))
  docOut.writeTo(outputStream)
}

internal fun filterStrokesForPdfPage(
  strokes: List<DrawingStroke>,
  page: FreeCanvasPdfPage,
): List<DrawingStroke> =
  strokes.filter { stroke ->
    strokeIntersectsWorldRect(stroke, page.left, page.top, page.right, page.bottom)
  }

internal fun writeAnnotatedPdfSlotToStream(
  outputStream: OutputStream,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  context: Context? = null,
  onProgress: ((Float) -> Unit)? = null,
) {
  val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
  require(pdfDoc != null && pdfDoc.pages.isNotEmpty()) { "Invalid PDF canvas metadata" }
  onProgress?.invoke(0.03f)

  val nonBlankTexts = slot.textItems.filter { it.text.isNotEmpty() || it.checkboxEveryLine }
  val pdfFile = context?.let { FreeCanvasPdfStorage.pdfFileForId(it, pdfDoc.pdfFileId) }
  val useSavedBg = uiState.preserveCanvasBackground && slot.hasSavedBackground
  val bgColor =
    if (useSavedBg) slot.resolvedBackgroundColor(uiState.isDarkTheme)
    else uiState.canvasBackgroundColor

  fun pageDimensionsFor(page: FreeCanvasPdfPage): PdfPageExportDimensions {
    val cropW = page.width.coerceAtLeast(1f)
    val cropH = page.height.coerceAtLeast(1f)
    val maxDim = maxOf(cropW, cropH)
    val scale = if (maxDim > MAX_PDF_PAGE_DIM_PX) MAX_PDF_PAGE_DIM_PX.toFloat() / maxDim else 1f
    val pageW = (cropW * scale).roundToInt().coerceIn(1, MAX_PDF_PAGE_DIM_PX)
    val pageH = (cropH * scale).roundToInt().coerceIn(1, MAX_PDF_PAGE_DIM_PX)
    val maxStripH = (MAX_PDF_STRIP_PIXELS / pageW.coerceAtLeast(1)).coerceIn(128, pageH)
    return PdfPageExportDimensions(
      pageW = pageW,
      pageH = pageH,
      scale = scale,
      stripHeightPx = maxStripH,
    )
  }

  fun renderAnnotatedPdfStripBitmap(
    page: FreeCanvasPdfPage,
    dims: PdfPageExportDimensions,
    stripTopPx: Int,
    stripHeightPx: Int,
    pageStrokes: List<DrawingStroke>,
    pageTexts: List<FreeCanvasTextItem>,
  ): Bitmap {
    val outW = dims.pageW
    val outH = stripHeightPx.coerceAtLeast(1)
    val scale = dims.scale
    val stripWorldTop = page.top + (stripTopPx / scale)
    val stripWorldBottom = page.top + ((stripTopPx + outH) / scale)
    val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val androidCanvas = AndroidCanvas(outBitmap)
    androidCanvas.drawColor(android.graphics.Color.WHITE)

    if (page.isBlankAppended || page.sourcePdfPageIndex < 0) {
      androidCanvas.drawColor(bgColor.toArgb())
      androidCanvas.save()
      androidCanvas.translate(0f, -stripTopPx.toFloat())
      drawExportPageDecoration(
        canvas = androidCanvas,
        decoration = uiState.pageDecoration,
        decorationType = uiState.pageDecorationType,
        canvasBgColor = bgColor,
        width = outW.toFloat(),
        height = dims.pageH.toFloat(),
        scale = scale,
      )
      androidCanvas.restore()
    } else {
      val srcIdx = page.sourcePdfPageIndex
      val tileBmp =
        if (pdfFile != null) {
          FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
            file = pdfFile,
            pageIndex = srcIdx,
            fullWidthPx = outW,
            fullHeightPx = dims.pageH,
            tileTopPx = stripTopPx,
            tileHeightPx = outH,
          ) ?: if (stripTopPx == 0 && outH == dims.pageH) {
            FreeCanvasPdfStorage.renderPdfPageToBitmapSync(
              file = pdfFile,
              pageIndex = srcIdx,
              targetWidthPx = outW,
              targetHeightPx = dims.pageH.coerceAtMost(FreeCanvasPdfBitmapCache.MAX_TALL_FULL_HEIGHT_PX),
            )
          } else {
            null
          }
        } else {
          null
        }

      if (tileBmp != null) {
        try {
          androidCanvas.drawBitmap(
            tileBmp,
            null,
            android.graphics.Rect(0, 0, outW, outH),
            null,
          )
        } finally {
          if (!tileBmp.isRecycled) tileBmp.recycle()
        }
      }
    }

    val stripStrokes =
      pageStrokes.filter { stroke ->
        strokeIntersectsWorldRect(stroke, page.left, stripWorldTop, page.right, stripWorldBottom)
      }
    val pageImages =
      slot.imageItems.filter { item ->
        val b = item.worldBounds(includeCrop = true)
        b.right >= page.left && b.left <= page.right && b.bottom >= stripWorldTop && b.top <= stripWorldBottom
      }
    if (stripStrokes.isNotEmpty() || pageTexts.isNotEmpty() || pageImages.isNotEmpty()) {
      val contentBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      try {
        val drawScope = CanvasDrawScope()
        drawScope.draw(
          density = Density(1f),
          layoutDirection = LayoutDirection.Ltr,
          canvas = androidx.compose.ui.graphics.Canvas(contentBitmap.asImageBitmap()),
          size = Size(outW.toFloat(), outH.toFloat()),
        ) {
          withTransform({
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            translate(left = -page.left, top = -stripWorldTop)
          }) {
            drawInterleavedFreeCanvasContent(
              drawScope = this,
              strokes = stripStrokes,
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
        androidCanvas.drawBitmap(contentBitmap, 0f, 0f, null)
      } finally {
        if (!contentBitmap.isRecycled) contentBitmap.recycle()
      }
    }
    return outBitmap
  }

  val pages = pdfDoc.pages.sortedBy { it.pageIndex }
  val perPageContent =
    pages.map { page ->
      val pageStrokes = filterStrokesForPdfPage(slot.strokes, page)
      val pageTexts =
        nonBlankTexts.filter { item ->
          val bounds =
            computeTextItemsWorldBounds(
              items = listOf(item),
              context = context,
              importedFonts = uiState.importedFonts,
              fallbackFontOption = uiState.defaultTextFont,
              fallbackCustomFontId = uiState.defaultCustomFontId,
            )
          if (bounds != null) {
            bounds.right >= page.left &&
              bounds.left <= page.right &&
              bounds.bottom >= page.top &&
              bounds.top <= page.bottom
          } else {
            item.centerX in page.left..page.right && item.centerY in page.top..page.bottom
          }
        }
      Triple(page, pageStrokes, pageTexts)
    }
  onProgress?.invoke(0.08f)

  if (pdfFile != null && pdfFile.isFile) {
    val incrementalOk =
      runCatching {
        FreeCanvasPdfIncrementalExporter.tryExportIncremental(
          pdfFile = pdfFile,
          outputStream = outputStream,
          pdfDoc = pdfDoc,
          perPageContent = perPageContent,
          bgColor = bgColor,
          context = context,
          uiState = uiState,
          onProgress = onProgress,
          imageItems = slot.imageItems,
        )
      }.getOrDefault(false)
    if (incrementalOk) return
  }

  val outPdf = PdfDocument()
  var useFallbackWriter = false
  try {
    for (idx in perPageContent.indices) {
      val (page, pageStrokes, pageTexts) = perPageContent[idx]
      val dims = pageDimensionsFor(page)
      val pageInfo = PdfDocument.PageInfo.Builder(dims.pageW, dims.pageH, idx + 1).create()
      val outPage =
        try {
          outPdf.startPage(pageInfo)
        } catch (e: IllegalStateException) {
          if (idx == 0) {
            useFallbackWriter = true
            null
          } else {
            throw e
          }
        } catch (e: UnsatisfiedLinkError) {
          if (idx == 0) {
            useFallbackWriter = true
            null
          } else {
            throw e
          }
        }
      if (outPage == null) break
      var y = 0
      while (y < dims.pageH) {
        val stripH = minOf(dims.stripHeightPx, dims.pageH - y)
        val stripBmp =
          renderAnnotatedPdfStripBitmap(page, dims, y, stripH, pageStrokes, pageTexts)
        try {
          outPage.canvas.drawBitmap(stripBmp, 0f, y.toFloat(), null)
        } finally {
          if (!stripBmp.isRecycled) stripBmp.recycle()
        }
        y += stripH
        val pageFrac = (y.toFloat() / dims.pageH.toFloat()).coerceIn(0f, 1f)
        val overallFrac = (idx.toFloat() + pageFrac) / perPageContent.size.toFloat()
        onProgress?.invoke(0.08f + overallFrac * 0.82f)
      }
      outPdf.finishPage(outPage)
    }
    if (!useFallbackWriter) {
      onProgress?.invoke(0.94f)
      outPdf.writeTo(outputStream)
      onProgress?.invoke(1f)
    }
  } finally {
    runCatching { outPdf.close() }
  }

  if (useFallbackWriter) {
    val encodedPages =
      perPageContent.mapIndexed { idx, (page, pageStrokes, pageTexts) ->
        val dims = pageDimensionsFor(page)
        val strips = ArrayList<PdfJpegStrip>()
        var y = 0
        while (y < dims.pageH) {
          val stripH = minOf(dims.stripHeightPx, dims.pageH - y)
          val bmp = renderAnnotatedPdfStripBitmap(page, dims, y, stripH, pageStrokes, pageTexts)
          try {
            val jpegOut = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, jpegOut)
            strips.add(PdfJpegStrip(topPx = y, heightPx = stripH, jpegBytes = jpegOut.toByteArray()))
          } finally {
            if (!bmp.isRecycled) bmp.recycle()
          }
          y += stripH
          val pageFrac = (y.toFloat() / dims.pageH.toFloat()).coerceIn(0f, 1f)
          val overallFrac = (idx.toFloat() + pageFrac) / perPageContent.size.toFloat()
          onProgress?.invoke(0.08f + overallFrac * 0.82f)
        }
        PdfFallbackPage(widthPx = dims.pageW, heightPx = dims.pageH, strips = strips)
      }
    onProgress?.invoke(0.94f)
    writeJpegPagesToPdfStream(encodedPages, outputStream)
    onProgress?.invoke(1f)
  }
}

internal fun exportFreeCanvasSlotToPdf(
  context: Context,
  slot: FreeCanvasSaveSlot,
  uiState: FreeCanvasUiState,
  onProgress: ((Float) -> Unit)? = null,
): FreeCanvasExportResult {
  if (slot.isInfiniteCanvas) {
    return FreeCanvasExportResult(
      success = false,
      errorMessage = "Cannot export an infinite canvas as PDF",
    )
  }
  val baseName = sanitizeExportFileBaseName(slot.name, fallback = "Canvas")
  onProgress?.invoke(0.02f)
  return exportBytesToDestination(
    context = context,
    uiState = uiState,
    baseName = baseName,
    extension = "pdf",
    mimeType = "application/pdf",
    fallbackMimeType = null,
    writeContent = { out ->
      if (slot.isPdfDocument) {
        writeAnnotatedPdfSlotToStream(
          outputStream = out,
          slot = slot,
          uiState = uiState,
          context = context,
          onProgress = onProgress,
        )
      } else {
        writeSlotAsPdfToStream(
          outputStream = out,
          slot = slot,
          uiState = uiState,
          context = context,
          onProgress = onProgress,
        )
      }
    },
  ).copy(mimeType = "application/pdf", isImage = false).also {
    onProgress?.invoke(1f)
  }
}

internal fun exportBytesToDestination(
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
