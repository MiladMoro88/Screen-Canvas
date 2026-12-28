package com.sc

import android.app.Service
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Ultra-lightweight lazy background cache service controlled by the Fast Startup setting.
 * Defers work to a low-priority background thread after an idle window so it never competes with
 * active UI rendering or cold launch frames. Validates cache version metadata and warms only core
 * Main Menu GUI assets (theme schemes and core vector icons/drawables).
 *
 * Uses [START_NOT_STICKY] so Android is never forced to wastefully respawn the process after
 * inactivity kills; cold starts after an OS kill stay fast via the disk-backed save index cache
 * (`FreeCanvasSaveIndexCache`) and ART startup profiling via `Activity.reportFullyDrawn()`.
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
      return START_NOT_STICKY
    }
    warmUpLightweightCaches()
    return START_NOT_STICKY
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
    if (prewarmJob?.isActive == true) return
    val appCtx = applicationContext
    prewarmJob =
      serviceScope.launch {
        runCatching {
          Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
          // Yield to active launch/UI frames so caching never introduces foreground stutter.
          delay(LAZY_PREWARM_DELAY_MS)
          if (!isActive) return@launch

          // 1. Always validate version metadata first so stale caches from a prior version purge.
          val validation = AppCacheManager.validateAndPrepare(appCtx)
          if (!validation.invalidated && !AppCacheManager.shouldRunFastStartupPrewarm()) {
            return@launch
          }

          // 2. Warm only lightweight Main Menu GUI assets (theme schemes & core vector icons).
          // Repositories, custom fonts, PDF thumbnails, and canvas draw pipelines stay lazy until
          // actually needed by the user.
          if (isActive) {
            runCatching { AppCacheManager.warmMainMenuAndGuiCache(appCtx) }
          }

          if (isActive) {
            AppCacheManager.recordFastStartupPrewarmCompleted(appCtx)
          }
        }
      }
  }

  companion object {
    internal const val MAX_PREWARMED_PDF_THUMBNAILS = 0
    internal const val MAX_PREWARMED_IMPORTED_FONTS = 0
    internal const val LAZY_PREWARM_DELAY_MS = 350L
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
