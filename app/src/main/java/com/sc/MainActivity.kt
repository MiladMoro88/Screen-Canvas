package com.sc

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sc.drawing.DrawingRepository
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import com.sc.drawing.ShapeCorrector
import com.sc.freecanvas.readAndDecodeDcfPackageUri
import com.sc.overlay.OverlayDrawingService
import com.sc.overlay.OverlaySessionPositionMemory
import com.sc.ui.MainViewModel
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.theme.ScreenCanvasTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels()
  private var openFreeCanvasShortcutTrigger by mutableIntStateOf(0)
  private var openWaterCanvasShortcutTrigger by mutableIntStateOf(0)

  private fun consumeIncomingIntent(incoming: Intent?) {
    if (incoming == null) return
    if (incoming.action == ACTION_OPEN_FREE_CANVAS_SHORTCUT) {
      val systemDark =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
          Configuration.UI_MODE_NIGHT_YES
      viewModel.freeCanvasRepository.updateSystemDarkTheme(systemDark)
      viewModel.freeCanvasRepository.expediteInitialLoad()
      openFreeCanvasShortcutTrigger++
      incoming.action = Intent.ACTION_MAIN
      return
    }
    if (incoming.action == ACTION_OPEN_WATER_CANVAS_SHORTCUT) {
      val systemDark =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
          Configuration.UI_MODE_NIGHT_YES
      viewModel.waterCanvasRepository.updateSystemDarkTheme(systemDark)
      viewModel.waterCanvasRepository.ensureLoaded()
      openWaterCanvasShortcutTrigger++
      incoming.action = Intent.ACTION_MAIN
      return
    }

    val incomingType = incoming.type
    val incomingUris = extractIncomingDcfUris(incoming)
    if (incomingUris.isNotEmpty()) {
      incoming.action = Intent.ACTION_MAIN
      handleIncomingDocumentUris(incomingUris, incomingType)
    }
  }

  private fun isPdfUri(uri: Uri, intentMimeType: String?): Boolean {
    val resolverType = runCatching { contentResolver.getType(uri) }.getOrNull()
    if (
      resolverType.equals("application/pdf", ignoreCase = true) ||
        intentMimeType.equals("application/pdf", ignoreCase = true)
    ) {
      return true
    }
    val displayName =
      runCatching {
        contentResolver
          .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
      }.getOrNull()
    val nameCandidate = displayName ?: uri.lastPathSegment.orEmpty()
    if (nameCandidate.lowercase().endsWith(".pdf")) return true
    val magic =
      runCatching {
        contentResolver.openInputStream(uri)?.use { stream ->
          val header = ByteArray(4)
          val count = stream.read(header)
          if (count == 4) String(header, Charsets.ISO_8859_1) else null
        }
      }.getOrNull()
    return magic == "%PDF"
  }

  private fun handleIncomingDocumentUris(uris: List<Uri>, intentMimeType: String?) {
    val repo = viewModel.freeCanvasRepository
    lifecycleScope.launch {
      val (pdfUris, dcfUris) =
        withContext(Dispatchers.IO) {
          repo.awaitInitialLoad()
          uris.partition { uri -> isPdfUri(uri, intentMimeType) }
        }

      if (pdfUris.isNotEmpty()) {
        val stagedOk = viewModel.stageIncomingPdfUris(applicationContext, pdfUris)
        if (!stagedOk) {
          Toast.makeText(
            applicationContext,
            getString(R.string.free_canvas_import_pdf_failed_toast),
            Toast.LENGTH_SHORT,
          ).show()
        }
      }

      if (dcfUris.isNotEmpty()) {
        if (pdfUris.isEmpty()) {
          openFreeCanvasShortcutTrigger++
        }
        repo.setExternalImportLoading(true)
        try {
          val dcfPackages =
            withContext(Dispatchers.IO) {
              dcfUris.mapNotNull { uri -> readAndDecodeDcfPackageUri(applicationContext, uri) }
            }
          if (dcfPackages.isNotEmpty()) {
            repo.beginDcfPackageImport(
              context = applicationContext,
              packages = dcfPackages,
              openFirst = pdfUris.isEmpty(),
            )
          } else if (pdfUris.isEmpty()) {
            repo.showHudMessage(getString(R.string.free_canvas_import_failed_toast))
          }
        } finally {
          repo.setExternalImportLoading(false)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIncomingIntent(intent)
  }

  override fun onStop() {
    super.onStop()
    if (!isChangingConfigurations) {
      viewModel.freeCanvasRepository.pruneEmptyCanvasSavesOnAppStop()
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    if (!isChangingConfigurations) {
      OverlaySessionPositionMemory.freeCanvasSession.clear()
      viewModel.cleanupTemporaryPdfCaches(applicationContext)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      consumeIncomingIntent(intent)
    }
    enableEdgeToEdge()
    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      ScreenCanvasTheme(appLanguage = uiState.appLanguage) {
        val context = LocalContext.current
        val rootView = LocalView.current
        val isLandscape =
          LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        var hidePortraitStatusBar by remember { mutableStateOf(false) }
        var isWaterCanvasActive by remember { mutableStateOf(false) }
        val shouldHideStatusBar = isLandscape || hidePortraitStatusBar
        val statusBarsTopPx = WindowInsets.statusBars.getTop(LocalDensity.current)
        var lastStatusBarVisible by remember { mutableStateOf(!shouldHideStatusBar) }
        LaunchedEffect(shouldHideStatusBar, statusBarsTopPx) {
          val visibleNow =
            ViewCompat.getRootWindowInsets(rootView)
              ?.isVisible(WindowInsetsCompat.Type.statusBars())
              ?: (statusBarsTopPx > 0)
          if (shouldHideStatusBar && !lastStatusBarVisible && visibleNow) {
            viewModel.freeCanvasRepository.onExternalSystemBarReveal()
          }
          lastStatusBarVisible = visibleNow
        }
        DisposableEffect(shouldHideStatusBar, rootView) {
          val decorView = window.decorView
          @Suppress("DEPRECATION")
          var lastDecorSysUiVis = decorView.systemUiVisibility
          @Suppress("DEPRECATION")
          decorView.setOnSystemUiVisibilityChangeListener { visibility ->
            val wasFullscreen = (lastDecorSysUiVis and View.SYSTEM_UI_FLAG_FULLSCREEN) != 0
            val isFullscreen = (visibility and View.SYSTEM_UI_FLAG_FULLSCREEN) != 0
            lastDecorSysUiVis = visibility
            if (shouldHideStatusBar && wasFullscreen && !isFullscreen) {
              viewModel.freeCanvasRepository.onExternalSystemBarReveal()
            }
          }
          val controller =
            runCatching { WindowCompat.getInsetsController(window, rootView) }.getOrNull()
          if (controller != null) {
            runCatching {
              controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
              if (shouldHideStatusBar) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
              } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
              }
            }
          }
          onDispose {
            @Suppress("DEPRECATION")
            decorView.setOnSystemUiVisibilityChangeListener(null)
            if (shouldHideStatusBar && controller != null) {
              runCatching { controller.show(WindowInsetsCompat.Type.statusBars()) }
            }
          }
        }
        val lifecycleOwner = LocalLifecycleOwner.current
        val pendingExternalPdfChoice by
          viewModel.pendingExternalPdfChoice.collectAsStateWithLifecycle()

        DisposableEffect(uiState.screenAlwaysOn) {
          if (uiState.screenAlwaysOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
          onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
        }

        LaunchedEffect(uiState.fastStartupEnabled) {
          if (uiState.fastStartupEnabled) {
            FastStartupService.start(applicationContext)
          } else {
            FastStartupService.stop(applicationContext)
          }
        }

        val sensorRotationActive = uiState.rotateScreenIndependently && !isWaterCanvasActive
        DisposableEffect(sensorRotationActive, context, lifecycleOwner) {
          if (!sensorRotationActive) {
            if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
              requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            onDispose {}
          } else {
            val sensorManager =
              context.getSystemService(SENSOR_SERVICE) as? SensorManager
            val rotationSensor =
              sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var currentTarget: Int? = null
            var pendingTarget: Int? = null
            var pendingSinceMs = 0L
            var isSensorRegistered = false
            var isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            var systemAutoRotateOn =
              runCatching {
                Settings.System.getInt(
                  context.contentResolver,
                  Settings.System.ACCELEROMETER_ROTATION,
                  0,
                ) == 1
              }.getOrDefault(false)

            val listener =
              object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                  if (systemAutoRotateOn) return
                  val values = event?.values ?: return
                  if (values.size < 3) return
                  val nextTarget =
                    classifySensorOrientation(
                      x = values[0],
                      y = values[1],
                      z = values[2],
                      currentOrientation = currentTarget,
                    ) ?: return
                  val now = SystemClock.elapsedRealtime()
                  if (nextTarget == currentTarget) {
                    pendingTarget = null
                    return
                  }
                  if (pendingTarget != nextTarget) {
                    pendingTarget = nextTarget
                    pendingSinceMs = now
                  } else if (now - pendingSinceMs >= 160L) {
                    currentTarget = nextTarget
                    pendingTarget = null
                    if (requestedOrientation != nextTarget) {
                      requestedOrientation = nextTarget
                    }
                  }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
              }

            fun resetTargetsFromConfig() {
              currentTarget =
                if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                  ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                } else {
                  ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
              pendingTarget = null
              pendingSinceMs = 0L
            }

            fun syncSensorBinding() {
              systemAutoRotateOn =
                runCatching {
                  Settings.System.getInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    0,
                  ) == 1
                }.getOrDefault(false)
              val shouldListen = isResumed && !systemAutoRotateOn && sensorManager != null && rotationSensor != null
              if (shouldListen && !isSensorRegistered) {
                resetTargetsFromConfig()
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                isSensorRegistered = true
              } else if (!shouldListen && isSensorRegistered) {
                sensorManager?.unregisterListener(listener)
                isSensorRegistered = false
                pendingTarget = null
              }
              if (systemAutoRotateOn && requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
              }
            }

            val autoRotateObserver =
              object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                  syncSensorBinding()
                }
              }
            runCatching {
              context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
                false,
                autoRotateObserver,
              )
            }

            val lifecycleObserver =
              LifecycleEventObserver { _, event ->
                when (event) {
                  Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    // Force fresh registration after refocus so repeated backgrounding never drops events.
                    if (isSensorRegistered) {
                      sensorManager?.unregisterListener(listener)
                      isSensorRegistered = false
                    }
                    syncSensorBinding()
                  }
                  Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    syncSensorBinding()
                  }
                  else -> Unit
                }
              }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            syncSensorBinding()

            onDispose {
              lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
              runCatching { context.contentResolver.unregisterContentObserver(autoRotateObserver) }
              if (isSensorRegistered) {
                sensorManager?.unregisterListener(listener)
                isSensorRegistered = false
              }
              requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
          }
        }

        var hasOverlayPermission by remember {
          mutableStateOf(Settings.canDrawOverlays(context))
        }

        LaunchedEffect(Unit) {
          // Wait until initial window SurfaceSyncGroup transactions (#0/#1) settle before
          // warming drawing & Free Canvas helpers off the main thread.
          delay(450)
          withContext(Dispatchers.Default) {
            runCatching {
              GestureFingerGroup.entries.forEach { GestureTrigger.forGroup(it) }
              ShapeCorrector
              com.sc.drawing.StrokeEraseHelper
              com.sc.freecanvas.FreeCanvasGestureDefaults.defaultBindings
              viewModel.freeCanvasRepository.expediteInitialLoad()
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
          onToggleDoubleClickToCollapse = viewModel::setDoubleClickToCollapseEnabled,
          onToggleAutoCollapseOverlay = viewModel::setAutoCollapseOverlayEnabled,
          onBrushSizeChange = viewModel::setAppBrushThickness,
          onHighlightSizeChange = viewModel::setAppHighlightThickness,
          onHighlightOpacityChange = viewModel::setAppHighlightOpacity,
          onEraserSizeChange = viewModel::setAppEraserThickness,
          onUpdatePaletteColor = viewModel::setPaletteColor,
          onResetPaletteColor = viewModel::resetPaletteColor,
          onUpdateHighlightPaletteColor = viewModel::setHighlightPaletteColor,
          onResetHighlightPaletteColor = viewModel::resetHighlightPaletteColor,
          onSelectOverlayColor = viewModel::selectColor,
          onSelectOverlayHighlightColor = viewModel::selectHighlightColor,
          onToggleStrokeEraser = viewModel::setStrokeEraserEnabled,
          onToggleShapeAutoCorrection = viewModel::setShapeAutoCorrectionEnabled,
          onToggleAlignToEightAxis = viewModel::setAlignToEightAxisEnabled,
          onToggleScreenAlwaysOn = viewModel::setScreenAlwaysOn,
          onToggleAutoHideTopBarInFreeCanvas = viewModel::setAutoHideTopBarInFreeCanvas,
          onToggleRotateScreenIndependently = viewModel::setRotateScreenIndependently,
          onToggleDisableBlur = viewModel::setDisableBlur,
          onToggleEnhancedBlur = viewModel::setEnhancedBlurEnabled,
          onToggleFastStartup = viewModel::setFastStartupEnabled,
          onSelectAppLanguage = viewModel::setAppLanguage,
          onSetSyncSettingsEnabled = viewModel::setSyncSettingsEnabled,
          onUnlockEasterEgg = viewModel::unlockEasterEgg,
          onToggleEasterEgg = viewModel::setEasterEggEnabled,
          onForgetEasterEgg = viewModel::forgetEasterEgg,
          onSaveGestureBindings = viewModel::setGestureBindings,
          onResetAllSettings = viewModel::resetAllSettings,
          onStopActiveOverlay = stopActiveOverlayIfRunning,
          onCloseApp = { finish() },
          onHidePortraitStatusBarChanged = { hidePortraitStatusBar = it },
          onWaterCanvasActiveChanged = { isWaterCanvasActive = it },
          openFreeCanvasShortcutTrigger = openFreeCanvasShortcutTrigger,
          openWaterCanvasShortcutTrigger = openWaterCanvasShortcutTrigger,
          pendingExternalPdfChoice = pendingExternalPdfChoice,
          onDismissExternalPdfChoice = { viewModel.dismissExternalPdfChoice(applicationContext) },
          onChooseViewExternalPdf = {
            lifecycleScope.launch {
              val repo = viewModel.freeCanvasRepository
              repo.setExternalImportLoading(true)
              val opened =
                try {
                  viewModel.chooseViewExternalPdf(applicationContext)
                } finally {
                  repo.setExternalImportLoading(false)
                }
              if (opened) {
                openFreeCanvasShortcutTrigger++
              } else {
                Toast.makeText(
                  applicationContext,
                  getString(R.string.free_canvas_import_pdf_failed_toast),
                  Toast.LENGTH_SHORT,
                ).show()
              }
            }
          },
          onChooseEditExternalPdf = {
            lifecycleScope.launch {
              val repo = viewModel.freeCanvasRepository
              repo.setExternalImportLoading(true)
              val importedOk =
                try {
                  viewModel.chooseEditExternalPdf(applicationContext)
                } finally {
                  repo.setExternalImportLoading(false)
                }
              if (importedOk) {
                openFreeCanvasShortcutTrigger++
              } else {
                Toast.makeText(
                  applicationContext,
                  getString(R.string.free_canvas_import_pdf_failed_toast),
                  Toast.LENGTH_SHORT,
                ).show()
              }
            }
          },
          freeCanvasRepository = viewModel.freeCanvasRepository,
          waterCanvasRepository = viewModel.waterCanvasRepository,
        )
      }
    }
  }

  companion object {
    const val ACTION_OPEN_FREE_CANVAS_SHORTCUT = "com.sc.ACTION_OPEN_FREE_CANVAS_SHORTCUT"
    const val ACTION_OPEN_WATER_CANVAS_SHORTCUT = "com.sc.ACTION_OPEN_WATER_CANVAS_SHORTCUT"

    internal fun classifySensorOrientation(
      x: Float,
      y: Float,
      z: Float,
      currentOrientation: Int?,
    ): Int? {
      val g = kotlin.math.sqrt(x * x + y * y + z * z)
      if (g < 2.0f) return currentOrientation
      // Ignore sensor noise when phone is lying nearly flat
      if (kotlin.math.abs(z) / g > 0.80f) return currentOrientation

      val absX = kotlin.math.abs(x)
      val absY = kotlin.math.abs(y)
      val isPortraitNow =
        currentOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || currentOrientation == null
      val isLandscapeNow =
        currentOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
          currentOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE

      return when {
        isPortraitNow -> {
          if (absX > absY * 1.45f && absX > 3.5f) {
            if (x > 0f) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
          } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
          }
        }
        isLandscapeNow -> {
          when {
            y > 3.0f && absY > absX * 1.45f -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            absX > 5.5f && absX > absY * 1.25f ->
              if (x > 0f) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
              else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            else -> currentOrientation
          }
        }
        else -> currentOrientation
      }
    }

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
