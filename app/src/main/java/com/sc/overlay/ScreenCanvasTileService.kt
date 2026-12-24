package com.sc.overlay

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.net.toUri
import com.sc.R
import com.sc.drawing.AppLanguage
import com.sc.drawing.DrawingRepository
import com.sc.ui.theme.createLocalizedContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ScreenCanvasTileService : TileService() {

  private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var stateJob: Job? = null

  override fun onStartListening() {
    super.onStartListening()
    syncTileState()
    stateJob?.cancel()
    val repo = DrawingRepository.getInstance(applicationContext)
    stateJob =
      tileScope.launch {
        repo.state
          .map { it.isOverlayActive to it.appLanguage }
          .distinctUntilChanged()
          .collect { (active, language) ->
            updateTileVisuals(
              active = Settings.canDrawOverlays(this@ScreenCanvasTileService) && active,
              language = language,
            )
          }
      }
  }

  override fun onStopListening() {
    stateJob?.cancel()
    stateJob = null
    super.onStopListening()
  }

  override fun onDestroy() {
    stateJob?.cancel()
    tileScope.cancel()
    super.onDestroy()
  }

  override fun onTileAdded() {
    super.onTileAdded()
    syncTileState()
  }

  override fun onClick() {
    super.onClick()
    if (isLocked) {
      unlockAndRun { handleTileTap() }
    } else {
      handleTileTap()
    }
  }

  internal fun handleTileTap() {
    val repo = DrawingRepository.getInstance(applicationContext)
    if (!Settings.canDrawOverlays(this)) {
      val permIntent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:$packageName".toUri(),
          )
          .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      launchAndCollapse(permIntent)
      updateTileVisuals(active = false)
      return
    }

    if (repo.state.value.isOverlayActive) {
      OverlayDrawingService.stop(applicationContext)
      updateTileVisuals(active = false)
    } else {
      val launchIntent =
        Intent(this, QuickTileLaunchActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
      updateTileVisuals(active = true)
      launchAndCollapse(launchIntent)
    }
  }

  internal fun syncTileState() {
    val repo = DrawingRepository.getInstance(applicationContext)
    val state = repo.state.value
    val isActive = Settings.canDrawOverlays(this) && state.isOverlayActive
    updateTileVisuals(active = isActive, language = state.appLanguage)
  }

  private fun updateTileVisuals(
    active: Boolean,
    language: AppLanguage = DrawingRepository.getInstance(applicationContext).state.value.appLanguage,
  ) {
    val tile = qsTile ?: return
    val localizedCtx = createLocalizedContext(this, language)
    val appTitle = localizedCtx.getString(R.string.app_name)
    tile.label = appTitle
    tile.contentDescription = appTitle
    tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_brush)
    tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      tile.subtitle =
        localizedCtx.getString(if (active) R.string.qs_tile_active else R.string.qs_tile_inactive)
    }
    tile.updateTile()
  }

  @SuppressLint("StartActivityAndCollapseDeprecated")
  private fun launchAndCollapse(intent: Intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val pendingIntent =
        PendingIntent.getActivity(
          this,
          0,
          intent,
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
      startActivityAndCollapse(pendingIntent)
    } else {
      @Suppress("DEPRECATION") startActivityAndCollapse(intent)
    }
  }

  companion object {
    fun requestTileSync(context: Context) {
      runCatching {
        requestListeningState(
          context.applicationContext,
          ComponentName(context.applicationContext, ScreenCanvasTileService::class.java),
        )
      }
    }
  }
}
