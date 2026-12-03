package com.example.freecanvas

import android.content.Context
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.drawing.CanvasHighlightPalette
import com.example.drawing.CanvasPalette
import com.example.drawing.DrawingRepository
import com.example.drawing.DrawingStroke
import com.example.drawing.DrawingTool
import com.example.drawing.GestureAction
import com.example.drawing.GestureFeedbackEvent
import com.example.drawing.GestureFeedbackKind
import com.example.drawing.GestureFingerGroup
import com.example.drawing.GestureTrigger
import com.example.drawing.OverlayDirection
import com.example.drawing.OverlaySize
import com.example.drawing.OverlayTransparency
import com.example.drawing.ShapeCorrectionSparkle
import com.example.drawing.ShapeCorrector
import com.example.drawing.StrokeEraseHelper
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

private val Context.freeCanvasDataStore by preferencesDataStore(name = "free_canvas_prefs")

class FreeCanvasRepository private constructor(private val appContext: Context?) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(FreeCanvasUiState())
  val state: StateFlow<FreeCanvasUiState> = _state.asStateFlow()

  private var nextStrokeId = 1L
  private var nextTextId = 1L
  private var nextZOrder = 1L
  private var nextSparkleId = 1L
  private var nextGestureFeedbackId = 1L
  private var nextSaveSlotId = 1L
  @Volatile private var prefsLoaded = false
  private val initialLoadDeferred = CompletableDeferred<Unit>()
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
  private var lastCommittedEdgeTimeMs = 0L

  init {
    val ctx = appContext
    if (ctx == null) {
      prefsLoaded = true
      initialLoadDeferred.complete(Unit)
    } else {
      scope.launch {
        try {
          val prefs = ctx.freeCanvasDataStore.data.first()
          if (prefs.asMap().isEmpty()) {
            prefsLoaded = true
            return@launch
          }
        val savedLightBgArgb = prefs[KEY_LIGHT_BG_COLOR]
        val savedDarkBgArgb = prefs[KEY_DARK_BG_COLOR]
        val savedBgOverrideArgb = prefs[KEY_BG_OVERRIDE_COLOR]
        val savedPageDecoration =
          prefs[KEY_PAGE_DECORATION]?.let { name ->
            runCatching { FreeCanvasPageDecoration.valueOf(name) }.getOrNull()
          }
        val savedPageDecorationType =
          prefs[KEY_PAGE_DECORATION_TYPE]?.let { name ->
            runCatching { FreeCanvasPageDecorationType.valueOf(name) }.getOrNull()
          }
        val savedBrush =
          prefs[KEY_BRUSH_THICKNESS]?.coerceIn(
            DrawingRepository.MIN_THICKNESS_PX,
            DrawingRepository.MAX_THICKNESS_PX,
          )
        val savedHighlight =
          prefs[KEY_HIGHLIGHT_THICKNESS]?.coerceIn(
            DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
            DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
          )
        val savedHighlightOpacity =
          prefs[KEY_HIGHLIGHT_OPACITY_PERCENT]?.coerceIn(
            DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
            DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
          )
        val savedEraser =
          prefs[KEY_ERASER_THICKNESS]?.coerceIn(
            DrawingRepository.MIN_ERASER_THICKNESS_PX,
            DrawingRepository.MAX_ERASER_THICKNESS_PX,
          )
        val savedRelativeScaling =
          prefs[KEY_RELATIVE_SIZE_SCALING]
            ?: prefs[KEY_RELATIVE_BRUSH_SCALING]
            ?: prefs[KEY_RELATIVE_HIGHLIGHT_SCALING]
            ?: prefs[KEY_RELATIVE_ERASER_SCALING]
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
        val savedStrokeEraser = prefs[KEY_STROKE_ERASER]
        val savedShapeAutoCorrection = prefs[KEY_SHAPE_AUTO_CORRECTION]
        val savedGestureBindings = parseFreeCanvasGestureBindings(prefs[KEY_GESTURE_BINDINGS])
        val beta11GesturesMigrated = prefs[KEY_BETA11_GESTURE_DEFAULTS_MIGRATED] == true
        var migratedGestureBindings: Map<GestureTrigger, GestureAction>? = null
        val resolvedGestureBindings =
          if (!beta11GesturesMigrated) {
            val base = (savedGestureBindings ?: FreeCanvasGestureDefaults.defaultBindings).toMutableMap()
            var changed = false
            FreeCanvasGestureDefaults.beta11DefaultMigrations.forEach { (trigger, defaultAction) ->
              val existing = base[trigger]
              if (existing == null || existing == GestureAction.NONE) {
                base[trigger] = defaultAction
                changed = true
              }
            }
            if (changed && savedGestureBindings != null) {
              migratedGestureBindings = base
            }
            base
          } else {
            savedGestureBindings
          }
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
        val loadedSaveSlots = parseSaveSlotsJson(prefs[KEY_SAVE_SLOTS_JSON])
        val savedExportTreeUri = prefs[KEY_EXPORT_TREE_URI]?.takeIf { it.isNotBlank() }
        val savedExportLocationDisplay =
          prefs[KEY_EXPORT_LOCATION_DISPLAY]?.takeIf { it.isNotBlank() }
            ?: DEFAULT_EXPORT_LOCATION_DISPLAY
        val savedPreserveBg = prefs[KEY_PRESERVE_CANVAS_BACKGROUND]
        val savedTextFontSize =
          prefs[KEY_TEXT_FONT_SIZE]?.coerceIn(
            FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD,
            FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
          )
        val savedTextColorIndex =
          prefs[KEY_TEXT_COLOR_INDEX]?.coerceIn(0, FreeCanvasTextPalette.defaultPaletteColors.lastIndex)
        val savedTextPalette = parseTextPaletteColors(prefs[KEY_TEXT_PALETTE_COLORS])
        val savedImportedFonts =
          FreeCanvasFontStorage.parseImportedFontsJson(prefs[KEY_IMPORTED_FONTS_JSON])
        val savedTextFontOption =
          prefs[KEY_TEXT_FONT_OPTION]?.let { FreeCanvasFontOption.fromId(it) }
        val savedTextCustomFontId =
          prefs[KEY_TEXT_CUSTOM_FONT_ID]?.takeIf { customId ->
            savedImportedFonts.any { it.id == customId && it.hasNormal }
          }
        val savedLastThemeIsDark = prefs[KEY_LAST_THEME_IS_DARK]
        var adaptedSlotsAfterLoad: List<FreeCanvasSaveSlot>? = null
        var syncedThemeValue = false
        _state.update { current ->
          val resolvedBrush = savedBrush ?: current.savedBrushThicknessPx
          val resolvedHighlight = savedHighlight ?: current.savedHighlightThicknessPx
          val themeChangedSinceLastSave =
            savedLastThemeIsDark != null && savedLastThemeIsDark != current.isDarkTheme
          val syncedSlots =
            if (themeChangedSinceLastSave) {
              loadedSaveSlots
                .map { slot ->
                  slot.copy(
                    strokes =
                      adaptBrushStrokeColors(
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
          syncedThemeValue = current.isDarkTheme
          current.copy(
            lightBackgroundColor =
              savedLightBgArgb?.let { Color(it) } ?: current.lightBackgroundColor,
            darkBackgroundColor =
              savedDarkBgArgb?.let { Color(it) } ?: current.darkBackgroundColor,
            activeBackgroundOverride = savedBgOverrideArgb?.let { Color(it) },
            pageDecoration = savedPageDecoration ?: current.pageDecoration,
            pageDecorationType = savedPageDecorationType ?: current.pageDecorationType,
            saveSlots = syncedSlots,
            exportTreeUri = savedExportTreeUri,
            exportLocationDisplay = savedExportLocationDisplay,
            preserveCanvasBackground = savedPreserveBg ?: current.preserveCanvasBackground,
            textFontSizeWorld = savedTextFontSize ?: current.textFontSizeWorld,
            selectedTextColorIndex = savedTextColorIndex ?: current.selectedTextColorIndex,
            textPaletteColors = savedTextPalette ?: current.textPaletteColors,
            defaultTextFont = savedTextFontOption ?: current.defaultTextFont,
            defaultCustomFontId = savedTextCustomFontId,
            importedFonts = savedImportedFonts,
            brushThicknessPx = resolvedBrush,
            savedBrushThicknessPx = resolvedBrush,
            highlightThicknessPx = resolvedHighlight,
            savedHighlightThicknessPx = resolvedHighlight,
            highlightOpacityPercent = savedHighlightOpacity ?: current.highlightOpacityPercent,
            eraserThicknessPx = savedEraser ?: current.eraserThicknessPx,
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
            strokeEraserEnabled = savedStrokeEraser ?: current.strokeEraserEnabled,
            shapeAutoCorrectionEnabled =
              savedShapeAutoCorrection ?: current.shapeAutoCorrectionEnabled,
            gestureBindings = resolvedGestureBindings ?: current.gestureBindings,
          )
        }
        prefsLoaded = true
        if (
          adaptedSlotsAfterLoad != null ||
            savedLastThemeIsDark != syncedThemeValue ||
            !beta11GesturesMigrated
        ) {
          ctx.freeCanvasDataStore.edit { editPrefs ->
            if (savedLastThemeIsDark != syncedThemeValue) {
              editPrefs[KEY_LAST_THEME_IS_DARK] = syncedThemeValue
            }
            adaptedSlotsAfterLoad?.let { updatedSlots ->
              editPrefs[KEY_SAVE_SLOTS_JSON] = encodeSaveSlotsJson(updatedSlots)
            }
            if (!beta11GesturesMigrated) {
              migratedGestureBindings?.let { updated ->
                editPrefs[KEY_GESTURE_BINDINGS] = serializeGestureBindings(updated)
              }
              editPrefs[KEY_BETA11_GESTURE_DEFAULTS_MIGRATED] = true
            }
          }
        }
        } finally {
          prefsLoaded = true
          initialLoadDeferred.complete(Unit)
        }
      }
    }
  }

  suspend fun awaitInitialLoad() {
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
              strokes = adaptBrushStrokeColors(slot.strokes, fromDark = fromDark, toDark = isDark)
            )
          }
        updatedSlotsSnapshot = updatedSlots
        current.copy(
          isDarkTheme = isDark,
          activeBackgroundOverride = null,
          strokes = adaptBrushStrokeColors(current.strokes, fromDark = fromDark, toDark = isDark),
          undoHistory =
            current.undoHistory.map { historySnap ->
              historySnap.copy(
                strokes =
                  adaptBrushStrokeColors(historySnap.strokes, fromDark = fromDark, toDark = isDark)
              )
            },
          redoHistory =
            current.redoHistory.map { historySnap ->
              historySnap.copy(
                strokes =
                  adaptBrushStrokeColors(historySnap.strokes, fromDark = fromDark, toDark = isDark)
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
            prefs.remove(KEY_BG_OVERRIDE_COLOR)
            prefs[KEY_LAST_THEME_IS_DARK] = isDark
            val slotsToSave = updatedSlotsSnapshot
            if (slotsToSave != null && slotsToSave.isNotEmpty()) {
              prefs[KEY_SAVE_SLOTS_JSON] = encodeSaveSlotsJson(slotsToSave)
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
          prefs[KEY_LIGHT_BG_COLOR] = resolvedLight.toArgb()
          prefs[KEY_DARK_BG_COLOR] = resolvedDark.toArgb()
          val overrideColor = resolvedOverride
          if (overrideColor != null) {
            prefs[KEY_BG_OVERRIDE_COLOR] = overrideColor.toArgb()
          } else {
            prefs.remove(KEY_BG_OVERRIDE_COLOR)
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
          prefs[KEY_LIGHT_BG_COLOR] = argb
          prefs[KEY_DARK_BG_COLOR] = argb
          prefs.remove(KEY_BG_OVERRIDE_COLOR)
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
          prefs[KEY_LIGHT_BG_COLOR] = lightDefault.toArgb()
          prefs[KEY_DARK_BG_COLOR] = darkDefault.toArgb()
          prefs.remove(KEY_BG_OVERRIDE_COLOR)
        }
      }
    }
  }

  fun setPageDecoration(decoration: FreeCanvasPageDecoration) {
    _state.update { it.copy(pageDecoration = decoration) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_PAGE_DECORATION] = decoration.name }
      }
    }
  }

  fun setPageDecorationType(decorationType: FreeCanvasPageDecorationType) {
    _state.update { it.copy(pageDecorationType = decorationType) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[KEY_PAGE_DECORATION_TYPE] = decorationType.name
        }
      }
    }
  }

  fun updateViewportSize(size: IntSize) {
    if (size.width <= 0 || size.height <= 0) return
    _state.update { current ->
      if (!current.viewportCentered) {
        val centeredPan =
          Offset(
            x = size.width / 2f - FREE_CANVAS_WORLD_WIDTH / 2f,
            y = size.height / 2f - FREE_CANVAS_WORLD_HEIGHT / 2f,
          )
        current.copy(
          viewportSize = size,
          panOffset = centeredPan,
          zoom = 1f,
          viewportCentered = true,
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else if (current.viewportSize != size) {
        val oldCenter = Offset(current.viewportSize.width / 2f, current.viewportSize.height / 2f)
        val newCenter = Offset(size.width / 2f, size.height / 2f)
        val shifted = current.panOffset + (newCenter - oldCenter)
        current.copy(
          viewportSize = size,
          panOffset = clampFreeCanvasPan(shifted, current.zoom, size),
          panZoomRevision = current.panZoomRevision + 1,
        )
      } else {
        current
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
      val prevZoom =
        if (current.zoom.isFinite()) current.zoom.coerceIn(FREE_CANVAS_MIN_ZOOM, FREE_CANVAS_MAX_ZOOM)
        else 1f
      val nextZoom =
        (prevZoom * safeZoomFactor).coerceIn(FREE_CANVAS_MIN_ZOOM, FREE_CANVAS_MAX_ZOOM)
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
          Offset(zoomedPanX + safePanDeltaX, zoomedPanY + safePanDeltaY),
          nextZoom,
          current.viewportSize,
        )
      if (nextZoom == current.zoom && nextPan == current.panOffset) {
        current
      } else {
        current.copy(
          panOffset = nextPan,
          zoom = nextZoom,
          viewportCentered = true,
          panZoomRevision = current.panZoomRevision + 1,
        )
      }
    }
  }

  fun selectTool(tool: DrawingTool) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedTool = tool,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun selectColor(color: Color) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedColor = color,
        selectedTool = DrawingTool.BRUSH,
      )
    }
    persistColor(color)
  }

  fun selectHighlightColor(color: Color) {
    clearEraseTracking()
    _state.update {
      it.copy(
        selectedHighlightColor = color,
        selectedTool = DrawingTool.HIGHLIGHTER,
      )
    }
    persistHighlightColor(color)
  }

  fun setAppEraserThickness(thicknessPx: Float) {
    val clamped =
      thicknessPx.coerceIn(
        DrawingRepository.MIN_ERASER_THICKNESS_PX,
        DrawingRepository.MAX_ERASER_THICKNESS_PX,
      )
    _state.update { it.copy(eraserThicknessPx = clamped) }
    persistThickness(DrawingTool.ERASER, clamped)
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
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_HIGHLIGHT_OPACITY_PERCENT] = clamped }
      }
    }
  }

  fun setOverlayDirection(direction: OverlayDirection) {
    _state.update { it.copy(overlayDirection = direction) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_OVERLAY_DIRECTION] = direction.name }
      }
    }
  }

  fun setHorizontalLeftToRight(ltr: Boolean) {
    _state.update { it.copy(horizontalLeftToRight = ltr) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_HORIZONTAL_LTR] = ltr }
      }
    }
  }

  fun setOverlaySize(size: OverlaySize) {
    _state.update { it.copy(overlaySize = size) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_OVERLAY_SIZE] = size.name }
      }
    }
  }

  fun setOverlayTransparency(transparency: OverlayTransparency) {
    _state.update { it.copy(overlayTransparency = transparency) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[KEY_OVERLAY_TRANSPARENCY] = transparency.name
        }
      }
    }
  }

  fun setRelativeSizeScaling(enabled: Boolean) {
    _state.update { it.copy(relativeSizeScaling = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_RELATIVE_SIZE_SCALING] = enabled }
      }
    }
  }

  fun setStrokeEraserEnabled(enabled: Boolean) {
    _state.update { it.copy(strokeEraserEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_STROKE_ERASER] = enabled }
      }
    }
  }

  fun setShapeAutoCorrectionEnabled(enabled: Boolean) {
    _state.update { it.copy(shapeAutoCorrectionEnabled = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_SHAPE_AUTO_CORRECTION] = enabled }
      }
    }
  }

  fun setGestureBindings(bindings: Map<GestureTrigger, GestureAction>) {
    val normalized = FreeCanvasGestureDefaults.sanitizeBindings(bindings)
    _state.update { it.copy(gestureBindings = normalized) }
    val serialized = serializeGestureBindings(normalized)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[KEY_GESTURE_BINDINGS] = serialized
          prefs[KEY_BETA11_GESTURE_DEFAULTS_MIGRATED] = true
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
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_TEXT_FONT_SIZE] = clamped }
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
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_TEXT_COLOR_INDEX] = safeIndex }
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
                isBold = if (nextItem.supportsBoldStyle(current.importedFonts)) nextItem.isBold else false,
                isItalic =
                  if (nextItem.supportsItalicStyle(current.importedFonts)) nextItem.isItalic else false,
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
          prefs[KEY_TEXT_FONT_OPTION] = fontOption.id
          if (persistedCustomId != null) {
            prefs[KEY_TEXT_CUSTOM_FONT_ID] = persistedCustomId
          } else {
            prefs.remove(KEY_TEXT_CUSTOM_FONT_ID)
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
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_IMPORTED_FONTS_JSON] = encoded }
      }
    }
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
        current.copy(
          undoHistory =
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
          redoHistory = emptyList(),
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
              isBold = if (withFont.supportsBoldStyle(current.importedFonts)) withFont.isBold else false,
              isItalic =
                if (withFont.supportsItalicStyle(current.importedFonts)) withFont.isItalic else false,
            )
          } else {
            item
          }
        }
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
      )
    }
  }

  fun togglePlacedTextBold(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (!existing.supportsBoldStyle(current.importedFonts)) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isBold = !item.isBold) else item
        }
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
      )
    }
  }

  fun togglePlacedTextItalic(textId: Long) {
    prePlacedSliderSnapshot = null
    _state.update { current ->
      val existing = current.textItems.firstOrNull { it.id == textId } ?: return@update current
      if (!existing.supportsItalicStyle(current.importedFonts)) return@update current
      val baseline = current.textItems.toList()
      val updated =
        current.textItems.map { item ->
          if (item.id == textId) item.copy(isItalic = !item.isItalic) else item
        }
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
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
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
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
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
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
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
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
      current.copy(
        textItems = updated,
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline),
        redoHistory = emptyList(),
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
      current.copy(
        textItems = remaining,
        selectedTextId = if (current.selectedTextId == textId) null else current.selectedTextId,
        editingTextId = if (current.editingTextId == textId) null else current.editingTextId,
        deletingText = animEntry,
        undoHistory =
          if (shouldPushUndo) {
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline)
          } else {
            current.undoHistory
          },
        redoHistory = if (shouldPushUndo) emptyList() else current.redoHistory,
      )
    }
  }

  fun placeNewTextAtViewportCenter() {
    commitOrClearTextFocus()
    clearEraseTracking()
    preTransformTextSnapshot = null
    _state.update { current ->
      val viewCenter =
        if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          Offset(current.viewportSize.width * 0.5f, current.viewportSize.height * 0.5f)
        } else {
          Offset.Zero
        }
      val worldCenter =
        if (current.viewportSize.width > 0 && current.viewportSize.height > 0) {
          current.viewToCanvas(viewCenter)
        } else {
          Offset(FREE_CANVAS_WORLD_WIDTH * 0.5f, FREE_CANVAS_WORLD_HEIGHT * 0.5f)
        }
      preEditTextSnapshot = current.textItems.toList()
      val newId = nextTextId++
      val assignedZOrder = allocateNextZOrderLocked(current.strokes, current.textItems)
      val newItem =
        FreeCanvasTextItem(
          id = newId,
          text = "",
          centerX = worldCenter.x,
          centerY = worldCenter.y,
          fontSizeWorld = current.textFontSizeWorld,
          colorIndex = current.selectedTextColorIndex,
          fontOption = current.defaultTextFont,
          customFontId = current.defaultCustomFontId,
          zOrder = assignedZOrder,
        )
      rawSelectedTextRotationDeg = 0f
      current.copy(
        textItems = current.textItems + newItem,
        selectedTextId = newId,
        editingTextId = newId,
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
    if (snap.editingTextId == id) return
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
          if (item.id == id) item.copy(text = newText) else item
        }
      current.copy(textItems = updated)
    }
  }

  fun commitOrClearTextFocus() {
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update { current ->
      val hadEdit = current.editingTextId != null
      val hadSelection = current.selectedTextId != null
      if (!hadEdit && !hadSelection && !current.isDraggingText && !current.isTextOverTrash) {
        return@update current
      }
      val editingId = current.editingTextId
      val cleanedItems =
        current.textItems.filterNot { item -> item.id == editingId && item.text.isBlank() }
      val baseline = preEditTextSnapshot
      val shouldPushUndo =
        hadEdit &&
          baseline != null &&
          cleanedItems != baseline
      preEditTextSnapshot = null
      current.copy(
        textItems = cleanedItems,
        selectedTextId = null,
        editingTextId = null,
        isDraggingText = false,
        isTextOverTrash = false,
        undoHistory =
          if (shouldPushUndo) {
            current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline)
          } else {
            current.undoHistory
          },
        redoHistory = if (shouldPushUndo) emptyList() else current.redoHistory,
      )
    }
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
    val safeZoom =
      if (current.zoom.isFinite()) current.zoom.coerceIn(FREE_CANVAS_MIN_ZOOM, FREE_CANVAS_MAX_ZOOM)
      else 1f
    val textCenterView =
      Offset(
        x = item.centerX * safeZoom + current.panOffset.x,
        y = item.centerY * safeZoom + current.panOffset.y,
      )
    val hitRadius = (trashRadius * 1.48f).coerceAtLeast(trashRadius + 24f)
    if ((textCenterView - trashCenter).getDistance() <= hitRadius) {
      return true
    }
    if (pointerView != null && (pointerView - trashCenter).getDistance() <= hitRadius) {
      val box = measureTextItemWorldBox(item, appContext, current.importedFonts)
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
          nextUndo = current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, editBaseline)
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
      val safeZoom =
        if (current.zoom.isFinite()) current.zoom.coerceIn(FREE_CANVAS_MIN_ZOOM, FREE_CANVAS_MAX_ZOOM)
        else 1f
      rawSelectedTextRotationDeg += safeRotDelta
      val nextRot = snapTextRotationFourAxes(rawSelectedTextRotationDeg, thresholdDeg = 8f)
      var movedTarget: FreeCanvasTextItem? = null
      val updatedItems =
        current.textItems.map { item ->
          if (item.id != targetId) {
            item
          } else {
            val nextX = (item.centerX + safeDx / safeZoom).coerceIn(0f, FREE_CANVAS_WORLD_WIDTH)
            val nextY = (item.centerY + safeDy / safeZoom).coerceIn(0f, FREE_CANVAS_WORLD_HEIGHT)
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
    _state.update { current ->
      val selectedId = current.selectedTextId
      val selectedItem =
        if (selectedId != null) current.textItems.firstOrNull { it.id == selectedId } else null
      val shouldDelete =
        allowTrashDelete && current.isDraggingText && current.isTextOverTrash && selectedItem != null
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
              current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline)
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
              current.undoHistory + FreeCanvasHistorySnapshot(current.strokes, baseline)
            } else {
              current.undoHistory
            },
          redoHistory = if (changed) emptyList() else current.redoHistory,
        )
      }
    }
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

  fun markActiveStrokeStartedFromEdge(nowMs: Long = System.currentTimeMillis()) {
    activeStrokeStartedFromEdge = true
    activeStrokeStartTimeMs = nowMs
  }

  fun cancelOrRollbackRecentEdgeStroke(nowMs: Long = System.currentTimeMillis()) {
    val stateNow = _state.value
    if (activeStrokeStartedFromEdge || stateNow.activeStroke != null) {
      cancelActiveStroke()
      activeStrokeStartedFromEdge = false
      lastCommittedEdgeStrokeId = null
      return
    }
    val recentStrokeId = lastCommittedEdgeStrokeId
    if (recentStrokeId != null && (nowMs - lastCommittedEdgeTimeMs) <= 750L) {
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
        current.copy(
          strokes = nextStrokes,
          undoHistory = nextUndo,
          redoHistory = emptyList(),
        )
      }
    }
  }

  fun startStrokeAtViewPoint(viewPoint: Offset) {
    val current = _state.value
    val canvasPoint = current.viewToCanvas(viewPoint)
    startStrokeAtCanvasPoint(canvasPoint)
  }

  fun startStrokeAtCanvasPoint(point: Offset) {
    val current = _state.value
    val activeTool = current.selectedTool
    val isEraser = activeTool == DrawingTool.ERASER
    val worldThickness = current.effectiveToolWorldThicknessPx(activeTool)
    if (isEraser && current.strokeEraserEnabled) {
      isStrokeErasingGesture = true
      lastStrokeEraserPoint = point
      preStrokeEraseSnapshot = current.strokes
      val eraserRadius = (worldThickness * 0.5f).coerceAtLeast(0.5f)
      _state.update { stateNow ->
        val updatedStrokes =
          StrokeEraseHelper.eraseTouchedStrokes(stateNow.strokes, point, point, eraserRadius)
        stateNow.copy(
          strokes = updatedStrokes,
          activeStroke = null,
          eraserCursorCanvasPosition = point,
        )
      }
      return
    }

    clearEraseTracking()
    if (isEraser) {
      isAreaErasingGesture = true
      preAreaEraseSnapshot = current.strokes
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
    _state.update { stateNow ->
      stateNow.copy(
        activeStroke = stroke,
        eraserCursorCanvasPosition = if (isEraser) point else null,
      )
    }
  }

  fun appendViewPoints(viewPoints: List<Offset>) {
    if (viewPoints.isEmpty()) return
    val snap = _state.value
    val canvasPoints = viewPoints.map { snap.viewToCanvas(it) }
    appendCanvasPoints(canvasPoints)
  }

  fun appendCanvasPoints(newPoints: List<Offset>) {
    if (newPoints.isEmpty()) return
    if (isStrokeErasingGesture) {
      val prevAnchor = lastStrokeEraserPoint ?: newPoints.first()
      val nextCursor = newPoints.last()
      lastStrokeEraserPoint = nextCursor
      _state.update { current ->
        val eraserRadius =
          (current.effectiveToolWorldThicknessPx(DrawingTool.ERASER) * 0.5f).coerceAtLeast(0.5f)
        var remaining = current.strokes
        var segStart = prevAnchor
        for (pt in newPoints) {
          remaining = StrokeEraseHelper.eraseTouchedStrokes(remaining, segStart, pt, eraserRadius)
          segStart = pt
        }
        current.copy(
          strokes = remaining,
          eraserCursorCanvasPosition = nextCursor,
        )
      }
      return
    }

    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      var runningLast = active.points.lastOrNull()
      val safeZoom =
        if (current.zoom.isFinite()) current.zoom.coerceIn(FREE_CANVAS_MIN_ZOOM, FREE_CANVAS_MAX_ZOOM)
        else 1f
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
      val nextCursor = if (active.isEraser) newPoints.last() else null
      if (filtered.isEmpty()) {
        return@update if (active.isEraser) {
          current.copy(eraserCursorCanvasPosition = nextCursor)
        } else {
          current
        }
      }
      current.copy(
        activeStroke = active.copy(points = active.points + filtered),
        eraserCursorCanvasPosition = nextCursor,
      )
    }
  }

  fun finishStroke() {
    if (isStrokeErasingGesture) {
      val preSnapshot = preStrokeEraseSnapshot
      clearEraseTracking()
      activeStrokeStartedFromEdge = false
      lastCommittedEdgeStrokeId = null
      _state.update { current ->
        val deletedAny = preSnapshot != null && current.strokes.size < preSnapshot.size
        current.copy(
          undoHistory =
            if (preSnapshot != null && deletedAny) {
              current.undoHistory + FreeCanvasHistorySnapshot(preSnapshot, current.textItems)
            } else {
              current.undoHistory
            },
          redoHistory = if (deletedAny) emptyList() else current.redoHistory,
          activeStroke = null,
          eraserCursorCanvasPosition = null,
        )
      }
      return
    }

    val preAreaSnapshot = if (isAreaErasingGesture) preAreaEraseSnapshot else null
    val preRefineSnapshot = preRefineStrokesSnapshot
    val insertBeforeId = pendingInsertBeforeStrokeId
    clearEraseTracking()
    val startedFromEdge = activeStrokeStartedFromEdge
    val startedAtMs = activeStrokeStartTimeMs
    activeStrokeStartedFromEdge = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      lastCommittedEdgeStrokeId =
        if (startedFromEdge && (nowMs - startedAtMs) <= 750L) active.id else null
      lastCommittedEdgeTimeMs = nowMs
      val undoBaseStrokes = preAreaSnapshot ?: preRefineSnapshot ?: current.strokes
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
        undoHistory =
          current.undoHistory + FreeCanvasHistorySnapshot(undoBaseStrokes, current.textItems),
        strokes = nextStrokes,
        redoHistory = emptyList(),
        activeStroke = null,
        eraserCursorCanvasPosition = null,
      )
    }
  }

  fun refineActiveStroke(): Boolean {
    var refinedApplied = false
    _state.update { current ->
      if (!current.shapeAutoCorrectionEnabled) return@update current
      val active = current.activeStroke ?: return@update current
      if (active.isEraser) return@update current
      val baseStrokes = preRefineStrokesSnapshot ?: current.strokes
      val contextual =
        ShapeCorrector.refineWithContext(
          rawPoints = active.points,
          existingStrokes = baseStrokes,
          activeTool = active.tool,
          activeColor = active.color,
        ) ?: return@update current
      if (preRefineStrokesSnapshot == null) {
        preRefineStrokesSnapshot = baseStrokes
      }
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
      refinedApplied = true
      val viewportSparkles =
        refined.sparkleAnchors.map { pt ->
          Offset(pt.x * current.zoom + current.panOffset.x, pt.y * current.zoom + current.panOffset.y)
        }
      current.copy(
        strokes = updatedExisting,
        activeStroke =
          active.copy(
            points = refined.points,
            useSharpSegments = refined.useSharpSegments,
            isFilled = refined.isFilled,
            zOrder = targetZ ?: active.zOrder,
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
        snap.eraserCursorCanvasPosition == null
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
  }

  fun undo() {
    clearEraseTracking()
    commitOrClearTextFocus()
    _state.update { current ->
      if (current.undoHistory.isEmpty()) return@update current
      val previousSnap = current.undoHistory.last()
      val redoSnap = FreeCanvasHistorySnapshot(current.strokes, current.textItems)
      current.copy(
        strokes = previousSnap.strokes,
        textItems = previousSnap.textItems,
        selectedTextId = null,
        editingTextId = null,
        undoHistory = current.undoHistory.dropLast(1),
        redoHistory = current.redoHistory + redoSnap,
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
      )
    }
  }

  fun redo() {
    clearEraseTracking()
    commitOrClearTextFocus()
    _state.update { current ->
      if (current.redoHistory.isEmpty()) return@update current
      val restoredSnap = current.redoHistory.last()
      val undoSnap = FreeCanvasHistorySnapshot(current.strokes, current.textItems)
      current.copy(
        strokes = restoredSnap.strokes,
        textItems = restoredSnap.textItems,
        selectedTextId = null,
        editingTextId = null,
        undoHistory = current.undoHistory + undoSnap,
        redoHistory = current.redoHistory.dropLast(1),
        activeStroke = null,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
      )
    }
  }

  fun clearCanvas() {
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update {
      it.copy(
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
      )
    }
  }

  fun resetCanvasSession() {
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    draggingTextPointerView = null
    _state.update {
      it.copy(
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
        selectedTool = DrawingTool.BRUSH,
        brushThicknessPx = it.savedBrushThicknessPx,
        highlightThicknessPx = it.savedHighlightThicknessPx,
        panOffset = Offset.Zero,
        zoom = 1f,
        viewportSize = IntSize.Zero,
        viewportCentered = false,
        panZoomRevision = it.panZoomRevision + 1,
        eraserCursorCanvasPosition = null,
        shapeCorrectionSparkle = null,
        gestureFeedback = null,
        gestureHudMessage = null,
        gestureHudTimestamp = 0L,
      )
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
            prefs.remove(KEY_EXPORT_TREE_URI)
            prefs.remove(KEY_EXPORT_LOCATION_DISPLAY)
          } else {
            prefs[KEY_EXPORT_TREE_URI] = cleanedUri
            prefs[KEY_EXPORT_LOCATION_DISPLAY] = cleanedDisplay
          }
        }
      }
    }
  }

  fun setPreserveCanvasBackground(enabled: Boolean) {
    _state.update { it.copy(preserveCanvasBackground = enabled) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_PRESERVE_CANVAS_BACKGROUND] = enabled }
      }
    }
  }

  fun saveToSlot(slotIndex: Int, customName: String? = null): FreeCanvasSaveSlot? {
    commitOrClearTextFocus()
    var savedResult: FreeCanvasSaveSlot? = null
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false
    val nowMs = System.currentTimeMillis()
    _state.update { current ->
      val snapshotStrokes = current.strokes.map { stroke -> stroke.copy(points = stroke.points.toList()) }
      val snapshotTextItems = current.textItems.filter { it.text.isNotBlank() }
      val targetList = current.saveSlots.toMutableList()
      val resolvedName =
        customName?.trim()?.takeIf { it.isNotEmpty() }
          ?: if (slotIndex in targetList.indices) targetList[slotIndex].name
          else "Slot ${targetList.size + 1}"
      val preserveBg = current.preserveCanvasBackground
      val slotLightBg =
        if (preserveBg) current.lightBackgroundColor else FreeCanvasBackgroundPresets.defaultLightColor
      val slotDarkBg =
        if (preserveBg) current.darkBackgroundColor else FreeCanvasBackgroundPresets.defaultDarkColor
      val slotOverrideBg = if (preserveBg) current.activeBackgroundOverride else null
      val slotDecoration =
        if (preserveBg) current.pageDecoration else FreeCanvasPageDecoration.BLANK
      val slotDecorationType =
        if (preserveBg) current.pageDecorationType else FreeCanvasPageDecorationType.SOLID
      val updatedSlot =
        if (slotIndex in targetList.indices) {
          targetList[slotIndex].copy(
            name = resolvedName,
            strokes = snapshotStrokes,
            textItems = snapshotTextItems,
            lightBackgroundColor = slotLightBg,
            darkBackgroundColor = slotDarkBg,
            activeBackgroundOverride = slotOverrideBg,
            pageDecoration = slotDecoration,
            pageDecorationType = slotDecorationType,
            hasSavedBackground = preserveBg,
            updatedAtMs = nowMs,
          )
        } else {
          FreeCanvasSaveSlot(
            id = nextSaveSlotId++,
            name = resolvedName,
            strokes = snapshotStrokes,
            textItems = snapshotTextItems,
            lightBackgroundColor = slotLightBg,
            darkBackgroundColor = slotDarkBg,
            activeBackgroundOverride = slotOverrideBg,
            pageDecoration = slotDecoration,
            pageDecorationType = slotDecorationType,
            hasSavedBackground = preserveBg,
            updatedAtMs = nowMs,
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
      current.copy(saveSlots = updatedSlotsSnapshot)
    }
    persistSaveSlots(updatedSlotsSnapshot, currentDarkTheme)
    return savedResult
  }

  fun loadFromSlot(slotIndex: Int): FreeCanvasSaveSlot? {
    clearEraseTracking()
    preEditTextSnapshot = null
    preTransformTextSnapshot = null
    var loadedSlot: FreeCanvasSaveSlot? = null
    var persistedLightBg: Color? = null
    var persistedDarkBg: Color? = null
    var persistedOverrideBg: Color? = null
    var persistedOverrideWasApplied = false
    var persistedDecoration: FreeCanvasPageDecoration? = null
    var persistedDecorationType: FreeCanvasPageDecorationType? = null
    _state.update { current ->
      val slot = current.saveSlots.getOrNull(slotIndex) ?: return@update current
      loadedSlot = slot
      val (normalizedStrokes, normalizedTextItems) =
        FreeCanvasDcfCodec.normalizeInterleavedZOrders(
          slot.strokes.map { s -> s.copy(points = s.points.toList()) },
          slot.textItems.map { item ->
            if (item.id >= nextTextId) nextTextId = item.id + 1L
            item
          },
        )
      syncNextZOrderFromContent(normalizedStrokes, normalizedTextItems)
      val loadedStrokes = normalizedStrokes
      val loadedTextItems = normalizedTextItems
      val applySlotBackground = current.preserveCanvasBackground && slot.hasSavedBackground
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
      val centeredPan =
        if (hasViewport) {
          Offset(
            x = current.viewportSize.width / 2f - FREE_CANVAS_WORLD_WIDTH / 2f,
            y = current.viewportSize.height / 2f - FREE_CANVAS_WORLD_HEIGHT / 2f,
          )
        } else {
          Offset.Zero
        }
      current.copy(
        strokes = loadedStrokes,
        textItems = loadedTextItems,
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
        lightBackgroundColor = nextLightBg,
        darkBackgroundColor = nextDarkBg,
        activeBackgroundOverride = nextOverrideBg,
        pageDecoration = nextDecoration,
        pageDecorationType = nextDecorationType,
        panOffset = centeredPan,
        zoom = 1f,
        viewportCentered = hasViewport,
        panZoomRevision = current.panZoomRevision + 1,
      )
    }
    if (persistedOverrideWasApplied) {
      appContext?.let { ctx ->
        scope.launch {
          ctx.freeCanvasDataStore.edit { prefs ->
            persistedLightBg?.let { prefs[KEY_LIGHT_BG_COLOR] = it.toArgb() }
            persistedDarkBg?.let { prefs[KEY_DARK_BG_COLOR] = it.toArgb() }
            val overrideBg = persistedOverrideBg
            if (overrideBg != null) {
              prefs[KEY_BG_OVERRIDE_COLOR] = overrideBg.toArgb()
            } else {
              prefs.remove(KEY_BG_OVERRIDE_COLOR)
            }
            persistedDecoration?.let { prefs[KEY_PAGE_DECORATION] = it.name }
            persistedDecorationType?.let { prefs[KEY_PAGE_DECORATION_TYPE] = it.name }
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
    _state.update { current ->
      if (slotIndex !in current.saveSlots.indices) return@update current
      val mutable = current.saveSlots.toMutableList()
      removedSlot = mutable.removeAt(slotIndex)
      val nextSlots = mutable.toList()
      updatedSlotsSnapshot = nextSlots
      currentDarkTheme = current.isDarkTheme
      current.copy(saveSlots = nextSlots)
    }
    updatedSlotsSnapshot?.let { persistSaveSlots(it, currentDarkTheme) }
    return removedSlot
  }

  fun renameSaveSlot(slotIndex: Int, newName: String) {
    val trimmed = newName.trim()
    val finalName = trimmed.ifEmpty { "Slot ${slotIndex + 1}" }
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

  fun importSaveSlots(
    payloads: List<FreeCanvasDcfSlotPayload>,
    openFirst: Boolean = false,
  ): List<FreeCanvasSaveSlot> {
    if (payloads.isEmpty()) return emptyList()
    var importedResult: List<FreeCanvasSaveSlot> = emptyList()
    var firstImportedIndex = -1
    var updatedSlotsSnapshot: List<FreeCanvasSaveSlot> = emptyList()
    var currentDarkTheme = false

    _state.update { current ->
      val targetList = current.saveSlots.toMutableList()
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
            var candidate = "Slot $candidateIndex"
            while (candidate.lowercase() in usedNames) {
              candidateIndex++
              candidate = "Slot $candidateIndex"
            }
            candidate
          }
        usedNames.add(resolvedName.lowercase())

        val remappedStrokes =
          payload.strokes.map { stroke ->
            stroke.copy(
              id = nextStrokeId++,
              points = stroke.points.toList(),
            )
          }
        val remappedTextItems =
          payload.textItems.map { item -> item.copy(id = nextTextId++) }
        val newSlot =
          payload.toSaveSlot(id = nextSaveSlotId++).copy(
            name = resolvedName,
            strokes = remappedStrokes,
            textItems = remappedTextItems,
            updatedAtMs =
              if (payload.updatedAtMs > 0L) payload.updatedAtMs else System.currentTimeMillis(),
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
      loadFromSlot(firstImportedIndex)
    }
    return importedResult
  }

  fun resetAllSettings() {
    clearEraseTracking()
    _state.update { current ->
      FreeCanvasUiState(
        isDarkTheme = current.isDarkTheme,
        saveSlots = current.saveSlots,
        importedFonts = current.importedFonts,
        strokes = current.strokes,
        textItems = current.textItems,
        selectedTextId = current.selectedTextId,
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
          val savedSlots = prefs[KEY_SAVE_SLOTS_JSON]
          val savedImportedFonts = prefs[KEY_IMPORTED_FONTS_JSON]
          val lastTheme = prefs[KEY_LAST_THEME_IS_DARK]
          prefs.clear()
          if (savedSlots != null) prefs[KEY_SAVE_SLOTS_JSON] = savedSlots
          if (savedImportedFonts != null) prefs[KEY_IMPORTED_FONTS_JSON] = savedImportedFonts
          if (lastTheme != null) prefs[KEY_LAST_THEME_IS_DARK] = lastTheme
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
    when (action) {
      GestureAction.NONE,
      GestureAction.TOGGLE_TOUCH_MODE -> return
      GestureAction.SELECT_BRUSH -> {
        clearEraseTracking()
        _state.update {
          it.copy(activeStroke = null, eraserCursorCanvasPosition = null, selectedTool = DrawingTool.BRUSH)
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
          )
        }
        showHudMessage("Highlighter Selected")
      }
      GestureAction.SELECT_ERASER -> {
        clearEraseTracking()
        _state.update {
          it.copy(activeStroke = null, eraserCursorCanvasPosition = null, selectedTool = DrawingTool.ERASER)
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

  private fun clearEraseTracking() {
    isStrokeErasingGesture = false
    lastStrokeEraserPoint = null
    preStrokeEraseSnapshot = null
    isAreaErasingGesture = false
    preAreaEraseSnapshot = null
    preRefineStrokesSnapshot = null
    pendingInsertBeforeStrokeId = null
  }

  private fun persistThickness(tool: DrawingTool, value: Float) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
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
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_SELECTED_COLOR] = color.toArgb() }
      }
    }
  }

  private fun persistHighlightColor(color: Color) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[KEY_SELECTED_HIGHLIGHT_COLOR] = color.toArgb()
        }
      }
    }
  }

  private fun persistPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_PALETTE_COLORS] = serialized }
      }
    }
  }

  private fun persistHighlightPaletteColors(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_HIGHLIGHT_PALETTE_COLORS] = serialized }
      }
    }
  }

  private fun persistTextPaletteColors(colors: List<Color?>) {
    val serialized = colors.joinToString(",") { color -> color?.toArgb()?.toString() ?: "null" }
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs -> prefs[KEY_TEXT_PALETTE_COLORS] = serialized }
      }
    }
  }

  private fun parseTextPaletteColors(raw: String?): List<Color?>? {
    if (raw.isNullOrBlank()) return null
    val tokens = raw.split(",")
    if (tokens.size != FreeCanvasTextPalette.defaultPaletteColors.size) return null
    return tokens.map { token ->
      val trimmed = token.trim()
      if (trimmed == "null") null else Color(trimmed.toIntOrNull() ?: return null)
    }
  }

  private fun allocateNextZOrderLocked(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
  ): Long {
    syncNextZOrderFromContent(strokes, textItems)
    return nextZOrder++
  }

  private fun syncNextZOrderFromContent(
    strokes: List<DrawingStroke>,
    textItems: List<FreeCanvasTextItem>,
  ) {
    val maxExisting =
      maxOf(
        strokes.maxOfOrNull { it.zOrder } ?: 0L,
        textItems.maxOfOrNull { it.zOrder } ?: 0L,
      )
    if (maxExisting >= nextZOrder) {
      nextZOrder = maxExisting + 1L
    }
  }

  private fun adaptBrushStrokeColors(
    strokes: List<DrawingStroke>,
    fromDark: Boolean,
    toDark: Boolean,
  ): List<DrawingStroke> {
    if (fromDark == toDark || strokes.isEmpty()) return strokes
    return strokes.map { stroke ->
      if (stroke.tool == DrawingTool.BRUSH && !stroke.isEraser) {
        val adapted = adaptStrokeColorForThemeChange(stroke.color, fromDark = fromDark, toDark = toDark)
        if (adapted != stroke.color) stroke.copy(color = adapted) else stroke
      } else {
        stroke
      }
    }
  }

  private fun persistSaveSlots(slots: List<FreeCanvasSaveSlot>, isDarkTheme: Boolean) {
    val serialized = encodeSaveSlotsJson(slots)
    appContext?.let { ctx ->
      scope.launch {
        ctx.freeCanvasDataStore.edit { prefs ->
          prefs[KEY_SAVE_SLOTS_JSON] = serialized
          prefs[KEY_LAST_THEME_IS_DARK] = isDarkTheme
        }
      }
    }
  }

  private fun encodeSaveSlotsJson(slots: List<FreeCanvasSaveSlot>): String {
    val arr = org.json.JSONArray()
    slots.forEach { slot ->
      val obj = org.json.JSONObject()
      obj.put("schemaVersion", DCF_SCHEMA_VERSION)
      obj.put("id", slot.id)
      obj.put("name", slot.name)
      obj.put("lightBg", slot.lightBackgroundColor.toArgb())
      obj.put("darkBg", slot.darkBackgroundColor.toArgb())
      slot.activeBackgroundOverride?.let { obj.put("overrideBg", it.toArgb()) }
      obj.put("decoration", slot.pageDecoration.name)
      obj.put("decorationType", slot.pageDecorationType.name)
      obj.put("hasSavedBg", slot.hasSavedBackground)
      obj.put("updatedAtMs", slot.updatedAtMs)
      val strokesArr = org.json.JSONArray()
      slot.strokes.forEach { stroke ->
        strokesArr.put(FreeCanvasDcfCodec.encodeStrokeToJson(stroke))
      }
      obj.put("strokes", strokesArr)
      val textArr = org.json.JSONArray()
      slot.textItems.forEach { item ->
        textArr.put(FreeCanvasDcfCodec.encodeTextItemToJson(item))
      }
      obj.put("textElements", textArr)
      slot.schemaMetadataJson?.let { rawMeta ->
        runCatching { org.json.JSONObject(rawMeta) }.getOrNull()?.let { meta ->
          val keys = meta.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            obj.put(k, meta.get(k))
          }
        }
      }
      arr.put(obj)
    }
    return arr.toString()
  }

  private fun parseSaveSlotsJson(raw: String?): List<FreeCanvasSaveSlot> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = org.json.JSONArray(raw)
      val result = ArrayList<FreeCanvasSaveSlot>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val slotId = obj.optLong("id", (i + 1).toLong())
        if (slotId >= nextSaveSlotId) nextSaveSlotId = slotId + 1L
        val name = obj.optString("name", "Slot ${i + 1}").ifBlank { "Slot ${i + 1}" }
        val lightBg =
          if (obj.has("lightBg")) Color(obj.getInt("lightBg"))
          else FreeCanvasBackgroundPresets.defaultLightColor
        val darkBg =
          if (obj.has("darkBg")) Color(obj.getInt("darkBg"))
          else FreeCanvasBackgroundPresets.defaultDarkColor
        val overrideBg =
          if (obj.has("overrideBg") && !obj.isNull("overrideBg")) {
            Color(obj.getInt("overrideBg"))
          } else null
        val decoration =
          runCatching {
            FreeCanvasPageDecoration.valueOf(obj.optString("decoration", "BLANK"))
          }.getOrDefault(FreeCanvasPageDecoration.BLANK)
        val decorationType =
          runCatching {
            FreeCanvasPageDecorationType.valueOf(obj.optString("decorationType", "SOLID"))
          }.getOrDefault(FreeCanvasPageDecorationType.SOLID)
        val updatedAtMs = obj.optLong("updatedAtMs", 0L)
        val hasSavedBg = obj.optBoolean("hasSavedBg", true)
        val parsedStrokes =
          FreeCanvasDcfCodec.decodeStrokesArray(obj.optJSONArray("strokes")) { rawStrokeId ->
            if (rawStrokeId >= nextStrokeId) {
              nextStrokeId = rawStrokeId + 1L
            }
            rawStrokeId
          }
        val parsedTextItems =
          FreeCanvasDcfCodec.decodeTextItemsArray(obj.optJSONArray("textElements")) { rawTextId ->
            if (rawTextId >= nextTextId) {
              nextTextId = rawTextId + 1L
            }
            rawTextId
          }
        val (normalizedSlotStrokes, normalizedSlotTexts) =
          FreeCanvasDcfCodec.normalizeInterleavedZOrders(parsedStrokes, parsedTextItems)
        syncNextZOrderFromContent(normalizedSlotStrokes, normalizedSlotTexts)
        val futureMeta = FreeCanvasDcfCodec.extractFutureSchemaMetadata(obj)
        result.add(
          FreeCanvasSaveSlot(
            id = slotId,
            name = name,
            strokes = normalizedSlotStrokes,
            textItems = normalizedSlotTexts,
            lightBackgroundColor = lightBg,
            darkBackgroundColor = darkBg,
            activeBackgroundOverride = overrideBg,
            pageDecoration = decoration,
            pageDecorationType = decorationType,
            hasSavedBackground = hasSavedBg,
            updatedAtMs = updatedAtMs,
            schemaMetadataJson = futureMeta,
          )
        )
      }
      result
    }.getOrDefault(emptyList())
  }

  private fun serializeGestureBindings(bindings: Map<GestureTrigger, GestureAction>): String =
    bindings.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }

  private fun parseFreeCanvasGestureBindings(raw: String?): Map<GestureTrigger, GestureAction>? {
    if (raw.isNullOrBlank()) return null
    val merged = FreeCanvasGestureDefaults.defaultBindings.toMutableMap()
    raw.split(";").forEach { entry ->
      val parts = entry.split("=")
      if (parts.size == 2) {
        val trigger = runCatching { GestureTrigger.valueOf(parts[0]) }.getOrNull()
        val action = runCatching { GestureAction.valueOf(parts[1]) }.getOrNull()
        if (
          trigger != null &&
            action != null &&
            trigger.group != GestureFingerGroup.TWO_FINGERS &&
            action != GestureAction.TOGGLE_TOUCH_MODE
        ) {
          merged[trigger] = action
        }
      }
    }
    return merged
  }

  companion object {
    private val KEY_LIGHT_BG_COLOR = intPreferencesKey("free_canvas_light_bg_color_argb")
    private val KEY_DARK_BG_COLOR = intPreferencesKey("free_canvas_dark_bg_color_argb")
    private val KEY_BG_OVERRIDE_COLOR = intPreferencesKey("free_canvas_bg_override_color_argb")
    private val KEY_PAGE_DECORATION = stringPreferencesKey("free_canvas_page_decoration")
    private val KEY_PAGE_DECORATION_TYPE =
      stringPreferencesKey("free_canvas_page_decoration_type")
    private val KEY_BRUSH_THICKNESS = floatPreferencesKey("free_canvas_brush_thickness_px")
    private val KEY_HIGHLIGHT_THICKNESS =
      floatPreferencesKey("free_canvas_highlight_thickness_px")
    private val KEY_HIGHLIGHT_OPACITY_PERCENT =
      intPreferencesKey("free_canvas_highlight_opacity_percent")
    private val KEY_ERASER_THICKNESS = floatPreferencesKey("free_canvas_eraser_thickness_px")
    private val KEY_RELATIVE_SIZE_SCALING =
      booleanPreferencesKey("free_canvas_relative_size_scaling")
    private val KEY_RELATIVE_BRUSH_SCALING =
      booleanPreferencesKey("free_canvas_relative_brush_scaling")
    private val KEY_RELATIVE_HIGHLIGHT_SCALING =
      booleanPreferencesKey("free_canvas_relative_highlight_scaling")
    private val KEY_RELATIVE_ERASER_SCALING =
      booleanPreferencesKey("free_canvas_relative_eraser_scaling")
    private val KEY_SELECTED_COLOR = intPreferencesKey("free_canvas_selected_color_argb")
    private val KEY_SELECTED_HIGHLIGHT_COLOR =
      intPreferencesKey("free_canvas_selected_highlight_color_argb")
    private val KEY_OVERLAY_DIRECTION = stringPreferencesKey("free_canvas_overlay_direction")
    private val KEY_HORIZONTAL_LTR = booleanPreferencesKey("free_canvas_horizontal_ltr")
    private val KEY_OVERLAY_SIZE = stringPreferencesKey("free_canvas_overlay_size")
    private val KEY_OVERLAY_TRANSPARENCY = stringPreferencesKey("free_canvas_overlay_transparency")
    private val KEY_STROKE_ERASER = booleanPreferencesKey("free_canvas_stroke_eraser_enabled")
    private val KEY_SHAPE_AUTO_CORRECTION =
      booleanPreferencesKey("free_canvas_shape_auto_correction_enabled")
    private val KEY_GESTURE_BINDINGS = stringPreferencesKey("free_canvas_gesture_bindings_v1")
    private val KEY_BETA11_GESTURE_DEFAULTS_MIGRATED =
      booleanPreferencesKey("free_canvas_beta11_gesture_defaults_migrated")
    private val KEY_PALETTE_COLORS = stringPreferencesKey("free_canvas_palette_colors_argb")
    private val KEY_HIGHLIGHT_PALETTE_COLORS =
      stringPreferencesKey("free_canvas_highlight_palette_colors_argb")
    private val KEY_SAVE_SLOTS_JSON = stringPreferencesKey("free_canvas_save_slots_v1")
    private val KEY_LAST_THEME_IS_DARK = booleanPreferencesKey("free_canvas_last_theme_is_dark")
    private val KEY_EXPORT_TREE_URI = stringPreferencesKey("free_canvas_export_tree_uri")
    private val KEY_EXPORT_LOCATION_DISPLAY =
      stringPreferencesKey("free_canvas_export_location_display")
    private val KEY_PRESERVE_CANVAS_BACKGROUND =
      booleanPreferencesKey("free_canvas_preserve_canvas_background")
    private val KEY_TEXT_FONT_SIZE = floatPreferencesKey("free_canvas_text_font_size_world")
    private val KEY_TEXT_COLOR_INDEX = intPreferencesKey("free_canvas_text_color_index")
    private val KEY_TEXT_PALETTE_COLORS = stringPreferencesKey("free_canvas_text_palette_colors_argb")
    private val KEY_TEXT_FONT_OPTION = stringPreferencesKey("free_canvas_text_font_option")
    private val KEY_TEXT_CUSTOM_FONT_ID = stringPreferencesKey("free_canvas_text_custom_font_id")
    private val KEY_IMPORTED_FONTS_JSON = stringPreferencesKey("free_canvas_imported_fonts_v1")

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
