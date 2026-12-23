package com.sc

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.sc.drawing.DrawingRepository
import com.sc.freecanvas.FreeCanvasRepository

/**
 * Lightweight keep-alive service controlled by the Fast Startup setting.
 * Keeps repositories initialized in memory so Screen Canvas opens faster when relaunched.
 */
class FastStartupService : Service() {

  override fun onCreate() {
    super.onCreate()
    runCatching {
      DrawingRepository.getInstance(applicationContext)
      FreeCanvasRepository.getInstance(applicationContext).expediteInitialLoad()
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    runCatching {
      DrawingRepository.getInstance(applicationContext)
      FreeCanvasRepository.getInstance(applicationContext).expediteInitialLoad()
    }
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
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
