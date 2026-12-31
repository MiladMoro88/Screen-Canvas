package com.sc.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import com.sc.R
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.SettingsSyncCoordinator
import com.sc.freecanvas.FreeCanvasDcfPackage
import com.sc.freecanvas.FreeCanvasPdfStorage
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class ExternalPdfPendingItem(
  val stagedFile: File,
  val displayName: String,
  val rawFileName: String,
  val storagePath: String?,
)

data class PendingExternalPdfChoice(
  val items: List<ExternalPdfPendingItem>,
  val summaryName: String,
)

data class PendingExternalXmlRestore(
  val fileName: String,
  val xmlText: String,
  val appliedCount: Int,
)

data class PendingExternalDcfImport(
  val packages: List<FreeCanvasDcfPackage>,
  val summaryName: String,
)

data class PendingExternalImageChoice(
  val uris: List<Uri>,
  val summaryName: String,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: DrawingRepository = DrawingRepository.getInstance(application)
  val freeCanvasRepository: FreeCanvasRepository = FreeCanvasRepository.getInstance(application)
  val waterCanvasRepository: WaterCanvasRepository = WaterCanvasRepository.getInstance(application)
  val uiState: StateFlow<DrawingUiState> = repository.state
  val freeCanvasUiState: StateFlow<FreeCanvasUiState> = freeCanvasRepository.state
  val waterCanvasUiState: StateFlow<WaterCanvasUiState> = waterCanvasRepository.state

  private val _pendingExternalPdfChoice = MutableStateFlow<PendingExternalPdfChoice?>(null)
  val pendingExternalPdfChoice: StateFlow<PendingExternalPdfChoice?> =
    _pendingExternalPdfChoice.asStateFlow()

  private val _pendingExternalXmlRestore = MutableStateFlow<PendingExternalXmlRestore?>(null)
  val pendingExternalXmlRestore: StateFlow<PendingExternalXmlRestore?> =
    _pendingExternalXmlRestore.asStateFlow()

  private val _pendingExternalDcfImport = MutableStateFlow<PendingExternalDcfImport?>(null)
  val pendingExternalDcfImport: StateFlow<PendingExternalDcfImport?> =
    _pendingExternalDcfImport.asStateFlow()

  private val _pendingExternalImageChoice = MutableStateFlow<PendingExternalImageChoice?>(null)
  val pendingExternalImageChoice: StateFlow<PendingExternalImageChoice?> =
    _pendingExternalImageChoice.asStateFlow()

  init {
    SettingsSyncCoordinator.bind(repository, freeCanvasRepository)
  }

  fun setOverlayDirection(direction: OverlayDirection) =
    repository.setOverlayDirection(direction)

  fun setHorizontalLeftToRight(ltr: Boolean) = repository.setHorizontalLeftToRight(ltr)

  fun setOverlaySize(size: OverlaySize) = repository.setOverlaySize(size)

  fun setOverlayTransparency(transparency: OverlayTransparency) =
    repository.setOverlayTransparency(transparency)

  fun setDoubleClickToCollapseEnabled(enabled: Boolean) =
    repository.setDoubleClickToCollapseEnabled(enabled)

  fun setAutoCollapseOverlayEnabled(enabled: Boolean) =
    repository.setAutoCollapseOverlayEnabled(enabled)

  fun setFastStartupEnabled(enabled: Boolean) = repository.setFastStartupEnabled(enabled)

  fun setAppLanguage(language: com.sc.drawing.AppLanguage) = repository.setAppLanguage(language)

  fun setAppBrushThickness(thicknessPx: Float) = repository.setAppBrushThickness(thicknessPx)

  fun setAppHighlightThickness(thicknessPx: Float) =
    repository.setAppHighlightThickness(thicknessPx)

  fun setAppHighlightOpacity(opacityPercent: Int) =
    repository.setAppHighlightOpacity(opacityPercent)

  fun setAppEraserThickness(thicknessPx: Float) =
    repository.setAppEraserThickness(thicknessPx)

  fun setPaletteColor(index: Int, color: Color) = repository.setPaletteColor(index, color)

  fun resetPaletteColor(index: Int) = repository.resetPaletteColor(index)

  fun selectColor(color: Color) = repository.selectColor(color)

  fun setHighlightPaletteColor(index: Int, color: Color) =
    repository.setHighlightPaletteColor(index, color)

  fun resetHighlightPaletteColor(index: Int) = repository.resetHighlightPaletteColor(index)

  fun selectHighlightColor(color: Color) = repository.selectHighlightColor(color)

  fun setStrokeEraserEnabled(enabled: Boolean) = repository.setStrokeEraserEnabled(enabled)

  fun setShapeAutoCorrectionEnabled(enabled: Boolean) =
    repository.setShapeAutoCorrectionEnabled(enabled)

  fun setAlignToEightAxisEnabled(enabled: Boolean) =
    repository.setAlignToEightAxisEnabled(enabled)

  fun setMathFunctionsDetection(enabled: Boolean) =
    repository.setMathFunctionsDetection(enabled)

  fun setScreenAlwaysOn(enabled: Boolean) = repository.setScreenAlwaysOn(enabled)

  fun setAutoHideTopBarInFreeCanvas(enabled: Boolean) =
    repository.setAutoHideTopBarInFreeCanvas(enabled)

  fun setRotateScreenIndependently(enabled: Boolean) =
    repository.setRotateScreenIndependently(enabled)

  fun setDisableBlur(enabled: Boolean) = repository.setDisableBlur(enabled)

  fun setEnhancedBlurEnabled(enabled: Boolean) = repository.setEnhancedBlurEnabled(enabled)

  fun setSyncSettingsEnabled(enabled: Boolean) {
    if (enabled) {
      SettingsSyncCoordinator.enableSyncOverridingOverlay(repository, freeCanvasRepository)
    } else {
      SettingsSyncCoordinator.disableSync(repository)
    }
  }

  fun unlockEasterEgg() = repository.unlockEasterEgg()

  fun setEasterEggEnabled(enabled: Boolean) = repository.setEasterEggEnabled(enabled)

  fun setEasterEggState(discovered: Boolean?, enabled: Boolean?) =
    repository.setEasterEggState(discovered, enabled)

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

  suspend fun stageIncomingPdfUris(context: Context, pdfUris: List<Uri>): Boolean {
    if (pdfUris.isEmpty()) return false
    val stagedItems =
      withContext(Dispatchers.IO) {
        clearPendingPdfStagingDir(context)
        val pendingDir = File(context.cacheDir, PDF_PENDING_CACHE_DIR).apply { mkdirs() }
        pdfUris.mapNotNull { uri ->
          val tempFile = File(pendingDir, "pending_${UUID.randomUUID()}.pdf")
          val copiedOk =
            runCatching {
              context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                  input.copyTo(output, bufferSize = 64 * 1024)
                  output.flush()
                }
              } ?: return@mapNotNull null
              tempFile.isFile && tempFile.length() >= 8L
            }.getOrDefault(false)
          if (!copiedOk) {
            runCatching { tempFile.delete() }
            return@mapNotNull null
          }
          val displayName =
            FreeCanvasPdfStorage.extractUriDisplayName(context, uri) ?: "PDF Document"
          val rawFileName =
            FreeCanvasPdfStorage.extractUriRawFileName(context, uri) ?: "$displayName.pdf"
          val storagePath = FreeCanvasPdfStorage.extractUriStoragePath(context, uri)
          ExternalPdfPendingItem(
            stagedFile = tempFile,
            displayName = displayName,
            rawFileName = rawFileName,
            storagePath = storagePath,
          )
        }
      }
    if (stagedItems.isEmpty()) {
      clearPendingPdfStagingDir(context)
      return false
    }
    val summary =
      if (stagedItems.size == 1) stagedItems.first().rawFileName
      else "${stagedItems.first().rawFileName} (+${stagedItems.size - 1})"
    _pendingExternalPdfChoice.value = PendingExternalPdfChoice(items = stagedItems, summaryName = summary)
    return true
  }

  fun dismissExternalPdfChoice(context: Context) {
    _pendingExternalPdfChoice.value = null
    clearPendingPdfStagingDir(context)
  }

  suspend fun chooseViewExternalPdf(context: Context): Boolean {
    val choice = _pendingExternalPdfChoice.value ?: return false
    _pendingExternalPdfChoice.value = null
    val first = choice.items.firstOrNull()
    if (first == null) {
      clearPendingPdfStagingDir(context)
      return false
    }
    return try {
      freeCanvasRepository.awaitInitialLoad()
      val opened =
        freeCanvasRepository.openStagedPdfInViewMode(
          context = context.applicationContext,
          stagedPdfFile = first.stagedFile,
          displayName = first.displayName,
          storagePath = first.storagePath,
        )
      opened
    } finally {
      clearPendingPdfStagingDir(context)
    }
  }

  suspend fun chooseEditExternalPdf(context: Context): Boolean {
    val choice = _pendingExternalPdfChoice.value ?: return false
    _pendingExternalPdfChoice.value = null
    return try {
      freeCanvasRepository.awaitInitialLoad()
      val imported =
        freeCanvasRepository.importPdfFilesFromStagedFiles(
          context = context.applicationContext,
          stagedItems = choice.items.map { it.stagedFile to it.displayName },
        )
      if (imported.isNotEmpty()) {
        val msg =
          if (imported.size == 1) {
            context.getString(R.string.free_canvas_imported_single_toast, imported.first().name)
          } else {
            context.getString(R.string.free_canvas_imported_multi_toast, imported.size)
          }
        freeCanvasRepository.showHudMessage(msg)
        true
      } else {
        false
      }
    } finally {
      clearPendingPdfStagingDir(context)
    }
  }

  fun stageExternalXmlRestore(fileName: String, xmlText: String, appliedCount: Int) {
    _pendingExternalXmlRestore.value = PendingExternalXmlRestore(fileName, xmlText, appliedCount)
  }

  fun consumeExternalXmlRestore(): PendingExternalXmlRestore? {
    val current = _pendingExternalXmlRestore.value
    _pendingExternalXmlRestore.value = null
    return current
  }

  fun dismissExternalXmlRestore() {
    _pendingExternalXmlRestore.value = null
  }

  fun stageExternalDcfImport(packages: List<FreeCanvasDcfPackage>, summaryName: String) {
    if (packages.isEmpty()) return
    _pendingExternalDcfImport.value = PendingExternalDcfImport(packages, summaryName)
  }

  fun consumeExternalDcfImport(): PendingExternalDcfImport? {
    val current = _pendingExternalDcfImport.value
    _pendingExternalDcfImport.value = null
    return current
  }

  fun dismissExternalDcfImport() {
    _pendingExternalDcfImport.value = null
  }

  fun stageExternalImageChoice(uris: List<Uri>, summaryName: String) {
    if (uris.isEmpty()) return
    _pendingExternalImageChoice.value = PendingExternalImageChoice(uris, summaryName)
  }

  fun consumeExternalImageChoice(): PendingExternalImageChoice? {
    val current = _pendingExternalImageChoice.value
    _pendingExternalImageChoice.value = null
    return current
  }

  fun dismissExternalImageChoice() {
    _pendingExternalImageChoice.value = null
  }

  fun cleanupTemporaryPdfCaches(context: Context) {
    _pendingExternalPdfChoice.value = null
    clearPendingPdfStagingDir(context)
    freeCanvasRepository.exitPdfViewMode(context)
  }

  private fun clearPendingPdfStagingDir(context: Context) {
    val dir = File(context.cacheDir, PDF_PENDING_CACHE_DIR)
    if (!dir.exists()) return
    dir.listFiles()?.forEach { runCatching { it.delete() } }
    runCatching { dir.delete() }
  }

  companion object {
    private const val PDF_PENDING_CACHE_DIR = "pdf_view_pending"
  }
}
