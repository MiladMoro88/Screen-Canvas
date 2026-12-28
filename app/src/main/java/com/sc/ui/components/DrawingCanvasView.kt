package com.sc.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sc.drawing.DrawingStroke
import com.sc.freecanvas.FREE_CANVAS_MIN_ZOOM
import com.sc.freecanvas.CheckboxCheckedLineStyle
import com.sc.freecanvas.FREE_CANVAS_WORLD_HEIGHT
import com.sc.freecanvas.FREE_CANVAS_WORLD_WIDTH
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasImageItem
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.drawSingleFreeCanvasImageItemOnAndroidCanvas
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.ImportedFontFamily
import com.sc.freecanvas.drawSingleFreeCanvasTextItemOnAndroidCanvas
import com.sc.freecanvas.pagedCanvasStrokeRenderPageSpan
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

@Composable
fun DrawingStrokesCanvas(
  strokes: List<DrawingStroke>,
  activeStroke: DrawingStroke?,
  strokesAlpha: Float = 1f,
  eraserCursorPosition: Offset? = null,
  eraserCursorDiameterPx: Float = 12f,
  modifier: Modifier = Modifier,
) {
  val renderCache = remember { FinishedStrokesRenderCache() }
  val activePathCache = remember { ActiveStrokePathCache() }
  val shaderWarmup = remember { CanvasShaderWarmupState() }

  Box(modifier = modifier.fillMaxSize()) {
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer(
            alpha = strokesAlpha,
            compositingStrategy = CompositingStrategy.Offscreen,
          )
    ) {
      prewarmStrokeShadersIfNeeded(
        warmupState = shaderWarmup,
        activePathCache = activePathCache,
      )
      if (strokes.isNotEmpty()) {
        renderCache.drawCachedStrokes(this, strokes)
      } else {
        renderCache.resetOnClear()
      }
      val active = activeStroke
      if (active != null) {
        drawSingleStroke(
          drawScope = this,
          stroke = active,
          colorOverride = null,
          pathCache = null,
          activePathCache = activePathCache,
        )
      } else {
        activePathCache.reset()
      }
    }

    if (eraserCursorPosition != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = (eraserCursorDiameterPx / 2f).coerceAtLeast(3f)
        drawCircle(
          color = Color.White.copy(alpha = 0.28f),
          radius = radius,
          center = eraserCursorPosition,
        )
        drawCircle(
          color = Color.Black.copy(alpha = 0.42f),
          radius = radius + 0.6.dp.toPx(),
          center = eraserCursorPosition,
          style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.88f),
          radius = radius,
          center = eraserCursorPosition,
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }
    }
  }
}

@Composable
fun FreeCanvasStrokesCanvas(
  canvasBackgroundColor: Color,
  pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BLANK,
  pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  strokes: List<DrawingStroke>,
  activeStroke: DrawingStroke?,
  panOffset: Offset,
  zoom: Float,
  textItems: List<FreeCanvasTextItem> = emptyList(),
  imageItems: List<FreeCanvasImageItem> = emptyList(),
  imageBitmapProvider: ((String) -> android.graphics.Bitmap?)? = null,
  editingTextId: Long? = null,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  defaultCustomFontId: String? = null,
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  activePdfDocument: FreeCanvasPdfDocument? = null,
  pagedLayout: FreeCanvasPagedLayout? = null,
  seamlessPages: Boolean = false,
  lastAutoAddedPageIndex: Int? = null,
  lastAutoAddedPageToken: Long = 0L,
  lastTrimFadeLeading: Boolean = false,
  lastTrimFadeTrailing: Boolean = false,
  lastTrimFadeToken: Long = 0L,
  minZoom: Float = FREE_CANVAS_MIN_ZOOM,
  eraserCursorViewportPosition: Offset? = null,
  eraserCursorViewportDiameterPx: Float = 12f,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val pathCache = remember { IdentityHashMap<DrawingStroke, Path>() }
  val activePathCache = remember { ActiveStrokePathCache() }
  val finishedContentLayer = rememberGraphicsLayer()
  val finishedCacheKey = remember { FreeCanvasFinishedContentCacheKey() }
  val shaderWarmup = remember { CanvasShaderWarmupState() }
  var pdfBitmapRevision by remember { mutableLongStateOf(0L) }
  val isPaged = activePdfDocument == null && pagedLayout != null
  val isInfinite = activePdfDocument == null && pagedLayout == null
  val worldW = activePdfDocument?.totalWidth ?: pagedLayout?.pageWidth ?: FREE_CANVAS_WORLD_WIDTH
  val worldH =
    activePdfDocument?.totalHeight
      ?: pagedLayout?.visualTotalHeight(seamlessPages)
      ?: FREE_CANVAS_WORLD_HEIGHT

  Box(modifier = modifier.fillMaxSize()) {
    FreeCanvasBackgroundAndPdfLayer(
      canvasBackgroundColor = canvasBackgroundColor,
      pageDecoration = pageDecoration,
      pageDecorationType = pageDecorationType,
      panOffset = panOffset,
      zoom = zoom,
      activePdfDocument = activePdfDocument,
      pagedLayout = pagedLayout,
      seamlessPages = seamlessPages,
      lastAutoAddedPageIndex = lastAutoAddedPageIndex,
      lastAutoAddedPageToken = lastAutoAddedPageToken,
      lastTrimFadeLeading = lastTrimFadeLeading,
      lastTrimFadeTrailing = lastTrimFadeTrailing,
      lastTrimFadeToken = lastTrimFadeToken,
      minZoom = minZoom,
      pdfBitmapRevision = pdfBitmapRevision,
      onPdfBitmapReady = { pdfBitmapRevision++ },
    )

    // Separate offscreen layer above background so BlendMode.Clear eraser never clears the sheet fill or PDF
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
      if (!shaderWarmup.isWarmed && size.width > 4f && size.height > 4f) {
        if (strokes.isEmpty() && textItems.isEmpty() && imageItems.isEmpty()) {
          finishedContentLayer.record(size = IntSize(2, 2)) {}
          drawLayer(finishedContentLayer)
        }
        prewarmStrokeShadersIfNeeded(
          warmupState = shaderWarmup,
          activePathCache = activePathCache,
        )
      }
      if (activePdfDocument != null && textItems.isNotEmpty()) {
        // Re-evaluate auto text contrast once a visible PDF page bitmap finishes loading
        @Suppress("UNUSED_VARIABLE")
        val revSnapshot = pdfBitmapRevision
      }
      val safeZoom = if (zoom.isFinite()) zoom.coerceAtLeast(minZoom) else 1f
      val safePanX = if (panOffset.x.isFinite()) panOffset.x else 0f
      val safePanY = if (panOffset.y.isFinite()) panOffset.y else 0f
      val rawVisLeft = (-safePanX) / safeZoom
      val rawVisRight = (size.width - safePanX) / safeZoom
      val rawVisTop = (-safePanY) / safeZoom
      val rawVisBottom = (size.height - safePanY) / safeZoom
      val visLeft = if (activePdfDocument != null || isInfinite) rawVisLeft else rawVisLeft.coerceIn(0f, worldW)
      val visRight = if (activePdfDocument != null || isInfinite) rawVisRight else rawVisRight.coerceIn(0f, worldW)
      val visTop = if (activePdfDocument != null || isInfinite) rawVisTop else rawVisTop.coerceIn(0f, worldH)
      val visBottom = if (activePdfDocument != null || isInfinite) rawVisBottom else rawVisBottom.coerceIn(0f, worldH)
      val viewportWorldBounds =
        if (visRight > visLeft && visBottom > visTop) {
          Rect(visLeft, visTop, visRight, visBottom)
        } else {
          null
        }
      if (pathCache.size > strokes.size + 128 && pathCache.size > 512) {
        val activeSet = strokes.toHashSet()
        pathCache.keys.retainAll(activeSet)
      }

      val activeIsTopmost =
        activeStroke == null ||
          (textItems.none {
            (it.text.isNotEmpty() || it.checkboxEveryLine) &&
              it.id != editingTextId &&
              it.zOrder > activeStroke.zOrder
          } && imageItems.none { it.zOrder > activeStroke.zOrder })
      val hasFinishedContent =
        strokes.isNotEmpty() ||
          textItems.any { (it.text.isNotEmpty() || it.checkboxEveryLine) && it.id != editingTextId } ||
          imageItems.isNotEmpty()

      if (activeIsTopmost) {
        if (hasFinishedContent) {
          val wPx = size.width.roundToInt().coerceAtLeast(1)
          val hPx = size.height.roundToInt().coerceAtLeast(1)
          val currentPdfId = activePdfDocument?.pdfFileId
          val currentRev = if (activePdfDocument != null) pdfBitmapRevision else -1L
          val pagedCacheTag =
            if (isPaged && pagedLayout != null) {
              "${pagedLayout.preset.name}_${pagedLayout.rotated}_${pagedLayout.safePageCount}_$seamlessPages"
            } else {
              null
            }
          val matchesCache =
            finishedCacheKey.matches(
              strokes = strokes,
              textItems = textItems,
              imageItems = imageItems,
              editingTextId = editingTextId,
              canvasBackgroundColor = canvasBackgroundColor,
              panOffset = panOffset,
              zoom = zoom,
              pdfFileId = currentPdfId,
              pdfBitmapRevision = currentRev,
              sizeWidth = size.width,
              sizeHeight = size.height,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = defaultTextFont,
              defaultCustomFontId = defaultCustomFontId,
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              pagedLayoutKey = pagedCacheTag,
            )
          if (!matchesCache) {
            finishedContentLayer.record(size = IntSize(wPx, hPx)) {
              withTransform({
                translate(left = safePanX, top = safePanY)
                scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
              }) {
                if (activePdfDocument != null) {
                  drawInterleavedFreeCanvasContent(
                    drawScope = this,
                    strokes = strokes,
                    activeStroke = null,
                    textItems = textItems,
                    imageItems = imageItems,
                    imageBitmapProvider = imageBitmapProvider,
                    canvasBackgroundColor = canvasBackgroundColor,
                    context = context,
                    editingTextId = editingTextId,
                    textPaletteColors = textPaletteColors,
                    importedFonts = importedFonts,
                    defaultTextFont = defaultTextFont,
                    defaultCustomFontId = defaultCustomFontId,
                    checkboxCheckedLineStyle = checkboxCheckedLineStyle,
                    pathCache = pathCache,
                    cullBounds = viewportWorldBounds,
                    worldWidth = worldW,
                    worldHeight = worldH,
                    pdfDocument = activePdfDocument,
                    pdfPageBitmapProvider = { pageIndex ->
                      FreeCanvasPdfBitmapCache.getCachedBitmapForPage(
                        activePdfDocument.pdfFileId,
                        pageIndex,
                      )
                    },
                  )
                } else if (isPaged && pagedLayout != null) {
                  val pageGap = pagedLayout.pageGap(seamlessPages)
                  val pageW = pagedLayout.pageWidth
                  val pageH = pagedLayout.pageHeight
                  val firstPage = pagedLayout.pageIndexAtVisualY(rawVisTop - 48f, seamlessPages)
                  val lastPage = pagedLayout.pageIndexAtVisualY(rawVisBottom + 48f, seamlessPages)
                  for (pageIdx in firstPage..lastPage) {
                    val visTopPage = pageIdx * (pageH + pageGap)
                    val docTopPage = pageIdx * pageH
                    val gapShiftY = pageIdx * pageGap
                    val pageDocBounds = Rect(0f, docTopPage, pageW, docTopPage + pageH)
                    clipRect(0f, visTopPage, pageW, visTopPage + pageH) {
                      withTransform({ translate(left = 0f, top = gapShiftY) }) {
                        drawInterleavedFreeCanvasContent(
                          drawScope = this,
                          strokes = strokes,
                          activeStroke = null,
                          textItems = textItems,
                          imageItems = imageItems,
                          imageBitmapProvider = imageBitmapProvider,
                          canvasBackgroundColor = canvasBackgroundColor,
                          context = context,
                          editingTextId = editingTextId,
                          textPaletteColors = textPaletteColors,
                          importedFonts = importedFonts,
                          defaultTextFont = defaultTextFont,
                          defaultCustomFontId = defaultCustomFontId,
                          checkboxCheckedLineStyle = checkboxCheckedLineStyle,
                          pathCache = pathCache,
                          cullBounds = pageDocBounds,
                          worldWidth = pageW,
                          worldHeight = pagedLayout.canonicalTotalHeight,
                        )
                      }
                    }
                  }
                } else {
                  drawInterleavedFreeCanvasContent(
                    drawScope = this,
                    strokes = strokes,
                    activeStroke = null,
                    textItems = textItems,
                    imageItems = imageItems,
                    imageBitmapProvider = imageBitmapProvider,
                    canvasBackgroundColor = canvasBackgroundColor,
                    context = context,
                    editingTextId = editingTextId,
                    textPaletteColors = textPaletteColors,
                    importedFonts = importedFonts,
                    defaultTextFont = defaultTextFont,
                    defaultCustomFontId = defaultCustomFontId,
                    checkboxCheckedLineStyle = checkboxCheckedLineStyle,
                    pathCache = pathCache,
                    cullBounds = viewportWorldBounds,
                    worldWidth = worldW,
                    worldHeight = worldH,
                  )
                }
              }
            }
            finishedCacheKey.update(
              strokes = strokes,
              textItems = textItems,
              imageItems = imageItems,
              editingTextId = editingTextId,
              canvasBackgroundColor = canvasBackgroundColor,
              panOffset = panOffset,
              zoom = zoom,
              pdfFileId = currentPdfId,
              pdfBitmapRevision = currentRev,
              sizeWidth = size.width,
              sizeHeight = size.height,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = defaultTextFont,
              defaultCustomFontId = defaultCustomFontId,
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              pagedLayoutKey = pagedCacheTag,
            )
          }
          drawLayer(finishedContentLayer)
        } else {
          finishedCacheKey.invalidate()
        }
        val active = activeStroke
        if (active != null) {
          withTransform({
            translate(left = safePanX, top = safePanY)
            scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
          }) {
            if (activePdfDocument != null || isInfinite) {
              drawSingleStroke(
                drawScope = this,
                stroke = active,
                colorOverride = null,
                pathCache = null,
                activePathCache = activePathCache,
              )
            } else if (pagedLayout != null) {
              val pageGap = pagedLayout.pageGap(seamlessPages)
              val pageW = pagedLayout.pageWidth
              val pageH = pagedLayout.pageHeight
              val firstVisPage = pagedLayout.pageIndexAtVisualY(rawVisTop - 48f, seamlessPages)
              val lastVisPage = pagedLayout.pageIndexAtVisualY(rawVisBottom + 48f, seamlessPages)
              val span =
                pagedCanvasStrokeRenderPageSpan(
                  stroke = active,
                  layout = pagedLayout,
                  minPageIndex = firstVisPage,
                  maxPageIndex = lastVisPage,
                )
              if (span != null) {
                for (pageIdx in span) {
                  val visTopPage = pageIdx * (pageH + pageGap)
                  val gapShiftY = pageIdx * pageGap
                  clipRect(0f, visTopPage, pageW, visTopPage + pageH) {
                    withTransform({ translate(left = 0f, top = gapShiftY) }) {
                      drawSingleStroke(
                        drawScope = this,
                        stroke = active,
                        colorOverride = null,
                        pathCache = null,
                        activePathCache = activePathCache,
                      )
                    }
                  }
                }
              }
            }
          }
        } else {
          activePathCache.reset()
        }
      } else {
        finishedCacheKey.invalidate()
        withTransform({
          translate(left = safePanX, top = safePanY)
          scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
        }) {
          if (activePdfDocument != null) {
            drawInterleavedFreeCanvasContent(
              drawScope = this,
              strokes = strokes,
              activeStroke = activeStroke,
              textItems = textItems,
              imageItems = imageItems,
              imageBitmapProvider = imageBitmapProvider,
              canvasBackgroundColor = canvasBackgroundColor,
              context = context,
              editingTextId = editingTextId,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = defaultTextFont,
              defaultCustomFontId = defaultCustomFontId,
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              pathCache = pathCache,
              activePathCache = activePathCache,
              cullBounds = viewportWorldBounds,
              worldWidth = worldW,
              worldHeight = worldH,
              pdfDocument = activePdfDocument,
              pdfPageBitmapProvider = { pageIndex ->
                FreeCanvasPdfBitmapCache.getCachedBitmapForPage(
                  activePdfDocument.pdfFileId,
                  pageIndex,
                )
              },
            )
          } else if (isPaged && pagedLayout != null) {
            val pageGap = pagedLayout.pageGap(seamlessPages)
            val pageW = pagedLayout.pageWidth
            val pageH = pagedLayout.pageHeight
            val firstPage = pagedLayout.pageIndexAtVisualY(rawVisTop - 48f, seamlessPages)
            val lastPage = pagedLayout.pageIndexAtVisualY(rawVisBottom + 48f, seamlessPages)
            for (pageIdx in firstPage..lastPage) {
              val visTopPage = pageIdx * (pageH + pageGap)
              val docTopPage = pageIdx * pageH
              val gapShiftY = pageIdx * pageGap
              val pageDocBounds = Rect(0f, docTopPage, pageW, docTopPage + pageH)
              clipRect(0f, visTopPage, pageW, visTopPage + pageH) {
                withTransform({ translate(left = 0f, top = gapShiftY) }) {
                  drawInterleavedFreeCanvasContent(
                    drawScope = this,
                    strokes = strokes,
                    activeStroke = activeStroke,
                    textItems = textItems,
                    imageItems = imageItems,
                    imageBitmapProvider = imageBitmapProvider,
                    canvasBackgroundColor = canvasBackgroundColor,
                    context = context,
                    editingTextId = editingTextId,
                    textPaletteColors = textPaletteColors,
                    importedFonts = importedFonts,
                    defaultTextFont = defaultTextFont,
                    defaultCustomFontId = defaultCustomFontId,
                    checkboxCheckedLineStyle = checkboxCheckedLineStyle,
                    pathCache = pathCache,
                    activePathCache = activePathCache,
                    cullBounds = pageDocBounds,
                    worldWidth = pageW,
                    worldHeight = pagedLayout.canonicalTotalHeight,
                  )
                }
              }
            }
          } else {
            drawInterleavedFreeCanvasContent(
              drawScope = this,
              strokes = strokes,
              activeStroke = activeStroke,
              textItems = textItems,
              imageItems = imageItems,
              imageBitmapProvider = imageBitmapProvider,
              canvasBackgroundColor = canvasBackgroundColor,
              context = context,
              editingTextId = editingTextId,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              defaultTextFont = defaultTextFont,
              defaultCustomFontId = defaultCustomFontId,
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              pathCache = pathCache,
              activePathCache = activePathCache,
              cullBounds = viewportWorldBounds,
              worldWidth = worldW,
              worldHeight = worldH,
            )
          }
        }
      }
    }

    if (eraserCursorViewportPosition != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = (eraserCursorViewportDiameterPx / 2f).coerceAtLeast(3f)
        drawCircle(
          color = Color.White.copy(alpha = 0.28f),
          radius = radius,
          center = eraserCursorViewportPosition,
        )
        drawCircle(
          color = Color.Black.copy(alpha = 0.42f),
          radius = radius + 0.6.dp.toPx(),
          center = eraserCursorViewportPosition,
          style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.88f),
          radius = radius,
          center = eraserCursorViewportPosition,
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }
    }
  }
}

@Composable
private fun FreeCanvasBackgroundAndPdfLayer(
  canvasBackgroundColor: Color,
  pageDecoration: FreeCanvasPageDecoration,
  pageDecorationType: FreeCanvasPageDecorationType,
  panOffset: Offset,
  zoom: Float,
  activePdfDocument: FreeCanvasPdfDocument?,
  pagedLayout: FreeCanvasPagedLayout?,
  seamlessPages: Boolean,
  lastAutoAddedPageIndex: Int?,
  lastAutoAddedPageToken: Long,
  lastTrimFadeLeading: Boolean,
  lastTrimFadeTrailing: Boolean,
  lastTrimFadeToken: Long,
  minZoom: Float,
  pdfBitmapRevision: Long,
  onPdfBitmapReady: () -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  val autoAddedAlpha = remember { Animatable(1f) }
  LaunchedEffect(lastAutoAddedPageToken) {
    if (lastAutoAddedPageToken > 0L && lastAutoAddedPageIndex != null) {
      autoAddedAlpha.snapTo(0f)
      autoAddedAlpha.animateTo(1f, animationSpec = tween(durationMillis = 320))
    }
  }
  val trimFadeAlpha = remember { Animatable(1f) }
  LaunchedEffect(lastTrimFadeToken) {
    if (lastTrimFadeToken > 0L && (lastTrimFadeLeading || lastTrimFadeTrailing)) {
      trimFadeAlpha.snapTo(0f)
      trimFadeAlpha.animateTo(1f, animationSpec = tween(durationMillis = 340))
    }
  }
  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  val surroundColor = freeCanvasSurroundColor(canvasBackgroundColor)
  val placeholderPageColor = if (isLightBg) Color(0xFFF3F4F6) else Color(0xFF23262D)
  val sheetBorderColor =
    if (activePdfDocument != null) {
      if (isLightBg) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.22f)
    } else {
      if (isLightBg) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.18f)
    }
  val patternColor = freeCanvasPageDecorationColor(canvasBackgroundColor)

  val safeZoom = if (zoom.isFinite()) zoom.coerceAtLeast(minZoom) else 1f
  val safePanX = if (panOffset.x.isFinite()) panOffset.x else 0f
  val safePanY = if (panOffset.y.isFinite()) panOffset.y else 0f

  val visiblePages =
    remember(activePdfDocument, safeZoom, safePanX, safePanY, viewportSize) {
      if (activePdfDocument == null || viewportSize.width <= 0 || viewportSize.height <= 0) {
        emptyList()
      } else {
        val visLeft = (-safePanX) / safeZoom
        val visRight = (viewportSize.width.toFloat() - safePanX) / safeZoom
        val visTop = (-safePanY) / safeZoom
        val visBottom = (viewportSize.height.toFloat() - safePanY) / safeZoom
        activePdfDocument.visiblePagesInWorldYRange(
          minWorldY = visTop - 48f,
          maxWorldY = visBottom + 48f,
          minWorldX = visLeft - 48f,
          maxWorldX = visRight + 48f,
        )
      }
    }

  val visWorldTop = (-safePanY) / safeZoom
  val visWorldBottom =
    if (viewportSize.height > 0) (viewportSize.height.toFloat() - safePanY) / safeZoom
    else visWorldTop + 1920f

  LaunchedEffect(activePdfDocument?.pdfFileId, visiblePages, safeZoom, safePanY, viewportSize) {
    val pdfDoc = activePdfDocument ?: return@LaunchedEffect
    if (viewportSize.width > 0 && viewportSize.height > 0) {
      val drawVisTop = visWorldTop - 48f
      val drawVisBot = visWorldBottom + 48f
      val tileRanges = HashMap<Int, IntRange>()
      val visibleSourceIndices = HashSet<Int>()
      visiblePages.forEach { page ->
        if (page.isBlankAppended || page.sourcePdfPageIndex < 0) return@forEach
        visibleSourceIndices.add(page.sourcePdfPageIndex)
        val desiredW = page.width * safeZoom
        val (_, fullH) =
          FreeCanvasPdfBitmapCache.computeFullTargetSize(
            desiredWidthPx = desiredW,
            pageWidth = page.width,
            pageHeight = page.height,
          )
        if (FreeCanvasPdfBitmapCache.shouldUseTiledRendering(page.width, page.height, fullH)) {
          tileRanges[page.sourcePdfPageIndex] =
            FreeCanvasPdfBitmapCache.visibleTileRange(
              page = page,
              fullHeightPx = fullH,
              visTopWorld = maxOf(page.top, drawVisTop),
              visBotWorld = minOf(page.bottom, drawVisBot),
              padTiles = 1,
            )
        }
      }
      FreeCanvasPdfBitmapCache.updateVisiblePages(
        pdfFileId = pdfDoc.pdfFileId,
        visibleIndices = visibleSourceIndices,
        visibleTileRanges = tileRanges,
      )
    }
  }

  val loadingPages =
    remember(activePdfDocument?.pdfFileId, visiblePages, pdfBitmapRevision, safeZoom, safePanY, viewportSize) {
      val pdfDoc = activePdfDocument ?: return@remember emptyList()
      visiblePages.filter { page ->
        !page.isBlankAppended &&
          page.sourcePdfPageIndex >= 0 &&
          !FreeCanvasPdfBitmapCache.hasCachedRenderForVisibleSlice(
            pdfFileId = pdfDoc.pdfFileId,
            page = page,
            desiredWidthPx = page.width * safeZoom,
            visTopWorld = visWorldTop,
            visBotWorld = visWorldBottom,
          ) && !FreeCanvasPdfBitmapCache.hasFailedPage(pdfDoc.pdfFileId, page.sourcePdfPageIndex)
      }
    }

  Box(
    modifier =
      Modifier.fillMaxSize().onSizeChanged { measured ->
        if (viewportSize != measured) {
          viewportSize = measured
        }
      }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(color = surroundColor)
      if (activePdfDocument != null) {
        @Suppress("UNUSED_VARIABLE")
        val revSnapshot = pdfBitmapRevision
        val drawVisTop = ((-safePanY) / safeZoom) - 48f
        val drawVisBottom = ((size.height - safePanY) / safeZoom) + 48f
        withTransform({
          translate(left = safePanX, top = safePanY)
          scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
        }) {
          val borderStroke = (1.5.dp.toPx() / safeZoom).coerceAtLeast(0.5f)
          val patternStrokeW = (1.dp.toPx() / safeZoom).coerceAtMost(2.5f)
          visiblePages.forEach { page ->
            if (page.isBlankAppended || page.sourcePdfPageIndex < 0) {
              drawRect(
                color = canvasBackgroundColor,
                topLeft = Offset(page.left, page.top),
                size = Size(page.width, page.height),
              )
              if (pageDecoration != FreeCanvasPageDecoration.BLANK) {
                clipRect(page.left, page.top, page.right, page.bottom) {
                  withTransform({ translate(left = page.left, top = page.top) }) {
                    drawWorldRegionPageDecoration(
                      decoration = pageDecoration,
                      lineColor = patternColor,
                      visLeft = 0f,
                      visTop = 0f,
                      visRight = page.width,
                      visBottom = page.height,
                      patternStrokeWidth = patternStrokeW,
                      clampToFreeCanvasSheet = false,
                      decorationType = pageDecorationType,
                    )
                  }
                }
              }
              drawRect(
                color = sheetBorderColor,
                topLeft = Offset(page.left, page.top),
                size = Size(page.width, page.height),
                style = Stroke(width = borderStroke),
              )
              return@forEach
            }
            val desiredW = page.width * safeZoom
            val (fullW, fullH) =
              FreeCanvasPdfBitmapCache.computeFullTargetSize(
                desiredWidthPx = desiredW,
                pageWidth = page.width,
                pageHeight = page.height,
              )
            if (!FreeCanvasPdfBitmapCache.shouldUseTiledRendering(page.width, page.height, fullH)) {
              val pageBmp =
                FreeCanvasPdfBitmapCache.getOrRequestPageBitmap(
                  context = context,
                  pdfFileId = activePdfDocument.pdfFileId,
                  page = page,
                  desiredWidthPx = desiredW,
                  onBitmapReady = onPdfBitmapReady,
                )
              if (pageBmp != null && !pageBmp.isRecycled) {
                drawRect(
                  color = Color.White,
                  topLeft = Offset(page.left, page.top),
                  size = Size(page.width, page.height),
                )
                drawImage(
                  image = pageBmp.asImageBitmap(),
                  dstOffset = IntOffset(page.left.roundToInt(), page.top.roundToInt()),
                  dstSize =
                    IntSize(
                      page.width.roundToInt().coerceAtLeast(1),
                      page.height.roundToInt().coerceAtLeast(1),
                    ),
                )
              } else {
                drawRect(
                  color = placeholderPageColor,
                  topLeft = Offset(page.left, page.top),
                  size = Size(page.width, page.height),
                )
              }
            } else {
              val tileRange =
                FreeCanvasPdfBitmapCache.visibleTileRange(
                  page = page,
                  fullHeightPx = fullH,
                  visTopWorld = maxOf(page.top, drawVisTop),
                  visBotWorld = minOf(page.bottom, drawVisBottom),
                  padTiles = 1,
                )
              drawRect(
                color = Color.White,
                topLeft = Offset(page.left, page.top),
                size = Size(page.width, page.height),
              )
              val pageLeftInt = page.left.roundToInt()
              val pageWidthInt = page.width.roundToInt().coerceAtLeast(1)
              for (tileIdx in tileRange) {
                val tileTopPx = tileIdx * FreeCanvasPdfBitmapCache.TILE_HEIGHT_PX
                val tileH =
                  minOf(FreeCanvasPdfBitmapCache.TILE_HEIGHT_PX, fullH - tileTopPx).coerceAtLeast(1)
                val fracTop = tileTopPx.toFloat() / fullH.toFloat()
                val fracBot = (tileTopPx + tileH).toFloat() / fullH.toFloat()
                val tileWorldTop = page.top + fracTop * page.height
                val tileWorldBot = page.top + fracBot * page.height
                val dstTopInt = tileWorldTop.roundToInt()
                val dstBotInt = tileWorldBot.roundToInt().coerceAtLeast(dstTopInt + 1)
                val tileBmp =
                  FreeCanvasPdfBitmapCache.getOrRequestPageTileBitmap(
                    context = context,
                    pdfFileId = activePdfDocument.pdfFileId,
                    page = page,
                    fullWidthPx = fullW,
                    fullHeightPx = fullH,
                    tileIndex = tileIdx,
                    tileTopPx = tileTopPx,
                    tileHeightPx = tileH,
                    onBitmapReady = onPdfBitmapReady,
                  )
                if (tileBmp != null && !tileBmp.isRecycled) {
                  drawImage(
                    image = tileBmp.asImageBitmap(),
                    dstOffset = IntOffset(pageLeftInt, dstTopInt),
                    dstSize = IntSize(pageWidthInt, (dstBotInt - dstTopInt).coerceAtLeast(1)),
                  )
                } else {
                  val fallbackSlices =
                    FreeCanvasPdfBitmapCache.findFallbackTileSlices(
                      pdfFileId = activePdfDocument.pdfFileId,
                      page = page,
                      excludeFullWidthPx = fullW,
                      fracTop = fracTop,
                      fracBot = fracBot,
                    )
                  if (fallbackSlices.isNotEmpty()) {
                    fallbackSlices.forEach { piece ->
                      val pieceTopInt = piece.worldTop.roundToInt()
                      val pieceBotInt = piece.worldBottom.roundToInt().coerceAtLeast(pieceTopInt + 1)
                      drawImage(
                        image = piece.bitmap.asImageBitmap(),
                        srcOffset = IntOffset(piece.srcOffsetX, piece.srcOffsetY),
                        srcSize = IntSize(piece.srcWidth, piece.srcHeight),
                        dstOffset = IntOffset(pageLeftInt, pieceTopInt),
                        dstSize = IntSize(pageWidthInt, (pieceBotInt - pieceTopInt).coerceAtLeast(1)),
                      )
                    }
                  } else {
                    drawRect(
                      color = placeholderPageColor,
                      topLeft = Offset(page.left, tileWorldTop),
                      size = Size(page.width, (tileWorldBot - tileWorldTop).coerceAtLeast(1f)),
                    )
                  }
                }
              }
            }
            drawRect(
              color = sheetBorderColor,
              topLeft = Offset(page.left, page.top),
              size = Size(page.width, page.height),
              style = Stroke(width = borderStroke),
            )
          }
        }
      } else if (pagedLayout != null) {
        val pageGap = pagedLayout.pageGap(seamlessPages)
        val pageW = pagedLayout.pageWidth
        val pageH = pagedLayout.pageHeight
        val rawVisTop = (-safePanY) / safeZoom
        val rawVisBottom = (size.height - safePanY) / safeZoom
        val firstPage = pagedLayout.pageIndexAtVisualY(rawVisTop - 48f, seamlessPages)
        val lastPage = pagedLayout.pageIndexAtVisualY(rawVisBottom + 48f, seamlessPages)
        val borderStroke = (1.5.dp.toPx() / safeZoom).coerceAtLeast(0.5f)
        val shadowOffsetPx = (6.dp.toPx() / safeZoom).coerceAtLeast(2f)
        val shadowColor =
          if (isLightBg) Color.Black.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.36f)
        val patternStrokeW = (1.dp.toPx() / safeZoom).coerceAtMost(2.5f)
        val animatedPageAlpha = autoAddedAlpha.value.coerceIn(0f, 1f)
        val animatedTrimAlpha = trimFadeAlpha.value.coerceIn(0f, 1f)
        val lastDocPageIdx = pagedLayout.safePageCount - 1
        withTransform({
          translate(left = safePanX, top = safePanY)
          scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
        }) {
          for (pageIdx in firstPage..lastPage) {
            val top = pageIdx * (pageH + pageGap)
            val autoAlpha =
              if (pageIdx == lastAutoAddedPageIndex) animatedPageAlpha else 1f
            val trimAlpha =
              if (
                (lastTrimFadeLeading && pageIdx == 0) ||
                  (lastTrimFadeTrailing && pageIdx == lastDocPageIdx)
              ) {
                animatedTrimAlpha
              } else {
                1f
              }
            val pageAlpha = minOf(autoAlpha, trimAlpha)
            if (!seamlessPages) {
              drawRect(
                color = shadowColor.copy(alpha = shadowColor.alpha * pageAlpha),
                topLeft = Offset(0f, top + shadowOffsetPx),
                size = Size(pageW, pageH),
              )
            }
            drawRect(
              color = canvasBackgroundColor.copy(alpha = canvasBackgroundColor.alpha * pageAlpha),
              topLeft = Offset(0f, top),
              size = Size(pageW, pageH),
            )
            if (pageDecoration != FreeCanvasPageDecoration.BLANK) {
              clipRect(0f, top, pageW, top + pageH) {
                withTransform({ translate(left = 0f, top = top) }) {
                  drawWorldRegionPageDecoration(
                    decoration = pageDecoration,
                    lineColor = patternColor.copy(alpha = patternColor.alpha * pageAlpha),
                    visLeft = 0f,
                    visTop = 0f,
                    visRight = pageW,
                    visBottom = pageH,
                    patternStrokeWidth = patternStrokeW,
                    clampToFreeCanvasSheet = false,
                    decorationType = pageDecorationType,
                  )
                }
              }
            }
            val effectiveBorderColor =
              sheetBorderColor.copy(alpha = sheetBorderColor.alpha * pageAlpha)
            if (!seamlessPages) {
              drawRect(
                color = effectiveBorderColor,
                topLeft = Offset(0f, top),
                size = Size(pageW, pageH),
                style = Stroke(width = borderStroke),
              )
            } else {
              // Seamless mode: draw outer sides and only top of page 0 / bottom of last page
              drawLine(effectiveBorderColor, Offset(0f, top), Offset(0f, top + pageH), strokeWidth = borderStroke)
              drawLine(effectiveBorderColor, Offset(pageW, top), Offset(pageW, top + pageH), strokeWidth = borderStroke)
              if (pageIdx == 0) {
                drawLine(effectiveBorderColor, Offset(0f, top), Offset(pageW, top), strokeWidth = borderStroke)
              }
              if (pageIdx == pagedLayout.safePageCount - 1) {
                drawLine(effectiveBorderColor, Offset(0f, top + pageH), Offset(pageW, top + pageH), strokeWidth = borderStroke)
              }
            }
          }
        }
      } else {
        // Infinite Canvas: full-viewport background + unbounded decoration, no border or clip
        drawRect(color = canvasBackgroundColor)
        if (pageDecoration != FreeCanvasPageDecoration.BLANK) {
          val rawVisLeft = (-safePanX) / safeZoom
          val rawVisRight = (size.width - safePanX) / safeZoom
          val rawVisTop = (-safePanY) / safeZoom
          val rawVisBottom = (size.height - safePanY) / safeZoom
          withTransform({
            translate(left = safePanX, top = safePanY)
            scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
          }) {
            drawWorldRegionPageDecoration(
              decoration = pageDecoration,
              lineColor = patternColor,
              visLeft = rawVisLeft,
              visTop = rawVisTop,
              visRight = rawVisRight,
              visBottom = rawVisBottom,
              patternStrokeWidth = (1.dp.toPx() / safeZoom).coerceAtMost(2.5f),
              clampToFreeCanvasSheet = false,
              decorationType = pageDecorationType,
            )
          }
        }
      }
    }

    if (activePdfDocument != null && loadingPages.isNotEmpty() && viewportSize.width > 0) {
      val indicatorDp = 28.dp
      val indicatorHalfPx = with(density) { (indicatorDp * 0.5f).toPx() }
      loadingPages.forEach { page ->
        val screenW = page.width * safeZoom
        val screenH = page.height * safeZoom
        if (screenW >= indicatorHalfPx * 2f && screenH >= indicatorHalfPx * 2f) {
          key(page.pageIndex) {
            val centerX = (page.left + page.width * 0.5f) * safeZoom + safePanX
            val sliceTop = maxOf(page.top, visWorldTop)
            val sliceBot = minOf(page.bottom, visWorldBottom)
            val sliceCenterWorldY =
              if (sliceBot > sliceTop) (sliceTop + sliceBot) * 0.5f
              else page.top + page.height * 0.5f
            val centerY = sliceCenterWorldY * safeZoom + safePanY
            CircularProgressIndicator(
              modifier =
                Modifier
                  .offset {
                    IntOffset(
                      x = (centerX - indicatorHalfPx).roundToInt(),
                      y = (centerY - indicatorHalfPx).roundToInt(),
                    )
                  }
                  .size(indicatorDp)
                  .testTag("free_canvas_pdf_page_loading_${page.pageIndex}"),
              strokeWidth = 2.8.dp,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
            )
          }
        }
      }
    }
  }
}

internal fun freeCanvasSurroundColor(canvasBackgroundColor: Color): Color {
  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  return if (isLightBg) Color(0xFFE6E8EC) else Color(0xFF0A0C10)
}

internal fun freeCanvasPageDecorationColor(canvasBackgroundColor: Color): Color {
  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  return when {
    isLightBg -> Color(0xFF64748B).copy(alpha = 0.21f)
    canvasBackgroundColor.luminance() < 0.1f -> Color(0xFF9CA3AF).copy(alpha = 0.22f)
    else -> Color(0xFFE2E8F0).copy(alpha = 0.24f)
  }
}

internal fun freeCanvasPageDecorationSpacing(decoration: FreeCanvasPageDecoration): Float =
  when (decoration) {
    FreeCanvasPageDecoration.BLANK -> 0f
    FreeCanvasPageDecoration.CLOSE_LINES -> 48f
    FreeCanvasPageDecoration.NORMAL_LINES -> 84f
    FreeCanvasPageDecoration.FAR_LINES -> 132f
    FreeCanvasPageDecoration.SMALL_GRID -> 52f
    FreeCanvasPageDecoration.BIG_GRID -> 116f
    FreeCanvasPageDecoration.DOTTED -> 108f
    FreeCanvasPageDecoration.DENSELY_DOTTED -> 52f
    FreeCanvasPageDecoration.LARGE_DOTTED -> 108f
    FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED -> 52f
  }

internal fun freeCanvasDotDiameter(
  decoration: FreeCanvasPageDecoration,
  patternStrokeWidth: Float,
): Float =
  when (decoration) {
    FreeCanvasPageDecoration.LARGE_DOTTED,
    FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED ->
      (patternStrokeWidth * 4.4f).coerceAtLeast(4.5f)
    else -> (patternStrokeWidth * 2.15f).coerceAtLeast(2.2f)
  }

internal data class DecorationStrokeStyle(
  val pathEffect: PathEffect?,
  val cap: StrokeCap,
  val periodPx: Float,
)

internal fun decorationStrokeStyle(
  decorationType: FreeCanvasPageDecorationType,
  strokeWidthPx: Float,
  spacingPx: Float = 0f,
): DecorationStrokeStyle {
  val safeW = strokeWidthPx.coerceAtLeast(0.8f)
  return when (decorationType) {
    FreeCanvasPageDecorationType.SOLID ->
      DecorationStrokeStyle(pathEffect = null, cap = StrokeCap.Butt, periodPx = 0f)
    FreeCanvasPageDecorationType.DASHED -> {
      val on = safeW * 5.2f
      val off = safeW * 3.8f
      val rawPeriod = on + off
      val period =
        if (spacingPx > rawPeriod) spacingPx / kotlin.math.round(spacingPx / rawPeriod).coerceAtLeast(1f)
        else rawPeriod
      val ratio = (on / rawPeriod)
      val adjOn = period * ratio
      val adjOff = (period - adjOn).coerceAtLeast(0.5f)
      DecorationStrokeStyle(
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(adjOn, adjOff), 0f),
        cap = StrokeCap.Round,
        periodPx = adjOn + adjOff,
      )
    }
    FreeCanvasPageDecorationType.DOTTED -> {
      val dot = (safeW * 0.14f).coerceAtLeast(0.1f)
      val rawGap = safeW * 3.4f
      val rawPeriod = dot + rawGap
      val period =
        if (spacingPx > rawPeriod) spacingPx / kotlin.math.round(spacingPx / rawPeriod).coerceAtLeast(1f)
        else rawPeriod
      val adjGap = (period - dot).coerceAtLeast(0.8f)
      DecorationStrokeStyle(
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dot, adjGap), 0f),
        cap = StrokeCap.Round,
        periodPx = dot + adjGap,
      )
    }
  }
}

internal fun DrawScope.drawWorldRegionPageDecoration(
  decoration: FreeCanvasPageDecoration,
  lineColor: Color,
  visLeft: Float,
  visTop: Float,
  visRight: Float,
  visBottom: Float,
  patternStrokeWidth: Float,
  clampToFreeCanvasSheet: Boolean = true,
  decorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
) {
  val spacing = freeCanvasPageDecorationSpacing(decoration)
  if (spacing <= 0f || visRight <= visLeft || visBottom <= visTop) return
  if (decoration.isDotGrid) {
    val firstXIdx =
      ceil(visLeft / spacing).toInt().let { idx -> if (clampToFreeCanvasSheet) idx.coerceAtLeast(1) else idx }
    val lastXIdx = floor(visRight / spacing).toInt()
    val firstYIdx =
      ceil(visTop / spacing).toInt().let { idx -> if (clampToFreeCanvasSheet) idx.coerceAtLeast(1) else idx }
    val lastYIdx = floor(visBottom / spacing).toInt()
    val dotDiameter = freeCanvasDotDiameter(decoration, patternStrokeWidth)
    val batchSize = 4096
    val points = ArrayList<Offset>(batchSize)
    for (iy in firstYIdx..lastYIdx) {
      val y = iy * spacing
      if (clampToFreeCanvasSheet && y >= FREE_CANVAS_WORLD_HEIGHT) break
      for (ix in firstXIdx..lastXIdx) {
        val x = ix * spacing
        if (clampToFreeCanvasSheet && x >= FREE_CANVAS_WORLD_WIDTH) break
        points.add(Offset(x, y))
        if (points.size >= batchSize) {
          drawPoints(
            points = points,
            pointMode = PointMode.Points,
            color = lineColor,
            strokeWidth = dotDiameter,
            cap = StrokeCap.Round,
          )
          points.clear()
        }
      }
    }
    if (points.isNotEmpty()) {
      drawPoints(
        points = points,
        pointMode = PointMode.Points,
        color = lineColor,
        strokeWidth = dotDiameter,
        cap = StrokeCap.Round,
      )
    }
    return
  }
  val isGrid =
    decoration == FreeCanvasPageDecoration.SMALL_GRID ||
      decoration == FreeCanvasPageDecoration.BIG_GRID
  val style = decorationStrokeStyle(decorationType, patternStrokeWidth, spacing)
  val lineStartX =
    if (style.periodPx > 0f) {
      floor(visLeft / style.periodPx).let { k ->
        (if (clampToFreeCanvasSheet) k.coerceAtLeast(0f) else k) * style.periodPx
      }
    } else {
      visLeft
    }
  val lineStartY =
    if (style.periodPx > 0f) {
      floor(visTop / style.periodPx).let { k ->
        (if (clampToFreeCanvasSheet) k.coerceAtLeast(0f) else k) * style.periodPx
      }
    } else {
      visTop
    }

  val firstYIdx =
    ceil(visTop / spacing).toInt().let { idx -> if (clampToFreeCanvasSheet) idx.coerceAtLeast(1) else idx }
  val lastYIdx = floor(visBottom / spacing).toInt()
  for (iy in firstYIdx..lastYIdx) {
    val y = iy * spacing
    if (clampToFreeCanvasSheet && y >= FREE_CANVAS_WORLD_HEIGHT) break
    drawLine(
      color = lineColor,
      start = Offset(lineStartX, y),
      end = Offset(visRight, y),
      strokeWidth = patternStrokeWidth,
      cap = style.cap,
      pathEffect = style.pathEffect,
    )
  }

  if (isGrid) {
    val firstXIdx =
      ceil(visLeft / spacing).toInt().let { idx -> if (clampToFreeCanvasSheet) idx.coerceAtLeast(1) else idx }
    val lastXIdx = floor(visRight / spacing).toInt()
    for (ix in firstXIdx..lastXIdx) {
      val x = ix * spacing
      if (clampToFreeCanvasSheet && x >= FREE_CANVAS_WORLD_WIDTH) break
      drawLine(
        color = lineColor,
        start = Offset(x, lineStartY),
        end = Offset(x, visBottom),
        strokeWidth = patternStrokeWidth,
        cap = style.cap,
        pathEffect = style.pathEffect,
      )
    }
  }
}

internal fun DrawScope.drawFreeCanvasPageDecoration(
  decoration: FreeCanvasPageDecoration,
  lineColor: Color,
  panOffset: Offset,
  zoom: Float,
  viewportWidth: Float,
  viewportHeight: Float,
  patternStrokeWidth: Float,
  decorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
) {
  if (decoration == FreeCanvasPageDecoration.BLANK) return
  val visLeft = ((-panOffset.x) / zoom).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
  val visRight = ((viewportWidth - panOffset.x) / zoom).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
  val visTop = ((-panOffset.y) / zoom).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)
  val visBottom = ((viewportHeight - panOffset.y) / zoom).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)
  drawWorldRegionPageDecoration(
    decoration = decoration,
    lineColor = lineColor,
    visLeft = visLeft,
    visTop = visTop,
    visRight = visRight,
    visBottom = visBottom,
    patternStrokeWidth = patternStrokeWidth,
    clampToFreeCanvasSheet = true,
    decorationType = decorationType,
  )
}

internal data class FreeCanvasScrollbarThumb(
  val startFraction: Float,
  val sizeFraction: Float,
)

internal fun computeFreeCanvasScrollbarThumb(
  panComponent: Float,
  viewportLength: Float,
  worldLength: Float,
  zoom: Float,
  isPdf: Boolean = false,
  isHorizontal: Boolean = false,
): FreeCanvasScrollbarThumb? {
  if (viewportLength <= 1f || zoom <= 0f) return null
  val scaledLen = worldLength * zoom
  if (isPdf && isHorizontal && scaledLen <= viewportLength) {
    return null
  }
  val margin =
    when {
      isPdf && isHorizontal -> (viewportLength * 0.04f).coerceAtMost(24f)
      isPdf -> (viewportLength * 0.14f).coerceAtMost(140f)
      else -> (viewportLength * 0.25f).coerceAtMost(220f)
    }
  val minPan = viewportLength - scaledLen - margin
  val maxPan = margin
  val spanStart = minOf(minPan, maxPan)
  val spanEnd = maxOf(minPan, maxPan)
  val panRange = spanEnd - spanStart
  if (panRange <= 1f) return null
  val totalExtent = panRange + viewportLength
  val thumbFraction = (viewportLength / totalExtent).coerceIn(0.08f, 0.92f)
  val scrollProgress = ((spanEnd - panComponent) / panRange).coerceIn(0f, 1f)
  val startFraction = scrollProgress * (1f - thumbFraction)
  return FreeCanvasScrollbarThumb(
    startFraction = startFraction,
    sizeFraction = thumbFraction,
  )
}

@Composable
internal fun FreeCanvasScrollbars(
  panOffset: Offset,
  zoom: Float,
  viewportSize: IntSize,
  viewportCentered: Boolean,
  panZoomRevision: Long,
  topBarBottomPx: Int,
  canvasBackgroundColor: Color,
  worldWidth: Float = FREE_CANVAS_WORLD_WIDTH,
  worldHeight: Float = FREE_CANVAS_WORLD_HEIGHT,
  hideVerticalScrollbar: Boolean = false,
  topBarLeftPx: Int = 0,
  modifier: Modifier = Modifier,
) {
  val thumbAlpha = remember { Animatable(0f) }
  var baselineRevision by remember { mutableLongStateOf(-1L) }

  LaunchedEffect(viewportCentered, panZoomRevision) {
    if (!viewportCentered) {
      baselineRevision = -1L
      thumbAlpha.snapTo(0f)
      return@LaunchedEffect
    }
    if (baselineRevision < 0L) {
      baselineRevision = panZoomRevision
      return@LaunchedEffect
    }
    if (panZoomRevision > baselineRevision) {
      thumbAlpha.snapTo(1f)
      delay(1000L)
      thumbAlpha.animateTo(0f, animationSpec = tween(durationMillis = 450))
    }
  }

  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  val thumbBaseColor = if (isLightBg) Color(0xFF1F2937) else Color(0xFFE5E7EB)

  Canvas(
    modifier =
      modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .testTag("free_canvas_scrollbars")
  ) {
    val alpha = thumbAlpha.value.coerceIn(0f, 1f)
    if (alpha <= 0.01f || viewportSize.width <= 0 || viewportSize.height <= 0) return@Canvas

    val thicknessPx = 4.dp.toPx()
    val corner = CornerRadius(thicknessPx * 0.5f, thicknessPx * 0.5f)
    val edgeInsetPx = 6.dp.toPx()
    val endReservePx = 18.dp.toPx()
    val safeTopPx = (topBarBottomPx.toFloat() + edgeInsetPx).coerceIn(edgeInsetPx, size.height)
    val safeLeftPx = (topBarLeftPx.toFloat() + edgeInsetPx).coerceIn(edgeInsetPx, size.width)
    val trackHeight = (size.height - safeTopPx - endReservePx).coerceAtLeast(0f)
    val trackWidth = (size.width - safeLeftPx - endReservePx).coerceAtLeast(0f)

    val thumbColor = thumbBaseColor.copy(alpha = 0.42f * alpha)
    val trackColor = thumbBaseColor.copy(alpha = 0.08f * alpha)

    if (trackWidth > thicknessPx * 4f) {
      val hThumb =
        computeFreeCanvasScrollbarThumb(
          panComponent = panOffset.x,
          viewportLength = viewportSize.width.toFloat(),
          worldLength = worldWidth,
          zoom = zoom,
          isPdf = hideVerticalScrollbar,
          isHorizontal = true,
        )
      if (hThumb != null) {
        val barY = size.height - edgeInsetPx - thicknessPx
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(safeLeftPx, barY),
          size = Size(trackWidth, thicknessPx),
          cornerRadius = corner,
        )
        drawRoundRect(
          color = thumbColor,
          topLeft = Offset(safeLeftPx + hThumb.startFraction * trackWidth, barY),
          size = Size(hThumb.sizeFraction * trackWidth, thicknessPx),
          cornerRadius = corner,
        )
      }
    }

    if (!hideVerticalScrollbar && trackHeight > thicknessPx * 4f) {
      val vThumb =
        computeFreeCanvasScrollbarThumb(
          panComponent = panOffset.y,
          viewportLength = viewportSize.height.toFloat(),
          worldLength = worldHeight,
          zoom = zoom,
          isPdf = false,
          isHorizontal = false,
        )
      if (vThumb != null) {
        val barX = safeLeftPx
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(barX, safeTopPx),
          size = Size(thicknessPx, trackHeight),
          cornerRadius = corner,
        )
        drawRoundRect(
          color = thumbColor,
          topLeft = Offset(barX, safeTopPx + vThumb.startFraction * trackHeight),
          size = Size(thicknessPx, vThumb.sizeFraction * trackHeight),
          cornerRadius = corner,
        )
      }
    }
  }
}

private class FreeCanvasFinishedContentCacheKey {
  private var valid: Boolean = false
  private var strokes: List<DrawingStroke> = emptyList()
  private var textItems: List<FreeCanvasTextItem> = emptyList()
  private var imageItems: List<FreeCanvasImageItem> = emptyList()
  private var editingTextId: Long? = null
  private var canvasBackgroundColor: Color = Color.Unspecified
  private var panOffset: Offset = Offset.Unspecified
  private var zoom: Float = Float.NaN
  private var pdfFileId: String? = null
  private var pdfBitmapRevision: Long = -1L
  private var sizeWidth: Float = -1f
  private var sizeHeight: Float = -1f
  private var textPaletteColors: List<Color?> = emptyList()
  private var importedFonts: List<ImportedFontFamily> = emptyList()
  private var defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT
  private var defaultCustomFontId: String? = null
  private var checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY
  private var pagedLayoutKey: String? = null

  fun matches(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
    imageItems: List<FreeCanvasImageItem>,
    editingTextId: Long?,
    canvasBackgroundColor: Color,
    panOffset: Offset,
    zoom: Float,
    pdfFileId: String?,
    pdfBitmapRevision: Long,
    sizeWidth: Float,
    sizeHeight: Float,
    textPaletteColors: List<Color?>,
    importedFonts: List<ImportedFontFamily>,
    defaultTextFont: FreeCanvasFontOption,
    defaultCustomFontId: String?,
    checkboxCheckedLineStyle: CheckboxCheckedLineStyle,
    pagedLayoutKey: String? = null,
  ): Boolean {
    return valid &&
      this.strokes === strokes &&
      this.textItems === textItems &&
      this.imageItems === imageItems &&
      this.editingTextId == editingTextId &&
      this.canvasBackgroundColor == canvasBackgroundColor &&
      this.panOffset == panOffset &&
      this.zoom == zoom &&
      this.pdfFileId == pdfFileId &&
      this.pdfBitmapRevision == pdfBitmapRevision &&
      this.sizeWidth == sizeWidth &&
      this.sizeHeight == sizeHeight &&
      this.textPaletteColors === textPaletteColors &&
      this.importedFonts === importedFonts &&
      this.defaultTextFont == defaultTextFont &&
      this.defaultCustomFontId == defaultCustomFontId &&
      this.checkboxCheckedLineStyle == checkboxCheckedLineStyle &&
      this.pagedLayoutKey == pagedLayoutKey
  }

  fun update(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
    imageItems: List<FreeCanvasImageItem>,
    editingTextId: Long?,
    canvasBackgroundColor: Color,
    panOffset: Offset,
    zoom: Float,
    pdfFileId: String?,
    pdfBitmapRevision: Long,
    sizeWidth: Float,
    sizeHeight: Float,
    textPaletteColors: List<Color?>,
    importedFonts: List<ImportedFontFamily>,
    defaultTextFont: FreeCanvasFontOption,
    defaultCustomFontId: String?,
    checkboxCheckedLineStyle: CheckboxCheckedLineStyle,
    pagedLayoutKey: String? = null,
  ) {
    this.valid = true
    this.strokes = strokes
    this.textItems = textItems
    this.imageItems = imageItems
    this.editingTextId = editingTextId
    this.canvasBackgroundColor = canvasBackgroundColor
    this.panOffset = panOffset
    this.zoom = zoom
    this.pdfFileId = pdfFileId
    this.pdfBitmapRevision = pdfBitmapRevision
    this.sizeWidth = sizeWidth
    this.sizeHeight = sizeHeight
    this.textPaletteColors = textPaletteColors
    this.importedFonts = importedFonts
    this.defaultTextFont = defaultTextFont
    this.defaultCustomFontId = defaultCustomFontId
    this.checkboxCheckedLineStyle = checkboxCheckedLineStyle
    this.pagedLayoutKey = pagedLayoutKey
  }

  fun invalidate() {
    valid = false
  }
}

private class FinishedStrokesRenderCache {
  private var bitmap: ImageBitmap? = null
  private var bitmapWidth: Int = 0
  private var bitmapHeight: Int = 0
  private var bakedStrokes: List<DrawingStroke> = emptyList()
  private val canvasDrawScope = CanvasDrawScope()
  private val pathCache = IdentityHashMap<DrawingStroke, Path>()

  fun resetOnClear() {
    if (bakedStrokes.isNotEmpty()) {
      bakedStrokes = emptyList()
      pathCache.clear()
      val existing = bitmap
      if (existing != null && bitmapWidth > 0 && bitmapHeight > 0) {
        val uiCanvas = androidx.compose.ui.graphics.Canvas(existing)
        canvasDrawScope.draw(
          density = androidx.compose.ui.unit.Density(1f),
          layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
          canvas = uiCanvas,
          size = Size(bitmapWidth.toFloat(), bitmapHeight.toFloat()),
        ) {
          drawRect(color = Color.Transparent, size = size, blendMode = BlendMode.Clear)
        }
      }
    }
  }

  fun drawCachedStrokes(drawScope: DrawScope, strokes: List<DrawingStroke>) {
    val w = drawScope.size.width.toInt()
    val h = drawScope.size.height.toInt()
    if (w <= 0 || h <= 0) return

    val targetBitmap = ensureBitmap(w, h)
    if (targetBitmap == null) {
      drawStrokeList(drawScope, strokes, pathCache)
      return
    }

    if (!isSameByIdentity(bakedStrokes, strokes)) {
      val canAppendLastOnly =
        bakedStrokes.isNotEmpty() &&
          strokes.size == bakedStrokes.size + 1 &&
          isPrefixSameByIdentity(bakedStrokes, strokes) &&
          (!strokes.last().isHighlighter ||
            strokes.last().highlightGroupId != bakedStrokes.last().highlightGroupId)

      if (!canAppendLastOnly && pathCache.size > strokes.size + 128 && pathCache.size > 512) {
        val activeSet = strokes.toHashSet()
        pathCache.keys.retainAll(activeSet)
      }

      val uiCanvas = androidx.compose.ui.graphics.Canvas(targetBitmap)
      canvasDrawScope.draw(
        density = drawScope,
        layoutDirection = drawScope.layoutDirection,
        canvas = uiCanvas,
        size = Size(w.toFloat(), h.toFloat()),
      ) {
        if (canAppendLastOnly) {
          drawSingleStroke(this, strokes.last(), colorOverride = null, pathCache = pathCache)
        } else {
          drawRect(color = Color.Transparent, size = size, blendMode = BlendMode.Clear)
          drawStrokeList(this, strokes, pathCache)
        }
      }
      bakedStrokes = strokes
    }

    drawScope.drawImage(targetBitmap)
  }

  private fun ensureBitmap(w: Int, h: Int): ImageBitmap? {
    val existing = bitmap
    if (existing != null && bitmapWidth == w && bitmapHeight == h) {
      return existing
    }
    return try {
      val created = ImageBitmap(w, h)
      bitmap = created
      bitmapWidth = w
      bitmapHeight = h
      bakedStrokes = emptyList()
      created
    } catch (_: Throwable) {
      null
    }
  }

  private fun isSameByIdentity(a: List<DrawingStroke>, b: List<DrawingStroke>): Boolean {
    if (a === b) return true
    if (a.size != b.size) return false
    for (i in a.indices) {
      if (a[i] !== b[i]) return false
    }
    return true
  }

  private fun isPrefixSameByIdentity(prefix: List<DrawingStroke>, full: List<DrawingStroke>): Boolean {
    for (i in prefix.indices) {
      if (prefix[i] !== full[i]) return false
    }
    return true
  }
}

private val threadLocalLayerPaint = ThreadLocal<Paint>()

private fun acquireLayerPaint(alpha: Float = 1f): Paint {
  var paint = threadLocalLayerPaint.get()
  if (paint == null) {
    paint = Paint()
    threadLocalLayerPaint.set(paint)
  }
  paint.alpha = alpha
  return paint
}

internal fun drawStrokeList(
  drawScope: DrawScope,
  strokes: List<DrawingStroke>,
  pathCache: IdentityHashMap<DrawingStroke, Path>?,
  cullBounds: Rect? = null,
  activeStroke: DrawingStroke? = null,
  activePathCache: ActiveStrokePathCache? = null,
) {
  var index = 0
  while (index < strokes.size) {
    val first = strokes[index]
    val isTranslucentHighlighter =
      first.isHighlighter && !first.isEraser && first.color.alpha < 0.999f
    if (isTranslucentHighlighter) {
      var end = index
      while (end + 1 < strokes.size) {
        val next = strokes[end + 1]
        if (
          next.isHighlighter &&
            !next.isEraser &&
            next.highlightGroupId == first.highlightGroupId &&
            next.color == first.color
        ) {
          end++
        } else {
          break
        }
      }
      if (end > index) {
        var visibleCount = 0
        var singleVisibleStroke: DrawingStroke? = null
        var vMinX = Float.POSITIVE_INFINITY
        var vMinY = Float.POSITIVE_INFINITY
        var vMaxX = Float.NEGATIVE_INFINITY
        var vMaxY = Float.NEGATIVE_INFINITY
        for (k in index..end) {
          val stroke = strokes[k]
          if (cullBounds == null || strokeIntersectsRect(stroke, cullBounds)) {
            visibleCount++
            singleVisibleStroke = stroke
            val pad = stroke.strokeWidthPx * 0.5f + 4f
            for (pt in stroke.points) {
              if (!pt.x.isFinite() || !pt.y.isFinite()) continue
              if (pt.x - pad < vMinX) vMinX = pt.x - pad
              if (pt.y - pad < vMinY) vMinY = pt.y - pad
              if (pt.x + pad > vMaxX) vMaxX = pt.x + pad
              if (pt.y + pad > vMaxY) vMaxY = pt.y + pad
            }
          }
        }
        if (visibleCount == 1 && singleVisibleStroke != null) {
          drawSingleStroke(
            drawScope = drawScope,
            stroke = singleVisibleStroke,
            colorOverride = null,
            pathCache = pathCache,
            activePathCache = if (singleVisibleStroke === activeStroke) activePathCache else null,
          )
        } else if (visibleCount >= 2 && vMinX.isFinite() && vMinY.isFinite()) {
          val rawBounds = Rect(vMinX, vMinY, vMaxX, vMaxY)
          val groupBounds =
            if (cullBounds != null) {
              intersectRect(rawBounds, cullBounds)
            } else {
              rawBounds
            }
          if (groupBounds != null && !groupBounds.isEmpty) {
            val opaqueColor = first.color.copy(alpha = 1f)
            drawScope.drawIntoCanvas { canvas ->
              val layerPaint = acquireLayerPaint(alpha = first.color.alpha)
              canvas.saveLayer(groupBounds, layerPaint)
              for (k in index..end) {
                val stroke = strokes[k]
                if (cullBounds == null || strokeIntersectsRect(stroke, cullBounds)) {
                  drawSingleStroke(
                    drawScope = drawScope,
                    stroke = stroke,
                    colorOverride = opaqueColor,
                    pathCache = pathCache,
                    activePathCache = if (stroke === activeStroke) activePathCache else null,
                  )
                }
              }
              canvas.restore()
            }
          }
        }
      } else {
        if (cullBounds == null || strokeIntersectsRect(first, cullBounds)) {
          drawSingleStroke(
            drawScope = drawScope,
            stroke = first,
            colorOverride = null,
            pathCache = pathCache,
            activePathCache = if (first === activeStroke) activePathCache else null,
          )
        }
      }
      index = end + 1
    } else {
      if (cullBounds == null || strokeIntersectsRect(first, cullBounds)) {
        drawSingleStroke(
          drawScope = drawScope,
          stroke = first,
          colorOverride = null,
          pathCache = pathCache,
          activePathCache = if (first === activeStroke) activePathCache else null,
        )
      }
      index++
    }
  }
}

private sealed interface InterleavedOverlayItem {
  val zOrder: Long
  val sortKind: Int
  val id: Long

  data class Text(val item: FreeCanvasTextItem) : InterleavedOverlayItem {
    override val zOrder: Long get() = item.zOrder
    override val sortKind: Int get() = 1
    override val id: Long get() = item.id
  }

  data class Img(val item: FreeCanvasImageItem) : InterleavedOverlayItem {
    override val zOrder: Long get() = item.zOrder
    override val sortKind: Int get() = 2
    override val id: Long get() = item.id
  }
}

internal fun drawInterleavedFreeCanvasContent(
  drawScope: DrawScope,
  strokes: List<DrawingStroke>,
  activeStroke: DrawingStroke?,
  textItems: List<FreeCanvasTextItem>,
  canvasBackgroundColor: Color,
  context: android.content.Context?,
  editingTextId: Long? = null,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  defaultTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  defaultCustomFontId: String? = null,
  checkboxCheckedLineStyle: CheckboxCheckedLineStyle = CheckboxCheckedLineStyle.SQUIGGLY,
  pathCache: IdentityHashMap<DrawingStroke, Path>? = null,
  activePathCache: ActiveStrokePathCache? = null,
  cullBounds: Rect? = null,
  worldWidth: Float = FREE_CANVAS_WORLD_WIDTH,
  worldHeight: Float = FREE_CANVAS_WORLD_HEIGHT,
  pdfDocument: FreeCanvasPdfDocument? = null,
  pdfPageBitmapProvider: ((Int) -> android.graphics.Bitmap?)? = null,
  imageItems: List<FreeCanvasImageItem> = emptyList(),
  imageBitmapProvider: ((String) -> android.graphics.Bitmap?)? = null,
) {
  var hasAnyVisibleText = false
  for (i in textItems.indices) {
    val t = textItems[i]
    if ((t.text.isNotEmpty() || t.checkboxEveryLine) && (editingTextId == null || t.id != editingTextId)) {
      hasAnyVisibleText = true
      break
    }
  }
  val hasAnyImages = imageItems.isNotEmpty()

  if (!hasAnyVisibleText && !hasAnyImages) {
    if (strokes.isNotEmpty()) {
      drawStrokeList(drawScope, strokes, pathCache, cullBounds = cullBounds)
    }
    activeStroke?.let { active ->
      drawSingleStroke(
        drawScope = drawScope,
        stroke = active,
        colorOverride = null,
        pathCache = null,
        activePathCache = activePathCache,
      )
    }
    return
  }

  val overlayItems = ArrayList<InterleavedOverlayItem>(textItems.size + imageItems.size)
  for (i in textItems.indices) {
    val t = textItems[i]
    if ((t.text.isNotEmpty() || t.checkboxEveryLine) && (editingTextId == null || t.id != editingTextId)) {
      overlayItems.add(InterleavedOverlayItem.Text(t))
    }
  }
  for (i in imageItems.indices) {
    overlayItems.add(InterleavedOverlayItem.Img(imageItems[i]))
  }
  overlayItems.sortWith(
    compareBy<InterleavedOverlayItem> { it.zOrder }.thenBy { it.sortKind }.thenBy { it.id }
  )

  val combinedRaw =
    if (activeStroke != null) strokes + activeStroke else strokes
  val orderedStrokes =
    if (combinedRaw.any { it.zOrder > 0L }) {
      combinedRaw.withIndex()
        .sortedWith(compareBy<IndexedValue<DrawingStroke>> { it.value.zOrder }.thenBy { it.index })
        .map { it.value }
    } else {
      combinedRaw
    }

  val allErasers = orderedStrokes.filter { it.isEraser }
  val layerBounds = cullBounds ?: Rect(0f, 0f, worldWidth, worldHeight)

  for (bandIndex in 0..overlayItems.size) {
    val prevZ = if (bandIndex == 0) Long.MIN_VALUE else overlayItems[bandIndex - 1].zOrder
    val nextZ = if (bandIndex < overlayItems.size) overlayItems[bandIndex].zOrder else Long.MAX_VALUE
    val bandStrokes =
      orderedStrokes.filter { stroke ->
        (bandIndex == 0 || stroke.zOrder > prevZ) &&
          (bandIndex == overlayItems.size || stroke.zOrder <= nextZ)
      }
    if (bandStrokes.any { !it.isEraser }) {
      val laterErasers =
        if (bandIndex < overlayItems.size && allErasers.isNotEmpty()) {
          allErasers.filter { it.zOrder > nextZ }
        } else {
          emptyList()
        }
      val needsIsolatedLayer = bandStrokes.any { it.isEraser } || laterErasers.isNotEmpty()
      if (needsIsolatedLayer) {
        drawScope.drawIntoCanvas { canvas ->
          canvas.saveLayer(layerBounds, acquireLayerPaint())
          drawStrokeList(
            drawScope = drawScope,
            strokes = bandStrokes,
            pathCache = pathCache,
            cullBounds = cullBounds,
            activeStroke = activeStroke,
            activePathCache = activePathCache,
          )
          for (eraser in laterErasers) {
            if (cullBounds == null || strokeIntersectsRect(eraser, cullBounds)) {
              drawSingleStroke(
                drawScope = drawScope,
                stroke = eraser,
                colorOverride = null,
                pathCache = pathCache,
                activePathCache = if (eraser === activeStroke) activePathCache else null,
              )
            }
          }
          canvas.restore()
        }
      } else {
        drawStrokeList(
          drawScope = drawScope,
          strokes = bandStrokes,
          pathCache = pathCache,
          cullBounds = cullBounds,
          activeStroke = activeStroke,
          activePathCache = activePathCache,
        )
      }
    }

    if (bandIndex < overlayItems.size) {
      when (val overlay = overlayItems[bandIndex]) {
        is InterleavedOverlayItem.Text -> {
          drawScope.drawIntoCanvas { canvas ->
            drawSingleFreeCanvasTextItemOnAndroidCanvas(
              canvas = canvas.nativeCanvas,
              item = overlay.item,
              canvasBackgroundColor = canvasBackgroundColor,
              context = context,
              textPaletteColors = textPaletteColors,
              importedFonts = importedFonts,
              fallbackFontOption = defaultTextFont,
              fallbackCustomFontId = defaultCustomFontId,
              checkboxCheckedLineStyle = checkboxCheckedLineStyle,
              pdfDocument = pdfDocument,
              pdfPageBitmapProvider = pdfPageBitmapProvider,
            )
          }
        }
        is InterleavedOverlayItem.Img -> {
          val imgItem = overlay.item
          if (cullBounds == null || imgItem.worldBounds(includeCrop = true).overlaps(cullBounds)) {
            val bitmap = imageBitmapProvider?.invoke(imgItem.imageFileId)
            drawScope.drawIntoCanvas { canvas ->
              drawSingleFreeCanvasImageItemOnAndroidCanvas(
                canvas = canvas.nativeCanvas,
                item = imgItem,
                bitmap = bitmap,
              )
            }
          }
        }
      }
    }
  }
}

private fun intersectRect(a: Rect, b: Rect): Rect? {
  val left = maxOf(a.left, b.left)
  val top = maxOf(a.top, b.top)
  val right = minOf(a.right, b.right)
  val bottom = minOf(a.bottom, b.bottom)
  return if (right > left && bottom > top) Rect(left, top, right, bottom) else null
}

private fun strokeIntersectsRect(stroke: DrawingStroke, rect: Rect): Boolean {
  val points = stroke.points
  if (points.isEmpty()) return false
  val pad = stroke.strokeWidthPx.coerceAtLeast(1f) * 0.7f + 8f
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  for (pt in points) {
    if (pt.x < minX) minX = pt.x
    if (pt.x > maxX) maxX = pt.x
    if (pt.y < minY) minY = pt.y
    if (pt.y > maxY) maxY = pt.y
  }
  if (!minX.isFinite()) return false
  return (maxX + pad) >= rect.left &&
    (minX - pad) <= rect.right &&
    (maxY + pad) >= rect.top &&
    (minY - pad) <= rect.bottom
}

private fun computeStrokesBounds(
  strokes: List<DrawingStroke>,
  startIndex: Int,
  endIndex: Int,
): Rect {
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  var maxHalfWidth = 0f

  for (i in startIndex..endIndex) {
    val s = strokes[i]
    val baseHalf = s.strokeWidthPx.coerceAtLeast(1f) * 0.6f
    if (baseHalf > maxHalfWidth) maxHalfWidth = baseHalf
    for (pt in s.points) {
      if (pt.x < minX) minX = pt.x
      if (pt.x > maxX) maxX = pt.x
      if (pt.y < minY) minY = pt.y
      if (pt.y > maxY) maxY = pt.y
    }
  }
  if (!minX.isFinite()) return Rect.Zero
  val pad = maxHalfWidth + 6f
  return Rect(minX - pad, minY - pad, maxX + pad, maxY + pad)
}

private class CanvasShaderWarmupState(var isWarmed: Boolean = false)

private fun DrawScope.prewarmStrokeShadersIfNeeded(
  warmupState: CanvasShaderWarmupState,
  activePathCache: ActiveStrokePathCache,
) {
  if (warmupState.isWarmed || size.width <= 4f || size.height <= 4f) return
  warmupState.isWarmed = true
  activePathCache.prewarm()
  clipRect(0f, 0f, 2f, 2f) {
    val hintColor = Color(0x01010101)
    drawCircle(color = hintColor, radius = 0.75f, center = Offset(1f, 1f))
    drawRect(color = hintColor, topLeft = Offset.Zero, size = Size(2f, 2f))
    val samplePath =
      Path().apply {
        moveTo(0.2f, 0.2f)
        quadraticTo(0.9f, 0.4f, 1.4f, 1.1f)
        lineTo(1.8f, 1.8f)
      }
    drawPath(
      path = samplePath,
      color = hintColor,
      style = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = samplePath,
      color = hintColor,
      style = Fill,
    )
    drawRect(
      color = Color.Black,
      topLeft = Offset.Zero,
      size = Size(2f, 2f),
      blendMode = BlendMode.Clear,
    )
  }
}

internal class ActiveStrokePathCache {
  private var cachedId: Long = Long.MIN_VALUE
  private var cachedUseSharp: Boolean = false
  private var cachedPointCount: Int = 0
  private val basePath: Path = Path()
  private val renderPath: Path = Path()

  private var hlCachedId: Long = Long.MIN_VALUE
  private var hlCachedUseSharp: Boolean = false
  private var hlCachedPointCount: Int = 0
  private var hlCachedStrokeWidthPx: Float = -1f
  private var hlCachedPath: Path = Path()

  fun prewarm() {
    if (cachedPointCount != 0 || cachedId != Long.MIN_VALUE) return
    basePath.reset()
    basePath.moveTo(0f, 0f)
    basePath.quadraticTo(1f, 0.5f, 2f, 1f)
    renderPath.asAndroidPath().set(basePath.asAndroidPath())
    renderPath.lineTo(2.5f, 1.5f)
    basePath.reset()
    renderPath.reset()
  }

  fun reset() {
    if (cachedPointCount != 0 || cachedId != Long.MIN_VALUE) {
      cachedId = Long.MIN_VALUE
      cachedPointCount = 0
      basePath.reset()
      renderPath.reset()
    }
    if (hlCachedPointCount != 0 || hlCachedId != Long.MIN_VALUE) {
      hlCachedId = Long.MIN_VALUE
      hlCachedPointCount = 0
      hlCachedStrokeWidthPx = -1f
      hlCachedPath.reset()
    }
  }

  fun pathForHighlighterStroke(stroke: DrawingStroke, strokeWidthPx: Float): Path {
    val count = stroke.points.size
    if (
      stroke.id != hlCachedId ||
        stroke.useSharpSegments != hlCachedUseSharp ||
        count != hlCachedPointCount ||
        abs(strokeWidthPx - hlCachedStrokeWidthPx) > 0.25f
    ) {
      hlCachedId = stroke.id
      hlCachedUseSharp = stroke.useSharpSegments
      hlCachedPointCount = count
      hlCachedStrokeWidthPx = strokeWidthPx
      hlCachedPath = buildHighlighterStrokePath(stroke = stroke, strokeWidthPx = strokeWidthPx)
    }
    return hlCachedPath
  }

  fun pathForStandardStroke(stroke: DrawingStroke): Path {
    val points = stroke.points
    val count = points.size
    val isClosedLoop =
      stroke.useSharpSegments && count >= 4 && points.first() == points.last()
    if (
      stroke.id != cachedId ||
        stroke.useSharpSegments != cachedUseSharp ||
        isClosedLoop ||
        count < cachedPointCount ||
        cachedPointCount < 2
    ) {
      cachedId = stroke.id
      cachedUseSharp = stroke.useSharpSegments
      basePath.reset()
      basePath.moveTo(points[0].x, points[0].y)
      if (stroke.useSharpSegments) {
        if (isClosedLoop) {
          for (i in 1 until points.lastIndex) {
            basePath.lineTo(points[i].x, points[i].y)
          }
          basePath.close()
          cachedPointCount = count
          return basePath
        }
        for (i in 1 until count) {
          basePath.lineTo(points[i].x, points[i].y)
        }
        cachedPointCount = count
        return basePath
      } else {
        for (i in 1 until count - 1) {
          val current = points[i]
          val next = points[i + 1]
          basePath.quadraticTo(
            current.x,
            current.y,
            (current.x + next.x) * 0.5f,
            (current.y + next.y) * 0.5f,
          )
        }
        cachedPointCount = count
        renderPath.asAndroidPath().set(basePath.asAndroidPath())
        val last = points.last()
        renderPath.lineTo(last.x, last.y)
        return renderPath
      }
    }

    if (stroke.useSharpSegments) {
      for (i in cachedPointCount until count) {
        basePath.lineTo(points[i].x, points[i].y)
      }
      cachedPointCount = count
      return basePath
    }

    if (count > cachedPointCount) {
      for (i in (cachedPointCount - 1) until count - 1) {
        val current = points[i]
        val next = points[i + 1]
        basePath.quadraticTo(
          current.x,
          current.y,
          (current.x + next.x) * 0.5f,
          (current.y + next.y) * 0.5f,
        )
      }
      cachedPointCount = count
    }
    renderPath.asAndroidPath().set(basePath.asAndroidPath())
    val last = points.last()
    renderPath.lineTo(last.x, last.y)
    return renderPath
  }
}

internal fun drawSingleStroke(
  drawScope: DrawScope,
  stroke: DrawingStroke,
  colorOverride: Color?,
  pathCache: IdentityHashMap<DrawingStroke, Path>?,
  activePathCache: ActiveStrokePathCache? = null,
) {
  val points = stroke.points
  if (points.isEmpty()) return

  val strokeWidthPx = stroke.strokeWidthPx.coerceAtLeast(1f)
  val blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
  val drawColor =
    when {
      stroke.isEraser -> Color.Black
      colorOverride != null -> colorOverride
      else -> stroke.color
    }

  if (points.size == 1) {
    val pt = points[0]
    if (stroke.isHighlighter) {
      val half = strokeWidthPx * 0.5f
      drawScope.drawRect(
        color = drawColor,
        topLeft = Offset(pt.x - half, pt.y - half),
        size = Size(strokeWidthPx, strokeWidthPx),
        blendMode = blendMode,
      )
    } else {
      drawScope.drawCircle(
        color = drawColor,
        radius = strokeWidthPx * 0.5f,
        center = pt,
        blendMode = blendMode,
      )
    }
    return
  }

  if (stroke.isFilled && points.size >= 3) {
    val fillPath =
      pathCache?.get(stroke)
        ?: buildFilledShapePath(stroke = stroke).also { built ->
          pathCache?.put(stroke, built)
        }
    drawScope.drawPath(
      path = fillPath,
      color = drawColor,
      style = Fill,
      blendMode = blendMode,
    )
    if (!stroke.isHighlighter && !stroke.isEraser && strokeWidthPx > 1f) {
      val strokeJoin = if (stroke.useSharpSegments) StrokeJoin.Miter else StrokeJoin.Round
      drawScope.drawPath(
        path = fillPath,
        color = drawColor,
        style =
          Stroke(
            width = (strokeWidthPx * 0.45f).coerceAtLeast(1f),
            cap = StrokeCap.Round,
            join = strokeJoin,
          ),
        blendMode = blendMode,
      )
    }
    return
  }

  if (stroke.isHighlighter) {
    val path =
      activePathCache?.pathForHighlighterStroke(stroke = stroke, strokeWidthPx = strokeWidthPx)
        ?: pathCache?.get(stroke)
        ?: buildHighlighterStrokePath(stroke = stroke, strokeWidthPx = strokeWidthPx).also { built ->
          pathCache?.put(stroke, built)
        }
    drawScope.drawPath(
      path = path,
      color = drawColor,
      style = Fill,
      blendMode = blendMode,
    )
    return
  }

  val isSingleStrokeArrow =
    stroke.useSharpSegments &&
      stroke.points.size == 5 &&
      (stroke.points[1] - stroke.points[3]).getDistanceSquared() <= 0.25f
  val path =
    activePathCache?.pathForStandardStroke(stroke)
      ?: pathCache?.get(stroke)
      ?: buildStandardStrokePath(stroke = stroke, insetArrowShaftPx = if (isSingleStrokeArrow) strokeWidthPx * 0.45f else 0f)
        .also { built -> pathCache?.put(stroke, built) }
  val strokeJoin = if (stroke.useSharpSegments) StrokeJoin.Miter else StrokeJoin.Round
  val strokeMiter = if (isSingleStrokeArrow) 1.55f else 4f
  drawScope.drawPath(
    path = path,
    color = drawColor,
    style =
      Stroke(
        width = strokeWidthPx,
        miter = strokeMiter,
        cap = StrokeCap.Round,
        join = strokeJoin,
      ),
    blendMode = blendMode,
  )
}

private fun buildFilledShapePath(stroke: DrawingStroke): Path {
  val points = stroke.points
  val hasDupClose = points.size >= 4 && (points.first() - points.last()).getDistanceSquared() <= 0.25f
  val endExclusive = if (hasDupClose) points.lastIndex else points.size
  return Path().apply {
    fillType = PathFillType.NonZero
    moveTo(points[0].x, points[0].y)
    if (stroke.useSharpSegments || points.size >= 16) {
      for (i in 1 until endExclusive) {
        lineTo(points[i].x, points[i].y)
      }
    } else {
      for (i in 1 until endExclusive - 1) {
        val current = points[i]
        val next = points[i + 1]
        quadraticTo(current.x, current.y, (current.x + next.x) * 0.5f, (current.y + next.y) * 0.5f)
      }
      val last = points[endExclusive - 1]
      lineTo(last.x, last.y)
    }
    close()
  }
}

private fun buildStandardStrokePath(
  stroke: DrawingStroke,
  insetArrowShaftPx: Float = 0f,
): Path {
  val points = stroke.points
  val isSingleStrokeArrow =
    stroke.useSharpSegments &&
      points.size == 5 &&
      (points[1] - points[3]).getDistanceSquared() <= 0.25f
  if (isSingleStrokeArrow) {
    val start = points[0]
    val tip = points[1]
    val leftWing = points[2]
    val rightWing = points[4]
    val shaftVec = tip - start
    val shaftLen = shaftVec.getDistance()
    val inset = insetArrowShaftPx.coerceIn(0f, shaftLen * 0.45f)
    val shaftEnd =
      if (shaftLen > 1e-3f && inset > 0f) {
        tip - (shaftVec / shaftLen) * inset
      } else {
        tip
      }
    return Path().apply {
      moveTo(start.x, start.y)
      lineTo(shaftEnd.x, shaftEnd.y)
      moveTo(leftWing.x, leftWing.y)
      lineTo(tip.x, tip.y)
      lineTo(rightWing.x, rightWing.y)
    }
  }

  val isClosedLoop =
    stroke.useSharpSegments && points.size >= 4 && points.first() == points.last()

  return Path().apply {
    moveTo(points[0].x, points[0].y)
    if (stroke.useSharpSegments) {
      val lastIdx = if (isClosedLoop) points.lastIndex else points.size
      for (i in 1 until lastIdx) {
        lineTo(points[i].x, points[i].y)
      }
      if (isClosedLoop) {
        close()
      }
    } else if (points.size == 2) {
      lineTo(points[1].x, points[1].y)
    } else {
      for (i in 1 until points.size - 1) {
        val current = points[i]
        val next = points[i + 1]
        val midX = (current.x + next.x) * 0.5f
        val midY = (current.y + next.y) * 0.5f
        quadraticTo(current.x, current.y, midX, midY)
      }
      val last = points.last()
      lineTo(last.x, last.y)
    }
  }
}

internal fun buildHighlighterStrokePath(
  stroke: DrawingStroke,
  strokeWidthPx: Float,
): Path {
  val rawPoints = stroke.points
  val radius = strokeWidthPx * 0.5f
  val sampledPts = ArrayList<Offset>(rawPoints.size * 2)

  fun appendSample(pt: Offset) {
    if (sampledPts.isEmpty() || (pt - sampledPts.last()).getDistanceSquared() >= 0.0025f) {
      sampledPts.add(pt)
    }
  }

  val isClosedLoop =
    stroke.useSharpSegments && rawPoints.size >= 4 && rawPoints.first() == rawPoints.last()

  if (stroke.useSharpSegments || rawPoints.size == 2) {
    val segStep = (strokeWidthPx * 0.65f).coerceIn(10f, 24f)
    appendSample(rawPoints[0])
    for (i in 0 until rawPoints.lastIndex) {
      val a = rawPoints[i]
      val b = rawPoints[i + 1]
      val segLen = (b - a).getDistance()
      val steps = ceil(segLen / segStep).toInt().coerceIn(1, 6)
      for (s in 1..steps) {
        val t = s.toFloat() / steps.toFloat()
        appendSample(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
      }
    }
  } else {
    val targetStep = (strokeWidthPx * 0.55f).coerceIn(10f, 22f)
    var anchorPt = rawPoints[0]
    appendSample(anchorPt)
    for (i in 1 until rawPoints.size - 1) {
      val ctrlPt = rawPoints[i]
      val nextPt = rawPoints[i + 1]
      val midPt = Offset((ctrlPt.x + nextPt.x) * 0.5f, (ctrlPt.y + nextPt.y) * 0.5f)
      val chordLen = (midPt - anchorPt).getDistance() + (ctrlPt - anchorPt).getDistance() * 0.35f
      val steps = (chordLen / targetStep).toInt().coerceIn(1, 6)
      for (s in 1..steps) {
        val t = s.toFloat() / steps.toFloat()
        val u = 1f - t
        val qx = u * u * anchorPt.x + 2f * u * t * ctrlPt.x + t * t * midPt.x
        val qy = u * u * anchorPt.y + 2f * u * t * ctrlPt.y + t * t * midPt.y
        appendSample(Offset(qx, qy))
      }
      anchorPt = midPt
    }
    val endPt = rawPoints.last()
    val lastLen = (endPt - anchorPt).getDistance()
    val endSteps = (lastLen / targetStep).toInt().coerceIn(1, 4)
    for (s in 1..endSteps) {
      val t = s.toFloat() / endSteps.toFloat()
      appendSample(
        Offset(anchorPt.x + (endPt.x - anchorPt.x) * t, anchorPt.y + (endPt.y - anchorPt.y) * t)
      )
    }
  }

  val path = Path().apply { fillType = PathFillType.NonZero }
  val count = sampledPts.size
  if (count == 0) return path
  if (count == 1) {
    val pt = sampledPts[0]
    path.addRect(
      Rect(pt.x - radius, pt.y - radius, pt.x + radius, pt.y + radius),
      Path.Direction.CounterClockwise,
    )
    return path
  }

  fun addJoinFan(
    center: Offset,
    inTx: Float,
    inTy: Float,
    inNx: Float,
    inNy: Float,
    outTx: Float,
    outTy: Float,
    outNx: Float,
    outNy: Float,
  ) {
    val dot = (inTx * outTx + inTy * outTy).coerceIn(-1f, 1f)
    if (dot >= 0.996f) return
    val cross = inTx * outTy - inTy * outTx
    if (abs(cross) <= 1e-4f && dot < 0f) {
      // Flat-faceted chisel turnaround fan without circular bulge or open gap
      path.moveTo(center.x, center.y)
      path.lineTo(center.x + inNx * radius, center.y + inNy * radius)
      path.lineTo(
        center.x + (inNx * 0.707f + inTx * 0.707f) * radius,
        center.y + (inNy * 0.707f + inTy * 0.707f) * radius,
      )
      path.lineTo(center.x + inTx * radius, center.y + inTy * radius)
      path.lineTo(
        center.x + (-inNx * 0.707f + inTx * 0.707f) * radius,
        center.y + (-inNy * 0.707f + inTy * 0.707f) * radius,
      )
      path.lineTo(center.x - inNx * radius, center.y - inNy * radius)
      path.close()
    } else if (abs(cross) > 1e-4f) {
      val u1x: Float
      val u1y: Float
      val u2x: Float
      val u2y: Float
      if (cross > 0f) {
        u1x = -outNx
        u1y = -outNy
        u2x = -inNx
        u2y = -inNy
      } else {
        u1x = inNx
        u1y = inNy
        u2x = outNx
        u2y = outNy
      }
      val arcSteps =
        when {
          dot > 0.96f -> 1
          dot > 0.55f -> 2
          dot > -0.25f -> 3
          else -> 5
        }
      path.moveTo(center.x, center.y)
      path.lineTo(center.x + u1x * radius, center.y + u1y * radius)
      if (arcSteps > 1) {
        val sweep = acos(dot)
        val stepAngle = -sweep / arcSteps.toFloat()
        val cosStep = cos(stepAngle)
        val sinStep = sin(stepAngle)
        var ux = u1x
        var uy = u1y
        for (s in 1 until arcSteps) {
          val rx = ux * cosStep - uy * sinStep
          val ry = ux * sinStep + uy * cosStep
          ux = rx
          uy = ry
          path.lineTo(center.x + ux * radius, center.y + uy * radius)
        }
      }
      path.lineTo(center.x + u2x * radius, center.y + u2y * radius)
      path.close()
    }
  }

  var firstAnchor: Offset? = null
  var firstTx = 0f
  var firstTy = 0f
  var firstNx = 0f
  var firstNy = 0f

  var lastAnchor: Offset? = null
  var prevTx = 0f
  var prevTy = 0f
  var prevNx = 0f
  var prevNy = 0f
  var hasPrevSeg = false

  val isCurve = !stroke.useSharpSegments
  var prevSegLen = 0f

  for (i in 0 until count - 1) {
    val p0 = sampledPts[i]
    val p1 = sampledPts[i + 1]
    val dx = p1.x - p0.x
    val dy = p1.y - p0.y
    val segLenSq = dx * dx + dy * dy
    if (segLenSq > 1e-6f) {
      val segLen = sqrt(segLenSq)
      val tx = dx / segLen
      val ty = dy / segLen
      val nx = -ty
      val ny = tx

      // For curved highlighter strokes, extend each segment quad slightly past interior vertices
      // so Skia/HWUI AA rasterization never opens hairline slits along shared segment boundaries.
      val isFirstSeg = !hasPrevSeg
      val isLastSeg = i == count - 2
      val startExt = if (isCurve && !isFirstSeg) minOf(0.85f, segLen * 0.25f) else 0f
      val endExt = if (isCurve && !isLastSeg) minOf(0.85f, segLen * 0.25f) else 0f
      val q0x = p0.x - tx * startExt
      val q0y = p0.y - ty * startExt
      val q1x = p1.x + tx * endExt
      val q1y = p1.y + ty * endExt

      // Consistent negative signed area winding in screen space so NonZero union never cancels out
      path.moveTo(q0x + nx * radius, q0y + ny * radius)
      path.lineTo(q1x + nx * radius, q1y + ny * radius)
      path.lineTo(q1x - nx * radius, q1y - ny * radius)
      path.lineTo(q0x - nx * radius, q0y - ny * radius)
      path.close()

      if (!hasPrevSeg) {
        firstAnchor = p0
        firstTx = tx
        firstTy = ty
        firstNx = nx
        firstNy = ny
      } else {
        addJoinFan(p0, prevTx, prevTy, prevNx, prevNy, tx, ty, nx, ny)
        // Add an overlapping interior bridge wedge anchored slightly inside both adjacent segments
        // so curved turns and micro-angles never exhibit anti-aliased radial hairline seams.
        if (isCurve) {
          val bridgeBack = minOf(1.1f, prevSegLen * 0.35f)
          val bridgeFwd = minOf(1.1f, segLen * 0.35f)
          val bx0 = p0.x - prevTx * bridgeBack
          val by0 = p0.y - prevTy * bridgeBack
          val bx1 = p0.x + tx * bridgeFwd
          val by1 = p0.y + ty * bridgeFwd
          val dot = (prevTx * tx + prevTy * ty).coerceIn(-1f, 1f)
          if (dot > -0.2f) {
            val cross = prevTx * ty - prevTy * tx
            if (cross >= 0f) {
              path.moveTo(bx0 - prevNx * radius, by0 - prevNy * radius)
              path.lineTo(bx0 + prevNx * radius, by0 + prevNy * radius)
              path.lineTo(bx1 + nx * radius, by1 + ny * radius)
              path.lineTo(bx1 - nx * radius, by1 - ny * radius)
              path.close()
            } else {
              path.moveTo(bx0 + prevNx * radius, by0 + prevNy * radius)
              path.lineTo(bx1 + nx * radius, by1 + ny * radius)
              path.lineTo(bx1 - nx * radius, by1 - ny * radius)
              path.lineTo(bx0 - prevNx * radius, by0 - prevNy * radius)
              path.close()
            }
          }
        }
      }

      lastAnchor = p1
      prevTx = tx
      prevTy = ty
      prevNx = nx
      prevNy = ny
      prevSegLen = segLen
      hasPrevSeg = true
    }
  }

  if (!hasPrevSeg) {
    val pt = sampledPts[0]
    path.addRect(
      Rect(pt.x - radius, pt.y - radius, pt.x + radius, pt.y + radius),
      Path.Direction.CounterClockwise,
    )
    return path
  }

  val startPt = firstAnchor!!
  val endPt = lastAnchor!!
  if (isClosedLoop) {
    // Seam join at the closing vertex (avoids round oval blobs on crisp corners)
    addJoinFan(startPt, prevTx, prevTy, prevNx, prevNy, firstTx, firstTy, firstNx, firstNy)
  } else {
    // Crisp flat chisel end caps extending half-width along start/end tangents (matching winding)
    val startCapPt = Offset(startPt.x - firstTx * radius, startPt.y - firstTy * radius)
    path.moveTo(startCapPt.x + firstNx * radius, startCapPt.y + firstNy * radius)
    path.lineTo(startPt.x + firstNx * radius, startPt.y + firstNy * radius)
    path.lineTo(startPt.x - firstNx * radius, startPt.y - firstNy * radius)
    path.lineTo(startCapPt.x - firstNx * radius, startCapPt.y - firstNy * radius)
    path.close()

    val endCapPt = Offset(endPt.x + prevTx * radius, endPt.y + prevTy * radius)
    path.moveTo(endPt.x + prevNx * radius, endPt.y + prevNy * radius)
    path.lineTo(endCapPt.x + prevNx * radius, endCapPt.y + prevNy * radius)
    path.lineTo(endCapPt.x - prevNx * radius, endCapPt.y - prevNy * radius)
    path.lineTo(endPt.x - prevNx * radius, endPt.y - prevNy * radius)
    path.close()
  }

  return path
}
