package com.sc.ui

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: DrawingRepository = DrawingRepository.getInstance(application)
  val freeCanvasRepository: FreeCanvasRepository = FreeCanvasRepository.getInstance(application)
  val waterCanvasRepository: WaterCanvasRepository = WaterCanvasRepository.getInstance(application)
  val uiState: StateFlow<DrawingUiState> = repository.state
  val freeCanvasUiState: StateFlow<FreeCanvasUiState> = freeCanvasRepository.state
  val waterCanvasUiState: StateFlow<WaterCanvasUiState> = waterCanvasRepository.state

  fun setOverlayDirection(direction: OverlayDirection) =
    repository.setOverlayDirection(direction)

  fun setHorizontalLeftToRight(ltr: Boolean) = repository.setHorizontalLeftToRight(ltr)

  fun setOverlaySize(size: OverlaySize) = repository.setOverlaySize(size)

  fun setOverlayTransparency(transparency: OverlayTransparency) =
    repository.setOverlayTransparency(transparency)

  fun setAppBrushThickness(thicknessPx: Float) = repository.setAppBrushThickness(thicknessPx)

  fun setAppHighlightThickness(thicknessPx: Float) =
    repository.setAppHighlightThickness(thicknessPx)

  fun setAppHighlightOpacity(opacityPercent: Int) =
    repository.setAppHighlightOpacity(opacityPercent)

  fun setAppEraserThickness(thicknessPx: Float) =
    repository.setAppEraserThickness(thicknessPx)

  fun setPaletteColor(index: Int, color: Color) = repository.setPaletteColor(index, color)

  fun resetPaletteColor(index: Int) = repository.resetPaletteColor(index)

  fun setHighlightPaletteColor(index: Int, color: Color) =
    repository.setHighlightPaletteColor(index, color)

  fun resetHighlightPaletteColor(index: Int) = repository.resetHighlightPaletteColor(index)

  fun setStrokeEraserEnabled(enabled: Boolean) = repository.setStrokeEraserEnabled(enabled)

  fun setShapeAutoCorrectionEnabled(enabled: Boolean) =
    repository.setShapeAutoCorrectionEnabled(enabled)

  fun setAlignToEightAxisEnabled(enabled: Boolean) =
    repository.setAlignToEightAxisEnabled(enabled)

  fun setScreenAlwaysOn(enabled: Boolean) = repository.setScreenAlwaysOn(enabled)

  fun setDisableBlur(enabled: Boolean) = repository.setDisableBlur(enabled)

  fun unlockEasterEgg() = repository.unlockEasterEgg()

  fun setEasterEggEnabled(enabled: Boolean) = repository.setEasterEggEnabled(enabled)

  fun forgetEasterEgg() {
    repository.forgetEasterEgg()
    waterCanvasRepository.forgetAndResetProgress()
  }

  fun setGestureBindings(bindings: Map<GestureTrigger, GestureAction>) =
    repository.setGestureBindings(bindings)

  fun resetAllSettings() {
    repository.resetAllSettings()
    freeCanvasRepository.resetAllSettings()
  }
}
