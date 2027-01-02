package com.sc.freecanvas

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.datastore.preferences.core.edit
import com.sc.AppCacheManager
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackEvent
import com.sc.drawing.GestureFeedbackKind
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.ShapeCorrectionSparkle
import com.sc.drawing.ShapeCorrector
import com.sc.drawing.SharedCanvasSettings
import com.sc.drawing.StrokeEraseHelper
import java.io.File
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
import kotlinx.coroutines.withContext

class FreeCanvasRepository private constructor(private val appContext: Context?) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val initialSystemDark =
    appContext != null &&
      (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
      Configuration.UI_MODE_NIGHT_YES
  private val _state = MutableStateFlow(FreeCanvasUiState(isDarkTheme = initialSystemDark))
  val state: StateFlow<FreeCanvasUiState> = _state.asStateFlow()
  private val _liveEraserCursorCanvasPosition = MutableStateFlow<Offset?>(null)
  val liveEraserCursorCanvasPosition: StateFlow<Offset?> =
    _liveEraserCursorCanvasPosition.asStateFlow()
  private val _systemBarRevealToken = MutableStateFlow(0L)
  val systemBarRevealToken: StateFlow<Long> = _systemBarRevealToken.asStateFlow()

  private var nextStrokeId = 1L
  private var nextTextId = 1L
  private var nextImageId = 1L
  private var nextZOrder = 1L
  private var nextSparkleId = 1L
  private var nextGestureFeedbackId = 1L
  private var nextSaveSlotId = 1L
  private var nextBookmarkId = 1L
  @Volatile private var prefsLoaded = false
  @Volatile private var userResetWorkspaceExplicitly = false
  @Volatile private var openSlotRequestedBeforeLoad = false
  @Volatile private var pendingOpenSlotIdBeforeLoad: Long? = null
  @Volatile private var isShowingCachedMenuStubs = false
  @Volatile private var cachedMenuIndexEntries: List<SaveSlotCacheEntry> = emptyList()
  private val indexCacheLock = Any()
  private val initialLoadDeferred = CompletableDeferred<Unit>()
  private val expediteLoadSignal = CompletableDeferred<Unit>()
  private var isStrokeErasingGesture = false
  private var lastStrokeEraserPoint: Offset? = null
  private var preStrokeEraseSnapshot: List<DrawingStroke>? = null
  private var isAreaErasingGesture = false
  private var preAreaEraseSnapshot: List<DrawingStroke>? = null
  private var preRefineStrokesSnapshot: List<DrawingStroke>? = null
  private var pendingInsertBeforeStrokeId: Long? = null
  private var rawSelectedTextRotationDeg = 0f
  private var preEditTextSnapshot: List<FreeCanvasTextItem>? = null
  private var preTransformTextSnapshot: List<FreeCanvasTextItem>? = null
  private var preTransformImageSnapshot: List<FreeCanvasImageItem>? = null
  private var preCropImageSnapshot: List<FreeCanvasImageItem>? = null
  private var rawSelectedImageRotationDeg = 0f
  private var draggingImagePointerView: Offset? = null
  private var prePlacedSliderSnapshot: List<FreeCanvasTextItem>? = null
  private var nextDeletingTextAnimId = 1L
  private var trashDropCenterView: Offset? = null
  private var trashDropRadiusPx: Float = 0f
  private var trashDefaultViewportCenterView: Offset? = null
  private var trashDefaultRadiusPx: Float = 0f
  private var draggingTextPointerView: Offset? = null
  private var activeStrokeStartedFromEdge = false
  private var activeStrokeStartTimeMs = 0L
  private var lastCommittedEdgeStrokeId: Long? = null
  private var lastCommittedEdgePreEraseStrokes: List<DrawingStroke>? = null
  private var lastCommittedEdgeTimeMs = 0L
  private var activeStrokeLockedPageIndex: Int? = null
  private var crossPageGesturePreSnapshot: List<DrawingStroke>? = null
  private var crossPageCommittedAnySegment: Boolean = false
  @Volatile internal var onSharedSettingsChanged: ((SharedCanvasSettings) -> Unit)? = null
  @Volatile private var isApplyingSyncedSettings = false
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

  init {
    val ctx = appContext
    if (ctx == null) {
      prefsLoaded = true
      expediteLoadSignal.complete(Unit)
      initialLoadDeferred.complete(Unit)
    } else {
      scope.launch {
        try {
          // Validate cache version metadata before hydrating Main Menu save stubs.
          AppCacheManager.validateAndPrepare(ctx)
          val fastCachedEntries = FreeCanvasSaveIndexCache.loadCachedEntries(ctx)
          if (fastCachedEntries.isNotEmpty()) {
            synchronized(indexCacheLock) { cachedMenuIndexEntries = fastCachedEntries }
            val stubSlots = fastCachedEntries.map(FreeCanvasSaveIndexCache::toStubSaveSlot)
            _state.update { current ->
              if (current.saveSlots.isEmpty() && !prefsLoaded) {
                isShowingCachedMenuStubs = true
                current.copy(saveSlots = stubSlots)
              } else {
                current
              }
            }
          }
          // Yield past MainActivity Frame 1 unless explicitly expedited (e.g., user opens Free Canvas or awaitInitialLoad).
          kotlinx.coroutines.withTimeoutOrNull(350L) { expediteLoadSignal.await() }
          val prefs = ctx.freeCanvasDataStore.data.first()
          val savedLightBgArgb = prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR]
          val savedDarkBgArgb = prefs[FreeCanvasPrefKeys.DARK_BG_COLOR]
          val savedBgOverrideArgb = prefs[FreeCanvasPrefKeys.BG_OVERRIDE_COLOR]
          val savedPageDecoration =
            prefs[FreeCanvasPrefKeys.PAGE_DECORATION]?.let { name ->
              runCatching { FreeCanvasPageDecoration.valueOf(name) }.getOrNull()
            }
          val savedPageDecorationType =
            prefs[FreeCanvasPrefKeys.PAGE_DECORATION_TYPE]?.let { name ->
              runCatching { FreeCanvasPageDecorationType.valueOf(name) }.getOrNull()
            }
          val savedPagePreset =
            prefs[FreeCanvasPrefKeys.PAGE_PRESET]?.let { FreeCanvasPagePreset.fromName(it) }
          val savedPageRotated = prefs[FreeCanvasPrefKeys.PAGE_ROTATED]
          val savedSeamlessPages = prefs[FreeCanvasPrefKeys.SEAMLESS_PAGES]
          val savedAutoAddPages = prefs[FreeCanvasPrefKeys.AUTO_ADD_PAGES]
          val savedAutoRemoveEmptyPages = prefs[FreeCanvasPrefKeys.AUTO_REMOVE_EMPTY_PAGES]
          val savedViewpointChangeMarker = prefs[FreeCanvasPrefKeys.VIEWPOINT_CHANGE_MARKER]
          val savedBrush =
            prefs[FreeCanvasPrefKeys.BRUSH_THICKNESS]?.coerceIn(
              DrawingRepository.MIN_THICKNESS_PX,
              DrawingRepository.MAX_THICKNESS_PX,
            )
          val savedHighlight =
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_THICKNESS]?.coerceIn(
              DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
              DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
            )
          val savedHighlightOpacity =
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_OPACITY_PERCENT]?.coerceIn(
              DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
              DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
            )
          val savedEraser =
            prefs[FreeCanvasPrefKeys.ERASER_THICKNESS]?.coerceIn(
              DrawingRepository.MIN_ERASER_THICKNESS_PX,
              DrawingRepository.MAX_ERASER_THICKNESS_PX,
            )
          val savedMathFunctionsDetection = prefs[FreeCanvasPrefKeys.MATH_FUNCTIONS_DETECTION]
          val savedRelativeScaling =
            prefs[FreeCanvasPrefKeys.RELATIVE_SIZE_SCALING]
              ?: prefs[FreeCanvasPrefKeys.RELATIVE_BRUSH_SCALING]
              ?: prefs[FreeCanvasPrefKeys.RELATIVE_HIGHLIGHT_SCALING]
              ?: prefs[FreeCanvasPrefKeys.RELATIVE_ERASER_SCALING]
          val savedColorArgb = prefs[FreeCanvasPrefKeys.SELECTED_COLOR]
          val savedHighlightColorArgb = prefs[FreeCanvasPrefKeys.SELECTED_HIGHLIGHT_COLOR]
          val savedDirection =
            prefs[FreeCanvasPrefKeys.OVERLAY_DIRECTION]?.let { name ->
              runCatching { OverlayDirection.valueOf(name) }.getOrNull()
            }
          val savedLtr = prefs[FreeCanvasPrefKeys.HORIZONTAL_LTR]
          val savedSize =
            prefs[FreeCanvasPrefKeys.OVERLAY_SIZE]?.let { name ->
              runCatching { OverlaySize.valueOf(name) }.getOrNull()
            }
          val savedTransparency =
            prefs[FreeCanvasPrefKeys.OVERLAY_TRANSPARENCY]?.let { name ->
              runCatching { OverlayTransparency.valueOf(name) }.getOrNull()
            }
          val savedDoubleClickToCollapse = prefs[FreeCanvasPrefKeys.DOUBLE_CLICK_TO_COLLAPSE]
          val savedAutoCollapseOverlay = prefs[FreeCanvasPrefKeys.AUTO_COLLAPSE_OVERLAY]
          val savedStrokeEraser = prefs[FreeCanvasPrefKeys.STROKE_ERASER]
          val savedShapeAutoCorrection = prefs[FreeCanvasPrefKeys.SHAPE_AUTO_CORRECTION]
          val savedAlignToEightAxis = prefs[FreeCanvasPrefKeys.ALIGN_TO_EIGHT_AXIS]
          val savedGestureBindings =
            FreeCanvasRepositoryPersistence.parseFreeCanvasGestureBindings(
              prefs[FreeCanvasPrefKeys.GESTURE_BINDINGS]
            )
          val v210TouchGestureMigrated =
            prefs[FreeCanvasPrefKeys.V210_TOUCH_MODE_GESTURE_MIGRATED] == true
          var migratedGestureBindings: Map<GestureTrigger, GestureAction>? = null
          val resolvedGestureBindings =
            if (!v210TouchGestureMigrated) {
              val base =
                (savedGestureBindings ?: FreeCanvasGestureDefaults.defaultBindings).toMutableMap()
              val existingHold = base[GestureTrigger.THREE_FINGER_HOLD]
              if (existingHold == null || existingHold == GestureAction.NONE) {
                base[GestureTrigger.THREE_FINGER_HOLD] = GestureAction.TOGGLE_TOUCH_MODE
                if (savedGestureBindings != null) {
                  migratedGestureBindings = base
                }
              }
              base
            } else {
              savedGestureBindings
            }
          val savedPalette =
            prefs[FreeCanvasPrefKeys.PALETTE_COLORS]
              ?.split(",")
              ?.mapNotNull { token -> token.toIntOrNull()?.let { Color(it) } }
              ?.takeIf { it.size == CanvasPalette.colors.size }
          val savedHighlightPalette =
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_PALETTE_COLORS]
              ?.split(",")
              ?.mapNotNull { token -> token.toIntOrNull()?.let { Color(it) } }
              ?.takeIf { it.size == CanvasHighlightPalette.colors.size }
          val loadedSaveSlots =
            FreeCanvasRepositoryPersistence.parseSaveSlotsJsonParallel(
              raw = prefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON],
              onSlotIdObserved = { slotId ->
                if (slotId >= nextSaveSlotId) nextSaveSlotId = slotId + 1L
              },
              onStrokeIdObserved = { rawStrokeId ->
                if (rawStrokeId >= nextStrokeId) nextStrokeId = rawStrokeId + 1L
              },
              onTextIdObserved = { rawTextId ->
                if (rawTextId >= nextTextId) nextTextId = rawTextId + 1L
              },
              onImageIdObserved = { rawImageId ->
                if (rawImageId >= nextImageId) nextImageId = rawImageId + 1L
              },
              onZOrderSync = { s, t, imgs -> syncNextZOrderFromContent(s, t, imgs) },
            )
          loadedSaveSlots.forEach { slot ->
            slot.bookmarks.forEach { bm ->
              if (bm.id >= nextBookmarkId) nextBookmarkId = bm.id + 1L
            }
          }
          val savedExportTreeUri =
            prefs[FreeCanvasPrefKeys.EXPORT_TREE_URI]?.takeIf { it.isNotBlank() }
          val savedExportLocationDisplay =
            prefs[FreeCanvasPrefKeys.EXPORT_LOCATION_DISPLAY]?.takeIf { it.isNotBlank() }
              ?: DEFAULT_EXPORT_LOCATION_DISPLAY
          val savedPreserveBg = prefs[FreeCanvasPrefKeys.PRESERVE_CANVAS_BACKGROUND]
          val savedAutoSaveEnabled = prefs[FreeCanvasPrefKeys.AUTO_SAVE_ENABLED]
          val savedAutoSaveManualOnly = prefs[FreeCanvasPrefKeys.AUTO_SAVE_MANUAL_SAVES_ONLY]
          val savedSaveViewpointEnabled = prefs[FreeCanvasPrefKeys.SAVE_VIEWPOINT_LOCATION]
          val savedTextFontSize =
            prefs[FreeCanvasPrefKeys.TEXT_FONT_SIZE]?.coerceIn(
              FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD,
              FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
            )
          val savedTextColorIndex =
            prefs[FreeCanvasPrefKeys.TEXT_COLOR_INDEX]?.coerceIn(
              0,
              FreeCanvasTextPalette.defaultPaletteColors.lastIndex,
            )
          val savedTextPalette =
            FreeCanvasRepositoryPersistence.parseTextPaletteColors(
              prefs[FreeCanvasPrefKeys.TEXT_PALETTE_COLORS]
            )
          val savedImportedFonts =
            FreeCanvasFontStorage.parseImportedFontsJson(
              prefs[FreeCanvasPrefKeys.IMPORTED_FONTS_JSON]
            )
          val savedTextFontOption =
            prefs[FreeCanvasPrefKeys.TEXT_FONT_OPTION]?.let { FreeCanvasFontOption.fromId(it) }
          val savedTextCustomFontId =
            prefs[FreeCanvasPrefKeys.TEXT_CUSTOM_FONT_ID]?.takeIf { customId ->
              savedImportedFonts.any { it.id == customId && it.hasNormal }
            }
          val savedCheckboxCheckedLineStyle =
            prefs[FreeCanvasPrefKeys.CHECKBOX_CHECKED_LINE_STYLE]?.let { name ->
              runCatching { CheckboxCheckedLineStyle.valueOf(name) }.getOrNull()
            }
          val savedLastThemeIsDark = prefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK]
          var adaptedSlotsAfterLoad: List<FreeCanvasSaveSlot>? = null
          var syncedThemeValue = false
          var bootstrapSlotCreatedId: Long? = null
          _state.update { current ->
            val resolvedBrush = savedBrush ?: current.savedBrushThicknessPx
            val resolvedHighlight = savedHighlight ?: current.savedHighlightThicknessPx
            val themeChangedSinceLastSave =
              savedLastThemeIsDark != null && savedLastThemeIsDark != current.isDarkTheme
            val themeAdaptedSlots =
              if (themeChangedSinceLastSave) {
                loadedSaveSlots
                  .map { slot ->
                    slot.copy(
                      strokes =
                        FreeCanvasRepositoryPersistence.adaptBrushStrokeColors(
                          strokes = slot.strokes,
                          fromDark = savedLastThemeIsDark,
                          toDark = current.isDarkTheme,
                        )
                    )
                  }
                  .also { adaptedSlotsAfterLoad = it }
              } else {
                loadedSaveSlots
              }
            val cleanedLoadedSlots = themeAdaptedSlots.filterNot(::isEmptyNonPdfSlot)
            if (cleanedLoadedSlots.size != themeAdaptedSlots.size) {
              adaptedSlotsAfterLoad = cleanedLoadedSlots
            }
            val syncedSlots =
              if (
                cleanedLoadedSlots.isEmpty() &&
                  (current.saveSlots.isEmpty() || isShowingCachedMenuStubs) &&
                  current.activeSaveSlotId == null &&
                  current.activePdfDocument == null &&
                  current.strokes.isEmpty() &&
                  current.textItems.none { it.text.isNotBlank() } &&
                  !userResetWorkspaceExplicitly
              ) {
                val bootstrapSlot1 = buildEmptyDefaultSlot(name = "Save 1")
                bootstrapSlotCreatedId = bootstrapSlot1.id
                listOf(bootstrapSlot1)
              } else {
                cleanedLoadedSlots
              }
            isShowingCachedMenuStubs = false
            val nextActiveSlotId =
              bootstrapSlotCreatedId ?: current.activeSaveSlotId
            syncedThemeValue = current.isDarkTheme
            current.copy(
              lightBackgroundColor =
                savedLightBgArgb?.let { Color(it) } ?: current.lightBackgroundColor,
              darkBackgroundColor =
                savedDarkBgArgb?.let { Color(it) } ?: current.darkBackgroundColor,
              activeBackgroundOverride = savedBgOverrideArgb?.let { Color(it) },
              pageDecoration = savedPageDecoration ?: current.pageDecoration,
              pageDecorationType = savedPageDecorationType ?: current.pageDecorationType,
              pagePreset = savedPagePreset ?: current.pagePreset,
              pageRotated = savedPageRotated ?: current.pageRotated,
              seamlessPages = savedSeamlessPages ?: current.seamlessPages,
              autoAddPagesEnabled = savedAutoAddPages ?: current.autoAddPagesEnabled,
              autoRemoveEmptyPagesEnabled =
                savedAutoRemoveEmptyPages ?: current.autoRemoveEmptyPagesEnabled,
              viewpointChangeMarkerEnabled =
                savedViewpointChangeMarker ?: current.viewpointChangeMarkerEnabled,
              saveSlots = syncedSlots,
              activeSaveSlotId = nextActiveSlotId,
              exportTreeUri = savedExportTreeUri,
              exportLocationDisplay = savedExportLocationDisplay,
              preserveCanvasBackground = savedPreserveBg ?: current.preserveCanvasBackground,
              autoSaveEnabled = savedAutoSaveEnabled ?: current.autoSaveEnabled,
              autoSaveManualSavesOnly =
                savedAutoSaveManualOnly ?: current.autoSaveManualSavesOnly,
              saveViewpointLocationEnabled =
                savedSaveViewpointEnabled ?: current.saveViewpointLocationEnabled,
              textFontSizeWorld = savedTextFontSize ?: current.textFontSizeWorld,
              selectedTextColorIndex = savedTextColorIndex ?: current.selectedTextColorIndex,
              textPaletteColors = savedTextPalette ?: current.textPaletteColors,
              defaultTextFont = savedTextFontOption ?: current.defaultTextFont,
              defaultCustomFontId = savedTextCustomFontId,
              checkboxCheckedLineStyle =
                savedCheckboxCheckedLineStyle ?: current.checkboxCheckedLineStyle,
              importedFonts = savedImportedFonts,
              brushThicknessPx = resolvedBrush,
              savedBrushThicknessPx = resolvedBrush,
              highlightThicknessPx = resolvedHighlight,
              savedHighlightThicknessPx = resolvedHighlight,
              highlightOpacityPercent = savedHighlightOpacity ?: current.highlightOpacityPercent,
              eraserThicknessPx = savedEraser ?: current.eraserThicknessPx,
              mathFunctionsDetectionEnabled =
                savedMathFunctionsDetection ?: current.mathFunctionsDetectionEnabled,
              relativeSizeScaling = savedRelativeScaling ?: current.relativeSizeScaling,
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
              strokeEraserEnabled = savedStrokeEraser ?: current.strokeEraserEnabled,
              shapeAutoCorrectionEnabled =
                savedShapeAutoCorrection ?: current.shapeAutoCorrectionEnabled,
              alignToEightAxisEnabled =
                savedAlignToEightAxis ?: current.alignToEightAxisEnabled,
              gestureBindings = resolvedGestureBindings ?: current.gestureBindings,
            )
          }
          prefsLoaded = true
          syncSaveIndexCacheIncrementally(_state.value.saveSlots)
          if (
            adaptedSlotsAfterLoad != null ||
              savedLastThemeIsDark != syncedThemeValue ||
              !v210TouchGestureMigrated
          ) {
            ctx.freeCanvasDataStore.edit { editPrefs ->
              if (savedLastThemeIsDark != syncedThemeValue) {
                editPrefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK] = syncedThemeValue
              }
              adaptedSlotsAfterLoad?.let { updatedSlots ->
                editPrefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON] =
                  FreeCanvasRepositoryPersistence.encodeSaveSlotsJson(updatedSlots)
              }
              if (!v210TouchGestureMigrated) {
                migratedGestureBindings?.let { updated ->
                  editPrefs[FreeCanvasPrefKeys.GESTURE_BINDINGS] =
                    FreeCanvasRepositoryPersistence.serializeGestureBindings(updated)
                }
                editPrefs[FreeCanvasPrefKeys.V210_TOUCH_MODE_GESTURE_MIGRATED] = true
              }
            }
          }
        } finally {
          prefsLoaded = true
          initialLoadDeferred.complete(Unit)
          val deferredOpenId = pendingOpenSlotIdBeforeLoad
          pendingOpenSlotIdBeforeLoad = null
          if (deferredOpenId != null) {
            val realIdx = _state.value.saveSlots.indexOfFirst { it.id == deferredOpenId }
            if (realIdx >= 0) {
              openSlotRequestedBeforeLoad = false
              loadFromSlot(realIdx)
            }
          }
          if (openSlotRequestedBeforeLoad) {
            openSlotRequestedBeforeLoad = false
            ensureInitialSlotOnOpen()
          }
          scope.launch {
            FreeCanvasPdfStorage.clearPdfViewCache(ctx)
            kotlinx.coroutines.delay(3_000L)
            FreeCanvasDcfCacheCleaner.pruneStaleCacheFiles(ctx.cacheDir, minAgeMs = 60_000L)
          }
        }
      }
    }
  }

  fun expediteInitialLoad() {
    expediteLoadSignal.complete(Unit)
  }

  suspend fun awaitInitialLoad() {
    expediteInitialLoad()
    initialLoadDeferred.await()
  }

  fun updateSystemDarkTheme(isDark: Boolean) {
    var changed = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    _state.update { current ->
      if (current.isDarkTheme == isDark) {
        current
      } else {
        changed = true
        val fromDark = current.isDarkTheme
        val updatedSlots =
          current.saveSlots.map { slot ->
            slot.copy(
              strokes =
                FreeCanvasRepositoryPersistence.adaptBrushStrokeColors(
                  slot.strokes,
                  fromDark = fromDark,
                  toDark = isDark,
                )
            )
          }
        updatedSlotsSnapshot = updatedSlots
        current.copy(
          isDarkTheme = isDark,
          activeBackgroundOverride = null,
          strokes =
            FreeCanvasRepositoryPersistence.adaptBrushStrokeColors(
              current.strokes,
              fromDark = fromDark,
              toDark = isDark,
            ),
          undoHistory =
            current.undoHistory.map { historySnap ->
              historySnap.copy(
                strokes =
                  FreeCanvasRepositoryPersistence.adaptBrushStrokeColors(
                    historySnap.strokes,
                    fromDark = fromDark,
                    toDark = isDark,
                  )
              )
            },
          redoHistory =
            current.redoHistory.map { historySnap ->
              historySnap.copy(
                strokes =
                  FreeCanvasRepositoryPersistence.adaptBrushStrokeColors(
                    historySnap.strokes,
                    fromDark = fromDark,
                    toDark = isDark,
                  )
              )
            },
          activeStroke =
            current.activeStroke?.let { active ->
              if (active.tool == DrawingTool.BRUSH && !active.isEraser) {
                active.copy(
                  color = adaptStrokeColorForThemeChange(active.color, fromDark, isDark)
                )
              } else {
                active
              }
            },
          saveSlots = updatedSlots,
        )
      }
    }
    if (changed && prefsLoaded) {
      appContext?.let { ctx ->
        scope.launch {
          ctx.freeCanvasDataStore.edit { prefs ->
            prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
            prefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK] = isDark
            val slotsToSave = updatedSlotsSnapshot
            if (slotsToSave != null) {
              prefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON] =
                FreeCanvasRepositoryPersistence.encodeSaveSlotsJson(
                  slotsToSave.filterNot(::isEmptyNonPdfSlot)
                )
            }
          }
        }
      }
    }
  }

  fun selectPresetBackgroundColor(color: Color) {
    val isLight = FreeCanvasBackgroundPresets.isLightColor(color)
    var resolvedOverride: Color? = null
    var resolvedLight = FreeCanvasBackgroundPresets.defaultLightColor
    var resolvedDark = FreeCanvasBackgroundPresets.defaultDarkColor
    _state.update { current ->
      val nextLight = if (isLight) color else current.lightBackgroundColor
      val nextDark = if (!isLight) color else current.darkBackgroundColor
      val matchesCurrentTheme = isLight == !current.isDarkTheme
      val nextOverride = if (matchesCurrentTheme) null else color
      resolvedLight = nextLight
      resolvedDark = nextDark
      resolvedOverride = nextOverride
      current.copy(
        lightBackgroundColor = nextLight,
        darkBackgroundColor = nextDark,
        activeBackgroundOverride = nextOverride,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR] = resolvedLight.toArgb()
          prefs[FreeCanvasPrefKeys.DARK_BG_COLOR] = resolvedDark.toArgb()
          val overrideColor = resolvedOverride
          if (overrideColor != null) {
            prefs[FreeCanvasPrefKeys.BG_OVERRIDE_COLOR] = overrideColor.toArgb()
          } else {
            prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
          }
        }
      }
    }
  }

  fun setCustomBackgroundColor(color: Color) {
    _state.update { current ->
      current.copy(
        lightBackgroundColor = color,
        darkBackgroundColor = color,
        activeBackgroundOverride = null,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          val argb = color.toArgb()
          prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR] = argb
          prefs[FreeCanvasPrefKeys.DARK_BG_COLOR] = argb
          prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
        }
      }
    }
  }

  fun resetCanvasBackgroundColor() {
    val lightDefault = FreeCanvasBackgroundPresets.defaultLightColor
    val darkDefault = FreeCanvasBackgroundPresets.defaultDarkColor
    _state.update { current ->
      current.copy(
        lightBackgroundColor = lightDefault,
        darkBackgroundColor = darkDefault,
        activeBackgroundOverride = null,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR] = lightDefault.toArgb()
          prefs[FreeCanvasPrefKeys.DARK_BG_COLOR] = darkDefault.toArgb()
          prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
        }
      }
    }
  }

  fun applyImportedBackgroundColors(
    lightBackgroundColor: Color? = null,
    darkBackgroundColor: Color? = null,
    activeBackgroundOverride: Color? = null,
    hasOverrideField: Boolean = false,
  ) {
    var resolvedLight = FreeCanvasBackgroundPresets.defaultLightColor
    var resolvedDark = FreeCanvasBackgroundPresets.defaultDarkColor
    var resolvedOverride: Color? = null
    _state.update { current ->
      resolvedLight = lightBackgroundColor ?: current.lightBackgroundColor
      resolvedDark = darkBackgroundColor ?: current.darkBackgroundColor
      resolvedOverride = if (hasOverrideField) activeBackgroundOverride else current.activeBackgroundOverride
      current.copy(
        lightBackgroundColor = resolvedLight,
        darkBackgroundColor = resolvedDark,
        activeBackgroundOverride = resolvedOverride,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR] = resolvedLight.toArgb()
          prefs[FreeCanvasPrefKeys.DARK_BG_COLOR] = resolvedDark.toArgb()
          val overrideColor = resolvedOverride
          if (overrideColor != null) {
            prefs[FreeCanvasPrefKeys.BG_OVERRIDE_COLOR] = overrideColor.toArgb()
          } else {
            prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
          }
        }
      }
    }
  }

  fun setPageDecoration(decoration: FreeCanvasPageDecoration) {
    _state.update { it.copy(pageDecoration = decoration) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PAGE_DECORATION] = decoration.name
        }
      }
    }
  }

  fun setPageDecorationType(decorationType: FreeCanvasPageDecorationType) {
    _state.update { it.copy(pageDecorationType = decorationType) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PAGE_DECORATION_TYPE] = decorationType.name
        }
      }
    }
  }

  fun setPagePreset(preset: FreeCanvasPagePreset) {
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val prevLayout = current.effectivePagedLayout
      if (prevLayout != null) {
        val nextLayout = prevLayout.copy(preset = preset)
        val newMeta =
          buildCanvasSchemaMetadataJson(
            canvasType = FreeCanvasType.PAGED,
            pagedLayout = nextLayout,
          )
        val withLayout = current.copy(pagePreset = preset, pagedLayout = nextLayout)
        val nextSlots =
          current.activeSaveSlotId?.let { activeId ->
            current.saveSlots.map { s ->
              if (s.id == activeId) s.copy(schemaMetadataJson = newMeta) else s
            }
          } ?: current.saveSlots
        if (nextSlots !== current.saveSlots) {
          updatedSlotsSnapshot = nextSlots
          currentDarkTheme = current.isDarkTheme
        }
        val (nextPan, nextZoom) =
          if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
            val equivDoc = nextLayout.toPdfDocumentEquivalent(current.seamlessPages)
            computePdfInitialPanAndZoom(equivDoc, current.viewportSize)
          } else {
            current.panOffset to current.zoom
          }
        withLayout.copy(
          saveSlots = nextSlots,
          panOffset = nextPan,
          zoom = nextZoom,
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else {
        current.copy(pagePreset = preset)
      }
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PAGE_PRESET] = preset.name
        }
      }
    }
  }

  fun setPageRotated(rotated: Boolean) {
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val prevLayout = current.effectivePagedLayout
      if (prevLayout != null) {
        val nextLayout = prevLayout.copy(rotated = rotated)
        val newMeta =
          buildCanvasSchemaMetadataJson(
            canvasType = FreeCanvasType.PAGED,
            pagedLayout = nextLayout,
          )
        val withLayout = current.copy(pageRotated = rotated, pagedLayout = nextLayout)
        val nextSlots =
          current.activeSaveSlotId?.let { activeId ->
            current.saveSlots.map { s ->
              if (s.id == activeId) s.copy(schemaMetadataJson = newMeta) else s
            }
          } ?: current.saveSlots
        if (nextSlots !== current.saveSlots) {
          updatedSlotsSnapshot = nextSlots
          currentDarkTheme = current.isDarkTheme
        }
        val (nextPan, nextZoom) =
          if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
            val equivDoc = nextLayout.toPdfDocumentEquivalent(current.seamlessPages)
            computePdfInitialPanAndZoom(equivDoc, current.viewportSize)
          } else {
            current.panOffset to current.zoom
          }
        withLayout.copy(
          saveSlots = nextSlots,
          panOffset = nextPan,
          zoom = nextZoom,
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else {
        current.copy(pageRotated = rotated)
      }
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PAGE_ROTATED] = rotated
        }
      }
    }
  }

  /**
   * Client-side display preference for Paged Canvas spacing (Separated vs Seamless).
   * Intentionally does NOT mutate any save slot or stroke/text coordinates.
   */
  fun setSeamlessPages(seamless: Boolean) {
    _state.update { current ->
      if (current.seamlessPages == seamless) current
      else current.copy(seamlessPages = seamless, panZoomRevision = current.panZoomRevision + 1)
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SEAMLESS_PAGES] = seamless
        }
      }
    }
  }

  fun setAutoAddPagesEnabled(enabled: Boolean) {
    _state.update { it.copy(autoAddPagesEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.AUTO_ADD_PAGES] = enabled
        }
      }
    }
  }

  fun setAutoRemoveEmptyPagesEnabled(enabled: Boolean) {
    _state.update { current ->
      val updated = current.copy(autoRemoveEmptyPagesEnabled = enabled)
      if (enabled) trimPagedCanvasEdgeEmptyPages(updated, animateTrimTransition = true)
      else updated
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.AUTO_REMOVE_EMPTY_PAGES] = enabled
        }
      }
    }
  }

  fun setViewpointChangeMarkerEnabled(enabled: Boolean) {
    _state.update { it.copy(viewpointChangeMarkerEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.VIEWPOINT_CHANGE_MARKER] = enabled
        }
      }
    }
  }

  fun centerViewpoint(animate: Boolean = true) {
    _state.update { current ->
      if (!current.isInfiniteCanvas) return@update current
      val targetPan =
        computeFreeCanvasCenteredPan(
          viewportSize = current.viewportSize,
          zoom = current.zoom,
          originCentered = true,
        )
      if (
        animate &&
          current.viewportSize.width > 0 &&
          current.viewportSize.height > 0 &&
          (current.panOffset - targetPan).getDistance() >= 0.25f
      ) {
        current.copy(
          pendingAnimatedPanTarget = targetPan,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
        )
      } else {
        current.copy(
          panOffset = targetPan,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
          viewportCentered = current.viewportSize.width > 0 && current.viewportSize.height > 0,
          panZoomRevision = current.panZoomRevision + 1L,
        )
      }
    }
  }

  fun consumeAnimatedPanTarget(token: Long) {
    _state.update { current ->
      if (
        current.pendingAnimatedPanToken == token &&
          (current.pendingAnimatedPanTarget != null || current.pendingAnimatedZoomTarget != null)
      ) {
        current.copy(pendingAnimatedPanTarget = null, pendingAnimatedZoomTarget = null)
      } else {
        current
      }
    }
  }

  fun currentVisiblePagedCanvasPageIndex(): Int {
    val current = _state.value
    val layout = current.effectivePagedLayout ?: return 0
    if (current.viewportSize.height <= 0) return 0
    val centerVisY =
      (current.viewportSize.height * 0.5f - current.panOffset.y) / current.renderScale
    return layout.pageIndexAtVisualY(centerVisY, current.seamlessPages)
  }

  fun currentVisiblePageIndex(): Int {
    val current = _state.value
    val pdfDoc = current.activePdfDocument
    if (pdfDoc != null) {
      if (current.viewportSize.height <= 0) return 0
      val centerWorldY =
        (current.viewportSize.height * 0.5f - current.panOffset.y) / current.renderScale
      return (pdfDoc.currentPageNumberAtWorldY(centerWorldY) - 1).coerceIn(0, (pdfDoc.pages.size - 1).coerceAtLeast(0))
    }
    return currentVisiblePagedCanvasPageIndex()
  }

  private fun findBestPdfPageIndexForY(doc: FreeCanvasPdfDocument, y: Float): Int {
    if (doc.pages.isEmpty()) return 0
    val safeY = if (y.isFinite()) y else 0f
    val halfGap = doc.pageGap * 0.5f
    for (i in doc.pages.indices) {
      if (safeY <= doc.pages[i].bottom + halfGap) return i
    }
    return doc.pages.lastIndex
  }

  /**
   * Inserts a blank page right after [afterPageIndex] (0-based) on the active Paged Canvas
   * or editable PDF canvas. Existing strokes, text items, image items, and bookmarks on
   * subsequent pages shift down accordingly. Original PDF files on disk are never modified.
   */
  fun appendPageAfter(afterPageIndex: Int): Int {
    var insertedPageIndex = -1
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val pdfDoc = current.activePdfDocument
      if (pdfDoc != null && !current.isPdfViewMode) {
        val safeAfter = afterPageIndex.coerceIn(0, (pdfDoc.pages.size - 1).coerceAtLeast(0))
        val newIdx = safeAfter + 1
        insertedPageIndex = newIdx
        val refPage = pdfDoc.pages.getOrNull(safeAfter) ?: pdfDoc.pages.firstOrNull()
        val (blankW, blankH) =
          if (refPage != null && refPage.width.isFinite() && refPage.height.isFinite() && refPage.width >= 32f && refPage.height >= 32f) {
            refPage.width to refPage.height
          } else {
            val (presetW, presetH) = current.pagePreset.resolvedSize(current.pageRotated)
            (presetW * 0.5f) to (presetH * 0.5f)
          }
        val blankPage =
          FreeCanvasPdfPage(
            pageIndex = newIdx,
            width = blankW,
            height = blankH,
            left = 0f,
            top = 0f,
            isBlankAppended = true,
            sourcePdfPageIndex = -1,
          )
        val updatedList = pdfDoc.pages.toMutableList()
        updatedList.add(newIdx.coerceIn(0, updatedList.size), blankPage)
        val nextDoc =
          FreeCanvasPdfDocument.rebuildLayout(
            pdfFileId = pdfDoc.pdfFileId,
            pages = updatedList,
            sourceFileName = pdfDoc.sourceFileName,
            preferredGap = pdfDoc.pageGap.takeIf { it > 0f },
          )
        fun shiftForOldPageIdx(oldIdx: Int): Pair<Float, Float> {
          val newPos = if (oldIdx >= newIdx) oldIdx + 1 else oldIdx
          val oldPage = pdfDoc.pages.getOrNull(oldIdx) ?: return 0f to 0f
          val mappedPage = nextDoc.pages.getOrNull(newPos) ?: return 0f to 0f
          return (mappedPage.left - oldPage.left) to (mappedPage.top - oldPage.top)
        }
        val nextStrokes =
          current.strokes.map { stroke ->
            val anchorY = stroke.points.firstOrNull()?.y ?: 0f
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, anchorY)
            val (dx, dy) = shiftForOldPageIdx(oldIdx)
            if (dx == 0f && dy == 0f) stroke
            else stroke.copy(points = stroke.points.map { pt -> Offset(pt.x + dx, pt.y + dy) })
          }
        val nextTexts =
          current.textItems.map { item ->
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, item.centerY)
            val (dx, dy) = shiftForOldPageIdx(oldIdx)
            if (dx == 0f && dy == 0f) item
            else item.copy(centerX = item.centerX + dx, centerY = item.centerY + dy)
          }
        val nextImages =
          current.imageItems.map { item ->
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, item.centerY)
            val (dx, dy) = shiftForOldPageIdx(oldIdx)
            if (dx == 0f && dy == 0f) item
            else item.copy(centerX = item.centerX + dx, centerY = item.centerY + dy)
          }
        val newMeta = nextDoc.toSchemaMetadataJson()
        val nextSlots =
          current.activeSaveSlotId?.let { activeId ->
            current.saveSlots.map { s ->
              if (s.id == activeId) {
                val shiftedBookmarks =
                  s.bookmarks.map { bm ->
                    if (!bm.isCoordinate && bm.pageNumber > safeAfter + 1) bm.copy(pageNumber = bm.pageNumber + 1)
                    else bm
                  }
                s.copy(
                  schemaMetadataJson = newMeta,
                  bookmarks = shiftedBookmarks,
                )
              } else {
                s
              }
            }
          } ?: current.saveSlots
        if (nextSlots !== current.saveSlots) {
          updatedSlotsSnapshot = nextSlots
          currentDarkTheme = current.isDarkTheme
        }
        val nextState =
          current.copy(
            activePdfDocument = nextDoc,
            strokes = nextStrokes,
            textItems = nextTexts,
            imageItems = nextImages,
            saveSlots = nextSlots,
            panZoomRevision = current.panZoomRevision + 1L,
          )
        return@update withRecomputedUnsavedChanges(nextState)
      }

      val layout = current.effectivePagedLayout ?: return@update current
      val safeAfter = afterPageIndex.coerceIn(0, layout.safePageCount - 1)
      val newIdx = safeAfter + 1
      insertedPageIndex = newIdx
      val shiftThresholdDocY = newIdx * layout.pageHeight
      val shiftDeltaY = layout.pageHeight
      val nextStrokes =
        current.strokes.map { stroke ->
          val avgY =
            if (stroke.points.isEmpty()) 0f
            else stroke.points.first().y
          if (avgY >= shiftThresholdDocY) {
            stroke.copy(points = stroke.points.map { pt -> Offset(pt.x, pt.y + shiftDeltaY) })
          } else {
            stroke
          }
        }
      val nextTexts =
        current.textItems.map { item ->
          if (item.centerY >= shiftThresholdDocY) item.copy(centerY = item.centerY + shiftDeltaY)
          else item
        }
      val nextImages =
        current.imageItems.map { item ->
          if (item.centerY >= shiftThresholdDocY) item.copy(centerY = item.centerY + shiftDeltaY)
          else item
        }
      val shiftedUserAppended =
        layout.userAppendedPages
          .map { idx -> if (idx >= newIdx) idx + 1 else idx }
          .toMutableSet()
          .apply { add(newIdx) }
      val nextLayout =
        layout.copy(
          pageCount = layout.safePageCount + 1,
          userAppendedPages = shiftedUserAppended,
        )
      val newMeta =
        buildCanvasSchemaMetadataJson(
          canvasType = FreeCanvasType.PAGED,
          pagedLayout = nextLayout,
        )
      val nextSlots =
        current.activeSaveSlotId?.let { activeId ->
          current.saveSlots.map { s ->
            if (s.id == activeId) {
              val shiftedBookmarks =
                s.bookmarks.map { bm ->
                  if (bm.pageNumber > safeAfter + 1) bm.copy(pageNumber = bm.pageNumber + 1)
                  else bm
                }
              s.copy(
                schemaMetadataJson = newMeta,
                bookmarks = shiftedBookmarks,
              )
            } else {
              s
            }
          }
        } ?: current.saveSlots
      if (nextSlots !== current.saveSlots) {
        updatedSlotsSnapshot = nextSlots
        currentDarkTheme = current.isDarkTheme
      }
      val rawState =
        current.copy(
          pagedLayout = nextLayout,
          strokes = nextStrokes,
          textItems = nextTexts,
          imageItems = nextImages,
          saveSlots = nextSlots,
          lastAutoAddedPageIndex = newIdx,
          lastAutoAddedPageToken = current.lastAutoAddedPageToken + 1L,
          panZoomRevision = current.panZoomRevision + 1L,
        )
      val trimmedState = trimPagedCanvasEdgeEmptyPages(rawState)
      if ((trimmedState.effectivePagedLayout?.safePageCount ?: 1) <= layout.safePageCount) {
        insertedPageIndex = -1
        return@update current
      }
      if (trimmedState.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = trimmedState.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(trimmedState)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return insertedPageIndex
  }

  /**
   * Removes the page at [pageIndex] (0-based) on the active Paged Canvas or editable PDF canvas
   * (keeping at least one page). For PDF canvases this only removes the page reference from the
   * document layout; the original PDF file on disk stays completely untouched.
   */
  fun removePageAt(pageIndex: Int): Boolean {
    var removed = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val pdfDoc = current.activePdfDocument
      if (pdfDoc != null && !current.isPdfViewMode) {
        if (pdfDoc.pages.size <= 1) return@update current
        val safeIdx = pageIndex.coerceIn(0, pdfDoc.pages.lastIndex)
        removed = true
        val remainingPages = pdfDoc.pages.toMutableList().apply { removeAt(safeIdx) }
        val nextDoc =
          FreeCanvasPdfDocument.rebuildLayout(
            pdfFileId = pdfDoc.pdfFileId,
            pages = remainingPages,
            sourceFileName = pdfDoc.sourceFileName,
            preferredGap = pdfDoc.pageGap.takeIf { it > 0f },
          )
        fun remapOrNull(oldIdx: Int): Pair<Float, Float>? {
          if (oldIdx == safeIdx) return null
          val newPos = if (oldIdx > safeIdx) oldIdx - 1 else oldIdx
          val oldPage = pdfDoc.pages.getOrNull(oldIdx) ?: return 0f to 0f
          val mappedPage = nextDoc.pages.getOrNull(newPos) ?: return 0f to 0f
          return (mappedPage.left - oldPage.left) to (mappedPage.top - oldPage.top)
        }
        val nextStrokes =
          current.strokes.mapNotNull { stroke ->
            val anchorY = stroke.points.firstOrNull()?.y ?: 0f
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, anchorY)
            val delta = remapOrNull(oldIdx) ?: return@mapNotNull null
            if (delta.first == 0f && delta.second == 0f) stroke
            else stroke.copy(points = stroke.points.map { pt -> Offset(pt.x + delta.first, pt.y + delta.second) })
          }
        val nextTexts =
          current.textItems.mapNotNull { item ->
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, item.centerY)
            val delta = remapOrNull(oldIdx) ?: return@mapNotNull null
            if (delta.first == 0f && delta.second == 0f) item
            else item.copy(centerX = item.centerX + delta.first, centerY = item.centerY + delta.second)
          }
        val nextImages =
          current.imageItems.mapNotNull { item ->
            val oldIdx = findBestPdfPageIndexForY(pdfDoc, item.centerY)
            val delta = remapOrNull(oldIdx) ?: return@mapNotNull null
            if (delta.first == 0f && delta.second == 0f) item
            else item.copy(centerX = item.centerX + delta.first, centerY = item.centerY + delta.second)
          }
        val removedPageNumber = safeIdx + 1
        val newMeta = nextDoc.toSchemaMetadataJson()
        val nextSlots =
          current.activeSaveSlotId?.let { activeId ->
            current.saveSlots.map { s ->
              if (s.id == activeId) {
                val updatedBookmarks =
                  s.bookmarks.mapNotNull { bm ->
                    when {
                      bm.isCoordinate -> bm
                      bm.pageNumber == removedPageNumber -> null
                      bm.pageNumber > removedPageNumber -> bm.copy(pageNumber = bm.pageNumber - 1)
                      else -> bm
                    }
                  }
                s.copy(
                  schemaMetadataJson = newMeta,
                  bookmarks = updatedBookmarks,
                )
              } else {
                s
              }
            }
          } ?: current.saveSlots
        if (nextSlots !== current.saveSlots) {
          updatedSlotsSnapshot = nextSlots
          currentDarkTheme = current.isDarkTheme
        }
        val (_, nextPanY) =
          if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
            val (minY, maxY) =
              computePdfVerticalPanBounds(
                doc = nextDoc,
                zoom = current.zoom,
                viewportSize = current.viewportSize,
                minZoom = current.minZoom,
                maxZoom = current.maxZoom,
              )
            current.panOffset.x to current.panOffset.y.coerceIn(minY, maxY)
          } else {
            current.panOffset.x to current.panOffset.y
          }
        val nextState =
          current.copy(
            activePdfDocument = nextDoc,
            strokes = nextStrokes,
            textItems = nextTexts,
            imageItems = nextImages,
            saveSlots = nextSlots,
            panOffset = Offset(current.panOffset.x, nextPanY),
            selectedTextId = nextTexts.firstOrNull { it.id == current.selectedTextId }?.id,
            selectedImageId = nextImages.firstOrNull { it.id == current.selectedImageId }?.id,
            panZoomRevision = current.panZoomRevision + 1L,
          )
        return@update withRecomputedUnsavedChanges(nextState)
      }

      val layout = current.effectivePagedLayout ?: return@update current
      if (layout.safePageCount <= 1) return@update current
      val safeIdx = pageIndex.coerceIn(0, layout.safePageCount - 1)
      removed = true
      val pageH = layout.pageHeight
      val removeStartY = safeIdx * pageH
      val removeEndY = removeStartY + pageH
      val nextStrokes =
        current.strokes.mapNotNull { stroke ->
          val anchorY = stroke.points.firstOrNull()?.y ?: 0f
          when {
            anchorY >= removeStartY && anchorY < removeEndY -> null
            anchorY >= removeEndY ->
              stroke.copy(points = stroke.points.map { pt -> Offset(pt.x, pt.y - pageH) })
            else -> stroke
          }
        }
      val nextTexts =
        current.textItems.mapNotNull { item ->
          when {
            item.centerY >= removeStartY && item.centerY < removeEndY -> null
            item.centerY >= removeEndY -> item.copy(centerY = item.centerY - pageH)
            else -> item
          }
        }
      val nextImages =
        current.imageItems.mapNotNull { item ->
          when {
            item.centerY >= removeStartY && item.centerY < removeEndY -> null
            item.centerY >= removeEndY -> item.copy(centerY = item.centerY - pageH)
            else -> item
          }
        }
      val shiftedUserAppended =
        layout.userAppendedPages.mapNotNull { idx ->
          when {
            idx == safeIdx -> null
            idx > safeIdx -> idx - 1
            else -> idx
          }
        }.toSet()
      val nextLayout =
        layout.copy(
          pageCount = (layout.safePageCount - 1).coerceAtLeast(1),
          userAppendedPages = shiftedUserAppended,
        )
      val newMeta =
        buildCanvasSchemaMetadataJson(
          canvasType = FreeCanvasType.PAGED,
          pagedLayout = nextLayout,
        )
      val removedPageNumber = safeIdx + 1
      val nextSlots =
        current.activeSaveSlotId?.let { activeId ->
          current.saveSlots.map { s ->
            if (s.id == activeId) {
              val updatedBookmarks =
                s.bookmarks.mapNotNull { bm ->
                  when {
                    bm.isCoordinate -> bm
                    bm.pageNumber == removedPageNumber -> null
                    bm.pageNumber > removedPageNumber -> bm.copy(pageNumber = bm.pageNumber - 1)
                    else -> bm
                  }
                }
              s.copy(
                schemaMetadataJson = newMeta,
                bookmarks = updatedBookmarks,
              )
            } else {
              s
            }
          }
        } ?: current.saveSlots
      if (nextSlots !== current.saveSlots) {
        updatedSlotsSnapshot = nextSlots
        currentDarkTheme = current.isDarkTheme
      }
      val nextPanY =
        if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          val equivDoc = nextLayout.toPdfDocumentEquivalent(current.seamlessPages)
          val (minY, maxY) =
            computePdfVerticalPanBounds(
              doc = equivDoc,
              zoom = current.zoom,
              viewportSize = current.viewportSize,
              minZoom = current.minZoom,
              maxZoom = current.maxZoom,
            )
          current.panOffset.y.coerceIn(minY, maxY)
        } else {
          current.panOffset.y
        }
      val nextState =
        current.copy(
          pagedLayout = nextLayout,
          strokes = nextStrokes,
          textItems = nextTexts,
          imageItems = nextImages,
          saveSlots = nextSlots,
          panOffset = Offset(current.panOffset.x, nextPanY),
          selectedTextId = nextTexts.firstOrNull { it.id == current.selectedTextId }?.id,
          selectedImageId = nextImages.firstOrNull { it.id == current.selectedImageId }?.id,
          panZoomRevision = current.panZoomRevision + 1L,
        )
      withRecomputedUnsavedChanges(nextState)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return removed
  }

  fun setCheckboxCheckedLineStyle(style: CheckboxCheckedLineStyle) {
    _state.update { it.copy(checkboxCheckedLineStyle = style) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.CHECKBOX_CHECKED_LINE_STYLE] = style.name
        }
      }
    }
  }

  fun setNewTextCheckboxEveryLine(enabled: Boolean) {
    _state.update { it.copy(newTextCheckboxEveryLine = enabled) }
  }

  fun updateViewportSize(size: IntSize) {
    if (size.width <= 0 || size.height <= 0) return
    _state.update { current ->
      if (!current.viewportCentered || current.viewportSize.width <= 0 || current.viewportSize.height <= 0) {
        val pendingRestore = current.pendingRestoreViewport
        val pdfDoc = current.activePdfDocument
        val pagedLayout = current.effectivePagedLayout
        if (pendingRestore != null) {
          val withViewport = current.copy(viewportSize = size)
          val clampedZoom =
            if (pendingRestore.zoom.isFinite()) {
              pendingRestore.zoom.coerceIn(withViewport.minZoom, withViewport.maxZoom)
            } else {
              withViewport.minZoom
            }
          val clampedPan =
            clampFreeCanvasPan(
              pan = Offset(pendingRestore.panX, pendingRestore.panY),
              zoom = clampedZoom,
              viewportSize = size,
              canvasWidth = withViewport.worldWidth,
              canvasHeight = withViewport.worldHeight,
              minZoom = withViewport.minZoom,
              maxZoom = withViewport.maxZoom,
              isPdf = withViewport.isViewingPdf || withViewport.isPagedCanvas,
              isInfinite = withViewport.isInfiniteCanvas,
              baseScale = withViewport.worldBaseScale,
            )
          withViewport.copy(
            panOffset = clampedPan,
            zoom = clampedZoom,
            viewportCentered = true,
            pendingRestoreViewport = null,
            panZoomRevision = current.panZoomRevision + 1,
          )
        } else if (pdfDoc != null) {
          val (initialPan, initialZoom) = computePdfInitialPanAndZoom(pdfDoc, size)
          current.copy(
            viewportSize = size,
            panOffset = initialPan,
            zoom = initialZoom,
            viewportCentered = true,
            panZoomRevision = current.panZoomRevision + 1,
          )
        } else if (pagedLayout != null) {
          val equivDoc = pagedLayout.toPdfDocumentEquivalent(current.seamlessPages)
          val (initialPan, initialZoom) = computePdfInitialPanAndZoom(equivDoc, size)
          current.copy(
            viewportSize = size,
            panOffset = initialPan,
            zoom = initialZoom,
            viewportCentered = true,
            panZoomRevision = current.panZoomRevision + 1,
          )
        } else {
          val centeredPan =
            computeFreeCanvasCenteredPan(
              viewportSize = size,
              zoom = FREE_CANVAS_DEFAULT_ZOOM,
              originCentered = true,
            )
          current.copy(
            viewportSize = size,
            panOffset = centeredPan,
            zoom = FREE_CANVAS_DEFAULT_ZOOM,
            viewportCentered = true,
            panZoomRevision = current.panZoomRevision + 1,
          )
        }
      } else if (current.viewportSize != size) {
        val withViewport = current.copy(viewportSize = size)
        val oldCenter = Offset(current.viewportSize.width / 2f, current.viewportSize.height / 2f)
        val newCenter = Offset(size.width / 2f, size.height / 2f)
        val shifted = current.panOffset + (newCenter - oldCenter)
        val clampedZoom =
          if (current.zoom.isFinite()) current.zoom.coerceIn(withViewport.minZoom, withViewport.maxZoom)
          else withViewport.minZoom
        withViewport.copy(
          zoom = clampedZoom,
          panOffset =
            clampFreeCanvasPan(
              pan = shifted,
              zoom = clampedZoom,
              viewportSize = size,
              canvasWidth = withViewport.worldWidth,
              canvasHeight = withViewport.worldHeight,
              minZoom = withViewport.minZoom,
              maxZoom = withViewport.maxZoom,
              isPdf = withViewport.isViewingPdf || withViewport.isPagedCanvas,
              isInfinite = withViewport.isInfiniteCanvas,
              baseScale = withViewport.worldBaseScale,
            ),
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else {
        current
      }
    }
  }

  fun setPdfVerticalScrollFraction(fraction: Float) {
    val clampedFrac = fraction.coerceIn(0f, 1f)
    _state.update { current ->
      val scrollDoc =
        current.activePdfDocument
          ?: current.effectivePagedLayout?.toPdfDocumentEquivalent(current.seamlessPages)
          ?: return@update current
      if (current.viewportSize.width <= 0 || current.viewportSize.height <= 0) {
        return@update current
      }
      val (minPanY, maxPanY) =
        computePdfVerticalPanBounds(
          doc = scrollDoc,
          zoom = current.zoom,
          viewportSize = current.viewportSize,
          minZoom = current.minZoom,
          maxZoom = current.maxZoom,
        )
      val span = (maxPanY - minPanY).coerceAtLeast(0f)
      val targetY = maxPanY - clampedFrac * span
      val nextPan = Offset(current.panOffset.x, targetY)
      if (nextPan == current.panOffset && current.pendingAnimatedPanTarget == null) {
        current
      } else {
        current.copy(
          panOffset = nextPan,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken =
            if (current.pendingAnimatedPanTarget != null || current.pendingAnimatedZoomTarget != null) {
              current.pendingAnimatedPanToken + 1L
            } else {
              current.pendingAnimatedPanToken
            },
          panZoomRevision = current.panZoomRevision + 1,
        )
      }
    }
  }

  fun applyTwoFingerTransform(
    panDelta: Offset,
    zoomFactor: Float,
    focalViewPoint: Offset,
  ) {
    val safePanDeltaX = if (panDelta.x.isFinite()) panDelta.x else 0f
    val safePanDeltaY = if (panDelta.y.isFinite()) panDelta.y else 0f
    val safeZoomFactor = if (zoomFactor.isFinite() && zoomFactor > 0f) zoomFactor else 1f
    _state.update { current ->
      val minZ = current.minZoom
      val maxZ = current.maxZoom
      val prevZoom =
        if (current.zoom.isFinite()) current.zoom.coerceIn(minZ, maxZ)
        else 1f
      val nextZoom =
        (prevZoom * safeZoomFactor).coerceIn(minZ, maxZ)
      val effectiveScale = nextZoom / prevZoom
      val focalX =
        if (focalViewPoint.x.isFinite()) focalViewPoint.x
        else current.viewportSize.width * 0.5f
      val focalY =
        if (focalViewPoint.y.isFinite()) focalViewPoint.y
        else current.viewportSize.height * 0.5f
      val prevPanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
      val prevPanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
      val zoomedPanX = focalX - (focalX - prevPanX) * effectiveScale
      val zoomedPanY = focalY - (focalY - prevPanY) * effectiveScale
      val nextPan =
        clampFreeCanvasPan(
          pan = Offset(zoomedPanX + safePanDeltaX, zoomedPanY + safePanDeltaY),
          zoom = nextZoom,
          viewportSize = current.viewportSize,
          canvasWidth = current.worldWidth,
          canvasHeight = current.worldHeight,
          minZoom = minZ,
          maxZoom = maxZ,
          isPdf = current.isViewingPdf || current.isPagedCanvas,
          isInfinite = current.isInfiniteCanvas,
          baseScale = current.worldBaseScale,
        )
      if (nextZoom == current.zoom && nextPan == current.panOffset && current.pendingAnimatedPanTarget == null) {
        current
      } else {
        current.copy(
          panOffset = nextPan,
          zoom = nextZoom,
          viewportCentered = true,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken =
            if (current.pendingAnimatedPanTarget != null || current.pendingAnimatedZoomTarget != null) {
              current.pendingAnimatedPanToken + 1L
            } else {
              current.pendingAnimatedPanToken
            },
          panZoomRevision = current.panZoomRevision + 1,
        )
      }
    }
  }

  fun applySingleFingerTouchPan(panDelta: Offset) {
    applyTwoFingerTransform(
      panDelta = panDelta,
      zoomFactor = 1f,
      focalViewPoint = Offset.Zero,
    )
  }

  /** Returns (minPanY, maxPanY) at the current zoom and viewport dimensions for scroll capture. */
  fun computeVerticalPanRange(): Pair<Float, Float> {
    val current = _state.value
    val minZ = current.minZoom
    val maxZ = current.maxZoom
    val z = if (current.zoom.isFinite()) current.zoom.coerceIn(minZ, maxZ) else 1f
    val clampedTop =
      clampFreeCanvasPan(
        pan = Offset(current.panOffset.x, 1_000_000f),
        zoom = z,
        viewportSize = current.viewportSize,
        canvasWidth = current.worldWidth,
        canvasHeight = current.worldHeight,
        minZoom = minZ,
        maxZoom = maxZ,
        isPdf = current.isViewingPdf || current.isPagedCanvas,
        isInfinite = current.isInfiniteCanvas,
        baseScale = current.worldBaseScale,
      ).y
    val clampedBottom =
      clampFreeCanvasPan(
        pan = Offset(current.panOffset.x, -1_000_000f),
        zoom = z,
        viewportSize = current.viewportSize,
        canvasWidth = current.worldWidth,
        canvasHeight = current.worldHeight,
        minZoom = minZ,
        maxZoom = maxZ,
        isPdf = current.isViewingPdf || current.isPagedCanvas,
        isInfinite = current.isInfiniteCanvas,
        baseScale = current.worldBaseScale,
      ).y
    return minOf(clampedTop, clampedBottom) to maxOf(clampedTop, clampedBottom)
  }

  fun setPanOffsetExact(panOffset: Offset) {
    _state.update { current ->
      val minZ = current.minZoom
      val maxZ = current.maxZoom
      val z = if (current.zoom.isFinite()) current.zoom.coerceIn(minZ, maxZ) else 1f
      val nextPan =
        clampFreeCanvasPan(
          pan = Offset(
            if (panOffset.x.isFinite()) panOffset.x else current.panOffset.x,
            if (panOffset.y.isFinite()) panOffset.y else current.panOffset.y,
          ),
          zoom = z,
          viewportSize = current.viewportSize,
          canvasWidth = current.worldWidth,
          canvasHeight = current.worldHeight,
          minZoom = minZ,
          maxZoom = maxZ,
          isPdf = current.isViewingPdf || current.isPagedCanvas,
          isInfinite = current.isInfiniteCanvas,
          baseScale = current.worldBaseScale,
        )
      if (nextPan == current.panOffset) {
        current
      } else {
        current.copy(
          panOffset = nextPan,
          viewportCentered = true,
          panZoomRevision = current.panZoomRevision + 1,
        )
      }
    }
  }

  fun setZoomAndPanExact(zoom: Float, panOffset: Offset) {
    _state.update { current ->
      val minZ = current.minZoom
      val maxZ = current.maxZoom
      val nextZoom = if (zoom.isFinite()) zoom.coerceIn(minZ, maxZ) else current.zoom
      val nextPan =
        clampFreeCanvasPan(
          pan = Offset(
            if (panOffset.x.isFinite()) panOffset.x else current.panOffset.x,
            if (panOffset.y.isFinite()) panOffset.y else current.panOffset.y,
          ),
          zoom = nextZoom,
          viewportSize = current.viewportSize,
          canvasWidth = current.worldWidth,
          canvasHeight = current.worldHeight,
          minZoom = minZ,
          maxZoom = maxZ,
          isPdf = current.isViewingPdf || current.isPagedCanvas,
          isInfinite = current.isInfiniteCanvas,
          baseScale = current.worldBaseScale,
        )
      if (nextZoom == current.zoom && nextPan == current.panOffset) {
        current
      } else {
        current.copy(
          zoom = nextZoom,
          panOffset = nextPan,
          viewportCentered = true,
          panZoomRevision = current.panZoomRevision + 1,
        )
      }
    }
  }

  fun computeTouchDoubleTapTargetZoom(current: FreeCanvasUiState = _state.value): Float {
    val targetDocW = current.activePdfDocument?.totalWidth ?: current.effectivePagedLayout?.pageWidth
    val baseline =
      if (targetDocW != null && current.viewportSize.width > 0) {
        ((current.viewportSize.width.toFloat() * 0.94f) / targetDocW.coerceAtLeast(1f))
          .coerceIn(current.minZoom, current.maxZoom)
      } else {
        FREE_CANVAS_DEFAULT_ZOOM.coerceIn(current.minZoom, current.maxZoom)
      }
    val expanded = (baseline * 2.25f).coerceIn(current.minZoom, current.maxZoom)
    return if (current.zoom >= baseline * 1.35f) baseline else expanded
  }

  fun applyFocalZoomTo(targetZoom: Float, focalViewPoint: Offset) {
    val current = _state.value
    val prevZoom = current.zoom.coerceIn(current.minZoom, current.maxZoom)
    val clampedTarget = targetZoom.coerceIn(current.minZoom, current.maxZoom)
    if (prevZoom <= 0f) return
    val factor = clampedTarget / prevZoom
    if (factor.isFinite() && factor > 0f) {
      applyTwoFingerTransform(
        panDelta = Offset.Zero,
        zoomFactor = factor,
        focalViewPoint = focalViewPoint,
      )
    }
  }

  fun toggleTouchZoomAt(focalViewPoint: Offset) {
    val targetZoom = computeTouchDoubleTapTargetZoom(_state.value)
    applyFocalZoomTo(targetZoom, focalViewPoint)
  }

  fun selectTool(tool: DrawingTool) {
    clearEraseTracking()
    _state.update {
      if (it.isPdfViewMode) return@update it
      it.copy(
        selectedTool = tool,
        selectedImageId = null,
        isDraggingImage = false,
        isImageOverTrash = false,
        isTouchMode = false,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun toggleTouchMode(): Boolean {
    val current = _state.value
    if (current.isPdfViewMode) return false
    var resultTouchMode = false
    if (!current.isTouchMode) {
      commitOrClearTextFocus()
    }
    clearEraseTracking()
    _state.update { state ->
      if (state.isPdfViewMode) {
        resultTouchMode = false
        return@update state
      }
      if (state.isTouchMode) {
        resultTouchMode = false
        state.copy(
          isTouchMode = false,
          selectedTool = state.previousToolBeforeTouch,
          eraserCursorCanvasPosition = null,
          activeStroke = null,
        )
      } else {
        resultTouchMode = true
        state.copy(
          isTouchMode = true,
          previousToolBeforeTouch = state.selectedTool,
          eraserCursorCanvasPosition = null,
          activeStroke = null,
          selectedImageId = null,
          isDraggingImage = false,
          isImageOverTrash = false,
        )
      }
    }
    return resultTouchMode
  }

  /**
   * Enables Free Canvas Touch mode without reverting to the previous tool if already active.
   */
  fun enableTouchMode(): Boolean {
    val current = _state.value
    if (current.isPdfViewMode) return false
    if (current.isTouchMode) return true
    commitOrClearTextFocus()
    clearEraseTracking()
    _state.update { state ->
      if (state.isPdfViewMode || state.isTouchMode) {
        state
      } else {
        state.copy(
          isTouchMode = true,
          previousToolBeforeTouch = state.selectedTool,
          eraserCursorCanvasPosition = null,
          activeStroke = null,
          selectedImageId = null,
          isDraggingImage = false,
          isImageOverTrash = false,
        )
      }
    }
    return true
  }

  fun selectColor(color: Color) {
    clearEraseTracking()
    _state.update {
      if (it.isPdfViewMode) return@update it
      it.copy(
        selectedColor = color,
        selectedTool = DrawingTool.BRUSH,
        isTouchMode = false,
      )
    }
    persistColor(color)
    notifySharedSettingsChanged()
  }

  fun selectHighlightColor(color: Color) {
    clearEraseTracking()
    _state.update {
      if (it.isPdfViewMode) return@update it
      it.copy(
        selectedHighlightColor = color,
        selectedTool = DrawingTool.HIGHLIGHTER,
        isTouchMode = false,
      )
    }
    persistHighlightColor(color)
    notifySharedSettingsChanged()
  }

  fun setAppEraserThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(
        DrawingRepository.MIN_ERASER_THICKNESS_PX,
        DrawingRepository.MAX_ERASER_THICKNESS_PX,
      )
    _state.update { it.copy(eraserThicknessPx = clamped) }
    persistThickness(DrawingTool.ERASER, clamped)
    notifySharedSettingsChanged()
  }

  fun setAppBrushThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(DrawingRepository.MIN_THICKNESS_PX, DrawingRepository.MAX_THICKNESS_PX)
    _state.update {
      it.copy(
        brushThicknessPx = clamped,
        savedBrushThicknessPx = clamped,
      )
    }
    persistThickness(DrawingTool.BRUSH, clamped)
    notifySharedSettingsChanged()
  }

  fun setOverlayBrushThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(DrawingRepository.MIN_THICKNESS_PX, DrawingRepository.MAX_THICKNESS_PX)
    _state.update { it.copy(brushThicknessPx = clamped) }
  }

  fun setAppHighlightThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(
        DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
        DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
      )
    _state.update {
      it.copy(
        highlightThicknessPx = clamped,
        savedHighlightThicknessPx = clamped,
      )
    }
    persistThickness(DrawingTool.HIGHLIGHTER, clamped)
    notifySharedSettingsChanged()
  }

  fun setOverlayHighlightThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(
        DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
        DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
      )
    _state.update { it.copy(highlightThicknessPx = clamped) }
  }

  fun setAppHighlightOpacity(opacityPercent: Int) {
    val clamped =
      opacityPercent.coerceIn(
        DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
        DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
      )
    _state.update { it.copy(highlightOpacityPercent = clamped) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.HIGHLIGHT_OPACITY_PERCENT] = clamped
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setOverlayDirection(direction: OverlayDirection) {
    _state.update { it.copy(overlayDirection = direction) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.OVERLAY_DIRECTION] = direction.name
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setHorizontalLeftToRight(ltr: Boolean) {
    _state.update { it.copy(horizontalLeftToRight = ltr) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[FreeCanvasPrefKeys.HORIZONTAL_LTR] = ltr }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setOverlaySize(size: OverlaySize) {
    _state.update { it.copy(overlaySize = size) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[FreeCanvasPrefKeys.OVERLAY_SIZE] = size.name }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setOverlayTransparency(transparency: OverlayTransparency) {
    _state.update { it.copy(overlayTransparency = transparency) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.OVERLAY_TRANSPARENCY] = transparency.name
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setDoubleClickToCollapseEnabled(enabled: Boolean) {
    _state.update { it.copy(doubleClickToCollapseEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.DOUBLE_CLICK_TO_COLLAPSE] = enabled
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setAutoCollapseOverlayEnabled(enabled: Boolean) {
    _state.update { it.copy(autoCollapseOverlayEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.AUTO_COLLAPSE_OVERLAY] = enabled
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setMathFunctionsDetection(enabled: Boolean) {
    _state.update { it.copy(mathFunctionsDetectionEnabled = enabled) }
    if (!enabled) {
      _brushMathCandidate.value = null
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.MATH_FUNCTIONS_DETECTION] = enabled
        }
      }
    }
    notifySharedSettingsChanged()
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
          allocateZOrder = { nextZOrder++ },
        )
      if (newStrokes.isEmpty()) return@update current
      inserted = true
      withRecomputedUnsavedChanges(
        current.copy(
          undoHistory =
            current.undoHistory +
              FreeCanvasHistorySnapshot(current.strokes, current.textItems, current.imageItems),
          strokes = current.strokes + newStrokes,
          redoHistory = emptyList(),
        )
      )
    }
    if (inserted) {
      mathStrokeBuffer.clear()
    }
    return inserted
  }

  internal fun appendMathResultToText(textId: Long, insertText: String) {
    if (insertText.isEmpty()) return
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) {
            val base =
              if (insertText.startsWith(",")) item.text.trimEnd()
              else item.text
            val nextText = base + insertText
            if (nextText != item.text) {
              changed = true
              item.copy(text = nextText)
            } else {
              item
            }
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun setRelativeSizeScaling(enabled: Boolean) {
    _state.update { it.copy(relativeSizeScaling = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.RELATIVE_SIZE_SCALING] = enabled
        }
      }
    }
  }

  fun setStrokeEraserEnabled(enabled: Boolean) {
    _state.update { it.copy(strokeEraserEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[FreeCanvasPrefKeys.STROKE_ERASER] = enabled }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setShapeAutoCorrectionEnabled(enabled: Boolean) {
    _state.update { it.copy(shapeAutoCorrectionEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SHAPE_AUTO_CORRECTION] = enabled
        }
      }
    }
    notifySharedSettingsChanged()
  }

  fun setAlignToEightAxisEnabled(enabled: Boolean) {
    _state.update { it.copy(alignToEightAxisEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.ALIGN_TO_EIGHT_AXIS] = enabled
        }
      }
    }
    notifySharedSettingsChanged()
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
      val clampedBrush =
        snapshot.savedBrushThicknessPx.coerceIn(
          DrawingRepository.MIN_THICKNESS_PX,
          DrawingRepository.MAX_THICKNESS_PX,
        )
      val clampedHighlight =
        snapshot.savedHighlightThicknessPx.coerceIn(
          DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
          DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
        )
      val clampedOpacity =
        snapshot.highlightOpacityPercent.coerceIn(
          DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
          DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
        )
      val clampedEraser =
        snapshot.eraserThicknessPx.coerceIn(
          DrawingRepository.MIN_ERASER_THICKNESS_PX,
          DrawingRepository.MAX_ERASER_THICKNESS_PX,
        )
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
          ctx.freeCanvasDataStore.edit { prefs ->
            prefs[FreeCanvasPrefKeys.OVERLAY_DIRECTION] = snapshot.overlayDirection.name
            prefs[FreeCanvasPrefKeys.HORIZONTAL_LTR] = snapshot.horizontalLeftToRight
            prefs[FreeCanvasPrefKeys.OVERLAY_SIZE] = snapshot.overlaySize.name
            prefs[FreeCanvasPrefKeys.OVERLAY_TRANSPARENCY] = snapshot.overlayTransparency.name
            prefs[FreeCanvasPrefKeys.DOUBLE_CLICK_TO_COLLAPSE] = snapshot.doubleClickToCollapseEnabled
            prefs[FreeCanvasPrefKeys.AUTO_COLLAPSE_OVERLAY] = snapshot.autoCollapseOverlayEnabled
            prefs[FreeCanvasPrefKeys.BRUSH_THICKNESS] = clampedBrush
            prefs[FreeCanvasPrefKeys.PALETTE_COLORS] = serializedPalette
            prefs[FreeCanvasPrefKeys.SELECTED_COLOR] = snapshot.selectedColor.toArgb()
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_THICKNESS] = clampedHighlight
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_OPACITY_PERCENT] = clampedOpacity
            prefs[FreeCanvasPrefKeys.HIGHLIGHT_PALETTE_COLORS] = serializedHighlightPalette
            prefs[FreeCanvasPrefKeys.SELECTED_HIGHLIGHT_COLOR] = snapshot.selectedHighlightColor.toArgb()
            prefs[FreeCanvasPrefKeys.ERASER_THICKNESS] = clampedEraser
            prefs[FreeCanvasPrefKeys.STROKE_ERASER] = snapshot.strokeEraserEnabled
            prefs[FreeCanvasPrefKeys.SHAPE_AUTO_CORRECTION] = snapshot.shapeAutoCorrectionEnabled
            prefs[FreeCanvasPrefKeys.ALIGN_TO_EIGHT_AXIS] = snapshot.alignToEightAxisEnabled
            prefs[FreeCanvasPrefKeys.MATH_FUNCTIONS_DETECTION] =
              snapshot.mathFunctionsDetectionEnabled
          }
        }
      }
    } finally {
      isApplyingSyncedSettings = false
    }
  }

  private fun notifySharedSettingsChanged() {
    if (isApplyingSyncedSettings) return
    onSharedSettingsChanged?.invoke(sharedSettingsSnapshot())
  }

  fun setGestureBindings(bindings: Map<GestureTrigger, GestureAction>) {
    val normalized = FreeCanvasGestureDefaults.sanitizeBindings(bindings)
    _state.update { it.copy(gestureBindings = normalized) }
    val serialized = FreeCanvasRepositoryPersistence.serializeGestureBindings(normalized)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.GESTURE_BINDINGS] = serialized
          prefs[FreeCanvasPrefKeys.V210_TOUCH_MODE_GESTURE_MIGRATED] = true
        }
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
    notifySharedSettingsChanged()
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
    notifySharedSettingsChanged()
  }

  fun resetHighlightPaletteColor(index: Int) {
    if (index !in CanvasHighlightPalette.colors.indices) return
    setHighlightPaletteColor(index, CanvasHighlightPalette.colors[index].color)
  }

  fun setTextFontSize(fontSizeWorld: Float) {
    val clamped =
      fontSizeWorld.coerceIn(
        FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD,
        FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
      )
    _state.update { current ->
      val targetId = current.editingTextId ?: current.selectedTextId
      val updatedItems =
        if (targetId != null) {
          current.textItems.map { item ->
            if (item.id == targetId) item.copy(fontSizeWorld = clamped) else item
          }
        } else {
          current.textItems
        }
      current.copy(
        textFontSizeWorld = clamped,
        textItems = updatedItems,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.TEXT_FONT_SIZE] = clamped
        }
      }
    }
  }

  fun setTextColorIndex(index: Int) {
    val paletteSize = _state.value.textPaletteColors.size.coerceAtLeast(1)
    val safeIndex = index.coerceIn(0, paletteSize - 1)
    _state.update { current ->
      val targetId = current.editingTextId ?: current.selectedTextId
      val updatedItems =
        if (targetId != null) {
          current.textItems.map { item ->
            if (item.id == targetId) item.copy(colorIndex = safeIndex, customColorArgb = null)
            else item
          }
        } else {
          current.textItems
        }
      current.copy(
        selectedTextColorIndex = safeIndex,
        textItems = updatedItems,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.TEXT_COLOR_INDEX] = safeIndex
        }
      }
    }
  }

  fun setTextPaletteColor(index: Int, color: Color?) {
    val currentList = _state.value.textPaletteColors
    if (index !in currentList.indices) return
    val updatedList = currentList.toMutableList().apply { this[index] = color }
    _state.update { current ->
      current.copy(textPaletteColors = updatedList)
    }
    persistTextPaletteColors(updatedList)
  }

  fun resetTextPaletteColor(index: Int) {
    val defaults = FreeCanvasTextPalette.defaultPaletteColors
    if (index !in defaults.indices) return
    setTextPaletteColor(index, defaults[index])
  }

  fun setDefaultTextFont(font: FreeCanvasFontOption) {
    setDefaultFontSelection(fontOption = font, customFontId = null)
  }

  fun setDefaultFontSelection(
    fontOption: FreeCanvasFontOption,
    customFontId: String? = null,
  ) {
    _state.update { current ->
      val validatedCustomId =
        customFontId?.takeIf { id -> current.importedFonts.any { it.id == id && it.hasNormal } }
      val targetId = current.editingTextId ?: current.selectedTextId
      val updatedItems =
        if (targetId != null) {
          current.textItems.map { item ->
            if (item.id == targetId) {
              val nextItem = item.copy(fontOption = fontOption, customFontId = validatedCustomId)
              nextItem.copy(
                isBold =
                  if (
                    nextItem.supportsBoldStyle(
                      importedFonts = current.importedFonts,
                      fallbackFontOption = fontOption,
                      fallbackCustomFontId = validatedCustomId,
                      context = appContext,
                    )
                  ) {
                    nextItem.isBold
                  } else {
                    false
                  },
                isItalic =
                  if (
                    nextItem.supportsItalicStyle(
                      importedFonts = current.importedFonts,
                      fallbackFontOption = fontOption,
                      fallbackCustomFontId = validatedCustomId,
                      context = appContext,
                    )
                  ) {
                    nextItem.isItalic
                  } else {
                    false
                  },
              )
            } else {
              item
            }
          }
        } else {
          current.textItems
        }
      current.copy(
        defaultTextFont = fontOption,
        defaultCustomFontId = validatedCustomId,
        textItems = updatedItems,
      )
    }
    val persistedCustomId = _state.value.defaultCustomFontId
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.TEXT_FONT_OPTION] = fontOption.id
          if (persistedCustomId != null) {
            prefs[FreeCanvasPrefKeys.TEXT_CUSTOM_FONT_ID] = persistedCustomId
          } else {
            prefs.remove(FreeCanvasPrefKeys.TEXT_CUSTOM_FONT_ID)
          }
        }
      }
    }
  }

  fun importFonts(uris: List<Uri>): ImportedFontsBatchResult {
    val ctx = appContext
    if (ctx == null || uris.isEmpty()) {
      return ImportedFontsBatchResult(
        families = _state.value.importedFonts,
        newlyVisibleFamilies = emptyList(),
        variantOnlyFamilies = emptyList(),
        importedFileCount = 0,
      )
    }
    val result =
      FreeCanvasFontStorage.importFontsFromUris(
        context = ctx,
        uris = uris,
        existingFamilies = _state.value.importedFonts,
      )
    if (result.importedFileCount > 0) {
      _state.update { it.copy(importedFonts = result.families) }
      persistImportedFonts(result.families)
    }
    return result
  }

  internal fun importFontPayloads(
    filesDir: File,
    payloads: List<Pair<String, ByteArray>>,
  ): ImportedFontsBatchResult {
    val result =
      FreeCanvasFontStorage.importFontPayloads(
        filesDir = filesDir,
        payloads = payloads,
        existingFamilies = _state.value.importedFonts,
      )
    if (result.importedFileCount > 0) {
      _state.update { it.copy(importedFonts = result.families) }
      persistImportedFonts(result.families)
    }
    return result
  }

  private fun persistImportedFonts(families: List<ImportedFontFamily>) {
    val encoded = FreeCanvasFontStorage.encodeImportedFontsJson(families)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.IMPORTED_FONTS_JSON] = encoded
        }
      }
    }
  }

  fun deleteImportedFont(familyId: String) {
    val target = _state.value.importedFonts.firstOrNull { it.id == familyId } ?: return
    appContext?.let { ctx ->
      FreeCanvasFontStorage.deleteImportedFontFiles(ctx.filesDir, familyId)
    } ?: FreeCanvasFontStorage.evictCachesForFamily(familyId)

    var updatedFamilies: List<ImportedFontFamily> = emptyList()
    var clearedDefaultCustom = false
    _state.update { current ->
      val nextFamilies = current.importedFonts.filterNot { it.id == familyId }
      updatedFamilies = nextFamilies
      val clearDefault = current.defaultCustomFontId == familyId
      clearedDefaultCustom = clearDefault
      current.copy(
        importedFonts = nextFamilies,
        defaultCustomFontId = if (clearDefault) null else current.defaultCustomFontId,
      )
    }
    val encoded = FreeCanvasFontStorage.encodeImportedFontsJson(updatedFamilies)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.IMPORTED_FONTS_JSON] = encoded
          if (clearedDefaultCustom) {
            prefs.remove(FreeCanvasPrefKeys.TEXT_CUSTOM_FONT_ID)
          }
        }
      }
      showHudMessage(ctx.getString(com.sc.R.string.text_deleted_font_toast, target.displayName))
    } ?: showHudMessage("Deleted ${target.displayName} font")
  }

  fun beginPlacedTextSliderEdit(textId: Long) {
    val current = _state.value
    if (current.textItems.none { it.id == textId }) return
    if (prePlacedSliderSnapshot == null) {
      prePlacedSliderSnapshot = current.textItems.toList()
    }
  }

  fun updatePlacedTextFontSize(textId: Long, fontSizeWorld: Float) {
    val clamped =
      fontSizeWorld.coerceIn(
        FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD,
        FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD,
      )
    _state.update { current ->
      if (prePlacedSliderSnapshot == null) {
        prePlacedSliderSnapshot = current.textItems.toList()
      }
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(fontSizeWorld = clamped) else item
        }
      current.copy(textItems = updated)
    }
  }

  fun commitPlacedTextSliderEdit() {
    val baseline = prePlacedSliderSnapshot ?: return
    prePlacedSliderSnapshot = null
    _state.update { current ->
      if (current.textItems != baseline) {
        withRecomputedUnsavedChanges(
          current.copy(
            undoHistory =
              current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
            redoHistory = emptyList(),
          )
        )
      } else {
        current
      }
    }
  }

  fun updatePlacedTextFont(textId: Long, font: FreeCanvasFontOption) {
    updatePlacedTextFontSelection(textId = textId, font = font, customFontId = null)
  }

  fun updatePlacedTextFontSelection(
    textId: Long,
    font: FreeCanvasFontOption,
    customFontId: String? = null,
  ) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      val validatedCustomId =
        customFontId?.takeIf { id -> current.importedFonts.any { it.id == id && it.hasNormal } }
      if (existing.fontOption == font && existing.customFontId == validatedCustomId) {
        return@update current
      }
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) {
            val withFont = item.copy(fontOption = font, customFontId = validatedCustomId)
            withFont.copy(
              isBold =
                if (
                  withFont.supportsBoldStyle(
                    importedFonts = current.importedFonts,
                    fallbackFontOption = current.defaultTextFont,
                    fallbackCustomFontId = current.defaultCustomFontId,
                    context = appContext,
                  )
                ) {
                  withFont.isBold
                } else {
                  false
                },
              isItalic =
                if (
                  withFont.supportsItalicStyle(
                    importedFonts = current.importedFonts,
                    fallbackFontOption = current.defaultTextFont,
                    fallbackCustomFontId = current.defaultCustomFontId,
                    context = appContext,
                  )
                ) {
                  withFont.isItalic
                } else {
                  false
                },
            )
          } else {
            item
          }
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun togglePlacedTextBold(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (
        !existing.supportsBoldStyle(
          importedFonts = current.importedFonts,
          fallbackFontOption = current.defaultTextFont,
          fallbackCustomFontId = current.defaultCustomFontId,
          context = appContext,
        )
      ) {
        return@update current
      }
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isBold = !item.isBold) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun togglePlacedTextItalic(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (
        !existing.supportsItalicStyle(
          importedFonts = current.importedFonts,
          fallbackFontOption = current.defaultTextFont,
          fallbackCustomFontId = current.defaultCustomFontId,
          context = appContext,
        )
      ) {
        return@update current
      }
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isItalic = !item.isItalic) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun togglePlacedTextUnderline(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      if (current.textItems.none { it.id == textId }) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isUnderline = !item.isUnderline) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun togglePlacedTextStrikethrough(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      if (current.textItems.none { it.id == textId }) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isStrikethrough = !item.isStrikethrough) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun togglePlacedTextCheckboxEveryLine(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      if (current.textItems.none { it.id == textId }) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(checkboxEveryLine = !item.checkboxEveryLine) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun toggleTextItemCheckboxLine(textId: Long, lineIndex: Int) {
    if (lineIndex < 0) return
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (!target.checkboxEveryLine) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) {
            val nextChecked =
              if (lineIndex in item.checkedLineIndices) item.checkedLineIndices - lineIndex
              else item.checkedLineIndices + lineIndex
            item.copy(checkedLineIndices = nextChecked)
          } else {
            item
          }
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun updatePlacedTextPaletteColor(textId: Long, colorIndex: Int) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      val safeIndex = colorIndex.coerceIn(0, current.textPaletteColors.lastIndex.coerceAtLeast(0))
      if (existing.colorIndex == safeIndex && existing.customColorArgb == null) {
        return@update current
      }
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(colorIndex = safeIndex, customColorArgb = null)
          else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun updatePlacedTextCustomColor(textId: Long, color: Color) {
    prePlacedSliderSnapshot = null
    val argb = color.toArgb()
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (existing.customColorArgb == argb) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(customColorArgb = argb) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = updated,
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun deletePlacedTextItem(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      val baseline = current.textItems.toList()
      val remaining = current.textItems.filterNot { it.id == textId }
      val animEntry =
        FreeCanvasDeletingText(
          animId = nextDeletingTextAnimId++,
          item = target,
          targetWorldPos = null,
        )
      val shouldPushUndo = target.text.isNotBlank()
      withRecomputedUnsavedChanges(
        current.copy(
          textItems = remaining,
          selectedTextId = if (current.selectedTextId == textId) null else current.selectedTextId,
          editingTextId = if (current.editingTextId == textId) null else current.editingTextId,
          deletingText = animEntry,
          undoHistory =
            if (shouldPushUndo) {
              current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems)
            } else {
              current.undoHistory
            },
          redoHistory = if (shouldPushUndo) emptyList() else current.redoHistory,
        )
      )
    }
  }

  fun placeNewTextAtViewportCenter(safeViewCenter: Offset? = null) {
    commitOrClearTextFocus()
    clearEraseTracking()
    preTransformTextSnapshot = null
    _state.update { current ->
      val viewCenter =
        if (
          safeViewCenter != null &&
            safeViewCenter.x.isFinite() &&
            safeViewCenter.y.isFinite() &&
            current.viewportSize.width > 0 &&
            current.viewportSize.height > 0
        ) {
          Offset(
            x = safeViewCenter.x.coerceIn(0f, current.viewportSize.width.toFloat()),
            y = safeViewCenter.y.coerceIn(0f, current.viewportSize.height.toFloat()),
          )
        } else if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          Offset(current.viewportSize.width * 0.5f, current.viewportSize.height * 0.5f)
        } else {
          Offset.Zero
        }
      val worldCenter =
        if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          current.viewToCanvas(viewCenter)
        } else if (current.isInfiniteCanvas) {
          Offset.Zero
        } else {
          Offset(current.worldWidth * 0.5f, current.worldHeight * 0.5f)
        }
      preEditTextSnapshot = current.textItems.toList()
      val newId = nextTextId++
      val assignedZOrder = allocateNextZOrderLocked(current.strokes, current.textItems)
      val safeScale = current.renderScale
      val placedFontSizeWorld =
        if (current.relativeSizeScaling) {
          (current.textFontSizeWorld / safeScale).coerceIn(
            FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD,
            FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD,
          )
        } else {
          current.textFontSizeWorld
        }
      val newItem =
        FreeCanvasTextItem(
          id = newId,
          text = "",
          centerX = worldCenter.x,
          centerY = worldCenter.y,
          fontSizeWorld = placedFontSizeWorld,
          colorIndex = current.selectedTextColorIndex,
          fontOption = current.defaultTextFont,
          customFontId = current.defaultCustomFontId,
          checkboxEveryLine = current.newTextCheckboxEveryLine,
          zOrder = assignedZOrder,
        )
      rawSelectedTextRotationDeg = 0f
      current.copy(
        textItems = current.textItems + newItem,
        selectedTextId = newId,
        editingTextId = newId,
        textFocusRequestToken = current.textFocusRequestToken + 1L,
        isTouchMode = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun selectText(id: Long?) {
    if (id == null) {
      commitOrClearTextFocus()
      return
    }
    val snap = _state.value
    if (snap.editingTextId != null && snap.editingTextId != id) {
      commitOrClearTextFocus()
    }
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == id } ?: return@update current
      rawSelectedTextRotationDeg = target.rotationDegrees
      current.copy(
        selectedTextId = target.id,
        selectedImageId = null,
        isDraggingImage = false,
        isImageOverTrash = false,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun startEditingText(id: Long) {
    val snap = _state.value
    if (snap.editingTextId == id) {
      requestTextFocus(id)
      return
    }
    if (snap.editingTextId != null) {
      commitOrClearTextFocus()
    }
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == id } ?: return@update current
      preEditTextSnapshot = current.textItems.toList()
      rawSelectedTextRotationDeg = target.rotationDegrees
      current.copy(
        selectedTextId = target.id,
        editingTextId = target.id,
        textFocusRequestToken = current.textFocusRequestToken + 1L,
        isDraggingText = false,
        isTextOverTrash = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun requestTextFocus(id: Long) {
    val snap = _state.value
    if (snap.editingTextId != null && snap.editingTextId != id) {
      commitOrClearTextFocus()
    }
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == id } ?: return@update current
      if (preEditTextSnapshot == null || current.editingTextId != id) {
        preEditTextSnapshot = current.textItems.toList()
      }
      rawSelectedTextRotationDeg = target.rotationDegrees
      current.copy(
        selectedTextId = target.id,
        editingTextId = target.id,
        textFocusRequestToken = current.textFocusRequestToken + 1L,
        isDraggingText = false,
        isTextOverTrash = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun updateEditingText(id: Long, newText: String) {
    _state.update { current ->
      val updated =
        current.textItems.map { item ->
          if (item.id == id) {
            val remappedChecked =
              if (item.checkboxEveryLine) {
                remapCheckedLineIndicesOnTextEdit(item.text, newText, item.checkedLineIndices)
              } else {
                item.checkedLineIndices
              }
            item.copy(text = newText, checkedLineIndices = remappedChecked)
          } else {
            item
          }
        }
      withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun beginHandwritingOnText(id: Long) {
    val snap = _state.value
    if (snap.isPdfViewMode) return
    if (snap.editingTextId != null && snap.editingTextId != id) {
      commitOrClearTextFocus()
    }
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == id } ?: return@update current
      if (preEditTextSnapshot == null) {
        preEditTextSnapshot = current.textItems.toList()
      }
      rawSelectedTextRotationDeg = target.rotationDegrees
      current.copy(
        selectedTextId = target.id,
        selectedImageId = null,
        isDraggingImage = false,
        isImageOverTrash = false,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  internal fun appendHandwrittenText(
    id: Long,
    recognizedText: String,
    language: HandwritingLanguage = HandwritingLanguage.ENGLISH,
  ) {
    val clean = HandwritingTextFormatter.normalizeHandwritingText(recognizedText, language)
    if (clean.isEmpty()) return
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == id) {
            val nextText =
              HandwritingTextFormatter.appendRecognizedWordWithSpacing(item.text, clean, language)
            if (nextText != item.text) {
              changed = true
              val remappedChecked =
                if (item.checkboxEveryLine) {
                  remapCheckedLineIndicesOnTextEdit(item.text, nextText, item.checkedLineIndices)
                } else {
                  item.checkedLineIndices
                }
              item.copy(text = nextText, checkedLineIndices = remappedChecked)
            } else {
              item
            }
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun appendNewlineToText(id: Long) {
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == id) {
            val nextText = item.text + "\n"
            changed = true
            val remappedChecked =
              if (item.checkboxEveryLine) {
                remapCheckedLineIndicesOnTextEdit(item.text, nextText, item.checkedLineIndices)
              } else {
                item.checkedLineIndices
              }
            item.copy(text = nextText, checkedLineIndices = remappedChecked)
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun setTextItemCheckboxEveryLine(id: Long, enabled: Boolean) {
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == id && item.checkboxEveryLine != enabled) {
            changed = true
            item.copy(
              checkboxEveryLine = enabled,
              checkedLineIndices = if (enabled) item.checkedLineIndices else emptySet(),
            )
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun backspaceHandwrittenText(id: Long) {
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == id && item.text.isNotEmpty()) {
            val nextText = HandwritingTextFormatter.removeLastChar(item.text)
            changed = true
            val remappedChecked =
              if (item.checkboxEveryLine) {
                remapCheckedLineIndicesOnTextEdit(item.text, nextText, item.checkedLineIndices)
              } else {
                item.checkedLineIndices
              }
            item.copy(text = nextText, checkedLineIndices = remappedChecked)
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun replaceHandwrittenText(id: Long, newText: String) {
    _state.update { current ->
      var changed = false
      val updated =
        current.textItems.map { item ->
          if (item.id == id && item.text != newText) {
            changed = true
            val remappedChecked =
              if (item.checkboxEveryLine) {
                remapCheckedLineIndicesOnTextEdit(item.text, newText, item.checkedLineIndices)
              } else {
                item.checkedLineIndices
              }
            item.copy(text = newText, checkedLineIndices = remappedChecked)
          } else {
            item
          }
        }
      if (!changed) current else withRecomputedUnsavedChanges(current.copy(textItems = updated))
    }
  }

  fun finishHandwritingOnText(id: Long) {
    val baseline = preEditTextSnapshot
    val currentItems = _state.value.textItems
    val targetExists = currentItems.any { it.id == id }
    if (targetExists) {
      // Ensure commitOrClearTextFocus pushes undo history if handwriting changed the text
      // and performs empty-item cleanup + auto-add page logic while unselecting the text.
      _state.update { current ->
        if (current.selectedTextId == id && current.editingTextId == null && baseline != null) {
          current.copy(editingTextId = id)
        } else {
          current
        }
      }
    }
    commitOrClearTextFocus()
  }

  fun commitOrClearTextFocus() {
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val hadEdit = current.editingTextId != null
      val hadSelection = current.selectedTextId != null
      if (!hadEdit && !hadSelection && !current.isDraggingText && !current.isTextOverTrash) {
        return@update current
      }
      val editingId = current.editingTextId
      val selectedId = current.selectedTextId
      val cleanedItems =
        current.textItems.filterNot { item ->
          (item.id == editingId || item.id == selectedId) && item.text.isBlank()
        }
      val baseline = preEditTextSnapshot
      val shouldPushUndo =
        hadEdit &&
          baseline != null &&
          cleanedItems != baseline
      preEditTextSnapshot = null
      val shouldAutoAdd =
        current.isPagedCanvas &&
          current.autoAddPagesEnabled &&
          hadEdit &&
          cleanedItems.firstOrNull { it.id == editingId && it.text.isNotBlank() }?.let { item ->
            val layout = current.effectivePagedLayout
            layout != null && layout.pageIndexAtDocY(item.centerY) == layout.safePageCount - 1
          } == true
      val nextPagedLayout =
        if (shouldAutoAdd) {
          current.effectivePagedLayout?.let { it.copy(pageCount = it.safePageCount + 1) }
        } else {
          current.pagedLayout
        }
      val addedPageIdx = if (shouldAutoAdd) (nextPagedLayout?.safePageCount ?: 1) - 1 else null
      val updatedSlots =
        if (shouldAutoAdd && nextPagedLayout != null && current.activeSaveSlotId != null) {
          val newMeta = buildCanvasSchemaMetadataJson(FreeCanvasType.PAGED, nextPagedLayout)
          current.saveSlots.map { s ->
            if (s.id == current.activeSaveSlotId) s.copy(schemaMetadataJson = newMeta) else s
          }
        } else {
          current.saveSlots
        }
      val nextState =
        trimPagedCanvasEdgeEmptyPages(
          current.copy(
            textItems = cleanedItems,
            pagedLayout = nextPagedLayout,
            saveSlots = updatedSlots,
            lastAutoAddedPageIndex = addedPageIdx ?: current.lastAutoAddedPageIndex,
            lastAutoAddedPageToken =
              if (addedPageIdx != null) current.lastAutoAddedPageToken + 1L
              else current.lastAutoAddedPageToken,
            selectedTextId = null,
            editingTextId = null,
            isDraggingText = false,
            isTextOverTrash = false,
            undoHistory =
              if (shouldPushUndo) {
                current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems)
              } else {
                current.undoHistory
              },
            redoHistory = if (shouldPushUndo) emptyList() else current.redoHistory,
          ),
          animateTrimTransition = true,
        )
      if (nextState.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = nextState.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(nextState)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun updateTextTrashBounds(centerInWorkspaceView: Offset, radiusPx: Float) {
    if (centerInWorkspaceView.x.isFinite() && centerInWorkspaceView.y.isFinite() && radiusPx > 0f) {
      trashDropCenterView = centerInWorkspaceView
      trashDropRadiusPx = radiusPx
    }
  }

  fun updateDefaultTextTrashBounds(centerInWorkspaceView: Offset, radiusPx: Float) {
    if (centerInWorkspaceView.x.isFinite() && centerInWorkspaceView.y.isFinite() && radiusPx > 0f) {
      trashDefaultViewportCenterView = centerInWorkspaceView
      trashDefaultRadiusPx = radiusPx
    }
  }

  private fun resolveTrashZone(current: FreeCanvasUiState): Pair<Offset, Float>? {
    val measuredCenter = trashDropCenterView
    val measuredRadius = trashDropRadiusPx
    if (measuredCenter != null && measuredRadius > 0f) {
      return measuredCenter to measuredRadius
    }
    val defaultCenter = trashDefaultViewportCenterView
    val defaultRadius = trashDefaultRadiusPx
    if (defaultCenter != null && defaultRadius > 0f) {
      return defaultCenter to defaultRadius
    }
    if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
      val density = appContext?.resources?.displayMetrics?.density ?: 3f
      val radius = 32f * density
      val center =
        Offset(
          x = current.viewportSize.width * 0.5f,
          y = (current.viewportSize.height - (28f + 32f) * density).coerceAtLeast(radius),
        )
      return center to radius
    }
    return null
  }

  private fun computeIsTextOverTrash(
    current: FreeCanvasUiState,
    item: FreeCanvasTextItem,
    pointerView: Offset?,
  ): Boolean {
    val (trashCenter, trashRadius) = resolveTrashZone(current) ?: return false
    val safeZoom = current.renderScale
    val itemVisY =
      current.effectivePagedLayout?.docYToVisualY(item.centerY, current.seamlessPages)
        ?: item.centerY
    val textCenterView =
      Offset(
        x = item.centerX * safeZoom + current.panOffset.x,
        y = itemVisY * safeZoom + current.panOffset.y,
      )
    val hitRadius = (trashRadius * 1.48f).coerceAtLeast(trashRadius + 24f)
    if ((textCenterView - trashCenter).getDistance() <= hitRadius) {
      return true
    }
    if (pointerView != null && (pointerView - trashCenter).getDistance() <= hitRadius) {
      val box =
        measureTextItemWorldBox(
          item = item,
          context = appContext,
          importedFonts = current.importedFonts,
          fallbackFontOption = current.defaultTextFont,
          fallbackCustomFontId = current.defaultCustomFontId,
        )
      val dx = (trashCenter.x - textCenterView.x) / safeZoom
      val dy = (trashCenter.y - textCenterView.y) / safeZoom
      val rad = -item.rotationDegrees * (kotlin.math.PI.toFloat() / 180f)
      val c = kotlin.math.cos(rad)
      val s = kotlin.math.sin(rad)
      val localX = kotlin.math.abs(dx * c - dy * s)
      val localY = kotlin.math.abs(dx * s + dy * c)
      val reachWorld = hitRadius / safeZoom
      if (
        localX <= box.totalWidthWorld * 0.5f + reachWorld &&
          localY <= box.totalHeightWorld * 0.5f + reachWorld
      ) {
        return true
      }
    }
    return false
  }

  fun beginSingleFingerTextDrag(textId: Long, initialPointerView: Offset? = null) {
    val snap = _state.value
    if (snap.editingTextId != null && snap.editingTextId != textId) {
      commitOrClearTextFocus()
    }
    draggingTextPointerView = initialPointerView
    _state.update { current ->
      val target = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      var nextUndo = current.undoHistory
      var nextRedo = current.redoHistory
      if (current.editingTextId == textId) {
        val editBaseline = preEditTextSnapshot
        val editChanged = editBaseline != null && current.textItems != editBaseline
        preEditTextSnapshot = null
        if (editChanged && target.text.isNotBlank()) {
          nextUndo = current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, editBaseline, current.imageItems)
          nextRedo = emptyList()
        }
      }
      preTransformTextSnapshot = current.textItems.toList()
      rawSelectedTextRotationDeg = target.rotationDegrees
      val overTrash = computeIsTextOverTrash(current, target, initialPointerView)
      current.copy(
        selectedTextId = target.id,
        editingTextId = null,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        undoHistory = nextUndo,
        redoHistory = nextRedo,
        isDraggingText = true,
        isTextOverTrash = overTrash,
      )
    }
  }

  fun dragSelectedTextByViewDelta(panDeltaView: Offset, pointerView: Offset? = null) {
    transformSelectedText(
      panDeltaView = panDeltaView,
      scaleFactor = 1f,
      rotationDeltaDeg = 0f,
      pointerView = pointerView,
      markDragging = true,
    )
  }

  fun beginSelectedTextTransform() {
    val current = _state.value
    val targetId = current.selectedTextId ?: return
    val item = current.textItems.firstOrNull { it.id == targetId } ?: return
    preTransformTextSnapshot = current.textItems.toList()
    rawSelectedTextRotationDeg = item.rotationDegrees
    draggingTextPointerView = null
  }

  fun transformSelectedText(
    panDeltaView: Offset,
    scaleFactor: Float,
    rotationDeltaDeg: Float,
    pointerView: Offset? = null,
    markDragging: Boolean = false,
  ) {
    val safeDx = if (panDeltaView.x.isFinite()) panDeltaView.x else 0f
    val safeDy = if (panDeltaView.y.isFinite()) panDeltaView.y else 0f
    val safeScale = if (scaleFactor.isFinite() && scaleFactor > 0f) scaleFactor else 1f
    val safeRotDelta = if (rotationDeltaDeg.isFinite()) rotationDeltaDeg else 0f
    if (pointerView != null && pointerView.x.isFinite() && pointerView.y.isFinite()) {
      draggingTextPointerView = pointerView
    }
    _state.update { current ->
      val targetId = current.selectedTextId ?: return@update current
      val safeZoom = current.renderScale
      rawSelectedTextRotationDeg += safeRotDelta
      val nextRot = snapTextRotationFourAxes(rawSelectedTextRotationDeg, thresholdDeg = 8f)
      var movedTarget: FreeCanvasTextItem? = null
      val updatedItems =
        current.textItems.map { item ->
          if (item.id != targetId) {
            item
          } else {
            val safePanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
            val safePanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
            val maxInfiniteCoord = 1_000_000_000f
            val paged = current.effectivePagedLayout
            val minX =
              when {
                current.isInfiniteCanvas -> -maxInfiniteCoord
                current.isViewingPdf && current.viewportSize.width > 0 ->
                  minOf(0f, (-safePanX) / safeZoom)
                else -> 0f
              }
            val maxX =
              when {
                current.isInfiniteCanvas -> maxInfiniteCoord
                paged != null -> paged.pageWidth
                current.isViewingPdf && current.viewportSize.width > 0 ->
                  maxOf(current.worldWidth, (current.viewportSize.width.toFloat() - safePanX) / safeZoom)
                else -> current.worldWidth
              }
            val minY =
              when {
                current.isInfiniteCanvas -> -maxInfiniteCoord
                current.isViewingPdf && current.viewportSize.height > 0 ->
                  minOf(0f, (-safePanY) / safeZoom)
                else -> 0f
              }
            val maxY =
              when {
                current.isInfiniteCanvas -> maxInfiniteCoord
                paged != null -> paged.canonicalTotalHeight
                current.isViewingPdf && current.viewportSize.height > 0 ->
                  maxOf(current.worldHeight, (current.viewportSize.height.toFloat() - safePanY) / safeZoom)
                else -> current.worldHeight
              }
            val nextX = (item.centerX + safeDx / safeZoom).coerceIn(minX, maxX)
            val nextY = (item.centerY + safeDy / safeZoom).coerceIn(minY, maxY)
            val nextSize =
              (item.fontSizeWorld * safeScale).coerceIn(
                FreeCanvasTextPalette.MIN_PINCH_FONT_SIZE_WORLD,
                FreeCanvasTextPalette.MAX_PINCH_FONT_SIZE_WORLD,
              )
            item.copy(
              centerX = nextX,
              centerY = nextY,
              fontSizeWorld = nextSize,
              rotationDegrees = nextRot,
            ).also { movedTarget = it }
          }
        }
      val nextDragging = current.isDraggingText || markDragging
      val activeMoved = movedTarget
      val nextOverTrash =
        if (nextDragging && activeMoved != null) {
          computeIsTextOverTrash(current, activeMoved, draggingTextPointerView)
        } else {
          false
        }
      current.copy(
        textItems = updatedItems,
        isDraggingText = nextDragging,
        isTextOverTrash = nextOverTrash,
      )
    }
  }

  fun endSelectedTextTransform(allowTrashDelete: Boolean = true) {
    draggingTextPointerView = null
    val baseline = preTransformTextSnapshot
    preTransformTextSnapshot = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val selectedId = current.selectedTextId
      val selectedItem =
        if (selectedId != null) current.textItems.firstOrNull { it.id == selectedId } else null
      val shouldDelete =
        allowTrashDelete && current.isDraggingText && current.isTextOverTrash && selectedItem != null
      val rawNext =
        if (shouldDelete) {
          val trashTargetView = resolveTrashZone(current)?.first
          val trashTargetWorld = trashTargetView?.let { current.viewToCanvas(it) }
          val remaining = current.textItems.filterNot { it.id == selectedItem.id }
          val animEntry =
            FreeCanvasDeletingText(
              animId = nextDeletingTextAnimId++,
              item = selectedItem,
              targetWorldPos = trashTargetWorld,
            )
          val shouldPushUndo = baseline != null && selectedItem.text.isNotBlank()
          current.copy(
            textItems = remaining,
            selectedTextId = null,
            editingTextId = null,
            isDraggingText = false,
            isTextOverTrash = false,
            deletingText = animEntry,
            undoHistory =
              if (shouldPushUndo) {
                current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems)
              } else {
                current.undoHistory
              },
            redoHistory = if (shouldPushUndo) emptyList() else current.redoHistory,
          )
        } else {
          val changed = baseline != null && current.textItems != baseline
          current.copy(
            isDraggingText = false,
            isTextOverTrash = false,
            undoHistory =
              if (changed) {
                current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline, current.imageItems)
              } else {
                current.undoHistory
              },
            redoHistory = if (changed) emptyList() else current.redoHistory,
          )
        }
      val trimmedNext = trimPagedCanvasEdgeEmptyPages(rawNext, animateTrimTransition = true)
      if (trimmedNext.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = trimmedNext.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(trimmedNext)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun cancelSelectedTextDrag() {
    draggingTextPointerView = null
    val baseline = preTransformTextSnapshot
    preTransformTextSnapshot = null
    _state.update { current ->
      if (!current.isDraggingText && !current.isTextOverTrash && baseline == null) {
        current
      } else {
        current.copy(
          textItems = baseline ?: current.textItems,
          isDraggingText = false,
          isTextOverTrash = false,
        )
      }
    }
  }

  fun clearDeletingText(animId: Long) {
    _state.update { current ->
      if (current.deletingText?.animId == animId) {
        current.copy(deletingText = null)
      } else {
        current
      }
    }
  }

  // ==================== Free Canvas Image Operations (v2.5.0) ====================

  private fun computeIsImageOverTrash(
    current: FreeCanvasUiState,
    item: FreeCanvasImageItem,
    pointerView: Offset?,
  ): Boolean {
    val (trashCenter, trashRadius) = resolveTrashZone(current) ?: return false
    val safeZoom = current.renderScale
    val visCenter = item.visibleCenterWorld()
    val itemVisY =
      current.effectivePagedLayout?.docYToVisualY(visCenter.y, current.seamlessPages)
        ?: visCenter.y
    val imageCenterView =
      Offset(
        x = visCenter.x * safeZoom + current.panOffset.x,
        y = itemVisY * safeZoom + current.panOffset.y,
      )
    val hitRadius = (trashRadius * 1.48f).coerceAtLeast(trashRadius + 24f)
    if ((imageCenterView - trashCenter).getDistance() <= hitRadius) {
      return true
    }
    if (pointerView != null && (pointerView - trashCenter).getDistance() <= hitRadius) {
      return true
    }
    return false
  }

  fun addImageAtViewportCenter(
    imageFileId: String,
    naturalWidthPx: Int,
    naturalHeightPx: Int,
    overrideViewPoint: Offset? = null,
  ): Long? {
    if (_state.value.isPdfViewMode) return null
    val safeFileId = FreeCanvasImageStorage.sanitizeFileId(imageFileId)
    var createdId: Long? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val safeZoom = current.renderScale.coerceAtLeast(0.01f)
      val vpCenterView =
        if (overrideViewPoint != null && overrideViewPoint.x.isFinite() && overrideViewPoint.y.isFinite()) {
          overrideViewPoint
        } else if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          Offset(current.viewportSize.width * 0.5f, current.viewportSize.height * 0.5f)
        } else {
          Offset.Zero
        }
      val worldCenter =
        if (overrideViewPoint != null && overrideViewPoint.x.isFinite() && overrideViewPoint.y.isFinite()) {
          current.viewToCanvas(vpCenterView)
        } else if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          current.viewToCanvas(vpCenterView)
        } else if (current.isInfiniteCanvas) {
          Offset.Zero
        } else {
          Offset(current.worldWidth * 0.5f, current.worldHeight * 0.5f)
        }
      val (initW, initH) =
        FreeCanvasImageItem.computeInitialWorldSize(
          naturalWidthPx = naturalWidthPx,
          naturalHeightPx = naturalHeightPx,
          viewportWidthPx = current.viewportSize.width,
          viewportHeightPx = current.viewportSize.height,
          renderScale = safeZoom,
          pagedPageWidth = current.effectivePagedLayout?.pageWidth,
        )
      val newId = nextImageId++
      createdId = newId
      val zOrder = allocateNextZOrderLocked(current.strokes, current.textItems, current.imageItems)
      val newItem =
        FreeCanvasImageItem(
          id = newId,
          imageFileId = safeFileId,
          centerX = worldCenter.x,
          centerY = worldCenter.y,
          widthWorld = initW,
          heightWorld = initH,
          roundedCorners = true,
          zOrder = zOrder,
        )
      val undoSnap =
        FreeCanvasHistorySnapshot(current.strokes, current.textItems, current.imageItems)
      val shouldAutoAdd =
        current.isPagedCanvas &&
          current.autoAddPagesEnabled &&
          current.effectivePagedLayout?.let { layout ->
            layout.pageIndexAtDocY(worldCenter.y) == layout.safePageCount - 1
          } == true
      val nextPagedLayout =
        if (shouldAutoAdd) {
          current.effectivePagedLayout?.let { it.copy(pageCount = it.safePageCount + 1) }
        } else {
          current.pagedLayout
        }
      val addedPageIdx = if (shouldAutoAdd) (nextPagedLayout?.safePageCount ?: 1) - 1 else null
      val updatedSlots =
        if (shouldAutoAdd && nextPagedLayout != null && current.activeSaveSlotId != null) {
          val newMeta = buildCanvasSchemaMetadataJson(FreeCanvasType.PAGED, nextPagedLayout)
          current.saveSlots.map { s ->
            if (s.id == current.activeSaveSlotId) s.copy(schemaMetadataJson = newMeta) else s
          }
        } else {
          current.saveSlots
        }
      val nextState =
        trimPagedCanvasEdgeEmptyPages(
          current.copy(
            imageItems = current.imageItems + newItem,
            selectedImageId = newId,
            selectedTextId = null,
            editingTextId = null,
            isDraggingImage = false,
            isImageOverTrash = false,
            isDraggingText = false,
            isTextOverTrash = false,
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            pagedLayout = nextPagedLayout,
            saveSlots = updatedSlots,
            lastAutoAddedPageIndex = addedPageIdx ?: current.lastAutoAddedPageIndex,
            lastAutoAddedPageToken =
              if (addedPageIdx != null) current.lastAutoAddedPageToken + 1L
              else current.lastAutoAddedPageToken,
            undoHistory = current.undoHistory + undoSnap,
            redoHistory = emptyList(),
          ),
          animateTrimTransition = true,
        )
      if (nextState.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = nextState.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(nextState)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return createdId
  }

  fun selectImage(id: Long?) {
    if (id == null) {
      _state.update { current ->
        if (current.selectedImageId == null && !current.isDraggingImage && !current.isImageOverTrash) {
          current
        } else {
          current.copy(
            selectedImageId = null,
            isDraggingImage = false,
            isImageOverTrash = false,
          )
        }
      }
      return
    }
    commitOrClearTextFocus()
    preTransformImageSnapshot = null
    draggingImagePointerView = null
    _state.update { current ->
      val target = current.imageItems.firstOrNull { it.id == id } ?: return@update current
      rawSelectedImageRotationDeg = target.rotationDegrees
      current.copy(
        selectedImageId = target.id,
        selectedTextId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun beginSingleFingerImageDrag(imageId: Long, initialPointerView: Offset? = null) {
    commitOrClearTextFocus()
    draggingImagePointerView = initialPointerView
    _state.update { current ->
      val target = current.imageItems.firstOrNull { it.id == imageId } ?: return@update current
      preTransformImageSnapshot = current.imageItems.toList()
      rawSelectedImageRotationDeg = target.rotationDegrees
      val overTrash = computeIsImageOverTrash(current, target, initialPointerView)
      current.copy(
        selectedImageId = target.id,
        selectedTextId = null,
        editingTextId = null,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        isDraggingImage = true,
        isImageOverTrash = overTrash,
      )
    }
  }

  fun dragSelectedImageByViewDelta(panDeltaView: Offset, pointerView: Offset? = null) {
    transformSelectedImage(
      panDeltaView = panDeltaView,
      scaleFactor = 1f,
      rotationDeltaDeg = 0f,
      pointerView = pointerView,
      markDragging = true,
    )
  }

  fun beginSelectedImageTransform() {
    val current = _state.value
    val targetId = current.selectedImageId ?: return
    val item = current.imageItems.firstOrNull { it.id == targetId } ?: return
    preTransformImageSnapshot = current.imageItems.toList()
    rawSelectedImageRotationDeg = item.rotationDegrees
    draggingImagePointerView = null
  }

  fun transformSelectedImage(
    panDeltaView: Offset,
    scaleFactor: Float,
    rotationDeltaDeg: Float,
    pointerView: Offset? = null,
    markDragging: Boolean = false,
  ) {
    val safeDx = if (panDeltaView.x.isFinite()) panDeltaView.x else 0f
    val safeDy = if (panDeltaView.y.isFinite()) panDeltaView.y else 0f
    val safeScale = if (scaleFactor.isFinite() && scaleFactor > 0f) scaleFactor else 1f
    val safeRotDelta = if (rotationDeltaDeg.isFinite()) rotationDeltaDeg else 0f
    if (pointerView != null && pointerView.x.isFinite() && pointerView.y.isFinite()) {
      draggingImagePointerView = pointerView
    }
    _state.update { current ->
      val targetId = current.selectedImageId ?: return@update current
      val safeZoom = current.renderScale
      rawSelectedImageRotationDeg += safeRotDelta
      val nextRot = snapTextRotationFourAxes(rawSelectedImageRotationDeg, thresholdDeg = 8f)
      var movedTarget: FreeCanvasImageItem? = null
      val updatedItems =
        current.imageItems.map { item ->
          if (item.id != targetId) {
            item
          } else {
            val safePanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
            val safePanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
            val maxInfiniteCoord = 1_000_000_000f
            val paged = current.effectivePagedLayout
            val minX =
              when {
                current.isInfiniteCanvas -> -maxInfiniteCoord
                current.isViewingPdf && current.viewportSize.width > 0 ->
                  minOf(0f, (-safePanX) / safeZoom)
                else -> 0f
              }
            val maxX =
              when {
                current.isInfiniteCanvas -> maxInfiniteCoord
                paged != null -> paged.pageWidth
                current.isViewingPdf && current.viewportSize.width > 0 ->
                  maxOf(current.worldWidth, (current.viewportSize.width.toFloat() - safePanX) / safeZoom)
                else -> current.worldWidth
              }
            val minY =
              when {
                current.isInfiniteCanvas -> -maxInfiniteCoord
                current.isViewingPdf && current.viewportSize.height > 0 ->
                  minOf(0f, (-safePanY) / safeZoom)
                else -> 0f
              }
            val maxY =
              when {
                current.isInfiniteCanvas -> maxInfiniteCoord
                paged != null -> paged.canonicalTotalHeight
                current.isViewingPdf && current.viewportSize.height > 0 ->
                  maxOf(current.worldHeight, (current.viewportSize.height.toFloat() - safePanY) / safeZoom)
                else -> current.worldHeight
              }
            val nextX = (item.centerX + safeDx / safeZoom).coerceIn(minX, maxX)
            val nextY = (item.centerY + safeDy / safeZoom).coerceIn(minY, maxY)
            val aspect = (item.safeWidthWorld / item.safeHeightWorld).coerceIn(0.05f, 20f)
            val nextW =
              (item.safeWidthWorld * safeScale)
                .coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE)
            val nextH =
              (nextW / aspect)
                .coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE)
            item.copy(
              centerX = nextX,
              centerY = nextY,
              widthWorld = nextW,
              heightWorld = nextH,
              rotationDegrees = nextRot,
            ).also { movedTarget = it }
          }
        }
      val nextDragging = current.isDraggingImage || markDragging
      val activeMoved = movedTarget
      val nextOverTrash =
        if (nextDragging && activeMoved != null) {
          computeIsImageOverTrash(current, activeMoved, draggingImagePointerView)
        } else {
          false
        }
      current.copy(
        imageItems = updatedItems,
        isDraggingImage = nextDragging,
        isImageOverTrash = nextOverTrash,
      )
    }
  }

  fun endSelectedImageTransform(allowTrashDelete: Boolean = true) {
    draggingImagePointerView = null
    val baseline = preTransformImageSnapshot
    preTransformImageSnapshot = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val selectedId = current.selectedImageId
      val selectedItem =
        if (selectedId != null) current.imageItems.firstOrNull { it.id == selectedId } else null
      val shouldDelete =
        allowTrashDelete &&
          current.isDraggingImage &&
          current.isImageOverTrash &&
          selectedItem != null
      val rawNext =
        if (shouldDelete) {
          val remaining = current.imageItems.filterNot { it.id == selectedItem.id }
          val undoBase = baseline ?: current.imageItems
          current.copy(
            imageItems = remaining,
            selectedImageId = null,
            isDraggingImage = false,
            isImageOverTrash = false,
            undoHistory =
              current.undoHistory +
                FreeCanvasHistorySnapshot(current.strokes, current.textItems, undoBase),
            redoHistory = emptyList(),
          )
        } else {
          val changed = baseline != null && current.imageItems != baseline
          current.copy(
            isDraggingImage = false,
            isImageOverTrash = false,
            undoHistory =
              if (changed) {
                current.undoHistory +
                  FreeCanvasHistorySnapshot(current.strokes, current.textItems, baseline)
              } else {
                current.undoHistory
              },
            redoHistory = if (changed) emptyList() else current.redoHistory,
          )
        }
      val trimmedNext = trimPagedCanvasEdgeEmptyPages(rawNext, animateTrimTransition = true)
      if (trimmedNext.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = trimmedNext.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(trimmedNext)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun cancelSelectedImageDrag() {
    draggingImagePointerView = null
    val baseline = preTransformImageSnapshot
    preTransformImageSnapshot = null
    _state.update { current ->
      if (!current.isDraggingImage && !current.isImageOverTrash && baseline == null) {
        current
      } else {
        current.copy(
          imageItems = baseline ?: current.imageItems,
          isDraggingImage = false,
          isImageOverTrash = false,
        )
      }
    }
  }

  fun beginImageCropChange(imageId: Long) {
    val current = _state.value
    if (current.imageItems.any { it.id == imageId }) {
      preCropImageSnapshot = current.imageItems.toList()
    }
  }

  fun updateImageCrop(
    imageId: Long,
    cropLeft: Float,
    cropTop: Float,
    cropRight: Float,
    cropBottom: Float,
  ) {
    _state.update { current ->
      val updated =
        current.imageItems.map { item ->
          if (item.id == imageId) {
            item.withCrop(cropLeft, cropTop, cropRight, cropBottom)
          } else {
            item
          }
        }
      withRecomputedUnsavedChanges(current.copy(imageItems = updated))
    }
  }

  fun endImageCropChange() {
    val baseline = preCropImageSnapshot
    preCropImageSnapshot = null
    if (baseline == null) return
    _state.update { current ->
      if (current.imageItems == baseline) {
        current
      } else {
        withRecomputedUnsavedChanges(
          current.copy(
            undoHistory =
              current.undoHistory +
                FreeCanvasHistorySnapshot(current.strokes, current.textItems, baseline),
            redoHistory = emptyList(),
          )
        )
      }
    }
  }

  fun resetImageCrop(imageId: Long) {
    _state.update { current ->
      val target = current.imageItems.firstOrNull { it.id == imageId } ?: return@update current
      if (!target.hasCrop) return@update current
      val baseline = current.imageItems.toList()
      val updated =
        current.imageItems.map { item ->
          if (item.id == imageId) item.withCrop(0f, 0f, 0f, 0f) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          imageItems = updated,
          undoHistory =
            current.undoHistory +
              FreeCanvasHistorySnapshot(current.strokes, current.textItems, baseline),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun setImageRoundedCorners(imageId: Long, rounded: Boolean) {
    _state.update { current ->
      val target = current.imageItems.firstOrNull { it.id == imageId } ?: return@update current
      if (target.roundedCorners == rounded) return@update current
      val baseline = current.imageItems.toList()
      val updated =
        current.imageItems.map { item ->
          if (item.id == imageId) item.copy(roundedCorners = rounded) else item
        }
      withRecomputedUnsavedChanges(
        current.copy(
          imageItems = updated,
          undoHistory =
            current.undoHistory +
              FreeCanvasHistorySnapshot(current.strokes, current.textItems, baseline),
          redoHistory = emptyList(),
        )
      )
    }
  }

  fun deleteImage(imageId: Long) {
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (current.imageItems.none { it.id == imageId }) return@update current
      val baseline = current.imageItems.toList()
      val remaining = current.imageItems.filterNot { it.id == imageId }
      val rawNext =
        current.copy(
          imageItems = remaining,
          selectedImageId = if (current.selectedImageId == imageId) null else current.selectedImageId,
          isDraggingImage = false,
          isImageOverTrash = false,
          undoHistory =
            current.undoHistory +
              FreeCanvasHistorySnapshot(current.strokes, current.textItems, baseline),
          redoHistory = emptyList(),
        )
      val trimmedNext = trimPagedCanvasEdgeEmptyPages(rawNext, animateTrimTransition = true)
      if (trimmedNext.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = trimmedNext.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(trimmedNext)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun markActiveStrokeStartedFromEdge(nowMs: Long = System.currentTimeMillis()) {
    activeStrokeStartedFromEdge = true
    activeStrokeStartTimeMs = nowMs
  }

  fun hasRecentEdgeStroke(nowMs: Long = System.currentTimeMillis()): Boolean {
    val active = activeStrokeStartedFromEdge
    val hasCommitted =
      (lastCommittedEdgeStrokeId != null || lastCommittedEdgePreEraseStrokes != null) &&
        (nowMs - lastCommittedEdgeTimeMs) <= 1200L
    return active || hasCommitted
  }

  fun onExternalSystemBarReveal(nowMs: Long = System.currentTimeMillis()) {
    cancelOrRollbackRecentEdgeStroke(nowMs)
    _systemBarRevealToken.value = _systemBarRevealToken.value + 1L
  }

  fun cancelOrRollbackRecentEdgeStroke(nowMs: Long = System.currentTimeMillis()) {
    val stateNow = _state.value
    if (
      activeStrokeStartedFromEdge ||
        stateNow.activeStroke != null ||
        isStrokeErasingGesture ||
        isAreaErasingGesture
    ) {
      cancelActiveStroke()
      activeStrokeStartedFromEdge = false
      lastCommittedEdgeStrokeId = null
      lastCommittedEdgePreEraseStrokes = null
      return
    }
    val preEraseSnapshot = lastCommittedEdgePreEraseStrokes
    if (preEraseSnapshot != null && (nowMs - lastCommittedEdgeTimeMs) <= 1200L) {
      lastCommittedEdgePreEraseStrokes = null
      lastCommittedEdgeStrokeId = null
      _state.update { current ->
        val nextUndo =
          if (current.undoHistory.lastOrNull()?.strokes === preEraseSnapshot ||
            current.undoHistory.lastOrNull()?.strokes == preEraseSnapshot
          ) {
            current.undoHistory.dropLast(1)
          } else {
            current.undoHistory
          }
        withRecomputedUnsavedChanges(
          current.copy(
            strokes = preEraseSnapshot,
            undoHistory = nextUndo,
            redoHistory = emptyList(),
          )
        )
      }
      return
    }
    val recentStrokeId = lastCommittedEdgeStrokeId
    if (recentStrokeId != null && (nowMs - lastCommittedEdgeTimeMs) <= 1200L) {
      lastCommittedEdgeStrokeId = null
      _state.update { current ->
        val idx = current.strokes.indexOfLast { it.id == recentStrokeId }
        if (idx < 0) return@update current
        val nextStrokes = current.strokes.toMutableList().apply { removeAt(idx) }.toList()
        val nextUndo =
          if (current.undoHistory.lastOrNull()?.strokes?.size == current.strokes.size - 1) {
            current.undoHistory.dropLast(1)
          } else {
            current.undoHistory
          }
        withRecomputedUnsavedChanges(
          current.copy(
            strokes = nextStrokes,
            undoHistory = nextUndo,
            redoHistory = emptyList(),
          )
        )
      }
    }
  }

  fun startStrokeAtViewPoint(viewPoint: Offset) {
    val current = _state.value
    val paged = current.effectivePagedLayout
    if (paged != null) {
      crossPageGesturePreSnapshot = current.strokes
      crossPageCommittedAnySegment = false
      val visPt = current.viewToVisualWorld(viewPoint)
      if (visPt.x < 0f || visPt.x > paged.pageWidth) {
        activeStrokeLockedPageIndex = null
        return
      }
      val pageIdx = paged.pageIndexAtVisualY(visPt.y, current.seamlessPages)
      if (!paged.isVisualYOnPage(visPt.y, pageIdx, current.seamlessPages)) {
        activeStrokeLockedPageIndex = null
        return
      }
      activeStrokeLockedPageIndex = pageIdx
      val localY = paged.visualYToPageLocalY(visPt.y, pageIdx, current.seamlessPages)
      val docPt =
        Offset(
          x = visPt.x.coerceIn(0f, paged.pageWidth),
          y = paged.pageLocalYToDocY(pageIdx, localY),
        )
      startStrokeAtCanvasPoint(docPt, preserveLockedPage = true)
      return
    }
    crossPageGesturePreSnapshot = null
    crossPageCommittedAnySegment = false
    activeStrokeLockedPageIndex = null
    val canvasPoint = current.viewToCanvas(viewPoint)
    startStrokeAtCanvasPoint(canvasPoint, preserveLockedPage = false)
  }

  fun startStrokeAtCanvasPoint(point: Offset, preserveLockedPage: Boolean = false) {
    val current = _state.value
    val activeTool = current.selectedTool
    val isEraser = activeTool == DrawingTool.ERASER
    val worldThickness = current.effectiveToolWorldThicknessPx(activeTool)
    if (isEraser && current.strokeEraserEnabled) {
      isStrokeErasingGesture = true
      lastStrokeEraserPoint = point
      preStrokeEraseSnapshot = current.strokes
      _liveEraserCursorCanvasPosition.value = point
      val eraserRadius = (worldThickness * 0.5f).coerceAtLeast(0.5f)
      _state.update { stateNow ->
        val updatedStrokes =
          StrokeEraseHelper.eraseTouchedStrokes(stateNow.strokes, point, point, eraserRadius)
        if (updatedStrokes === stateNow.strokes &&
          stateNow.activeStroke == null &&
          stateNow.eraserCursorCanvasPosition == null
        ) {
          stateNow
        } else {
          stateNow.copy(
            strokes = updatedStrokes,
            activeStroke = null,
            eraserCursorCanvasPosition = null,
          )
        }
      }
      return
    }

    clearEraseTracking(preserveLockedPage = preserveLockedPage)
    if (isEraser) {
      isAreaErasingGesture = true
      preAreaEraseSnapshot = current.strokes
      _liveEraserCursorCanvasPosition.value = point
    }
    val strokeColor =
      when (activeTool) {
        DrawingTool.BRUSH -> current.selectedColor.copy(alpha = 1f)
        DrawingTool.HIGHLIGHTER ->
          current.selectedHighlightColor.copy(alpha = current.highlightOpacityAlpha)
        DrawingTool.ERASER -> Color.Black
      }
    val assignedZOrder = allocateNextZOrderLocked(current.strokes, current.textItems)
    val stroke =
      DrawingStroke(
        id = nextStrokeId++,
        points = listOf(point),
        color = strokeColor,
        strokeWidthPx = worldThickness,
        tool = activeTool,
        zOrder = assignedZOrder,
      )
    if (!activeStrokeStartedFromEdge) {
      activeStrokeStartTimeMs = System.currentTimeMillis()
    }
    _state.update { stateNow ->
      stateNow.copy(
        activeStroke = stroke,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun appendViewPoints(viewPoints: List<Offset>) {
    if (viewPoints.isEmpty()) return
    val snap = _state.value
    val safeZoom = snap.renderScale
    val panX = if (snap.panOffset.x.isFinite()) snap.panOffset.x else 0f
    val panY = if (snap.panOffset.y.isFinite()) snap.panOffset.y else 0f
    val invZoom = 1f / safeZoom
    val paged = snap.effectivePagedLayout
    if (paged != null) {
      if (isStrokeErasingGesture) {
        val eraserPts = ArrayList<Offset>(viewPoints.size)
        for (i in viewPoints.indices) {
          val pt = viewPoints[i]
          val rawX = (pt.x - panX) * invZoom
          val rawVisY = (pt.y - panY) * invZoom
          val pageIdx = paged.pageIndexAtVisualY(rawVisY, snap.seamlessPages)
          if (rawX in 0f..paged.pageWidth && paged.isVisualYOnPage(rawVisY, pageIdx, snap.seamlessPages)) {
            val localY = paged.visualYToPageLocalY(rawVisY, pageIdx, snap.seamlessPages)
            eraserPts.add(Offset(rawX.coerceIn(0f, paged.pageWidth), paged.pageLocalYToDocY(pageIdx, localY)))
          }
        }
        if (eraserPts.isNotEmpty()) appendCanvasPoints(eraserPts)
        return
      }
      val batch = ArrayList<Offset>(viewPoints.size)
      for (i in viewPoints.indices) {
        val pt = viewPoints[i]
        val rawX = (pt.x - panX) * invZoom
        val rawVisY = (pt.y - panY) * invZoom
        val pageIdx = paged.pageIndexAtVisualY(rawVisY, snap.seamlessPages)
        val onPage =
          rawX in 0f..paged.pageWidth &&
            paged.isVisualYOnPage(rawVisY, pageIdx, snap.seamlessPages)
        if (!onPage) {
          if (batch.isNotEmpty()) {
            appendCanvasPoints(batch.toList())
            batch.clear()
          }
          commitActiveSegmentWithoutUndo()
          activeStrokeLockedPageIndex = null
          continue
        }
        val localY = paged.visualYToPageLocalY(rawVisY, pageIdx, snap.seamlessPages)
        val docPt =
          Offset(
            x = rawX.coerceIn(0f, paged.pageWidth),
            y = paged.pageLocalYToDocY(pageIdx, localY),
          )
        if (activeStrokeLockedPageIndex != null && activeStrokeLockedPageIndex != pageIdx) {
          if (batch.isNotEmpty()) {
            appendCanvasPoints(batch.toList())
            batch.clear()
          }
          commitActiveSegmentWithoutUndo()
          activeStrokeLockedPageIndex = pageIdx
          startStrokeAtCanvasPoint(docPt, preserveLockedPage = true)
        } else if (_state.value.activeStroke == null) {
          activeStrokeLockedPageIndex = pageIdx
          startStrokeAtCanvasPoint(docPt, preserveLockedPage = true)
        } else {
          batch.add(docPt)
        }
      }
      if (batch.isNotEmpty()) {
        appendCanvasPoints(batch)
      }
      return
    }
    val canvasPoints = ArrayList<Offset>(viewPoints.size)
    for (i in viewPoints.indices) {
      val pt = viewPoints[i]
      canvasPoints.add(Offset((pt.x - panX) * invZoom, (pt.y - panY) * invZoom))
    }
    appendCanvasPoints(canvasPoints)
  }

  private fun commitActiveSegmentWithoutUndo() {
    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      if (crossPageGesturePreSnapshot == null) {
        crossPageGesturePreSnapshot = current.strokes
      }
      crossPageCommittedAnySegment = true
      current.copy(
        strokes = current.strokes + active,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun appendCanvasPoints(newPoints: List<Offset>) {
    if (newPoints.isEmpty()) return
    if (isStrokeErasingGesture) {
      val prevAnchor = lastStrokeEraserPoint ?: newPoints.first()
      val nextCursor = newPoints.last()
      lastStrokeEraserPoint = nextCursor
      _liveEraserCursorCanvasPosition.value = nextCursor
      _state.update { current ->
        if (current.strokes.isEmpty()) return@update current
        val eraserRadius =
          (current.effectiveToolWorldThicknessPx(DrawingTool.ERASER) * 0.5f).coerceAtLeast(0.5f)
        val remaining =
          StrokeEraseHelper.eraseTouchedStrokesBatch(
            strokes = current.strokes,
            initialAnchor = prevAnchor,
            points = newPoints,
            eraserRadius = eraserRadius,
          )
        if (remaining === current.strokes && current.eraserCursorCanvasPosition == null) {
          current
        } else {
          current.copy(
            strokes = remaining,
            eraserCursorCanvasPosition = null,
          )
        }
      }
      return
    }

    if (isAreaErasingGesture) {
      _liveEraserCursorCanvasPosition.value = newPoints.last()
    }
    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      var runningLast = active.points.lastOrNull()
      val safeZoom = current.renderScale
      val minDistSq = (4f / (safeZoom * safeZoom)).coerceIn(1e-4f, 16f)
      val firstSegmentMinDistSq = (minDistSq * 0.25f).coerceAtLeast(1e-5f)
      val filtered = ArrayList<Offset>(newPoints.size)
      for (candidate in newPoints) {
        if (!candidate.x.isFinite() || !candidate.y.isFinite()) continue
        val thresholdSq =
          if (active.points.size == 1 && filtered.isEmpty()) firstSegmentMinDistSq else minDistSq
        if (runningLast == null || (candidate - runningLast).getDistanceSquared() >= thresholdSq) {
          filtered.add(candidate)
          runningLast = candidate
        }
      }
      if (filtered.isEmpty()) {
        return@update current
      }
      current.copy(
        activeStroke = active.copy(points = active.points + filtered),
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun finishStroke() {
    if (isStrokeErasingGesture) {
      val preSnapshot = preStrokeEraseSnapshot
      clearEraseTracking()
      val startedFromEdge = activeStrokeStartedFromEdge
      val startedAtMs = activeStrokeStartTimeMs
      activeStrokeStartedFromEdge = false
      val nowMs = System.currentTimeMillis()
      lastCommittedEdgeStrokeId = null
      var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
      var currentDarkTheme = false
      _state.update { current ->
        val deletedAny = preSnapshot != null && current.strokes.size < preSnapshot.size
        lastCommittedEdgePreEraseStrokes =
          if (startedFromEdge && deletedAny && (nowMs - startedAtMs) <= 1200L) preSnapshot else null
        if (lastCommittedEdgePreEraseStrokes != null) {
          lastCommittedEdgeTimeMs = nowMs
        }
        if (!deletedAny &&
          current.activeStroke == null &&
          current.eraserCursorCanvasPosition == null
        ) {
          return@update current
        }
        val nextState =
          trimPagedCanvasEdgeEmptyPages(
            current.copy(
              undoHistory =
                if (preSnapshot != null && deletedAny) {
                  current.undoHistory +
                    FreeCanvasHistorySnapshot(preSnapshot, current.textItems, current.imageItems)
                } else {
                  current.undoHistory
                },
              redoHistory = if (deletedAny) emptyList() else current.redoHistory,
              activeStroke = null,
              eraserCursorCanvasPosition = null,
            ),
            animateTrimTransition = true,
          )
        if (nextState.saveSlots !== current.saveSlots) {
          updatedSlotsSnapshot = nextState.saveSlots
          currentDarkTheme = current.isDarkTheme
        }
        withRecomputedUnsavedChanges(nextState)
      }
      updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
      mathStrokeBuffer.syncWithLiveStrokes(_state.value.strokes)
      if (preSnapshot != null && _state.value.strokes.size < preSnapshot.size) {
        _brushMathCandidate.value = null
        publishMathLiveStrokeIds()
      }
      return
    }

    val preCrossPageSnapshot = crossPageGesturePreSnapshot
    val committedCrossPageSegments = crossPageCommittedAnySegment
    crossPageGesturePreSnapshot = null
    crossPageCommittedAnySegment = false
    val preAreaSnapshot = if (isAreaErasingGesture) preAreaEraseSnapshot else null
    val preRefineSnapshot = preRefineStrokesSnapshot
    val insertBeforeId = pendingInsertBeforeStrokeId
    clearEraseTracking()
    val startedFromEdge = activeStrokeStartedFromEdge
    val startedAtMs = activeStrokeStartTimeMs
    activeStrokeStartedFromEdge = false
    activeStrokeStartTimeMs = 0L
    lastCommittedEdgePreEraseStrokes = null
    val nowMs = System.currentTimeMillis()
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    var committedStroke: DrawingStroke? = null
    var committedRenderScale = 1f
    _state.update { current ->
      val active = current.activeStroke
      if (active == null && !committedCrossPageSegments) return@update current
      if (active != null) {
        lastCommittedEdgeStrokeId =
          if (startedFromEdge && (nowMs - startedAtMs) <= 1200L) active.id else null
        lastCommittedEdgeTimeMs = nowMs
        committedStroke = active
      } else if (committedCrossPageSegments) {
        committedStroke = current.strokes.lastOrNull()
      }
      committedRenderScale = current.renderScale
      val undoBaseStrokes =
        if (committedCrossPageSegments && preCrossPageSnapshot != null) {
          preCrossPageSnapshot
        } else {
          preAreaSnapshot ?: preRefineSnapshot ?: current.strokes
        }
      val insertIdx =
        if (active != null && insertBeforeId != null) {
          current.strokes.indexOfFirst { it.id == insertBeforeId }
        } else {
          -1
        }
      val nextStrokes =
        when {
          active == null -> current.strokes
          insertIdx >= 0 -> current.strokes.toMutableList().apply { add(insertIdx, active) }.toList()
          else -> current.strokes + active
        }
      val paged = current.effectivePagedLayout
      val strokesToCheckForAutoAdd =
        if (committedCrossPageSegments && preCrossPageSnapshot != null) {
          nextStrokes.drop(preCrossPageSnapshot.size)
        } else {
          listOfNotNull(active)
        }
      val shouldAutoAdd =
        paged != null &&
          current.autoAddPagesEnabled &&
          strokesToCheckForAutoAdd.any { s ->
            !s.isEraser && s.points.any { pt -> paged.pageIndexAtDocY(pt.y) == paged.safePageCount - 1 }
          }
      val nextPagedLayout =
        if (shouldAutoAdd) paged?.copy(pageCount = paged.safePageCount + 1)
        else current.pagedLayout
      val addedPageIdx = if (shouldAutoAdd) (nextPagedLayout?.safePageCount ?: 1) - 1 else null
      val updatedSlots =
        if (shouldAutoAdd && nextPagedLayout != null && current.activeSaveSlotId != null) {
          val newMeta = buildCanvasSchemaMetadataJson(FreeCanvasType.PAGED, nextPagedLayout)
          current.saveSlots.map { s ->
            if (s.id == current.activeSaveSlotId) s.copy(schemaMetadataJson = newMeta) else s
          }
        } else {
          current.saveSlots
        }
      val nextState =
        trimPagedCanvasEdgeEmptyPages(
          current.copy(
            undoHistory =
              current.undoHistory +
                FreeCanvasHistorySnapshot(undoBaseStrokes, current.textItems, current.imageItems),
            strokes = nextStrokes,
            pagedLayout = nextPagedLayout,
            saveSlots = updatedSlots,
            lastAutoAddedPageIndex = addedPageIdx ?: current.lastAutoAddedPageIndex,
            lastAutoAddedPageToken =
              if (addedPageIdx != null) current.lastAutoAddedPageToken + 1L
              else current.lastAutoAddedPageToken,
            redoHistory = emptyList(),
            activeStroke = null,
            eraserCursorCanvasPosition = null,
          ),
          animateTrimTransition = true,
        )
      if (nextState.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = nextState.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(nextState)
    }
    val recordedStroke = committedStroke
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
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
        renderScale = committedRenderScale,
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
      if (!current.shapeAutoCorrectionEnabled) return@update current
      if (preRefineStrokesSnapshot != null) return@update current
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
            snapScale = (1f / current.renderScale).coerceIn(0.25f, 2.5f),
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
      pendingInsertBeforeStrokeId = contextual.insertBeforeStrokeId
      val targetZ =
        contextual.insertBeforeStrokeId?.let { targetId ->
          baseStrokes.firstOrNull { it.id == targetId }?.zOrder
        }
      val extraStrokes =
        if (contextual.additionalShapes.isEmpty()) {
          emptyList()
        } else {
          var nextExtraZ = allocateNextZOrderLocked(updatedExisting, current.textItems)
          contextual.additionalShapes.map { add ->
            val z = nextExtraZ++
            DrawingStroke(
              id = nextStrokeId++,
              points = add.points,
              color = active.color,
              strokeWidthPx = active.strokeWidthPx,
              tool = active.tool,
              useSharpSegments = add.useSharpSegments,
              isFilled = add.isFilled,
              zOrder = z,
            )
          }.also {
            if (nextExtraZ > nextZOrder) nextZOrder = nextExtraZ
          }
        }
      val mergedExisting =
        if (extraStrokes.isEmpty()) {
          updatedExisting
        } else {
          val insertIdx =
            if (contextual.insertBeforeStrokeId != null) {
              updatedExisting.indexOfFirst { it.id == contextual.insertBeforeStrokeId }
            } else {
              -1
            }
          if (insertIdx >= 0) {
            updatedExisting.toMutableList().apply { addAll(insertIdx, extraStrokes) }.toList()
          } else {
            updatedExisting + extraStrokes
          }
        }
      refinedApplied = true
      val combinedAnchors =
        (refined.sparkleAnchors + contextual.additionalShapes.flatMap { it.sparkleAnchors }).distinct()
      val viewportSparkles =
        combinedAnchors.map { pt ->
          Offset(pt.x * current.renderScale + current.panOffset.x, pt.y * current.renderScale + current.panOffset.y)
        }
      val refinedZOrder =
        if (targetZ != null) targetZ
        else if (extraStrokes.isNotEmpty()) nextZOrder++
        else active.zOrder
      current.copy(
        strokes = mergedExisting,
        activeStroke =
          active.copy(
            points = refined.points,
            useSharpSegments = refined.useSharpSegments,
            isFilled = refined.isFilled,
            zOrder = refinedZOrder,
          ),
        shapeCorrectionSparkle =
          ShapeCorrectionSparkle(
            id = nextSparkleId++,
            points = viewportSparkles,
            accentColor = active.color.copy(alpha = 1f),
            timestampMs = System.currentTimeMillis(),
          ),
      )
    }
    return refinedApplied
  }

  fun cancelActiveStroke() {
    activeStrokeStartedFromEdge = false
    val snap = _state.value
    if (
      !isStrokeErasingGesture &&
        !isAreaErasingGesture &&
        preRefineStrokesSnapshot == null &&
        snap.activeStroke == null &&
        snap.eraserCursorCanvasPosition == null &&
        _liveEraserCursorCanvasPosition.value == null
    ) {
      return
    }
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
        eraserCursorCanvasPosition = null,
      )
    }
    if (rollbackStrokes != null) {
      mathStrokeBuffer.syncWithLiveStrokes(
        liveStrokes = _state.value.strokes,
        restoreMissing = true,
        renderScale = _state.value.renderScale,
      )
    }
  }

  fun undo() {
    clearEraseTracking()
    commitOrClearTextFocus()
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (current.undoHistory.isEmpty()) return@update current
      val previousSnap = current.undoHistory.last()
      val redoSnap = FreeCanvasHistorySnapshot(current.strokes, current.textItems, current.imageItems)
      val restored =
        current.copy(
          strokes = previousSnap.strokes,
          textItems = previousSnap.textItems,
          imageItems = previousSnap.imageItems,
          selectedTextId = null,
          selectedImageId = null,
          editingTextId = null,
          undoHistory = current.undoHistory.dropLast(1),
          redoHistory = current.redoHistory + redoSnap,
          activeStroke = null,
          eraserCursorCanvasPosition = null,
          shapeCorrectionSparkle = null,
        )
      val normalized =
        trimPagedCanvasEdgeEmptyPages(
          normalizePagedCanvasBoundsForHistoryRestore(restored),
          animateTrimTransition = true,
        )
      if (normalized.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = normalized.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(normalized)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    mathStrokeBuffer.syncWithLiveStrokes(
      liveStrokes = _state.value.strokes,
      restoreMissing = true,
      renderScale = _state.value.renderScale,
    )
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
  }

  fun redo() {
    clearEraseTracking()
    commitOrClearTextFocus()
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (current.redoHistory.isEmpty()) return@update current
      val restoredSnap = current.redoHistory.last()
      val undoSnap = FreeCanvasHistorySnapshot(current.strokes, current.textItems, current.imageItems)
      val restored =
        current.copy(
          strokes = restoredSnap.strokes,
          textItems = restoredSnap.textItems,
          imageItems = restoredSnap.imageItems,
          selectedTextId = null,
          selectedImageId = null,
          editingTextId = null,
          undoHistory = current.undoHistory + undoSnap,
          redoHistory = current.redoHistory.dropLast(1),
          activeStroke = null,
          eraserCursorCanvasPosition = null,
          shapeCorrectionSparkle = null,
        )
      val normalized =
        trimPagedCanvasEdgeEmptyPages(
          normalizePagedCanvasBoundsForHistoryRestore(restored),
          animateTrimTransition = true,
        )
      if (normalized.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = normalized.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(normalized)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    mathStrokeBuffer.syncWithLiveStrokes(
      liveStrokes = _state.value.strokes,
      restoreMissing = true,
      renderScale = _state.value.renderScale,
    )
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
  }

  fun clearCanvas() {
    clearEraseTracking()
    mathStrokeBuffer.clear()
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    draggingTextPointerView = null
    draggingImagePointerView = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val cleared =
        trimPagedCanvasEdgeEmptyPages(
          current.copy(
            strokes = emptyList(),
            textItems = emptyList(),
            imageItems = emptyList(),
            selectedTextId = null,
            selectedImageId = null,
            editingTextId = null,
            isDraggingText = false,
            isTextOverTrash = false,
            isDraggingImage = false,
            isImageOverTrash = false,
            deletingText = null,
            undoHistory = emptyList(),
            redoHistory = emptyList(),
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            shapeCorrectionSparkle = null,
            pagedLayout = current.pagedLayout?.copy(userAppendedPages = emptySet()),
          ),
          animateTrimTransition = true,
        )
      if (cleared.saveSlots !== current.saveSlots) {
        updatedSlotsSnapshot = cleared.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      withRecomputedUnsavedChanges(cleared)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun resetCanvasSession() {
    clearEraseTracking()
    mathStrokeBuffer.clear()
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    draggingTextPointerView = null
    _state.update {
      it.copy(
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = null,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        activePdfDocument = null,
        isPdfViewMode = false,
        pdfViewOpenedFromInAppSave = false,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        selectedTool = DrawingTool.BRUSH,
        brushThicknessPx = it.savedBrushThicknessPx,
        highlightThicknessPx = it.savedHighlightThicknessPx,
        panOffset = Offset.Zero,
        zoom = FREE_CANVAS_DEFAULT_ZOOM,
        viewportSize = IntSize.Zero,
        viewportCentered = false,
        pendingRestoreViewport = null,
        panZoomRevision = it.panZoomRevision + 1,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
        gestureFeedback = null,
        gestureHudMessage = null,
        gestureHudTimestamp = 0L,
      )
    }
  }

  private fun buildEmptyDefaultSlot(
    name: String = "Save 1",
    nowMs: Long = System.currentTimeMillis(),
    preserveBg: Boolean = false,
    lightBg: Color = FreeCanvasBackgroundPresets.defaultLightColor,
    darkBg: Color = FreeCanvasBackgroundPresets.defaultDarkColor,
    overrideBg: Color? = null,
    decoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.BIG_GRID,
    decorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
    canvasType: FreeCanvasType = FreeCanvasType.INFINITE,
    pagedLayout: FreeCanvasPagedLayout? = null,
  ): FreeCanvasSaveSlot {
    val resolvedLayout =
      if (canvasType == FreeCanvasType.PAGED) (pagedLayout ?: FreeCanvasPagedLayout()) else null
    val meta =
      buildCanvasSchemaMetadataJson(
        canvasType = canvasType,
        pagedLayout = resolvedLayout,
        migratedInfiniteOrigin = (canvasType == FreeCanvasType.INFINITE),
      )
    return FreeCanvasSaveSlot(
      id = nextSaveSlotId++,
      name = name,
      strokes = emptyList(),
      textItems = emptyList(),
      lightBackgroundColor = if (preserveBg) lightBg else FreeCanvasBackgroundPresets.defaultLightColor,
      darkBackgroundColor = if (preserveBg) darkBg else FreeCanvasBackgroundPresets.defaultDarkColor,
      activeBackgroundOverride = if (preserveBg) overrideBg else null,
      pageDecoration = if (preserveBg) decoration else FreeCanvasPageDecoration.BIG_GRID,
      pageDecorationType = if (preserveBg) decorationType else FreeCanvasPageDecorationType.SOLID,
      hasSavedBackground = preserveBg,
      hasSavedViewport = false,
      viewportPanX = 0f,
      viewportPanY = 0f,
      viewportZoom = 1f,
      updatedAtMs = nowMs,
      schemaMetadataJson = meta,
    )
  }

  private fun nextAvailableDefaultSlotName(slots: List<FreeCanvasSaveSlot>): String {
    val usedNames = slots.mapTo(HashSet(slots.size)) { it.name.trim().lowercase() }
    var candidateIdx = 1
    while (true) {
      val candidate = "Save $candidateIdx"
      if (candidate.lowercase() !in usedNames) return candidate
      candidateIdx++
    }
  }

  private fun isEmptyNonPdfSlot(slot: FreeCanvasSaveSlot): Boolean {
    if (slot.isPdfDocument) return false
    return slot.strokes.isEmpty() &&
      slot.imageItems.isEmpty() &&
      slot.textItems.none { it.text.isNotBlank() }
  }

  private fun isEmptyCanvasSaveToPruneOnUnload(
    slot: FreeCanvasSaveSlot,
    liveStrokes: List<DrawingStroke>,
    liveTextItems: List<FreeCanvasTextItem>,
    liveImageItems: List<FreeCanvasImageItem> = emptyList(),
  ): Boolean {
    if (slot.isPdfDocument) return false
    val savedEmpty = isEmptyNonPdfSlot(slot)
    val liveEmpty =
      liveStrokes.isEmpty() &&
        liveImageItems.isEmpty() &&
        liveTextItems.none { it.text.isNotBlank() }
    return savedEmpty && liveEmpty
  }

  fun pruneEmptyCanvasSavesOnClose() {
    pruneEmptyCanvasSavesInternal(
      resetExplicitFlag = true,
      flushNonEmptyAutoSaveFirst = false,
    )
  }

  fun pruneEmptyCanvasSavesOnAppStop() {
    pruneEmptyCanvasSavesInternal(
      resetExplicitFlag = false,
      flushNonEmptyAutoSaveFirst = true,
    )
  }

  private fun pruneEmptyCanvasSavesInternal(
    resetExplicitFlag: Boolean,
    flushNonEmptyAutoSaveFirst: Boolean,
  ) {
    if (flushNonEmptyAutoSaveFirst) {
      val pre = _state.value
      val liveHasContent =
        pre.strokes.isNotEmpty() || pre.textItems.any { it.text.isNotBlank() }
      if (
        pre.activeSaveSlotId != null &&
          pre.autoSaveEnabled &&
          (!pre.autoSaveManualSavesOnly || pre.isActiveSlotAutoSaveEligible) &&
          pre.hasUnsavedChanges &&
          liveHasContent
      ) {
        autoSaveActiveSlotIfNeeded()
      }
    }
    if (resetExplicitFlag) {
      userResetWorkspaceExplicitly = false
    }
    var diskSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val liveEmpty =
        current.strokes.isEmpty() && current.textItems.none { it.text.isNotBlank() }
      val remaining =
        current.saveSlots.filterNot { slot ->
          if (slot.isPdfDocument) {
            false
          } else if (slot.id == current.activeSaveSlotId) {
            liveEmpty && (isEmptyNonPdfSlot(slot) || current.autoSaveEnabled)
          } else {
            isEmptyNonPdfSlot(slot)
          }
        }
      val activeRemoved =
        current.activeSaveSlotId != null && remaining.none { it.id == current.activeSaveSlotId }
      val listChanged = remaining.size != current.saveSlots.size
      val diskCleaned = remaining.filterNot(::isEmptyNonPdfSlot)
      if (listChanged || diskCleaned.size != remaining.size) {
        diskSlotsSnapshot = diskCleaned
        currentDarkTheme = current.isDarkTheme
      }
      if (!listChanged && !activeRemoved) {
        return@update current
      }
      current.copy(
        saveSlots = remaining,
        activeSaveSlotId = if (activeRemoved) null else current.activeSaveSlotId,
        isActiveSlotAutoSaveEligible =
          if (activeRemoved) false else current.isActiveSlotAutoSaveEligible,
        hasUnsavedChanges = if (activeRemoved) false else current.hasUnsavedChanges,
      )
    }
    diskSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun ensureInitialSlotOnOpen() {
    if (appContext == null || userResetWorkspaceExplicitly) return
    expediteInitialLoad()
    if (!prefsLoaded) {
      openSlotRequestedBeforeLoad = true
      return
    }
    openSlotRequestedBeforeLoad = false
    val currentSnapshot = _state.value.saveSlots
    scope.launch { syncSaveIndexCacheIncrementally(currentSnapshot) }
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      if (
        current.activeSaveSlotId != null ||
          current.activePdfDocument != null ||
          current.strokes.isNotEmpty() ||
          current.textItems.any { it.text.isNotBlank() }
      ) {
        return@update current
      }
      val resolvedName = nextAvailableDefaultSlotName(current.saveSlots)
      val slot = buildEmptyDefaultSlot(name = resolvedName, nowMs = nowMs)
      val nextSlots = current.saveSlots + slot
      current.copy(
        saveSlots = nextSlots,
        activeSaveSlotId = slot.id,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
      )
    }
  }

  fun createNewEmptyCanvasSlot(): FreeCanvasSaveSlot = createNewInfiniteCanvasSlot()

  fun createNewInfiniteCanvasSlot(): FreeCanvasSaveSlot =
    createNewCanvasSlotInternal(canvasType = FreeCanvasType.INFINITE)

  fun createNewPagedCanvasSlot(): FreeCanvasSaveSlot =
    createNewCanvasSlotInternal(canvasType = FreeCanvasType.PAGED)

  private fun createNewCanvasSlotInternal(canvasType: FreeCanvasType): FreeCanvasSaveSlot {
    commitOrClearTextFocus()
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    draggingTextPointerView = null
    userResetWorkspaceExplicitly = false
    var createdSlot: FreeCanvasSaveSlot? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val targetList = current.saveSlots.toMutableList()
      val previousActiveId = current.activeSaveSlotId
      if (previousActiveId != null) {
        val activeSlot = targetList.firstOrNull { it.id == previousActiveId }
        if (activeSlot != null &&
          isEmptyCanvasSaveToPruneOnUnload(activeSlot, current.strokes, current.textItems, current.imageItems)
        ) {
          targetList.removeAll { it.id == previousActiveId }
        }
      }
      val resolvedName = nextAvailableDefaultSlotName(targetList)
      val preserveBg = current.preserveCanvasBackground
      val pagedLayout =
        if (canvasType == FreeCanvasType.PAGED) {
          FreeCanvasPagedLayout(
            preset = current.pagePreset,
            rotated = current.pageRotated,
            pageCount = 1,
          )
        } else {
          null
        }
      val newSlot =
        buildEmptyDefaultSlot(
          name = resolvedName,
          nowMs = nowMs,
          preserveBg = preserveBg,
          lightBg = current.lightBackgroundColor,
          darkBg = current.darkBackgroundColor,
          overrideBg = current.activeBackgroundOverride,
          decoration = current.pageDecoration,
          decorationType = current.pageDecorationType,
          canvasType = canvasType,
          pagedLayout = pagedLayout,
        )
      targetList.add(newSlot)
      createdSlot = newSlot
      updatedSlotsSnapshot = targetList.toList()
      currentDarkTheme = current.isDarkTheme
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val (initialPan, initialZoom) =
        if (pagedLayout != null && hasViewport) {
          val equivDoc = pagedLayout.toPdfDocumentEquivalent(current.seamlessPages)
          computePdfInitialPanAndZoom(equivDoc, current.viewportSize)
        } else if (pagedLayout != null) {
          Offset.Zero to 1f
        } else {
          computeFreeCanvasCenteredPan(
            viewportSize = current.viewportSize,
            zoom = FREE_CANVAS_DEFAULT_ZOOM,
            originCentered = true,
          ) to FREE_CANVAS_DEFAULT_ZOOM
        }
      current.copy(
        saveSlots = updatedSlotsSnapshot,
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = newSlot.id,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        canvasType = canvasType,
        pagedLayout = pagedLayout,
        lastAutoAddedPageIndex = null,
        lastTrimFadeLeading = false,
        lastTrimFadeTrailing = false,
        activePdfDocument = null,
        isPdfViewMode = false,
        pdfViewOpenedFromInAppSave = false,
        pdfViewDisplayName = null,
        pdfViewStoragePath = null,
        pdfViewBookmarks = emptyList(),
        temporaryBookmarks = emptyList(),
        temporarySaveName = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        selectedTool = DrawingTool.BRUSH,
        isTouchMode = current.isTouchMode,
        panOffset = initialPan,
        zoom = initialZoom,
        viewportCentered = hasViewport,
        pendingRestoreViewport = null,
        pendingAnimatedPanTarget = null,
        pendingAnimatedZoomTarget = null,
        pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
        panZoomRevision = current.panZoomRevision + 1,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
      )
    }
    persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    return createdSlot!!
  }

  fun resetToEmptyCanvas() {
    commitOrClearTextFocus()
    clearEraseTracking()
    mathStrokeBuffer.clear()
    _brushMathCandidate.value = null
    publishMathLiveStrokeIds()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    draggingTextPointerView = null
    userResetWorkspaceExplicitly = true
    var prunedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    val oldCacheViewPdfId =
      _state.value.activePdfDocument?.pdfFileId?.takeIf { FreeCanvasPdfStorage.isCacheViewPdfId(it) }
    _state.update { current ->
      val targetList = current.saveSlots.toMutableList()
      val previousActiveId = current.activeSaveSlotId
      var nextSlots = current.saveSlots
      if (previousActiveId != null) {
        val activeSlot = targetList.firstOrNull { it.id == previousActiveId }
        if (activeSlot != null &&
          isEmptyCanvasSaveToPruneOnUnload(activeSlot, current.strokes, current.textItems, current.imageItems)
        ) {
          targetList.removeAll { it.id == previousActiveId }
          nextSlots = targetList.toList()
          prunedSlotsSnapshot = nextSlots
          currentDarkTheme = current.isDarkTheme
        }
      }
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val centeredPan =
        computeFreeCanvasCenteredPan(
          viewportSize = current.viewportSize,
          zoom = FREE_CANVAS_DEFAULT_ZOOM,
          originCentered = true,
        )
      current.copy(
        saveSlots = nextSlots,
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = null,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        canvasType = FreeCanvasType.INFINITE,
        pagedLayout = null,
        lastAutoAddedPageIndex = null,
        lastTrimFadeLeading = false,
        lastTrimFadeTrailing = false,
        activePdfDocument = null,
        isPdfViewMode = false,
        pdfViewOpenedFromInAppSave = false,
        pdfViewDisplayName = null,
        pdfViewStoragePath = null,
        pdfViewBookmarks = emptyList(),
        temporaryBookmarks = emptyList(),
        temporarySaveName = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        selectedTool = DrawingTool.BRUSH,
        isTouchMode = current.isTouchMode,
        panOffset = centeredPan,
        zoom = FREE_CANVAS_DEFAULT_ZOOM,
        viewportCentered = hasViewport,
        pendingRestoreViewport = null,
        pendingAnimatedPanTarget = null,
        pendingAnimatedZoomTarget = null,
        pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
        panZoomRevision = current.panZoomRevision + 1,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
      )
    }
    oldCacheViewPdfId?.let { FreeCanvasPdfBitmapCache.clearForPdf(it) }
    appContext?.let { FreeCanvasPdfStorage.clearPdfViewCache(it) }
    prunedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun saveActiveSlotDirect(): FreeCanvasSaveSlot? {
    val snap = _state.value
    val activeId = snap.activeSaveSlotId ?: return null
    val idx = snap.saveSlots.indexOfFirst { it.id == activeId }
    if (idx < 0) return null
    return saveToSlot(idx, customName = null)
  }

  fun saveChangesAndResetToEmptyCanvas(): Boolean {
    val saved = saveActiveSlotDirect() != null
    resetToEmptyCanvas()
    return saved
  }

  fun saveAndCloseCurrentCanvas(): FreeCanvasSaveSlot? {
    commitOrClearTextFocus()
    val snap = _state.value
    return if (snap.activeSaveSlotId != null) {
      saveActiveSlotDirect() ?: saveToSlot(snap.saveSlots.size, customName = null)
    } else {
      saveToSlot(snap.saveSlots.size, customName = null)
    }
  }

  fun saveCurrentCanvasAndLoadSlot(targetSlotId: Long): FreeCanvasSaveSlot? {
    commitOrClearTextFocus()
    val snap = _state.value
    if (snap.activeSaveSlotId != null) {
      saveActiveSlotDirect() ?: saveToSlot(snap.saveSlots.size, customName = null)
    } else {
      saveToSlot(snap.saveSlots.size, customName = null)
    }
    val targetIndex = _state.value.saveSlots.indexOfFirst { it.id == targetSlotId }
    if (targetIndex < 0) return null
    return loadFromSlot(targetIndex)
  }

  fun openSavedPdfSlotInViewMode(targetSlotId: Long): FreeCanvasSaveSlot? {
    commitOrClearTextFocus()
    val slot = _state.value.saveSlots.firstOrNull { it.id == targetSlotId } ?: return null
    if (!slot.isPdfDocument) return null
    val pdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson) ?: return null
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    prePlacedSliderSnapshot = null
    draggingTextPointerView = null
    activeStrokeStartedFromEdge = false
    lastCommittedEdgeStrokeId = null
    userResetWorkspaceExplicitly = false
    val previousCachePdfId =
      _state.value.activePdfDocument?.pdfFileId?.takeIf { FreeCanvasPdfStorage.isCacheViewPdfId(it) }
    _state.update { current ->
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val (initialPan, initialZoom) =
        if (hasViewport) {
          computePdfInitialPanAndZoom(pdfDoc, current.viewportSize)
        } else {
          Offset.Zero to 1f
        }
      current.copy(
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = null,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        activePdfDocument = pdfDoc,
        isPdfViewMode = true,
        pdfViewOpenedFromInAppSave = true,
        pdfViewDisplayName = slot.name,
        pdfViewStoragePath = null,
        pdfViewBookmarks = slot.bookmarks,
        isTouchMode = false,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
        panOffset = initialPan,
        zoom = initialZoom,
        viewportCentered = hasViewport,
        pendingRestoreViewport = null,
        panZoomRevision = current.panZoomRevision + 1,
      )
    }
    if (previousCachePdfId != null && previousCachePdfId != pdfDoc.pdfFileId) {
      FreeCanvasPdfBitmapCache.clearForPdf(previousCachePdfId)
    }
    return slot
  }

  fun saveCurrentCanvasAndOpenPdfSlotInViewMode(targetSlotId: Long): FreeCanvasSaveSlot? {
    saveAndCloseCurrentCanvas()
    return openSavedPdfSlotInViewMode(targetSlotId)
  }

  fun discardUnsavedChangesForClose() {
    commitOrClearTextFocus()
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    prePlacedSliderSnapshot = null
    draggingTextPointerView = null
    activeStrokeStartedFromEdge = false
    lastCommittedEdgeStrokeId = null
    _state.update { current ->
      val activeSlot =
        current.activeSaveSlotId?.let { id -> current.saveSlots.firstOrNull { it.id == id } }
      if (activeSlot != null) {
        val (normalizedStrokes, normalizedTextItems, normalizedImageItems) =
          FreeCanvasDcfCodec.normalizeInterleavedZOrdersAll(
            activeSlot.strokes.map { s -> s.copy(points = s.points.toList()) },
            activeSlot.textItems.map { item ->
              if (item.id >= nextTextId) nextTextId = item.id + 1L
              item
            },
            activeSlot.imageItems.map { img ->
              if (img.id >= nextImageId) nextImageId = img.id + 1L
              img
            },
          )
        syncNextZOrderFromContent(normalizedStrokes, normalizedTextItems, normalizedImageItems)
        val applySlotBackground =
          current.activePdfDocument == null &&
            current.preserveCanvasBackground &&
            activeSlot.hasSavedBackground
        trimPagedCanvasEdgeEmptyPages(
          current.copy(
            strokes = normalizedStrokes,
            textItems = normalizedTextItems,
            imageItems = normalizedImageItems,
            selectedTextId = null,
            selectedImageId = null,
            editingTextId = null,
            isDraggingText = false,
            isTextOverTrash = false,
            isDraggingImage = false,
            isImageOverTrash = false,
            deletingText = null,
            hasUnsavedChanges = false,
            undoHistory = emptyList(),
            redoHistory = emptyList(),
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            shapeCorrectionSparkle = null,
            lightBackgroundColor =
              if (applySlotBackground) activeSlot.lightBackgroundColor else current.lightBackgroundColor,
            darkBackgroundColor =
              if (applySlotBackground) activeSlot.darkBackgroundColor else current.darkBackgroundColor,
            activeBackgroundOverride =
              if (applySlotBackground) activeSlot.activeBackgroundOverride else current.activeBackgroundOverride,
            pageDecoration =
              if (applySlotBackground) activeSlot.pageDecoration else current.pageDecoration,
            pageDecorationType =
              if (applySlotBackground) activeSlot.pageDecorationType else current.pageDecorationType,
          )
        )
      } else {
        current.copy(
          strokes = emptyList(),
          textItems = emptyList(),
          selectedTextId = null,
          editingTextId = null,
          isDraggingText = false,
          isTextOverTrash = false,
          deletingText = null,
          hasUnsavedChanges = false,
          undoHistory = emptyList(),
          redoHistory = emptyList(),
          activeStroke = null,
          eraserCursorCanvasPosition = null,
          shapeCorrectionSparkle = null,
        )
      }
    }
  }

  fun setExportLocation(treeUri: String?, displayPath: String?) {
    val cleanedUri = treeUri?.takeIf { it.isNotBlank() }
    val cleanedDisplay =
      if (cleanedUri == null) DEFAULT_EXPORT_LOCATION_DISPLAY
      else displayPath?.takeIf { it.isNotBlank() } ?: DEFAULT_EXPORT_LOCATION_DISPLAY
    _state.update {
      it.copy(
        exportTreeUri = cleanedUri,
        exportLocationDisplay = cleanedDisplay,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          if (cleanedUri == null) {
            prefs.remove(FreeCanvasPrefKeys.EXPORT_TREE_URI)
            prefs.remove(FreeCanvasPrefKeys.EXPORT_LOCATION_DISPLAY)
          } else {
            prefs[FreeCanvasPrefKeys.EXPORT_TREE_URI] = cleanedUri
            prefs[FreeCanvasPrefKeys.EXPORT_LOCATION_DISPLAY] = cleanedDisplay
          }
        }
      }
    }
  }

  fun setPreserveCanvasBackground(enabled: Boolean) {
    _state.update { it.copy(preserveCanvasBackground = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PRESERVE_CANVAS_BACKGROUND] = enabled
        }
      }
    }
  }

  fun setAutoSaveEnabled(enabled: Boolean) {
    _state.update { it.copy(autoSaveEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.AUTO_SAVE_ENABLED] = enabled
        }
      }
    }
  }

  fun setAutoSaveManualSavesOnly(enabled: Boolean) {
    _state.update { it.copy(autoSaveManualSavesOnly = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.AUTO_SAVE_MANUAL_SAVES_ONLY] = enabled
        }
      }
    }
  }

  fun setSaveViewpointLocationEnabled(enabled: Boolean) {
    _state.update { it.copy(saveViewpointLocationEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SAVE_VIEWPOINT_LOCATION] = enabled
        }
      }
    }
  }

  /**
   * Periodically saves changes to the currently loaded/saved slot WITHOUT disrupting any active
   * text editing session or closing the soft keyboard.
   */
  fun autoSaveActiveSlotIfNeeded(): Boolean {
    val snap = _state.value
    if (snap.isPdfViewMode) return false
    val activeSlotId = snap.activeSaveSlotId ?: return false
    if (!snap.autoSaveEnabled || !snap.hasUnsavedChanges) return false
    if (snap.autoSaveManualSavesOnly && !snap.isActiveSlotAutoSaveEligible) return false
    var didAutoSave = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val idx = current.saveSlots.indexOfFirst { it.id == activeSlotId }
      if (
        idx < 0 ||
          !current.autoSaveEnabled ||
          !current.hasUnsavedChanges ||
          (current.autoSaveManualSavesOnly && !current.isActiveSlotAutoSaveEligible)
      ) {
        return@update current
      }
      val existingSlot = current.saveSlots[idx]
      val snapshotStrokes = current.strokes.map { stroke -> stroke.copy(points = stroke.points.toList()) }
      val snapshotTextItems = current.textItems.filter { it.text.isNotBlank() }
      val isPdfSlot = current.activePdfDocument != null || existingSlot.isPdfDocument
      val preserveBg = !isPdfSlot && current.preserveCanvasBackground
      val slotLightBg =
        if (preserveBg) current.lightBackgroundColor else existingSlot.lightBackgroundColor
      val slotDarkBg =
        if (preserveBg) current.darkBackgroundColor else existingSlot.darkBackgroundColor
      val slotOverrideBg = if (preserveBg) current.activeBackgroundOverride else existingSlot.activeBackgroundOverride
      val slotDecoration =
        if (preserveBg) current.pageDecoration else existingSlot.pageDecoration
      val slotDecorationType =
        if (preserveBg) current.pageDecorationType else existingSlot.pageDecorationType
      val saveViewport = current.saveViewpointLocationEnabled
      val safeZoom = if (current.zoom.isFinite() && current.zoom > 0f) current.zoom else 1f
      val safePanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
      val safePanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
      val updatedSlot =
        existingSlot.copy(
          strokes = snapshotStrokes,
          textItems = snapshotTextItems,
          imageItems = current.imageItems.toList(),
          lightBackgroundColor = slotLightBg,
          darkBackgroundColor = slotDarkBg,
          activeBackgroundOverride = slotOverrideBg,
          pageDecoration = slotDecoration,
          pageDecorationType = slotDecorationType,
          hasSavedBackground = if (isPdfSlot) false else (existingSlot.hasSavedBackground || preserveBg),
          hasSavedViewport = saveViewport,
          viewportPanX = if (saveViewport) safePanX else 0f,
          viewportPanY = if (saveViewport) safePanY else 0f,
          viewportZoom = if (saveViewport) safeZoom else 1f,
          updatedAtMs = nowMs,
          schemaMetadataJson =
            current.activePdfDocument?.toSchemaMetadataJson()
              ?: buildCanvasSchemaMetadataJson(
                canvasType = current.canvasType,
                pagedLayout = current.effectivePagedLayout,
                existingJson = existingSlot.schemaMetadataJson,
              ),
        )
      val mutable = current.saveSlots.toMutableList()
      mutable[idx] = updatedSlot
      didAutoSave = true
      updatedSlotsSnapshot = mutable.toList()
      currentDarkTheme = current.isDarkTheme
      current.copy(
        saveSlots = updatedSlotsSnapshot,
        hasUnsavedChanges = false,
      )
    }
    if (didAutoSave) {
      persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    }
    return didAutoSave
  }

  /**
   * Silently persists only the active save slot's viewport pan/zoom when Save Viewpoint Location
   * is enabled, without modifying unsaved drawing state, updatedAtMs, or showing any toast.
   */
  fun persistActiveSlotViewportIfChanged(): Boolean {
    val snap = _state.value
    if (snap.isPdfViewMode || !snap.saveViewpointLocationEnabled) return false
    val activeSlotId = snap.activeSaveSlotId ?: return false
    val safeZoom = if (snap.zoom.isFinite() && snap.zoom > 0f) snap.zoom else 1f
    val safePanX = if (snap.panOffset.x.isFinite()) snap.panOffset.x else 0f
    val safePanY = if (snap.panOffset.y.isFinite()) snap.panOffset.y else 0f
    var didPersist = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    _state.update { current ->
      val idx = current.saveSlots.indexOfFirst { it.id == activeSlotId }
      if (idx < 0 || !current.saveViewpointLocationEnabled || current.isPdfViewMode) {
        return@update current
      }
      val existing = current.saveSlots[idx]
      val unchanged =
        existing.hasSavedViewport &&
          kotlin.math.abs(existing.viewportPanX - safePanX) < 0.5f &&
          kotlin.math.abs(existing.viewportPanY - safePanY) < 0.5f &&
          kotlin.math.abs(existing.viewportZoom - safeZoom) < 0.001f
      if (unchanged) return@update current
      val updatedSlot =
        existing.copy(
          hasSavedViewport = true,
          viewportPanX = safePanX,
          viewportPanY = safePanY,
          viewportZoom = safeZoom,
        )
      val mutable = current.saveSlots.toMutableList()
      mutable[idx] = updatedSlot
      didPersist = true
      updatedSlotsSnapshot = mutable.toList()
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = updatedSlotsSnapshot)
    }
    if (didPersist) {
      persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    }
    return didPersist
  }

  fun prepareSlotSnapshotForExport(slotIndex: Int): Pair<FreeCanvasSaveSlot, FreeCanvasUiState>? {
    commitOrClearTextFocus()
    val snapshot = _state.value
    val existingSlot = snapshot.saveSlots.getOrNull(slotIndex) ?: return null
    if (existingSlot.id != snapshot.activeSaveSlotId) {
      return existingSlot to snapshot
    }
    val snapshotStrokes = snapshot.strokes.map { stroke -> stroke.copy(points = stroke.points.toList()) }
    val snapshotTextItems = snapshot.textItems.filter { it.text.isNotBlank() }
    val isPdfSlot = snapshot.activePdfDocument != null || existingSlot.isPdfDocument
    val preserveBg = !isPdfSlot && snapshot.preserveCanvasBackground
    val liveZoom = if (snapshot.zoom.isFinite() && snapshot.zoom > 0f) snapshot.zoom else 1f
    val livePanX = if (snapshot.panOffset.x.isFinite()) snapshot.panOffset.x else 0f
    val livePanY = if (snapshot.panOffset.y.isFinite()) snapshot.panOffset.y else 0f
    val mergedSlot =
      existingSlot.copy(
        strokes = snapshotStrokes,
        textItems = snapshotTextItems,
        imageItems = snapshot.imageItems.toList(),
        lightBackgroundColor =
          if (preserveBg) snapshot.lightBackgroundColor else existingSlot.lightBackgroundColor,
        darkBackgroundColor =
          if (preserveBg) snapshot.darkBackgroundColor else existingSlot.darkBackgroundColor,
        activeBackgroundOverride =
          if (preserveBg) snapshot.activeBackgroundOverride else existingSlot.activeBackgroundOverride,
        pageDecoration =
          if (preserveBg) snapshot.pageDecoration else existingSlot.pageDecoration,
        pageDecorationType =
          if (preserveBg) snapshot.pageDecorationType else existingSlot.pageDecorationType,
        hasSavedBackground = if (isPdfSlot) false else (existingSlot.hasSavedBackground || preserveBg),
        hasSavedViewport = true,
        viewportPanX = livePanX,
        viewportPanY = livePanY,
        viewportZoom = liveZoom,
        schemaMetadataJson =
          snapshot.activePdfDocument?.toSchemaMetadataJson()
            ?: buildCanvasSchemaMetadataJson(
              canvasType = snapshot.canvasType,
              pagedLayout = snapshot.effectivePagedLayout,
              existingJson = existingSlot.schemaMetadataJson,
            ),
      )
    return mergedSlot to snapshot
  }

  fun saveToSlot(slotIndex: Int, customName: String? = null): FreeCanvasSaveSlot? {
    commitOrClearTextFocus()
    var savedResult: FreeCanvasSaveSlot? = null
    var replacedOrphanPdfId: String? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val snapshotStrokes = current.strokes.map { stroke -> stroke.copy(points = stroke.points.toList()) }
      val snapshotTextItems = current.textItems.filter { it.text.isNotBlank() }
      val targetList = current.saveSlots.toMutableList()
      val existingSlot = targetList.getOrNull(slotIndex)
      val resolvedName =
        customName?.trim()?.takeIf { it.isNotEmpty() }
          ?: existingSlot?.name
          ?: current.temporarySaveName?.trim()?.takeIf { it.isNotEmpty() }
          ?: "Save ${targetList.size + 1}"
      val isPdfSlot = current.activePdfDocument != null
      val preserveBg = !isPdfSlot && current.preserveCanvasBackground
      val slotLightBg =
        if (preserveBg) current.lightBackgroundColor else FreeCanvasBackgroundPresets.defaultLightColor
      val slotDarkBg =
        if (preserveBg) current.darkBackgroundColor else FreeCanvasBackgroundPresets.defaultDarkColor
      val slotOverrideBg = if (preserveBg) current.activeBackgroundOverride else null
      val slotDecoration =
        if (preserveBg) current.pageDecoration else FreeCanvasPageDecoration.BIG_GRID
      val slotDecorationType =
        if (preserveBg) current.pageDecorationType else FreeCanvasPageDecorationType.SOLID
      val nextSchemaMeta =
        current.activePdfDocument?.toSchemaMetadataJson()
          ?: buildCanvasSchemaMetadataJson(
            canvasType = current.canvasType,
            pagedLayout = current.effectivePagedLayout,
            existingJson = existingSlot?.schemaMetadataJson,
          )
      val saveViewport = current.saveViewpointLocationEnabled
      val safeZoom = if (current.zoom.isFinite() && current.zoom > 0f) current.zoom else 1f
      val safePanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
      val safePanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
      val updatedSlot =
        if (existingSlot != null) {
          val oldPdfId = existingSlot.pdfFileId
          if (oldPdfId != null && oldPdfId != current.activePdfDocument?.pdfFileId) {
            replacedOrphanPdfId = oldPdfId
          }
          existingSlot.copy(
            name = resolvedName,
            strokes = snapshotStrokes,
            textItems = snapshotTextItems,
            imageItems = current.imageItems.toList(),
            lightBackgroundColor = slotLightBg,
            darkBackgroundColor = slotDarkBg,
            activeBackgroundOverride = slotOverrideBg,
            pageDecoration = slotDecoration,
            pageDecorationType = slotDecorationType,
            hasSavedBackground = preserveBg,
            hasSavedViewport = saveViewport,
            viewportPanX = if (saveViewport) safePanX else 0f,
            viewportPanY = if (saveViewport) safePanY else 0f,
            viewportZoom = if (saveViewport) safeZoom else 1f,
            updatedAtMs = nowMs,
            schemaMetadataJson = nextSchemaMeta,
          )
        } else {
          FreeCanvasSaveSlot(
            id = nextSaveSlotId++,
            name = resolvedName,
            strokes = snapshotStrokes,
            textItems = snapshotTextItems,
            imageItems = current.imageItems.toList(),
            lightBackgroundColor = slotLightBg,
            darkBackgroundColor = slotDarkBg,
            activeBackgroundOverride = slotOverrideBg,
            pageDecoration = slotDecoration,
            pageDecorationType = slotDecorationType,
            hasSavedBackground = preserveBg,
            hasSavedViewport = saveViewport,
            viewportPanX = if (saveViewport) safePanX else 0f,
            viewportPanY = if (saveViewport) safePanY else 0f,
            viewportZoom = if (saveViewport) safeZoom else 1f,
            updatedAtMs = nowMs,
            schemaMetadataJson = nextSchemaMeta,
            bookmarks = current.temporaryBookmarks,
          )
        }
      if (slotIndex in targetList.indices) {
        targetList[slotIndex] = updatedSlot
      } else {
        targetList.add(updatedSlot)
      }
      savedResult = updatedSlot
      updatedSlotsSnapshot = targetList.toList()
      currentDarkTheme = current.isDarkTheme
      current.copy(
        saveSlots = updatedSlotsSnapshot,
        activeSaveSlotId = updatedSlot.id,
        isActiveSlotAutoSaveEligible = true,
        hasUnsavedChanges = false,
        temporaryBookmarks = emptyList(),
        temporarySaveName = null,
      )
    }
    replacedOrphanPdfId?.let { oldId ->
      if (updatedSlotsSnapshot.none { it.pdfFileId == oldId }) {
        appContext?.let { FreeCanvasPdfStorage.deletePdfFileIfExists(it, oldId) }
        FreeCanvasPdfBitmapCache.clearForPdf(oldId)
      }
    }
    persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    return savedResult
  }

  fun loadFromSlot(
    slotIndex: Int,
    forceRestoreViewport: Boolean = false,
  ): FreeCanvasSaveSlot? {
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    userResetWorkspaceExplicitly = false
    var loadedSlot: FreeCanvasSaveSlot? = null
    var persistedLightBg: Color? = null
    var persistedDarkBg: Color? = null
    var persistedOverrideBg: Color? = null
    var persistedOverrideWasApplied = false
    var persistedDecoration: FreeCanvasPageDecoration? = null
    var persistedDecorationType: FreeCanvasPageDecorationType? = null
    var prunedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val slot = current.saveSlots.getOrNull(slotIndex) ?: return@update current
      if (!prefsLoaded) {
        expediteInitialLoad()
        pendingOpenSlotIdBeforeLoad = slot.id
        loadedSlot = slot
        return@update current
      }
      loadedSlot = slot
      val mutableSlots = current.saveSlots.toMutableList()
      val previousActiveId = current.activeSaveSlotId
      var nextSaveSlots = current.saveSlots
      if (previousActiveId != null && previousActiveId != slot.id) {
        val activeSlot = mutableSlots.firstOrNull { it.id == previousActiveId }
        if (activeSlot != null &&
          isEmptyCanvasSaveToPruneOnUnload(activeSlot, current.strokes, current.textItems, current.imageItems)
        ) {
          mutableSlots.removeAll { it.id == previousActiveId }
          nextSaveSlots = mutableSlots.toList()
          prunedSlotsSnapshot = nextSaveSlots
          currentDarkTheme = current.isDarkTheme
        }
      }
      val (normalizedStrokes, normalizedTextItems, normalizedImageItems) =
        FreeCanvasDcfCodec.normalizeInterleavedZOrdersAll(
          slot.strokes.map { s -> s.copy(points = s.points.toList()) },
          slot.textItems.map { item ->
            if (item.id >= nextTextId) nextTextId = item.id + 1L
            item
          },
          slot.imageItems.map { img ->
            if (img.id >= nextImageId) nextImageId = img.id + 1L
            img
          },
        )
      syncNextZOrderFromContent(normalizedStrokes, normalizedTextItems, normalizedImageItems)
      val loadedStrokes = normalizedStrokes
      val loadedTextItems = normalizedTextItems
      val loadedImageItems = normalizedImageItems
      val loadedPdfDoc = FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
      val loadedPagedLayout =
        if (loadedPdfDoc == null) FreeCanvasPagedLayout.parseFromSchemaMetadataJson(slot.schemaMetadataJson)
        else null
      val loadedCanvasType =
        if (loadedPagedLayout != null) FreeCanvasType.PAGED else FreeCanvasType.INFINITE
      val applySlotBackground =
        current.preserveCanvasBackground && slot.hasSavedBackground
      val nextLightBg = if (applySlotBackground) slot.lightBackgroundColor else current.lightBackgroundColor
      val nextDarkBg = if (applySlotBackground) slot.darkBackgroundColor else current.darkBackgroundColor
      val nextOverrideBg =
        if (applySlotBackground) slot.activeBackgroundOverride else current.activeBackgroundOverride
      val nextDecoration = if (applySlotBackground) slot.pageDecoration else current.pageDecoration
      val nextDecorationType =
        if (applySlotBackground) slot.pageDecorationType else current.pageDecorationType
      if (applySlotBackground) {
        persistedLightBg = nextLightBg
        persistedDarkBg = nextDarkBg
        persistedOverrideBg = nextOverrideBg
        persistedOverrideWasApplied = true
        persistedDecoration = nextDecoration
        persistedDecorationType = nextDecorationType
      }
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val shouldRestoreViewport =
        slot.hasSavedViewport && (forceRestoreViewport || current.saveViewpointLocationEnabled)
      var nextPendingViewport: PendingFreeCanvasViewportRestore? = null
      val isPagedOrPdf = loadedPdfDoc != null || loadedPagedLayout != null
      val isInfinite = !isPagedOrPdf
      val (initialPan, initialZoom) =
        if (shouldRestoreViewport) {
          if (hasViewport) {
            val targetWorldW =
              loadedPdfDoc?.totalWidth ?: loadedPagedLayout?.pageWidth ?: FREE_CANVAS_WORLD_WIDTH
            val targetWorldH =
              loadedPdfDoc?.totalHeight
                ?: loadedPagedLayout?.visualTotalHeight(current.seamlessPages)
                ?: FREE_CANVAS_WORLD_HEIGHT
            val fitZoom =
              if (isPagedOrPdf) {
                ((current.viewportSize.width.toFloat() * 0.94f) / targetWorldW.coerceAtLeast(1f))
                  .coerceAtLeast(0.03f)
              } else 1f
            val targetMinZ =
              if (isPagedOrPdf) minOf(FREE_CANVAS_MIN_ZOOM, fitZoom * 0.5f).coerceAtLeast(0.02f)
              else FREE_CANVAS_MIN_ZOOM
            val targetMaxZ =
              if (isPagedOrPdf) maxOf(FREE_CANVAS_MAX_ZOOM, fitZoom * 20f)
              else FREE_CANVAS_MAX_ZOOM
            val restoredZoom = slot.viewportZoom.coerceIn(targetMinZ, targetMaxZ)
            val restoredPan =
              clampFreeCanvasPan(
                pan = Offset(slot.viewportPanX, slot.viewportPanY),
                zoom = restoredZoom,
                viewportSize = current.viewportSize,
                canvasWidth = targetWorldW,
                canvasHeight = targetWorldH,
                minZoom = targetMinZ,
                maxZoom = targetMaxZ,
                isPdf = isPagedOrPdf,
                isInfinite = isInfinite,
                baseScale = if (isPagedOrPdf) 1f else FREE_CANVAS_BASE_WORLD_SCALE,
              )
            restoredPan to restoredZoom
          } else {
            nextPendingViewport =
              PendingFreeCanvasViewportRestore(
                panX = slot.viewportPanX,
                panY = slot.viewportPanY,
                zoom = slot.viewportZoom,
              )
            Offset(slot.viewportPanX, slot.viewportPanY) to slot.viewportZoom.coerceIn(0.02f, 200f)
          }
        } else if (loadedPdfDoc != null) {
          if (hasViewport) {
            computePdfInitialPanAndZoom(loadedPdfDoc, current.viewportSize)
          } else {
            Offset.Zero to 1f
          }
        } else if (loadedPagedLayout != null) {
          if (hasViewport) {
            val equivDoc = loadedPagedLayout.toPdfDocumentEquivalent(current.seamlessPages)
            computePdfInitialPanAndZoom(equivDoc, current.viewportSize)
          } else {
            Offset.Zero to 1f
          }
        } else {
          val centeredPan =
            computeFreeCanvasCenteredPan(
              viewportSize = current.viewportSize,
              zoom = FREE_CANVAS_DEFAULT_ZOOM,
              originCentered = true,
            )
          centeredPan to FREE_CANVAS_DEFAULT_ZOOM
        }
      val loadedState =
        current.copy(
          saveSlots = nextSaveSlots,
          strokes = loadedStrokes,
          textItems = loadedTextItems,
          imageItems = loadedImageItems,
          selectedTextId = null,
          selectedImageId = null,
          editingTextId = null,
          isDraggingText = false,
          isTextOverTrash = false,
          isDraggingImage = false,
          isImageOverTrash = false,
          deletingText = null,
          activeSaveSlotId = slot.id,
          isActiveSlotAutoSaveEligible = true,
          hasUnsavedChanges = false,
          canvasType = loadedCanvasType,
          pagedLayout = loadedPagedLayout,
          lastAutoAddedPageIndex = null,
          lastTrimFadeLeading = false,
          lastTrimFadeTrailing = false,
          activePdfDocument = loadedPdfDoc,
          isPdfViewMode = false,
          pdfViewOpenedFromInAppSave = false,
          pdfViewDisplayName = null,
          pdfViewStoragePath = null,
          pdfViewBookmarks = emptyList(),
          temporaryBookmarks = emptyList(),
          temporarySaveName = null,
          isTouchMode = current.isTouchMode,
          undoHistory = emptyList(),
          redoHistory = emptyList(),
          activeStroke = null,
          eraserCursorCanvasPosition = null,
          shapeCorrectionSparkle = null,
          lightBackgroundColor = nextLightBg,
          darkBackgroundColor = nextDarkBg,
          activeBackgroundOverride = nextOverrideBg,
          pageDecoration = nextDecoration,
          pageDecorationType = nextDecorationType,
          panOffset = initialPan,
          zoom = initialZoom,
          viewportCentered = hasViewport,
          pendingRestoreViewport = nextPendingViewport,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
          panZoomRevision = current.panZoomRevision + 1,
        )
      val trimmedLoaded =
        trimPagedCanvasEdgeEmptyPages(
          state = loadedState,
          preservePanAnchoring = hasViewport && nextPendingViewport == null,
        )
      if (trimmedLoaded.saveSlots !== nextSaveSlots) {
        prunedSlotsSnapshot = trimmedLoaded.saveSlots
        currentDarkTheme = current.isDarkTheme
      }
      trimmedLoaded
    }
    prunedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    if (persistedOverrideWasApplied) {
      appContext?.let { ctx ->
        scope.launch {
          ctx.freeCanvasDataStore.edit { prefs ->
            persistedLightBg?.let { prefs[FreeCanvasPrefKeys.LIGHT_BG_COLOR] = it.toArgb() }
            persistedDarkBg?.let { prefs[FreeCanvasPrefKeys.DARK_BG_COLOR] = it.toArgb() }
            val overrideBg = persistedOverrideBg
            if (overrideBg != null) {
              prefs[FreeCanvasPrefKeys.BG_OVERRIDE_COLOR] = overrideBg.toArgb()
            } else {
              prefs.remove(FreeCanvasPrefKeys.BG_OVERRIDE_COLOR)
            }
            persistedDecoration?.let { prefs[FreeCanvasPrefKeys.PAGE_DECORATION] = it.name }
            persistedDecorationType?.let {
              prefs[FreeCanvasPrefKeys.PAGE_DECORATION_TYPE] = it.name
            }
          }
        }
      }
    }
    return loadedSlot
  }

  fun deleteSaveSlot(slotIndex: Int): FreeCanvasSaveSlot? {
    var removedSlot: FreeCanvasSaveSlot? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    var exitedPdfMode = false
    _state.update { current ->
      if (slotIndex !in current.saveSlots.indices) return@update current
      val mutable = current.saveSlots.toMutableList()
      val targetSlot = mutable.removeAt(slotIndex)
      removedSlot = targetSlot
      val nextSlots = mutable.toList()
      if (nextSlots.isEmpty()) {
        userResetWorkspaceExplicitly = true
      }
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      val deletedWasActive = targetSlot.id == current.activeSaveSlotId
      val activePdfId = current.activePdfDocument?.pdfFileId
      val activePdfDeleted =
        activePdfId != null &&
          activePdfId == targetSlot.pdfFileId &&
          nextSlots.none { it.pdfFileId == activePdfId }
      val exitingPdfMode = current.activePdfDocument != null && (deletedWasActive || activePdfDeleted)
      if (exitingPdfMode) {
        exitedPdfMode = true
        val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
        val centeredPan =
          computeFreeCanvasCenteredPan(
            viewportSize = current.viewportSize,
            zoom = FREE_CANVAS_DEFAULT_ZOOM,
            originCentered = true,
          )
        current.copy(
          saveSlots = nextSlots,
          activeSaveSlotId = null,
          isActiveSlotAutoSaveEligible = false,
          hasUnsavedChanges = false,
          canvasType = FreeCanvasType.INFINITE,
          pagedLayout = null,
          lastAutoAddedPageIndex = null,
          lastTrimFadeLeading = false,
          lastTrimFadeTrailing = false,
          activePdfDocument = null,
          temporaryBookmarks = emptyList(),
          temporarySaveName = null,
          strokes = emptyList(),
          textItems = emptyList(),
          selectedTextId = null,
          editingTextId = null,
          isDraggingText = false,
          isTextOverTrash = false,
          deletingText = null,
          undoHistory = emptyList(),
          redoHistory = emptyList(),
          activeStroke = null,
          eraserCursorCanvasPosition = null,
          shapeCorrectionSparkle = null,
          panOffset = centeredPan,
          zoom = FREE_CANVAS_DEFAULT_ZOOM,
          viewportCentered = hasViewport,
          pendingRestoreViewport = null,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else {
        current.copy(
          saveSlots = nextSlots,
          activeSaveSlotId = if (deletedWasActive) null else current.activeSaveSlotId,
          isActiveSlotAutoSaveEligible =
            if (deletedWasActive) false else current.isActiveSlotAutoSaveEligible,
          hasUnsavedChanges = if (deletedWasActive) false else current.hasUnsavedChanges,
        )
      }
    }
    if (exitedPdfMode) {
      clearEraseTracking()
      preEditTextSnapshot = null
      preTransformTextSnapshot = null
      draggingTextPointerView = null
    }
    val remaining = updatedSlotsSnapshot
    if (remaining != null) {
      removedSlot?.pdfFileId?.let { removedPdfId ->
        if (remaining.none { it.pdfFileId == removedPdfId }) {
          appContext?.let { FreeCanvasPdfStorage.deletePdfFileIfExists(it, removedPdfId) }
          FreeCanvasPdfBitmapCache.clearForPdf(removedPdfId)
        }
      }
      persistSaveSlots(remaining, currentDarkTheme)
    }
    return removedSlot
  }

  fun renameSaveSlot(slotIndex: Int, newName: String) {
    val trimmed = newName.trim()
    val finalName = trimmed.ifEmpty { "Save ${slotIndex + 1}" }
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (slotIndex !in current.saveSlots.indices) return@update current
      val mutable = current.saveSlots.toMutableList()
      mutable[slotIndex] = mutable[slotIndex].copy(name = finalName)
      val nextSlots = mutable.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun renameSaveSlotById(slotId: Long, newName: String) {
    val idx = _state.value.saveSlots.indexOfFirst { it.id == slotId }
    if (idx >= 0) {
      renameSaveSlot(idx, newName)
    }
  }

  fun renameTemporarySave(newName: String) {
    val clean = newName.trim().ifEmpty { null }
    _state.update { current ->
      if (current.activeSaveSlotId != null) return@update current
      current.copy(temporarySaveName = clean)
    }
  }

  fun currentInfiniteViewportCenterCoord(state: FreeCanvasUiState = _state.value): Pair<Int, Int> {
    if (state.viewportSize.width <= 0 || state.viewportSize.height <= 0) return 0 to 0
    val scale = state.renderScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    val worldX = (state.viewportSize.width * 0.5f - state.panOffset.x) / scale
    val worldY = (state.viewportSize.height * 0.5f - state.panOffset.y) / scale
    val x = if (worldX.isFinite()) Math.round(worldX) else 0
    val y = if (worldY.isFinite()) Math.round(worldY) else 0
    return x to y
  }

  fun jumpToCoordinate(coordX: Int, coordY: Int, animate: Boolean = true): Boolean {
    var jumped = false
    _state.update { current ->
      if (!current.isInfiniteCanvas) return@update current
      if (current.viewportSize.width <= 0 || current.viewportSize.height <= 0) return@update current
      val scale = current.renderScale.takeIf { it.isFinite() && it > 0f } ?: 1f
      val targetPan =
        Offset(
          x = current.viewportSize.width * 0.5f - coordX * scale,
          y = current.viewportSize.height * 0.5f - coordY * scale,
        )
      jumped = true
      if (animate && (current.panOffset - targetPan).getDistance() >= 0.25f) {
        current.copy(
          pendingAnimatedPanTarget = targetPan,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
        )
      } else {
        current.copy(
          panOffset = targetPan,
          pendingAnimatedPanTarget = null,
          pendingAnimatedZoomTarget = null,
          pendingAnimatedPanToken = current.pendingAnimatedPanToken + 1L,
          viewportCentered = true,
          panZoomRevision = current.panZoomRevision + 1L,
        )
      }
    }
    return jumped
  }

  fun toggleBookmarkForInfiniteCoord(coordX: Int, coordY: Int): Boolean {
    var added = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val coordTag = "($coordX,$coordY)"
      val activeId = current.activeSaveSlotId
      if (activeId == null) {
        val existingIdx =
          current.temporaryBookmarks.indexOfFirst {
            it.isCoordinate && it.coordX == coordX && it.coordY == coordY
          }
        val nextBookmarks =
          if (existingIdx >= 0) {
            added = false
            current.temporaryBookmarks.filterNot {
              it.isCoordinate && it.coordX == coordX && it.coordY == coordY
            }
          } else {
            added = true
            current.temporaryBookmarks +
              FreeCanvasBookmark(
                id = nextBookmarkId++,
                pageNumber = 1,
                name = coordTag,
                isCoordinate = true,
                coordX = coordX,
                coordY = coordY,
              )
          }
        return@update current.copy(temporaryBookmarks = nextBookmarks)
      }
      val slotIdx = current.saveSlots.indexOfFirst { it.id == activeId }
      if (slotIdx < 0) return@update current
      val slot = current.saveSlots[slotIdx]
      val existingIdx =
        slot.bookmarks.indexOfFirst {
          it.isCoordinate && it.coordX == coordX && it.coordY == coordY
        }
      val nextBookmarks =
        if (existingIdx >= 0) {
          added = false
          slot.bookmarks.filterNot {
            it.isCoordinate && it.coordX == coordX && it.coordY == coordY
          }
        } else {
          added = true
          slot.bookmarks +
            FreeCanvasBookmark(
              id = nextBookmarkId++,
              pageNumber = 1,
              name = coordTag,
              isCoordinate = true,
              coordX = coordX,
              coordY = coordY,
            )
        }
      val mutableSlots = current.saveSlots.toMutableList()
      mutableSlots[slotIdx] = slot.copy(bookmarks = nextBookmarks)
      val nextSlots = mutableSlots.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return added
  }

  fun jumpToPage(pageNumber: Int, topBarBottomPx: Int = 0): Boolean {
    var jumped = false
    _state.update { current ->
      val docForPages =
        current.activePdfDocument
          ?: current.effectivePagedLayout?.toPdfDocumentEquivalent(current.seamlessPages)
      val totalPages = (docForPages?.pageCount ?: 1).coerceAtLeast(1)
      if (pageNumber !in 1..totalPages) return@update current
      jumped = true
      if (docForPages == null) {
        if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          val centeredPan =
            computeFreeCanvasCenteredPan(
              viewportSize = current.viewportSize,
              zoom = current.zoom,
              originCentered = true,
            )
          return@update current.copy(
            panOffset = centeredPan,
            panZoomRevision = current.panZoomRevision + 1,
          )
        }
        return@update current
      }
      val pageIdx = pageNumber - 1
      val targetPage =
        docForPages.pages.getOrNull(pageIdx)
          ?: docForPages.pages.firstOrNull { it.pageIndex == pageIdx }
          ?: return@update current
      val safeZoom =
        if (current.zoom.isFinite()) current.zoom.coerceIn(current.minZoom, current.maxZoom)
        else current.minZoom
      val topMargin = topBarBottomPx.coerceAtLeast(0).toFloat() + 10f
      val rawTargetPanY = -(targetPage.top * safeZoom) + topMargin
      val clampedPan =
        clampFreeCanvasPan(
          pan = Offset(current.panOffset.x, rawTargetPanY),
          zoom = safeZoom,
          viewportSize = current.viewportSize,
          canvasWidth = current.worldWidth,
          canvasHeight = current.worldHeight,
          minZoom = current.minZoom,
          maxZoom = current.maxZoom,
          isPdf = true,
          isInfinite = false,
          baseScale = 1f,
          minTopMarginPx = topMargin,
        )
      current.copy(
        panOffset = clampedPan,
        viewportCentered = true,
        panZoomRevision = current.panZoomRevision + 1,
      )
    }
    return jumped
  }

  fun toggleBookmarkForActivePage(pageNumber: Int): Boolean {
    var added = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      val totalPages =
        (current.activePdfDocument?.pageCount ?: current.effectivePagedLayout?.safePageCount ?: 1)
          .coerceAtLeast(1)
      val safePage = pageNumber.coerceIn(1, totalPages)
      if (current.isPdfViewMode) {
        val existingIdx = current.pdfViewBookmarks.indexOfFirst { it.pageNumber == safePage }
        val nextBookmarks =
          if (existingIdx >= 0) {
            added = false
            current.pdfViewBookmarks.filterNot { it.pageNumber == safePage }
          } else {
            added = true
            (current.pdfViewBookmarks +
              FreeCanvasBookmark(
                id = nextBookmarkId++,
                pageNumber = safePage,
                name = "Page $safePage",
              ))
              .sortedBy { it.pageNumber }
          }
        return@update current.copy(pdfViewBookmarks = nextBookmarks)
      }
      val activeId = current.activeSaveSlotId
      if (activeId == null) {
        val existingIdx =
          current.temporaryBookmarks.indexOfFirst { !it.isCoordinate && it.pageNumber == safePage }
        val nextBookmarks =
          if (existingIdx >= 0) {
            added = false
            current.temporaryBookmarks.filterNot { !it.isCoordinate && it.pageNumber == safePage }
          } else {
            added = true
            (current.temporaryBookmarks +
              FreeCanvasBookmark(
                id = nextBookmarkId++,
                pageNumber = safePage,
                name = "Page $safePage",
              ))
              .sortedBy { it.pageNumber }
          }
        return@update current.copy(temporaryBookmarks = nextBookmarks)
      }
      val slotIdx = current.saveSlots.indexOfFirst { it.id == activeId }
      if (slotIdx < 0) return@update current
      val slot = current.saveSlots[slotIdx]
      val existingIdx = slot.bookmarks.indexOfFirst { !it.isCoordinate && it.pageNumber == safePage }
      val nextBookmarks =
        if (existingIdx >= 0) {
          added = false
          slot.bookmarks.filterNot { !it.isCoordinate && it.pageNumber == safePage }
        } else {
          added = true
          (slot.bookmarks +
            FreeCanvasBookmark(
              id = nextBookmarkId++,
              pageNumber = safePage,
              name = "Page $safePage",
            ))
            .sortedBy { it.pageNumber }
        }
      val mutableSlots = current.saveSlots.toMutableList()
      mutableSlots[slotIdx] = slot.copy(bookmarks = nextBookmarks)
      val nextSlots = mutableSlots.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return added
  }

  fun renameBookmark(bookmarkId: Long, newName: String) {
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (current.isPdfViewMode) {
        val updated =
          current.pdfViewBookmarks.map { bm ->
            if (bm.id == bookmarkId) {
              val fallback = if (bm.isCoordinate) bm.formatCoordTag() else "Page ${bm.pageNumber}"
              bm.copy(name = newName.trim().ifEmpty { fallback })
            } else {
              bm
            }
          }
        return@update current.copy(pdfViewBookmarks = updated)
      }
      val activeId = current.activeSaveSlotId
      if (activeId == null) {
        val updated =
          current.temporaryBookmarks.map { bm ->
            if (bm.id == bookmarkId) {
              val fallback = if (bm.isCoordinate) bm.formatCoordTag() else "Page ${bm.pageNumber}"
              bm.copy(name = newName.trim().ifEmpty { fallback })
            } else {
              bm
            }
          }
        return@update current.copy(temporaryBookmarks = updated)
      }
      val slotIdx = current.saveSlots.indexOfFirst { it.id == activeId }
      if (slotIdx < 0) return@update current
      val slot = current.saveSlots[slotIdx]
      val updatedBookmarks =
        slot.bookmarks.map { bm ->
          if (bm.id == bookmarkId) {
            val fallback = if (bm.isCoordinate) bm.formatCoordTag() else "Page ${bm.pageNumber}"
            bm.copy(name = newName.trim().ifEmpty { fallback })
          } else {
            bm
          }
        }
      val mutableSlots = current.saveSlots.toMutableList()
      mutableSlots[slotIdx] = slot.copy(bookmarks = updatedBookmarks)
      val nextSlots = mutableSlots.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
  }

  fun deleteBookmark(bookmarkId: Long): Boolean {
    var removed = false
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot>? = null
    var currentDarkTheme = false
    _state.update { current ->
      if (current.isPdfViewMode) {
        val next = current.pdfViewBookmarks.filterNot { it.id == bookmarkId }
        if (next.size == current.pdfViewBookmarks.size) return@update current
        removed = true
        return@update current.copy(pdfViewBookmarks = next)
      }
      val activeId = current.activeSaveSlotId
      if (activeId == null) {
        val next = current.temporaryBookmarks.filterNot { it.id == bookmarkId }
        if (next.size == current.temporaryBookmarks.size) return@update current
        removed = true
        return@update current.copy(temporaryBookmarks = next)
      }
      val slotIdx = current.saveSlots.indexOfFirst { it.id == activeId }
      if (slotIdx < 0) return@update current
      val slot = current.saveSlots[slotIdx]
      val nextBookmarks = slot.bookmarks.filterNot { it.id == bookmarkId }
      if (nextBookmarks.size == slot.bookmarks.size) return@update current
      removed = true
      val mutableSlots = current.saveSlots.toMutableList()
      mutableSlots[slotIdx] = slot.copy(bookmarks = nextBookmarks)
      val nextSlots = mutableSlots.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return removed
  }

  suspend fun openStagedPdfInViewMode(
    context: Context,
    stagedPdfFile: File,
    displayName: String,
    storagePath: String?,
  ): Boolean {
    val preparedDoc =
      withContext(Dispatchers.IO) {
        if (!stagedPdfFile.isFile || stagedPdfFile.length() < 8L) return@withContext null
        val cachePdfId = FreeCanvasPdfStorage.allocateCacheViewPdfId()
        val copiedFile = FreeCanvasPdfStorage.pdfFileForId(context, cachePdfId)
        FreeCanvasPdfStorage.closeRendererForFile(copiedFile)
        copiedFile.parentFile?.mkdirs()
        val copiedOk =
          runCatching {
            stagedPdfFile.inputStream().use { input ->
              copiedFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
                output.flush()
              }
            }
            copiedFile.isFile && copiedFile.length() >= 8L
          }.getOrDefault(false)
        if (!copiedOk) {
          runCatching { copiedFile.delete() }
          return@withContext null
        }
        val pageSizes = FreeCanvasPdfStorage.parsePdfPageSizes(copiedFile)
        if (pageSizes.isNullOrEmpty()) {
          runCatching { copiedFile.delete() }
          return@withContext null
        }
        FreeCanvasPdfDocument.buildFromPageSizes(
          pdfFileId = cachePdfId,
          pageSizes = pageSizes,
          sourceFileName = "$displayName.pdf",
        )
      } ?: return false

    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    prePlacedSliderSnapshot = null
    draggingTextPointerView = null
    userResetWorkspaceExplicitly = false
    val previousCachePdfId =
      _state.value.activePdfDocument?.pdfFileId?.takeIf { FreeCanvasPdfStorage.isCacheViewPdfId(it) }
    _state.update { current ->
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val (initialPan, initialZoom) =
        if (hasViewport) {
          computePdfInitialPanAndZoom(preparedDoc, current.viewportSize)
        } else {
          Offset.Zero to 1f
        }
      current.copy(
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = null,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        activePdfDocument = preparedDoc,
        isPdfViewMode = true,
        pdfViewOpenedFromInAppSave = false,
        pdfViewDisplayName = displayName,
        pdfViewStoragePath = storagePath,
        pdfViewBookmarks = emptyList(),
        isTouchMode = false,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
        panOffset = initialPan,
        zoom = initialZoom,
        viewportCentered = hasViewport,
        pendingRestoreViewport = null,
        panZoomRevision = current.panZoomRevision + 1,
      )
    }
    if (previousCachePdfId != null && previousCachePdfId != preparedDoc.pdfFileId) {
      FreeCanvasPdfBitmapCache.clearForPdf(previousCachePdfId)
    }
    return true
  }

  suspend fun importPdfFilesFromStagedFiles(
    context: Context,
    stagedItems: List<Pair<File, String>>,
  ): List<FreeCanvasSaveSlot> {
    if (stagedItems.isEmpty()) return emptyList()
    val payloads =
      withContext(Dispatchers.IO) {
        stagedItems.mapNotNull { (stagedFile, rawName) ->
          if (!stagedFile.isFile || stagedFile.length() < 8L) return@mapNotNull null
          val pdfFileId = FreeCanvasPdfStorage.allocatePdfFileId()
          val destFile = FreeCanvasPdfStorage.pdfFileForId(context, pdfFileId)
          FreeCanvasPdfStorage.closeRendererForFile(destFile)
          destFile.parentFile?.mkdirs()
          val copied =
            runCatching {
              stagedFile.inputStream().use { input ->
                destFile.outputStream().use { output ->
                  input.copyTo(output, bufferSize = 64 * 1024)
                  output.flush()
                }
              }
              destFile.isFile && destFile.length() >= 8L
            }.getOrDefault(false)
          if (!copied) {
            runCatching { destFile.delete() }
            return@mapNotNull null
          }
          val pageSizes = FreeCanvasPdfStorage.parsePdfPageSizes(destFile)
          if (pageSizes.isNullOrEmpty()) {
            runCatching { destFile.delete() }
            return@mapNotNull null
          }
          val baseName = rawName.ifBlank { "PDF Document" }
          val pdfDoc =
            FreeCanvasPdfDocument.buildFromPageSizes(
              pdfFileId = pdfFileId,
              pageSizes = pageSizes,
              sourceFileName = "$baseName.pdf",
            )
          FreeCanvasDcfSlotPayload(
            name = baseName,
            strokes = emptyList(),
            textItems = emptyList(),
            lightBackgroundColor = FreeCanvasBackgroundPresets.defaultLightColor,
            darkBackgroundColor = FreeCanvasBackgroundPresets.defaultDarkColor,
            activeBackgroundOverride = null,
            pageDecoration = FreeCanvasPageDecoration.BLANK,
            pageDecorationType = FreeCanvasPageDecorationType.SOLID,
            hasSavedBackground = false,
            updatedAtMs = System.currentTimeMillis(),
            schemaMetadataJson = pdfDoc.toSchemaMetadataJson(),
          )
        }
      }
    if (payloads.isEmpty()) return emptyList()
    return importSaveSlots(payloads, openFirst = true)
  }

  fun importCurrentPdfViewToEditableSlot(context: Context? = null): FreeCanvasSaveSlot? {
    val ctx = (context ?: appContext)?.applicationContext ?: return null
    val snapshot = _state.value
    if (!snapshot.isPdfViewMode) return null
    val viewPdfDoc = snapshot.activePdfDocument ?: return null
    val persistentPdfId = FreeCanvasPdfStorage.allocatePdfFileId()
    val promotedFile =
      FreeCanvasPdfStorage.promoteCachePdfToPersistentFile(
        context = ctx,
        cachePdfFileId = viewPdfDoc.pdfFileId,
        persistentPdfFileId = persistentPdfId,
      ) ?: return null
    if (!promotedFile.isFile) return null
    val persistentDoc = viewPdfDoc.copy(pdfFileId = persistentPdfId)
    val baseName =
      snapshot.pdfViewDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: viewPdfDoc.sourceFileName?.let { FreeCanvasPdfStorage.stripPdfExtension(it) }?.ifBlank { "PDF Document" }
        ?: "PDF Document"
    var createdSlot: FreeCanvasSaveSlot? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val targetList = current.saveSlots.toMutableList()
      val usedNames = targetList.map { it.name.trim().lowercase() }.toMutableSet()
      val resolvedName =
        if (baseName.lowercase() !in usedNames) {
          baseName
        } else {
          var suffix = 2
          var candidate = "$baseName ($suffix)"
          while (candidate.lowercase() in usedNames) {
            suffix++
            candidate = "$baseName ($suffix)"
          }
          candidate
        }
      val saveViewport = current.saveViewpointLocationEnabled
      val safeZoom = if (current.zoom.isFinite() && current.zoom > 0f) current.zoom else 1f
      val safePanX = if (current.panOffset.x.isFinite()) current.panOffset.x else 0f
      val safePanY = if (current.panOffset.y.isFinite()) current.panOffset.y else 0f
      val newSlot =
        FreeCanvasSaveSlot(
          id = nextSaveSlotId++,
          name = resolvedName,
          strokes = emptyList(),
          textItems = emptyList(),
          lightBackgroundColor = FreeCanvasBackgroundPresets.defaultLightColor,
          darkBackgroundColor = FreeCanvasBackgroundPresets.defaultDarkColor,
          activeBackgroundOverride = null,
          pageDecoration = FreeCanvasPageDecoration.BLANK,
          pageDecorationType = FreeCanvasPageDecorationType.SOLID,
          hasSavedBackground = false,
          hasSavedViewport = saveViewport,
          viewportPanX = if (saveViewport) safePanX else 0f,
          viewportPanY = if (saveViewport) safePanY else 0f,
          viewportZoom = if (saveViewport) safeZoom else 1f,
          updatedAtMs = nowMs,
          schemaMetadataJson = persistentDoc.toSchemaMetadataJson(),
          bookmarks = current.pdfViewBookmarks,
        )
      targetList.add(newSlot)
      createdSlot = newSlot
      updatedSlotsSnapshot = targetList.toList()
      currentDarkTheme = current.isDarkTheme
      current.copy(
        saveSlots = updatedSlotsSnapshot,
        activeSaveSlotId = newSlot.id,
        isActiveSlotAutoSaveEligible = true,
        hasUnsavedChanges = false,
        activePdfDocument = persistentDoc,
        isPdfViewMode = false,
        pdfViewOpenedFromInAppSave = false,
        pdfViewDisplayName = null,
        pdfViewStoragePath = null,
        pdfViewBookmarks = emptyList(),
        selectedTool = DrawingTool.BRUSH,
        isTouchMode = false,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
      )
    }
    FreeCanvasPdfBitmapCache.clearForPdf(viewPdfDoc.pdfFileId)
    FreeCanvasPdfStorage.clearPdfViewCache(ctx)
    persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    return createdSlot
  }

  fun preparePdfViewSnapshotForExport(): Pair<FreeCanvasSaveSlot, FreeCanvasUiState>? {
    val snapshot = _state.value
    if (!snapshot.isPdfViewMode) return null
    val pdfDoc = snapshot.activePdfDocument ?: return null
    val liveZoom = if (snapshot.zoom.isFinite() && snapshot.zoom > 0f) snapshot.zoom else 1f
    val livePanX = if (snapshot.panOffset.x.isFinite()) snapshot.panOffset.x else 0f
    val livePanY = if (snapshot.panOffset.y.isFinite()) snapshot.panOffset.y else 0f
    val slotName =
      snapshot.pdfViewDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: pdfDoc.sourceFileName?.let { FreeCanvasPdfStorage.stripPdfExtension(it) }?.ifBlank { "PDF Document" }
        ?: "PDF Document"
    val transientSlot =
      FreeCanvasSaveSlot(
        id = -1L,
        name = slotName,
        strokes = emptyList(),
        textItems = emptyList(),
        lightBackgroundColor = FreeCanvasBackgroundPresets.defaultLightColor,
        darkBackgroundColor = FreeCanvasBackgroundPresets.defaultDarkColor,
        activeBackgroundOverride = null,
        pageDecoration = FreeCanvasPageDecoration.BLANK,
        pageDecorationType = FreeCanvasPageDecorationType.SOLID,
        hasSavedBackground = false,
        hasSavedViewport = true,
        viewportPanX = livePanX,
        viewportPanY = livePanY,
        viewportZoom = liveZoom,
        updatedAtMs = System.currentTimeMillis(),
        schemaMetadataJson = pdfDoc.toSchemaMetadataJson(),
        bookmarks = snapshot.pdfViewBookmarks,
      )
    return transientSlot to snapshot
  }

  fun exitPdfViewMode(context: Context? = null) {
    val ctx = (context ?: appContext)?.applicationContext
    val viewPdfId =
      _state.value.activePdfDocument?.pdfFileId?.takeIf { FreeCanvasPdfStorage.isCacheViewPdfId(it) }
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    preTransformImageSnapshot = null
    preCropImageSnapshot = null
    prePlacedSliderSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      if (!current.isPdfViewMode && current.pdfViewBookmarks.isEmpty()) {
        return@update current
      }
      val hasViewport = current.viewportSize.width > 0 && current.viewportSize.height > 0
      val centeredPan =
        computeFreeCanvasCenteredPan(
          viewportSize = current.viewportSize,
          zoom = FREE_CANVAS_DEFAULT_ZOOM,
          originCentered = true,
        )
      current.copy(
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = emptyList(),
        selectedTextId = null,
        selectedImageId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        isDraggingImage = false,
        isImageOverTrash = false,
        deletingText = null,
        activeSaveSlotId = null,
        isActiveSlotAutoSaveEligible = false,
        hasUnsavedChanges = false,
        canvasType = FreeCanvasType.INFINITE,
        pagedLayout = null,
        lastAutoAddedPageIndex = null,
        lastTrimFadeLeading = false,
        lastTrimFadeTrailing = false,
        activePdfDocument = null,
        isPdfViewMode = false,
        pdfViewOpenedFromInAppSave = false,
        pdfViewDisplayName = null,
        pdfViewStoragePath = null,
        pdfViewBookmarks = emptyList(),
        temporaryBookmarks = emptyList(),
        temporarySaveName = null,
        isTouchMode = current.isTouchMode,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
        panOffset = centeredPan,
        zoom = FREE_CANVAS_DEFAULT_ZOOM,
        viewportCentered = hasViewport,
        pendingRestoreViewport = null,
        pendingAnimatedPanTarget = null,
        pendingAnimatedZoomTarget = null,
        panZoomRevision = current.panZoomRevision + 1,
      )
    }
    viewPdfId?.let { FreeCanvasPdfBitmapCache.clearForPdf(it) }
    ctx?.let { FreeCanvasPdfStorage.clearPdfViewCache(it) }
  }

  suspend fun importPdfFromUri(context: Context, uri: Uri): FreeCanvasSaveSlot? {
    val preparedPayload =
      withContext(Dispatchers.IO) {
        val pdfFileId = FreeCanvasPdfStorage.allocatePdfFileId()
        val pdfFile = FreeCanvasPdfStorage.copyUriToPdfFile(context, uri, pdfFileId) ?: return@withContext null
        val pageSizes = FreeCanvasPdfStorage.parsePdfPageSizes(pdfFile)
        if (pageSizes.isNullOrEmpty()) {
          pdfFile.delete()
          return@withContext null
        }
        val baseName =
          FreeCanvasPdfStorage.extractUriDisplayName(context, uri)?.ifBlank { "PDF Document" }
            ?: "PDF Document"
        val pdfDoc =
          FreeCanvasPdfDocument.buildFromPageSizes(
            pdfFileId = pdfFileId,
            pageSizes = pageSizes,
            sourceFileName = "$baseName.pdf",
          )
        FreeCanvasDcfSlotPayload(
          name = baseName,
          strokes = emptyList(),
          textItems = emptyList(),
          lightBackgroundColor = FreeCanvasBackgroundPresets.defaultLightColor,
          darkBackgroundColor = FreeCanvasBackgroundPresets.defaultDarkColor,
          activeBackgroundOverride = null,
          pageDecoration = FreeCanvasPageDecoration.BLANK,
          pageDecorationType = FreeCanvasPageDecorationType.SOLID,
          hasSavedBackground = false,
          updatedAtMs = System.currentTimeMillis(),
          schemaMetadataJson = pdfDoc.toSchemaMetadataJson(),
        )
      } ?: return null

    val imported = importSaveSlots(listOf(preparedPayload), openFirst = true)
    return imported.firstOrNull()
  }

  fun setExternalImportLoading(loading: Boolean) {
    _state.update { current ->
      if (current.isExternalImportLoading == loading) current
      else current.copy(isExternalImportLoading = loading)
    }
  }

  fun beginDcfPackageImport(
    context: Context,
    packages: List<FreeCanvasDcfPackage>,
    openFirst: Boolean = false,
  ): Boolean {
    if (packages.isEmpty()) return false
    val allPayloads = packages.flatMap { it.payloads }
    if (allPayloads.isEmpty()) return false
    val allEmbeddedFonts = packages.flatMap { it.embeddedFonts }

    val ctx = appContext ?: context.applicationContext
    val currentFamilies = _state.value.importedFonts
    val missingFonts =
      allEmbeddedFonts
        .filter { emb ->
          val famId = emb.parsedFamilyId ?: return@filter false
          val existingFam = currentFamilies.firstOrNull { it.id == famId }
          val roleName = emb.parsedRoleFileName
          val alreadyInstalled =
            existingFam != null &&
              roleName != null &&
              FreeCanvasFontStorage.variantFile(ctx.filesDir, famId, roleName).isFile
          !alreadyInstalled
        }
        .distinctBy { "${it.parsedFamilyId}|${it.parsedRoleFileName ?: it.fileName}" }

    val previousPending = _state.value.pendingDcfFontImport
    if (previousPending != null) {
      _state.update { it.copy(pendingDcfFontImport = null) }
      FreeCanvasDcfCodec.cleanupTempPdfFiles(previousPending.payloads)
    }

    val installedFontNames =
      if (missingFonts.isNotEmpty()) {
        val batch =
          importFontPayloads(
            filesDir = ctx.filesDir,
            payloads = missingFonts.map { it.fileName to it.bytes },
          )
        if (batch.importedFileCount > 0) {
          missingFonts
            .mapNotNull { emb ->
              val famId = emb.parsedFamilyId ?: return@mapNotNull null
              val roleName = emb.parsedRoleFileName ?: return@mapNotNull null
              if (FreeCanvasFontStorage.variantFile(ctx.filesDir, famId, roleName).isFile) {
                emb.parsedDisplayName ?: emb.familyFolderName
              } else {
                null
              }
            }
            .filter { it.isNotBlank() }
            .distinct()
        } else {
          emptyList()
        }
      } else {
        emptyList()
      }

    // Preserve each text box's customFontId even if not installed so dynamic fallback to Settings Default Font works cleanly.
    val imported =
      importSaveSlots(
        payloads = allPayloads,
        openFirst = openFirst,
        context = ctx,
        forceRestoreViewportOnOpen = true,
      )
    if (imported.isNotEmpty()) {
      val fontsLabel = installedFontNames.joinToString(", ")
      val msg =
        if (installedFontNames.isNotEmpty()) {
          if (imported.size == 1) {
            context.getString(
              com.sc.R.string.free_canvas_imported_single_with_fonts_toast,
              imported.first().name,
              fontsLabel,
            )
          } else {
            context.getString(
              com.sc.R.string.free_canvas_imported_multi_with_fonts_toast,
              imported.size,
              fontsLabel,
            )
          }
        } else if (imported.size == 1) {
          context.getString(com.sc.R.string.free_canvas_imported_single_toast, imported.first().name)
        } else {
          context.getString(com.sc.R.string.free_canvas_imported_multi_toast, imported.size)
        }
      showHudMessage(msg)
    }
    return false
  }

  fun importSaveSlots(
    payloads: List<FreeCanvasDcfSlotPayload>,
    openFirst: Boolean = false,
    context: Context? = null,
    forceRestoreViewportOnOpen: Boolean = false,
  ): List<FreeCanvasSaveSlot> {
    if (payloads.isEmpty()) return emptyList()
    var importedResult: List<FreeCanvasSaveSlot> = emptyList()
    var firstImportedIndex = -1
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val ctx = context?.applicationContext ?: appContext

    try {
      _state.update { current ->
        val targetList = current.saveSlots.toMutableList()
        if (openFirst && current.activeSaveSlotId != null) {
          val activeSlot = targetList.firstOrNull { it.id == current.activeSaveSlotId }
          if (activeSlot != null &&
            isEmptyCanvasSaveToPruneOnUnload(activeSlot, current.strokes, current.textItems, current.imageItems)
          ) {
            targetList.removeAll { it.id == current.activeSaveSlotId }
          }
        }
        val usedNames =
          targetList.map { it.name.trim().lowercase() }.toMutableSet()
        val added = ArrayList<FreeCanvasSaveSlot>(payloads.size)

        payloads.forEach { payload ->
          val rawName = payload.name.trim()
          val overlaps =
            rawName.isEmpty() || rawName.lowercase() in usedNames
          val resolvedName =
            if (!overlaps) {
              rawName
            } else {
              var candidateIndex = targetList.size + 1
              var candidate = "Save $candidateIndex"
              while (candidate.lowercase() in usedNames) {
                candidateIndex++
                candidate = "Save $candidateIndex"
              }
              candidate
            }
          usedNames.add(resolvedName.lowercase())

          val tempPdfFile =
            payload.embeddedPdfTempFilePath
              ?.let { File(it) }
              ?.takeIf { it.isFile && it.length() >= 8L }
          val resolvedSchemaJson =
            if (ctx != null && tempPdfFile != null) {
              val newPdfFileId = FreeCanvasPdfStorage.allocatePdfFileId()
              val writtenFile = FreeCanvasPdfStorage.importTempPdfFile(ctx, tempPdfFile, newPdfFileId)
              if (writtenFile != null) {
                val existingSchema = payload.schemaMetadataJson
                if (FreeCanvasPdfDocument.parseFromSchemaMetadataJson(existingSchema) != null) {
                  FreeCanvasPdfDocument.withReplacedPdfFileId(existingSchema, newPdfFileId)
                } else {
                  val pageSizes = FreeCanvasPdfStorage.parsePdfPageSizes(writtenFile)
                  if (!pageSizes.isNullOrEmpty()) {
                    FreeCanvasPdfDocument.buildFromPageSizes(
                      pdfFileId = newPdfFileId,
                      pageSizes = pageSizes,
                      sourceFileName = "$resolvedName.pdf",
                    ).toSchemaMetadataJson()
                  } else {
                    existingSchema
                  }
                }
              } else {
                payload.schemaMetadataJson
              }
            } else if (ctx != null && payload.embeddedPdfBytes != null && payload.embeddedPdfBytes.isNotEmpty()) {
              val newPdfFileId = FreeCanvasPdfStorage.allocatePdfFileId()
              val writtenFile =
                FreeCanvasPdfStorage.writePdfBytes(ctx, newPdfFileId, payload.embeddedPdfBytes)
              val existingSchema = payload.schemaMetadataJson
              if (FreeCanvasPdfDocument.parseFromSchemaMetadataJson(existingSchema) != null) {
                FreeCanvasPdfDocument.withReplacedPdfFileId(existingSchema, newPdfFileId)
              } else {
                val pageSizes = FreeCanvasPdfStorage.parsePdfPageSizes(writtenFile)
                if (!pageSizes.isNullOrEmpty()) {
                  FreeCanvasPdfDocument.buildFromPageSizes(
                    pdfFileId = newPdfFileId,
                    pageSizes = pageSizes,
                    sourceFileName = "$resolvedName.pdf",
                  ).toSchemaMetadataJson()
                } else {
                  existingSchema
                }
              }
            } else {
              payload.schemaMetadataJson
            }

          val remappedStrokes =
            payload.strokes.map { stroke ->
              stroke.copy(
                id = nextStrokeId++,
                points = stroke.points.toList(),
              )
            }
          val remappedTextItems =
            payload.textItems.map { item -> item.copy(id = nextTextId++) }
          val imageIdRemap = HashMap<String, String>()
          val ctxForImages = appContext
          if (ctxForImages != null && payload.embeddedImages.isNotEmpty()) {
            payload.embeddedImages.forEach { (origFileId, bytes) ->
              if (bytes.isNotEmpty()) {
                val safeOrig = FreeCanvasImageStorage.sanitizeFileId(origFileId)
                val ext = FreeCanvasImageStorage.detectExtension(null, bytes)
                val newFileId =
                  "img_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}.$ext"
                runCatching {
                  FreeCanvasImageStorage.writeImageBytes(ctxForImages.filesDir, newFileId, bytes)
                  imageIdRemap[safeOrig] = newFileId
                }
              }
            }
          }
          val remappedImageItems =
            payload.imageItems.map { img ->
              val safeOrig = FreeCanvasImageStorage.sanitizeFileId(img.imageFileId)
              img.copy(
                id = nextImageId++,
                imageFileId = imageIdRemap[safeOrig] ?: safeOrig,
              )
            }
          val newSlot =
            payload.toSaveSlot(id = nextSaveSlotId++).copy(
              name = resolvedName,
              strokes = remappedStrokes,
              textItems = remappedTextItems,
              imageItems = remappedImageItems,
              updatedAtMs =
                if (payload.updatedAtMs > 0L) payload.updatedAtMs else System.currentTimeMillis(),
              schemaMetadataJson = resolvedSchemaJson,
            )
          if (firstImportedIndex < 0) {
            firstImportedIndex = targetList.size
          }
          targetList.add(newSlot)
          added.add(newSlot)
        }

        importedResult = added
        updatedSlotsSnapshot = targetList.toList()
        currentDarkTheme = current.isDarkTheme
        current.copy(saveSlots = updatedSlotsSnapshot)
      }

      persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
      if (openFirst && firstImportedIndex >= 0) {
        loadFromSlot(firstImportedIndex, forceRestoreViewport = forceRestoreViewportOnOpen)
      }
      return importedResult
    } finally {
      FreeCanvasDcfCodec.cleanupTempPdfFiles(payloads)
    }
  }

  fun resetAllSettings() {
    clearEraseTracking()
    _state.update { current ->
      FreeCanvasUiState(
        isDarkTheme = current.isDarkTheme,
        saveSlots = current.saveSlots,
        activeSaveSlotId = current.activeSaveSlotId,
        isActiveSlotAutoSaveEligible = current.isActiveSlotAutoSaveEligible,
        hasUnsavedChanges = current.hasUnsavedChanges,
        activePdfDocument = current.activePdfDocument,
        importedFonts = current.importedFonts,
        strokes = current.strokes,
        textItems = current.textItems,
        imageItems = current.imageItems,
        selectedTextId = current.selectedTextId,
        selectedImageId = current.selectedImageId,
        editingTextId = current.editingTextId,
        undoHistory = current.undoHistory,
        redoHistory = current.redoHistory,
        activeStroke = current.activeStroke,
        panOffset = current.panOffset,
        zoom = current.zoom,
        viewportSize = current.viewportSize,
        viewportCentered = current.viewportCentered,
        panZoomRevision = current.panZoomRevision,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          val savedSlots = prefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON]
          val savedImportedFonts = prefs[FreeCanvasPrefKeys.IMPORTED_FONTS_JSON]
          val lastTheme = prefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK]
          prefs.clear()
          if (savedSlots != null) prefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON] = savedSlots
          if (savedImportedFonts != null) {
            prefs[FreeCanvasPrefKeys.IMPORTED_FONTS_JSON] = savedImportedFonts
          }
          if (lastTheme != null) prefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK] = lastTheme
        }
      }
    }
  }

  fun showHudMessage(message: String) {
    _state.update {
      it.copy(
        gestureHudMessage = message,
        gestureHudTimestamp = System.currentTimeMillis(),
      )
    }
  }

  fun clearHudMessage(expectedTimestamp: Long? = null) {
    _state.update { current ->
      if (current.gestureHudTimestamp == 0L && current.gestureHudMessage == null) {
        current
      } else if (expectedTimestamp != null && current.gestureHudTimestamp != expectedTimestamp) {
        current
      } else {
        current.copy(
          gestureHudMessage = null,
          gestureHudTimestamp = 0L,
        )
      }
    }
  }

  fun clearShapeCorrectionSparkle(expectedId: Long? = null) {
    _state.update { current ->
      val active = current.shapeCorrectionSparkle ?: return@update current
      if (expectedId != null && active.id != expectedId) {
        current
      } else {
        current.copy(shapeCorrectionSparkle = null)
      }
    }
  }

  fun clearGestureFeedback(expectedId: Long? = null) {
    _state.update { current ->
      val active = current.gestureFeedback ?: return@update current
      if (expectedId != null && active.id != expectedId) {
        current
      } else {
        current.copy(gestureFeedback = null)
      }
    }
  }

  fun clearTransientEffects() {
    _state.update { current ->
      if (
        current.shapeCorrectionSparkle == null &&
          current.gestureFeedback == null &&
          current.gestureHudTimestamp == 0L &&
          current.gestureHudMessage == null
      ) {
        current
      } else {
        current.copy(
          shapeCorrectionSparkle = null,
          gestureFeedback = null,
          gestureHudMessage = null,
          gestureHudTimestamp = 0L,
        )
      }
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
    onCloseCanvas: () -> Unit = {},
    onOpenGesturePopup: (GestureAction) -> Unit = {},
  ) {
    if (_state.value.isPdfViewMode) return
    when (action) {
      GestureAction.NONE -> return
      GestureAction.TOGGLE_TOUCH_MODE -> {
        val nowTouch = toggleTouchMode()
        val msg =
          if (nowTouch) {
            "Touch Mode Active"
          } else {
            when (_state.value.selectedTool) {
              DrawingTool.BRUSH -> "Brush Active"
              DrawingTool.HIGHLIGHTER -> "Highlighter Active"
              DrawingTool.ERASER -> "Eraser Active"
            }
          }
        showHudMessage(msg)
      }
      GestureAction.SELECT_BRUSH -> {
        clearEraseTracking()
        _state.update {
          it.copy(
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            selectedTool = DrawingTool.BRUSH,
            isTouchMode = false,
          )
        }
        showHudMessage("Brush Selected")
      }
      GestureAction.SELECT_HIGHLIGHTER -> {
        clearEraseTracking()
        _state.update {
          it.copy(
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            selectedTool = DrawingTool.HIGHLIGHTER,
            isTouchMode = false,
          )
        }
        showHudMessage("Highlighter Selected")
      }
      GestureAction.SELECT_ERASER -> {
        clearEraseTracking()
        _state.update {
          it.copy(
            activeStroke = null,
            eraserCursorCanvasPosition = null,
            selectedTool = DrawingTool.ERASER,
            isTouchMode = false,
          )
        }
        showHudMessage("Eraser Selected")
      }
      GestureAction.UNDO -> {
        undo()
        showHudMessage("Undo")
      }
      GestureAction.REDO -> {
        redo()
        showHudMessage("Redo")
      }
      GestureAction.CLEAR_CANVAS -> {
        clearCanvas()
        showHudMessage("Canvas Cleared")
      }
      GestureAction.TOGGLE_OVERLAY_COLLAPSE -> {
        val collapsedNow = onToggleOverlayCollapse()
        showHudMessage(if (collapsedNow) "Overlay Collapsed" else "Overlay Expanded")
      }
      GestureAction.CLOSE_OVERLAY -> onCloseCanvas()
      GestureAction.TOGGLE_OVERLAY_DIRECTION -> {
        val next =
          if (_state.value.overlayDirection == OverlayDirection.VERTICAL) {
            OverlayDirection.HORIZONTAL
          } else {
            OverlayDirection.VERTICAL
          }
        setOverlayDirection(next)
        showHudMessage(
          if (next == OverlayDirection.HORIZONTAL) "Overlay: Horizontal" else "Overlay: Vertical"
        )
      }
      GestureAction.TOGGLE_HORIZONTAL_LTR -> {
        val next = !_state.value.horizontalLeftToRight
        setHorizontalLeftToRight(next)
        showHudMessage(if (next) "Left-to-Right On" else "Left-to-Right Off")
      }
      GestureAction.TOGGLE_STROKE_ERASER -> {
        val next = !_state.value.strokeEraserEnabled
        setStrokeEraserEnabled(next)
        showHudMessage(if (next) "Stroke Eraser On" else "Stroke Eraser Off")
      }
      GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION -> {
        val next = !_state.value.shapeAutoCorrectionEnabled
        setShapeAutoCorrectionEnabled(next)
        showHudMessage(if (next) "Shape Correction On" else "Shape Correction Off")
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

  private fun clearEraseTracking(preserveLockedPage: Boolean = false) {
    isStrokeErasingGesture = false
    lastStrokeEraserPoint = null
    preStrokeEraseSnapshot = null
    isAreaErasingGesture = false
    preAreaEraseSnapshot = null
    preRefineStrokesSnapshot = null
    pendingInsertBeforeStrokeId = null
    if (!preserveLockedPage) {
      activeStrokeLockedPageIndex = null
    }
    _liveEraserCursorCanvasPosition.value = null
  }

  private fun persistThickness(tool: DrawingTool, value: Float) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          when (tool) {
            DrawingTool.BRUSH -> prefs[FreeCanvasPrefKeys.BRUSH_THICKNESS] = value
            DrawingTool.HIGHLIGHTER -> prefs[FreeCanvasPrefKeys.HIGHLIGHT_THICKNESS] = value
            DrawingTool.ERASER -> prefs[FreeCanvasPrefKeys.ERASER_THICKNESS] = value
          }
        }
      }
    }
  }

  private fun persistColor(color: Color) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SELECTED_COLOR] = color.toArgb()
        }
      }
    }
  }

  private fun persistHighlightColor(color: Color) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SELECTED_HIGHLIGHT_COLOR] = color.toArgb()
        }
      }
    }
  }

  private fun persistPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.PALETTE_COLORS] = serialized
        }
      }
    }
  }

  private fun persistHighlightPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.HIGHLIGHT_PALETTE_COLORS] = serialized
        }
      }
    }
  }

  private fun persistTextPaletteColors(colors: List<Color?>) {
    val serialized = FreeCanvasRepositoryPersistence.serializeTextPaletteColors(colors)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.TEXT_PALETTE_COLORS] = serialized
        }
      }
    }
  }

  private fun allocateNextZOrderLocked(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
    imageItems: List<FreeCanvasImageItem> = _state.value.imageItems,
  ): Long {
    syncNextZOrderFromContent(strokes, textItems, imageItems)
    return nextZOrder++
  }

  private fun syncNextZOrderFromContent(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
    imageItems: List<FreeCanvasImageItem> = emptyList(),
  ) {
    val maxExisting =
      maxOf(
        strokes.maxOfOrNull { it.zOrder } ?: 0L,
        textItems.maxOfOrNull { it.zOrder } ?: 0L,
        imageItems.maxOfOrNull { it.zOrder } ?: 0L,
      )
    if (maxExisting >= nextZOrder) {
      nextZOrder = maxExisting + 1L
    }
  }

  private fun withRecomputedUnsavedChanges(candidate: FreeCanvasUiState): FreeCanvasUiState {
    val dirty = computeHasUnsavedChanges(candidate)
    return if (candidate.hasUnsavedChanges == dirty) candidate
    else candidate.copy(hasUnsavedChanges = dirty)
  }

  private fun computeHasUnsavedChanges(state: FreeCanvasUiState): Boolean {
    val activeSlot =
      state.activeSaveSlotId?.let { activeId -> state.saveSlots.firstOrNull { it.id == activeId } }
    val baseStrokes = activeSlot?.strokes ?: emptyList()
    val baseTexts = activeSlot?.textItems?.filter { it.text.isNotBlank() } ?: emptyList()
    val baseImages = activeSlot?.imageItems ?: emptyList()
    val curStrokes = state.strokes
    val curTexts = state.textItems.filter { it.text.isNotBlank() }
    val curImages = state.imageItems

    if (
      baseTexts.isEmpty() &&
        curTexts.isEmpty() &&
        baseImages.isEmpty() &&
        curImages.isEmpty() &&
        baseStrokes.none { !it.isEraser }
    ) {
      if (curStrokes.none { !it.isEraser }) {
        return false
      }
      if (curStrokes.any { it.isEraser } && areAllNonEraserStrokesFullyErased(curStrokes)) {
        return false
      }
    }

    if (
      curStrokes.size != baseStrokes.size ||
        curTexts.size != baseTexts.size ||
        curImages.size != baseImages.size
    ) {
      return true
    }

    val curElements = buildCanonicalSortedElements(curStrokes, curTexts, curImages)
    val baseElements = buildCanonicalSortedElements(baseStrokes, baseTexts, baseImages)
    if (curElements.size != baseElements.size) return true

    for (i in curElements.indices) {
      val a = curElements[i]
      val b = baseElements[i]
      if (!canonicalElementsMatch(a, b)) return true
    }
    return false
  }

  private sealed interface CanonicalCanvasElement {
    val zOrder: Long

    data class StrokeElem(val stroke: DrawingStroke) : CanonicalCanvasElement {
      override val zOrder: Long get() = stroke.zOrder
    }

    data class TextElem(val item: FreeCanvasTextItem) : CanonicalCanvasElement {
      override val zOrder: Long get() = item.zOrder
    }

    data class ImageElem(val item: FreeCanvasImageItem) : CanonicalCanvasElement {
      override val zOrder: Long get() = item.zOrder
    }
  }

  private fun buildCanonicalSortedElements(
    strokes: List<DrawingStroke>,
    texts: List<FreeCanvasTextItem>,
    images: List<FreeCanvasImageItem> = emptyList(),
  ): List<CanonicalCanvasElement> {
    val list = ArrayList<CanonicalCanvasElement>(strokes.size + texts.size + images.size)
    strokes.forEach { list.add(CanonicalCanvasElement.StrokeElem(it)) }
    texts.forEach { list.add(CanonicalCanvasElement.TextElem(it)) }
    images.forEach { list.add(CanonicalCanvasElement.ImageElem(it)) }
    list.sortBy { it.zOrder }
    return list
  }

  private fun canonicalElementsMatch(
    a: CanonicalCanvasElement,
    b: CanonicalCanvasElement,
  ): Boolean {
    return when {
      a is CanonicalCanvasElement.StrokeElem && b is CanonicalCanvasElement.StrokeElem -> {
        val sa = a.stroke
        val sb = b.stroke
        sa.id == sb.id &&
          sa.tool == sb.tool &&
          sa.useSharpSegments == sb.useSharpSegments &&
          sa.isFilled == sb.isFilled &&
          sa.strokeWidthPx == sb.strokeWidthPx &&
          sa.color.value == sb.color.value &&
          sa.points == sb.points
      }
      a is CanonicalCanvasElement.TextElem && b is CanonicalCanvasElement.TextElem -> {
        val ta = a.item
        val tb = b.item
        ta.id == tb.id &&
          ta.text == tb.text &&
          ta.centerX == tb.centerX &&
          ta.centerY == tb.centerY &&
          ta.fontSizeWorld == tb.fontSizeWorld &&
          ta.rotationDegrees == tb.rotationDegrees &&
          ta.colorIndex == tb.colorIndex &&
          ta.customColorArgb == tb.customColorArgb &&
          ta.fontOption == tb.fontOption &&
          ta.customFontId == tb.customFontId &&
          ta.isBold == tb.isBold &&
          ta.isItalic == tb.isItalic &&
          ta.isUnderline == tb.isUnderline &&
          ta.isStrikethrough == tb.isStrikethrough &&
          ta.checkboxEveryLine == tb.checkboxEveryLine &&
          ta.checkedLineIndices == tb.checkedLineIndices
      }
      a is CanonicalCanvasElement.ImageElem && b is CanonicalCanvasElement.ImageElem -> {
        a.item == b.item
      }
      else -> false
    }
  }

  private fun areAllNonEraserStrokesFullyErased(strokes: List<DrawingStroke>): Boolean {
    for (idx in strokes.indices) {
      val s = strokes[idx]
      if (s.isEraser) continue
      if (s.points.isEmpty()) continue
      val coveringErasers =
        strokes.filterIndexed { eIdx, e ->
          e.isEraser && e.points.isNotEmpty() && (e.zOrder > s.zOrder || (e.zOrder == s.zOrder && eIdx > idx))
        }
      if (coveringErasers.isEmpty()) return false
      if (!isSingleStrokeCoveredByErasers(s, coveringErasers)) return false
    }
    return true
  }

  private fun isSingleStrokeCoveredByErasers(
    stroke: DrawingStroke,
    erasers: List<DrawingStroke>,
  ): Boolean {
    val pts = stroke.points
    if (pts.isEmpty()) return true
    fun isPointCovered(pt: Offset): Boolean {
      for (e in erasers) {
        val eRadius = e.strokeWidthPx * 0.5f
        val coverRadius = maxOf(eRadius * 0.78f, eRadius - stroke.strokeWidthPx * 0.42f)
        val rSq = coverRadius * coverRadius
        val ePts = e.points
        if (ePts.size == 1) {
          if ((pt - ePts[0]).getDistanceSquared() <= rSq) return true
        } else {
          for (j in 0 until ePts.lastIndex) {
            if (distSqPointToSegment(pt, ePts[j], ePts[j + 1]) <= rSq) return true
          }
        }
      }
      return false
    }

    if (pts.size == 1) return isPointCovered(pts[0])
    val maxStep = maxOf(4f, (erasers.minOfOrNull { it.strokeWidthPx } ?: 20f) * 0.35f)
    for (i in 0 until pts.lastIndex) {
      val a = pts[i]
      val b = pts[i + 1]
      val segLen = (b - a).getDistance()
      val steps = kotlin.math.ceil((segLen / maxStep).toDouble()).toInt().coerceIn(1, 64)
      for (step in 0..steps) {
        val t = step.toFloat() / steps.toFloat()
        val sample = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        if (!isPointCovered(sample)) return false
      }
    }
    return true
  }

  private fun distSqPointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    if (lenSq <= 1e-6f) return (p - a).getDistanceSquared()
    val t = (((p.x - a.x) * abX + (p.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    val dx = p.x - (a.x + t * abX)
    val dy = p.y - (a.y + t * abY)
    return dx * dx + dy * dy
  }

  private fun syncSaveIndexCacheIncrementally(slots: List<FreeCanvasSaveSlot>) {
    val ctx = appContext ?: return
    val meaningful = slots.filterNot(::isEmptyNonPdfSlot)
    val incomingEntries = meaningful.map(FreeCanvasSaveIndexCache::toCacheEntry)
    val orderedIds = incomingEntries.map { it.id }
    val mergedToPersist =
      synchronized(indexCacheLock) {
        val diff =
          FreeCanvasSaveIndexCache.computeSaveSlotCacheDiff(
            cached = cachedMenuIndexEntries,
            incoming = incomingEntries,
          )
        val sameOrder =
          cachedMenuIndexEntries.size == orderedIds.size &&
            cachedMenuIndexEntries.indices.all { cachedMenuIndexEntries[it].id == orderedIds[it] }
        if (!diff.hasChanges && sameOrder) {
          null
        } else {
          FreeCanvasSaveIndexCache.mergeCacheEntries(diff, orderedIds).also {
            cachedMenuIndexEntries = it
          }
        }
      }
    if (mergedToPersist != null) {
      FreeCanvasSaveIndexCache.saveCachedEntries(ctx, mergedToPersist)
    }
  }

  private fun persistSaveSlots(slots: List<FreeCanvasSaveSlot>, isDarkTheme: Boolean) {
    val serialized = FreeCanvasRepositoryPersistence.encodeSaveSlotsJson(slots)
    appContext?.let { ctx ->
      scope.launch {
        syncSaveIndexCacheIncrementally(slots)
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[FreeCanvasPrefKeys.SAVE_SLOTS_JSON] = serialized
          prefs[FreeCanvasPrefKeys.LAST_THEME_IS_DARK] = isDarkTheme
        }
      }
    }
  }

  companion object {
    @Volatile private var instance: FreeCanvasRepository? = null

    fun getInstance(context: Context): FreeCanvasRepository {
      return instance
        ?: synchronized(this) {
          instance ?: FreeCanvasRepository(context.applicationContext).also { instance = it }
        }
    }

    fun createForTesting(): FreeCanvasRepository = FreeCanvasRepository(null)

    internal fun createForTesting(context: Context): FreeCanvasRepository =
      FreeCanvasRepository(context.applicationContext)
  }
}
