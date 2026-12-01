package com.example.drawing

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class RefinedShapeKind {
  LINE,
  V_CORNER,
  TRIANGLE,
  RECTANGLE,
  SQUARE,
  CIRCLE,
  ELLIPSE,
  CONIC_CURVE,
  SMOOTH_CURVE,
}

data class RefinedShapeResult(
  val kind: RefinedShapeKind,
  val points: List<Offset>,
  val useSharpSegments: Boolean,
  val sparkleAnchors: List<Offset>,
)

object ShapeCorrector {

  private const val RESAMPLE_COUNT = 64

  fun refine(rawPoints: List<Offset>): RefinedShapeResult? {
    val pts = deduplicate(rawPoints, minDist = 1.5f)
    if (pts.size < 3) return null

    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (p in pts) {
      if (p.x < minX) minX = p.x
      if (p.x > maxX) maxX = p.x
      if (p.y < minY) minY = p.y
      if (p.y > maxY) maxY = p.y
    }
    val boxW = maxX - minX
    val boxH = maxY - minY
    val diag = hypot(boxW, boxH)
    val pathLen = polylineLength(pts)
    if (pathLen < 28f || diag < 20f) return null

    val start = pts.first()
    val end = pts.last()
    val endDist = (end - start).getDistance()

    val closedLoopPts = findClosedLoopSliceOrNull(pts, diag, pathLen)
    val isClosed = closedLoopPts != null

    // 1. Check straight line (only when open)
    if (!isClosed && endDist >= 24f) {
      val openResampled = resampleByArcLength(pts, RESAMPLE_COUNT)
      val (rms, maxDev) = segmentDeviationStats(openResampled, start, end)
      val ratio = pathLen / endDist
      if (
        ratio < 1.13f &&
          maxDev <= maxOf(15f, endDist * 0.085f) &&
          rms <= maxOf(9f, endDist * 0.045f)
      ) {
        val (snappedStart, snappedEnd) = snapEndpointsTo45DegAxes(start, end)
        val mid =
          Offset((snappedStart.x + snappedEnd.x) * 0.5f, (snappedStart.y + snappedEnd.y) * 0.5f)
        return RefinedShapeResult(
          kind = RefinedShapeKind.LINE,
          points = listOf(snappedStart, snappedEnd),
          useSharpSegments = true,
          sparkleAnchors = listOf(snappedStart, mid, snappedEnd),
        )
      }
    }

    // 2. Check closed shapes: Triangle, Rectangle/Square, Circle/Ellipse
    if (closedLoopPts != null) {
      val loopBox = computeBoundingBox(closedLoopPts)
      val loopResampled = resampleByArcLength(closedLoopPts, RESAMPLE_COUNT)
      val bestClosed =
        detectClosedShape(
          resampled = loopResampled,
          diag = loopBox.diag,
          boxW = loopBox.width,
          boxH = loopBox.height,
        )
      if (bestClosed != null) return bestClosed
    }

    // 3. Open V-corner, curved line, or hyperbola/conic section refinement
    val openResampled = resampleByArcLength(pts, RESAMPLE_COUNT)
    return refineOpenShape(openResampled, diag)
  }

  private fun findClosedLoopSliceOrNull(
    pts: List<Offset>,
    diag: Float,
    pathLen: Float,
  ): List<Offset>? {
    if (pts.size < 6 || pathLen < diag * 1.70f) return null

    // Tight closure tolerance: only treat as closed when ends meet closely (not a wide visible margin)
    // or when the user overdraws past/onto the earlier line.
    val closeDist = minOf(42f, maxOf(16f, minOf(diag * 0.13f, pathLen * 0.08f)))
    val endDist = (pts.last() - pts.first()).getDistance()
    if (endDist <= closeDist && pathLen >= diag * 1.80f) {
      return pts
    }

    // Overdraw / crossing or near-revisit check
    val cumDist = FloatArray(pts.size)
    for (i in 1 until pts.size) {
      cumDist[i] = cumDist[i - 1] + (pts[i] - pts[i - 1]).getDistance()
    }

    val earlyLimit = pathLen * 0.35f
    val lateStart = pathLen * 0.58f
    val minLoopLen = diag * 1.75f

    // First look for an actual crossing (overdrawn stroke overlapping the start edge)
    for (j in 0 until pts.lastIndex) {
      if (cumDist[j] > earlyLimit) break
      val a1 = pts[j]
      val a2 = pts[j + 1]
      for (k in pts.lastIndex - 1 downTo j + 4) {
        if (cumDist[k] < lateStart) break
        if (cumDist[k] - cumDist[j] < minLoopLen) continue
        val b1 = pts[k]
        val b2 = pts[k + 1]
        val hit = segmentIntersection(a1, a2, b1, b2)
        if (hit != null) {
          val trimmed = ArrayList<Offset>(k - j + 2)
          trimmed.add(hit)
          for (idx in (j + 1)..k) {
            trimmed.add(pts[idx])
          }
          trimmed.add(hit)
          val box = computeBoundingBox(trimmed)
          if (box.diag >= diag * 0.55f) {
            return trimmed
          }
        }
      }
    }

    // Next check if the tail approaches closely (within closeDist) to any early segment/point
    val tailStart = pathLen * 0.78f
    val headEnd = pathLen * 0.22f
    var bestD2 = closeDist * closeDist
    var bestJ = -1
    var bestK = -1
    for (k in pts.lastIndex downTo 4) {
      if (cumDist[k] < tailStart) break
      val pk = pts[k]
      for (j in 0 until pts.lastIndex) {
        if (cumDist[j] > headEnd) break
        if (cumDist[k] - cumDist[j] < minLoopLen) continue
        val d2 = pointToSegmentDistSq(pk, pts[j], pts[j + 1])
        if (d2 <= bestD2) {
          bestD2 = d2
          bestJ = j
          bestK = k
        }
      }
    }
    if (bestJ >= 0 && bestK > bestJ + 3) {
      val trimmed = pts.subList(bestJ, bestK + 1)
      val box = computeBoundingBox(trimmed)
      if (box.diag >= diag * 0.55f) {
        return trimmed
      }
    }

    return null
  }

  private fun detectClosedShape(
    resampled: List<Offset>,
    diag: Float,
    boxW: Float,
    boxH: Float,
  ): RefinedShapeResult? {
    val closedPts = resampled.dropLast(1) + listOf(resampled.first())
    val centroid = computeCentroid(resampled)

    val circleCandidate = fitCircleCandidate(resampled, centroid, diag)
    val ellipseCandidate = fitEllipseCandidate(resampled, centroid, diag)
    val triangleCandidate = fitTriangleCandidate(resampled, closedPts, centroid, diag, boxW, boxH)
    val rectCandidate = fitRectCandidate(resampled, diag)

    // Evaluate all valid candidates by normalized RMS residual error
    val candidates =
      listOfNotNull(
        triangleCandidate,
        rectCandidate,
        circleCandidate,
        ellipseCandidate,
      )
    val winner = candidates.minByOrNull { it.normalizedRms } ?: return null
    if (winner.normalizedRms > 0.115f) return null
    return winner.result
  }

  private data class ScoredShape(
    val normalizedRms: Float,
    val result: RefinedShapeResult,
  )

  private fun fitCircleCandidate(
    pts: List<Offset>,
    centroid: Offset,
    diag: Float,
  ): ScoredShape? {
    val centroidMeanR = pts.map { (it - centroid).getDistance() }.average().toFloat()
    if (centroidMeanR < 10f) return null
    if (!hasWideAngularCoverage(pts, centroid, minOctants = 6)) return null

    // Centered Kåsa algebraic circle fit for robustness against minor overlap/flat spots
    var suu = 0.0
    var svv = 0.0
    var suv = 0.0
    var suz = 0.0
    var svz = 0.0
    var sumZ = 0.0
    val us = DoubleArray(pts.size)
    val vs = DoubleArray(pts.size)
    val zs = DoubleArray(pts.size)
    for (i in pts.indices) {
      val u = (pts[i].x - centroid.x).toDouble()
      val v = (pts[i].y - centroid.y).toDouble()
      val z = u * u + v * v
      us[i] = u
      vs[i] = v
      zs[i] = z
      suu += u * u
      svv += v * v
      suv += u * v
      sumZ += z
    }
    val meanZ = sumZ / pts.size
    for (i in pts.indices) {
      val dz = zs[i] - meanZ
      suz += us[i] * dz
      svz += vs[i] * dz
    }
    val det = 2.0 * (suu * svv - suv * suv)
    val kasaCenter =
      if (abs(det) > 1e-4) {
        val cx = (suz * svv - svz * suv) / det
        val cy = (suu * svz - suv * suz) / det
        val cand = Offset(centroid.x + cx.toFloat(), centroid.y + cy.toFloat())
        if ((cand - centroid).getDistance() <= centroidMeanR * 0.40f) cand else centroid
      } else {
        centroid
      }

    val distances = pts.map { (it - kasaCenter).getDistance() }
    val meanR = distances.average().toFloat()
    if (meanR < 10f) return null

    var sqSum = 0.0
    for (d in distances) {
      val err = d - meanR
      sqSum += err * err
    }
    val rms = sqrt(sqSum / distances.size).toFloat() / diag

    val circlePts = generateEllipsePoints(kasaCenter, Offset(1f, 0f), Offset(0f, 1f), meanR, meanR, 64)
    val anchors = listOf(0, 16, 32, 48).map { circlePts[it] }
    return ScoredShape(
      normalizedRms = rms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.CIRCLE,
          points = circlePts,
          useSharpSegments = false,
          sparkleAnchors = anchors,
        ),
    )
  }

  private fun fitEllipseCandidate(
    pts: List<Offset>,
    centroid: Offset,
    diag: Float,
  ): ScoredShape? {
    if (!hasWideAngularCoverage(pts, centroid, minOctants = 6)) return null
    val (uAxis, vAxis) = principalAxes(pts, centroid)
    var minU = Float.POSITIVE_INFINITY
    var maxU = Float.NEGATIVE_INFINITY
    var minV = Float.POSITIVE_INFINITY
    var maxV = Float.NEGATIVE_INFINITY
    for (p in pts) {
      val rel = p - centroid
      val u = rel.x * uAxis.x + rel.y * uAxis.y
      val v = rel.x * vAxis.x + rel.y * vAxis.y
      if (u < minU) minU = u
      if (u > maxU) maxU = u
      if (v < minV) minV = v
      if (v > maxV) maxV = v
    }
    val rx = (maxU - minU) * 0.5f
    val ry = (maxV - minV) * 0.5f
    if (min(rx, ry) < 10f) return null
    val center =
      centroid + uAxis * ((minU + maxU) * 0.5f) + vAxis * ((minV + maxV) * 0.5f)

    // Shapes close to a circle (>= 0.76 aspect ratio) should snap to CIRCLE, not oval/ellipse
    if (min(rx, ry) / max(rx, ry) >= 0.76f) return null

    var sqSum = 0.0
    for (p in pts) {
      val rel = p - center
      val u = rel.x * uAxis.x + rel.y * uAxis.y
      val v = rel.x * vAxis.x + rel.y * vAxis.y
      val normDist = hypot(u / rx, v / ry)
      val err = abs(normDist - 1f) * min(rx, ry)
      sqSum += err * err
    }
    val rms = sqrt(sqSum / pts.size).toFloat() / diag
    val ellipsePts = generateEllipsePoints(center, uAxis, vAxis, rx, ry, 64)
    val anchors = listOf(0, 16, 32, 48).map { ellipsePts[it] }
    return ScoredShape(
      normalizedRms = rms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.ELLIPSE,
          points = ellipsePts,
          useSharpSegments = false,
          sparkleAnchors = anchors,
        ),
    )
  }

  private fun fitTriangleCandidate(
    pts: List<Offset>,
    closedPts: List<Offset>,
    centroid: Offset,
    diag: Float,
    boxW: Float,
    boxH: Float,
  ): ScoredShape? {
    val loop = closedPts.dropLast(1)
    if (loop.size < 6) return null

    // Initial extreme triangle heuristic
    var i0 = loop.indices.maxByOrNull { (loop[it] - centroid).getDistanceSquared() } ?: return null
    var i1 = loop.indices.maxByOrNull { (loop[it] - loop[i0]).getDistanceSquared() } ?: return null
    var i2 =
      loop.indices.maxByOrNull { idx ->
        abs(cross(loop[i1] - loop[i0], loop[idx] - loop[i0]))
      } ?: return null

    if (i0 == i1 || i1 == i2 || i0 == i2) return null
    val sorted = listOf(i0, i1, i2).sorted()
    i0 = sorted[0]
    i1 = sorted[1]
    i2 = sorted[2]

    // Refine each corner locally to maximize triangle area
    val n = loop.size
    val window = max(3, n / 8)
    for (pass in 0 until 2) {
      i0 = optimizeTriangleVertex(loop, i0, i1, i2, window)
      i1 = optimizeTriangleVertex(loop, i1, i0, i2, window)
      i2 = optimizeTriangleVertex(loop, i2, i0, i1, window)
    }

    var v0 = loop[i0]
    var v1 = loop[i1]
    var v2 = loop[i2]

    val area = abs(cross(v1 - v0, v2 - v0)) * 0.5f
    if (area < maxOf(120f, 0.10f * boxW * boxH)) return null

    // Regularize near-equilateral triangle gently while keeping location & scale
    val s01 = (v1 - v0).getDistance()
    val s12 = (v2 - v1).getDistance()
    val s20 = (v0 - v2).getDistance()
    val avgSide = (s01 + s12 + s20) / 3f
    if (
      avgSide > 10f &&
        maxOf(abs(s01 - avgSide), abs(s12 - avgSide), abs(s20 - avgSide)) / avgSide < 0.14f
    ) {
      val triCenter = Offset((v0.x + v1.x + v2.x) / 3f, (v0.y + v1.y + v2.y) / 3f)
      val circumRadius = avgSide / sqrt(3f)
      val baseAngle = atan2(v0.y - triCenter.y, v0.x - triCenter.x)
      // Snap upright if base edge is nearly horizontal
      val bottomEdgeAngle = atan2(v2.y - v1.y, v2.x - v1.x)
      val snapAngle =
        if (abs(sin(bottomEdgeAngle)) < 0.18f) {
          -PI.toFloat() / 2f
        } else {
          baseAngle
        }
      v0 = triCenter + Offset(cos(snapAngle) * circumRadius, sin(snapAngle) * circumRadius)
      val a1 = snapAngle + (2f * PI.toFloat() / 3f)
      val a2 = snapAngle + (4f * PI.toFloat() / 3f)
      val cand1 = triCenter + Offset(cos(a1) * circumRadius, sin(a1) * circumRadius)
      val cand2 = triCenter + Offset(cos(a2) * circumRadius, sin(a2) * circumRadius)
      // Keep consistent winding order
      if (cross(v1 - v0, v2 - v0) * cross(cand1 - v0, cand2 - v0) >= 0f) {
        v1 = cand1
        v2 = cand2
      } else {
        v1 = cand2
        v2 = cand1
      }
    }

    val corners = listOf(v0, v1, v2, v0)
    val rms = polygonPerimeterRms(pts, corners) / diag
    return ScoredShape(
      normalizedRms = rms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.TRIANGLE,
          points = corners,
          useSharpSegments = true,
          sparkleAnchors = listOf(v0, v1, v2),
        ),
    )
  }

  private fun optimizeTriangleVertex(
    loop: List<Offset>,
    targetIdx: Int,
    otherA: Int,
    otherB: Int,
    window: Int,
  ): Int {
    val n = loop.size
    val a = loop[otherA]
    val b = loop[otherB]
    var bestIdx = targetIdx
    var bestArea = abs(cross(b - a, loop[targetIdx] - a))
    for (delta in -window..window) {
      val cand = ((targetIdx + delta) % n + n) % n
      val area = abs(cross(b - a, loop[cand] - a))
      if (area > bestArea) {
        bestArea = area
        bestIdx = cand
      }
    }
    return bestIdx
  }

  private fun fitRectCandidate(
    pts: List<Offset>,
    diag: Float,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    val (pcaU, pcaV) = principalAxes(pts, centroid)
    val pcaAngle = atan2(pcaU.y, pcaU.x)

    // Candidate orientations: exact axis-aligned (0 rad), PCA angle, and slight variations
    val angleCandidates = mutableListOf(0f, pcaAngle)
    // Snap PCA angle to 0/90 degrees if within ~14 degrees
    val mod90 = ((pcaAngle % (PI.toFloat() / 2f)) + (PI.toFloat() / 2f)) % (PI.toFloat() / 2f)
    if (mod90 < 0.24f || mod90 > (PI.toFloat() / 2f) - 0.24f) {
      // 0f is already in candidate list; prefer axis-aligned slightly on near-ties
    }

    var bestScore: ScoredShape? = null
    for (theta in angleCandidates.distinct()) {
      val uAxis = Offset(cos(theta), sin(theta))
      val vAxis = Offset(-sin(theta), cos(theta))

      val us = FloatArray(pts.size)
      val vs = FloatArray(pts.size)
      var rawMinU = Float.POSITIVE_INFINITY
      var rawMaxU = Float.NEGATIVE_INFINITY
      var rawMinV = Float.POSITIVE_INFINITY
      var rawMaxV = Float.NEGATIVE_INFINITY

      for (i in pts.indices) {
        val rel = pts[i] - centroid
        val u = rel.x * uAxis.x + rel.y * uAxis.y
        val v = rel.x * vAxis.x + rel.y * vAxis.y
        us[i] = u
        vs[i] = v
        if (u < rawMinU) rawMinU = u
        if (u > rawMaxU) rawMaxU = u
        if (v < rawMinV) rawMinV = v
        if (v > rawMaxV) rawMaxV = v
      }

      val spanU = rawMaxU - rawMinU
      val spanV = rawMaxV - rawMinV
      if (min(spanU, spanV) < 16f) continue

      // Use median of edge-band points so single hand overshoots don't skew box dimensions
      val bandU = spanU * 0.14f
      val bandV = spanV * 0.14f
      val leftU = medianOf(us.filter { it <= rawMinU + bandU }) ?: rawMinU
      val rightU = medianOf(us.filter { it >= rawMaxU - bandU }) ?: rawMaxU
      val topV = medianOf(vs.filter { it <= rawMinV + bandV }) ?: rawMinV
      val bottomV = medianOf(vs.filter { it >= rawMaxV - bandV }) ?: rawMaxV

      var w = rightU - leftU
      var h = bottomV - topV
      if (min(w, h) < 14f) continue

      val centerU = (leftU + rightU) * 0.5f
      val centerV = (topV + bottomV) * 0.5f

      val isSquare = min(w, h) / max(w, h) >= 0.80f
      if (isSquare) {
        val side = (w + h) * 0.5f
        w = side
        h = side
      }

      val halfW = w * 0.5f
      val halfH = h * 0.5f
      val c0 = centroid + uAxis * (centerU - halfW) + vAxis * (centerV - halfH)
      val c1 = centroid + uAxis * (centerU + halfW) + vAxis * (centerV - halfH)
      val c2 = centroid + uAxis * (centerU + halfW) + vAxis * (centerV + halfH)
      val c3 = centroid + uAxis * (centerU - halfW) + vAxis * (centerV + halfH)
      val corners = listOf(c0, c1, c2, c3, c0)

      // Ensure all 4 sides actually have points supporting them (prevents triangles matching rectangles)
      val edgeCounts = IntArray(4)
      var sqSum = 0.0
      for (p in pts) {
        var minD2 = Float.POSITIVE_INFINITY
        var bestEdge = 0
        for (e in 0 until 4) {
          val d2 = pointToSegmentDistSq(p, corners[e], corners[e + 1])
          if (d2 < minD2) {
            minD2 = d2
            bestEdge = e
          }
        }
        edgeCounts[bestEdge]++
        sqSum += minD2
      }
      val minEdgeSupport = max(2, pts.size / 16)
      if (edgeCounts.any { it < minEdgeSupport }) continue

      var rms = sqrt(sqSum / pts.size).toFloat() / diag
      // Slight tie-break preference for crisp axis-aligned rectangles over slightly tilted ones
      if (theta == 0f) rms *= 0.96f

      val scored =
        ScoredShape(
          normalizedRms = rms,
          result =
            RefinedShapeResult(
              kind = if (isSquare) RefinedShapeKind.SQUARE else RefinedShapeKind.RECTANGLE,
              points = corners,
              useSharpSegments = true,
              sparkleAnchors = listOf(c0, c1, c2, c3),
            ),
        )
      if (bestScore == null || scored.normalizedRms < bestScore.normalizedRms) {
        bestScore = scored
      }
    }
    return bestScore
  }

  private fun refineOpenShape(
    resampled: List<Offset>,
    diag: Float,
  ): RefinedShapeResult {
    val start = resampled.first()
    val end = resampled.last()
    val chord = end - start
    val chordLen = chord.getDistance()

    val vCandidate = fitVCornerCandidate(resampled, diag)
    val conicCandidate =
      if (chordLen >= 20f) fitConicCurveCandidate(resampled, diag, chord, chordLen) else null

    // If the stroke is a crisp 2-arm corner (V shape at any rotation) and not a smooth hyperbola/curve,
    // snap to straight sharp segments meeting at the apex vertex.
    if (vCandidate != null) {
      val conicRms = conicCandidate?.normalizedRms ?: Float.POSITIVE_INFINITY
      if (conicRms > 0.032f || vCandidate.normalizedRms <= conicRms * 0.78f) {
        return vCandidate.result
      }
    }

    if (conicCandidate != null && conicCandidate.normalizedRms < 0.085f) {
      return snapCurveChordTo45DegAxes(conicCandidate.result, chordLen)
    }

    // Multi-bend curve / S-curve / general wave smoothing (pinned endpoints)
    val smoothed = smoothOpenCurvePinned(resampled, passes = 7)
    val anchors =
      listOf(
        smoothed.first(),
        smoothed[smoothed.size / 4],
        smoothed[smoothed.size / 2],
        smoothed[(smoothed.size * 3) / 4],
        smoothed.last(),
      )
    return snapCurveChordTo45DegAxes(
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.SMOOTH_CURVE,
          points = smoothed,
          useSharpSegments = false,
          sparkleAnchors = anchors,
        ),
      chordLen = chordLen,
    )
  }

  private fun compute45DegAxisSnapDeltaRad(delta: Offset, thresholdDeg: Float = 12f): Float? {
    val len = delta.getDistance()
    if (len < 16f) return null
    val rawAngleDeg = atan2(delta.y, delta.x) * (180f / PI.toFloat())
    val stepDeg = 45f
    val nearestAxisDeg = kotlin.math.round(rawAngleDeg / stepDeg) * stepDeg
    val diffDeg = nearestAxisDeg - rawAngleDeg
    if (abs(diffDeg) > thresholdDeg || abs(diffDeg) < 1e-4f) return null
    return diffDeg * (PI.toFloat() / 180f)
  }

  private fun snapEndpointsTo45DegAxes(
    start: Offset,
    end: Offset,
    thresholdDeg: Float = 12f,
  ): Pair<Offset, Offset> {
    val deltaRad = compute45DegAxisSnapDeltaRad(end - start, thresholdDeg) ?: return start to end
    val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
    return rotateOffsetAround(start, mid, deltaRad) to rotateOffsetAround(end, mid, deltaRad)
  }

  private fun snapCurveChordTo45DegAxes(
    result: RefinedShapeResult,
    chordLen: Float,
    thresholdDeg: Float = 12f,
  ): RefinedShapeResult {
    if (chordLen < 24f || result.points.size < 2) return result
    val start = result.points.first()
    val end = result.points.last()
    val deltaRad = compute45DegAxisSnapDeltaRad(end - start, thresholdDeg) ?: return result
    val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
    return result.copy(
      points = result.points.map { rotateOffsetAround(it, mid, deltaRad) },
      sparkleAnchors = result.sparkleAnchors.map { rotateOffsetAround(it, mid, deltaRad) },
    )
  }

  private fun rotateOffsetAround(point: Offset, pivot: Offset, rad: Float): Offset {
    val c = cos(rad)
    val s = sin(rad)
    val dx = point.x - pivot.x
    val dy = point.y - pivot.y
    return Offset(pivot.x + dx * c - dy * s, pivot.y + dx * s + dy * c)
  }

  private fun fitVCornerCandidate(
    resampled: List<Offset>,
    diag: Float,
  ): ScoredShape? {
    val n = resampled.size
    if (n < 16) return null
    val start = resampled.first()
    val end = resampled.last()
    val chord = end - start
    val chordLen = chord.getDistance()
    if (chordLen < 16f) return null

    // Find point farthest from chord as initial V vertex guess
    var peakIdx = -1
    var bestD2 = -1f
    val margin = max(5, n / 8)
    for (i in margin until n - margin) {
      val d2 = pointToSegmentDistSq(resampled[i], start, end)
      if (d2 > bestD2) {
        bestD2 = d2
        peakIdx = i
      }
    }
    if (peakIdx < margin) return null

    // Locally refine split index to minimize 2-segment MSE
    var bestSplit = peakIdx
    var bestSumSq = Float.POSITIVE_INFINITY
    val searchLo = (peakIdx - 6).coerceAtLeast(margin)
    val searchHi = (peakIdx + 6).coerceAtMost(n - margin - 1)
    for (k in searchLo..searchHi) {
      val cand = resampled[k]
      var sumSq = 0f
      for (i in 0..k) {
        sumSq += pointToSegmentDistSq(resampled[i], start, cand)
      }
      for (i in k until n) {
        sumSq += pointToSegmentDistSq(resampled[i], cand, end)
      }
      if (sumSq < bestSumSq) {
        bestSumSq = sumSq
        bestSplit = k
      }
    }

    // Check how sharply the outer straight arms converge at resampled[bestSplit]:
    // On a crisp V, the outer arm lines meet right near resampled[bestSplit].
    // On a smooth hyperbola/parabola, the outer tangents/asymptotes overshoot far past the smooth apex.
    var corner = resampled[bestSplit]
    val arm1MidIdx = (bestSplit / 2).coerceAtLeast(2)
    val arm2MidIdx = (bestSplit + (n - 1 - bestSplit) / 2).coerceAtMost(n - 3)
    val d1 = normalizeOrNull(resampled[arm1MidIdx] - start)
    val d2 = normalizeOrNull(resampled[arm2MidIdx] - end)
    if (d1 != null && d2 != null) {
      val hit = intersectLines(start, d1, end, d2)
      if (hit != null) {
        val apexGap = (hit - corner).getDistance()
        if (apexGap > diag * 0.055f) {
          // Arms round away well before intersecting -> smooth hyperbola/arch, not a sharp V corner
          return null
        }
        corner = hit
      }
    }

    val v1 = start - corner
    val v2 = end - corner
    val len1 = v1.getDistance()
    val len2 = v2.getDistance()
    val minLeg = min(len1, len2)
    if (minLeg < maxOf(22f, diag * 0.22f)) return null

    // Reject nearly-flat 180-degree lines or zero-degree collapsed hairpins
    val cosAngle = ((v1.x * v2.x + v1.y * v2.y) / (len1 * len2)).coerceIn(-1f, 1f)
    if (cosAngle < -0.84f || cosAngle > 0.94f) return null

    // Both arms must be genuinely straight along their lengths (not continuously bowing like a hyperbola/U)
    val leg1Pts = resampled.subList(0, bestSplit + 1)
    val leg2Pts = resampled.subList(bestSplit, n)
    val (rms1, maxDev1) = segmentDeviationStats(leg1Pts, start, corner)
    val (rms2, maxDev2) = segmentDeviationStats(leg2Pts, corner, end)
    if (rms1 / len1 > 0.042f || rms2 / len2 > 0.042f) return null
    if (maxDev1 / len1 > 0.105f || maxDev2 / len2 > 0.105f) return null

    val vPoly = listOf(start, corner, end)
    val vRms = polygonPerimeterRms(resampled, vPoly) / diag
    if (vRms > 0.042f) return null

    return ScoredShape(
      normalizedRms = vRms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.V_CORNER,
          points = vPoly,
          useSharpSegments = true,
          sparkleAnchors = vPoly,
        ),
    )
  }

  private fun fitConicCurveCandidate(
    resampled: List<Offset>,
    diag: Float,
    chord: Offset,
    chordLen: Float,
  ): ScoredShape? {
    val start = resampled.first()
    val end = resampled.last()
    val unitChord = chord / chordLen
    val unitPerp = Offset(-unitChord.y, unitChord.x)

    var maxPos = 0f
    var maxNeg = 0f
    var peakIdx = resampled.size / 2
    var peakSigned = 0f
    var peakAbs = 0f

    for (i in 1 until resampled.lastIndex) {
      val rel = resampled[i] - start
      val perp = rel.x * unitPerp.x + rel.y * unitPerp.y
      if (perp > maxPos) maxPos = perp
      if (perp < maxNeg) maxNeg = perp
      if (abs(perp) > peakAbs) {
        peakAbs = abs(perp)
        peakSigned = perp
        peakIdx = i
      }
    }

    val minorSide = min(abs(maxPos), abs(maxNeg))
    val majorSide = max(abs(maxPos), abs(maxNeg))
    val isSingleConcavity = majorSide > 8f && (minorSide / majorSide) < 0.25f
    if (!isSingleConcavity) return null

    val peakPt = resampled[peakIdx]
    val peakProj = (peakPt - start).x * unitChord.x + (peakPt - start).y * unitChord.y
    val peakBase = start + unitChord * peakProj
    val peakVec = peakPt - peakBase
    val chordMid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)

    // Calibrated rational Bezier weights & bounded tangent intersections prevent taller/pointier overshoots
    val weightCandidates = floatArrayOf(0.60f, 0.85f, 1.10f, 1.45f, 1.95f, 2.60f, 3.40f)
    val kEnd = max(3, resampled.size / 6)
    val startTan = normalizeOrNull(resampled[kEnd] - start)
    val endTan = normalizeOrNull(end - resampled[resampled.lastIndex - kEnd])
    val tangentIntersection =
      if (startTan != null && endTan != null) {
        intersectLines(start, startTan, end, endTan)?.let { hit ->
          val hitPerp = abs((hit - start).x * unitPerp.x + (hit - start).y * unitPerp.y)
          if (hitPerp <= peakAbs * 2.2f && (hit - peakPt).getDistance() < diag * 1.35f) hit else null
        }
      } else null

    var bestControl: Offset? = null
    var bestWeight = 1f
    var bestRms = Float.POSITIVE_INFINITY

    for (w in weightCandidates) {
      // Exact Bezier control multiplier so t=0.5 reaches user's drawn apex height cleanly
      val exactHeightScale = (1f + w) / w
      val controls = ArrayList<Offset>(7)
      for (factor in floatArrayOf(0.94f, 1.0f, 1.06f)) {
        controls.add(peakBase + peakVec * (exactHeightScale * factor))
        controls.add(chordMid + unitPerp * (peakSigned * exactHeightScale * factor))
      }
      if (tangentIntersection != null) {
        controls.add(tangentIntersection)
      }

      for (ctrl in controls) {
        val samplePts = sampleRationalBezier(start, ctrl, end, w, 40)
        // Guard against any taller bulge overshooting past the user's drawn peak height
        var maxModelPerp = 0f
        for (sp in samplePts) {
          val rel = sp - start
          val pDist = abs(rel.x * unitPerp.x + rel.y * unitPerp.y)
          if (pDist > maxModelPerp) maxModelPerp = pDist
        }
        if (maxModelPerp > peakAbs * 1.14f) continue

        // Bidirectional distance RMS penalizes both stroke error and empty overshoots
        val rmsA = pointSetDistanceRms(resampled, samplePts)
        val rmsB = pointSetDistanceRms(samplePts, resampled)
        val bidirRms = maxOf(rmsA, rmsB)
        if (bidirRms < bestRms) {
          bestRms = bidirRms
          bestControl = ctrl
          bestWeight = w
        }
      }
    }

    val chosenCtrl = bestControl ?: return null
    val normRms = bestRms / diag
    val finalPts = sampleRationalBezier(start, chosenCtrl, end, bestWeight, 56)
    val anchors =
      listOf(
        finalPts.first(),
        finalPts[finalPts.size / 4],
        finalPts[finalPts.size / 2],
        finalPts[(finalPts.size * 3) / 4],
        finalPts.last(),
      )
    return ScoredShape(
      normalizedRms = normRms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.CONIC_CURVE,
          points = finalPts,
          useSharpSegments = false,
          sparkleAnchors = anchors,
        ),
    )
  }

  private fun sampleRationalBezier(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    weight: Float,
    steps: Int,
  ): List<Offset> {
    val result = ArrayList<Offset>(steps)
    for (i in 0 until steps) {
      val t = i.toFloat() / (steps - 1).toFloat()
      val omt = 1f - t
      val w0 = omt * omt
      val w1 = 2f * weight * omt * t
      val w2 = t * t
      val denom = (w0 + w1 + w2).coerceAtLeast(1e-5f)
      result.add(
        Offset(
          x = (w0 * p0.x + w1 * p1.x + w2 * p2.x) / denom,
          y = (w0 * p0.y + w1 * p1.y + w2 * p2.y) / denom,
        )
      )
    }
    return result
  }

  private fun smoothOpenCurvePinned(
    pts: List<Offset>,
    passes: Int,
  ): List<Offset> {
    if (pts.size <= 3) return pts
    var current = pts.toMutableList()
    repeat(passes) {
      val next = current.toMutableList()
      for (i in 1 until current.lastIndex) {
        val prev = current[i - 1]
        val curr = current[i]
        val nxt = current[i + 1]
        next[i] =
          Offset(
            x = prev.x * 0.25f + curr.x * 0.50f + nxt.x * 0.25f,
            y = prev.y * 0.25f + curr.y * 0.50f + nxt.y * 0.25f,
          )
      }
      current = next
    }
    return resampleByArcLength(current, 56)
  }

  private fun generateEllipsePoints(
    center: Offset,
    uAxis: Offset,
    vAxis: Offset,
    rx: Float,
    ry: Float,
    segments: Int,
  ): List<Offset> {
    val out = ArrayList<Offset>(segments + 1)
    for (i in 0..segments) {
      val angle = (2.0 * PI * i.toDouble() / segments.toDouble()).toFloat()
      val pt = center + uAxis * (cos(angle) * rx) + vAxis * (sin(angle) * ry)
      out.add(pt)
    }
    return out
  }

  private fun hasWideAngularCoverage(
    pts: List<Offset>,
    centroid: Offset,
    minOctants: Int,
  ): Boolean {
    var octantMask = 0
    for (p in pts) {
      val rel = p - centroid
      if (rel.getDistanceSquared() < 9f) continue
      val angle = atan2(rel.y, rel.x) + PI.toFloat() // 0..2PI
      val octant = ((angle / (2f * PI.toFloat())) * 8f).toInt().coerceIn(0, 7)
      octantMask = octantMask or (1 shl octant)
    }
    return Integer.bitCount(octantMask) >= minOctants
  }

  private fun principalAxes(pts: List<Offset>, centroid: Offset): Pair<Offset, Offset> {
    var cxx = 0.0
    var cyy = 0.0
    var cxy = 0.0
    for (p in pts) {
      val dx = (p.x - centroid.x).toDouble()
      val dy = (p.y - centroid.y).toDouble()
      cxx += dx * dx
      cyy += dy * dy
      cxy += dx * dy
    }
    val theta = (0.5 * atan2(2.0 * cxy, cxx - cyy)).toFloat()
    val u = Offset(cos(theta), sin(theta))
    val v = Offset(-sin(theta), cos(theta))
    return u to v
  }

  private fun deduplicate(pts: List<Offset>, minDist: Float): List<Offset> {
    if (pts.isEmpty()) return emptyList()
    val out = ArrayList<Offset>(pts.size)
    val minSq = minDist * minDist
    out.add(pts.first())
    for (i in 1 until pts.size) {
      if ((pts[i] - out.last()).getDistanceSquared() >= minSq) {
        out.add(pts[i])
      }
    }
    if (pts.size > 1 && out.last() != pts.last()) {
      out.add(pts.last())
    }
    return out
  }

  private fun resampleByArcLength(pts: List<Offset>, targetCount: Int): List<Offset> {
    if (pts.size <= 1 || targetCount <= 1) return pts
    val cumDist = FloatArray(pts.size)
    cumDist[0] = 0f
    for (i in 1 until pts.size) {
      cumDist[i] = cumDist[i - 1] + (pts[i] - pts[i - 1]).getDistance()
    }
    val total = cumDist.last()
    if (total <= 1e-4f) return List(targetCount) { pts.first() }

    val out = ArrayList<Offset>(targetCount)
    var segIdx = 0
    for (k in 0 until targetCount) {
      val target = (k.toFloat() / (targetCount - 1).toFloat()) * total
      while (segIdx < pts.size - 2 && cumDist[segIdx + 1] < target) {
        segIdx++
      }
      val segStart = cumDist[segIdx]
      val segEnd = cumDist[segIdx + 1]
      val denom = (segEnd - segStart).coerceAtLeast(1e-5f)
      val frac = ((target - segStart) / denom).coerceIn(0f, 1f)
      val a = pts[segIdx]
      val b = pts[segIdx + 1]
      out.add(Offset(a.x + (b.x - a.x) * frac, a.y + (b.y - a.y) * frac))
    }
    return out
  }

  private fun segmentDeviationStats(
    pts: List<Offset>,
    a: Offset,
    b: Offset,
  ): Pair<Float, Float> {
    var sqSum = 0.0
    var maxDev = 0f
    for (p in pts) {
      val d = sqrt(pointToSegmentDistSq(p, a, b))
      sqSum += d * d
      if (d > maxDev) maxDev = d
    }
    return sqrt(sqSum / pts.size).toFloat() to maxDev
  }

  private fun polygonPerimeterRms(pts: List<Offset>, closedCorners: List<Offset>): Float {
    var sqSum = 0.0
    for (p in pts) {
      var minD2 = Float.POSITIVE_INFINITY
      for (i in 0 until closedCorners.lastIndex) {
        val d2 = pointToSegmentDistSq(p, closedCorners[i], closedCorners[i + 1])
        if (d2 < minD2) minD2 = d2
      }
      sqSum += minD2
    }
    return sqrt(sqSum / pts.size).toFloat()
  }

  private fun pointSetDistanceRms(pts: List<Offset>, polyline: List<Offset>): Float {
    var sqSum = 0.0
    for (p in pts) {
      var minD2 = Float.POSITIVE_INFINITY
      for (i in 0 until polyline.lastIndex) {
        val d2 = pointToSegmentDistSq(p, polyline[i], polyline[i + 1])
        if (d2 < minD2) minD2 = d2
      }
      sqSum += minD2
    }
    return sqrt(sqSum / pts.size).toFloat()
  }

  private fun pointToSegmentDistSq(p: Offset, a: Offset, b: Offset): Float {
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    if (lenSq <= 1e-6f) return (p - a).getDistanceSquared()
    val t = (((p.x - a.x) * abX + (p.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * abX
    val projY = a.y + t * abY
    val dx = p.x - projX
    val dy = p.y - projY
    return dx * dx + dy * dy
  }

  private fun computeCentroid(pts: List<Offset>): Offset {
    var sx = 0.0
    var sy = 0.0
    for (p in pts) {
      sx += p.x
      sy += p.y
    }
    return Offset((sx / pts.size).toFloat(), (sy / pts.size).toFloat())
  }

  private fun polylineLength(pts: List<Offset>): Float {
    var len = 0f
    for (i in 0 until pts.lastIndex) {
      len += (pts[i + 1] - pts[i]).getDistance()
    }
    return len
  }

  private fun cross(a: Offset, b: Offset): Float = a.x * b.y - a.y * b.x

  private fun normalizeOrNull(v: Offset): Offset? {
    val d = v.getDistance()
    return if (d > 1e-4f) Offset(v.x / d, v.y / d) else null
  }

  private fun intersectLines(p1: Offset, d1: Offset, p2: Offset, d2: Offset): Offset? {
    val denom = cross(d1, d2)
    if (abs(denom) < 0.08f) return null
    val diff = p2 - p1
    val t = cross(diff, d2) / denom
    return Offset(p1.x + d1.x * t, p1.y + d1.y * t)
  }

  private data class BoxStats(val width: Float, val height: Float, val diag: Float)

  private fun computeBoundingBox(pts: List<Offset>): BoxStats {
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (p in pts) {
      if (p.x < minX) minX = p.x
      if (p.x > maxX) maxX = p.x
      if (p.y < minY) minY = p.y
      if (p.y > maxY) maxY = p.y
    }
    val w = (maxX - minX).coerceAtLeast(0f)
    val h = (maxY - minY).coerceAtLeast(0f)
    return BoxStats(w, h, hypot(w, h))
  }

  private fun segmentIntersection(
    p1: Offset,
    p2: Offset,
    p3: Offset,
    p4: Offset,
  ): Offset? {
    val d1 = p2 - p1
    val d2 = p4 - p3
    val denom = cross(d1, d2)
    if (abs(denom) < 1e-4f) return null
    val diff = p3 - p1
    val t = cross(diff, d2) / denom
    val u = cross(diff, d1) / denom
    return if (t in 0f..1f && u in 0f..1f) {
      Offset(p1.x + t * d1.x, p1.y + t * d1.y)
    } else {
      null
    }
  }

  private fun medianOf(values: List<Float>): Float? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) * 0.5f
  }
}
