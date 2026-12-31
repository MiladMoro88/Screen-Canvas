package com.sc

import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Display
import android.view.Surface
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
import androidx.compose.runtime.withFrameNanos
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
import com.sc.freecanvas.FreeCanvasImageStorage
import com.sc.freecanvas.readAndDecodeDcfPackageUri
import com.sc.overlay.OverlayDrawingService
import com.sc.overlay.OverlaySessionPositionMemory
import com.sc.ui.AppDropParser
import com.sc.ui.MainViewModel
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.parseAndValidateSettingsXml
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
      val batch =
        withContext(Dispatchers.IO) {
          repo.awaitInitialLoad()
          AppDropParser.parseUris(
            context = applicationContext,
            uris = uris,
            mimeHints = if (!intentMimeType.isNullOrBlank()) listOf(intentMimeType) else emptyList(),
          )
        }

      var handledAny = false

      // 1. PDFs (existing behavior: View-Only vs Import to Edit)
      val pdfUris = batch.pdfItems.map { it.uri }
      if (pdfUris.isNotEmpty()) {
        handledAny = true
        val stagedOk = viewModel.stageIncomingPdfUris(applicationContext, pdfUris)
        if (!stagedOk) {
          Toast.makeText(
            applicationContext,
            getString(R.string.free_canvas_import_pdf_failed_toast),
            Toast.LENGTH_SHORT,
          ).show()
        }
      }

      // 2. Settings XML (validate first, then ask user via slide-up confirmation popup)
      val xmlItem = batch.settingsXmlItems.firstOrNull()
      if (xmlItem != null) {
        handledAny = true
        val xmlValidation =
          withContext(Dispatchers.IO) {
            val xmlText =
              runCatching {
                contentResolver.openInputStream(xmlItem.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                  it.readText()
                }
              }.getOrNull()
            if (xmlText.isNullOrBlank()) {
              null
            } else {
              val parsed = parseAndValidateSettingsXml(xmlText)
              if (parsed.appliedCount > 0) {
                Triple(xmlItem.displayName, xmlText, parsed.appliedCount)
              } else {
                null
              }
            }
          }
        if (xmlValidation != null) {
          viewModel.stageExternalXmlRestore(
            fileName = xmlValidation.first,
            xmlText = xmlValidation.second,
            appliedCount = xmlValidation.third,
          )
        } else {
          Toast.makeText(
            applicationContext,
            getString(R.string.settings_import_invalid_xml_toast),
            Toast.LENGTH_SHORT,
          ).show()
        }
      }

      // 3. DCF & ZIP (ZIP accepted when internal DCF structure validates, ask before importing)
      val dcfCandidates = batch.dcfItems
      if (dcfCandidates.isNotEmpty()) {
        handledAny = true
        val dcfPackages =
          withContext(Dispatchers.IO) {
            dcfCandidates.mapNotNull { item ->
              readAndDecodeDcfPackageUri(applicationContext, item.uri)
            }
          }
        if (dcfPackages.isNotEmpty()) {
          val summaryName =
            if (dcfPackages.size == 1) {
              dcfCandidates.firstOrNull()?.displayName
                ?: dcfPackages.first().payloads.firstOrNull()?.name
                ?: "canvas.dcf"
            } else {
              "${dcfPackages.size} canvas packages"
            }
          viewModel.stageExternalDcfImport(dcfPackages, summaryName)
        } else {
          Toast.makeText(
            applicationContext,
            getString(R.string.free_canvas_import_failed_toast),
            Toast.LENGTH_SHORT,
          ).show()
        }
      }

      // 4. Images (ask user to create Infinite or Paged canvas and place the image there)
      val imageItems = batch.imageItems
      if (imageItems.isNotEmpty()) {
        handledAny = true
        val summaryName =
          if (imageItems.size == 1) {
            imageItems.first().displayName
          } else {
            "${imageItems.size} images"
          }
        viewModel.stageExternalImageChoice(imageItems.map { it.uri }, summaryName)
      }

      if (!handledAny && batch.unsupportedItems.isNotEmpty()) {
        Toast.makeText(
          applicationContext,
          getString(R.string.free_canvas_import_failed_toast),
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

  private var lastFastStartupEnabled: Boolean = false

  override fun onStop() {
    super.onStop()
    if (!isChangingConfigurations) {
      viewModel.freeCanvasRepository.pruneEmptyCanvasSavesOnAppStop()
      AppCacheManager.trimHeavyMemoryForBackground(
        context = applicationContext,
        keepLightweightWarmCache = lastFastStartupEnabled,
      )
      if (lastFastStartupEnabled) {
        FastStartupService.notifyAppBackgrounded(applicationContext)
      }
    }
  }

  @Suppress("DEPRECATION")
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
        AppCacheManager.trimHeavyMemoryForBackground(
          context = applicationContext,
          keepLightweightWarmCache = false,
        )
      }
      level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
        AppCacheManager.trimHeavyMemoryForBackground(
          context = applicationContext,
          keepLightweightWarmCache = lastFastStartupEnabled,
        )
      }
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
    lifecycleScope.launch(Dispatchers.IO) {
      AppCacheManager.warmMainMenuAndGuiCache(applicationContext)
    }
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
        val pendingExternalXmlRestore by
          viewModel.pendingExternalXmlRestore.collectAsStateWithLifecycle()
        val pendingExternalDcfImport by
          viewModel.pendingExternalDcfImport.collectAsStateWithLifecycle()
        val pendingExternalImageChoice by
          viewModel.pendingExternalImageChoice.collectAsStateWithLifecycle()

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
          lastFastStartupEnabled = uiState.fastStartupEnabled
          if (uiState.fastStartupEnabled) {
            FastStartupService.start(applicationContext)
          } else {
            FastStartupService.stop(applicationContext)
          }
        }

        // Per Android App Startup docs, reportFullyDrawn() lets ART profile & AOT-compile hot
        // startup paths so cold starts stay fast even after the OS kills the app during inactivity.
        LaunchedEffect(Unit) {
          withFrameNanos {
            runCatching { reportFullyDrawn() }
          }
        }

        val sensorRotationActive = uiState.rotateScreenIndependently && !isWaterCanvasActive
        // Key strictly on sensorRotationActive + lifecycleOwner (NOT LocalContext.current, which
        // ScreenCanvasTheme recreates as a new LocalizedContextWrapper on every orientation/locale
        // change — previously disposing this effect and resetting requestedOrientation to
        // UNSPECIFIED caused an immediate portrait <-> landscape loop when system auto-rotate was off).
        DisposableEffect(sensorRotationActive, lifecycleOwner) {
          val appCtx = applicationContext
          if (!sensorRotationActive) {
            if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
              runCatching { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            }
            onDispose {}
          } else {
            val sensorManager =
              appCtx.getSystemService(SENSOR_SERVICE) as? SensorManager
            val rotationSensor =
              sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var currentTarget: Int? = null
            var pendingTarget: Int? = null
            var pendingSinceMs = 0L
            var lastRotationChangeMs = 0L
            var hasFilteredSample = false
            var filteredX = 0f
            var filteredY = 0f
            var filteredZ = 0f
            var isSensorRegistered = false
            var isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            var systemAutoRotateOn =
              runCatching {
                Settings.System.getInt(
                  appCtx.contentResolver,
                  Settings.System.ACCELEROMETER_ROTATION,
                  0,
                ) == 1
              }.getOrDefault(false)

            val filterAlpha =
              if (rotationSensor?.type == Sensor.TYPE_GRAVITY) 0.28f else 0.18f

            val listener =
              object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                  if (systemAutoRotateOn || isFinishing || isDestroyed) return
                  val values = event?.values ?: return
                  if (values.size < 3) return
                  if (!hasFilteredSample) {
                    filteredX = values[0]
                    filteredY = values[1]
                    filteredZ = values[2]
                    hasFilteredSample = true
                  } else {
                    filteredX += (values[0] - filteredX) * filterAlpha
                    filteredY += (values[1] - filteredY) * filterAlpha
                    filteredZ += (values[2] - filteredZ) * filterAlpha
                  }
                  val nextTarget =
                    classifySensorOrientation(
                      x = filteredX,
                      y = filteredY,
                      z = filteredZ,
                      currentOrientation = currentTarget,
                    ) ?: return
                  val now = SystemClock.elapsedRealtime()
                  if (now - lastRotationChangeMs < 850L) {
                    pendingTarget = null
                    return
                  }
                  if (nextTarget == currentTarget) {
                    pendingTarget = null
                    return
                  }
                  if (pendingTarget != nextTarget) {
                    pendingTarget = nextTarget
                    pendingSinceMs = now
                  } else if (now - pendingSinceMs >= 380L) {
                    currentTarget = nextTarget
                    pendingTarget = null
                    lastRotationChangeMs = now
                    if (!isFinishing && !isDestroyed && requestedOrientation != nextTarget) {
                      runCatching { requestedOrientation = nextTarget }
                    }
                  }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
              }

            fun resetTargetsFromConfig() {
              val displayRotation =
                runCatching {
                  appCtx
                    .getSystemService(DisplayManager::class.java)
                    ?.getDisplay(Display.DEFAULT_DISPLAY)
                    ?.rotation
                }.getOrNull()
              currentTarget =
                resolveOrientationFromDisplay(
                  displayRotation = displayRotation,
                  configOrientation = resources.configuration.orientation,
                )
              pendingTarget = null
              pendingSinceMs = 0L
              hasFilteredSample = false
            }

            fun syncSensorBinding() {
              systemAutoRotateOn =
                runCatching {
                  Settings.System.getInt(
                    appCtx.contentResolver,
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
                runCatching { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
              }
            }

            val autoRotateObserver =
              object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                  syncSensorBinding()
                }
              }
            runCatching {
              appCtx.contentResolver.registerContentObserver(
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
              runCatching { appCtx.contentResolver.unregisterContentObserver(autoRotateObserver) }
              if (isSensorRegistered) {
                sensorManager?.unregisterListener(listener)
                isSensorRegistered = false
              }
              runCatching { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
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
          onToggleOverlayMathFunctionsDetection = viewModel::setMathFunctionsDetection,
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
          onSetEasterEggState = viewModel::setEasterEggState,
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
          pendingExternalXmlRestore = pendingExternalXmlRestore,
          onDismissExternalXmlRestore = { viewModel.dismissExternalXmlRestore() },
          onConsumeExternalXmlRestore = { viewModel.consumeExternalXmlRestore() },
          pendingExternalDcfImport = pendingExternalDcfImport,
          onDismissExternalDcfImport = { viewModel.dismissExternalDcfImport() },
          onConfirmExternalDcfImport = {
            val pending = viewModel.consumeExternalDcfImport() ?: return@ScreenCanvasScreen
            lifecycleScope.launch {
              val repo = viewModel.freeCanvasRepository
              repo.setExternalImportLoading(true)
              try {
                repo.awaitInitialLoad()
                repo.beginDcfPackageImport(
                  context = applicationContext,
                  packages = pending.packages,
                  openFirst = true,
                )
                openFreeCanvasShortcutTrigger++
              } finally {
                repo.setExternalImportLoading(false)
              }
            }
          },
          pendingExternalImageChoice = pendingExternalImageChoice,
          onDismissExternalImageChoice = { viewModel.dismissExternalImageChoice() },
          onConfirmExternalImageChoice = { isPaged ->
            val pending = viewModel.consumeExternalImageChoice() ?: return@ScreenCanvasScreen
            lifecycleScope.launch {
              val repo = viewModel.freeCanvasRepository
              repo.setExternalImportLoading(true)
              try {
                repo.awaitInitialLoad()
                if (isPaged) {
                  repo.createNewPagedCanvasSlot()
                } else {
                  repo.createNewInfiniteCanvasSlot()
                }
                var failedCount = 0
                for (imgUri in pending.uris) {
                  val imported =
                    withContext(Dispatchers.IO) {
                      FreeCanvasImageStorage.importImageFromUri(applicationContext, imgUri)
                    }
                  if (imported != null) {
                    repo.addImageAtViewportCenter(
                      imageFileId = imported.imageFileId,
                      naturalWidthPx = imported.naturalWidthPx,
                      naturalHeightPx = imported.naturalHeightPx,
                    )
                  } else {
                    failedCount++
                  }
                }
                if (failedCount > 0) {
                  Toast.makeText(
                    applicationContext,
                    getString(R.string.image_import_failed_toast),
                    Toast.LENGTH_SHORT,
                  ).show()
                }
                openFreeCanvasShortcutTrigger++
              } finally {
                repo.setExternalImportLoading(false)
              }
            }
          },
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
          onStageDroppedPdfUris = { pdfUris ->
            viewModel.stageIncomingPdfUris(applicationContext, pdfUris)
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

    internal fun resolveOrientationFromDisplay(
      displayRotation: Int?,
      configOrientation: Int,
    ): Int =
      when (displayRotation) {
        Surface.ROTATION_90 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        Surface.ROTATION_270 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        Surface.ROTATION_0,
        Surface.ROTATION_180 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ->
          if (configOrientation == Configuration.ORIENTATION_LANDSCAPE) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
          } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
          }
      }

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

      val planeMag = kotlin.math.sqrt(x * x + y * y)
      if (planeMag < 2.0f) return currentOrientation
      val angleDeg = Math.toDegrees(kotlin.math.atan2(x.toDouble(), y.toDouble()))
      val absAngle = kotlin.math.abs(angleDeg)
      val isPortraitNow =
        currentOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || currentOrientation == null
      val isLandscapeNow =
        currentOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
          currentOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE

      return when {
        isPortraitNow -> {
          if (absAngle in 62.0..118.0 && kotlin.math.abs(x) > 4.5f) {
            if (x > 0f) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
          } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
          }
        }
        isLandscapeNow -> {
          when {
            absAngle <= 30.0 && y > 4.5f -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            absAngle in 62.0..118.0 && kotlin.math.abs(x) > 5.5f ->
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
