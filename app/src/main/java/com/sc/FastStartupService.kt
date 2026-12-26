package com.sc

import android.app.Service
import android.content.ComponentCallbacks2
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
import com.sc.freecanvas.FreeCanvasFontStorage
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.computeTextItemsWorldBounds
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight background cache service controlled by the Fast Startup setting.
 * Validates cache version metadata, warms only compact Main Menu & Free Canvas startup caches
 * (theme schemes, core icons/drawables, save index, default font, up to 4 imported fonts, and
 * up to 6 small square PDF thumbnails), and sheds heavy runtime memory when backgrounded or under
 * OS memory pressure so relaunches stay fast without keeping full runtime RAM resident.
 */
class FastStartupService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var prewarmJob: Job? = null

  override fun onCreate() {
    super.onCreate()
    warmUpLightweightCaches()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_TRIM_BACKGROUND) {
      prewarmJob?.cancel()
      prewarmJob = null
      AppCacheManager.trimHeavyMemoryForBackground(
        context = applicationContext,
        keepLightweightWarmCache = true,
      )
      return START_STICKY
    }
    warmUpLightweightCaches()
    return START_STICKY
  }

  @Suppress("DEPRECATION")
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
        prewarmJob?.cancel()
        prewarmJob = null
        AppCacheManager.trimHeavyMemoryForBackground(
          context = applicationContext,
          keepLightweightWarmCache = false,
        )
      }
      level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
        AppCacheManager.trimHeavyMemoryForBackground(
          context = applicationContext,
          keepLightweightWarmCache = true,
        )
      }
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    prewarmJob?.cancel()
    prewarmJob = null
    AppCacheManager.trimHeavyMemoryForBackground(
      context = applicationContext,
      keepLightweightWarmCache = false,
    )
  }

  override fun onDestroy() {
    prewarmJob?.cancel()
    prewarmJob = null
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun warmUpLightweightCaches() {
    runCatching {
      val appCtx = applicationContext
      // Always validate version metadata first so stale caches from a prior version are purged.
      val validation = AppCacheManager.validateAndPrepare(appCtx)
      if (!validation.invalidated && !AppCacheManager.shouldRunFastStartupPrewarm()) {
        return
      }
      DrawingRepository.getInstance(appCtx)
      val freeRepo = FreeCanvasRepository.getInstance(appCtx)
      freeRepo.expediteInitialLoad()
      if (prewarmJob?.isActive == true) return
      prewarmJob =
        serviceScope.launch {
          runCatching {
            // 1. Pre-warm lightweight Main Menu GUI assets (theme schemes, drawables, vector icons)
            runCatching { AppCacheManager.warmMainMenuAndGuiCache(appCtx) }

            // 2. Wait for Free Canvas persisted state (slots, imported fonts, defaults)
            freeRepo.awaitInitialLoad()
            if (!isActive) return@launch
            val state = freeRepo.state.value

            // 3. Keep font warm-up intentionally lean: only the default font + up to 4 custom fonts
            runCatching {
              state.defaultTextFont.loadAndroidTypeface(appCtx, isBold = false, isItalic = false)
              state.defaultTextFont.loadAndroidTypeface(appCtx, isBold = true, isItalic = false)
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

            // 4. Tiny 8x8 offscreen drawing + text + shape corrector class warm-up (once per version)
            if (isActive && AppCacheManager.shouldWarmDrawPipeline()) {
              runCatching {
                warmUpFreeCanvasDrawingPipeline(appCtx, state)
                AppCacheManager.markDrawPipelineWarmed()
              }
            }

            // 5. Pre-warm compact square thumbnails for top PDF saves only (no full-page bitmaps)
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
                    items = slot.textItems.take(16),
                    context = appCtx,
                    importedFonts = state.importedFonts,
                    fallbackFontOption = state.defaultTextFont,
                    fallbackCustomFontId = state.defaultCustomFontId,
                  )
                }
              }
            }

            if (isActive) {
              AppCacheManager.recordFastStartupPrewarmCompleted(appCtx)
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
    internal const val MAX_PREWARMED_PDF_THUMBNAILS = 6
    internal const val MAX_PREWARMED_IMPORTED_FONTS = 4
    internal const val ACTION_TRIM_BACKGROUND = "com.sc.ACTION_FAST_STARTUP_TRIM_BACKGROUND"

    fun start(context: Context) {
      runCatching {
        context.startService(Intent(context.applicationContext, FastStartupService::class.java))
      }
    }

    fun notifyAppBackgrounded(context: Context) {
      runCatching {
        val intent =
          Intent(context.applicationContext, FastStartupService::class.java).apply {
            action = ACTION_TRIM_BACKGROUND
          }
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.stopService(Intent(context.applicationContext, FastStartupService::class.java))
      }
    }
  }
}
