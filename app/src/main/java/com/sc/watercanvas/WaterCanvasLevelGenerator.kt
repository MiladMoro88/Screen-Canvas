package com.sc.watercanvas

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

object WaterCanvasLevelGenerator {

  fun generateLevel(
    levelNumber: Int,
    difficulty: WaterCanvasDifficulty,
    levelSeed: Long = DEFAULT_WATER_LEVEL_SEED,
  ): WaterCanvasLevel {
    val safeLevel = levelNumber.coerceAtLeast(1)
    val rng = Random((levelSeed * 6364136223846793005L) xor (safeLevel.toLong() * 1009L + 7919L))

    val boxWidthBase = (208f - (safeLevel - 1).coerceAtMost(14) * 4.0f).coerceIn(152f, 208f)
    val scaledBoxWidth = (boxWidthBase * difficulty.boxWidthScale).coerceIn(132f, 244f)
    val boxBottomY = 1520f

    val glassTopWidth = 152f
    val glassBottomWidth = 106f
    val glassHeight = 156f
    val glassCy = if (safeLevel == 1) 235f else rng.nextInt(195, 290).toFloat()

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
          // Sometimes center or closer horizontally when obstacles block straight drops
          260f + rng.nextFloat() * 480f
        }
      boxCenterX =
        candidateBoxX.coerceIn(
          scaledBoxWidth * 0.5f + 36f,
          WATER_WORLD_WIDTH - scaledBoxWidth * 0.5f - 36f,
        )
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
        height = 148f,
      )

    val obstacles =
      buildProceduralObstacles(
        levelNumber = safeLevel,
        rng = rng,
        glass = glass,
        targetBox = targetBox,
      )

    val particles = buildParticlesInsideGlass(glass, WATER_PARTICLE_COUNT)

    val baseInk =
      estimateRequiredInkAlgorithmic(
        glass = glass,
        targetBox = targetBox,
        obstacles = obstacles,
        levelNumber = safeLevel,
      )
    val finalInkLimit = (baseInk * difficulty.inkMultiplier).coerceIn(220f, 12000f)

    return WaterCanvasLevel(
      levelNumber = safeLevel,
      baseBoxWidth = boxWidthBase,
      glass = glass,
      initialParticles = particles,
      obstacles = obstacles,
      targetBox = targetBox,
      algorithmicBaseInk = baseInk,
      inkLimit = finalInkLimit,
    )
  }

  fun rescaleLevelForDifficulty(
    level: WaterCanvasLevel,
    difficulty: WaterCanvasDifficulty,
  ): WaterCanvasLevel {
    val newBoxWidth = (level.baseBoxWidth * difficulty.boxWidthScale).coerceIn(132f, 244f)
    val safeCenterX =
      level.targetBox.centerX.coerceIn(
        newBoxWidth * 0.5f + 36f,
        WATER_WORLD_WIDTH - newBoxWidth * 0.5f - 36f,
      )
    val newBox = level.targetBox.copy(centerX = safeCenterX, width = newBoxWidth)
    val newInkLimit = (level.algorithmicBaseInk * difficulty.inkMultiplier).coerceIn(220f, 12000f)
    return level.copy(targetBox = newBox, inkLimit = newInkLimit)
  }

  internal fun sampleObstacleAngleDegrees(rng: Random): Float {
    val roll = rng.nextFloat()
    return when {
      roll < 0.20f -> {
        // 20% horizontal; 40% slightly tilted (±4..12°), 60% exact 0°
        if (rng.nextFloat() < 0.40f) {
          val sign = if (rng.nextBoolean()) 1f else -1f
          sign * (4f + rng.nextFloat() * 8f)
        } else {
          0f
        }
      }
      roll < 0.40f -> {
        // 20% vertical; 40% slightly tilted (90° ± 4..12°), 60% exact 90°
        if (rng.nextFloat() < 0.40f) {
          val sign = if (rng.nextBoolean()) 1f else -1f
          90f + sign * (4f + rng.nextFloat() * 8f)
        } else {
          90f
        }
      }
      else -> {
        // 60% other diagonal angles (±16..74°)
        val sign = if (rng.nextBoolean()) 1f else -1f
        sign * (16f + rng.nextFloat() * 58f)
      }
    }
  }

  private fun buildProceduralObstacles(
    levelNumber: Int,
    rng: Random,
    glass: GlassBody,
    targetBox: TargetCatchBox,
  ): List<SegmentObstacle> {
    val result = mutableListOf<SegmentObstacle>()

    if (levelNumber == 1) {
      // Gentle introductory angled shelf well below the glass
      val dir = if (targetBox.centerX >= glass.cx) 1f else -1f
      val shelfCx = (glass.cx + targetBox.centerX) * 0.5f - dir * 40f
      val shelfCy = 760f
      result.add(
        SegmentObstacle(
          a = Vec2(shelfCx - 115f, shelfCy - dir * 32f),
          b = Vec2(shelfCx + 115f, shelfCy + dir * 32f),
        )
      )
      return result
    }

    val obstacleTargetCount =
      when {
        levelNumber <= 2 -> rng.nextInt(1, 3)
        levelNumber <= 3 -> rng.nextInt(1, 4)
        else -> rng.nextInt(1, 6)
      }

    // Reserve clearance around the glass spawn, catch box mouth, and existing obstacles so lines never stack/cross
    fun clearsReservedZones(seg: SegmentObstacle): Boolean {
      val distGlass = pointToSegmentDistance(Vec2(glass.cx, glass.cy), seg.a, seg.b)
      if (distGlass < max(glass.width, glass.height) * 0.92f + seg.halfWidth + 32f) return false

      val boxCenter = Vec2(targetBox.centerX, targetBox.bottomY - targetBox.height * 0.5f)
      val distBox = pointToSegmentDistance(boxCenter, seg.a, seg.b)
      if (distBox < max(targetBox.width, targetBox.height) * 0.88f + seg.halfWidth + 34f) return false

      // Keep vertical funnel corridor above the box mouth clear so obstacles never cap the catch box
      val mouthPt = Vec2(targetBox.centerX, targetBox.top - 72f)
      if (pointToSegmentDistance(mouthPt, seg.a, seg.b) < targetBox.width * 0.50f) return false

      // Prevent shallow/horizontal lines from acting as an umbrella right over the catch box or glass drop
      val segDx = abs(seg.b.x - seg.a.x)
      val segDy = abs(seg.b.y - seg.a.y)
      val isShallow = segDx > 110f && segDy < segDx * 0.45f
      val segMinX = minOf(seg.a.x, seg.b.x)
      val segMaxX = maxOf(seg.a.x, seg.b.x)
      val segMidY = (seg.a.y + seg.b.y) * 0.5f
      if (isShallow && segMidY > targetBox.top - 290f &&
        targetBox.centerX in (segMinX + 24f)..(segMaxX - 24f)
      ) {
        return false
      }
      if (isShallow && segMidY < glass.cy + glass.halfH + 250f &&
        glass.cx in (segMinX + 30f)..(segMaxX - 30f)
      ) {
        return false
      }

      // Strict segment-to-segment distance check avoids both crossing intersections and overlapping lines
      for (existing in result) {
        if (segmentToSegmentDistance(seg.a, seg.b, existing.a, existing.b) < 104f) {
          return false
        }
      }
      return true
    }

    val minY = glass.cy + glass.halfH + 175f
    val maxY = targetBox.top - 165f

    var attempts = 0
    while (result.size < obstacleTargetCount && attempts < 120) {
      attempts++
      val bandT =
        (result.size.toFloat() + 0.30f + rng.nextFloat() * 0.50f) /
          obstacleTargetCount.toFloat().coerceAtLeast(1f)
      val rawCy = (minY + bandT * (maxY - minY)).coerceIn(minY, maxY)
      val rawCx =
        if (result.isEmpty()) {
          val tLine = 0.38f + rng.nextFloat() * 0.28f
          (glass.cx + (targetBox.centerX - glass.cx) * tLine + (rng.nextFloat() - 0.5f) * 110f)
            .coerceIn(160f, WATER_WORLD_WIDTH - 160f)
        } else {
          140f + rng.nextFloat() * (WATER_WORLD_WIDTH - 280f)
        }

      val halfLen = 78f + rng.nextFloat() * 72f
      val angleDeg = sampleObstacleAngleDegrees(rng)
      val rad = angleDeg * (PI.toFloat() / 180f)
      val dx = cos(rad) * halfLen
      val dy = sin(rad) * halfLen
      val minSafeCx = 72f + abs(dx)
      val maxSafeCx = (WATER_WORLD_WIDTH - 72f - abs(dx)).coerceAtLeast(minSafeCx)
      val minSafeCy = minY + abs(dy)
      val maxSafeCy = (maxY - abs(dy)).coerceAtLeast(minSafeCy)
      val cx = rawCx.coerceIn(minSafeCx, maxSafeCx)
      val cy = rawCy.coerceIn(minSafeCy, maxSafeCy)
      val p1 = Vec2(cx - dx, cy - dy)
      val p2 = Vec2(cx + dx, cy + dy)
      if (p1.distanceTo(p2) < 92f) continue
      val candidate = SegmentObstacle(p1, p2, WATER_OBSTACLE_HALF_WIDTH)
      if (clearsReservedZones(candidate)) {
        result.add(candidate)
      }
    }

    // Greedily prune obstacles if any combination blocks downward water routing
    while (result.size > 1 && !hasSolvableDownwardCorridor(glass, targetBox, result)) {
      var prunedIdx = result.lastIndex
      for (i in result.indices) {
        val without = result.filterIndexed { index, _ -> index != i }
        if (hasSolvableDownwardCorridor(glass, targetBox, without)) {
          prunedIdx = i
          break
        }
      }
      result.removeAt(prunedIdx)
    }

    if (result.isEmpty() || !hasSolvableDownwardCorridor(glass, targetBox, result)) {
      result.clear()
      val fallbackX = (glass.cx + targetBox.centerX) * 0.5f
      result.add(
        SegmentObstacle(
          Vec2((fallbackX - 105f).coerceIn(96f, WATER_WORLD_WIDTH - 320f), 820f),
          Vec2((fallbackX + 105f).coerceIn(320f, WATER_WORLD_WIDTH - 96f), 840f),
        )
      )
    }

    return result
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

    val clearance = 78f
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
        if (segmentToSegmentDistance(u, v, obs.a, obs.b) < obs.halfWidth + 24f) {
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
