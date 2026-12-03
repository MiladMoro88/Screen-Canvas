package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.drawing.DrawingRepository
import com.example.drawing.GestureFingerGroup
import com.example.drawing.GestureTrigger
import com.example.drawing.ShapeCorrector
import com.example.freecanvas.readAndDecodeDcfUri
import com.example.overlay.OverlayDrawingService
import com.example.ui.MainViewModel
import com.example.ui.ScreenCanvasScreen
import com.example.ui.theme.ScreenCanvasTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels()
  private var openFreeCanvasShortcutTrigger by mutableIntStateOf(0)

  private fun consumeIncomingIntent(incoming: Intent?) {
    if (incoming == null) return
    if (incoming.action == ACTION_OPEN_FREE_CANVAS_SHORTCUT) {
      openFreeCanvasShortcutTrigger++
      incoming.action = Intent.ACTION_MAIN
      return
    }

    val dcfUris = extractIncomingDcfUris(incoming)
    if (dcfUris.isNotEmpty()) {
      incoming.action = Intent.ACTION_MAIN
      handleIncomingDcfUris(dcfUris)
    }
  }

  private fun handleIncomingDcfUris(uris: List<Uri>) {
    lifecycleScope.launch {
      val repo = viewModel.freeCanvasRepository
      val payloads =
        withContext(Dispatchers.IO) {
          repo.awaitInitialLoad()
          uris.mapNotNull { uri -> readAndDecodeDcfUri(applicationContext, uri) }
        }
      if (payloads.isNotEmpty()) {
        val imported = repo.importSaveSlots(payloads, openFirst = true)
        openFreeCanvasShortcutTrigger++
        val toastText =
          if (imported.size == 1) {
            getString(R.string.free_canvas_imported_single_toast, imported.first().name)
          } else {
            getString(R.string.free_canvas_imported_multi_toast, imported.size)
          }
        repo.showHudMessage(toastText)
      } else {
        Toast.makeText(
          applicationContext,
          R.string.free_canvas_import_failed_toast,
          Toast.LENGTH_SHORT,
        ).show()
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIncomingIntent(intent)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      consumeIncomingIntent(intent)
    }
    enableEdgeToEdge()
    setContent {
      ScreenCanvasTheme {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val freeCanvasUiState by viewModel.freeCanvasUiState.collectAsStateWithLifecycle()
        val waterCanvasUiState by viewModel.waterCanvasUiState.collectAsStateWithLifecycle()

        var hasOverlayPermission by remember {
          mutableStateOf(Settings.canDrawOverlays(context))
        }

        LaunchedEffect(Unit) {
          // Wait until initial window SurfaceSyncGroup transactions (#0/#1) settle before
          // warming overlay-only helpers off the main thread.
          delay(1200)
          withContext(Dispatchers.Default) {
            runCatching {
              GestureFingerGroup.entries.forEach { GestureTrigger.forGroup(it) }
              ShapeCorrector
            }
          }
        }

        val overlayPermissionLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
          ) {
            hasOverlayPermission = Settings.canDrawOverlays(context)
            if (hasOverlayPermission) {
              OverlayDrawingService.start(context)
            }
          }

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              hasOverlayPermission = Settings.canDrawOverlays(context)
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val requestOverlayPermission = remember(context) {
          {
            val intent =
              Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                "package:${context.packageName}".toUri(),
              )
            overlayPermissionLauncher.launch(intent)
          }
        }

        val toggleOverlay =
          remember(context, uiState.isOverlayActive, hasOverlayPermission, requestOverlayPermission) {
            {
              if (uiState.isOverlayActive) {
                OverlayDrawingService.stop(context)
              } else if (hasOverlayPermission || Settings.canDrawOverlays(context)) {
                OverlayDrawingService.start(context)
              } else {
                requestOverlayPermission()
              }
            }
          }

        val stopActiveOverlayIfRunning = remember(context) {
          {
            if (DrawingRepository.getInstance(context).state.value.isOverlayActive) {
              OverlayDrawingService.stop(context)
            }
          }
        }

        ScreenCanvasScreen(
          uiState = uiState,
          hasOverlayPermission = hasOverlayPermission,
          onRequestOverlayPermission = requestOverlayPermission,
          onToggleOverlay = toggleOverlay,
          onSelectDirection = viewModel::setOverlayDirection,
          onToggleHorizontalLtr = viewModel::setHorizontalLeftToRight,
          onSelectSize = viewModel::setOverlaySize,
          onSelectTransparency = viewModel::setOverlayTransparency,
          onBrushSizeChange = viewModel::setAppBrushThickness,
          onHighlightSizeChange = viewModel::setAppHighlightThickness,
          onHighlightOpacityChange = viewModel::setAppHighlightOpacity,
          onEraserSizeChange = viewModel::setAppEraserThickness,
          onUpdatePaletteColor = viewModel::setPaletteColor,
          onResetPaletteColor = viewModel::resetPaletteColor,
          onUpdateHighlightPaletteColor = viewModel::setHighlightPaletteColor,
          onResetHighlightPaletteColor = viewModel::resetHighlightPaletteColor,
          onToggleStrokeEraser = viewModel::setStrokeEraserEnabled,
          onToggleShapeAutoCorrection = viewModel::setShapeAutoCorrectionEnabled,
          onToggleDisableBlur = viewModel::setDisableBlur,
          onUnlockEasterEgg = viewModel::unlockEasterEgg,
          onToggleEasterEgg = viewModel::setEasterEggEnabled,
          onForgetEasterEgg = viewModel::forgetEasterEgg,
          onSaveGestureBindings = viewModel::setGestureBindings,
          onResetAllSettings = viewModel::resetAllSettings,
          onStopActiveOverlay = stopActiveOverlayIfRunning,
          openFreeCanvasShortcutTrigger = openFreeCanvasShortcutTrigger,
          freeCanvasUiState = freeCanvasUiState,
          freeCanvasRepository = viewModel.freeCanvasRepository,
          waterCanvasUiState = waterCanvasUiState,
          waterCanvasRepository = viewModel.waterCanvasRepository,
        )
      }
    }
  }

  companion object {
    const val ACTION_OPEN_FREE_CANVAS_SHORTCUT = "com.example.ACTION_OPEN_FREE_CANVAS_SHORTCUT"

    internal fun extractIncomingDcfUris(incoming: Intent?): List<Uri> {
      if (incoming == null) return emptyList()
      val collected = LinkedHashSet<Uri>()
      when (incoming.action) {
        Intent.ACTION_SEND -> {
          IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)?.let {
            collected.add(it)
          }
          incoming.data?.let { collected.add(it) }
        }
        Intent.ACTION_SEND_MULTIPLE -> {
          IntentCompat.getParcelableArrayListExtra(
            incoming,
            Intent.EXTRA_STREAM,
            Uri::class.java,
          )?.forEach { collected.add(it) }
        }
        Intent.ACTION_VIEW -> {
          incoming.data?.let { collected.add(it) }
        }
      }
      incoming.clipData?.let { clip ->
        for (i in 0 until clip.itemCount) {
          clip.getItemAt(i)?.uri?.let { collected.add(it) }
        }
      }
      return collected.toList()
    }
  }
}
