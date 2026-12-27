package com.sc.watercanvas

import androidx.compose.ui.graphics.Color
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

const val WATER_WORLD_WIDTH = 1000f
const val WATER_WORLD_HEIGHT = 1600f
const val WATER_STROKE_WIDTH_WORLD = 20f
const val WATER_STROKE_HALF_WIDTH = 10f
const val WATER_OBSTACLE_HALF_WIDTH = 14f
const val WATER_GLASS_WALL_HALF_T = 7f
const val WATER_PARTICLE_RADIUS = 9f
const val WATER_PARTICLE_COUNT = 62
const val DEFAULT_WATER_LEVEL_SEED = 7919L
const val DEFAULT_WATER_SOUND_VOLUME_PERCENT = 50
const val BASE_FIXED_WATER_INK = 550f

enum class WaterCanvasDifficulty(
  val id: String,
  val inkMultiplier: Float,
  val boxWidthScale: Float,
  val scoreMultiplier: Float,
  val winThreshold: Float,
  val glassDisappearsOnProceed: Boolean,
  val excludeGlassParticles: Boolean,
) {
  EASY(
    id = "easy",
    inkMultiplier = 4.0f,
    boxWidthScale = 1.16f,
    scoreMultiplier = 0.85f,
    winThreshold = 0.70f,
    glassDisappearsOnProceed = true,
    excludeGlassParticles = false,
  ),
  MEDIUM(
    id = "medium",
    inkMultiplier = 2.0f,
    boxWidthScale = 1.0f,
    scoreMultiplier = 1.0f,
    winThreshold = 0.80f,
    glassDisappearsOnProceed = true,
    excludeGlassParticles = false,
  ),
  HARD(
    id = "hard",
    inkMultiplier = 1.0f,
    boxWidthScale = 0.86f,
    scoreMultiplier = 1.30f,
    winThreshold = 0.80f,
    glassDisappearsOnProceed = true,
    excludeGlassParticles = false,
  ),
  EXTREME(
    id = "extreme",
    inkMultiplier = 1.0f,
    boxWidthScale = 0.84f,
    scoreMultiplier = 1.55f,
    winThreshold = 0.85f,
    glassDisappearsOnProceed = false,
    excludeGlassParticles = false,
  ),
  IMPOSSIBLE(
    id = "impossible",
    inkMultiplier = 1.0f,
    boxWidthScale = 0.80f,
    scoreMultiplier = 1.85f,
    winThreshold = 0.90f,
    glassDisappearsOnProceed = false,
    excludeGlassParticles = true,
  );

  companion object {
    fun fromId(raw: String?): WaterCanvasDifficulty {
      if (raw.equals("normal", ignoreCase = true)) return MEDIUM
      return entries.firstOrNull {
        it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
      } ?: MEDIUM
    }
  }
}

data class Vec2(val x: Float, val y: Float) {
  operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)

  operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)

  operator fun times(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)

  fun dot(other: Vec2): Float = x * other.x + y * other.y

  fun cross(other: Vec2): Float = x * other.y - y * other.x

  fun lengthSq(): Float = x * x + y * y

  fun length(): Float = hypot(x, y)

  fun normalized(): Vec2 {
    val len = length()
    return if (len > 1e-6f) Vec2(x / len, y / len) else Vec2(0f, -1f)
  }

  fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)
}

data class SegmentObstacle(
  val a: Vec2,
  val b: Vec2,
  val halfWidth: Float = WATER_OBSTACLE_HALF_WIDTH,
)

data class CircleObstacle(
  val center: Vec2,
  val radius: Float,
)

data class CurvedObstacle(
  val points: List<Vec2>,
  val halfWidth: Float = WATER_OBSTACLE_HALF_WIDTH,
) {
  fun segments(): List<SegmentObstacle> {
    if (points.size < 2) return emptyList()
    val segs = ArrayList<SegmentObstacle>(points.size - 1)
    for (i in 0 until points.lastIndex) {
      segs.add(SegmentObstacle(points[i], points[i + 1], halfWidth))
    }
    return segs
  }
}

fun computeTargetCatchBoxHeight(
  width: Float,
  wallHalfWidth: Float = 10f,
): Float {
  // Reference interior area keeps all 62 water particles cleanly contained below the top rim
  // even when narrow widths (e.g. Hard/Extreme/Impossible 132..152 px) are generated.
  val referenceInteriorArea = 178f * 144f // 25,632 px^2
  val interiorWidth = (width - wallHalfWidth * 2f).coerceAtLeast(60f)
  val requiredInteriorHeight = referenceInteriorArea / interiorWidth
  return (requiredInteriorHeight + wallHalfWidth).coerceIn(148f, 260f)
}

data class TargetCatchBox(
  val centerX: Float,
  val bottomY: Float,
  val width: Float,
  val height: Float = computeTargetCatchBoxHeight(width),
  val wallHalfWidth: Float = 10f,
  val baseCenterX: Float = centerX,
  val oscillationAmplitude: Float = 0f,
  val oscillationSpeedRadPerSec: Float = 0f,
  val oscillationPhaseRad: Float = 0f,
  val baseOscillationAmplitude: Float = oscillationAmplitude,
  val baseOscillationSpeedRadPerSec: Float = oscillationSpeedRadPerSec,
) {
  val left: Float
    get() = centerX - width * 0.5f

  val right: Float
    get() = centerX + width * 0.5f

  val top: Float
    get() = bottomY - height

  val interiorLeft: Float
    get() = left + wallHalfWidth

  val interiorRight: Float
    get() = right - wallHalfWidth

  val interiorTop: Float
    get() = top + 4f

  val interiorBottom: Float
    get() = bottomY - wallHalfWidth

  val isMoving: Boolean
    get() = oscillationAmplitude > 0.5f && oscillationSpeedRadPerSec > 0.01f

  val sweptMinX: Float
    get() = (baseCenterX - oscillationAmplitude).coerceAtLeast(width * 0.5f + 20f)

  val sweptMaxX: Float
    get() =
      (baseCenterX + oscillationAmplitude).coerceAtMost(WATER_WORLD_WIDTH - width * 0.5f - 20f)

  fun wallSegments(): List<SegmentObstacle> {
    val l = left
    val r = right
    val t = top
    val b = bottomY
    return listOf(
      SegmentObstacle(Vec2(l, t), Vec2(l, b), wallHalfWidth),
      SegmentObstacle(Vec2(l, b), Vec2(r, b), wallHalfWidth),
      SegmentObstacle(Vec2(r, b), Vec2(r, t), wallHalfWidth),
    )
  }

  fun containsParticleCenter(x: Float, y: Float): Boolean =
    x in (left + 2f)..(right - 2f) && y in (top + 4f)..(bottomY - 2f)
}

data class GlassBody(
  val cx: Float,
  val cy: Float,
  val vx: Float = 0f,
  val vy: Float = 0f,
  val angleRad: Float = 0f,
  val omega: Float = 0f,
  val topWidth: Float = 152f,
  val bottomWidth: Float = 106f,
  val height: Float = 156f,
) {
  val width: Float
    get() = max(topWidth, bottomWidth)

  val topHalfW: Float
    get() = topWidth * 0.5f

  val bottomHalfW: Float
    get() = bottomWidth * 0.5f

  val halfW: Float
    get() = width * 0.5f

  val halfH: Float
    get() = height * 0.5f

  fun localToWorld(lx: Float, ly: Float): Vec2 {
    val c = cos(angleRad)
    val s = sin(angleRad)
    return Vec2(cx + lx * c - ly * s, cy + lx * s + ly * c)
  }

  fun worldToLocal(wx: Float, wy: Float): Vec2 {
    val dx = wx - cx
    val dy = wy - cy
    val c = cos(angleRad)
    val s = sin(angleRad)
    return Vec2(dx * c + dy * s, -dx * s + dy * c)
  }

  fun containsWorldPoint(
    wx: Float,
    wy: Float,
    margin: Float = WATER_GLASS_WALL_HALF_T + 2f,
  ): Boolean {
    val local = worldToLocal(wx, wy)
    if (local.y < -halfH - 2f || local.y > halfH + margin) return false
    val tFromBottom = ((halfH - local.y) / height.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val wallHalfAtY = bottomHalfW + (topHalfW - bottomHalfW) * tFromBottom
    return abs(local.x) <= wallHalfAtY + margin
  }

  fun blocksStrokePoint(
    pt: Vec2,
    brushHalfWidth: Float = WATER_STROKE_HALF_WIDTH,
  ): Boolean {
    val pad = brushHalfWidth + WATER_GLASS_WALL_HALF_T + 4f
    val local = worldToLocal(pt.x, pt.y)
    if (local.y in (-halfH - pad)..(halfH + pad)) {
      val tFromBottom = ((halfH - local.y) / height.coerceAtLeast(1f)).coerceIn(0f, 1f)
      val wallHalfAtY = bottomHalfW + (topHalfW - bottomHalfW) * tFromBottom
      if (abs(local.x) <= wallHalfAtY + pad) {
        return true
      }
    }
    return worldWallSegments().any { (a, b) ->
      pointToSegmentDistance(pt, a, b) < pad
    }
  }

  fun worldWallSegments(): List<Pair<Vec2, Vec2>> {
    val tl = localToWorld(-topHalfW, -halfH)
    val bl = localToWorld(-bottomHalfW, halfH)
    val br = localToWorld(bottomHalfW, halfH)
    val tr = localToWorld(topHalfW, -halfH)
    return listOf(
      tl to bl,
      bl to br,
      br to tr,
    )
  }
}

data class WaterParticle(
  val x: Float,
  val y: Float,
  val vx: Float = 0f,
  val vy: Float = 0f,
  val isLost: Boolean = false,
)

data class WaterStroke(
  val id: Long,
  val points: List<Vec2>,
  val color: Color,
  val strokeWidthWorld: Float = WATER_STROKE_WIDTH_WORLD,
) {
  val arcLength: Float
    get() = computePolylineLength(points)
}

fun computePolylineLength(points: List<Vec2>): Float {
  if (points.size < 2) return 0f
  var sum = 0f
  for (i in 0 until points.lastIndex) {
    sum += points[i].distanceTo(points[i + 1])
  }
  return sum
}

data class WaterCanvasLevel(
  val levelNumber: Int,
  val baseBoxWidth: Float,
  val glass: GlassBody,
  val initialParticles: List<WaterParticle>,
  val obstacles: List<SegmentObstacle>,
  val targetBox: TargetCatchBox,
  val algorithmicBaseInk: Float,
  val inkLimit: Float,
  val curvedObstacles: List<CurvedObstacle> = emptyList(),
  val circles: List<CircleObstacle> = emptyList(),
)

enum class WaterGamePhase {
  DRAWING,
  SIMULATING,
  WON,
  LOST,
}

object WaterCanvasBrushPalette {
  val defaultColors: List<Color> =
    listOf(
      Color(0xFF2563EB),
      Color(0xFF0D9488),
      Color(0xFFE11D48),
      Color(0xFFF59E0B),
      Color(0xFF7C3AED),
    )

  val defaultColor: Color = defaultColors.first()
}

data class WaterCanvasUiState(
  val levelNumber: Int = 1,
  val levelSeed: Long = DEFAULT_WATER_LEVEL_SEED,
  val score: Int = 0,
  val lastLevelScoreEarned: Int = 0,
  val difficulty: WaterCanvasDifficulty = WaterCanvasDifficulty.MEDIUM,
  val phase: WaterGamePhase = WaterGamePhase.DRAWING,
  val canvasBackgroundColor: Color = FreeCanvasBackgroundPresets.defaultLightColor,
  val hasCustomBackgroundColor: Boolean = false,
  val isDarkTheme: Boolean = false,
  val pageDecoration: FreeCanvasPageDecoration = FreeCanvasPageDecoration.SMALL_GRID,
  val pageDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  val brushPaletteColors: List<Color> = WaterCanvasBrushPalette.defaultColors,
  val selectedBrushSlotIndex: Int = 0,
  val customBrushColor: Color? = null,
  val introSeen: Boolean = false,
  val level: WaterCanvasLevel =
    WaterCanvasLevelGenerator.generateLevel(1, WaterCanvasDifficulty.MEDIUM, levelSeed),
  val glass: GlassBody = level.glass,
  val targetBox: TargetCatchBox = level.targetBox,
  val particles: List<WaterParticle> = level.initialParticles,
  val strokes: List<WaterStroke> = emptyList(),
  val activeStroke: WaterStroke? = null,
  val undoHistory: List<List<WaterStroke>> = emptyList(),
  val redoHistory: List<List<WaterStroke>> = emptyList(),
  val simulationElapsedSec: Float = 0f,
  val settledSimFrames: Int = 0,
  val impossibleLossFrames: Int = 0,
  val glassRemovedFromPhysics: Boolean = false,
  val backgroundMusicVolumePercent: Int = DEFAULT_WATER_SOUND_VOLUME_PERCENT,
  val backgroundMusicPreMutePercent: Int = DEFAULT_WATER_SOUND_VOLUME_PERCENT,
  val soundEffectsVolumePercent: Int = DEFAULT_WATER_SOUND_VOLUME_PERCENT,
  val soundEffectsPreMutePercent: Int = DEFAULT_WATER_SOUND_VOLUME_PERCENT,
) {
  val isBackgroundMusicMuted: Boolean
    get() = backgroundMusicVolumePercent <= 0

  val isSoundEffectsMuted: Boolean
    get() = soundEffectsVolumePercent <= 0

  val backgroundMusicVolumeFraction: Float
    get() = (backgroundMusicVolumePercent.coerceIn(0, 100) / 100f)

  val soundEffectsVolumeFraction: Float
    get() = (soundEffectsVolumePercent.coerceIn(0, 100) / 100f)

  val activeBrushColor: Color
    get() =
      customBrushColor
        ?: brushPaletteColors.getOrElse(selectedBrushSlotIndex) { WaterCanvasBrushPalette.defaultColor }

  val committedInkUsed: Float
    get() = strokes.fold(0f) { acc, s -> acc + s.arcLength }

  val totalInkUsed: Float
    get() = committedInkUsed + (activeStroke?.arcLength ?: 0f)

  val inkLimit: Float
    get() = level.inkLimit.coerceAtLeast(1f)

  val remainingInk: Float
    get() = (inkLimit - totalInkUsed).coerceAtLeast(0f)

  val remainingInkFraction: Float
    get() = (remainingInk / inkLimit).coerceIn(0f, 1f)

  val canProceed: Boolean
    get() =
      phase == WaterGamePhase.DRAWING &&
        activeStroke == null &&
        strokes.any { it.points.size >= 2 && it.arcLength >= 8f }

  val canUndo: Boolean
    get() = phase == WaterGamePhase.DRAWING && undoHistory.isNotEmpty()

  val canRedo: Boolean
    get() = phase == WaterGamePhase.DRAWING && redoHistory.isNotEmpty()

  val canReset: Boolean
    get() =
      phase == WaterGamePhase.SIMULATING ||
        (phase == WaterGamePhase.DRAWING && (strokes.isNotEmpty() || activeStroke != null))

  val capturedParticleCount: Int
    get() =
      particles.count {
        isParticleCaptured(
          wp = it,
          glass = glass,
          targetBox = targetBox,
          difficulty = difficulty,
          glassRemovedFromPhysics = glassRemovedFromPhysics,
        )
      }

  val capturedFraction: Float
    get() =
      if (particles.isEmpty()) 0f
      else capturedParticleCount.toFloat() / particles.size.toFloat()
}

internal fun isParticleCaptured(
  wp: WaterParticle,
  glass: GlassBody,
  targetBox: TargetCatchBox,
  difficulty: WaterCanvasDifficulty,
  glassRemovedFromPhysics: Boolean,
): Boolean {
  if (wp.isLost) return false
  if (!targetBox.containsParticleCenter(wp.x, wp.y)) return false
  if (difficulty.excludeGlassParticles && !glassRemovedFromPhysics && glass.containsWorldPoint(wp.x, wp.y)) {
    return false
  }
  return true
}

internal fun isWaterStrokePointBlocked(
  pt: Vec2,
  level: WaterCanvasLevel,
  brushHalfWidth: Float = WATER_STROKE_HALF_WIDTH,
): Boolean {
  if (level.glass.blocksStrokePoint(pt, brushHalfWidth)) return true
  for (obs in level.obstacles) {
    if (pointToSegmentDistance(pt, obs.a, obs.b) < obs.halfWidth + brushHalfWidth + 3f) {
      return true
    }
  }
  for (curve in level.curvedObstacles) {
    val pts = curve.points
    for (i in 0 until pts.lastIndex) {
      if (pointToSegmentDistance(pt, pts[i], pts[i + 1]) < curve.halfWidth + brushHalfWidth + 3f) {
        return true
      }
    }
  }
  for (circle in level.circles) {
    if (pt.distanceTo(circle.center) < circle.radius + brushHalfWidth + 3f) {
      return true
    }
  }
  return false
}

internal fun isWaterStrokeSegmentBlocked(
  from: Vec2,
  to: Vec2,
  level: WaterCanvasLevel,
  brushHalfWidth: Float = WATER_STROKE_HALF_WIDTH,
): Boolean {
  if (isWaterStrokePointBlocked(from, level, brushHalfWidth) ||
    isWaterStrokePointBlocked(to, level, brushHalfWidth)
  ) {
    return true
  }
  val glassPad = brushHalfWidth + WATER_GLASS_WALL_HALF_T + 4f
  for ((gA, gB) in level.glass.worldWallSegments()) {
    if (segmentToSegmentDistance(from, to, gA, gB) < glassPad) {
      return true
    }
  }
  for (obs in level.obstacles) {
    if (segmentToSegmentDistance(from, to, obs.a, obs.b) < obs.halfWidth + brushHalfWidth + 3f) {
      return true
    }
  }
  for (curve in level.curvedObstacles) {
    val pts = curve.points
    for (i in 0 until pts.lastIndex) {
      if (segmentToSegmentDistance(from, to, pts[i], pts[i + 1]) < curve.halfWidth + brushHalfWidth + 3f) {
        return true
      }
    }
  }
  for (circle in level.circles) {
    if (pointToSegmentDistance(circle.center, from, to) < circle.radius + brushHalfWidth + 3f) {
      return true
    }
  }
  // Subdivide fast drags to ensure segments never tunnel through the interior of the cup
  val steps = ((from.distanceTo(to) / 14f).toInt()).coerceIn(1, 24)
  for (s in 1 until steps) {
    val t = s.toFloat() / steps.toFloat()
    val probe = Vec2(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
    if (isWaterStrokePointBlocked(probe, level, brushHalfWidth)) {
      return true
    }
  }
  return false
}
