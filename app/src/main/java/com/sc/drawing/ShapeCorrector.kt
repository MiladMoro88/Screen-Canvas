package com.sc.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

enum class RefinedShapeKind {
  LINE,
  V_CORNER,
  ARROW,
  CHECKMARK,
  TRIANGLE,
  RECTANGLE,
  SQUARE,
  ROUNDED_RECTANGLE,
  PARALLELOGRAM,
  TRAPEZOID,
  DIAMOND,
  PENTAGON,
  HEXAGON,
  OCTAGON,
  STAR,
  HEART,
  SEMICIRCLE,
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
  val isFilled: Boolean = false,
)

data class ContextualRefinedShapeResult(
  val refined: RefinedShapeResult,
  val consumedStrokeIds: Set<Long> = emptySet(),
  val insertBeforeStrokeId: Long? = null,
  val additionalShapes: List<RefinedShapeResult> = emptyList(),
)

object ShapeCorrector {

  private const val RESAMPLE_COUNT = 64
  const val MAX_RAW_POINTS_FOR_CORRECTION = 1_600
  const val MAX_DEDUP_POINTS_FOR_CORRECTION = 900
  private const val MAX_PATH_TO_DIAG_RATIO = 24f

  fun refine(
    rawPoints: List<Offset>,
    alignToEightAxis: Boolean = true,
  ): RefinedShapeResult? {
    if (rawPoints.size > MAX_RAW_POINTS_FOR_CORRECTION) return null
    val pts =
      deduplicate(rawPoints, minDist = 1.5f, maxOutSize = MAX_DEDUP_POINTS_FOR_CORRECTION)
        ?: return null
    if (pts.size < 3) return null

    val box = computeBoundingBox(pts)
    val diag = box.diag
    val pathLen = polylineLength(pts)
    if (
      !diag.isFinite() ||
        !pathLen.isFinite() ||
        pathLen < 28f ||
        diag < 20f ||
        pathLen > diag * MAX_PATH_TO_DIAG_RATIO
    ) {
      return null
    }

    val start = pts.first()
    val end = pts.last()
    val endDist = (end - start).getDistance()

    // 0. Check single-stroke: closed shape immediately followed by interior fill scribble
    detectPrefixLoopFollowedByInteriorScribble(pts, diag, pathLen)?.let { filledShape ->
      return filledShape
    }

    val openResampled = resampleByArcLength(pts, RESAMPLE_COUNT)

    // 1. Check clear single-stroke arrows early so long-shaft compact-head arrows aren't
    //    swallowed by LINE (ratio < 1.13) and triangle-headed or short arrows aren't swallowed
    //    by closed-loop detection.
    val earlyArrowCandidate =
      fitArrowCandidate(openResampled, diag, alignToEightAxis = alignToEightAxis)
    if (
      earlyArrowCandidate != null &&
        endDist >= maxOf(22f, diag * 0.28f) &&
        earlyArrowCandidate.normalizedRms <= 0.095f
    ) {
      return earlyArrowCandidate.result
    }

    val closedLoopPts = findClosedLoopSliceOrNull(pts, diag, pathLen)
    val isClosed = closedLoopPts != null

    // 2. Check straight line (only when open)
    if (!isClosed && endDist >= 24f) {
      val (rms, maxDev) = segmentDeviationStats(openResampled, start, end)
      val ratio = pathLen / endDist
      if (
        ratio < 1.15f &&
          maxDev <= maxOf(17f, endDist * 0.095f) &&
          rms <= maxOf(10f, endDist * 0.052f)
      ) {
        val (snappedStart, snappedEnd) =
          if (alignToEightAxis) snapEndpointsTo45DegAxes(start, end) else start to end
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

    // 3. Check closed shapes: Triangle, Rectangle/Square, Rounded Rect, Diamond, Pentagon, Hexagon, Star, Circle, Ellipse
    if (closedLoopPts != null) {
      val loopBox = computeBoundingBox(closedLoopPts)
      val loopResampled = resampleByArcLength(closedLoopPts, RESAMPLE_COUNT)
      val bestClosed =
        detectClosedShape(
          resampled = loopResampled,
          diag = loopBox.diag,
          boxW = loopBox.width,
          boxH = loopBox.height,
          alignToEightAxis = alignToEightAxis,
        )
      if (bestClosed != null) return bestClosed
    }

    // 4. Open shapes: Arrow, Checkmark, V-corner, conic arch, or smoothed multi-bend curve
    return refineOpenShape(
      openResampled = openResampled,
      diag = diag,
      alignToEightAxis = alignToEightAxis,
      precomputedArrow = earlyArrowCandidate,
    )
  }

  fun refineWithContext(
    rawPoints: List<Offset>,
    existingStrokes: List<DrawingStroke>,
    activeTool: DrawingTool,
    activeColor: Color,
    alignToEightAxis: Boolean = true,
    snapScale: Float = 1f,
  ): ContextualRefinedShapeResult? {
    if (rawPoints.size > MAX_RAW_POINTS_FOR_CORRECTION) return null
    val pts =
      deduplicate(rawPoints, minDist = 1.5f, maxOutSize = MAX_DEDUP_POINTS_FOR_CORRECTION)
        ?: return null
    if (pts.size < 3) return null
    val box = computeBoundingBox(pts)
    val diag = box.diag
    val pathLen = polylineLength(pts)
    if (
      !diag.isFinite() ||
        !pathLen.isFinite() ||
        pathLen < 28f ||
        diag < 20f ||
        pathLen > diag * MAX_PATH_TO_DIAG_RATIO
    ) {
      return null
    }

    if (existingStrokes.isNotEmpty() && activeTool != DrawingTool.ERASER) {
      detectContextFillForHollowShape(pts, existingStrokes, activeTool, activeColor)?.let { fillMatch ->
        return fillMatch
      }
    }

    val single = refine(pts, alignToEightAxis = alignToEightAxis)
    if (
      single == null ||
        single.kind == RefinedShapeKind.SMOOTH_CURVE ||
        single.kind == RefinedShapeKind.CONIC_CURVE ||
        single.kind == RefinedShapeKind.V_CORNER
    ) {
      detectMultiShapeSequence(pts, alignToEightAxis = alignToEightAxis)?.let { multi ->
        return multi
      }
    }

    val resolvedSingle = single ?: return null
    val contextSnapped =
      if (existingStrokes.isNotEmpty() && activeTool != DrawingTool.ERASER) {
        snapShapeToExistingContext(resolvedSingle, existingStrokes, snapScale = snapScale)
      } else {
        resolvedSingle
      }
    return ContextualRefinedShapeResult(refined = contextSnapped)
  }

  private fun detectMultiShapeSequence(
    pts: List<Offset>,
    alignToEightAxis: Boolean,
  ): ContextualRefinedShapeResult? {
    if (pts.size < 14) return null
    val totalLen = polylineLength(pts)
    if (totalLen < 96f) return null

    val workPts = if (pts.size > 120) resampleByArcLength(pts, 120) else pts
    val n = workPts.size
    val cumDist = FloatArray(n)
    for (i in 1 until n) {
      cumDist[i] = cumDist[i - 1] + (workPts[i] - workPts[i - 1]).getDistance()
    }

    val detected = extractSequentialClosedShapes(workPts, cumDist, alignToEightAxis, maxShapes = 3)
    if (detected.size < 2) return null

    // Reject if two detections are concentric retraces of the exact same loop
    for (i in 0 until detected.lastIndex) {
      val aPts = detected[i].shape.points
      val bPts = detected[i + 1].shape.points
      val ca = computeCentroid(aPts)
      val cb = computeCentroid(bPts)
      val da = computeBoundingBox(aPts).diag
      val db = computeBoundingBox(bPts).diag
      if ((ca - cb).getDistance() < min(da, db) * 0.25f && abs(da - db) < max(da, db) * 0.20f) {
        return null
      }
    }

    val allSparkles = ArrayList<Offset>()
    detected.forEach { allSparkles.addAll(it.shape.sparkleAnchors) }
    val primary = detected.first().shape.copy(sparkleAnchors = allSparkles.distinct())
    val extras = detected.drop(1).map { it.shape }
    return ContextualRefinedShapeResult(refined = primary, additionalShapes = extras)
  }

  private data class DetectedSubShapeSlice(
    val range: IntRange,
    val shape: RefinedShapeResult,
    val rms: Float,
  )

  private fun extractSequentialClosedShapes(
    pts: List<Offset>,
    cumDist: FloatArray,
    alignToEightAxis: Boolean,
    maxShapes: Int,
  ): List<DetectedSubShapeSlice> {
    val totalLen = cumDist.last()
    if (pts.size < 14 || totalLen < 96f) return emptyList()

    // Find first crisp closed sub-shape near the start of the stroke
    val first = findCleanClosedSubShape(pts, cumDist, searchFromIdx = 0, requireNearStart = true, maxShapesRemaining = maxShapes)
      ?: return emptyList()

    val results = ArrayList<DetectedSubShapeSlice>(maxShapes)
    results.add(first)

    var cursor = first.range.last
    while (results.size < maxShapes && pts.size - cursor >= 8) {
      val remLen = cumDist.last() - cumDist[cursor]
      if (remLen < 42f) break
      val next =
        findCleanClosedSubShape(
          pts = pts,
          cumDist = cumDist,
          searchFromIdx = cursor,
          requireNearStart = false,
          maxShapesRemaining = maxShapes - results.size,
        )
      if (next != null) {
        results.add(next)
        cursor = next.range.last
      } else {
        // Also support finishing with a clean straight line if there's an intentional trailing line after shapes
        val tailSlice = pts.subList(cursor, pts.size)
        val tailBox = computeBoundingBox(tailSlice)
        val tailLen = cumDist.last() - cumDist[cursor]
        if (tailSlice.size >= 3 && tailLen >= 42f && tailBox.diag >= 36f && results.size == 1) {
          val tailRefined = refine(tailSlice, alignToEightAxis = alignToEightAxis)
          if (
            tailRefined != null &&
              tailRefined.kind in
                setOf(
                  RefinedShapeKind.LINE,
                  RefinedShapeKind.ARROW,
                  RefinedShapeKind.TRIANGLE,
                  RefinedShapeKind.RECTANGLE,
                  RefinedShapeKind.SQUARE,
                  RefinedShapeKind.CIRCLE,
                  RefinedShapeKind.ELLIPSE,
                  RefinedShapeKind.PENTAGON,
                  RefinedShapeKind.HEXAGON,
                  RefinedShapeKind.OCTAGON,
                  RefinedShapeKind.DIAMOND,
                  RefinedShapeKind.PARALLELOGRAM,
                  RefinedShapeKind.TRAPEZOID,
                  RefinedShapeKind.HEART,
                  RefinedShapeKind.SEMICIRCLE,
                  RefinedShapeKind.STAR,
                )
          ) {
            results.add(DetectedSubShapeSlice(cursor..pts.lastIndex, tailRefined, 0.05f))
          }
        }
        break
      }
    }

    if (results.size < 2) return emptyList()
    val coveredLoopLen = results.sumOf { (cumDist[it.range.last] - cumDist[it.range.first]).toDouble() }.toFloat()
    val uncoveredTail = cumDist.last() - cumDist[results.last().range.last]
    if (coveredLoopLen < totalLen * 0.50f || uncoveredTail > maxOf(42f, totalLen * 0.25f)) {
      return emptyList()
    }
    return results
  }

  private fun findCleanClosedSubShape(
    pts: List<Offset>,
    cumDist: FloatArray,
    searchFromIdx: Int,
    requireNearStart: Boolean,
    maxShapesRemaining: Int,
  ): DetectedSubShapeSlice? {
    val n = pts.size
    val baseCum = cumDist[searchFromIdx]
    val totalRemLen = cumDist.last() - baseCum
    if (totalRemLen < 44f) return null

    val maxBridgeEndIdx =
      if (requireNearStart) {
        var idx = searchFromIdx
        while (idx < n - 8 && cumDist[idx] - baseCum <= totalRemLen * 0.10f) idx++
        idx
      } else {
        var idx = searchFromIdx
        while (idx < n - 8 && cumDist[idx] - baseCum <= totalRemLen * 0.55f) idx++
        idx
      }

    // Collect local minima of closure distance `(pts[k] - pts[j])` for candidate loop boundaries
    data class LoopSpan(val j: Int, val k: Int, val closeErr: Float, val diag: Float)
    val candidates = ArrayList<LoopSpan>(24)

    for (j in searchFromIdx..maxBridgeEndIdx) {
      val minEnd = j + 6
      val maxEnd = if (maxShapesRemaining > 1 && requireNearStart) n - 8 else n - 1
      var bestKForJ = -1
      var bestCloseDist = Float.POSITIVE_INFINITY
      for (k in minEnd..maxEnd) {
        val loopLen = cumDist[k] - cumDist[j]
        if (loopLen < 44f) continue
        if (requireNearStart && cumDist.last() - cumDist[k] < 42f) break
        val d = (pts[k] - pts[j]).getDistance()
        val quickSpan = (pts[k] - pts[j]).getDistance()
        if (d < bestCloseDist) {
          val subBox = computeBoundingBox(pts.subList(j, k + 1))
          val tol = minOf(48f, maxOf(16f, subBox.diag * 0.22f))
          if (subBox.diag >= 22f && loopLen >= subBox.diag * 1.75f && d <= tol) {
            bestCloseDist = d
            bestKForJ = k
          }
        } else if (bestKForJ >= 0 && quickSpan > bestCloseDist * 2.4f && cumDist[k] - cumDist[bestKForJ] > 28f) {
          // Passed the first closure valley for start index j
          candidates.add(LoopSpan(j, bestKForJ, bestCloseDist, computeBoundingBox(pts.subList(j, bestKForJ + 1)).diag))
          bestKForJ = -1
          bestCloseDist = Float.POSITIVE_INFINITY
        }
      }
      if (bestKForJ >= 0) {
        candidates.add(LoopSpan(j, bestKForJ, bestCloseDist, computeBoundingBox(pts.subList(j, bestKForJ + 1)).diag))
      }
    }

    if (candidates.isEmpty()) return null
    val topCandidates = candidates.sortedBy { it.closeErr }.take(6)
    var bestSlice: DetectedSubShapeSlice? = null
    for (span in topCandidates) {
      val sub = pts.subList(span.j, span.k + 1)
      val subBox = computeBoundingBox(sub)
      if (subBox.diag < 22f) continue
      val resampled = resampleByArcLength(sub, RESAMPLE_COUNT)
      val shape =
        detectClosedShape(
          resampled = resampled,
          diag = subBox.diag,
          boxW = subBox.width,
          boxH = subBox.height,
          maxNormalizedRms = 0.088f,
        ) ?: continue
      val score = pointSetDistanceRms(resampled, shape.points) / subBox.diag
      if (bestSlice == null || score < bestSlice.rms) {
        bestSlice = DetectedSubShapeSlice(span.j..span.k, shape, score)
      }
    }
    return bestSlice
  }

  private fun snapShapeToExistingContext(
    shape: RefinedShapeResult,
    existingStrokes: List<DrawingStroke>,
    snapScale: Float = 1f,
  ): RefinedShapeResult {
    if (
      shape.kind != RefinedShapeKind.LINE &&
        shape.kind != RefinedShapeKind.ARROW &&
        shape.kind != RefinedShapeKind.V_CORNER
    ) {
      return shape
    }

    val anchorVertices = ArrayList<Offset>(64)
    val sharpSegments = ArrayList<Pair<Offset, Offset>>(64)
    for (stroke in existingStrokes) {
      if (stroke.isEraser || stroke.points.size < 2) continue
      anchorVertices.add(stroke.points.first())
      anchorVertices.add(stroke.points.last())
      if (stroke.useSharpSegments && stroke.points.size <= 16) {
        for (i in 0 until stroke.points.lastIndex) {
          val a = stroke.points[i]
          val b = stroke.points[i + 1]
          anchorVertices.add(a)
          sharpSegments.add(a to b)
        }
      } else if (stroke.points.size == 2) {
        sharpSegments.add(stroke.points[0] to stroke.points[1])
      }
    }
    if (anchorVertices.isEmpty() && sharpSegments.isEmpty()) return shape

    val safeSnapScale = snapScale.coerceIn(0.25f, 2.5f)
    val vertexThresh = 14f * safeSnapScale
    val segThresh = 10f * safeSnapScale

    fun snapPoint(pt: Offset): Offset {
      var bestVertex: Offset? = null
      var bestVertexD2 = vertexThresh * vertexThresh
      for (v in anchorVertices) {
        val d2 = (pt - v).getDistanceSquared()
        if (d2 in 0.01f..bestVertexD2) {
          bestVertexD2 = d2
          bestVertex = v
        }
      }
      if (bestVertex != null) return bestVertex

      var bestProj: Offset? = null
      var bestSegD2 = segThresh * segThresh
      for ((a, b) in sharpSegments) {
        val abX = b.x - a.x
        val abY = b.y - a.y
        val lenSq = abX * abX + abY * abY
        if (lenSq < 4f) continue
        val t = (((pt.x - a.x) * abX + (pt.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
        val proj = Offset(a.x + t * abX, a.y + t * abY)
        val d2 = (pt - proj).getDistanceSquared()
        if (d2 in 0.01f..bestSegD2) {
          bestSegD2 = d2
          bestProj = proj
        }
      }
      return bestProj ?: pt
    }

    return when (shape.kind) {
      RefinedShapeKind.LINE -> {
        if (shape.points.size != 2) return shape
        val s0 = snapPoint(shape.points[0])
        val s1 = snapPoint(shape.points[1])
        if ((s1 - s0).getDistance() < 18f) return shape
        val mid = Offset((s0.x + s1.x) * 0.5f, (s0.y + s1.y) * 0.5f)
        shape.copy(
          points = listOf(s0, s1),
          sparkleAnchors = listOf(s0, mid, s1),
        )
      }
      RefinedShapeKind.ARROW -> {
        if (shape.points.size < 5) return shape
        val start = shape.points[0]
        val tip = shape.points[1]
        val left = shape.points[2]
        val right = shape.points[4]
        val snappedStart = snapPoint(start)
        if ((tip - snappedStart).getDistance() < 24f) return shape
        shape.copy(
          points = listOf(snappedStart, tip, left, tip, right),
          sparkleAnchors = listOf(snappedStart, tip, left, right),
        )
      }
      RefinedShapeKind.V_CORNER -> {
        if (shape.points.size != 3) return shape
        val s0 = snapPoint(shape.points[0])
        val corner = snapPoint(shape.points[1])
        val s2 = snapPoint(shape.points[2])
        if ((s0 - corner).getDistance() < 16f || (s2 - corner).getDistance() < 16f) return shape
        val snappedPoly = listOf(s0, corner, s2)
        shape.copy(
          points = snappedPoly,
          sparkleAnchors = snappedPoly,
        )
      }
    }
  }

  private fun detectContextFillForHollowShape(
    pts: List<Offset>,
    existingStrokes: List<DrawingStroke>,
    activeTool: DrawingTool,
    activeColor: Color,
  ): ContextualRefinedShapeResult? {
    if (pts.size < 5) return null
    val scribbleBox = computeBoundingBox(pts)
    val scribbleLen = polylineLength(pts)
    if (scribbleLen < 28f || scribbleBox.diag < 14f) return null

    // Analyze stroke oscillation / hatching character before scanning containers
    val stats = analyzeScribbleMotion(pts, scribbleBox.diag)
    if (stats.reversals < 2) return null
    val endDist = (pts.last() - pts.first()).getDistance()
    val lengthToChordRatio = scribbleLen / max(1f, endDist)
    val looksLikeHatchOrScribble =
      (stats.reversals >= 3 && (stats.turnAlternations >= 1 || lengthToChordRatio >= 1.55f)) ||
        (stats.reversals >= 2 && stats.turnAlternations >= 1 && lengthToChordRatio >= 1.65f)
    if (!looksLikeHatchOrScribble) return null

    // Do not intercept if the user clearly drew a crisp recognized shape (like a Star or Arrow or Circle)
    val direct = refine(pts)
    if (
      direct != null &&
        direct.kind != RefinedShapeKind.SMOOTH_CURVE &&
        direct.kind != RefinedShapeKind.CONIC_CURVE &&
        direct.kind != RefinedShapeKind.V_CORNER
    ) {
      if (direct.isFilled) {
        return ContextualRefinedShapeResult(refined = direct)
      }
      // If a small closed circle/square/triangle/star/arrow matched very cleanly, keep it as that shape
      // unless it's a heavy zig-zag (reversals >= 4) that only crudely mimicked something.
      if (stats.reversals <= 3) {
        return null
      }
    }

    // Scan topmost existing hollow closed shapes
    for (i in existingStrokes.lastIndex downTo 0) {
      val candidate = existingStrokes[i]
      if (candidate.isEraser || candidate.isFilled || candidate.points.size < 4) continue
      val poly = extractClosedPolygonForStroke(candidate) ?: continue
      val targetBox = computeBoundingBox(poly)
      if (min(targetBox.width, targetBox.height) < 20f || targetBox.diag < 28f) continue
      if (scribbleLen < maxOf(28f, targetBox.diag * 0.36f)) continue

      val spanFrac =
        maxOf(
          scribbleBox.width / targetBox.width.coerceAtLeast(1f),
          scribbleBox.height / targetBox.height.coerceAtLeast(1f),
        )
      if (spanFrac < 0.22f) continue

      val borderTol = maxOf(14f, candidate.strokeWidthPx * 0.65f + targetBox.diag * 0.085f)
      var nearOrInsideCount = 0
      var strictInsideCount = 0
      val sampled =
        if (pts.size > 48) resampleByArcLength(pts, 48) else pts
      for (p in sampled) {
        val inside = isPointInPolygon(p, poly)
        if (inside) {
          strictInsideCount++
          nearOrInsideCount++
        } else if (minDistToPolygonEdges(p, poly) <= borderTol) {
          nearOrInsideCount++
        }
      }

      val insideOrBorderRatio = nearOrInsideCount.toFloat() / sampled.size.toFloat()
      val strictInsideRatio = strictInsideCount.toFloat() / sampled.size.toFloat()
      if (insideOrBorderRatio >= 0.70f && strictInsideRatio >= 0.38f) {
        val cleanClosedPts = buildClosedShapePointsForStroke(poly)
        val sameToolAndColor =
          candidate.tool == activeTool && colorsMatchRgb(candidate.color, activeColor)
        val anchors = pickSparkleAnchors(cleanClosedPts, maxCount = 5)
        val refinedFill =
          RefinedShapeResult(
            kind = inferClosedKindFromStroke(candidate),
            points = cleanClosedPts,
            useSharpSegments = candidate.useSharpSegments,
            sparkleAnchors = anchors,
            isFilled = true,
          )
        return if (sameToolAndColor) {
          ContextualRefinedShapeResult(
            refined = refinedFill,
            consumedStrokeIds = setOf(candidate.id),
            insertBeforeStrokeId = null,
          )
        } else {
          ContextualRefinedShapeResult(
            refined = refinedFill,
            consumedStrokeIds = emptySet(),
            insertBeforeStrokeId = candidate.id,
          )
        }
      }
    }
    return null
  }

  private fun colorsMatchRgb(a: Color, b: Color): Boolean {
    val aRgb = a.toArgb() and 0x00FFFFFF
    val bRgb = b.toArgb() and 0x00FFFFFF
    return aRgb == bRgb
  }

  private fun inferClosedKindFromStroke(stroke: DrawingStroke): RefinedShapeKind {
    val count = stroke.points.size
    return when {
      stroke.useSharpSegments && count == 4 -> RefinedShapeKind.TRIANGLE
      stroke.useSharpSegments && count == 5 -> RefinedShapeKind.RECTANGLE
      stroke.useSharpSegments && count == 6 -> RefinedShapeKind.PENTAGON
      stroke.useSharpSegments && count == 7 -> RefinedShapeKind.HEXAGON
      stroke.useSharpSegments && count == 9 -> RefinedShapeKind.OCTAGON
      stroke.useSharpSegments && count == 11 -> RefinedShapeKind.STAR
      else -> RefinedShapeKind.CIRCLE
    }
  }

  private fun buildClosedShapePointsForStroke(poly: List<Offset>): List<Offset> {
    if (poly.size < 3) return poly
    val first = poly.first()
    val last = poly.last()
    return if ((first - last).getDistanceSquared() <= 1f) {
      poly
    } else {
      poly + listOf(first)
    }
  }

  private fun extractClosedPolygonForStroke(stroke: DrawingStroke): List<Offset>? {
    val raw = stroke.points
    if (raw.size < 4) return null
    val box = computeBoundingBox(raw)
    if (box.diag < 20f) return null
    val closeTol = maxOf(22f, stroke.strokeWidthPx * 0.7f + box.diag * 0.14f)
    if ((raw.first() - raw.last()).getDistance() <= closeTol) {
      return raw
    }
    return findClosedLoopSliceOrNull(raw, box.diag, polylineLength(raw))
  }

  private fun detectPrefixLoopFollowedByInteriorScribble(
    pts: List<Offset>,
    diag: Float,
    pathLen: Float,
  ): RefinedShapeResult? {
    if (pts.size < 14 || pathLen < 70f) return null

    val cumDist = FloatArray(pts.size)
    for (i in 1 until pts.size) {
      cumDist[i] = cumDist[i - 1] + (pts[i] - pts[i - 1]).getDistance()
    }

    var jEnd = 0
    while (jEnd < pts.lastIndex && cumDist[jEnd] <= pathLen * 0.16f && jEnd <= pts.size / 5) {
      jEnd++
    }

    var bestJ = -1
    var bestK = -1
    var bestClosureErr = Float.POSITIVE_INFINITY

    // Look for the earliest closure point k followed by a meaningful interior scribble tail
    val minTailLen = maxOf(34f, diag * 0.42f)
    for (k in 6 until pts.lastIndex - 4) {
      val tailLen = pathLen - cumDist[k]
      if (tailLen < minTailLen) break

      val pk = pts[k]
      for (j in 0..min(jEnd, k - 5)) {
        val loopLen = cumDist[k] - cumDist[j]
        if (loopLen < maxOf(48f, diag * 1.45f)) continue
        val loopSlice = pts.subList(j, k + 1)
        val loopBox = computeBoundingBox(loopSlice)
        if (loopBox.diag < maxOf(24f, diag * 0.55f)) continue
        val closeTol = minOf(48f, maxOf(18f, loopBox.diag * 0.17f))
        val dist = (pk - pts[j]).getDistance()
        if (dist <= closeTol && dist < bestClosureErr) {
          val tailSlice = pts.subList(k, pts.size)
          if (isTailInteriorScribble(tailSlice, loopSlice, loopBox)) {
            bestClosureErr = dist
            bestJ = j
            bestK = k
          }
        }
      }
      if (bestK >= 0) break
    }

    if (bestJ < 0 || bestK <= bestJ + 4) return null
    val loopSlice = pts.subList(bestJ, bestK + 1)
    val loopBox = computeBoundingBox(loopSlice)
    val loopResampled = resampleByArcLength(loopSlice, RESAMPLE_COUNT)
    val closedShape =
      detectClosedShape(
        resampled = loopResampled,
        diag = loopBox.diag,
        boxW = loopBox.width,
        boxH = loopBox.height,
      ) ?: return null
    return closedShape.copy(isFilled = true)
  }

  private fun isTailInteriorScribble(
    tail: List<Offset>,
    loopPoly: List<Offset>,
    loopBox: BoxStats,
  ): Boolean {
    if (tail.size < 5) return false
    val stats = analyzeScribbleMotion(tail, loopBox.diag)
    if (stats.reversals < 2) return false
    val pad = maxOf(14f, loopBox.diag * 0.11f)
    var nearOrInside = 0
    var strictInside = 0
    for (p in tail) {
      if (isPointInPolygon(p, loopPoly)) {
        strictInside++
        nearOrInside++
      } else if (minDistToPolygonEdges(p, loopPoly) <= pad) {
        nearOrInside++
      }
    }
    val nearRatio = nearOrInside.toFloat() / tail.size.toFloat()
    val strictRatio = strictInside.toFloat() / tail.size.toFloat()
    return nearRatio >= 0.68f && strictRatio >= 0.30f
  }

  private data class ScribbleMotionStats(
    val reversals: Int,
    val turnAlternations: Int,
  )

  private fun analyzeScribbleMotion(pts: List<Offset>, diag: Float): ScribbleMotionStats {
    val chordPts =
      deduplicate(pts, minDist = maxOf(7f, diag * 0.055f), maxOutSize = MAX_DEDUP_POINTS_FOR_CORRECTION)
        ?: return ScribbleMotionStats(0, 0)
    if (chordPts.size < 4) return ScribbleMotionStats(0, 0)
    var reversals = 0
    var turnAlternations = 0
    var lastTurnSign = 0
    var prevVec = chordPts[1] - chordPts[0]
    for (i in 1 until chordPts.lastIndex) {
      val nextVec = chordPts[i + 1] - chordPts[i]
      val prevLen = prevVec.getDistance()
      val nextLen = nextVec.getDistance()
      if (prevLen > 1e-3f && nextLen > 1e-3f) {
        val dot = (prevVec.x * nextVec.x + prevVec.y * nextVec.y) / (prevLen * nextLen)
        val crossVal = (prevVec.x * nextVec.y - prevVec.y * nextVec.x) / (prevLen * nextLen)
        if (dot < 0.22f) {
          reversals++
        }
        val sign =
          when {
            crossVal > 0.18f -> 1
            crossVal < -0.18f -> -1
            else -> 0
          }
        if (sign != 0) {
          if (lastTurnSign != 0 && sign != lastTurnSign) {
            turnAlternations++
          }
          lastTurnSign = sign
        }
        prevVec = nextVec
      }
    }
    return ScribbleMotionStats(reversals = reversals, turnAlternations = turnAlternations)
  }

  private fun findClosedLoopSliceOrNull(
    pts: List<Offset>,
    diag: Float,
    pathLen: Float,
  ): List<Offset>? {
    if (pts.size < 6 || pathLen < diag * 1.70f) return null

    val closeDist = minOf(42f, maxOf(16f, minOf(diag * 0.13f, pathLen * 0.08f)))
    val endDist = (pts.last() - pts.first()).getDistance()
    if (endDist <= closeDist && pathLen >= diag * 1.80f) {
      return pts
    }

    val cumDist = FloatArray(pts.size)
    for (i in 1 until pts.size) {
      cumDist[i] = cumDist[i - 1] + (pts[i] - pts[i - 1]).getDistance()
    }

    val earlyLimit = pathLen * 0.35f
    val lateStart = pathLen * 0.58f
    val minLoopLen = diag * 1.75f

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
    maxNormalizedRms: Float = 0.105f,
    alignToEightAxis: Boolean = true,
  ): RefinedShapeResult? {
    val closedPts = resampled.dropLast(1) + listOf(resampled.first())
    val centroid = computeCentroid(resampled)

    val circleCandidate = fitCircleCandidate(resampled, centroid, diag)
    val ellipseCandidate = fitEllipseCandidate(resampled, centroid, diag)
    val triangleCandidate = fitTriangleCandidate(resampled, closedPts, centroid, diag, boxW, boxH)
    val rectCandidate = fitRectCandidate(resampled, diag)
    val roundedRectCandidate =
      fitRoundedRectCandidate(
        pts = resampled,
        diag = diag,
        sharpRectRms = rectCandidate?.normalizedRms,
        roundFitRms = minOf(
          circleCandidate?.normalizedRms ?: Float.POSITIVE_INFINITY,
          ellipseCandidate?.normalizedRms ?: Float.POSITIVE_INFINITY,
        ),
      )
    val diamondCandidate = fitDiamondCandidate(resampled, diag)
    val parallelogramCandidate =
      fitParallelogramCandidate(
        pts = resampled,
        diag = diag,
        rectRms = rectCandidate?.normalizedRms,
        diamondRms = diamondCandidate?.normalizedRms,
      )
    val trapezoidCandidate =
      fitTrapezoidCandidate(
        pts = resampled,
        diag = diag,
        rectRms = rectCandidate?.normalizedRms,
        triangleRms = triangleCandidate?.normalizedRms,
      )
    val pentagonCandidate =
      fitRegularPolygonCandidate(
        pts = resampled,
        centroid = centroid,
        diag = diag,
        sides = 5,
        kind = RefinedShapeKind.PENTAGON,
        circleRms = circleCandidate?.normalizedRms,
      )
    val hexagonCandidate =
      fitRegularPolygonCandidate(
        pts = resampled,
        centroid = centroid,
        diag = diag,
        sides = 6,
        kind = RefinedShapeKind.HEXAGON,
        circleRms = circleCandidate?.normalizedRms,
      )
    val octagonCandidate =
      fitRegularPolygonCandidate(
        pts = resampled,
        centroid = centroid,
        diag = diag,
        sides = 8,
        kind = RefinedShapeKind.OCTAGON,
        circleRms = circleCandidate?.normalizedRms,
      )
    val starCandidate = fitStarCandidate(resampled, centroid, diag)
    val heartCandidate = fitHeartCandidate(resampled, diag)
    val semicircleCandidate =
      fitSemicircleCandidate(
        pts = resampled,
        diag = diag,
        rectRms = rectCandidate?.normalizedRms,
        triangleRms = triangleCandidate?.normalizedRms,
        ellipseRms = ellipseCandidate?.normalizedRms,
      )

    val candidates =
      listOfNotNull(
        starCandidate,
        heartCandidate,
        semicircleCandidate,
        triangleCandidate,
        diamondCandidate,
        parallelogramCandidate,
        trapezoidCandidate,
        rectCandidate,
        roundedRectCandidate,
        pentagonCandidate,
        hexagonCandidate,
        octagonCandidate,
        circleCandidate,
        ellipseCandidate,
      )
    if (candidates.isEmpty()) return null
    val hasStrongStraightPoly =
      candidates.any {
        it.result.useSharpSegments && it.normalizedRms <= 0.085f
      }
    val winner =
      candidates.minByOrNull { cand ->
        val kind = cand.result.kind
        // Prefer straight/polygonal shapes over ellipses/circles when a clean polygon fits
        // (e.g. elongated rectangles must never be swallowed by ellipse fits).
        when {
          kind == RefinedShapeKind.ELLIPSE && hasStrongStraightPoly -> cand.normalizedRms * 1.38f
          kind == RefinedShapeKind.ELLIPSE && rectCandidate != null -> cand.normalizedRms * 1.25f
          kind == RefinedShapeKind.CIRCLE && hasStrongStraightPoly -> cand.normalizedRms * 1.18f
          kind == RefinedShapeKind.ROUNDED_RECTANGLE && rectCandidate != null && rectCandidate.normalizedRms <= 0.075f ->
            cand.normalizedRms * 1.12f
          else -> cand.normalizedRms
        }
      } ?: return null
    if (winner.normalizedRms > maxNormalizedRms) return null
    return if (alignToEightAxis) {
      alignShapeToEightAxis(winner.result)
    } else {
      winner.result
    }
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

    if (min(rx, ry) / max(rx, ry) >= 0.76f) return null

    // Reject elongated rectangles/bars whose points concentrate far out in the corners or along
    // flat parallel sides before scoring an ellipse fit.
    var rectCornerHits = 0
    for (p in pts) {
      val rel = p - center
      val u = abs(rel.x * uAxis.x + rel.y * uAxis.y)
      val v = abs(rel.x * vAxis.x + rel.y * vAxis.y)
      val normSq = (u / rx) * (u / rx) + (v / ry) * (v / ry)
      if (normSq > 1.22f && u > rx * 0.68f && v > ry * 0.68f) {
        rectCornerHits++
      }
    }
    if (rectCornerHits >= max(3, pts.size / 14)) return null

    // Use first-order Euclidean (Sampson) distance to the ellipse rather than multiplying by
    // min(rx, ry), which previously gave artificially tiny RMS scores to elongated rectangles.
    var sqSum = 0.0
    for (p in pts) {
      val rel = p - center
      val u = rel.x * uAxis.x + rel.y * uAxis.y
      val v = rel.x * vAxis.x + rel.y * vAxis.y
      val fu = u / rx
      val fv = v / ry
      val f = fu * fu + fv * fv - 1f
      val gradLen = hypot(2f * fu / rx, 2f * fv / ry)
      val err =
        if (gradLen > 1e-4f) {
          abs(f) / gradLen
        } else {
          abs(hypot(fu, fv) - 1f) * min(rx, ry)
        }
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

  private fun fitDiamondCandidate(
    pts: List<Offset>,
    diag: Float,
  ): ScoredShape? {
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
    val w = maxX - minX
    val h = maxY - minY
    if (min(w, h) < 18f) return null

    // Median-filter cardinal tip bands so slight hand wobble keeps clean symmetry
    val bandX = w * 0.14f
    val bandY = h * 0.14f
    val topY = medianOf(pts.filter { abs(it.x - (minX + maxX) * 0.5f) <= bandX && it.y <= (minY + maxY) * 0.5f }.map { it.y }) ?: minY
    val bottomY = medianOf(pts.filter { abs(it.x - (minX + maxX) * 0.5f) <= bandX && it.y >= (minY + maxY) * 0.5f }.map { it.y }) ?: maxY
    val leftX = medianOf(pts.filter { abs(it.y - (minY + maxY) * 0.5f) <= bandY && it.x <= (minX + maxX) * 0.5f }.map { it.x }) ?: minX
    val rightX = medianOf(pts.filter { abs(it.y - (minY + maxY) * 0.5f) <= bandY && it.x >= (minX + maxX) * 0.5f }.map { it.x }) ?: maxX

    val cx = (leftX + rightX) * 0.5f
    val cy = (topY + bottomY) * 0.5f
    val rx = (rightX - leftX) * 0.5f
    val ry = (bottomY - topY) * 0.5f
    if (min(rx, ry) < 10f) return null

    // Require all 4 cardinal tips to actually exist near their positions (distinguishes from circles/rects)
    val topPt = Offset(cx, cy - ry)
    val rightPt = Offset(cx + rx, cy)
    val bottomPt = Offset(cx, cy + ry)
    val leftPt = Offset(cx - rx, cy)
    val tips = listOf(topPt, rightPt, bottomPt, leftPt)
    val tipTolSq = (min(rx, ry) * 0.42f).let { it * it }
    for (tip in tips) {
      if (pts.none { (it - tip).getDistanceSquared() <= tipTolSq }) {
        return null
      }
    }

    val corners = listOf(topPt, rightPt, bottomPt, leftPt, topPt)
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
    val minEdgeSupport = max(2, pts.size / 14)
    if (edgeCounts.any { it < minEdgeSupport }) return null

    // Ensure midpoint of each edge is straight (clearly closer to the diamond edge than circumcircle)
    val rms = sqrt(sqSum / pts.size).toFloat() / diag
    if (rms > 0.075f) return null

    // Check outer AABB corners stay clear so axis-aligned Square/Rect never matches Diamond
    val aabbCorners =
      listOf(
        Offset(cx - rx, cy - ry),
        Offset(cx + rx, cy - ry),
        Offset(cx + rx, cy + ry),
        Offset(cx - rx, cy + ry),
      )
    val clearThresh = min(rx, ry) * 0.34f
    val cornerHits = aabbCorners.count { corner -> pts.any { (it - corner).getDistance() < clearThresh } }
    if (cornerHits > 1) return null

    // Slight preference over a 45-degree-rotated SQUARE so cardinal diamonds consistently win as DIAMOND
    return ScoredShape(
      normalizedRms = rms * 0.94f,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.DIAMOND,
          points = corners,
          useSharpSegments = true,
          sparkleAnchors = tips,
        ),
    )
  }

  private fun fitRectCandidate(
    pts: List<Offset>,
    diag: Float,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    val (pcaU, _) = principalAxes(pts, centroid)
    val pcaAngle = atan2(pcaU.y, pcaU.x)

    val angleCandidates = mutableListOf(0f, pcaAngle)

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

  private fun fitRoundedRectCandidate(
    pts: List<Offset>,
    diag: Float,
    sharpRectRms: Float?,
    roundFitRms: Float,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    val (pcaU, _) = principalAxes(pts, centroid)
    val pcaAngle = atan2(pcaU.y, pcaU.x)

    var bestScored: ScoredShape? = null
    for (theta in listOf(0f, pcaAngle).distinct()) {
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
      if (min(spanU, spanV) < 28f) continue

      val bandU = spanU * 0.14f
      val bandV = spanV * 0.14f
      val leftU = medianOf(us.filter { it <= rawMinU + bandU }) ?: rawMinU
      val rightU = medianOf(us.filter { it >= rawMaxU - bandU }) ?: rawMaxU
      val topV = medianOf(vs.filter { it <= rawMinV + bandV }) ?: rawMinV
      val bottomV = medianOf(vs.filter { it >= rawMaxV - bandV }) ?: rawMaxV

      val w = rightU - leftU
      val h = bottomV - topV
      if (min(w, h) < 24f) continue

      val centerU = (leftU + rightU) * 0.5f
      val centerV = (topV + bottomV) * 0.5f
      val boxCenter = centroid + uAxis * centerU + vAxis * centerV
      val halfW = w * 0.5f
      val halfH = h * 0.5f
      val minDim = min(w, h)

      // Check that corners are visibly pulled inward compared to sharp box corners
      val sharpCornerMinDists =
        listOf(
          Offset(-halfW, -halfH),
          Offset(halfW, -halfH),
          Offset(halfW, halfH),
          Offset(-halfW, halfH),
        ).map { cornerUV ->
          var minD = Float.POSITIVE_INFINITY
          for (i in pts.indices) {
            val d = hypot(us[i] - centerU - cornerUV.x, vs[i] - centerV - cornerUV.y)
            if (d < minD) minD = d
          }
          minD
        }
      val roundedCornerCount = sharpCornerMinDists.count { it >= minDim * 0.052f }
      if (roundedCornerCount < 3) continue

      // Also verify side straightness: points along the middle 36% of edges stay near the outer rectangle border
      var midEdgeSamples = 0
      var midEdgeFlatSum = 0f
      for (i in pts.indices) {
        val du = us[i] - centerU
        val dv = vs[i] - centerV
        if (abs(du) < halfW * 0.42f) {
          midEdgeSamples++
          midEdgeFlatSum += abs(abs(dv) - halfH)
        } else if (abs(dv) < halfH * 0.42f) {
          midEdgeSamples++
          midEdgeFlatSum += abs(abs(du) - halfW)
        }
      }
      if (midEdgeSamples < max(8, pts.size / 6)) continue
      val meanFlatErr = (midEdgeFlatSum / midEdgeSamples) / diag
      if (meanFlatErr > 0.036f) continue

      for (frac in floatArrayOf(0.16f, 0.22f, 0.28f)) {
        val cornerR = (minDim * frac).coerceIn(6f, minDim * 0.34f)
        val roundedPts =
          generateRoundedRectPoints(
            center = boxCenter,
            uAxis = uAxis,
            vAxis = vAxis,
            halfW = halfW,
            halfH = halfH,
            cornerRadius = cornerR,
            arcSteps = 5,
          )
        val rmsA = pointSetDistanceRms(pts, roundedPts)
        val rmsB = pointSetDistanceRms(roundedPts, pts)
        var normRms = maxOf(rmsA, rmsB * 0.92f) / diag
        if (theta == 0f) normRms *= 0.97f

        if (normRms > 0.068f) continue
        if (sharpRectRms != null && normRms > sharpRectRms * 0.80f) continue
        if (normRms > roundFitRms * 0.80f) continue

        val anchors =
          listOf(
            boxCenter + uAxis * (-halfW) + vAxis * (-halfH),
            boxCenter + uAxis * halfW + vAxis * (-halfH),
            boxCenter + uAxis * halfW + vAxis * halfH,
            boxCenter + uAxis * (-halfW) + vAxis * halfH,
          )
        val cand =
          ScoredShape(
            normalizedRms = normRms,
            result =
              RefinedShapeResult(
                kind = RefinedShapeKind.ROUNDED_RECTANGLE,
                points = roundedPts,
                useSharpSegments = false,
                sparkleAnchors = anchors,
              ),
          )
        if (bestScored == null || cand.normalizedRms < bestScored.normalizedRms) {
          bestScored = cand
        }
      }
    }
    return bestScored
  }

  private fun generateRoundedRectPoints(
    center: Offset,
    uAxis: Offset,
    vAxis: Offset,
    halfW: Float,
    halfH: Float,
    cornerRadius: Float,
    arcSteps: Int,
  ): List<Offset> {
    val r = cornerRadius.coerceAtMost(min(halfW, halfH) * 0.92f)
    val corners =
      listOf(
        Triple(Offset(halfW - r, -halfH + r), -PI.toFloat() / 2f, 0f),
        Triple(Offset(halfW - r, halfH - r), 0f, PI.toFloat() / 2f),
        Triple(Offset(-halfW + r, halfH - r), PI.toFloat() / 2f, PI.toFloat()),
        Triple(Offset(-halfW + r, -halfH + r), PI.toFloat(), 1.5f * PI.toFloat()),
      )
    val out = ArrayList<Offset>((arcSteps + 1) * 4 + 1)
    for ((arcCenterUV, startAng, endAng) in corners) {
      for (s in 0..arcSteps) {
        val ang = startAng + (endAng - startAng) * (s.toFloat() / arcSteps.toFloat())
        val uv = arcCenterUV + Offset(cos(ang) * r, sin(ang) * r)
        out.add(center + uAxis * uv.x + vAxis * uv.y)
      }
    }
    out.add(out.first())
    return out
  }

  private fun fitRegularPolygonCandidate(
    pts: List<Offset>,
    centroid: Offset,
    diag: Float,
    sides: Int,
    kind: RefinedShapeKind,
    circleRms: Float?,
  ): ScoredShape? {
    if (!hasWideAngularCoverage(pts, centroid, minOctants = 7)) return null
    val radii = FloatArray(pts.size)
    val angles = FloatArray(pts.size)
    var minR = Float.POSITIVE_INFINITY
    var maxR = 0f
    var sumR = 0f
    for (i in pts.indices) {
      val rel = pts[i] - centroid
      val r = rel.getDistance()
      radii[i] = r
      angles[i] = atan2(rel.y, rel.x)
      if (r < minR) minR = r
      if (r > maxR) maxR = r
      sumR += r
    }
    val meanR = sumR / pts.size
    if (meanR < 14f || minR / max(1f, maxR) < 0.56f) return null

    val sectorStep = (2f * PI.toFloat()) / sides
    val inRadiusScale = cos(PI.toFloat() / sides)
    val nominalVertexR = meanR / ((1f + inRadiusScale) * 0.5f)
    val twoPi = 2f * PI.toFloat()

    var bestPhi = -PI.toFloat() * 0.5f
    var bestRadius = nominalVertexR
    var bestRms = Float.POSITIVE_INFINITY

    val uprightPhi = -PI.toFloat() * 0.5f
    val coarseAngles = ArrayList<Float>(37)
    for (step in 0 until 36) {
      coarseAngles.add(uprightPhi + sectorStep * (step.toFloat() / 36f))
    }

    fun evaluate(phi0: Float, radius: Float): Float {
      val corners = ArrayList<Offset>(sides + 1)
      for (k in 0 until sides) {
        val a = phi0 + k * sectorStep
        corners.add(centroid + Offset(cos(a) * radius, sin(a) * radius))
      }
      corners.add(corners.first())
      return polygonPerimeterRms(pts, corners) / diag
    }

    for (phiCand in coarseAngles) {
      for (rScale in floatArrayOf(0.95f, 1.0f, 1.05f, 1.10f)) {
        val rCand = nominalVertexR * rScale
        val err = evaluate(phiCand, rCand)
        if (err < bestRms) {
          bestRms = err
          bestPhi = phiCand
          bestRadius = rCand
        }
      }
    }

    // Refine locally & snap gently to upright if within 10 degrees of -PI/2
    val baseBestPhi = bestPhi
    for (dIdx in -5..5) {
      val phiCand = baseBestPhi + (dIdx * (1.2f * PI.toFloat() / 180f))
      val err = evaluate(phiCand, bestRadius)
      if (err < bestRms) {
        bestRms = err
        bestPhi = phiCand
      }
    }

    val diffFromUpright =
      abs(((bestPhi - uprightPhi + sectorStep * 0.5f).mod(sectorStep)) - sectorStep * 0.5f)
    if (diffFromUpright <= 10f * (PI.toFloat() / 180f)) {
      val uprightErr = evaluate(uprightPhi, bestRadius)
      if (uprightErr <= bestRms * 1.08f) {
        bestPhi = uprightPhi
        bestRms = uprightErr
      }
    }

    if (bestRms > 0.068f) return null
    val maxCircleRatio = if (sides >= 8) 0.72f else 0.78f
    if (circleRms != null && bestRms > circleRms * maxCircleRatio) return null

    // Check corner-vs-mid-edge radial signature to avoid stealing smoothed circles
    val halfSector = sectorStep * 0.5f
    var vertexRSum = 0f
    var vertexCount = 0
    var midRSum = 0f
    var midCount = 0
    for (i in pts.indices) {
      val phase = ((angles[i] - bestPhi).mod(twoPi))
      val inSector = phase.mod(sectorStep)
      val distToVertexAng = min(inSector, sectorStep - inSector)
      val distToMidAng = abs(inSector - halfSector)
      if (distToVertexAng <= sectorStep * 0.20f) {
        vertexRSum += radii[i]
        vertexCount++
      } else if (distToMidAng <= sectorStep * 0.20f) {
        midRSum += radii[i]
        midCount++
      }
    }
    if (vertexCount < sides || midCount < sides) return null
    val vertexToMidRatio = (vertexRSum / vertexCount) / max(1f, (midRSum / midCount))
    val minExpectedRatio =
      when {
        sides <= 5 -> 1.07f
        sides >= 8 -> 1.028f
        else -> 1.045f
      }
    if (vertexToMidRatio < minExpectedRatio) return null

    // Verify all edges have point support
    val vertices =
      (0 until sides).map { k ->
        val a = bestPhi + k * sectorStep
        centroid + Offset(cos(a) * bestRadius, sin(a) * bestRadius)
      }
    val closedCorners = vertices + listOf(vertices.first())
    val edgeCounts = IntArray(sides)
    for (p in pts) {
      var minD2 = Float.POSITIVE_INFINITY
      var bestE = 0
      for (e in 0 until sides) {
        val d2 = pointToSegmentDistSq(p, closedCorners[e], closedCorners[e + 1])
        if (d2 < minD2) {
          minD2 = d2
          bestE = e
        }
      }
      edgeCounts[bestE]++
    }
    val minSupport = max(2, pts.size / (sides * 3))
    if (edgeCounts.any { it < minSupport }) return null

    return ScoredShape(
      normalizedRms = bestRms,
      result =
        RefinedShapeResult(
          kind = kind,
          points = closedCorners,
          useSharpSegments = true,
          sparkleAnchors = vertices,
        ),
    )
  }

  private fun fitParallelogramCandidate(
    pts: List<Offset>,
    diag: Float,
    rectRms: Float?,
    diamondRms: Float?,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    var bestScored: ScoredShape? = null
    for (theta in floatArrayOf(0f, PI.toFloat() * 0.5f)) {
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
      if (spanU < 22f || spanV < 18f) continue

      val topBand = ArrayList<Float>()
      val botBand = ArrayList<Float>()
      val topVs = ArrayList<Float>()
      val botVs = ArrayList<Float>()
      val bandV = spanV * 0.16f
      for (i in pts.indices) {
        if (vs[i] <= rawMinV + bandV) {
          topBand.add(us[i])
          topVs.add(vs[i])
        }
        if (vs[i] >= rawMaxV - bandV) {
          botBand.add(us[i])
          botVs.add(vs[i])
        }
      }
      if (topBand.size < 4 || botBand.size < 4) continue

      val topV = medianOf(topVs) ?: rawMinV
      val botV = medianOf(botVs) ?: rawMaxV
      val h = botV - topV
      if (h < 18f) continue

      val sortedTop = topBand.sorted()
      val sortedBot = botBand.sorted()
      val topL = sortedTop.first()
      val topR = sortedTop.last()
      val botL = sortedBot.first()
      val botR = sortedBot.last()

      val topW = topR - topL
      val botW = botR - botL
      if (min(topW, botW) < 18f) continue
      if (min(topW, botW) / max(topW, botW) < 0.72f) continue

      val leftShear = topL - botL
      val rightShear = topR - botR
      if (leftShear * rightShear <= 0f) continue
      val absShearL = abs(leftShear)
      val absShearR = abs(rightShear)
      if (min(absShearL, absShearR) < h * 0.22f) continue
      if (abs(leftShear - rightShear) > max(topW, botW) * 0.30f) continue

      val w = (topW + botW) * 0.5f
      val shear = (leftShear + rightShear) * 0.5f
      val midTopU = (topL + topR) * 0.5f
      val midBotU = (botL + botR) * 0.5f
      val centerU = (midTopU + midBotU) * 0.5f

      val cTL = centroid + uAxis * (centerU - w * 0.5f + shear * 0.5f) + vAxis * topV
      val cTR = centroid + uAxis * (centerU + w * 0.5f + shear * 0.5f) + vAxis * topV
      val cBR = centroid + uAxis * (centerU + w * 0.5f - shear * 0.5f) + vAxis * botV
      val cBL = centroid + uAxis * (centerU - w * 0.5f - shear * 0.5f) + vAxis * botV
      val corners = listOf(cTL, cTR, cBR, cBL, cTL)

      val edgeCounts = IntArray(4)
      var sqSum = 0.0
      for (p in pts) {
        var minD2 = Float.POSITIVE_INFINITY
        var bestE = 0
        for (e in 0 until 4) {
          val d2 = pointToSegmentDistSq(p, corners[e], corners[e + 1])
          if (d2 < minD2) {
            minD2 = d2
            bestE = e
          }
        }
        edgeCounts[bestE]++
        sqSum += minD2
      }
      if (edgeCounts.any { it < max(2, pts.size / 14) }) continue

      var rms = sqrt(sqSum / pts.size).toFloat() / diag
      if (rms > 0.068f) continue
      if (rectRms != null && rms > rectRms * 0.85f) continue
      if (diamondRms != null && rms > diamondRms * 0.90f) continue
      if (theta == 0f) rms *= 0.96f

      val cand =
        ScoredShape(
          normalizedRms = rms,
          result =
            RefinedShapeResult(
              kind = RefinedShapeKind.PARALLELOGRAM,
              points = corners,
              useSharpSegments = true,
              sparkleAnchors = listOf(cTL, cTR, cBR, cBL),
            ),
        )
      if (bestScored == null || cand.normalizedRms < bestScored.normalizedRms) {
        bestScored = cand
      }
    }
    return bestScored
  }

  private fun fitTrapezoidCandidate(
    pts: List<Offset>,
    diag: Float,
    rectRms: Float?,
    triangleRms: Float?,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    var bestScored: ScoredShape? = null
    for (theta in floatArrayOf(0f, PI.toFloat() * 0.5f)) {
      val uAxis = Offset(cos(theta), sin(theta))
      val vAxis = Offset(-sin(theta), cos(theta))

      val us = FloatArray(pts.size)
      val vs = FloatArray(pts.size)
      var rawMinV = Float.POSITIVE_INFINITY
      var rawMaxV = Float.NEGATIVE_INFINITY
      for (i in pts.indices) {
        val rel = pts[i] - centroid
        val u = rel.x * uAxis.x + rel.y * uAxis.y
        val v = rel.x * vAxis.x + rel.y * vAxis.y
        us[i] = u
        vs[i] = v
        if (v < rawMinV) rawMinV = v
        if (v > rawMaxV) rawMaxV = v
      }

      val spanV = rawMaxV - rawMinV
      if (spanV < 20f) continue

      val bandV = spanV * 0.16f
      val topBand = ArrayList<Float>()
      val botBand = ArrayList<Float>()
      val topVs = ArrayList<Float>()
      val botVs = ArrayList<Float>()
      for (i in pts.indices) {
        if (vs[i] <= rawMinV + bandV) {
          topBand.add(us[i])
          topVs.add(vs[i])
        }
        if (vs[i] >= rawMaxV - bandV) {
          botBand.add(us[i])
          botVs.add(vs[i])
        }
      }
      if (topBand.size < 3 || botBand.size < 3) continue

      val topV = medianOf(topVs) ?: rawMinV
      val botV = medianOf(botVs) ?: rawMaxV
      val h = botV - topV
      if (h < 18f) continue

      var topL = topBand.minOrNull() ?: continue
      var topR = topBand.maxOrNull() ?: continue
      var botL = botBand.minOrNull() ?: continue
      var botR = botBand.maxOrNull() ?: continue
      val topW = topR - topL
      val botW = botR - botL
      val narrowW = min(topW, botW)
      val wideW = max(topW, botW)
      if (narrowW < 18f || wideW < 30f) continue
      val baseRatio = narrowW / wideW
      if (baseRatio !in 0.28f..0.74f) continue

      val topMid = (topL + topR) * 0.5f
      val botMid = (botL + botR) * 0.5f
      if (abs(topMid - botMid) <= wideW * 0.14f) {
        val mid = (topMid + botMid) * 0.5f
        topL = mid - topW * 0.5f
        topR = mid + topW * 0.5f
        botL = mid - botW * 0.5f
        botR = mid + botW * 0.5f
      }

      val cTL = centroid + uAxis * topL + vAxis * topV
      val cTR = centroid + uAxis * topR + vAxis * topV
      val cBR = centroid + uAxis * botR + vAxis * botV
      val cBL = centroid + uAxis * botL + vAxis * botV
      val corners = listOf(cTL, cTR, cBR, cBL, cTL)

      val edgeCounts = IntArray(4)
      var sqSum = 0.0
      for (p in pts) {
        var minD2 = Float.POSITIVE_INFINITY
        var bestE = 0
        for (e in 0 until 4) {
          val d2 = pointToSegmentDistSq(p, corners[e], corners[e + 1])
          if (d2 < minD2) {
            minD2 = d2
            bestE = e
          }
        }
        edgeCounts[bestE]++
        sqSum += minD2
      }
      if (edgeCounts.any { it < max(2, pts.size / 16) }) continue

      var rms = sqrt(sqSum / pts.size).toFloat() / diag
      if (rms > 0.068f) continue
      if (rectRms != null && rms > rectRms * 0.85f) continue
      if (triangleRms != null && rms > triangleRms * 0.85f) continue
      if (theta == 0f) rms *= 0.96f

      val cand =
        ScoredShape(
          normalizedRms = rms,
          result =
            RefinedShapeResult(
              kind = RefinedShapeKind.TRAPEZOID,
              points = corners,
              useSharpSegments = true,
              sparkleAnchors = listOf(cTL, cTR, cBR, cBL),
            ),
        )
      if (bestScored == null || cand.normalizedRms < bestScored.normalizedRms) {
        bestScored = cand
      }
    }
    return bestScored
  }

  private fun fitHeartCandidate(
    pts: List<Offset>,
    diag: Float,
  ): ScoredShape? {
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
    val w = maxX - minX
    val h = maxY - minY
    if (min(w, h) < 24f) return null
    val aspect = w / h
    if (aspect !in 0.65f..1.45f) return null

    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f

    val leftUpperMinY =
      pts.filter { it.x < cx - w * 0.14f && it.y <= cy }.minOfOrNull { it.y } ?: return null
    val rightUpperMinY =
      pts.filter { it.x > cx + w * 0.14f && it.y <= cy }.minOfOrNull { it.y } ?: return null
    val upperPts = pts.filter { it.y <= cy + h * 0.10f }
    val tightCenterPts = upperPts.filter { abs(it.x - cx) <= w * 0.06f }
    val cleftProbePts =
      if (tightCenterPts.isNotEmpty()) tightCenterPts
      else {
        val closest = upperPts.minByOrNull { abs(it.x - cx) }
        if (closest != null && abs(closest.x - cx) <= w * 0.12f) listOf(closest) else emptyList()
      }
    if (cleftProbePts.isEmpty()) return null
    val centerTopCleftY = cleftProbePts.minOf { it.y }
    val lobesTopY = max(leftUpperMinY, rightUpperMinY)
    if (centerTopCleftY < lobesTopY + h * 0.06f) return null

    val bottomTipPts = pts.filter { it.y >= minY + h * 0.80f }
    if (bottomTipPts.isEmpty()) return null
    val bottomSpread = (bottomTipPts.maxOf { it.x } - bottomTipPts.minOf { it.x })
    if (bottomSpread > w * 0.45f) return null
    if (bottomTipPts.none { abs(it.x - cx) <= w * 0.22f }) return null

    val heartPts = generateParametricHeartPoints(center = Offset(cx, cy), width = w, height = h, steps = 64)
    val rmsA = pointSetDistanceRms(pts, heartPts)
    val rmsB = pointSetDistanceRms(heartPts, pts)
    val normRms = maxOf(rmsA, rmsB * 0.90f) / diag
    if (normRms > 0.095f) return null

    val anchors = listOf(heartPts[0], heartPts[12], heartPts[32], heartPts[52])
    return ScoredShape(
      normalizedRms = normRms * 0.90f,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.HEART,
          points = heartPts,
          useSharpSegments = true,
          sparkleAnchors = anchors,
        ),
    )
  }

  private fun generateParametricHeartPoints(
    center: Offset,
    width: Float,
    height: Float,
    steps: Int,
  ): List<Offset> {
    val rawX = FloatArray(steps)
    val rawY = FloatArray(steps)
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (i in 0 until steps) {
      val t = (2.0 * PI * i.toDouble() / steps.toDouble()).toFloat()
      val s = sin(t)
      val hx = 16f * s * s * s
      val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t))
      rawX[i] = hx
      rawY[i] = hy
      if (hx < minX) minX = hx
      if (hx > maxX) maxX = hx
      if (hy < minY) minY = hy
      if (hy > maxY) maxY = hy
    }
    val rawW = (maxX - minX).coerceAtLeast(1e-4f)
    val rawH = (maxY - minY).coerceAtLeast(1e-4f)
    val out = ArrayList<Offset>(steps + 1)
    for (i in 0 until steps) {
      val nx = ((rawX[i] - minX) / rawW) - 0.5f
      val ny = ((rawY[i] - minY) / rawH) - 0.5f
      out.add(Offset(center.x + nx * width, center.y + ny * height))
    }
    out.add(out.first())
    return out
  }

  private fun fitSemicircleCandidate(
    pts: List<Offset>,
    diag: Float,
    rectRms: Float?,
    triangleRms: Float?,
    ellipseRms: Float?,
  ): ScoredShape? {
    val centroid = computeCentroid(pts)
    var bestScored: ScoredShape? = null
    val baseAngles = floatArrayOf(0f, PI.toFloat(), PI.toFloat() * 0.5f, -PI.toFloat() * 0.5f)
    for (theta in baseAngles) {
      val uAxis = Offset(cos(theta), sin(theta))
      val vAxis = Offset(sin(theta), -cos(theta))

      val us = FloatArray(pts.size)
      val vs = FloatArray(pts.size)
      var minU = Float.POSITIVE_INFINITY
      var maxU = Float.NEGATIVE_INFINITY
      var minV = Float.POSITIVE_INFINITY
      var maxV = Float.NEGATIVE_INFINITY
      for (i in pts.indices) {
        val rel = pts[i] - centroid
        val u = rel.x * uAxis.x + rel.y * uAxis.y
        val v = rel.x * vAxis.x + rel.y * vAxis.y
        us[i] = u
        vs[i] = v
        if (u < minU) minU = u
        if (u > maxU) maxU = u
        if (v < minV) minV = v
        if (v > maxV) maxV = v
      }

      val spanU = maxU - minU
      val spanV = maxV - minV
      if (spanU < 28f || spanV < 14f) continue
      val domeRatio = spanV / spanU
      if (domeRatio !in 0.36f..0.72f) continue

      val baseVs = vs.filter { it <= minV + spanV * 0.16f }
      if (baseVs.size < max(4, pts.size / 7)) continue
      val baseV = medianOf(baseVs) ?: minV
      val baseUs = ArrayList<Float>()
      var flatSqSum = 0f
      for (i in pts.indices) {
        if (vs[i] <= minV + spanV * 0.18f) {
          baseUs.add(us[i])
          val err = vs[i] - baseV
          flatSqSum += err * err
        }
      }
      if (baseUs.size < max(4, pts.size / 7)) continue
      val flatSpan = (baseUs.maxOrNull()!! - baseUs.minOrNull()!!)
      if (flatSpan < spanU * 0.68f) continue
      val flatRms = sqrt(flatSqSum / baseUs.size)
      if (flatRms / spanU > 0.045f) continue

      val r = ((spanU * 0.5f) + spanV) * 0.5f
      val centerU = (minU + maxU) * 0.5f
      val chordMid = centroid + uAxis * centerU + vAxis * baseV

      var arcSamples = 0
      for (i in pts.indices) {
        if (vs[i] > baseV + r * 0.25f) {
          arcSamples++
        }
      }
      if (arcSamples < max(5, pts.size / 3)) continue
      val outerCornerA = chordMid + uAxis * (-r) + vAxis * r
      val outerCornerB = chordMid + uAxis * r + vAxis * r
      val cornerHits =
        listOf(outerCornerA, outerCornerB).count { corner ->
          pts.any { (it - corner).getDistance() < r * 0.24f }
        }
      if (cornerHits > 0) continue

      val steps = 36
      val semiPts = ArrayList<Offset>(steps + 3)
      for (k in 0..steps) {
        val ang = PI.toFloat() * (k.toFloat() / steps.toFloat())
        val pt = chordMid + uAxis * (cos(ang) * r) + vAxis * (sin(ang) * r)
        semiPts.add(pt)
      }
      semiPts.add(semiPts.first())

      val rmsA = pointSetDistanceRms(pts, semiPts)
      val rmsB = pointSetDistanceRms(semiPts, pts)
      val normRms = maxOf(rmsA, rmsB * 0.92f) / diag
      if (normRms > 0.068f) continue
      if (rectRms != null && normRms > rectRms * 0.85f) continue
      if (triangleRms != null && normRms > triangleRms * 0.88f) continue
      if (ellipseRms != null && normRms > ellipseRms * 0.85f) continue

      val anchors = listOf(semiPts.first(), semiPts[steps / 2], semiPts[steps])
      val cand =
        ScoredShape(
          normalizedRms = normRms,
          result =
            RefinedShapeResult(
              kind = RefinedShapeKind.SEMICIRCLE,
              points = semiPts,
              useSharpSegments = true,
              sparkleAnchors = anchors,
            ),
        )
      if (bestScored == null || cand.normalizedRms < bestScored.normalizedRms) {
        bestScored = cand
      }
    }
    return bestScored
  }

  private fun fitStarCandidate(
    pts: List<Offset>,
    centroid: Offset,
    diag: Float,
  ): ScoredShape? {
    if (!hasWideAngularCoverage(pts, centroid, minOctants = 7)) return null
    val radii = FloatArray(pts.size)
    val angles = FloatArray(pts.size)
    for (i in pts.indices) {
      val rel = pts[i] - centroid
      radii[i] = rel.getDistance()
      angles[i] = atan2(rel.y, rel.x)
    }
    val sortedRadii = radii.sorted()
    val rOutGuess = sortedRadii[((sortedRadii.size - 1) * 0.88f).toInt()].coerceAtLeast(12f)
    val rLowGuess = sortedRadii[((sortedRadii.size - 1) * 0.25f).toInt()]
    val twoPi = 2f * PI.toFloat()
    val lobeStep = twoPi / 5f
    val uprightPhi = -PI.toFloat() * 0.5f

    var bestResult: ScoredShape? = null

    // Mode A: 10-vertex outer silhouette star
    if (rLowGuess / rOutGuess in 0.22f..0.72f) {
      var bestPhi = uprightPhi
      var bestROut = rOutGuess
      var bestRIn = (rOutGuess * 0.44f).coerceIn(6f, rOutGuess * 0.65f)
      var bestRms = Float.POSITIVE_INFINITY

      for (step in 0 until 30) {
        val phiCand = uprightPhi + lobeStep * (step.toFloat() / 30f)
        val outerSamples = ArrayList<Float>()
        val innerSamples = ArrayList<Float>()
        for (i in pts.indices) {
          val inLobe = ((angles[i] - phiCand).mod(twoPi)).mod(lobeStep)
          val distPeak = min(inLobe, lobeStep - inLobe)
          val distValley = abs(inLobe - lobeStep * 0.5f)
          if (distPeak <= lobeStep * 0.22f) {
            outerSamples.add(radii[i])
          } else if (distValley <= lobeStep * 0.22f) {
            innerSamples.add(radii[i])
          }
        }
        if (outerSamples.size < 4 || innerSamples.size < 4) continue
        val rOut = medianOf(outerSamples.sorted().takeLast(max(2, outerSamples.size / 2))) ?: rOutGuess
        val rIn = (medianOf(innerSamples) ?: (rOut * 0.44f)).coerceIn(rOut * 0.28f, rOut * 0.64f)
        if (rIn / rOut > 0.65f) continue

        val starPoly = buildStarPolygon(centroid, phiCand, rOut, rIn)
        val rms = polygonPerimeterRms(pts, starPoly) / diag
        if (rms < bestRms) {
          bestRms = rms
          bestPhi = phiCand
          bestROut = rOut
          bestRIn = rIn
        }
      }

      val diffUpright = abs(((bestPhi - uprightPhi + lobeStep * 0.5f).mod(lobeStep)) - lobeStep * 0.5f)
      val finalPhi =
        if (diffUpright <= 10f * (PI.toFloat() / 180f)) uprightPhi else bestPhi
      val finalStarPoly = buildStarPolygon(centroid, finalPhi, bestROut, bestRIn)
      val finalRms = polygonPerimeterRms(pts, finalStarPoly) / diag
      if (finalRms < 0.088f) {
        val edgeCounts = IntArray(10)
        for (p in pts) {
          var minD2 = Float.POSITIVE_INFINITY
          var bestE = 0
          for (e in 0 until 10) {
            val d2 = pointToSegmentDistSq(p, finalStarPoly[e], finalStarPoly[e + 1])
            if (d2 < minD2) {
              minD2 = d2
              bestE = e
            }
          }
          edgeCounts[bestE]++
        }
        if (edgeCounts.count { it >= 1 } >= 8) {
          val tips = (0 until 5).map { idx -> finalStarPoly[idx * 2] }
          bestResult =
            ScoredShape(
              normalizedRms = finalRms,
              result =
                RefinedShapeResult(
                  kind = RefinedShapeKind.STAR,
                  points = finalStarPoly,
                  useSharpSegments = true,
                  sparkleAnchors = tips,
                ),
            )
        }
      }
    }

    // Mode B: Continuous 5-chord self-intersecting pentagram (0 -> 2 -> 4 -> 1 -> 3 -> 0)
    val pathLen = polylineLength(pts)
    if (pathLen >= rOutGuess * 7.0f) {
      var bestPhi = uprightPhi
      var bestRms = Float.POSITIVE_INFINITY
      for (step in 0 until 30) {
        val phiCand = uprightPhi + lobeStep * (step.toFloat() / 30f)
        val tips =
          (0 until 5).map { idx ->
            val a = phiCand + idx * lobeStep
            centroid + Offset(cos(a) * rOutGuess, sin(a) * rOutGuess)
          }
        val pentagram = listOf(tips[0], tips[2], tips[4], tips[1], tips[3], tips[0])
        val rms = polygonPerimeterRms(pts, pentagram) / diag
        if (rms < bestRms) {
          bestRms = rms
          bestPhi = phiCand
        }
      }
      if (bestRms < 0.082f) {
        val diffUpright =
          abs(((bestPhi - uprightPhi + lobeStep * 0.5f).mod(lobeStep)) - lobeStep * 0.5f)
        val finalPhi = if (diffUpright <= 10f * (PI.toFloat() / 180f)) uprightPhi else bestPhi
        val tips =
          (0 until 5).map { idx ->
            val a = finalPhi + idx * lobeStep
            centroid + Offset(cos(a) * rOutGuess, sin(a) * rOutGuess)
          }
        val pentagram = listOf(tips[0], tips[2], tips[4], tips[1], tips[3], tips[0])
        val edgeCounts = IntArray(5)
        for (p in pts) {
          var minD2 = Float.POSITIVE_INFINITY
          var bestE = 0
          for (e in 0 until 5) {
            val d2 = pointToSegmentDistSq(p, pentagram[e], pentagram[e + 1])
            if (d2 < minD2) {
              minD2 = d2
              bestE = e
            }
          }
          edgeCounts[bestE]++
        }
        val verifiedRms = polygonPerimeterRms(pts, pentagram) / diag
        if (edgeCounts.all { it >= max(2, pts.size / 15) } && verifiedRms < 0.082f) {
          // Snap pentagram to crisp golden-ratio 10-vertex star outline (works identically both hollow & filled)
          val crispStarPoly = buildStarPolygon(centroid, finalPhi, rOutGuess, rOutGuess * 0.382f)
          if (bestResult == null || verifiedRms < bestResult.normalizedRms) {
            bestResult =
              ScoredShape(
                normalizedRms = verifiedRms,
                result =
                  RefinedShapeResult(
                    kind = RefinedShapeKind.STAR,
                    points = crispStarPoly,
                    useSharpSegments = true,
                    sparkleAnchors = tips,
                  ),
              )
          }
        }
      }
    }

    return bestResult
  }

  private fun buildStarPolygon(
    centroid: Offset,
    phi0: Float,
    rOut: Float,
    rIn: Float,
  ): List<Offset> {
    val step = (2f * PI.toFloat()) / 10f
    val out = ArrayList<Offset>(11)
    for (k in 0 until 10) {
      val r = if (k % 2 == 0) rOut else rIn
      val a = phi0 + k * step
      out.add(centroid + Offset(cos(a) * r, sin(a) * r))
    }
    out.add(out.first())
    return out
  }

  private fun refineOpenShape(
    openResampled: List<Offset>,
    diag: Float,
    alignToEightAxis: Boolean = true,
    precomputedArrow: ScoredShape? = null,
  ): RefinedShapeResult? {
    val start = openResampled.first()
    val end = openResampled.last()
    val chord = end - start
    val chordLen = chord.getDistance()

    val arrowCandidate =
      precomputedArrow
        ?: fitArrowCandidate(openResampled, diag, alignToEightAxis = alignToEightAxis)
    if (arrowCandidate != null) {
      return arrowCandidate.result
    }

    val vCandidate = fitVCornerCandidate(openResampled, diag)
    val conicCandidate =
      if (chordLen >= 20f) fitConicCurveCandidate(openResampled, diag, chord, chordLen) else null

    if (vCandidate != null) {
      val conicRms = conicCandidate?.normalizedRms ?: Float.POSITIVE_INFINITY
      if (conicRms >= minOf(0.024f, vCandidate.normalizedRms * 0.65f)) {
        return if (alignToEightAxis) alignShapeToEightAxis(vCandidate.result) else vCandidate.result
      }
    }

    if (conicCandidate != null && conicCandidate.normalizedRms < 0.056f) {
      return if (alignToEightAxis) {
        snapCurveChordTo45DegAxes(conicCandidate.result, chordLen)
      } else {
        conicCandidate.result
      }
    }

    val smoothed = smoothOpenCurvePinned(openResampled, passes = 7)
    if (!shouldSmoothOpenCurve(openResampled, smoothed, diag, chordLen)) {
      return null
    }
    val anchors =
      listOf(
        smoothed.first(),
        smoothed[smoothed.size / 4],
        smoothed[smoothed.size / 2],
        smoothed[(smoothed.size * 3) / 4],
        smoothed.last(),
      )
    val smoothResult =
      RefinedShapeResult(
        kind = RefinedShapeKind.SMOOTH_CURVE,
        points = smoothed,
        useSharpSegments = false,
        sparkleAnchors = anchors,
      )
    return if (alignToEightAxis) {
      snapCurveChordTo45DegAxes(result = smoothResult, chordLen = chordLen)
    } else {
      smoothResult
    }
  }

  private fun shouldSmoothOpenCurve(
    openResampled: List<Offset>,
    smoothed: List<Offset>,
    diag: Float,
    chordLen: Float,
  ): Boolean {
    if (diag < 20f || chordLen < 22f) return false
    val pathLen = polylineLength(openResampled)
    if (pathLen / chordLen > 4.2f) return false

    val smoothRms = pointSetDistanceRms(openResampled, smoothed) / diag
    if (smoothRms > 0.022f) return false

    var maxSmoothDistSq = 0f
    for (p in openResampled) {
      var minD2 = Float.POSITIVE_INFINITY
      for (i in 0 until smoothed.lastIndex) {
        val d2 = pointToSegmentDistSq(p, smoothed[i], smoothed[i + 1])
        if (d2 < minD2) minD2 = d2
      }
      if (minD2 > maxSmoothDistSq) maxSmoothDistSq = minD2
    }
    if (sqrt(maxSmoothDistSq) > diag * 0.050f) return false

    val coarse = resampleByArcLength(openResampled, 24)
    for (i in 0 until coarse.lastIndex - 2) {
      for (j in i + 2 until coarse.lastIndex) {
        if (segmentIntersection(coarse[i], coarse[i + 1], coarse[j], coarse[j + 1]) != null) {
          return false
        }
      }
    }

    for (i in 4 until coarse.size - 4) {
      val legInStart = coarse[i - 4]
      val cornerPt = coarse[i]
      val legOutEnd = coarse[i + 4]
      val inVec = cornerPt - legInStart
      val outVec = legOutEnd - cornerPt
      val inLen = inVec.getDistance()
      val outLen = outVec.getDistance()
      if (inLen < maxOf(14f, diag * 0.12f) || outLen < maxOf(14f, diag * 0.12f)) continue
      val uIn = inVec / inLen
      val uOut = outVec / outLen
      val dot = uIn.x * uOut.x + uIn.y * uOut.y
      if (dot < 0.45f) {
        val (rmsIn, maxIn) = segmentDeviationStats(coarse.subList(i - 4, i + 1), legInStart, cornerPt)
        val (rmsOut, maxOut) = segmentDeviationStats(coarse.subList(i, i + 5), cornerPt, legOutEnd)
        if (
          rmsIn <= inLen * 0.045f &&
            rmsOut <= outLen * 0.045f &&
            maxIn <= inLen * 0.09f &&
            maxOut <= outLen * 0.09f
        ) {
          return false
        }
      }
    }
    return true
  }

  private fun fitArrowCandidate(
    pts: List<Offset>,
    diag: Float,
    alignToEightAxis: Boolean = true,
  ): ScoredShape? {
    if (pts.size < 10) return null
    val start = pts.first()

    // Candidate tip indices:
    // 1. First clear pullback peak from `start` (handles slight overshoot past `tip` when retracing wingA -> tip2)
    // 2. Global farthest point from `start`
    val minTipIdx = max(3, (pts.size * 0.16f).toInt())
    val maxTipIdx = pts.lastIndex - 4
    if (maxTipIdx <= minTipIdx) return null

    var peakIdx = minTipIdx
    var peakDist = (pts[minTipIdx] - start).getDistance()
    var firstPullbackIdx = -1

    var globalMaxIdx = minTipIdx
    var globalMaxDistSq = -1f

    for (i in minTipIdx..maxTipIdx) {
      val diff = pts[i] - start
      val d2 = diff.getDistanceSquared()
      if (d2 > globalMaxDistSq) {
        globalMaxDistSq = d2
        globalMaxIdx = i
      }
      if (firstPullbackIdx < 0) {
        val d = sqrt(d2)
        if (d > peakDist) {
          peakDist = d
          peakIdx = i
        } else if (peakDist - d >= maxOf(8f, peakDist * 0.065f)) {
          firstPullbackIdx = peakIdx
        }
      }
    }

    val candidateIndices =
      if (firstPullbackIdx >= minTipIdx && firstPullbackIdx != globalMaxIdx) {
        listOf(firstPullbackIdx, globalMaxIdx)
      } else {
        listOf(globalMaxIdx)
      }

    var bestArrow: ScoredShape? = null
    for (tipIdx in candidateIndices) {
      val scored =
        evaluateArrowAtTip(
          pts = pts,
          diag = diag,
          tipIdx = tipIdx,
          alignToEightAxis = alignToEightAxis,
        ) ?: continue
      if (bestArrow == null || scored.normalizedRms < bestArrow.normalizedRms) {
        bestArrow = scored
      }
    }
    return bestArrow
  }

  private fun evaluateArrowAtTip(
    pts: List<Offset>,
    diag: Float,
    tipIdx: Int,
    alignToEightAxis: Boolean,
  ): ScoredShape? {
    val start = pts.first()
    val end = pts.last()
    val tip = pts[tipIdx]
    val shaftVec = tip - start
    val shaftLen = shaftVec.getDistance()
    if (shaftLen < maxOf(22f, diag * 0.40f)) return null
    if ((end - start).getDistance() < maxOf(16f, shaftLen * 0.25f)) return null

    val u = shaftVec / shaftLen
    val perp = Offset(-u.y, u.x)

    val shaftPts = pts.subList(0, tipIdx + 1)
    val (shaftRms, shaftMaxDev) = segmentDeviationStats(shaftPts, start, tip)
    if (shaftRms > maxOf(14f, shaftLen * 0.085f) || shaftMaxDev > maxOf(24f, shaftLen * 0.16f)) {
      return null
    }

    val headPts = pts.subList(tipIdx, pts.size)
    if (headPts.size < 4) return null

    var maxPosPerp = 0f
    var posBackAtMaxPerp = 0f
    var maxNegPerp = 0f
    var negBackAtMaxPerp = 0f
    var maxBack = 0f
    var maxForward = 0f

    for (p in headPts) {
      val rel = p - tip
      val fwd = rel.x * u.x + rel.y * u.y
      val back = -fwd
      val side = rel.x * perp.x + rel.y * perp.y
      if (fwd > maxForward) maxForward = fwd
      if (back > maxBack) maxBack = back
      if (side > maxPosPerp) {
        maxPosPerp = side
        posBackAtMaxPerp = back
      }
      if (-side > maxNegPerp) {
        maxNegPerp = -side
        negBackAtMaxPerp = back
      }
    }

    // Both left & right wings must spread outward AND pull backward from the tip
    val minWingPerp = maxOf(6.5f, minOf(22f, shaftLen * 0.038f))
    val minWingBack = maxOf(5f, minOf(18f, shaftLen * 0.032f))
    if (maxForward > maxOf(18f, shaftLen * 0.18f)) return null
    if (maxBack > shaftLen * 0.72f || maxBack < minWingBack) return null
    if (maxPosPerp < minWingPerp || maxNegPerp < minWingPerp) return null
    if (posBackAtMaxPerp < minWingBack || negBackAtMaxPerp < minWingBack) return null

    val wingBalance = min(maxPosPerp, maxNegPerp) / max(maxPosPerp, maxNegPerp)
    if (wingBalance < 0.26f) return null
    if (maxBack > maxOf(posBackAtMaxPerp, negBackAtMaxPerp) * 1.50f + 16f) return null

    val rawBack =
      ((posBackAtMaxPerp + negBackAtMaxPerp) * 0.5f).coerceIn(
        maxOf(6f, shaftLen * 0.03f),
        shaftLen * 0.55f,
      )
    val rawSpread =
      ((maxPosPerp + maxNegPerp) * 0.5f).coerceIn(
        maxOf(6f, shaftLen * 0.03f),
        shaftLen * 0.52f,
      )
    val leftWing = tip - u * rawBack + perp * rawSpread
    val rightWing = tip - u * rawBack - perp * rawSpread

    // Verify all head points sit close to one of the two barbs or the barb connector chord
    var sqSum = 0.0
    for (p in headPts) {
      val dLeft = pointToSegmentDistSq(p, tip, leftWing)
      val dRight = pointToSegmentDistSq(p, tip, rightWing)
      val dCross = pointToSegmentDistSq(p, leftWing, rightWing)
      sqSum += minOf(dLeft, dRight, dCross)
    }
    val headErrorPx = sqrt(sqSum / headPts.size).toFloat()
    val headRms = headErrorPx / diag
    val barbSize = sqrt(rawBack * rawBack + rawSpread * rawSpread)
    if (headRms > 0.115f || headErrorPx / maxOf(32f, barbSize) > 0.36f) return null

    val deltaRad = if (alignToEightAxis) compute45DegAxisSnapDeltaRad(tip - start) else null
    val mid = Offset((start.x + tip.x) * 0.5f, (start.y + tip.y) * 0.5f)
    val sStart = if (deltaRad != null) rotateOffsetAround(start, mid, deltaRad) else start
    val sTip = if (deltaRad != null) rotateOffsetAround(tip, mid, deltaRad) else tip
    val sLeft = if (deltaRad != null) rotateOffsetAround(leftWing, mid, deltaRad) else leftWing
    val sRight = if (deltaRad != null) rotateOffsetAround(rightWing, mid, deltaRad) else rightWing

    val combinedRms = maxOf(shaftRms / diag, headRms)
    return ScoredShape(
      normalizedRms = combinedRms,
      result =
        RefinedShapeResult(
          kind = RefinedShapeKind.ARROW,
          points = listOf(sStart, sTip, sLeft, sTip, sRight),
          useSharpSegments = true,
          sparkleAnchors = listOf(sStart, sTip, sLeft, sRight),
        ),
    )
  }

  private fun compute45DegAxisSnapDeltaRad(delta: Offset, thresholdDeg: Float = 12f): Float? {
    val len = delta.getDistance()
    if (len < 16f) return null
    val rawAngleDeg = atan2(delta.y, delta.x) * (180f / PI.toFloat())
    val stepDeg = 45f
    val nearestAxisDeg = round(rawAngleDeg / stepDeg) * stepDeg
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

  /**
   * Aligns closed and open polygonal/curved shapes (not just lines) to the nearest 45-degree axis
   * when their dominant edge or symmetry axis falls within [thresholdDeg].
   */
  private fun alignShapeToEightAxis(
    result: RefinedShapeResult,
    thresholdDeg: Float = 12f,
  ): RefinedShapeResult {
    val pts = result.points
    if (pts.size < 3 || result.kind == RefinedShapeKind.CIRCLE) return result
    val pivot =
      if (pts.size >= 4 && (pts.first() - pts.last()).getDistanceSquared() <= 0.25f) {
        computeCentroid(pts.dropLast(1))
      } else {
        computeCentroid(pts)
      }

    val orientationVec: Offset? =
      when (result.kind) {
        RefinedShapeKind.ELLIPSE -> {
          val (uAxis, _) = principalAxes(pts, pivot)
          uAxis * 100f
        }
        RefinedShapeKind.DIAMOND -> {
          val top = pts[0]
          val opp = pts[2]
          opp - top
        }
        RefinedShapeKind.RECTANGLE,
        RefinedShapeKind.SQUARE,
        RefinedShapeKind.PARALLELOGRAM,
        RefinedShapeKind.TRAPEZOID,
        RefinedShapeKind.TRIANGLE,
        RefinedShapeKind.PENTAGON,
        RefinedShapeKind.HEXAGON,
        RefinedShapeKind.OCTAGON,
        RefinedShapeKind.SEMICIRCLE -> {
          var bestEdge: Offset? = null
          var bestLenSq = 0f
          for (i in 0 until pts.lastIndex) {
            val e = pts[i + 1] - pts[i]
            val l2 = e.getDistanceSquared()
            if (l2 > bestLenSq) {
              bestLenSq = l2
              bestEdge = e
            }
          }
          bestEdge
        }
        RefinedShapeKind.ROUNDED_RECTANGLE,
        RefinedShapeKind.HEART,
        RefinedShapeKind.STAR -> {
          val (uAxis, _) = principalAxes(pts, pivot)
          uAxis * 100f
        }
        RefinedShapeKind.V_CORNER,
        RefinedShapeKind.CHECKMARK -> {
          if (pts.size >= 3) {
            val leg1 = pts[1] - pts[0]
            val leg2 = pts[2] - pts[1]
            if (leg1.getDistanceSquared() >= leg2.getDistanceSquared()) leg1 else leg2
          } else null
        }
        RefinedShapeKind.LINE,
        RefinedShapeKind.ARROW,
        RefinedShapeKind.CONIC_CURVE,
        RefinedShapeKind.SMOOTH_CURVE,
        RefinedShapeKind.CIRCLE -> null
      }

    val deltaRad =
      orientationVec?.let { compute45DegAxisSnapDeltaRad(it, thresholdDeg = thresholdDeg) }
        ?: return result
    return result.copy(
      points = pts.map { rotateOffsetAround(it, pivot, deltaRad) },
      sparkleAnchors = result.sparkleAnchors.map { rotateOffsetAround(it, pivot, deltaRad) },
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

    var corner = resampled[bestSplit]
    val arm1MidIdx = (bestSplit / 2).coerceAtLeast(2)
    val arm2MidIdx = (bestSplit + (n - 1 - bestSplit) / 2).coerceAtMost(n - 3)
    val d1 = normalizeOrNull(resampled[arm1MidIdx] - start)
    val d2 = normalizeOrNull(resampled[arm2MidIdx] - end)
    if (d1 != null && d2 != null) {
      val hit = intersectLines(start, d1, end, d2)
      if (hit != null) {
        val apexGap = (hit - corner).getDistance()
        if (apexGap > diag * 0.056f) {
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

    val cosAngle = ((v1.x * v2.x + v1.y * v2.y) / (len1 * len2)).coerceIn(-1f, 1f)
    if (cosAngle < -0.90f || cosAngle > 0.96f) return null

    val leg1Pts = resampled.subList(0, bestSplit + 1)
    val leg2Pts = resampled.subList(bestSplit, n)
    val (rms1, maxDev1) = segmentDeviationStats(leg1Pts, start, corner)
    val (rms2, maxDev2) = segmentDeviationStats(leg2Pts, corner, end)
    if (rms1 / len1 > 0.044f || rms2 / len2 > 0.044f) return null
    if (maxDev1 / len1 > 0.110f || maxDev2 / len2 > 0.110f) return null

    val vPoly = listOf(start, corner, end)
    val vRms = polygonPerimeterRms(resampled, vPoly) / diag
    if (vRms > 0.045f) return null

    // Recognize classic checkmark ticks: shorter downward-right arm + longer upward-right arm
    val arm1Down = corner.y - start.y
    val arm2Up = corner.y - end.y
    val looksLikeCheckmark =
      arm1Down > len1 * 0.35f &&
        arm2Up > len2 * 0.50f &&
        end.x > corner.x &&
        corner.x >= start.x - len1 * 0.25f &&
        end.y < start.y &&
        len2 >= len1 * 1.40f &&
        cosAngle in -0.45f..0.75f

    return ScoredShape(
      normalizedRms = vRms,
      result =
        RefinedShapeResult(
          kind = if (looksLikeCheckmark) RefinedShapeKind.CHECKMARK else RefinedShapeKind.V_CORNER,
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
    // Avoid turning nearly-straight lines into slightly bowed conic curves.
    val isSingleConcavity =
      majorSide >= maxOf(14f, chordLen * 0.09f) && (minorSide / majorSide) < 0.16f
    if (!isSingleConcavity) return null

    val chordMid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
    val weightCandidates = floatArrayOf(0.55f, 0.75f, 1.0f, 1.25f)

    var bestControl: Offset? = null
    var bestWeight = 1f
    var bestScore = Float.POSITIVE_INFINITY
    var bestRms = Float.POSITIVE_INFINITY

    for (w in weightCandidates) {
      val exactHeightScale = (1f + w) / w
      val wBias = if (w == 1.0f) 0.90f else 1.0f
      for (factor in floatArrayOf(0.94f, 1.0f, 1.06f)) {
        val ctrl = chordMid + unitPerp * (peakSigned * exactHeightScale * factor)
        val samplePts = sampleRationalBezier(start, ctrl, end, w, 40)
        var maxModelPerp = 0f
        for (sp in samplePts) {
          val rel = sp - start
          val pDist = abs(rel.x * unitPerp.x + rel.y * unitPerp.y)
          if (pDist > maxModelPerp) maxModelPerp = pDist
        }
        if (maxModelPerp > peakAbs * 1.14f) continue

        val rmsA = pointSetDistanceRms(resampled, samplePts)
        val rmsB = pointSetDistanceRms(samplePts, resampled)
        val bidirRms = maxOf(rmsA, rmsB)
        val score = bidirRms * wBias
        if (score < bestScore) {
          bestScore = score
          bestRms = bidirRms
          bestControl = ctrl
          bestWeight = w
        }
      }
    }

    val chosenCtrl = bestControl ?: return null
    val normRms = bestRms / diag
    if (normRms > 0.060f) return null
    val finalPts = sampleRationalBezier(start, chosenCtrl, end, bestWeight, 57)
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

  private fun pickSparkleAnchors(points: List<Offset>, maxCount: Int): List<Offset> {
    if (points.size <= maxCount) return points
    val step = max(1, (points.size - 1) / maxCount)
    val anchors = ArrayList<Offset>(maxCount)
    var idx = 0
    while (idx < points.size - 1 && anchors.size < maxCount) {
      anchors.add(points[idx])
      idx += step
    }
    return anchors
  }

  private fun isPointInPolygon(pt: Offset, polygon: List<Offset>): Boolean {
    if (polygon.size < 3) return false
    var inside = false
    var j = polygon.lastIndex
    for (i in polygon.indices) {
      val pi = polygon[i]
      val pj = polygon[j]
      val denom = (pj.y - pi.y).let { if (abs(it) > 1e-6f) it else 1e-6f }
      val intersects =
        ((pi.y > pt.y) != (pj.y > pt.y)) &&
          (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / denom + pi.x)
      if (intersects) inside = !inside
      j = i
    }
    return inside
  }

  private fun minDistToPolygonEdges(pt: Offset, polygon: List<Offset>): Float {
    if (polygon.size < 2) return Float.POSITIVE_INFINITY
    var minD2 = Float.POSITIVE_INFINITY
    for (i in 0 until polygon.lastIndex) {
      val d2 = pointToSegmentDistSq(pt, polygon[i], polygon[i + 1])
      if (d2 < minD2) minD2 = d2
    }
    val closeD2 = pointToSegmentDistSq(pt, polygon.last(), polygon.first())
    if (closeD2 < minD2) minD2 = closeD2
    return sqrt(minD2)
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
      val angle = atan2(rel.y, rel.x) + PI.toFloat()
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

  private fun deduplicate(
    pts: List<Offset>,
    minDist: Float,
    maxOutSize: Int = Int.MAX_VALUE,
  ): List<Offset>? {
    if (pts.isEmpty()) return emptyList()
    val out = ArrayList<Offset>(min(pts.size, maxOutSize.coerceAtLeast(1)))
    val minSq = minDist * minDist
    out.add(pts.first())
    for (i in 1 until pts.size) {
      if ((pts[i] - out.last()).getDistanceSquared() >= minSq) {
        if (out.size >= maxOutSize) return null
        out.add(pts[i])
      }
    }
    if (pts.size > 1 && out.last() != pts.last()) {
      if (out.size >= maxOutSize) return null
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
