package com.sc.drawing

import com.sc.freecanvas.FreeCanvasRepository

/**
 * Coordinates live bidirectional sync of shared Overlay, Brush, Highlighter, Eraser,
 * and shape-tool settings between [DrawingRepository] (Overlay) and [FreeCanvasRepository]
 * when `syncSettingsEnabled` is turned on. Water Canvas remains completely isolated.
 */
object SettingsSyncCoordinator {
  @Synchronized
  fun bind(
    drawingRepository: DrawingRepository,
    freeCanvasRepository: FreeCanvasRepository,
  ) {
    drawingRepository.onSharedSettingsChanged = { snapshot ->
      if (drawingRepository.state.value.syncSettingsEnabled) {
        freeCanvasRepository.applySharedSettings(snapshot)
      }
    }
    freeCanvasRepository.onSharedSettingsChanged = { snapshot ->
      if (drawingRepository.state.value.syncSettingsEnabled) {
        drawingRepository.applySharedSettings(snapshot)
      }
    }
    if (drawingRepository.state.value.syncSettingsEnabled) {
      drawingRepository.applySharedSettings(freeCanvasRepository.sharedSettingsSnapshot())
    }
  }

  @Synchronized
  fun enableSyncOverridingOverlay(
    drawingRepository: DrawingRepository,
    freeCanvasRepository: FreeCanvasRepository,
  ) {
    bind(drawingRepository, freeCanvasRepository)
    val freeCanvasSnapshot = freeCanvasRepository.sharedSettingsSnapshot()
    drawingRepository.applySharedSettings(freeCanvasSnapshot)
    drawingRepository.setSyncSettingsEnabled(true)
  }

  @Synchronized
  fun disableSync(drawingRepository: DrawingRepository) {
    drawingRepository.setSyncSettingsEnabled(false)
  }
}
