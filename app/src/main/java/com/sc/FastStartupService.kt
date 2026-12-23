package com.sc

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.IBinder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.ShapeCorrector
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasFontStorage
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.computeTextItemsWorldBounds
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.theme.ScreenCanvasThemeCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight keep-alive service controlled by the Fast Startup setting.
 * Keeps repositories, theme schemes, Free Canvas fonts, drawing pipeline classes, and compact
 * square PDF save thumbnails warmed in the background so direct launches stay responsive.
 */
class FastStartupService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var prewarmJob: Job? = null

  override fun onCreate() {
    super.onCreate()
    warmUpRepositoriesAndThumbnails()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    warmUpRepositoriesAndThumbnails()
    return START_STICKY
  }

  override fun onDestroy() {
    prewarmJob?.cancel()
    prewarmJob = null
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun warmUpRepositoriesAndThumbnails() {
    runCatching {
      DrawingRepository.getInstance(applicationContext)
      val freeRepo = FreeCanvasRepository.getInstance(applicationContext)
      freeRepo.expediteInitialLoad()
      if (prewarmJob?.isActive == true) return
      prewarmJob =
        serviceScope.launch {
          runCatching {
            val appCtx = applicationContext
            // 1. Pre-warm Material You color schemes
            runCatching { ScreenCanvasThemeCache.warmUp(appCtx) }

            // 2. Wait for Free Canvas persisted state (slots, imported fonts, defaults)
            freeRepo.awaitInitialLoad()
            if (!isActive) return@launch
            val state = freeRepo.state.value

            // 3. Pre-warm bundled Free Canvas fonts (normal/bold) and imported custom fonts
            for (fontOption in FreeCanvasFontOption.entries) {
              if (!isActive) return@launch
              runCatching { fontOption.loadAndroidTypeface(appCtx, isBold = false, isItalic = false) }
              runCatching { fontOption.loadAndroidTypeface(appCtx, isBold = true, isItalic = false) }
            }
            for (family in state.importedFonts.take(MAX_PREWARMED_IMPORTED_FONTS)) {
              if (!isActive) return@launch
              runCatching { FreeCanvasFontStorage.tryComposeFontFamily(appCtx, family) }
              runCatching {
                FreeCanvasFontStorage.tryLoadAndroidTypeface(
                  context = appCtx,
                  family = family,
                  isBold = false,
                  isItalic = false,
                )
              }
            }

            // 4. Tiny offscreen drawing + text + shape corrector class warm-up
            if (isActive) {
              runCatching { warmUpFreeCanvasDrawingPipeline(appCtx, state) }
            }

            // 5. Pre-warm saved slot PDF metadata, text bounds, and compact square thumbnails
            val pdfSlots =
              state.saveSlots
                .filter { it.isPdfDocument }
                .take(MAX_PREWARMED_PDF_THUMBNAILS)
            for (slot in pdfSlots) {
              if (!isActive) break
              val pdfDoc =
                FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
                  ?: continue
              FreeCanvasPdfBitmapCache.renderPdfPage1ThumbnailSync(appCtx, pdfDoc)
            }
            for (slot in state.saveSlots.take(MAX_PREWARMED_PDF_THUMBNAILS)) {
              if (!isActive) break
              if (slot.textItems.isNotEmpty()) {
                runCatching {
                  computeTextItemsWorldBounds(
                    items = slot.textItems.take(24),
                    context = appCtx,
                    importedFonts = state.importedFonts,
                    fallbackFontOption = state.defaultTextFont,
                    fallbackCustomFontId = state.defaultCustomFontId,
                  )
                }
              }
            }
          }
        }
    }
  }

  private fun warmUpFreeCanvasDrawingPipeline(
    context: Context,
    state: com.sc.freecanvas.FreeCanvasUiState,
  ) {
    val sampleStroke =
      DrawingStroke(
        id = -1L,
        points = listOf(Offset(1f, 1f), Offset(3f, 3f)),
        color = Color.Black,
        strokeWidthPx = 2f,
        tool = DrawingTool.BRUSH,
      )
    val sampleHighlight =
      DrawingStroke(
        id = -2L,
        points = listOf(Offset(0f, 2f), Offset(4f, 2f)),
        color = Color.Yellow.copy(alpha = 0.4f),
        strokeWidthPx = 4f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    val sampleText =
      FreeCanvasTextItem(
        id = -1L,
        text = "A",
        centerX = 2f,
        centerY = 2f,
        fontSizeWorld = 16f,
      )
    runCatching { ShapeCorrector.refine(sampleStroke.points, alignToEightAxis = false) }
    val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    try {
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(bmp.asImageBitmap()),
        size = Size(8f, 8f),
      ) {
        drawInterleavedFreeCanvasContent(
          drawScope = this,
          strokes = listOf(sampleStroke, sampleHighlight),
          activeStroke = null,
          textItems = listOf(sampleText),
          canvasBackgroundColor = state.canvasBackgroundColor,
          context = context,
          textPaletteColors = state.textPaletteColors,
          importedFonts = state.importedFonts,
          defaultTextFont = state.defaultTextFont,
          defaultCustomFontId = state.defaultCustomFontId,
          pathCache = null,
          cullBounds = null,
          worldWidth = 8f,
          worldHeight = 8f,
          pdfDocument = null,
          pdfPageBitmapProvider = { null },
          checkboxCheckedLineStyle = state.checkboxCheckedLineStyle,
        )
      }
    } finally {
      if (!bmp.isRecycled) bmp.recycle()
    }
  }

  companion object {
    private const val MAX_PREWARMED_PDF_THUMBNAILS = 12
    private const val MAX_PREWARMED_IMPORTED_FONTS = 16

    fun start(context: Context) {
      runCatching {
        context.startService(Intent(context.applicationContext, FastStartupService::class.java))
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.stopService(Intent(context.applicationContext, FastStartupService::class.java))
      }
    }
  }
}
