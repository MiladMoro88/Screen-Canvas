package com.sc.drawing

import android.content.Context
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sc.R
import com.sc.freecanvas.BrushMathStrokeRecord
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.FreeCanvasMathStrokeRenderer
import com.sc.freecanvas.MAX_MATH_RECENT_STROKES
import com.sc.freecanvas.Math2DAnalysisResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal val Context.drawingDataStore by preferencesDataStore(name = "screen_canvas_prefs")

class DrawingRepository private constructor(private val appContext: Context?) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(DrawingUiState())
  val state: StateFlow<DrawingUiState> = _state.asStateFlow()
  private val initialLoadDeferred = CompletableDeferred<Unit>()

  private var nextStrokeId = 1L
  private var nextSparkleId = 1L
  private var nextGestureFeedbackId = 1L
  private var isStrokeErasingGesture = false
  private var lastStrokeEraserPoint: Offset? = null
  private var preStrokeEraseSnapshot: List<DrawingStroke>? = null
  private var isAreaErasingGesture = false
  private var lastAreaEraserPoint: Offset? = null
  private var preAreaEraseSnapshot: List<DrawingStroke>? = null
  private var preRefineStrokesSnapshot: List<DrawingStroke>? = null
  private var pendingInsertBeforeStrokeId: Long? = null
  private var activeStrokeStartTimeMs = 0L
  internal val mathStrokeBuffer = FreeCanvasMathStrokeBuffer(MAX_MATH_RECENT_STROKES)
  private val _brushMathCandidate =
    MutableStateFlow<Pair<Long, List<BrushMathStrokeRecord>>?>(null)
  internal val brushMathCandidate: StateFlow<Pair<Long, List<BrushMathStrokeRecord>>?> =
    _brushMathCandidate.asStateFlow()
  private val _mathLiveStrokeIdsEvent = MutableStateFlow<Pair<Long, Set<Long>>?>(null)
  internal val mathLiveStrokeIdsEvent: StateFlow<Pair<Long, Set<Long>>?> =
    _mathLiveStrokeIdsEvent.asStateFlow()
  private var nextBrushMathCandidateToken = 1L
  private var nextMathLiveIdsToken = 1L

  private fun publishMathLiveStrokeIds() {
    val ids = mathStrokeBuffer.snapshot().mapTo(HashSet()) { it.strokeId }
    _mathLiveStrokeIdsEvent.value = nextMathLiveIdsToken++ to ids
  }
  @Volatile internal var onSharedSettingsChanged: ((SharedCanvasSettings) -> Unit)? = null
  @Volatile private var isApplyingSyncedSettings = false

  init {
    val ctx = appContext
    if (ctx == null) {
      initialLoadDeferred.complete(Unit)
    } else {
      scope.launch {
        try {
          val prefs = ctx.drawingDataStore.data.first()
          if (prefs.asMap().isEmpty()) return@launch
          val savedBrush = prefs[KEY_BRUSH_THICKNESS]?.coerceIn(MIN_THICKNESS_PX, MAX_THICKNESS_PX)
          val savedHighlight =
            prefs[KEY_HIGHLIGHT_THICKNESS]?.coerceIn(
              MIN_HIGHLIGHT_THICKNESS_PX,
              MAX_HIGHLIGHT_THICKNESS_PX,
            )
          val savedHighlightOpacity =
            prefs[KEY_HIGHLIGHT_OPACITY_PERCENT]?.coerceIn(
              MIN_HIGHLIGHT_OPACITY_PERCENT,
              MAX_HIGHLIGHT_OPACITY_PERCENT,
            )
          val savedEraser =
            prefs[KEY_ERASER_THICKNESS]?.coerceIn(
              MIN_ERASER_THICKNESS_PX,
              MAX_ERASER_THICKNESS_PX,
            )
          val savedColorArgb = prefs[KEY_SELECTED_COLOR]
          val savedHighlightColorArgb = prefs[KEY_SELECTED_HIGHLIGHT_COLOR]
          val savedDirection =
            prefs[KEY_OVERLAY_DIRECTION]?.let { name ->
              runCatching { OverlayDirection.valueOf(name) }.getOrNull()
            }
          val savedLtr = prefs[KEY_HORIZONTAL_LTR]
          val savedSize =
            prefs[KEY_OVERLAY_SIZE]?.let { name ->
              runCatching { OverlaySize.valueOf(name) }.getOrNull()
            }
          val savedTransparency =
            prefs[KEY_OVERLAY_TRANSPARENCY]?.let { name ->
              runCatching { OverlayTransparency.valueOf(name) }.getOrNull()
            }
          val savedDoubleClickToCollapse = prefs[KEY_DOUBLE_CLICK_TO_COLLAPSE]
          val savedAutoCollapseOverlay = prefs[KEY_AUTO_COLLAPSE_OVERLAY]
          val savedFastStartup = prefs[KEY_FAST_STARTUP_ENABLED]
          val rawSavedLanguage = prefs[KEY_APP_LANGUAGE]
          val languageInitialized = prefs[KEY_APP_LANGUAGE_INITIALIZED] == true
          val shouldPersistInitialLanguage = rawSavedLanguage == null && !languageInitialized
          val resolvedAppLanguage =
            when {
              rawSavedLanguage != null -> AppLanguage.fromCode(rawSavedLanguage)
              !languageInitialized -> com.sc.ui.theme.detectSystemDefaultLanguage()
              else -> AppLanguage.ENGLISH
            }
          val savedStrokeEraser = prefs[KEY_STROKE_ERASER]
          val savedShapeAutoCorrection = prefs[KEY_SHAPE_AUTO_CORRECTION]
          val savedAlignToEightAxis = prefs[KEY_ALIGN_TO_EIGHT_AXIS]
          val savedMathFunctionsDetection = prefs[KEY_MATH_FUNCTIONS_DETECTION]
          val savedScreenAlwaysOn = prefs[KEY_SCREEN_ALWAYS_ON]
          val savedAutoHideTopBar = prefs[KEY_AUTO_HIDE_TOPBAR_IN_FREE_CANVAS]
          val savedRotateScreenIndependently = prefs[KEY_ROTATE_SCREEN_INDEPENDENTLY]
          val savedEnableBlur = prefs[KEY_ENABLE_BLUR]
          val savedDisableBlur = prefs[KEY_DISABLE_BLUR]
          val resolvedDisableBlur =
            when {
              savedEnableBlur != null -> !savedEnableBlur
              savedDisableBlur != null -> savedDisableBlur
              else -> null
            }
          val savedEnhancedBlur = prefs[KEY_ENHANCED_BLUR]
          val savedSyncSettings = prefs[KEY_SYNC_SETTINGS_ENABLED]
          val savedEasterEggDiscovered = prefs[KEY_EASTER_EGG_DISCOVERED] ?: false
          val savedEasterEggEnabled = prefs[KEY_EASTER_EGG_ENABLED] ?: false
          val resolvedGestureBindings = parseGestureBindings(prefs[KEY_GESTURE_BINDINGS])
          val savedPalette =
            prefs[KEY_PALETTE_COLORS]
              ?.split(",")
              ?.mapNotNull { token -> token.toIntOrNull()?.let { Color(it) } }
              ?.takeIf { it.size == CanvasPalette.colors.size }
          val savedHighlightPalette =
            prefs[KEY_HIGHLIGHT_PALETTE_COLORS]
              ?.split(",")
              ?.mapNotNull { token -> token.toIntOrNull()?.let { Color(it) } }
              ?.takeIf { it.size == CanvasHighlightPalette.colors.size }
          _state.update { current ->
            val resolvedBrush = savedBrush ?: current.savedBrushThicknessPx
            val resolvedHighlight = savedHighlight ?: current.savedHighlightThicknessPx
            current.copy(
              brushThicknessPx = resolvedBrush,
              savedBrushThicknessPx = resolvedBrush,
              highlightThicknessPx = resolvedHighlight,
              savedHighlightThicknessPx = resolvedHighlight,
              highlightOpacityPercent = savedHighlightOpacity ?: current.highlightOpacityPercent,
              eraserThicknessPx = savedEraser ?: current.eraserThicknessPx,
              selectedColor = savedColorArgb?.let { Color(it) } ?: current.selectedColor,
              paletteColors = savedPalette ?: current.paletteColors,
              selectedHighlightColor =
                savedHighlightColorArgb?.let { Color(it) } ?: current.selectedHighlightColor,
              highlightPaletteColors = savedHighlightPalette ?: current.highlightPaletteColors,
              overlayDirection = savedDirection ?: current.overlayDirection,
              horizontalLeftToRight = savedLtr ?: current.horizontalLeftToRight,
              overlaySize = savedSize ?: current.overlaySize,
              overlayTransparency = savedTransparency ?: current.overlayTransparency,
              doubleClickToCollapseEnabled =
                savedDoubleClickToCollapse ?: current.doubleClickToCollapseEnabled,
              autoCollapseOverlayEnabled =
                savedAutoCollapseOverlay ?: current.autoCollapseOverlayEnabled,
              fastStartupEnabled = savedFastStartup ?: current.fastStartupEnabled,
              appLanguage = resolvedAppLanguage,
              strokeEraserEnabled = savedStrokeEraser ?: current.strokeEraserEnabled,
              shapeAutoCorrectionEnabled =
                savedShapeAutoCorrection ?: current.shapeAutoCorrectionEnabled,
              alignToEightAxisEnabled =
                savedAlignToEightAxis ?: current.alignToEightAxisEnabled,
              mathFunctionsDetectionEnabled =
                savedMathFunctionsDetection ?: current.mathFunctionsDetectionEnabled,
              screenAlwaysOn = savedScreenAlwaysOn ?: current.screenAlwaysOn,
              autoHideTopBarInFreeCanvas =
                savedAutoHideTopBar ?: current.autoHideTopBarInFreeCanvas,
              rotateScreenIndependently =
                savedRotateScreenIndependently ?: current.rotateScreenIndependently,
              disableBlur = resolvedDisableBlur ?: current.disableBlur,
              enhancedBlurEnabled = savedEnhancedBlur ?: current.enhancedBlurEnabled,
              syncSettingsEnabled = savedSyncSettings ?: current.syncSettingsEnabled,
              easterEggDiscovered = savedEasterEggDiscovered,
              easterEggEnabled = savedEasterEggEnabled,
              gestureBindings = resolvedGestureBindings ?: current.gestureBindings,
            )
          }
          if (shouldPersistInitialLanguage) {
            ctx.drawingDataStore.edit { editPrefs ->
              editPrefs[KEY_APP_LANGUAGE] = resolvedAppLanguage.code
              editPrefs[KEY_APP_LANGUAGE_INITIALIZED] = true
            }
          }
        } finally {
          com.sc.ui.theme.applySystemAppLocale(ctx, _state.value.appLanguage)
          syncWaterCanvasSystemShortcut(
            ctx,
            _state.value.easterEggDiscovered && _state.value.easterEggEnabled,
            _state.value.appLanguage,
          )
          com.sc.overlay.ScreenCanvasTileService.requestTileSync(ctx)
          initialLoadDeferred.complete(Unit)
        }
      }
    }
  }

  suspend fun awaitInitialLoad() {
    initialLoadDeferred.await()
  }

  fun selectTool(tool: DrawingTool) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedTool = tool,
        isScreenInteractable = false,
        eraserCursorPosition = null,
      )
    }
  }

  fun selectColor(color: Color) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedColor = color,
        selectedTool = DrawingTool.BRUSH,
        isScreenInteractable = false,
      )
    }
    persistColor(color)
    notifySharedSettingsChangedIfSynced()
  }

  fun selectHighlightColor(color: Color) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedHighlightColor = color,
        selectedTool = DrawingTool.HIGHLIGHTER,
        isScreenInteractable = false,
      )
    }
    persistHighlightColor(color)
    notifySharedSettingsChangedIfSynced()
  }

  fun setCurrentThickness(thicknessPx: Float) {
    when (_state.value.selectedTool) {
      DrawingTool.BRUSH -> setAppBrushThickness(thicknessPx)
      DrawingTool.HIGHLIGHTER -> setAppHighlightThickness(thicknessPx)
      DrawingTool.ERASER -> setAppEraserThickness(thicknessPx)
    }
  }

  fun setAppEraserThickness(thicknessPx: Float) {
    val clamped = thicknessPx.coerceIn(MIN_ERASER_THICKNESS_PX, MAX_ERASER_THICKNESS_PX)
    _state.update { it.copy(eraserThicknessPx = clamped) }
    persistThickness(DrawingTool.ERASER, clamped)
    notifySharedSettingsChangedIfSynced()
  }

  fun setAppBrushThickness(thicknessPx: Float) {
    val clamped = thicknessPx.coerceIn(MIN_THICKNESS_PX, MAX_THICKNESS_PX)
    _state.update {
      it.copy(
        brushThicknessPx = clamped,
        savedBrushThicknessPx = clamped,
      )
    }
    persistThickness(DrawingTool.BRUSH, clamped)
    notifySharedSettingsChangedIfSynced()
  }

  fun setOverlayBrushThickness(thicknessPx: Float) {
    val clamped = thicknessPx.coerceIn(MIN_THICKNESS_PX, MAX_THICKNESS_PX)
    _state.update { it.copy(brushThicknessPx = clamped) }
  }

  fun setAppHighlightThickness(thicknessPx: Float) {
    val clamped = thicknessPx.coerceIn(MIN_HIGHLIGHT_THICKNESS_PX, MAX_HIGHLIGHT_THICKNESS_PX)
    _state.update {
      it.copy(
        highlightThicknessPx = clamped,
        savedHighlightThicknessPx = clamped,
      )
    }
    persistThickness(DrawingTool.HIGHLIGHTER, clamped)
    notifySharedSettingsChangedIfSynced()
  }

  fun setOverlayHighlightThickness(thicknessPx: Float) {
    val clamped = thicknessPx.coerceIn(MIN_HIGHLIGHT_THICKNESS_PX, MAX_HIGHLIGHT_THICKNESS_PX)
    _state.update { it.copy(highlightThicknessPx = clamped) }
  }

  fun setAppHighlightOpacity(opacityPercent: Int) {
    val clamped =
      opacityPercent.coerceIn(MIN_HIGHLIGHT_OPACITY_PERCENT, MAX_HIGHLIGHT_OPACITY_PERCENT)
    _state.update { it.copy(highlightOpacityPercent = clamped) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_HIGHLIGHT_OPACITY_PERCENT] = clamped }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setOverlayDirection(direction: OverlayDirection) {
    _state.update { it.copy(overlayDirection = direction) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_OVERLAY_DIRECTION] = direction.name }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setHorizontalLeftToRight(ltr: Boolean) {
    _state.update { it.copy(horizontalLeftToRight = ltr) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_HORIZONTAL_LTR] = ltr }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setOverlaySize(size: OverlaySize) {
    _state.update { it.copy(overlaySize = size) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_OVERLAY_SIZE] = size.name }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setOverlayTransparency(transparency: OverlayTransparency) {
    _state.update { it.copy(overlayTransparency = transparency) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_OVERLAY_TRANSPARENCY] = transparency.name }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setDoubleClickToCollapseEnabled(enabled: Boolean) {
    _state.update { it.copy(doubleClickToCollapseEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_DOUBLE_CLICK_TO_COLLAPSE] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setAutoCollapseOverlayEnabled(enabled: Boolean) {
    _state.update { it.copy(autoCollapseOverlayEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_AUTO_COLLAPSE_OVERLAY] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setFastStartupEnabled(enabled: Boolean) {
    _state.update { it.copy(fastStartupEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_FAST_STARTUP_ENABLED] = enabled }
      }
    }
  }

  fun setAppLanguage(language: AppLanguage) {
    _state.update { it.copy(appLanguage = language) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_APP_LANGUAGE] = language.code
          prefs[KEY_APP_LANGUAGE_INITIALIZED] = true
        }
      }
      com.sc.ui.theme.applySystemAppLocale(ctx, language)
      val stateNow = _state.value
      syncWaterCanvasSystemShortcut(
        ctx,
        stateNow.easterEggDiscovered && stateNow.easterEggEnabled,
        language,
      )
      com.sc.overlay.ScreenCanvasTileService.requestTileSync(ctx)
    }
  }

  fun setStrokeEraserEnabled(enabled: Boolean) {
    _state.update { it.copy(strokeEraserEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_STROKE_ERASER] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setShapeAutoCorrectionEnabled(enabled: Boolean) {
    _state.update { it.copy(shapeAutoCorrectionEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_SHAPE_AUTO_CORRECTION] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setAlignToEightAxisEnabled(enabled: Boolean) {
    _state.update { it.copy(alignToEightAxisEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_ALIGN_TO_EIGHT_AXIS] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun setMathFunctionsDetection(enabled: Boolean) {
    _state.update { it.copy(mathFunctionsDetectionEnabled = enabled) }
    if (!enabled) {
      _brushMathCandidate.value = null
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_MATH_FUNCTIONS_DETECTION] = enabled }
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  internal fun consumeBrushMathCandidate(expectedToken: Long) {
    if (_brushMathCandidate.value?.first == expectedToken) {
      _brushMathCandidate.value = null
    }
  }

  internal fun insertMathResultStrokes(result: Math2DAnalysisResult): Boolean {
    var inserted = false
    _state.update { current ->
      val newStrokes =
        FreeCanvasMathStrokeRenderer.renderResultStrokes(
          text = result.evaluation.insertText,
          anchorLeftX = result.anchorLeftX,
          anchorCenterY = result.anchorCenterY,
          expressionHeight = result.expressionHeight,
          color = result.color,
          strokeWidthPx = result.strokeWidthPx,
          allocateStrokeId = { nextStrokeId++ },
          allocateZOrder = { 0L },
        )
      if (newStrokes.isEmpty()) return@update current
      inserted = true
      current.copy(
        undoHistory = current.undoHistory + listOf(current.strokes),
        strokes = current.strokes + newStrokes,
        redoHistory = emptyList(),
      )
    }
    if (inserted) {
      mathStrokeBuffer.clear()
    }
    return inserted
  }

  internal fun showHudMessage(message: String) {
    showGestureHud(message)
  }

  fun setScreenAlwaysOn(enabled: Boolean) {
    _state.update { it.copy(screenAlwaysOn = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_SCREEN_ALWAYS_ON] = enabled }
      }
    }
  }

  fun setAutoHideTopBarInFreeCanvas(enabled: Boolean) {
    _state.update { it.copy(autoHideTopBarInFreeCanvas = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_AUTO_HIDE_TOPBAR_IN_FREE_CANVAS] = enabled
        }
      }
    }
  }

  fun setRotateScreenIndependently(enabled: Boolean) {
    _state.update { it.copy(rotateScreenIndependently = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_ROTATE_SCREEN_INDEPENDENTLY] = enabled
        }
      }
    }
  }

  fun setDisableBlur(enabled: Boolean) {
    _state.update { it.copy(disableBlur = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_DISABLE_BLUR] = enabled
          prefs[KEY_ENABLE_BLUR] = !enabled
        }
      }
    }
  }

  fun setEnhancedBlurEnabled(enabled: Boolean) {
    _state.update { it.copy(enhancedBlurEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_ENHANCED_BLUR] = enabled }
      }
    }
  }

  fun setSyncSettingsEnabled(enabled: Boolean) {
    _state.update { it.copy(syncSettingsEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_SYNC_SETTINGS_ENABLED] = enabled }
      }
    }
  }

  fun sharedSettingsSnapshot(): SharedCanvasSettings {
    val s = _state.value
    return SharedCanvasSettings(
      overlayDirection = s.overlayDirection,
      horizontalLeftToRight = s.horizontalLeftToRight,
      overlaySize = s.overlaySize,
      overlayTransparency = s.overlayTransparency,
      doubleClickToCollapseEnabled = s.doubleClickToCollapseEnabled,
      autoCollapseOverlayEnabled = s.autoCollapseOverlayEnabled,
      savedBrushThicknessPx = s.savedBrushThicknessPx,
      paletteColors = s.paletteColors,
      selectedColor = s.selectedColor,
      savedHighlightThicknessPx = s.savedHighlightThicknessPx,
      highlightOpacityPercent = s.highlightOpacityPercent,
      highlightPaletteColors = s.highlightPaletteColors,
      selectedHighlightColor = s.selectedHighlightColor,
      eraserThicknessPx = s.eraserThicknessPx,
      strokeEraserEnabled = s.strokeEraserEnabled,
      shapeAutoCorrectionEnabled = s.shapeAutoCorrectionEnabled,
      alignToEightAxisEnabled = s.alignToEightAxisEnabled,
      mathFunctionsDetectionEnabled = s.mathFunctionsDetectionEnabled,
    )
  }

  fun applySharedSettings(snapshot: SharedCanvasSettings) {
    isApplyingSyncedSettings = true
    try {
      val clampedBrush = snapshot.savedBrushThicknessPx.coerceIn(MIN_THICKNESS_PX, MAX_THICKNESS_PX)
      val clampedHighlight =
        snapshot.savedHighlightThicknessPx.coerceIn(
          MIN_HIGHLIGHT_THICKNESS_PX,
          MAX_HIGHLIGHT_THICKNESS_PX,
        )
      val clampedOpacity =
        snapshot.highlightOpacityPercent.coerceIn(
          MIN_HIGHLIGHT_OPACITY_PERCENT,
          MAX_HIGHLIGHT_OPACITY_PERCENT,
        )
      val clampedEraser =
        snapshot.eraserThicknessPx.coerceIn(MIN_ERASER_THICKNESS_PX, MAX_ERASER_THICKNESS_PX)
      val resolvedPalette =
        snapshot.paletteColors.takeIf { it.size == CanvasPalette.colors.size }
          ?: _state.value.paletteColors
      val resolvedHighlightPalette =
        snapshot.highlightPaletteColors.takeIf { it.size == CanvasHighlightPalette.colors.size }
          ?: _state.value.highlightPaletteColors
      _state.update { current ->
        current.copy(
          overlayDirection = snapshot.overlayDirection,
          horizontalLeftToRight = snapshot.horizontalLeftToRight,
          overlaySize = snapshot.overlaySize,
          overlayTransparency = snapshot.overlayTransparency,
          doubleClickToCollapseEnabled = snapshot.doubleClickToCollapseEnabled,
          autoCollapseOverlayEnabled = snapshot.autoCollapseOverlayEnabled,
          brushThicknessPx = clampedBrush,
          savedBrushThicknessPx = clampedBrush,
          paletteColors = resolvedPalette,
          selectedColor = snapshot.selectedColor,
          highlightThicknessPx = clampedHighlight,
          savedHighlightThicknessPx = clampedHighlight,
          highlightOpacityPercent = clampedOpacity,
          highlightPaletteColors = resolvedHighlightPalette,
          selectedHighlightColor = snapshot.selectedHighlightColor,
          eraserThicknessPx = clampedEraser,
          strokeEraserEnabled = snapshot.strokeEraserEnabled,
          shapeAutoCorrectionEnabled = snapshot.shapeAutoCorrectionEnabled,
          alignToEightAxisEnabled = snapshot.alignToEightAxisEnabled,
          mathFunctionsDetectionEnabled = snapshot.mathFunctionsDetectionEnabled,
        )
      }
      val serializedPalette = resolvedPalette.joinToString(",") { it.toArgb().toString() }
      val serializedHighlightPalette =
        resolvedHighlightPalette.joinToString(",") { it.toArgb().toString() }
      appContext?.let { ctx ->
        scope.launch {
          ctx.drawingDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_DIRECTION] = snapshot.overlayDirection.name
            prefs[KEY_HORIZONTAL_LTR] = snapshot.horizontalLeftToRight
            prefs[KEY_OVERLAY_SIZE] = snapshot.overlaySize.name
            prefs[KEY_OVERLAY_TRANSPARENCY] = snapshot.overlayTransparency.name
            prefs[KEY_DOUBLE_CLICK_TO_COLLAPSE] = snapshot.doubleClickToCollapseEnabled
            prefs[KEY_AUTO_COLLAPSE_OVERLAY] = snapshot.autoCollapseOverlayEnabled
            prefs[KEY_BRUSH_THICKNESS] = clampedBrush
            prefs[KEY_PALETTE_COLORS] = serializedPalette
            prefs[KEY_SELECTED_COLOR] = snapshot.selectedColor.toArgb()
            prefs[KEY_HIGHLIGHT_THICKNESS] = clampedHighlight
            prefs[KEY_HIGHLIGHT_OPACITY_PERCENT] = clampedOpacity
            prefs[KEY_HIGHLIGHT_PALETTE_COLORS] = serializedHighlightPalette
            prefs[KEY_SELECTED_HIGHLIGHT_COLOR] = snapshot.selectedHighlightColor.toArgb()
            prefs[KEY_ERASER_THICKNESS] = clampedEraser
            prefs[KEY_STROKE_ERASER] = snapshot.strokeEraserEnabled
            prefs[KEY_SHAPE_AUTO_CORRECTION] = snapshot.shapeAutoCorrectionEnabled
            prefs[KEY_ALIGN_TO_EIGHT_AXIS] = snapshot.alignToEightAxisEnabled
            prefs[KEY_MATH_FUNCTIONS_DETECTION] = snapshot.mathFunctionsDetectionEnabled
          }
        }
      }
    } finally {
      isApplyingSyncedSettings = false
    }
  }

  private fun notifySharedSettingsChangedIfSynced() {
    if (isApplyingSyncedSettings || !_state.value.syncSettingsEnabled) return
    onSharedSettingsChanged?.invoke(sharedSettingsSnapshot())
  }

  fun unlockEasterEgg() {
    _state.update { it.copy(easterEggDiscovered = true, easterEggEnabled = true) }
    appContext?.let { ctx ->
      syncWaterCanvasSystemShortcut(ctx, true)
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_EASTER_EGG_DISCOVERED] = true
          prefs[KEY_EASTER_EGG_ENABLED] = true
        }
      }
    }
  }

  fun setEasterEggEnabled(enabled: Boolean) {
    var shortcutActive = false
    _state.update { current ->
      shortcutActive = current.easterEggDiscovered && enabled
      current.copy(easterEggEnabled = enabled)
    }
    appContext?.let { ctx ->
      syncWaterCanvasSystemShortcut(ctx, shortcutActive)
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_EASTER_EGG_ENABLED] = enabled
        }
      }
    }
  }

  fun forgetEasterEgg() {
    _state.update { it.copy(easterEggDiscovered = false, easterEggEnabled = false) }
    appContext?.let { ctx ->
      syncWaterCanvasSystemShortcut(ctx, false)
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs.remove(KEY_EASTER_EGG_DISCOVERED)
          prefs.remove(KEY_EASTER_EGG_ENABLED)
        }
      }
    }
  }

  fun setEasterEggState(discovered: Boolean?, enabled: Boolean?) {
    if (discovered == null && enabled == null) return
    var shortcutActive = false
    var nextDiscovered = false
    var nextEnabled = false
    _state.update { current ->
      nextDiscovered = discovered ?: current.easterEggDiscovered
      nextEnabled = enabled ?: current.easterEggEnabled
      shortcutActive = nextDiscovered && nextEnabled
      current.copy(
        easterEggDiscovered = nextDiscovered,
        easterEggEnabled = nextEnabled,
      )
    }
    appContext?.let { ctx ->
      syncWaterCanvasSystemShortcut(ctx, shortcutActive, _state.value.appLanguage)
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          if (discovered != null) prefs[KEY_EASTER_EGG_DISCOVERED] = nextDiscovered
          if (enabled != null) prefs[KEY_EASTER_EGG_ENABLED] = nextEnabled
        }
      }
    }
  }

  fun setGestureBindings(bindings: Map<GestureTrigger, GestureAction>) {
    val normalized =
      GestureTrigger.entries.associateWith { trigger ->
        bindings[trigger] ?: GestureDefaults.defaultBindings.getValue(trigger)
      }
    _state.update { it.copy(gestureBindings = normalized) }
    val serialized = serializeGestureBindings(normalized)
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_GESTURE_BINDINGS] = serialized
        }
      }
    }
  }

  fun resetAllSettings() {
    clearEraseTracking()
    _state.update { current ->
      DrawingUiState(
        isOverlayActive = current.isOverlayActive,
        strokes = current.strokes,
        undoHistory = current.undoHistory,
        redoHistory = current.redoHistory,
        activeStroke = current.activeStroke,
      )
    }
    appContext?.let { ctx ->
      syncWaterCanvasSystemShortcut(ctx, false)
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs.clear() }
      }
    }
  }

  fun setPaletteColor(index: Int, color: Color) {
    val currentList = _state.value.paletteColors
    if (index !in currentList.indices) return
    val previousColor = currentList[index]
    val updatedList = currentList.toMutableList().apply { this[index] = color }
    var updatedSelectedColor: Color? = null
    _state.update { current ->
      val nextSelected =
        if (current.selectedColor == previousColor) color else current.selectedColor
      updatedSelectedColor = nextSelected
      current.copy(
        paletteColors = updatedList,
        selectedColor = nextSelected,
      )
    }
    persistPaletteColors(updatedList)
    updatedSelectedColor?.let { nextSelected ->
      if (nextSelected == color && previousColor != color) {
        persistColor(nextSelected)
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun resetPaletteColor(index: Int) {
    if (index !in CanvasPalette.colors.indices) return
    setPaletteColor(index, CanvasPalette.colors[index].color)
  }

  fun setHighlightPaletteColor(index: Int, color: Color) {
    val currentList = _state.value.highlightPaletteColors
    if (index !in currentList.indices) return
    val previousColor = currentList[index]
    val updatedList = currentList.toMutableList().apply { this[index] = color }
    var updatedSelectedColor: Color? = null
    _state.update { current ->
      val nextSelected =
        if (current.selectedHighlightColor == previousColor) color
        else current.selectedHighlightColor
      updatedSelectedColor = nextSelected
      current.copy(
        highlightPaletteColors = updatedList,
        selectedHighlightColor = nextSelected,
      )
    }
    persistHighlightPaletteColors(updatedList)
    updatedSelectedColor?.let { nextSelected ->
      if (nextSelected == color && previousColor != color) {
        persistHighlightColor(nextSelected)
      }
    }
    notifySharedSettingsChangedIfSynced()
  }

  fun resetHighlightPaletteColor(index: Int) {
    if (index !in CanvasHighlightPalette.colors.indices) return
    setHighlightPaletteColor(index, CanvasHighlightPalette.colors[index].color)
  }

  fun startStroke(point: Offset) {
    val current = _state.value
    val activeTool = current.selectedTool
    val isEraser = activeTool == DrawingTool.ERASER
    if (isEraser && current.strokeEraserEnabled) {
      isStrokeErasingGesture = true
      lastStrokeEraserPoint = point
      preStrokeEraseSnapshot = current.strokes
      val eraserRadius = (current.eraserThicknessPx * 0.5f).coerceAtLeast(3f)
      _state.update { stateNow ->
        val updatedStrokes = eraseTouchedStrokes(stateNow.strokes, point, point, eraserRadius)
        stateNow.copy(
          strokes = updatedStrokes,
          activeStroke = null,
          eraserCursorPosition = point,
        )
      }
      return
    }

    clearEraseTracking()
    val eraserRadius = (current.eraserThicknessPx * 0.5f).coerceAtLeast(3f)
    if (isEraser) {
      isAreaErasingGesture = true
      lastAreaEraserPoint = point
      preAreaEraseSnapshot = current.strokes
    }
    val strokeColor =
      when (activeTool) {
        DrawingTool.BRUSH -> current.selectedColor.copy(alpha = 1f)
        DrawingTool.HIGHLIGHTER ->
          current.selectedHighlightColor.copy(alpha = current.highlightOpacityAlpha)
        DrawingTool.ERASER -> Color.Black
      }
    val stroke =
      DrawingStroke(
        id = nextStrokeId++,
        points = listOf(point),
        color = strokeColor,
        strokeWidthPx = current.currentThicknessPx,
        tool = activeTool,
      )
    activeStrokeStartTimeMs = if (activeTool == DrawingTool.BRUSH) System.currentTimeMillis() else 0L
    _state.update { stateNow ->
      stateNow.copy(
        strokes = stateNow.strokes,
        activeStroke = stroke,
        eraserCursorPosition = if (isEraser) point else null,
      )
    }
  }

  fun appendPoints(newPoints: List<Offset>) {
    if (newPoints.isEmpty()) return
    if (isStrokeErasingGesture) {
      val prevAnchor = lastStrokeEraserPoint ?: newPoints.first()
      val nextCursor = newPoints.last()
      lastStrokeEraserPoint = nextCursor
      _state.update { current ->
        val eraserRadius = (current.eraserThicknessPx * 0.5f).coerceAtLeast(3f)
        val remaining =
          StrokeEraseHelper.eraseTouchedStrokesBatch(
            strokes = current.strokes,
            initialAnchor = prevAnchor,
            points = newPoints,
            eraserRadius = eraserRadius,
          )
        current.copy(
          strokes = remaining,
          eraserCursorPosition = nextCursor,
        )
      }
      return
    }

    if (isAreaErasingGesture) {
      lastAreaEraserPoint = newPoints.last()
    }

    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      var runningLast = active.points.lastOrNull()
      val filtered = ArrayList<Offset>(newPoints.size)
      for (candidate in newPoints) {
        if (runningLast == null || (candidate - runningLast).getDistanceSquared() >= 4f) {
          filtered.add(candidate)
          runningLast = candidate
        }
      }
      val nextCursor = if (active.isEraser) newPoints.last() else null
      if (filtered.isEmpty()) {
        return@update if (active.isEraser) {
          current.copy(eraserCursorPosition = nextCursor)
        } else {
          current
        }
      }
      current.copy(
        activeStroke = active.copy(points = active.points + filtered),
        eraserCursorPosition = nextCursor,
      )
    }
  }

  fun finishStroke() {
    if (isStrokeErasingGesture) {
      val preSnapshot = preStrokeEraseSnapshot
      clearEraseTracking()
      _state.update { current ->
        val deletedAny = preSnapshot != null && current.strokes.size < preSnapshot.size
        current.copy(
          undoHistory =
            if (preSnapshot != null && deletedAny) current.undoHistory + listOf(preSnapshot)
            else current.undoHistory,
          redoHistory = if (deletedAny) emptyList() else current.redoHistory,
          activeStroke = null,
          eraserCursorPosition = null,
        )
      }
      mathStrokeBuffer.syncWithLiveStrokes(_state.value.strokes)
      if (preSnapshot != null && _state.value.strokes.size < preSnapshot.size) {
        _brushMathCandidate.value = null
        publishMathLiveStrokeIds()
      }
      return
    }

    val preAreaSnapshot = if (isAreaErasingGesture) preAreaEraseSnapshot else null
    val preRefineSnapshot = preRefineStrokesSnapshot
    val insertBeforeId = pendingInsertBeforeStrokeId
    val startedAtMs = activeStrokeStartTimeMs
    val nowMs = System.currentTimeMillis()
    activeStrokeStartTimeMs = 0L
    clearEraseTracking()
    var committedStroke: DrawingStroke? = null
    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      committedStroke = active
      val undoBase = preAreaSnapshot ?: preRefineSnapshot ?: current.strokes
      val insertIdx =
        if (insertBeforeId != null) {
          current.strokes.indexOfFirst { it.id == insertBeforeId }
        } else {
          -1
        }
      val nextStrokes =
        if (insertIdx >= 0) {
          current.strokes.toMutableList().apply { add(insertIdx, active) }.toList()
        } else {
          current.strokes + active
        }
      current.copy(
        undoHistory = current.undoHistory + listOf(undoBase),
        strokes = nextStrokes,
        redoHistory = emptyList(),
        activeStroke = null,
        eraserCursorPosition = null,
      )
    }
    val recordedStroke = committedStroke
    if (recordedStroke != null && recordedStroke.tool == DrawingTool.ERASER) {
      val erasedAny = mathStrokeBuffer.removeTouchedByEraserStroke(recordedStroke)
      _brushMathCandidate.value = null
      if (erasedAny) {
        publishMathLiveStrokeIds()
      }
    } else if (recordedStroke != null && recordedStroke.tool == DrawingTool.BRUSH) {
      val safeStartMs =
        if (startedAtMs in 1L..nowMs && (nowMs - startedAtMs) <= 60_000L) startedAtMs
        else nowMs - 80L
      mathStrokeBuffer.syncWithLiveStrokes(_state.value.strokes)
      mathStrokeBuffer.recordStroke(
        stroke = recordedStroke,
        startTimeMs = safeStartMs,
        endTimeMs = nowMs,
        renderScale = 1f,
      )
      if (_state.value.mathFunctionsDetectionEnabled) {
        val snapshot = mathStrokeBuffer.snapshot()
        if (FreeCanvasMath2DAnalyzer.detectEqualsSign(snapshot, recordedStroke.id) != null) {
          _brushMathCandidate.value = (nextBrushMathCandidateToken++ to snapshot)
        }
      }
    }
  }

  fun refineActiveStroke(): Boolean {
    var refinedApplied = false
    _state.update { current ->
      if (!current.shapeAutoCorrectionEnabled || current.isScreenInteractable) {
        return@update current
      }
      if (preRefineStrokesSnapshot != null) {
        return@update current
      }
      val active = current.activeStroke ?: return@update current
      if (active.isEraser) return@update current
      if (active.points.size > ShapeCorrector.MAX_RAW_POINTS_FOR_CORRECTION) {
        return@update current
      }
      val baseStrokes = current.strokes
      val contextual =
        runCatching {
          ShapeCorrector.refineWithContext(
            rawPoints = active.points,
            existingStrokes = baseStrokes,
            activeTool = active.tool,
            activeColor = active.color,
            alignToEightAxis = current.alignToEightAxisEnabled,
          )
        }.getOrNull() ?: return@update current
      preRefineStrokesSnapshot = baseStrokes
      val refined = contextual.refined
      val updatedExisting =
        if (contextual.consumedStrokeIds.isNotEmpty()) {
          baseStrokes.filterNot { it.id in contextual.consumedStrokeIds }
        } else {
          baseStrokes
        }
      val extraStrokes =
        contextual.additionalShapes.map { add ->
          DrawingStroke(
            id = nextStrokeId++,
            points = add.points,
            color = active.color,
            strokeWidthPx = active.strokeWidthPx,
            tool = active.tool,
            useSharpSegments = add.useSharpSegments,
            isFilled = add.isFilled,
          )
        }
      val insertIdx =
        if (contextual.insertBeforeStrokeId != null) {
          updatedExisting.indexOfFirst { it.id == contextual.insertBeforeStrokeId }
        } else {
          -1
        }
      val mergedExisting =
        if (extraStrokes.isEmpty()) {
          updatedExisting
        } else if (insertIdx >= 0) {
          updatedExisting.toMutableList().apply { addAll(insertIdx, extraStrokes) }.toList()
        } else {
          updatedExisting + extraStrokes
        }
      pendingInsertBeforeStrokeId = contextual.insertBeforeStrokeId
      val combinedSparkles =
        (refined.sparkleAnchors + contextual.additionalShapes.flatMap { it.sparkleAnchors }).distinct()
      refinedApplied = true
      current.copy(
        strokes = mergedExisting,
        activeStroke =
          active.copy(
            points = refined.points,
            useSharpSegments = refined.useSharpSegments,
            isFilled = refined.isFilled,
          ),
        shapeCorrectionSparkle =
          ShapeCorrectionSparkle(
            id = nextSparkleId++,
            points = combinedSparkles,
            accentColor = active.color.copy(alpha = 1f),
            timestampMs = System.currentTimeMillis(),
          ),
      )
    }
    return refinedApplied
  }

  fun cancelActiveStroke() {
    val rollbackStrokes =
      when {
        isStrokeErasingGesture -> preStrokeEraseSnapshot
        isAreaErasingGesture -> preAreaEraseSnapshot
        preRefineStrokesSnapshot != null -> preRefineStrokesSnapshot
        else -> null
      }
    clearEraseTracking()
    _state.update { current ->
      current.copy(
        strokes = rollbackStrokes ?: current.strokes,
        activeStroke = null,
        eraserCursorPosition = null,
      )
    }
    if (rollbackStrokes != null) {
      mathStrokeBuffer.syncWithLiveStrokes(
        liveStrokes = _state.value.strokes,
        restoreMissing = true,
        renderScale = 1f,
      )
    }
  }

  fun undo() {
    clearEraseTracking()
    _state.update { current ->
      if (current.undoHistory.isEmpty()) return@update current
      val previousStrokes = current.undoHistory.last()
      current.copy(
        strokes = previousStrokes,
        undoHistory = current.undoHistory.dropLast(1),
        redoHistory = current.redoHistory + listOf(current.strokes),
        activeStroke = null,
        eraserCursorPosition = null,
      )
    }
    mathStrokeBuffer.syncWithLiveStrokes(
      liveStrokes = _state.value.strokes,
      restoreMissing = true,
      renderScale = 1f,
    )
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
  }

  fun redo() {
    clearEraseTracking()
    _state.update { current ->
      if (current.redoHistory.isEmpty()) return@update current
      val restoredStrokes = current.redoHistory.last()
      current.copy(
        strokes = restoredStrokes,
        undoHistory = current.undoHistory + listOf(current.strokes),
        redoHistory = current.redoHistory.dropLast(1),
        activeStroke = null,
        eraserCursorPosition = null,
      )
    }
    mathStrokeBuffer.syncWithLiveStrokes(
      liveStrokes = _state.value.strokes,
      restoreMissing = true,
      renderScale = 1f,
    )
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
  }

  fun clearCanvas() {
    clearEraseTracking()
    mathStrokeBuffer.clear()
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
    _state.update {
      it.copy(
        strokes = emptyList(),
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        isScreenInteractable = false,
        eraserCursorPosition = null,
        shapeCorrectionSparkle = null,
      )
    }
  }

  fun resetOverlaySession() {
    clearEraseTracking()
    mathStrokeBuffer.clear()
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
    _state.update {
      it.copy(
        strokes = emptyList(),
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        selectedTool = DrawingTool.BRUSH,
        previousToolBeforeTouch = DrawingTool.BRUSH,
        brushThicknessPx = it.savedBrushThicknessPx,
        highlightThicknessPx = it.savedHighlightThicknessPx,
        isOverlayActive = false,
        isScreenInteractable = false,
        eraserCursorPosition = null,
        shapeCorrectionSparkle = null,
        gestureFeedback = null,
        gestureHudMessage = null,
        gestureHudTimestamp = 0L,
      )
    }
  }

  fun toggleTouchMode() {
    clearEraseTracking()
    _state.update { current ->
      if (current.isScreenInteractable) {
        current.copy(
          isScreenInteractable = false,
          selectedTool = current.previousToolBeforeTouch,
          activeStroke = null,
          eraserCursorPosition = null,
        )
      } else {
        current.copy(
          isScreenInteractable = true,
          previousToolBeforeTouch = current.selectedTool,
          activeStroke = null,
          eraserCursorPosition = null,
        )
      }
    }
  }

  /**
   * Enables pass-through Touch mode without reverting to the previous tool if already active.
   */
  fun enableTouchMode() {
    clearEraseTracking()
    _state.update { current ->
      if (current.isScreenInteractable) {
        current
      } else {
        current.copy(
          isScreenInteractable = true,
          previousToolBeforeTouch = current.selectedTool,
          activeStroke = null,
          eraserCursorPosition = null,
        )
      }
    }
  }

  fun setOverlayActive(active: Boolean) {
    clearEraseTracking()
    _state.update {
      it.copy(
        isOverlayActive = active,
        selectedTool = if (active) DrawingTool.BRUSH else it.selectedTool,
        previousToolBeforeTouch = if (active) DrawingTool.BRUSH else it.previousToolBeforeTouch,
        isScreenInteractable = if (active) false else it.isScreenInteractable,
        activeStroke = null,
        eraserCursorPosition = null,
      )
    }
  }

  fun onThreeFingerGesture() {
    clearEraseTracking()
    _state.update { current ->
      val nextInteractable = !current.isScreenInteractable
      val restoredTool =
        if (!nextInteractable) current.previousToolBeforeTouch else current.selectedTool
      val nextPreviousTool =
        if (nextInteractable) current.selectedTool else current.previousToolBeforeTouch
      val exitMessage =
        when (restoredTool) {
          DrawingTool.BRUSH -> "Brush Active"
          DrawingTool.HIGHLIGHTER -> "Highlighter Active"
          DrawingTool.ERASER -> "Eraser Active"
        }
      current.copy(
        activeStroke = null,
        eraserCursorPosition = null,
        isScreenInteractable = nextInteractable,
        selectedTool = restoredTool,
        previousToolBeforeTouch = nextPreviousTool,
        gestureHudMessage = if (nextInteractable) "Touch Mode Active" else exitMessage,
        gestureHudTimestamp = System.currentTimeMillis(),
      )
    }
  }

  fun onPinchSelectTool(tool: DrawingTool) {
    clearEraseTracking()
    _state.update {
      it.copy(
        activeStroke = null,
        eraserCursorPosition = null,
        selectedTool = tool,
        previousToolBeforeTouch = tool,
        isScreenInteractable = false,
        gestureHudMessage =
          when (tool) {
            DrawingTool.BRUSH -> "Brush Selected"
            DrawingTool.HIGHLIGHTER -> "Highlighter Selected"
            DrawingTool.ERASER -> "Eraser Selected"
          },
        gestureHudTimestamp = System.currentTimeMillis(),
      )
    }
  }

  fun executeGestureAction(
    action: GestureAction,
    feedbackPoints: List<Offset> = emptyList(),
    feedbackKind: GestureFeedbackKind = GestureFeedbackKind.TAP_CHORD,
    feedbackTapCount: Int = 1,
    feedbackSwipeDeltaY: Float = 0f,
    feedbackSwipeDeltaX: Float = 0f,
    onToggleOverlayCollapse: () -> Boolean = { false },
    onCloseOverlay: () -> Unit = {},
    onOpenGesturePopup: (GestureAction) -> Unit = {},
  ) {
    when (action) {
      GestureAction.NONE -> return
      GestureAction.SELECT_BRUSH -> onPinchSelectTool(DrawingTool.BRUSH)
      GestureAction.SELECT_HIGHLIGHTER -> onPinchSelectTool(DrawingTool.HIGHLIGHTER)
      GestureAction.SELECT_ERASER -> onPinchSelectTool(DrawingTool.ERASER)
      GestureAction.TOGGLE_TOUCH_MODE -> onThreeFingerGesture()
      GestureAction.UNDO -> {
        undo()
        showGestureHud("Undo")
      }
      GestureAction.REDO -> {
        redo()
        showGestureHud("Redo")
      }
      GestureAction.CLEAR_CANVAS -> {
        clearCanvas()
        showGestureHud("Canvas Cleared")
      }
      GestureAction.TOGGLE_OVERLAY_COLLAPSE -> {
        val collapsedNow = onToggleOverlayCollapse()
        showGestureHud(if (collapsedNow) "Overlay Collapsed" else "Overlay Expanded")
      }
      GestureAction.CLOSE_OVERLAY -> onCloseOverlay()
      GestureAction.TOGGLE_OVERLAY_DIRECTION -> {
        val next =
          if (_state.value.overlayDirection == OverlayDirection.VERTICAL) {
            OverlayDirection.HORIZONTAL
          } else {
            OverlayDirection.VERTICAL
          }
        setOverlayDirection(next)
        showGestureHud(
          if (next == OverlayDirection.HORIZONTAL) "Overlay: Horizontal" else "Overlay: Vertical"
        )
      }
      GestureAction.TOGGLE_HORIZONTAL_LTR -> {
        val next = !_state.value.horizontalLeftToRight
        setHorizontalLeftToRight(next)
        showGestureHud(if (next) "Left-to-Right On" else "Left-to-Right Off")
      }
      GestureAction.TOGGLE_STROKE_ERASER -> {
        val next = !_state.value.strokeEraserEnabled
        setStrokeEraserEnabled(next)
        showGestureHud(if (next) "Stroke Eraser On" else "Stroke Eraser Off")
      }
      GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION -> {
        val next = !_state.value.shapeAutoCorrectionEnabled
        setShapeAutoCorrectionEnabled(next)
        showGestureHud(if (next) "Shape Correction On" else "Shape Correction Off")
      }
      GestureAction.OPEN_OVERLAY_SIZE_PICKER,
      GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER,
      GestureAction.OPEN_BRUSH_SIZE_SLIDER,
      GestureAction.OPEN_BRUSH_COLOR_PICKER,
      GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER,
      GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER,
      GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER,
      GestureAction.OPEN_ERASER_SIZE_SLIDER,
      GestureAction.OPEN_GESTURE_SETTINGS -> onOpenGesturePopup(action)
    }
    if (feedbackPoints.isNotEmpty()) {
      _state.update {
        it.copy(
          gestureFeedback =
            GestureFeedbackEvent(
              id = nextGestureFeedbackId++,
              points = feedbackPoints,
              kind = feedbackKind,
              action = action,
              tapCount = feedbackTapCount,
              swipeDeltaY = feedbackSwipeDeltaY,
              swipeDeltaX = feedbackSwipeDeltaX,
              timestampMs = System.currentTimeMillis(),
            )
        )
      }
    }
  }

  private fun showGestureHud(message: String) {
    _state.update {
      it.copy(
        gestureHudMessage = message,
        gestureHudTimestamp = System.currentTimeMillis(),
      )
    }
  }

  private fun clearEraseTracking() {
    isStrokeErasingGesture = false
    lastStrokeEraserPoint = null
    preStrokeEraseSnapshot = null
    isAreaErasingGesture = false
    lastAreaEraserPoint = null
    preAreaEraseSnapshot = null
    preRefineStrokesSnapshot = null
    pendingInsertBeforeStrokeId = null
  }

  private fun eraseTouchedStrokes(
    strokes: List<DrawingStroke>,
    segA: Offset,
    segB: Offset,
    eraserRadius: Float,
  ): List<DrawingStroke> = StrokeEraseHelper.eraseTouchedStrokes(strokes, segA, segB, eraserRadius)

  private fun persistThickness(tool: DrawingTool, value: Float) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          when (tool) {
            DrawingTool.BRUSH -> prefs[KEY_BRUSH_THICKNESS] = value
            DrawingTool.HIGHLIGHTER -> prefs[KEY_HIGHLIGHT_THICKNESS] = value
            DrawingTool.ERASER -> prefs[KEY_ERASER_THICKNESS] = value
          }
        }
      }
    }
  }

  private fun persistColor(color: Color) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_SELECTED_COLOR] = color.toArgb() }
      }
    }
  }

  private fun persistHighlightColor(color: Color) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs ->
          prefs[KEY_SELECTED_HIGHLIGHT_COLOR] = color.toArgb()
        }
      }
    }
  }

  private fun persistPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_PALETTE_COLORS] = serialized }
      }
    }
  }

  private fun persistHighlightPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.drawingDataStore.edit { prefs -> prefs[KEY_HIGHLIGHT_PALETTE_COLORS] = serialized }
      }
    }
  }

  private fun serializeGestureBindings(bindings: Map<GestureTrigger, GestureAction>): String =
    bindings.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }

  private fun parseGestureBindings(raw: String?): Map<GestureTrigger, GestureAction>? {
    if (raw.isNullOrBlank()) return null
    val merged = GestureDefaults.defaultBindings.toMutableMap()
    raw.split(";").forEach { entry ->
      val parts = entry.split("=")
      if (parts.size == 2) {
        val trigger = runCatching { GestureTrigger.valueOf(parts[0]) }.getOrNull()
        val action = runCatching { GestureAction.valueOf(parts[1]) }.getOrNull()
        if (trigger != null && action != null) {
          merged[trigger] = action
        }
      }
    }
    return merged
  }

  companion object {
    const val MIN_THICKNESS_PX = 1f
    const val MAX_THICKNESS_PX = 50f
    const val MIN_HIGHLIGHT_THICKNESS_PX = 5f
    const val MAX_HIGHLIGHT_THICKNESS_PX = 120f
    const val MIN_ERASER_THICKNESS_PX = 5f
    const val MAX_ERASER_THICKNESS_PX = 160f
    const val DEFAULT_ERASER_THICKNESS_PX = 50f
    const val MIN_HIGHLIGHT_OPACITY_PERCENT = 10
    const val MAX_HIGHLIGHT_OPACITY_PERCENT = 100

    private val KEY_BRUSH_THICKNESS = floatPreferencesKey("brush_thickness_px")
    private val KEY_HIGHLIGHT_THICKNESS = floatPreferencesKey("highlight_thickness_px")
    private val KEY_HIGHLIGHT_OPACITY_PERCENT = intPreferencesKey("highlight_opacity_percent")
    private val KEY_ERASER_THICKNESS = floatPreferencesKey("eraser_thickness_px")
    private val KEY_SELECTED_COLOR = intPreferencesKey("selected_color_argb")
    private val KEY_SELECTED_HIGHLIGHT_COLOR = intPreferencesKey("selected_highlight_color_argb")
    private val KEY_OVERLAY_DIRECTION = stringPreferencesKey("overlay_direction")
    private val KEY_HORIZONTAL_LTR = booleanPreferencesKey("horizontal_ltr")
    private val KEY_OVERLAY_SIZE = stringPreferencesKey("overlay_size")
    private val KEY_OVERLAY_TRANSPARENCY = stringPreferencesKey("overlay_transparency")
    private val KEY_DOUBLE_CLICK_TO_COLLAPSE =
      booleanPreferencesKey("double_click_to_collapse_enabled")
    private val KEY_AUTO_COLLAPSE_OVERLAY = booleanPreferencesKey("auto_collapse_overlay_enabled")
    private val KEY_FAST_STARTUP_ENABLED = booleanPreferencesKey("fast_startup_enabled")
    private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
    private val KEY_APP_LANGUAGE_INITIALIZED = booleanPreferencesKey("app_language_initialized")
    private val KEY_STROKE_ERASER = booleanPreferencesKey("stroke_eraser_enabled")
    private val KEY_SHAPE_AUTO_CORRECTION = booleanPreferencesKey("shape_auto_correction_enabled")
    private val KEY_ALIGN_TO_EIGHT_AXIS = booleanPreferencesKey("align_to_eight_axis_enabled")
    private val KEY_MATH_FUNCTIONS_DETECTION =
      booleanPreferencesKey("math_functions_detection_enabled")
    private val KEY_SCREEN_ALWAYS_ON = booleanPreferencesKey("screen_always_on")
    private val KEY_AUTO_HIDE_TOPBAR_IN_FREE_CANVAS =
      booleanPreferencesKey("auto_hide_topbar_in_free_canvas")
    private val KEY_ROTATE_SCREEN_INDEPENDENTLY =
      booleanPreferencesKey("rotate_screen_independently")
    private val KEY_DISABLE_BLUR = booleanPreferencesKey("disable_blur")
    private val KEY_ENABLE_BLUR = booleanPreferencesKey("enable_blur")
    private val KEY_ENHANCED_BLUR = booleanPreferencesKey("enhanced_blur_enabled")
    private val KEY_SYNC_SETTINGS_ENABLED = booleanPreferencesKey("sync_settings_enabled")
    private val KEY_EASTER_EGG_DISCOVERED = booleanPreferencesKey("easter_egg_discovered")
    private val KEY_EASTER_EGG_ENABLED = booleanPreferencesKey("easter_egg_enabled")
    private val KEY_GESTURE_BINDINGS = stringPreferencesKey("gesture_bindings_v1")
    private val KEY_PALETTE_COLORS = stringPreferencesKey("palette_colors_argb")
    private val KEY_HIGHLIGHT_PALETTE_COLORS = stringPreferencesKey("highlight_palette_colors_argb")

    @Volatile private var instance: DrawingRepository? = null

    fun getInstance(context: Context): DrawingRepository {
      return instance
        ?: synchronized(this) {
          instance ?: DrawingRepository(context.applicationContext).also { instance = it }
        }
    }

    internal const val LAUNCH_OVERLAY_SHORTCUT_ID = "dyn_launch_overlay"
    internal const val FREE_CANVAS_SHORTCUT_ID = "dyn_open_free_canvas"
    internal const val WATER_CANVAS_SHORTCUT_ID = "open_water_canvas"
    internal const val ACTION_LAUNCH_OVERLAY_SHORTCUT =
      "com.sc.ACTION_LAUNCH_OVERLAY_SHORTCUT"
    internal const val ACTION_OPEN_FREE_CANVAS_SHORTCUT =
      "com.sc.ACTION_OPEN_FREE_CANVAS_SHORTCUT"
    internal const val ACTION_OPEN_WATER_CANVAS_SHORTCUT =
      "com.sc.ACTION_OPEN_WATER_CANVAS_SHORTCUT"

    internal fun syncSystemShortcuts(
      context: Context,
      waterCanvasEnabled: Boolean,
      language: AppLanguage = getInstance(context).state.value.appLanguage,
    ) {
      val localizedCtx = com.sc.ui.theme.createLocalizedContext(context, language)
      val launchOverlayShortcut =
        ShortcutInfoCompat.Builder(context, LAUNCH_OVERLAY_SHORTCUT_ID)
          .setShortLabel(localizedCtx.getString(R.string.launch_overlay))
          .setLongLabel(localizedCtx.getString(R.string.launch_overlay))
          .setIcon(
            IconCompat.createWithResource(context, R.drawable.ic_shortcut_launch_overlay)
          )
          .setRank(0)
          .setIntent(
            Intent(ACTION_LAUNCH_OVERLAY_SHORTCUT).apply {
              setClassName(context, "com.sc.overlay.QuickTileLaunchActivity")
            }
          )
          .build()

      val freeCanvasShortcut =
        ShortcutInfoCompat.Builder(context, FREE_CANVAS_SHORTCUT_ID)
          .setShortLabel(localizedCtx.getString(R.string.free_canvas_button))
          .setLongLabel(localizedCtx.getString(R.string.free_canvas_button))
          .setIcon(
            IconCompat.createWithResource(context, R.drawable.ic_shortcut_free_canvas)
          )
          .setRank(1)
          .setIntent(
            Intent(ACTION_OPEN_FREE_CANVAS_SHORTCUT).apply {
              setClassName(context, "com.sc.MainActivity")
            }
          )
          .build()

      val shortcuts = mutableListOf(launchOverlayShortcut, freeCanvasShortcut)
      val waterCanvasShortcut =
        if (waterCanvasEnabled) {
          ShortcutInfoCompat.Builder(context, WATER_CANVAS_SHORTCUT_ID)
            .setShortLabel(localizedCtx.getString(R.string.water_canvas_title))
            .setLongLabel(localizedCtx.getString(R.string.water_canvas_title))
            .setIcon(
              IconCompat.createWithResource(context, R.drawable.ic_shortcut_water_canvas)
            )
            .setRank(2)
            .setIntent(
              Intent(ACTION_OPEN_WATER_CANVAS_SHORTCUT).apply {
                setClassName(context, "com.sc.MainActivity")
              }
            )
            .build()
            .also { shortcuts.add(it) }
        } else {
          null
        }

      // Apply each ShortcutManager operation independently so a launcher quirk on one call
      // cannot block the other dynamic shortcuts from publishing or translating.
      runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
      runCatching { ShortcutManagerCompat.updateShortcuts(context, shortcuts) }
      if (waterCanvasShortcut != null) {
        runCatching { ShortcutManagerCompat.enableShortcuts(context, listOf(waterCanvasShortcut)) }
      } else {
        runCatching {
          ShortcutManagerCompat.removeDynamicShortcuts(context, listOf(WATER_CANVAS_SHORTCUT_ID))
        }
        runCatching {
          ShortcutManagerCompat.disableShortcuts(
            context,
            listOf(WATER_CANVAS_SHORTCUT_ID),
            localizedCtx.getString(R.string.water_canvas_shortcut_disabled_message),
          )
        }
      }
    }

    internal fun syncWaterCanvasSystemShortcut(
      context: Context,
      enabled: Boolean,
      language: AppLanguage = getInstance(context).state.value.appLanguage,
    ) {
      syncSystemShortcuts(context = context, waterCanvasEnabled = enabled, language = language)
    }

    fun createForTesting(): DrawingRepository = DrawingRepository(null)

    internal fun createForTesting(context: Context): DrawingRepository =
      DrawingRepository(context.applicationContext)
  }
}
