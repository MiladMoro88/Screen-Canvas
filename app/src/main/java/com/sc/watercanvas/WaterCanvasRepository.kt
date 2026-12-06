package com.sc.watercanvas

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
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
import kotlin.random.Random

private val Context.waterCanvasDataStore by preferencesDataStore(name = "water_canvas_prefs")

class WaterCanvasRepository private constructor(private val appContext: Context?) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(WaterCanvasUiState())
  val state: StateFlow<WaterCanvasUiState> = _state.asStateFlow()
  private val initialLoadDeferred = CompletableDeferred<Unit>()
  private var nextStrokeId = 1L

  init {
    val ctx = appContext
    if (ctx == null) {
      initialLoadDeferred.complete(Unit)
    } else {
      scope.launch {
        try {
          val prefs = ctx.waterCanvasDataStore.data.first()
          val storedSeed = prefs[KEY_LEVEL_SEED]
          val resolvedSeed = storedSeed ?: Random.nextLong()
          if (storedSeed == null) {
            ctx.waterCanvasDataStore.edit { mutable -> mutable[KEY_LEVEL_SEED] = resolvedSeed }
          }
          val bgArgb = prefs[KEY_BG_COLOR_ARGB]
          val hasCustomBg = prefs[KEY_HAS_CUSTOM_BG] ?: false
          val deco =
            prefs[KEY_PAGE_DECORATION]?.let { raw ->
              runCatching { FreeCanvasPageDecoration.valueOf(raw) }.getOrNull()
            }
          val decoType =
            prefs[KEY_PAGE_DECORATION_TYPE]?.let { raw ->
              runCatching { FreeCanvasPageDecorationType.valueOf(raw) }.getOrNull()
            }
          val palette =
            prefs[KEY_BRUSH_PALETTE]
              ?.split(",")
              ?.mapNotNull { it.toIntOrNull()?.let(::Color) }
              ?.takeIf { it.size == WaterCanvasBrushPalette.defaultColors.size }
          val selectedSlot =
            prefs[KEY_SELECTED_BRUSH_SLOT]?.coerceIn(0, WaterCanvasBrushPalette.defaultColors.lastIndex)
          val customBrushArgb = prefs[KEY_CUSTOM_BRUSH_ARGB]
          val difficulty = WaterCanvasDifficulty.fromId(prefs[KEY_DIFFICULTY])
          val introSeen = prefs[KEY_INTRO_SEEN] ?: false
          val bgMusicPercent =
            (prefs[KEY_BG_MUSIC_PERCENT] ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT).coerceIn(0, 100)
          val bgMusicPreMute =
            (prefs[KEY_BG_MUSIC_PRE_MUTE_PERCENT] ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT)
              .coerceIn(1, 100)
          val sfxPercent =
            (prefs[KEY_SFX_PERCENT] ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT).coerceIn(0, 100)
          val sfxPreMute =
            (prefs[KEY_SFX_PRE_MUTE_PERCENT] ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT)
              .coerceIn(1, 100)
          val savedLevelNumber = (prefs[KEY_LEVEL_NUMBER] ?: 1).coerceAtLeast(1)
          val savedScore = (prefs[KEY_SCORE] ?: 0).coerceAtLeast(0)

          WaterCanvasAudio.setVolumes(
            musicVolume = bgMusicPercent / 100f,
            sfxVolume = sfxPercent / 100f,
          )

          _state.update { current ->
            val resolvedLevel =
              WaterCanvasLevelGenerator.generateLevel(savedLevelNumber, difficulty, resolvedSeed)
            val resolvedBg =
              if (bgArgb != null) Color(bgArgb)
              else current.canvasBackgroundColor
            current.copy(
              levelNumber = savedLevelNumber,
              score = savedScore,
              levelSeed = resolvedSeed,
              difficulty = difficulty,
              canvasBackgroundColor = resolvedBg,
              hasCustomBackgroundColor = hasCustomBg,
              pageDecoration = deco ?: current.pageDecoration,
              pageDecorationType = decoType ?: current.pageDecorationType,
              brushPaletteColors = palette ?: current.brushPaletteColors,
              selectedBrushSlotIndex = selectedSlot ?: current.selectedBrushSlotIndex,
              customBrushColor = customBrushArgb?.let(::Color),
              introSeen = introSeen,
              backgroundMusicVolumePercent = bgMusicPercent,
              backgroundMusicPreMutePercent = bgMusicPreMute,
              soundEffectsVolumePercent = sfxPercent,
              soundEffectsPreMutePercent = sfxPreMute,
              level = resolvedLevel,
              glass = resolvedLevel.glass,
              particles = resolvedLevel.initialParticles,
            )
          }
        } finally {
          initialLoadDeferred.complete(Unit)
        }
      }
    }
  }

  suspend fun awaitInitialLoad() {
    initialLoadDeferred.await()
  }

  fun updateSystemDarkTheme(isDark: Boolean) {
    _state.update { current ->
      val isDefaultThemeBg =
        current.canvasBackgroundColor == FreeCanvasBackgroundPresets.defaultLightColor ||
          current.canvasBackgroundColor == FreeCanvasBackgroundPresets.defaultDarkColor
      val nextBg =
        if (!current.hasCustomBackgroundColor && isDefaultThemeBg) {
          if (isDark) FreeCanvasBackgroundPresets.defaultDarkColor
          else FreeCanvasBackgroundPresets.defaultLightColor
        } else {
          current.canvasBackgroundColor
        }
      current.copy(isDarkTheme = isDark, canvasBackgroundColor = nextBg)
    }
  }

  fun markIntroSeen() {
    _state.update { it.copy(introSeen = true) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs -> prefs[KEY_INTRO_SEEN] = true }
      }
    }
  }

  fun selectPresetBackgroundColor(color: Color) {
    val argb = color.toArgb()
    _state.update { it.copy(canvasBackgroundColor = color, hasCustomBackgroundColor = false) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_BG_COLOR_ARGB] = argb
          prefs[KEY_HAS_CUSTOM_BG] = false
        }
      }
    }
  }

  fun setCustomBackgroundColor(color: Color) {
    val argb = color.toArgb()
    _state.update { it.copy(canvasBackgroundColor = color, hasCustomBackgroundColor = true) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_BG_COLOR_ARGB] = argb
          prefs[KEY_HAS_CUSTOM_BG] = true
        }
      }
    }
  }

  fun resetCanvasBackgroundColor() {
    val defaultColor =
      if (_state.value.isDarkTheme) FreeCanvasBackgroundPresets.defaultDarkColor
      else FreeCanvasBackgroundPresets.defaultLightColor
    selectPresetBackgroundColor(defaultColor)
  }

  fun setPageDecoration(decoration: FreeCanvasPageDecoration) {
    _state.update { it.copy(pageDecoration = decoration) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs -> prefs[KEY_PAGE_DECORATION] = decoration.name }
      }
    }
  }

  fun setPageDecorationType(decorationType: FreeCanvasPageDecorationType) {
    _state.update { it.copy(pageDecorationType = decorationType) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_PAGE_DECORATION_TYPE] = decorationType.name
        }
      }
    }
  }

  fun selectBrushPaletteSlot(index: Int) {
    _state.update { current ->
      val safeIndex = index.coerceIn(0, current.brushPaletteColors.lastIndex.coerceAtLeast(0))
      current.copy(selectedBrushSlotIndex = safeIndex, customBrushColor = null)
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_SELECTED_BRUSH_SLOT] = _state.value.selectedBrushSlotIndex
          prefs.remove(KEY_CUSTOM_BRUSH_ARGB)
        }
      }
    }
  }

  fun setBrushPaletteSlotColor(index: Int, color: Color) {
    val currentPalette = _state.value.brushPaletteColors
    if (index !in currentPalette.indices) return
    val updatedPalette = currentPalette.toMutableList().apply { this[index] = color }
    _state.update { current ->
      current.copy(
        brushPaletteColors = updatedPalette,
        selectedBrushSlotIndex = index,
        customBrushColor = null,
      )
    }
    persistBrushPalette(updatedPalette)
  }

  fun resetBrushPaletteSlotColor(index: Int) {
    val defaultColor = WaterCanvasBrushPalette.defaultColors.getOrNull(index) ?: return
    setBrushPaletteSlotColor(index, defaultColor)
  }

  fun setCustomBrushColor(color: Color) {
    val argb = color.toArgb()
    _state.update { it.copy(customBrushColor = color) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs -> prefs[KEY_CUSTOM_BRUSH_ARGB] = argb }
      }
    }
  }

  fun resetCustomBrushColor() {
    _state.update { it.copy(customBrushColor = null) }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs -> prefs.remove(KEY_CUSTOM_BRUSH_ARGB) }
      }
    }
  }

  fun setDifficulty(difficulty: WaterCanvasDifficulty) {
    _state.update { current ->
      if (current.difficulty == difficulty) return@update current
      val updatedLevel = WaterCanvasLevelGenerator.rescaleLevelForDifficulty(current.level, difficulty)
      if (current.phase == WaterGamePhase.DRAWING) {
        current.copy(
          difficulty = difficulty,
          level = updatedLevel,
          glass = updatedLevel.glass,
          particles = updatedLevel.initialParticles,
          glassRemovedFromPhysics = false,
        )
      } else {
        current.copy(difficulty = difficulty, level = updatedLevel)
      }
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs -> prefs[KEY_DIFFICULTY] = difficulty.id }
      }
    }
  }

  fun setBackgroundMusicVolumePercent(percent: Int) {
    val clamped = percent.coerceIn(0, 100)
    val nextPreMute =
      if (clamped > 0) clamped else DEFAULT_WATER_SOUND_VOLUME_PERCENT
    _state.update { current ->
      current.copy(
        backgroundMusicVolumePercent = clamped,
        backgroundMusicPreMutePercent = nextPreMute,
      )
    }
    WaterCanvasAudio.setVolumes(
      musicVolume = clamped / 100f,
      sfxVolume = _state.value.soundEffectsVolumeFraction,
    )
    persistAudioSettings(
      bgMusicPercent = clamped,
      bgMusicPreMute = nextPreMute,
      sfxPercent = null,
      sfxPreMute = null,
    )
  }

  fun toggleBackgroundMusicMute() {
    var nextVol = 0
    var nextPreMute = DEFAULT_WATER_SOUND_VOLUME_PERCENT
    _state.update { current ->
      if (current.backgroundMusicVolumePercent > 0) {
        nextVol = 0
        nextPreMute = current.backgroundMusicVolumePercent
      } else {
        nextPreMute =
          current.backgroundMusicPreMutePercent.takeIf { it > 0 }
            ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT
        nextVol = nextPreMute
      }
      current.copy(
        backgroundMusicVolumePercent = nextVol,
        backgroundMusicPreMutePercent = nextPreMute,
      )
    }
    WaterCanvasAudio.setVolumes(
      musicVolume = nextVol / 100f,
      sfxVolume = _state.value.soundEffectsVolumeFraction,
    )
    persistAudioSettings(
      bgMusicPercent = nextVol,
      bgMusicPreMute = nextPreMute,
      sfxPercent = null,
      sfxPreMute = null,
    )
  }

  fun setSoundEffectsVolumePercent(percent: Int) {
    val clamped = percent.coerceIn(0, 100)
    val nextPreMute =
      if (clamped > 0) clamped else DEFAULT_WATER_SOUND_VOLUME_PERCENT
    _state.update { current ->
      current.copy(
        soundEffectsVolumePercent = clamped,
        soundEffectsPreMutePercent = nextPreMute,
      )
    }
    WaterCanvasAudio.setVolumes(
      musicVolume = _state.value.backgroundMusicVolumeFraction,
      sfxVolume = clamped / 100f,
    )
    persistAudioSettings(
      bgMusicPercent = null,
      bgMusicPreMute = null,
      sfxPercent = clamped,
      sfxPreMute = nextPreMute,
    )
  }

  fun toggleSoundEffectsMute() {
    var nextVol = 0
    var nextPreMute = DEFAULT_WATER_SOUND_VOLUME_PERCENT
    _state.update { current ->
      if (current.soundEffectsVolumePercent > 0) {
        nextVol = 0
        nextPreMute = current.soundEffectsVolumePercent
      } else {
        nextPreMute =
          current.soundEffectsPreMutePercent.takeIf { it > 0 }
            ?: DEFAULT_WATER_SOUND_VOLUME_PERCENT
        nextVol = nextPreMute
      }
      current.copy(
        soundEffectsVolumePercent = nextVol,
        soundEffectsPreMutePercent = nextPreMute,
      )
    }
    WaterCanvasAudio.setVolumes(
      musicVolume = _state.value.backgroundMusicVolumeFraction,
      sfxVolume = nextVol / 100f,
    )
    persistAudioSettings(
      bgMusicPercent = null,
      bgMusicPreMute = null,
      sfxPercent = nextVol,
      sfxPreMute = nextPreMute,
    )
  }

  private fun persistAudioSettings(
    bgMusicPercent: Int?,
    bgMusicPreMute: Int?,
    sfxPercent: Int?,
    sfxPreMute: Int?,
  ) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          if (bgMusicPercent != null) prefs[KEY_BG_MUSIC_PERCENT] = bgMusicPercent
          if (bgMusicPreMute != null) prefs[KEY_BG_MUSIC_PRE_MUTE_PERCENT] = bgMusicPreMute
          if (sfxPercent != null) prefs[KEY_SFX_PERCENT] = sfxPercent
          if (sfxPreMute != null) prefs[KEY_SFX_PRE_MUTE_PERCENT] = sfxPreMute
        }
      }
    }
  }

  fun startStroke(worldPt: Vec2) {
    _state.update { current ->
      if (current.phase != WaterGamePhase.DRAWING) return@update current
      if (current.remainingInk <= 2f) return@update current
      val clamped =
        Vec2(
          worldPt.x.coerceIn(12f, WATER_WORLD_WIDTH - 12f),
          worldPt.y.coerceIn(12f, WATER_WORLD_HEIGHT - 12f),
        )
      if (isWaterStrokePointBlocked(clamped, current.level)) return@update current
      val stroke =
        WaterStroke(
          id = nextStrokeId++,
          points = listOf(clamped),
          color = current.activeBrushColor,
        )
      current.copy(activeStroke = stroke)
    }
  }

  fun appendWorldPoint(worldPt: Vec2) {
    _state.update { current ->
      if (current.phase != WaterGamePhase.DRAWING) return@update current
      val active = current.activeStroke ?: return@update current
      val rawClamped =
        Vec2(
          worldPt.x.coerceIn(12f, WATER_WORLD_WIDTH - 12f),
          worldPt.y.coerceIn(12f, WATER_WORLD_HEIGHT - 12f),
        )
      val last = active.points.lastOrNull() ?: return@update current
      val safeTarget =
        if (!isWaterStrokeSegmentBlocked(last, rawClamped, current.level)) {
          rawClamped
        } else {
          // Stop cleanly right outside glass / obstacle boundary without drawing on or across them
          var lo = 0f
          var hi = 1f
          repeat(9) {
            val mid = (lo + hi) * 0.5f
            val probe =
              Vec2(last.x + (rawClamped.x - last.x) * mid, last.y + (rawClamped.y - last.y) * mid)
            if (isWaterStrokeSegmentBlocked(last, probe, current.level)) {
              hi = mid
            } else {
              lo = mid
            }
          }
          if (lo <= 0.01f) return@update current
          Vec2(last.x + (rawClamped.x - last.x) * lo, last.y + (rawClamped.y - last.y) * lo)
        }
      val segLen = last.distanceTo(safeTarget)
      if (segLen < 6f) return@update current

      val budgetLeft = (current.inkLimit - current.committedInkUsed - active.arcLength).coerceAtLeast(0f)
      if (budgetLeft <= 0.5f) return@update current

      val nextPoint =
        if (segLen <= budgetLeft) {
          safeTarget
        } else {
          val ratio = budgetLeft / segLen
          Vec2(last.x + (safeTarget.x - last.x) * ratio, last.y + (safeTarget.y - last.y) * ratio)
        }
      if (isWaterStrokeSegmentBlocked(last, nextPoint, current.level)) return@update current
      current.copy(activeStroke = active.copy(points = active.points + nextPoint))
    }
  }

  fun finishStroke() {
    _state.update { current ->
      val active = current.activeStroke ?: return@update current
      if (active.points.size < 2 || active.arcLength < 8f) {
        return@update current.copy(activeStroke = null)
      }
      current.copy(
        undoHistory = current.undoHistory + listOf(current.strokes),
        strokes = current.strokes + active,
        redoHistory = emptyList(),
        activeStroke = null,
      )
    }
  }

  fun cancelActiveStroke() {
    _state.update { it.copy(activeStroke = null) }
  }

  fun undo() {
    _state.update { current ->
      if (current.phase != WaterGamePhase.DRAWING || current.undoHistory.isEmpty()) {
        return@update current
      }
      val previous = current.undoHistory.last()
      current.copy(
        strokes = previous,
        undoHistory = current.undoHistory.dropLast(1),
        redoHistory = current.redoHistory + listOf(current.strokes),
        activeStroke = null,
      )
    }
  }

  fun redo() {
    _state.update { current ->
      if (current.phase != WaterGamePhase.DRAWING || current.redoHistory.isEmpty()) {
        return@update current
      }
      val restored = current.redoHistory.last()
      current.copy(
        strokes = restored,
        undoHistory = current.undoHistory + listOf(current.strokes),
        redoHistory = current.redoHistory.dropLast(1),
        activeStroke = null,
      )
    }
  }

  fun proceedSimulation() {
    _state.update { current ->
      if (!current.canProceed) return@update current
      current.copy(
        phase = WaterGamePhase.SIMULATING,
        activeStroke = null,
        glass = current.level.glass,
        particles = current.level.initialParticles,
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = current.difficulty.glassDisappearsOnProceed,
      )
    }
  }

  fun tickPhysics(dtSec: Float) {
    var earnedScoreToPersist: Int? = null
    var levelToPersist: Int? = null
    _state.update { current ->
      if (current.phase != WaterGamePhase.SIMULATING) return@update current
      val stepped = WaterCanvasPhysics.stepSimulation(current, dtSec)
      val nextScoreEarned =
        if (stepped.nextPhase == WaterGamePhase.WON) {
          val captured =
            stepped.particles.count {
              isParticleCaptured(
                wp = it,
                glass = stepped.glass,
                targetBox = current.level.targetBox,
                difficulty = current.difficulty,
                glassRemovedFromPhysics = current.glassRemovedFromPhysics,
              )
            }
          val frac =
            if (stepped.particles.isEmpty()) 0f
            else captured.toFloat() / stepped.particles.size.toFloat()
          WaterCanvasPhysics.computeScoreEarned(
            levelNumber = current.levelNumber,
            difficulty = current.difficulty,
            inkUsed = current.committedInkUsed,
            inkLimit = current.inkLimit,
            capturedFraction = frac,
          )
        } else {
          current.lastLevelScoreEarned
        }
      val updatedScore =
        if (stepped.nextPhase == WaterGamePhase.WON) current.score + nextScoreEarned
        else current.score
      if (stepped.nextPhase == WaterGamePhase.WON) {
        earnedScoreToPersist = updatedScore
        levelToPersist = current.levelNumber
      }
      current.copy(
        glass = stepped.glass,
        particles = stepped.particles,
        simulationElapsedSec = stepped.nextElapsedSec,
        settledSimFrames = stepped.nextSettledFrames,
        impossibleLossFrames = stepped.nextImpossibleLossFrames,
        phase = stepped.nextPhase,
        lastLevelScoreEarned = nextScoreEarned,
        score = updatedScore,
      )
    }
    val persistedScore = earnedScoreToPersist
    val persistedLevel = levelToPersist
    if (persistedScore != null && persistedLevel != null) {
      persistProgress(levelNumber = persistedLevel, score = persistedScore)
    }
  }

  fun retryKeepLines() {
    _state.update { current ->
      current.copy(
        phase = WaterGamePhase.DRAWING,
        activeStroke = null,
        glass = current.level.glass,
        particles = current.level.initialParticles,
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = false,
      )
    }
  }

  fun retryClearLines() {
    _state.update { current ->
      current.copy(
        phase = WaterGamePhase.DRAWING,
        strokes = emptyList(),
        activeStroke = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        glass = current.level.glass,
        particles = current.level.initialParticles,
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = false,
      )
    }
  }

  fun nextLevel() {
    var persistedLevel = 1
    var persistedScore = 0
    _state.update { current ->
      val nextNum = current.levelNumber + 1
      persistedLevel = nextNum
      persistedScore = current.score
      val generated =
        WaterCanvasLevelGenerator.generateLevel(nextNum, current.difficulty, current.levelSeed)
      current.copy(
        levelNumber = nextNum,
        lastLevelScoreEarned = 0,
        phase = WaterGamePhase.DRAWING,
        level = generated,
        glass = generated.glass,
        particles = generated.initialParticles,
        strokes = emptyList(),
        activeStroke = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = false,
      )
    }
    persistProgress(levelNumber = persistedLevel, score = persistedScore)
  }

  fun resetDrawingOrSimulation() {
    retryClearLines()
  }

  fun forgetAndResetProgress() {
    val previousSeed = _state.value.levelSeed
    var nextSeed = Random.nextLong()
    while (nextSeed == previousSeed) {
      nextSeed = Random.nextLong()
    }
    _state.update { current ->
      val generated = WaterCanvasLevelGenerator.generateLevel(1, current.difficulty, nextSeed)
      current.copy(
        levelNumber = 1,
        levelSeed = nextSeed,
        score = 0,
        lastLevelScoreEarned = 0,
        introSeen = false,
        phase = WaterGamePhase.DRAWING,
        level = generated,
        glass = generated.glass,
        particles = generated.initialParticles,
        strokes = emptyList(),
        activeStroke = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = false,
      )
    }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs.remove(KEY_INTRO_SEEN)
          prefs[KEY_LEVEL_SEED] = nextSeed
          prefs[KEY_LEVEL_NUMBER] = 1
          prefs[KEY_SCORE] = 0
        }
      }
    }
  }

  fun resetSessionToLevelOne() {
    _state.update { current ->
      val generated =
        WaterCanvasLevelGenerator.generateLevel(1, current.difficulty, current.levelSeed)
      current.copy(
        levelNumber = 1,
        score = 0,
        lastLevelScoreEarned = 0,
        phase = WaterGamePhase.DRAWING,
        level = generated,
        glass = generated.glass,
        particles = generated.initialParticles,
        strokes = emptyList(),
        activeStroke = null,
        undoHistory = emptyList(),
        redoHistory = emptyList(),
        simulationElapsedSec = 0f,
        settledSimFrames = 0,
        impossibleLossFrames = 0,
        glassRemovedFromPhysics = false,
      )
    }
    persistProgress(levelNumber = 1, score = 0)
  }

  private fun persistProgress(levelNumber: Int, score: Int) {
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_LEVEL_NUMBER] = levelNumber.coerceAtLeast(1)
          prefs[KEY_SCORE] = score.coerceAtLeast(0)
        }
      }
    }
  }

  private fun persistBrushPalette(colors: List<Color>) {
    val serialized = colors.joinToString(",") { it.toArgb().toString() }
    appContext?.let { ctx ->
      scope.launch {
        ctx.waterCanvasDataStore.edit { prefs ->
          prefs[KEY_BRUSH_PALETTE] = serialized
          prefs[KEY_SELECTED_BRUSH_SLOT] = _state.value.selectedBrushSlotIndex
          prefs.remove(KEY_CUSTOM_BRUSH_ARGB)
        }
      }
    }
  }

  companion object {
    private val KEY_BG_COLOR_ARGB = intPreferencesKey("water_bg_color_argb")
    private val KEY_HAS_CUSTOM_BG = booleanPreferencesKey("water_has_custom_bg")
    private val KEY_PAGE_DECORATION = stringPreferencesKey("water_page_decoration")
    private val KEY_PAGE_DECORATION_TYPE = stringPreferencesKey("water_page_decoration_type")
    private val KEY_BRUSH_PALETTE = stringPreferencesKey("water_brush_palette")
    private val KEY_SELECTED_BRUSH_SLOT = intPreferencesKey("water_selected_brush_slot")
    private val KEY_CUSTOM_BRUSH_ARGB = intPreferencesKey("water_custom_brush_argb")
    private val KEY_DIFFICULTY = stringPreferencesKey("water_difficulty")
    private val KEY_INTRO_SEEN = booleanPreferencesKey("water_intro_seen")
    private val KEY_LEVEL_SEED = longPreferencesKey("water_level_seed")
    private val KEY_LEVEL_NUMBER = intPreferencesKey("water_level_number")
    private val KEY_SCORE = intPreferencesKey("water_score")
    private val KEY_BG_MUSIC_PERCENT = intPreferencesKey("water_bg_music_percent")
    private val KEY_BG_MUSIC_PRE_MUTE_PERCENT = intPreferencesKey("water_bg_music_pre_mute_percent")
    private val KEY_SFX_PERCENT = intPreferencesKey("water_sfx_percent")
    private val KEY_SFX_PRE_MUTE_PERCENT = intPreferencesKey("water_sfx_pre_mute_percent")

    @Volatile private var instance: WaterCanvasRepository? = null

    fun getInstance(context: Context): WaterCanvasRepository {
      return instance
        ?: synchronized(this) {
          instance ?: WaterCanvasRepository(context.applicationContext).also { instance = it }
        }
    }

    fun createForTesting(): WaterCanvasRepository = WaterCanvasRepository(null)
  }
}
