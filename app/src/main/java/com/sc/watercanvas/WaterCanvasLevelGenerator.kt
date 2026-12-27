package com.sc.watercanvas

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

object WaterCanvasLevelGenerator {

  internal const val MOVING_BOX_FIRST_GROUP_LEVEL = 46
  internal const val MOVING_BOX_SECOND_GROUP_LEVEL = 56
  internal const val MIN_OBSTACLE_AIR_GAP_HIGH = 74f
  internal const val MIN_OBSTACLE_AIR_GAP_MED = 84f
  internal const val MIN_OBSTACLE_AIR_GAP_LOW = 98f
  internal const val MIN_CIRCLE_TO_SEG_AIR_GAP = 72f
  internal const val MIN_CIRCLE_TO_CIRCLE_AIR_GAP = 84f

  internal data class ProceduralLayout(
    val obstacles: List<SegmentObstacle>,
    val curvedObstacles: List<CurvedObstacle>,
    val circles: List<CircleObstacle>,
  )

  internal fun resolveOscillationForDifficulty(
    levelNumber: Int,
    baseAmplitude: Float,
    baseSpeedRadPerSec: Float,
    difficulty: WaterCanvasDifficulty,
  ): Pair<Float, Float> {
    if (baseAmplitude <= 0f || baseSpeedRadPerSec <= 0f) return 0f to 0f
    return when (difficulty) {
      WaterCanvasDifficulty.EASY -> 0f to 0f
      WaterCanvasDifficulty.MEDIUM -> {
        if (levelNumber < MOVING_BOX_SECOND_GROUP_LEVEL) {
          0f to 0f
        } else {
          val slowSmallAmp = (baseAmplitude * 0.42f).coerceIn(36f, 60f)
          val slowSpeed = (baseSpeedRadPerSec * 0.45f).coerceIn(0.45f, 0.78f)
          slowSmallAmp to slowSpeed
        }
      }
      WaterCanvasDifficulty.HARD,
      WaterCanvasDifficulty.EXTREME,
      WaterCanvasDifficulty.IMPOSSIBLE -> baseAmplitude to baseSpeedRadPerSec
    }
  }

  fun generateLevel(
    levelNumber: Int,
    difficulty: WaterCanvasDifficulty,
    levelSeed: Long = DEFAULT_WATER_LEVEL_SEED,
  ): WaterCanvasLevel {
    val safeLevel = levelNumber.coerceAtLeast(1)
    val rng = Random((levelSeed * 6364136223846793005L) xor (safeLevel.toLong() * 1009L + 7919L))

    val boxWidthBase = (208f - (safeLevel - 1).coerceAtMost(14) * 4.0f).coerceIn(152f, 208f)
    val scaledBoxWidth = (boxWidthBase * difficulty.boxWidthScale).coerceIn(132f, 244f)
    val scaledBoxHeight = computeTargetCatchBoxHeight(scaledBoxWidth)
    val boxBottomY = 1520f

    val glassTopWidth = 152f
    val glassBottomWidth = 106f
    val glassHeight = 156f
    val glassCy = if (safeLevel == 1) 235f else rng.nextInt(195, 290).toFloat()

    // Raw oscillating catch box profile (group 1: L46..55, intensified group 2: L56+)
    val (rawOscAmp, rawOscSpeed) =
      when {
        safeLevel >= MOVING_BOX_SECOND_GROUP_LEVEL ->
          (100f + rng.nextFloat() * 44f) to (1.42f + rng.nextFloat() * 0.40f)
        safeLevel >= MOVING_BOX_FIRST_GROUP_LEVEL ->
          (80f + rng.nextFloat() * 38f) to (0.86f + rng.nextFloat() * 0.28f)
        else -> 0f to 0f
      }
    val (difficultyOscAmp, difficultyOscSpeed) =
      resolveOscillationForDifficulty(
        levelNumber = safeLevel,
        baseAmplitude = rawOscAmp,
        baseSpeedRadPerSec = rawOscSpeed,
        difficulty = difficulty,
      )
    val minEdgeMargin = scaledBoxWidth * 0.5f + 36f
    val maxPossibleAmp = ((WATER_WORLD_WIDTH * 0.5f) - minEdgeMargin).coerceAtLeast(40f)
    val clampedBaseAmp = if (rawOscAmp > 0f) rawOscAmp.coerceAtMost(maxPossibleAmp) else 0f
    val clampedAmp =
      if (difficultyOscAmp > 0f) difficultyOscAmp.coerceAtMost(maxPossibleAmp) else 0f
    val minBoxCenter = (minEdgeMargin + clampedBaseAmp).coerceAtMost(WATER_WORLD_WIDTH * 0.5f)
    val maxBoxCenter =
      (WATER_WORLD_WIDTH - minEdgeMargin - clampedBaseAmp).coerceAtLeast(minBoxCenter)

    // Select glass X and target box X with clean horizontal offset so levels require thoughtful paths
    val glassCx: Float
    val boxCenterX: Float
    if (safeLevel == 1) {
      glassCx = 270f
      boxCenterX = 720f
    } else {
      val leftBias = (safeLevel % 2 == 0)
      val gMin = if (leftBias) 170f else 540f
      val gMax = if (leftBias) 460f else 830f
      glassCx = gMin + rng.nextFloat() * (gMax - gMin)

      val bMin = if (leftBias) 540f else 170f
      val bMax = if (leftBias) 830f else 460f
      val candidateBoxX =
        if (rng.nextFloat() < 0.72f) {
          bMin + rng.nextFloat() * (bMax - bMin)
        } else {
          260f + rng.nextFloat() * 480f
        }
      boxCenterX = candidateBoxX.coerceIn(minBoxCenter, maxBoxCenter)
    }

    val glass =
      GlassBody(
        cx = glassCx,
        cy = glassCy,
        topWidth = glassTopWidth,
        bottomWidth = glassBottomWidth,
        height = glassHeight,
      )
    val targetBox =
      TargetCatchBox(
        centerX = boxCenterX,
        bottomY = boxBottomY,
        width = scaledBoxWidth,
        height = scaledBoxHeight,
        baseCenterX = boxCenterX,
        oscillationAmplitude = clampedAmp,
        oscillationSpeedRadPerSec = difficultyOscSpeed,
        oscillationPhaseRad = 0f,
        baseOscillationAmplitude = rawOscAmp,
        baseOscillationSpeedRadPerSec = rawOscSpeed,
      )
    // Reserve the full potential sweep during obstacle placement so switching to Hard/Extreme/Impossible
    // mid-level can never push the moving catch box into an obstacle.
    val layoutSweptBox =
      if (clampedBaseAmp > clampedAmp) {
        targetBox.copy(
          oscillationAmplitude = clampedBaseAmp,
          oscillationSpeedRadPerSec = rawOscSpeed,
        )
      } else {
        targetBox
      }

    val layout =
      buildProceduralLayout(
        levelNumber = safeLevel,
        difficulty = difficulty,
        rng = rng,
        glass = glass,
        targetBox = layoutSweptBox,
      )

    val particles = buildParticlesInsideGlass(glass, WATER_PARTICLE_COUNT)

    val baseInk = BASE_FIXED_WATER_INK
    val finalInkLimit = BASE_FIXED_WATER_INK * difficulty.inkMultiplier

    return WaterCanvasLevel(
      levelNumber = safeLevel,
      baseBoxWidth = boxWidthBase,
      glass = glass,
      initialParticles = particles,
      obstacles = layout.obstacles,
      targetBox = targetBox,
      algorithmicBaseInk = baseInk,
      inkLimit = finalInkLimit,
      curvedObstacles = layout.curvedObstacles,
      circles = layout.circles,
    )
  }

  fun rescaleLevelForDifficulty(
    level: WaterCanvasLevel,
    difficulty: WaterCanvasDifficulty,
  ): WaterCanvasLevel {
    val base = level.targetBox
    val newBoxWidth = (level.baseBoxWidth * difficulty.boxWidthScale).coerceIn(132f, 244f)
    val newBoxHeight = computeTargetCatchBoxHeight(newBoxWidth, base.wallHalfWidth)
    val minEdgeMargin = newBoxWidth * 0.5f + 36f
    val (resolvedAmp, resolvedSpeed) =
      resolveOscillationForDifficulty(
        levelNumber = level.levelNumber,
        baseAmplitude = base.baseOscillationAmplitude,
        baseSpeedRadPerSec = base.baseOscillationSpeedRadPerSec,
        difficulty = difficulty,
      )
    val clampedAmp =
      if (resolvedAmp > 0f) {
        resolvedAmp.coerceAtMost(((WATER_WORLD_WIDTH * 0.5f) - minEdgeMargin).coerceAtLeast(40f))
      } else {
        0f
      }
    val safeBaseX =
      base.baseCenterX.coerceIn(
        (minEdgeMargin + clampedAmp).coerceAtMost(WATER_WORLD_WIDTH * 0.5f),
        (WATER_WORLD_WIDTH - minEdgeMargin - clampedAmp).coerceAtLeast(WATER_WORLD_WIDTH * 0.5f),
      )
    val newBox =
      base.copy(
        centerX = safeBaseX,
        baseCenterX = safeBaseX,
        width = newBoxWidth,
        height = newBoxHeight,
        oscillationAmplitude = clampedAmp,
        oscillationSpeedRadPerSec = resolvedSpeed,
        oscillationPhaseRad = 0f,
      )
    val newInkLimit = BASE_FIXED_WATER_INK * difficulty.inkMultiplier
    return level.copy(
      targetBox = newBox,
      algorithmicBaseInk = BASE_FIXED_WATER_INK,
      inkLimit = newInkLimit,
    )
  }

  internal fun sampleObstacleAngleDegrees(rng: Random): Float {
    val roll = rng.nextFloat()
    return when {
      roll < 0.20f -> {
        if (rng.nextFloat() < 0.40f) {
          val sign = if (rng.nextBoolean()) 1f else -1f
          sign * (4f + rng.nextFloat() * 8f)
        } else {
          0f
        }
      }
      roll < 0.40f -> {
        if (rng.nextFloat() < 0.40f) {
          val sign = if (rng.nextBoolean()) 1f else -1f
          90f + sign * (4f + rng.nextFloat() * 8f)
        } else {
          90f
        }
      }
      else -> {
        val sign = if (rng.nextBoolean()) 1f else -1f
        sign * (16f + rng.nextFloat() * 58f)
      }
    }
  }

  private fun normalizedAngle180(deg: Float): Float {
    val mod = ((deg % 180f) + 180f) % 180f
    return mod
  }

  private fun angularDiff180(aDeg: Float, bDeg: Float): Float {
    val a = normalizedAngle180(aDeg)
    val b = normalizedAngle180(bDeg)
    val diff = abs(a - b)
    return minOf(diff, 180f - diff)
  }

  private fun buildCurvedObstaclePoints(
    p1: Vec2,
    p2: Vec2,
    bendOffset: Float,
    samples: Int = 9,
  ): List<Vec2> {
    val mid = Vec2((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
    val dir = (p2 - p1).normalized()
    val normal = Vec2(-dir.y, dir.x)
    val ctrl = Vec2(
      (mid.x + normal.x * bendOffset).coerceIn(52f, WATER_WORLD_WIDTH - 52f),
      (mid.y + normal.y * bendOffset).coerceIn(220f, 1340f),
    )
    val pts = ArrayList<Vec2>(samples + 1)
    for (s in 0..samples) {
      val t = s.toFloat() / samples.toFloat()
      val omt = 1f - t
      val x = omt * omt * p1.x + 2f * omt * t * ctrl.x + t * t * p2.x
      val y = omt * omt * p1.y + 2f * omt * t * ctrl.y + t * t * p2.y
      pts.add(Vec2(x, y))
    }
    return pts
  }

  private fun buildProceduralLayout(
    levelNumber: Int,
    @Suppress("UNUSED_PARAMETER") difficulty: WaterCanvasDifficulty,
    rng: Random,
    glass: GlassBody,
    targetBox: TargetCatchBox,
  ): ProceduralLayout {
    if (levelNumber == 1) {
      val dir = if (targetBox.baseCenterX >= glass.cx) 1f else -1f
      val shelfCx = (glass.cx + targetBox.baseCenterX) * 0.5f - dir * 40f
      val shelfCy = 760f
      val shelf =
        SegmentObstacle(
          a = Vec2(shelfCx - 115f, shelfCy - dir * 32f),
          b = Vec2(shelfCx + 115f, shelfCy + dir * 32f),
        )
      // Place 1 clean non-obstructive circle on L1 well to the outer flank
      val circleX = if (targetBox.baseCenterX >= 500f) 170f else 830f
      val circle = CircleObstacle(center = Vec2(circleX, 1080f), radius = 32f)
      return ProceduralLayout(
        obstacles = listOf(shelf),
        curvedObstacles = emptyList(),
        circles = listOf(circle),
      )
    }

    // Rare 1-in-20 level with zero straight/curved obstacles (and 50% chance of zero circles too)
    val zeroNormalRoll = rng.nextInt(20) == 0
    val obstacleTargetCount =
      if (zeroNormalRoll) {
        0
      } else {
        when {
          levelNumber <= 10 -> rng.nextInt(1, 4) // 1..3
          levelNumber <= 25 -> rng.nextInt(2, 4) // 2..3
          levelNumber <= 35 -> rng.nextInt(3, 5) // 3..4
          levelNumber <= 45 -> rng.nextInt(3, 6) // 3..5
          levelNumber <= 55 -> rng.nextInt(4, 7) // 4..6
          else -> rng.nextInt(5, 11) // 5..10
        }
      }

    // Centerline-to-centerline clearance accounts for both obstacle half-widths (2 * 14f = 28f)
    // so water streams of 18px-diameter particles always have generous flowing air gaps even at L56+.
    val minExistingSegDistance =
      (WATER_OBSTACLE_HALF_WIDTH * 2f) +
        when {
          obstacleTargetCount >= 7 -> MIN_OBSTACLE_AIR_GAP_HIGH
          obstacleTargetCount >= 4 -> MIN_OBSTACLE_AIR_GAP_MED
          else -> MIN_OBSTACLE_AIR_GAP_LOW
        }

    val boxSweptCenter = Vec2(targetBox.baseCenterX, targetBox.bottomY - targetBox.height * 0.5f)
    val funnelOrigin = Vec2(glass.cx, glass.cy + glass.halfH)
    val funnelTarget = Vec2(targetBox.baseCenterX, targetBox.top)
    val funnelAngleDeg =
      (kotlin.math.atan2(funnelTarget.y - funnelOrigin.y, funnelTarget.x - funnelOrigin.x) *
        (180.0 / PI)).toFloat()

    data class PlacedCandidate(
      val segment: SegmentObstacle,
      val angleDeg: Float,
      val curve: CurvedObstacle?,
    ) {
      fun allCollisionSegments(): List<SegmentObstacle> = curve?.segments() ?: listOf(segment)
      fun midpoint(): Vec2 = Vec2((segment.a.x + segment.b.x) * 0.5f, (segment.a.y + segment.b.y) * 0.5f)
    }

    val placed = ArrayList<PlacedCandidate>(obstacleTargetCount)

    fun segmentClearsReservedZones(
      seg: SegmentObstacle,
      existingSegs: List<SegmentObstacle>,
      minDistToExisting: Float,
    ): Boolean {
      val distGlass = pointToSegmentDistance(Vec2(glass.cx, glass.cy), seg.a, seg.b)
      if (distGlass < max(glass.width, glass.height) * 0.90f + seg.halfWidth + 28f) return false

      // Clear entire horizontal sweep of potentially oscillating target box
      val sweepLeft = targetBox.sweptMinX - targetBox.width * 0.5f - seg.halfWidth - 32f
      val sweepRight = targetBox.sweptMaxX + targetBox.width * 0.5f + seg.halfWidth + 32f
      val sweepTop = targetBox.top - seg.halfWidth - 88f
      if (pointToSegmentDistance(Vec2(targetBox.baseCenterX, targetBox.top), seg.a, seg.b) <
        targetBox.width * 0.5f + seg.halfWidth + 46f
      ) {
        return false
      }
      val minSegX = minOf(seg.a.x, seg.b.x)
      val maxSegX = maxOf(seg.a.x, seg.b.x)
      val maxSegY = maxOf(seg.a.y, seg.b.y)
      if (maxSegY > sweepTop && maxSegX > sweepLeft && minSegX < sweepRight) {
        return false
      }

      // Keep vertical mouth corridor above box swept center open
      val mouthPt = Vec2(boxSweptCenter.x, targetBox.top - 68f)
      if (pointToSegmentDistance(mouthPt, seg.a, seg.b) < targetBox.width * 0.48f) return false

      // Prevent shallow/horizontal umbrellas blocking catch box or glass drop
      val segDx = abs(seg.b.x - seg.a.x)
      val segDy = abs(seg.b.y - seg.a.y)
      val isShallow = segDx > 110f && segDy < segDx * 0.45f
      val segMidY = (seg.a.y + seg.b.y) * 0.5f
      if (isShallow && segMidY > targetBox.top - 260f &&
        targetBox.baseCenterX in (minSegX + 24f)..(maxSegX - 24f)
      ) {
        return false
      }
      if (isShallow && segMidY < glass.cy + glass.halfH + 220f &&
        glass.cx in (minSegX + 30f)..(maxSegX - 30f)
      ) {
        return false
      }

      for (ex in existingSegs) {
        if (segmentToSegmentDistance(seg.a, seg.b, ex.a, ex.b) < minDistToExisting) {
          return false
        }
      }
      return true
    }

    val minY = glass.cy + glass.halfH + 145f
    val maxY = (targetBox.top - 135f).coerceAtLeast(minY + 120f)

    var attempts = 0
    while (placed.size < obstacleTargetCount && attempts < 420) {
      attempts++
      val slotIndex = placed.size
      val bandT =
        ((slotIndex.toFloat() + 0.12f + rng.nextFloat() * 0.76f) /
          obstacleTargetCount.toFloat().coerceAtLeast(1f)).coerceIn(0.04f, 0.96f)
      val rawCy = (minY + bandT * (maxY - minY)).coerceIn(minY, maxY)
      val rawCx =
        if (placed.isEmpty()) {
          val tLine = 0.35f + rng.nextFloat() * 0.30f
          (glass.cx + (targetBox.baseCenterX - glass.cx) * tLine + (rng.nextFloat() - 0.5f) * 150f)
            .coerceIn(120f, WATER_WORLD_WIDTH - 120f)
        } else {
          100f + rng.nextFloat() * (WATER_WORLD_WIDTH - 200f)
        }

      val halfLen =
        if (obstacleTargetCount >= 7) 44f + rng.nextFloat() * 82f
        else 52f + rng.nextFloat() * 110f
      val angleDeg = sampleObstacleAngleDegrees(rng)
      val rad = angleDeg * (PI.toFloat() / 180f)
      val dx = cos(rad) * halfLen
      val dy = sin(rad) * halfLen
      val minSafeCx = 56f + abs(dx)
      val maxSafeCx = (WATER_WORLD_WIDTH - 56f - abs(dx)).coerceAtLeast(minSafeCx)
      val minSafeCy = minY + abs(dy)
      val maxSafeCy = (maxY - abs(dy)).coerceAtLeast(minSafeCy)
      val cx = rawCx.coerceIn(minSafeCx, maxSafeCx)
      val cy = rawCy.coerceIn(minSafeCy, maxSafeCy)
      val p1 = Vec2(cx - dx, cy - dy)
      val p2 = Vec2(cx + dx, cy + dy)
      if (p1.distanceTo(p2) < 70f) continue

      // Anti-straight-chute rule: disallow obstacles forming a direct straight slide from glass into box
      val segMid = Vec2(cx, cy)
      val distToFunnel = pointToSegmentDistance(segMid, funnelOrigin, funnelTarget)
      if (distToFunnel < 190f && angularDiff180(angleDeg, funnelAngleDeg) < 20f) {
        continue
      }

      // >= 30 deg angular separation from existing obstacles (nearby obstacles when count >= 6)
      val enforceMinAngle = if (attempts < 340) 30f else 18f
      val conflictsAngle =
        placed.any { existing ->
          val checkDistanceOk =
            placed.size < 5 || existing.midpoint().distanceTo(segMid) < 340f
          checkDistanceOk && angularDiff180(angleDeg, existing.angleDeg) < enforceMinAngle
        }
      if (conflictsAngle) continue

      val baseSeg = SegmentObstacle(p1, p2, WATER_OBSTACLE_HALF_WIDTH)
      val allExistingSegs = placed.flatMap { it.allCollisionSegments() }
      if (!segmentClearsReservedZones(baseSeg, allExistingSegs, minExistingSegDistance)) continue

      // Mix ~35% smooth curved obstacles
      val makeCurved = rng.nextFloat() < 0.35f
      var curveObj: CurvedObstacle? = null
      if (makeCurved) {
        val bendMag = (28f + rng.nextFloat() * 34f) * (if (rng.nextBoolean()) 1f else -1f)
        val arcPts = buildCurvedObstaclePoints(p1, p2, bendMag, samples = 8)
        val candidateCurve = CurvedObstacle(arcPts, WATER_OBSTACLE_HALF_WIDTH)
        val curveOk =
          candidateCurve.segments().all { cSeg ->
            segmentClearsReservedZones(cSeg, allExistingSegs, minExistingSegDistance)
          }
        if (curveOk) {
          curveObj = candidateCurve
        }
      }

      placed.add(PlacedCandidate(baseSeg, angleDeg, curveObj))
    }

    // Greedily prune straight/curved obstacles if combined layout blocks downward routing
    while (placed.size > 1) {
      val currentSegs = placed.flatMap { it.allCollisionSegments() }
      if (hasSolvableDownwardCorridor(glass, targetBox, currentSegs)) break
      var prunedIdx = placed.lastIndex
      for (i in placed.indices) {
        val without = placed.filterIndexed { index, _ -> index != i }.flatMap { it.allCollisionSegments() }
        if (hasSolvableDownwardCorridor(glass, targetBox, without)) {
          prunedIdx = i
          break
        }
      }
      placed.removeAt(prunedIdx)
    }

    if (!zeroNormalRoll && placed.isEmpty()) {
      val fallbackX = (glass.cx + targetBox.baseCenterX) * 0.5f
      val fb =
        SegmentObstacle(
          Vec2((fallbackX - 105f).coerceIn(96f, WATER_WORLD_WIDTH - 320f), 820f),
          Vec2((fallbackX + 105f).coerceIn(320f, WATER_WORLD_WIDTH - 96f), 840f),
        )
      placed.add(PlacedCandidate(fb, 5.5f, null))
    }

    val straightList = ArrayList<SegmentObstacle>()
    val curvedList = ArrayList<CurvedObstacle>()
    placed.forEach { item ->
      if (item.curve != null) curvedList.add(item.curve)
      else straightList.add(item.segment)
    }

    // On the 1-in-20 roll, 50% removes all circles too; otherwise generate 1..3 circles
    val removeAllObstacles = zeroNormalRoll && rng.nextBoolean()
    val circleCount = if (removeAllObstacles) 0 else rng.nextInt(1, 4) // 0 or 1..3
    val circles = ArrayList<CircleObstacle>(circleCount)
    val normalCollisionSegs = placed.flatMap { it.allCollisionSegments() }

    fun circleApproxSegments(c: CircleObstacle): List<SegmentObstacle> {
      val r = c.radius * 0.72f
      val halfW = c.radius * 0.28f
      return listOf(
        SegmentObstacle(Vec2(c.center.x - r, c.center.y), Vec2(c.center.x + r, c.center.y), halfW),
        SegmentObstacle(Vec2(c.center.x, c.center.y - r), Vec2(c.center.x, c.center.y + r), halfW),
      )
    }

    var circleAttempts = 0
    while (circles.size < circleCount && circleAttempts < 180) {
      circleAttempts++
      val radius = 25f + rng.nextFloat() * 17f
      val cx = (78f + radius) + rng.nextFloat() * (WATER_WORLD_WIDTH - 2f * (78f + radius))
      val cy = (glass.cy + glass.halfH + 135f) +
        rng.nextFloat() * ((targetBox.top - 135f) - (glass.cy + glass.halfH + 135f)).coerceAtLeast(80f)
      val center = Vec2(cx, cy)

      // Clear glass
      if (center.distanceTo(Vec2(glass.cx, glass.cy)) < max(glass.width, glass.height) * 0.9f + radius + 34f) {
        continue
      }
      // Clear swept target box mouth & interior
      val sweepLeft = targetBox.sweptMinX - targetBox.width * 0.5f - radius - 34f
      val sweepRight = targetBox.sweptMaxX + targetBox.width * 0.5f + radius + 34f
      if (cy > targetBox.top - radius - 86f && cx in sweepLeft..sweepRight) continue
      if (center.distanceTo(Vec2(targetBox.baseCenterX, targetBox.top - 64f)) <
        targetBox.width * 0.52f + radius + 20f
      ) {
        continue
      }

      // Clear existing normal obstacles and other circles with generous particle-flow gaps
      val clearsSegs =
        normalCollisionSegs.all { seg ->
          pointToSegmentDistance(center, seg.a, seg.b) >=
            seg.halfWidth + radius + MIN_CIRCLE_TO_SEG_AIR_GAP
        }
      if (!clearsSegs) continue
      val clearsCircles =
        circles.all { other ->
          center.distanceTo(other.center) >= other.radius + radius + MIN_CIRCLE_TO_CIRCLE_AIR_GAP
        }
      if (!clearsCircles) continue

      val candidate = CircleObstacle(center, radius)
      val combinedWithCircles =
        normalCollisionSegs + (circles + candidate).flatMap(::circleApproxSegments)
      if (hasSolvableDownwardCorridor(glass, targetBox, combinedWithCircles)) {
        circles.add(candidate)
      }
    }

    return ProceduralLayout(
      obstacles = straightList,
      curvedObstacles = curvedList,
      circles = circles,
    )
  }

  internal fun hasSolvableDownwardCorridor(
    glass: GlassBody,
    targetBox: TargetCatchBox,
    obstacles: List<SegmentObstacle>,
  ): Boolean {
    val startY = glass.cy + glass.halfH + 45f
    val goal = Vec2(targetBox.centerX, targetBox.top - 16f)
    val startNodes =
      listOf(
        Vec2(glass.cx, startY),
        Vec2((glass.cx - 115f).coerceIn(56f, WATER_WORLD_WIDTH - 56f), startY),
        Vec2((glass.cx + 115f).coerceIn(56f, WATER_WORLD_WIDTH - 56f), startY),
      )

    val waypoints = ArrayList<Vec2>(startNodes.size + 1 + obstacles.size * 6)
    waypoints.addAll(startNodes)
    val goalIdx = waypoints.size
    waypoints.add(goal)

    val clearance = 84f
    for (obs in obstacles) {
      val dir = (obs.b - obs.a).normalized()
      val minXObs = minOf(obs.a.x, obs.b.x)
      val maxXObs = maxOf(obs.a.x, obs.b.x)
      val midY = ((obs.a.y + obs.b.y) * 0.5f).coerceIn(startY, goal.y)
      waypoints.add(
        Vec2(
          (obs.a.x - dir.x * clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f),
          (obs.a.y - dir.y * clearance).coerceIn(startY, goal.y),
        )
      )
      waypoints.add(
        Vec2(
          (obs.b.x + dir.x * clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f),
          (obs.b.y + dir.y * clearance).coerceIn(startY, goal.y),
        )
      )
      waypoints.add(Vec2((minXObs - clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f), midY))
      waypoints.add(Vec2((maxXObs + clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f), midY))
      waypoints.add(Vec2(64f, midY))
      waypoints.add(Vec2(WATER_WORLD_WIDTH - 64f, midY))
    }

    fun segmentClear(u: Vec2, v: Vec2): Boolean {
      if (v.y + 8f < u.y) return false
      for (obs in obstacles) {
        if (segmentToSegmentDistance(u, v, obs.a, obs.b) < obs.halfWidth + 38f) {
          return false
        }
      }
      return true
    }

    val visited = BooleanArray(waypoints.size)
    val queue = ArrayDeque<Int>(startNodes.size)
    for (sIdx in startNodes.indices) {
      if (startNodes[sIdx].distanceTo(Vec2(glass.cx, startY)) < 1f || segmentClear(Vec2(glass.cx, startY), startNodes[sIdx])) {
        visited[sIdx] = true
        queue.addLast(sIdx)
      }
    }

    while (queue.isNotEmpty()) {
      val uIdx = queue.removeFirst()
      if (uIdx == goalIdx) return true
      val u = waypoints[uIdx]
      for (vIdx in waypoints.indices) {
        if (visited[vIdx]) continue
        if (segmentClear(u, waypoints[vIdx])) {
          if (vIdx == goalIdx) return true
          visited[vIdx] = true
          queue.addLast(vIdx)
        }
      }
    }
    return false
  }

  /**
   * Algorithmically estimates the minimum stroke length needed to tip the glass and
   * route water cleanly around every intermediate obstacle to the catch box mouth.
   */
  internal fun estimateRequiredInkAlgorithmic(
    glass: GlassBody,
    targetBox: TargetCatchBox,
    obstacles: List<SegmentObstacle>,
    levelNumber: Int,
  ): Float {
    val start = Vec2(glass.cx, glass.cy + glass.halfH + 45f)
    val goal = Vec2(targetBox.centerX, targetBox.top - 16f)

    val waypoints = mutableListOf(start, goal)
    val clearance = 72f
    for (obs in obstacles) {
      val dir = (obs.b - obs.a).normalized()
      val candidateA =
        Vec2(
          (obs.a.x - dir.x * clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f),
          (obs.a.y - dir.y * clearance).coerceIn(start.y, goal.y),
        )
      val candidateB =
        Vec2(
          (obs.b.x + dir.x * clearance).coerceIn(48f, WATER_WORLD_WIDTH - 48f),
          (obs.b.y + dir.y * clearance).coerceIn(start.y, goal.y),
        )
      waypoints.add(candidateA)
      waypoints.add(candidateB)
    }

    val n = waypoints.size
    val dist = FloatArray(n) { Float.POSITIVE_INFINITY }
    val visited = BooleanArray(n)
    dist[0] = 0f

    fun segmentClear(u: Vec2, v: Vec2): Boolean {
      if (v.y + 16f < u.y) return false
      for (obs in obstacles) {
        if (segmentToSegmentDistance(u, v, obs.a, obs.b) < obs.halfWidth + 20f) {
          return false
        }
      }
      return true
    }

    for (iter in 0 until n) {
      var uIdx = -1
      var best = Float.POSITIVE_INFINITY
      for (i in 0 until n) {
        if (!visited[i] && dist[i] < best) {
          best = dist[i]
          uIdx = i
        }
      }
      if (uIdx < 0 || !best.isFinite()) break
      visited[uIdx] = true
      if (uIdx == 1) break
      val u = waypoints[uIdx]
      for (vIdx in 0 until n) {
        if (visited[vIdx] || vIdx == uIdx) continue
        val v = waypoints[vIdx]
        if (segmentClear(u, v)) {
          val edgeLen = u.distanceTo(v)
          val horizontalSpan = abs(v.x - u.x)
          val verticalDrop = max(1f, v.y - u.y)
          val inkNeededForEdge =
            if (horizontalSpan / verticalDrop < 0.28f) {
              edgeLen * 0.25f
            } else {
              edgeLen * 0.72f
            }
          if (dist[uIdx] + inkNeededForEdge < dist[vIdx]) {
            dist[vIdx] = dist[uIdx] + inkNeededForEdge
          }
        }
      }
    }

    val routedSpan =
      if (dist[1].isFinite()) dist[1]
      else start.distanceTo(goal) * 0.78f + obstacles.size * 110f

    val levelTightness = (1f - (levelNumber - 1).coerceAtMost(12) * 0.014f).coerceIn(0.80f, 1f)
    return ((routedSpan * 0.88f + 260f) * levelTightness).coerceIn(360f, 1550f)
  }

  internal fun buildParticlesInsideGlass(
    glass: GlassBody,
    count: Int,
  ): List<WaterParticle> {
    if (count <= 0) return emptyList()
    val rows = 10
    val innerBottom = glass.cy + glass.halfH - 18f
    val innerTop = glass.cy - glass.halfH + 16f
    val dy = (innerBottom - innerTop) / (rows - 1).coerceAtLeast(1)
    val wallPad = WATER_PARTICLE_RADIUS + WATER_GLASS_WALL_HALF_T + 2.5f

    val rowCounts = intArrayOf(5, 5, 6, 6, 6, 7, 7, 7, 7, 7)
    val list = ArrayList<WaterParticle>(count)
    for (r in 0 until rows) {
      if (list.size >= count) break
      val tFromBottom = r.toFloat() / (rows - 1).toFloat()
      val y = innerBottom - r * dy
      val wallHalfAtRow =
        glass.bottomHalfW + (glass.topHalfW - glass.bottomHalfW) * tFromBottom
      val innerHalf = (wallHalfAtRow - wallPad).coerceAtLeast(12f)
      val colsThisRow = rowCounts[r]
      val innerLeft = glass.cx - innerHalf
      val innerRight = glass.cx + innerHalf
      val dx =
        if (colsThisRow > 1) (innerRight - innerLeft) / (colsThisRow - 1).toFloat() else 0f
      for (c in 0 until colsThisRow) {
        if (list.size >= count) break
        val stagger = if (r % 2 == 1) dx * 0.12f else -dx * 0.12f
        val x =
          if (colsThisRow == 1) glass.cx
          else (innerLeft + c * dx + stagger).coerceIn(innerLeft, innerRight)
        list.add(WaterParticle(x = x, y = y))
      }
    }
    return list
  }
}

internal fun pointToSegmentDistance(p: Vec2, a: Vec2, b: Vec2): Float {
  val ab = b - a
  val lenSq = ab.lengthSq()
  if (lenSq <= 1e-6f) return p.distanceTo(a)
  val t = ((p - a).dot(ab) / lenSq).coerceIn(0f, 1f)
  val proj = Vec2(a.x + ab.x * t, a.y + ab.y * t)
  return p.distanceTo(proj)
}

internal fun segmentToSegmentDistance(
  p1: Vec2,
  q1: Vec2,
  p2: Vec2,
  q2: Vec2,
): Float {
  val (_, _, dSq) = closestPointsBetweenSegments(p1, q1, p2, q2)
  return kotlin.math.sqrt(dSq.coerceAtLeast(0f))
}

internal fun closestPointsBetweenSegments(
  p1: Vec2,
  q1: Vec2,
  p2: Vec2,
  q2: Vec2,
): Triple<Vec2, Vec2, Float> {
  val d1 = q1 - p1
  val d2 = q2 - p2
  val r = p1 - p2
  val a = d1.dot(d1)
  val e = d2.dot(d2)
  val f = d2.dot(r)

  var s: Float
  var t: Float

  if (a <= 1e-6f && e <= 1e-6f) {
    return Triple(p1, p2, (p1 - p2).lengthSq())
  }
  if (a <= 1e-6f) {
    s = 0f
    t = (f / e).coerceIn(0f, 1f)
  } else {
    val c = d1.dot(r)
    if (e <= 1e-6f) {
      t = 0f
      s = (-c / a).coerceIn(0f, 1f)
    } else {
      val b = d1.dot(d2)
      val denom = a * e - b * b
      s =
        if (denom != 0f) {
          ((b * f - c * e) / denom).coerceIn(0f, 1f)
        } else {
          0f
        }
      t = (b * s + f) / e
      if (t < 0f) {
        t = 0f
        s = (-c / a).coerceIn(0f, 1f)
      } else if (t > 1f) {
        t = 1f
        s = ((b - c) / a).coerceIn(0f, 1f)
      }
    }
  }
  val c1 = p1 + d1 * s
  val c2 = p2 + d2 * t
  return Triple(c1, c2, (c1 - c2).lengthSq())
}
