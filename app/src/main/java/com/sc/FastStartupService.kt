package com.sc

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.sc.drawing.DrawingRepository
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight keep-alive service controlled by the Fast Startup setting.
 * Keeps repositories initialized and pre-warms compact square PDF save thumbnails in memory/disk
 * so Screen Canvas opens faster when relaunched.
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
            freeRepo.awaitInitialLoad()
            val pdfSlots =
              freeRepo.state.value.saveSlots
                .filter { it.isPdfDocument }
                .take(MAX_PREWARMED_PDF_THUMBNAILS)
            for (slot in pdfSlots) {
              if (!isActive) break
              val pdfDoc =
                FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
                  ?: continue
              FreeCanvasPdfBitmapCache.renderPdfPage1ThumbnailSync(applicationContext, pdfDoc)
            }
          }
        }
    }
  }

  companion object {
    private const val MAX_PREWARMED_PDF_THUMBNAILS = 12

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
