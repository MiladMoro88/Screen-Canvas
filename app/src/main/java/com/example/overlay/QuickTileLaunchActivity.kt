package com.example.overlay

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Invisible zero-history trampoline used by [ScreenCanvasTileService] and the home-screen app
 * shortcut (`Launch Overlay`) to collapse system UI and start [OverlayDrawingService] immediately
 * without opening the main settings activity.
 */
class QuickTileLaunchActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    disableTransitions()

    if (Settings.canDrawOverlays(this)) {
      OverlayDrawingService.start(applicationContext)
    } else {
      val permIntent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:$packageName".toUri(),
          )
          .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      startActivity(permIntent)
    }

    finish()
    disableTransitions()
  }

  private fun disableTransitions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
      @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
  }

  companion object {
    const val ACTION_LAUNCH_OVERLAY_SHORTCUT = "com.example.ACTION_LAUNCH_OVERLAY_SHORTCUT"
  }
}
