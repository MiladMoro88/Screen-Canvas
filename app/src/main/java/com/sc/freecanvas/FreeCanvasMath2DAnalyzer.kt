package com.sc.freecanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.StrokeEraseHelper
import com.sc.drawing.StrokePointBounds
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal const val MAX_MATH_RECENT_STROKES = 20

internal data class BrushMathStrokeRecord(
  val strokeId: Long,
  val points: List<Offset>,
  val timestampsMs: List<Long>,
  val bounds: StrokePointBounds,
  val color: Color,
  val strokeWidthPx: Float,
  val renderScale: Float = 1f,
)

internal data class MathEqualsTrigger(
  val stroke1: BrushMathStrokeRecord,
  val stroke2: BrushMathStrokeRecord,
  val bounds: StrokePointBounds,
  val centerY: Float,
  val height: Float,
)

internal data class Math2DAnalysisResult(
  val evaluation: MathEvaluationResult,
  val anchorLeftX: Float,
  val anchorCenterY: Float,
  val expressionHeight: Float,
  val color: Color,
  val strokeWidthPx: Float,
)

/**
 * Ephemeral in-memory rolling buffer holding up to the last [MAX_MATH_RECENT_STROKES] brush strokes
 * with timestamps for 2D math detection. Never persisted to DCF files.
 */
internal class FreeCanvasMathStrokeBuffer(
  private val maxCapacity: Int = MAX_MATH_RECENT_STROKES,
) {
  private val records = ArrayDeque<BrushMathStrokeRecord>(maxCapacity + 1)

  @Synchronized
  fun recordStroke(
    stroke: DrawingStroke,
    startTimeMs: Long,
    endTimeMs: Long,
    renderScale: Float = 1f,
  ) {
    val bounds = stroke.pointBounds() ?: return
    if (stroke.points.isEmpty()) return
    val duration = (endTimeMs - startTimeMs).coerceIn(16L, 60_000L)
    val count = stroke.points.size
    val timestamps =
      List(count) { idx ->
        if (count == 1) startTimeMs + duration
        else startTimeMs + (duration * idx) / (count - 1)
      }
    val safeScale = if (renderScale.isFinite() && renderScale > 0.001f) renderScale else 1f
    records.addLast(
      BrushMathStrokeRecord(
        strokeId = stroke.id,
        points = stroke.points,
        timestampsMs = timestamps,
        bounds = bounds,
        color = stroke.color,
        strokeWidthPx = stroke.strokeWidthPx,
        renderScale = safeScale,
      )
    )
    while (records.size > maxCapacity) {
      records.removeFirst()
    }
  }

  @Synchronized
  fun removeStrokeIds(ids: Set<Long>) {
    if (ids.isEmpty()) return
    records.removeAll { it.strokeId in ids }
  }

  @Synchronized
  fun retainStrokeIds(liveIds: Set<Long>) {
    if (records.isEmpty()) return
    if (liveIds.isEmpty()) {
      records.clear()
      return
    }
    records.removeAll { it.strokeId !in liveIds }
  }

  @Synchronized
  fun removeTouchedByEraserStroke(eraserStroke: DrawingStroke): Boolean {
    if (records.isEmpty() || !eraserStroke.isEraser || eraserStroke.points.isEmpty()) return false
    val eraserRadius = (eraserStroke.strokeWidthPx * 0.5f).coerceAtLeast(0.5f)
    val pseudoStrokes =
      records.map { rec ->
        DrawingStroke(
          id = rec.strokeId,
          points = rec.points,
          color = rec.color,
          strokeWidthPx = rec.strokeWidthPx,
          tool = DrawingTool.BRUSH,
        )
      }
    val initial = eraserStroke.points.first()
    val rest = if (eraserStroke.points.size > 1) eraserStroke.points.drop(1) else listOf(initial)
    val remaining =
      StrokeEraseHelper.eraseTouchedStrokesBatch(
        strokes = pseudoStrokes,
        initialAnchor = initial,
        points = rest,
        eraserRadius = eraserRadius,
      )
    if (remaining.size < pseudoStrokes.size) {
      val keptIds = remaining.mapTo(HashSet()) { it.id }
      records.removeAll { it.strokeId !in keptIds }
      return true
    }
    return false
  }

  @Synchronized
  fun syncWithLiveStrokes(
    liveStrokes: List<DrawingStroke>,
    restoreMissing: Boolean = false,
    renderScale: Float = 1f,
  ) {
    if (records.isEmpty() && !restoreMissing) return
    val safeScale = if (renderScale.isFinite() && renderScale > 0.001f) renderScale else 1f
    val existingById = records.associateBy { it.strokeId }

    val liveBrushEntries = mutableListOf<Pair<Int, DrawingStroke>>()
    val erasers = mutableListOf<Pair<Int, DrawingStroke>>()
    for (i in liveStrokes.indices) {
      val s = liveStrokes[i]
      when {
        s.tool == DrawingTool.BRUSH -> liveBrushEntries.add(i to s)
        s.isEraser && s.points.isNotEmpty() -> erasers.add(i to s)
      }
    }
    if (liveBrushEntries.isEmpty()) {
      records.clear()
      return
    }

    val liveBrushIds = liveBrushEntries.mapTo(HashSet(liveBrushEntries.size)) { it.second.id }
    val erasedIds = HashSet<Long>()
    if (erasers.isNotEmpty()) {
      for ((eraserIdx, eraser) in erasers) {
        val candidates =
          liveBrushEntries
            .filter { (brushIdx, brush) ->
              brushIdx < eraserIdx &&
                brush.id !in erasedIds &&
                (restoreMissing || brush.id in existingById)
            }
            .map { it.second }
        if (candidates.isEmpty()) continue
        val eraserRadius = (eraser.strokeWidthPx * 0.5f).coerceAtLeast(0.5f)
        val initial = eraser.points.first()
        val rest = if (eraser.points.size > 1) eraser.points.drop(1) else listOf(initial)
        val remaining =
          StrokeEraseHelper.eraseTouchedStrokesBatch(
            strokes = candidates,
            initialAnchor = initial,
            points = rest,
            eraserRadius = eraserRadius,
          )
        if (remaining.size < candidates.size) {
          val keptIds = remaining.mapTo(HashSet()) { it.id }
          for (cand in candidates) {
            if (cand.id !in keptIds) erasedIds.add(cand.id)
          }
        }
      }
    }

    if (!restoreMissing) {
      records.removeAll { it.strokeId !in liveBrushIds || it.strokeId in erasedIds }
      return
    }

    val validLiveBrushes = liveBrushEntries.map { it.second }.filter { it.id !in erasedIds }
    val tail =
      if (validLiveBrushes.size > maxCapacity) {
        validLiveBrushes.subList(validLiveBrushes.size - maxCapacity, validLiveBrushes.size)
      } else {
        validLiveBrushes
      }
    records.clear()
    var synthTimeMs = 1_000L
    for (stroke in tail) {
      val preserved = existingById[stroke.id]
      if (preserved != null) {
        records.addLast(preserved)
        val endT = preserved.timestampsMs.lastOrNull() ?: synthTimeMs
        if (endT + 40L > synthTimeMs) synthTimeMs = endT + 40L
      } else {
        val bounds = stroke.pointBounds() ?: continue
        if (stroke.points.isEmpty()) continue
        val count = stroke.points.size
        val duration = 80L
        val startT = synthTimeMs
        val timestamps =
          List(count) { idx ->
            if (count == 1) startT + duration
            else startT + (duration * idx) / (count - 1)
          }
        synthTimeMs = startT + duration + 40L
        records.addLast(
          BrushMathStrokeRecord(
            strokeId = stroke.id,
            points = stroke.points,
            timestampsMs = timestamps,
            bounds = bounds,
            color = stroke.color,
            strokeWidthPx = stroke.strokeWidthPx,
            renderScale = safeScale,
          )
        )
      }
    }
  }

  @Synchronized
  fun snapshot(): List<BrushMathStrokeRecord> = records.toList()

  @Synchronized
  fun clear() {
    records.clear()
  }
}

/**
 * Hybrid geometric + ML Kit Digital Ink (`en-US`) 2D math expression analyzer for up to the last
 * [MAX_MATH_RECENT_STROKES] brush strokes.
 *
 * Anchors baseline / superscript analysis on the drawn `=` line of sight while supporting any
 * stroke drawing order. Handles fractions (including `√(...)` numerators and powered denominators),
 * 1-stroke and 2-stroke radicals (`√`), division (`÷`), superscript exponent runs (`2¹⁰`),
 * cursive `x` pairs (`)(`), standard math functions, and single-variable equations.
 */
internal object FreeCanvasMath2DAnalyzer {
  private data class LineMetrics(
    val centerY: Float,
    val refHeight: Float,
    val baselineBottomY: Float,
    val capTopY: Float,
  )

  private data class TwoStrokeRadicalMatch(
    val checkStroke: BrushMathStrokeRecord,
    val roofBar: BrushMathStrokeRecord,
  )

  private data class AxisBarInfo(
    val angleRad: Float,
    val length: Float,
    val midX: Float,
    val midY: Float,
  )

  private data class CandidateToken(
    val bounds: StrokePointBounds,
    val options: List<String>,
  )

  private fun StrokePointBounds.width(): Float = (maxX - minX).coerceAtLeast(0f)
  private fun StrokePointBounds.height(): Float = (maxY - minY).coerceAtLeast(0f)
  private fun StrokePointBounds.centerX(): Float = (minX + maxX) * 0.5f
  private fun StrokePointBounds.centerY(): Float = (minY + maxY) * 0.5f

  private fun safeScale(records: List<BrushMathStrokeRecord>): Float {
    val s = records.lastOrNull()?.renderScale ?: 1f
    return if (s.isFinite() && s > 0.001f) s else 1f
  }

  private fun pathLength(pts: List<Offset>): Float {
    var len = 0f
    for (i in 1 until pts.size) {
      len += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
    }
    return len
  }

  private fun dist(a: Offset, b: Offset): Float = hypot(b.x - a.x, b.y - a.y)

  private fun normalizeBarAngle(angleRad: Float): Float {
    var a = angleRad
    while (a > Math.PI * 0.5) a -= Math.PI.toFloat()
    while (a <= -Math.PI * 0.5) a += Math.PI.toFloat()
    return a
  }

  private fun angleDiffModPi(a: Float, b: Float): Float {
    var d = abs(a - b) % Math.PI.toFloat()
    if (d > Math.PI * 0.5) d = Math.PI.toFloat() - d
    return d
  }

  private fun extractStraightBar(
    record: BrushMathStrokeRecord,
    scale: Float = record.renderScale,
    maxPerpSpreadRatio: Float = 0.24f,
  ): AxisBarInfo? {
    val pts = record.points
    if (pts.size < 2) return null
    val s = if (scale.isFinite() && scale > 0.001f) scale else 1f
    val first = pts.first()
    val last = pts.last()
    val chord = dist(first, last)
    val minLen = max(2f, min(10f / s, record.strokeWidthPx * 1.15f).coerceAtLeast(1.5f))
    if (chord < minLen) return null
    if (pathLength(pts) > chord * 1.38f) return null
    val angle = normalizeBarAngle(kotlin.math.atan2((last.y - first.y).toDouble(), (last.x - first.x).toDouble()).toFloat())
    val ux = kotlin.math.cos(angle.toDouble()).toFloat()
    val uy = kotlin.math.sin(angle.toDouble()).toFloat()
    val nx = -uy
    val ny = ux
    val midX = (first.x + last.x) * 0.5f
    val midY = (first.y + last.y) * 0.5f
    var maxPerp = 0f
    for (pt in pts) {
      val perp = abs((pt.x - midX) * nx + (pt.y - midY) * ny)
      if (perp > maxPerp) maxPerp = perp
    }
    if (maxPerp > max(record.strokeWidthPx * 1.8f, chord * maxPerpSpreadRatio)) return null
    return AxisBarInfo(angleRad = angle, length = chord, midX = midX, midY = midY)
  }

  private fun isHorizontalBar(
    record: BrushMathStrokeRecord,
    scale: Float = record.renderScale,
    maxSlopeRatio: Float = 0.34f,
  ): Boolean {
    val pts = record.points
    if (pts.size < 2) return false
    val s = if (scale.isFinite() && scale > 0.001f) scale else 1f
    val w = record.bounds.width()
    val h = record.bounds.height()
    val minW = max(2f, min(10f / s, record.strokeWidthPx * 1.15f).coerceAtLeast(1.5f))
    if (w < minW) return false
    val maxH = max(record.strokeWidthPx * 2.2f, w * maxSlopeRatio)
    if (h > maxH) return false
    val endDx = abs(pts.last().x - pts.first().x)
    val endDy = abs(pts.last().y - pts.first().y)
    if (endDx < w * 0.72f) return false
    if (endDy > max(record.strokeWidthPx * 1.8f, endDx * maxSlopeRatio)) return false
    val chord = dist(pts.first(), pts.last()).coerceAtLeast(1e-3f)
    if (pathLength(pts) > chord * 1.38f) return false
    return true
  }

  private fun isVerticalBar(
    record: BrushMathStrokeRecord,
    scale: Float = record.renderScale,
    maxSlopeRatio: Float = 0.38f,
  ): Boolean {
    val pts = record.points
    if (pts.size < 2) return false
    val s = if (scale.isFinite() && scale > 0.001f) scale else 1f
    val w = record.bounds.width()
    val h = record.bounds.height()
    val minH = max(8f / s, record.strokeWidthPx * 1.8f)
    if (h < minH) return false
    val maxW = max(record.strokeWidthPx * 2.2f, h * maxSlopeRatio)
    if (w > maxW) return false
    val endDy = abs(pts.last().y - pts.first().y)
    if (endDy < h * 0.70f) return false
    val chord = dist(pts.first(), pts.last()).coerceAtLeast(1e-3f)
    if (pathLength(pts) > chord * 1.38f) return false
    return true
  }

  private fun isClosedOvalLoop(record: BrushMathStrokeRecord, refHeight: Float): Boolean {
    val pts = record.points
    if (pts.size < 5) return false
    val w = record.bounds.width()
    val h = record.bounds.height()
    val s = if (record.renderScale.isFinite() && record.renderScale > 0.001f) record.renderScale else 1f
    if (h < max(10f / s, refHeight * 0.35f) || w < max(6f / s, h * 0.28f)) return false
    if (w > h * 1.35f) return false
    val endDist = dist(pts.first(), pts.last())
    return endDist <= max(w, h) * 0.42f && pathLength(pts) >= (w + h) * 1.35f
  }

  private fun isDot(record: BrushMathStrokeRecord, refHeight: Float): Boolean {
    val w = record.bounds.width()
    val h = record.bounds.height()
    val s = if (record.renderScale.isFinite() && record.renderScale > 0.001f) record.renderScale else 1f
    val limit = max(min(10f / s, record.strokeWidthPx * 1.85f), refHeight * 0.20f)
    if (w > limit || h > limit) return false
    if (w > 4f / s && h > w * 1.25f && h > refHeight * 0.14f) return false
    return true
  }

  private fun boundsIntersectOrNear(
    a: StrokePointBounds,
    b: StrokePointBounds,
    pad: Float,
  ): Boolean =
    a.minX - pad <= b.maxX &&
      a.maxX + pad >= b.minX &&
      a.minY - pad <= b.maxY &&
      a.maxY + pad >= b.minY

  private fun parenCurveDirection(record: BrushMathStrokeRecord, refHeight: Float): Char? {
    val pts = record.points
    if (pts.size < 4) return null
    val w = record.bounds.width()
    val h = record.bounds.height()
    val s = if (record.renderScale.isFinite() && record.renderScale > 0.001f) record.renderScale else 1f
    val minH = max(12f / s, refHeight * 0.45f)
    if (h < minH || w > h * 0.58f || w < h * 0.08f) return null
    val startEndDist = dist(pts.first(), pts.last())
    val endDy = abs(pts.last().y - pts.first().y)
    if (startEndDist < h * 0.58f || endDy < h * 0.58f) return null
    val endAvgX = (pts.first().x + pts.last().x) * 0.5f
    var maxAbsBulge = 0f
    var bestBulge = 0f
    var bestBulgeY = record.bounds.centerY()
    for (i in 1 until pts.size - 1) {
      val b = pts[i].x - endAvgX
      if (abs(b) > maxAbsBulge) {
        maxAbsBulge = abs(b)
        bestBulge = b
        bestBulgeY = pts[i].y
      }
    }
    // Reject digits like `9` or `6` whose horizontal bulge sits in the top/bottom loop instead of center.
    val bulgeYFrac = (bestBulgeY - record.bounds.minY) / h.coerceAtLeast(1f)
    if (bulgeYFrac !in 0.28f..0.72f) return null
    return when {
      bestBulge < -w * 0.28f -> '('
      bestBulge > w * 0.28f -> ')'
      else -> null
    }
  }

  private fun isCursiveXPair(
    left: BrushMathStrokeRecord,
    right: BrushMathStrokeRecord,
    refHeight: Float,
  ): Boolean {
    val leftDir = parenCurveDirection(left, refHeight * 0.8f) ?: return false
    val rightDir = parenCurveDirection(right, refHeight * 0.8f) ?: return false
    if (leftDir != ')' || rightDir != '(') return false
    val lh = left.bounds.height()
    val rh = right.bounds.height()
    val minH = min(lh, rh).coerceAtLeast(1f)
    val maxH = max(lh, rh).coerceAtLeast(1f)
    if (minH / maxH < 0.45f) return false
    val overlapY = min(left.bounds.maxY, right.bounds.maxY) - max(left.bounds.minY, right.bounds.minY)
    if (overlapY < minH * 0.50f) return false
    val gapX = right.bounds.minX - left.bounds.maxX
    val minW = min(left.bounds.width(), right.bounds.width()).coerceAtLeast(1f)
    if (gapX < -minW * 0.70f || gapX > maxH * 0.36f) return false
    return left.bounds.centerX() < right.bounds.centerX()
  }

  private fun segmentsIntersect(a1: Offset, a2: Offset, b1: Offset, b2: Offset): Boolean {
    val d1x = a2.x - a1.x
    val d1y = a2.y - a1.y
    val d2x = b2.x - b1.x
    val d2y = b2.y - b1.y
    val denom = d1x * d2y - d1y * d2x
    if (abs(denom) < 1e-4f) return false
    val t = ((b1.x - a1.x) * d2y - (b1.y - a1.y) * d2x) / denom
    val u = ((b1.x - a1.x) * d1y - (b1.y - a1.y) * d1x) / denom
    return t in 0.15f..0.85f && u in 0.15f..0.85f
  }

  private fun isDiagonalXPair(
    a: BrushMathStrokeRecord,
    b: BrushMathStrokeRecord,
    scale: Float,
    refHeight: Float,
  ): Boolean {
    val barA = extractStraightBar(a, scale) ?: return false
    val barB = extractStraightBar(b, scale) ?: return false
    val minLen = max(12f / scale, refHeight * 0.42f)
    if (barA.length < minLen || barB.length < minLen) return false
    val lenRatio = min(barA.length, barB.length) / max(barA.length, barB.length).coerceAtLeast(1e-3f)
    if (lenRatio < 0.50f) return false
    val degA = abs(Math.toDegrees(barA.angleRad.toDouble()))
    val degB = abs(Math.toDegrees(barB.angleRad.toDouble()))
    // Both strokes must be distinctly diagonal (rejects `+` and `t`).
    if (degA !in 22.0..72.0 || degB !in 22.0..72.0) return false
    if (barA.angleRad * barB.angleRad >= 0f) return false
    val midDist = hypot(barA.midX - barB.midX, barA.midY - barB.midY)
    if (midDist > max(barA.length, barB.length) * 0.34f) return false
    return segmentsIntersect(a.points.first(), a.points.last(), b.points.first(), b.points.last())
  }

  private fun isPlusPair(
    a: BrushMathStrokeRecord,
    b: BrushMathStrokeRecord,
    scale: Float,
    refHeight: Float,
  ): Boolean {
    val hBar: BrushMathStrokeRecord
    val vBar: BrushMathStrokeRecord
    when {
      isHorizontalBar(a, scale, maxSlopeRatio = 0.30f) && isVerticalBar(b, scale, maxSlopeRatio = 0.36f) -> {
        hBar = a
        vBar = b
      }
      isHorizontalBar(b, scale, maxSlopeRatio = 0.30f) && isVerticalBar(a, scale, maxSlopeRatio = 0.36f) -> {
        hBar = b
        vBar = a
      }
      else -> return false
    }
    val hw = hBar.bounds.width()
    val vh = vBar.bounds.height()
    val minDim = max(10f / scale, refHeight * 0.30f)
    if (hw < minDim || vh < minDim) return false
    val ratio = min(hw, vh) / max(hw, vh).coerceAtLeast(1e-3f)
    if (ratio < 0.40f) return false
    val hMidY = hBar.bounds.centerY()
    val vMidX = vBar.bounds.centerX()
    val vCrosses = vBar.bounds.minY < hMidY - vh * 0.18f && vBar.bounds.maxY > hMidY + vh * 0.18f
    val hCrosses = hBar.bounds.minX < vMidX - hw * 0.18f && hBar.bounds.maxX > vMidX + hw * 0.18f
    if (!vCrosses || !hCrosses) return false
    val centerDist = hypot(hBar.bounds.centerX() - vMidX, hMidY - vBar.bounds.centerY())
    return centerDist <= max(hw, vh) * 0.30f
  }

  private fun isCursiveYPair(
    left: BrushMathStrokeRecord,
    right: BrushMathStrokeRecord,
    refHeight: Float,
  ): Boolean {
    val lPts = left.points
    val rPts = right.points
    if (lPts.size < 3 || rPts.size < 2) return false
    val lb = left.bounds
    val rb = right.bounds
    val lw = lb.width()
    val lh = lb.height()
    val rw = rb.width()
    val rh = rb.height()
    val s = if (left.renderScale.isFinite() && left.renderScale > 0.001f) left.renderScale else 1f
    if (lh < max(10f / s, refHeight * 0.28f) || lw < max(8f / s, lh * 0.40f)) return false
    if (rh < lh * 1.15f || rw > rh * 0.85f) return false
    val midPt = lPts[lPts.size / 2]
    val endsHigh = lPts.first().y <= lb.minY + lh * 0.42f && lPts.last().y <= lb.minY + lh * 0.42f
    val middleLow = midPt.y >= lb.maxY - lh * 0.30f
    if (!endsHigh || !middleLow) return false
    val descendsBelow = rb.maxY >= lb.maxY + lh * 0.42f
    val startsNearCupTop = rb.minY <= lb.maxY - lh * 0.15f
    val gapX = rb.minX - lb.maxX
    val horizontallyAttached = gapX <= max(6f / s, lw * 0.28f) && rb.centerX() >= lb.centerX()
    return descendsBelow && startsNearCupTop && horizontallyAttached
  }

  private fun hasVerticalStemNeighbor(
    arc: BrushMathStrokeRecord,
    all: List<BrushMathStrokeRecord>,
    scale: Float,
  ): Boolean {
    val pad = max(8f / scale, arc.bounds.height() * 0.22f)
    return all.any { other ->
      if (other.strokeId == arc.strokeId) return@any false
      val ow = other.bounds.width()
      val oh = other.bounds.height()
      val isTallStem = oh >= arc.bounds.height() * 0.75f && ow <= oh * 0.45f
      isTallStem && boundsIntersectOrNear(other.bounds, arc.bounds, pad)
    }
  }

  private fun rotatePoint(pt: Offset, cx: Float, cy: Float, cosA: Float, sinA: Float): Offset {
    val dx = pt.x - cx
    val dy = pt.y - cy
    return Offset(cx + dx * cosA - dy * sinA, cy + dx * sinA + dy * cosA)
  }

  private fun rotateRecord(
    rec: BrushMathStrokeRecord,
    cx: Float,
    cy: Float,
    angleRad: Float,
  ): BrushMathStrokeRecord {
    val cosA = kotlin.math.cos(angleRad.toDouble()).toFloat()
    val sinA = kotlin.math.sin(angleRad.toDouble()).toFloat()
    val rotPts = rec.points.map { rotatePoint(it, cx, cy, cosA, sinA) }
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (p in rotPts) {
      if (p.x < minX) minX = p.x
      if (p.x > maxX) maxX = p.x
      if (p.y < minY) minY = p.y
      if (p.y > maxY) maxY = p.y
    }
    return rec.copy(
      points = rotPts,
      bounds = StrokePointBounds(minX, maxX, minY, maxY),
    )
  }

  private fun buildEqualsTriggerIfValid(
    s1: BrushMathStrokeRecord,
    s2: BrushMathStrokeRecord,
    scale: Float,
    allRecords: List<BrushMathStrokeRecord>,
    allowTilted: Boolean,
  ): MathEqualsTrigger? {
    val b1 = extractStraightBar(s1, scale, maxPerpSpreadRatio = 0.26f) ?: return null
    val b2 = extractStraightBar(s2, scale, maxPerpSpreadRatio = 0.26f) ?: return null
    if (angleDiffModPi(b1.angleRad, b2.angleRad) > Math.toRadians(22.0).toFloat()) return null
    val avgAngle =
      if (angleDiffModPi(b1.angleRad, b2.angleRad) < 1e-3f) {
        b1.angleRad
      } else {
        val sx = kotlin.math.cos(b1.angleRad * 2.0) + kotlin.math.cos(b2.angleRad * 2.0)
        val sy = kotlin.math.sin(b1.angleRad * 2.0) + kotlin.math.sin(b2.angleRad * 2.0)
        normalizeBarAngle((0.5 * kotlin.math.atan2(sy, sx)).toFloat())
      }
    val absDeg = abs(Math.toDegrees(avgAngle.toDouble()))
    val isTilted = absDeg > 20.0
    if (isTilted && !allowTilted) return null

    // Measure overlap & perpendicular gap along the pair's own axis.
    val ux = kotlin.math.cos(avgAngle.toDouble()).toFloat()
    val uy = kotlin.math.sin(avgAngle.toDouble()).toFloat()
    val nx = -uy
    val ny = ux
    val minL = min(b1.length, b2.length)
    val maxL = max(b1.length, b2.length)
    if (minL / maxL.coerceAtLeast(1e-3f) < 0.34f) return null

    val proj1 = s1.points.map { it.x * ux + it.y * uy }
    val proj2 = s2.points.map { it.x * ux + it.y * uy }
    val overlap = min(proj1.max(), proj2.max()) - max(proj1.min(), proj2.min())
    if (overlap < minL * 0.28f) return null

    val perp1 = b1.midX * nx + b1.midY * ny
    val perp2 = b2.midX * nx + b2.midY * ny
    val gap = abs(perp1 - perp2)
    val avgStrokeW = (s1.strokeWidthPx + s2.strokeWidthPx) * 0.5f
    val minGap = max(min(4f / scale, avgStrokeW * 0.4f), minL * 0.08f)
    val maxGap = max(max(92f / scale, avgStrokeW * 8f), maxL * 1.75f)
    if (gap !in minGap..maxGap) return null

    val midX = (b1.midX + b2.midX) * 0.5f
    val midY = (b1.midY + b2.midY) * 0.5f
    // Reject if a third stroke cleanly cuts across both bars (e.g. `H`, `#`, box).
    val crossedByOther =
      allRecords.any { other ->
        if (other.strokeId == s1.strokeId || other.strokeId == s2.strokeId) return@any false
        val op = other.points.map { (it.x - midX) * nx + (it.y - midY) * ny }
        val ou = other.points.map { (it.x - midX) * ux + (it.y - midY) * uy }
        val nearMid = ou.min() <= maxL * 0.48f && ou.max() >= -maxL * 0.48f
        val crossesBoth = op.min() < -gap * 0.65f && op.max() > gap * 0.65f
        nearMid && crossesBoth
      }
    if (crossedByOther) return null

    // For tilted/vertical `=` candidates, require at least 2 nearby strokes aligned with its axis.
    if (isTilted) {
      val alignedCount =
        allRecords.count { other ->
          if (other.strokeId == s1.strokeId || other.strokeId == s2.strokeId) return@count false
          val cx = other.bounds.centerX() - midX
          val cy = other.bounds.centerY() - midY
          val along = abs(cx * ux + cy * uy)
          val perp = abs(cx * nx + cy * ny)
          along in (maxL * 0.4f)..max(maxL * 16f, 1100f / scale) && perp <= max(gap * 2.6f, maxL * 1.8f)
        }
      if (alignedCount < 2) return null
    }

    val merged =
      StrokePointBounds(
        minX = min(s1.bounds.minX, s2.bounds.minX),
        maxX = max(s1.bounds.maxX, s2.bounds.maxX),
        minY = min(s1.bounds.minY, s2.bounds.minY),
        maxY = max(s1.bounds.maxY, s2.bounds.maxY),
      )
    return MathEqualsTrigger(
      stroke1 = s1,
      stroke2 = s2,
      bounds = merged,
      centerY = merged.centerY(),
      height = max(gap * 2.1f, maxL * 1.15f),
    )
  }

  private fun equalsTriggerAngleRad(trigger: MathEqualsTrigger): Float {
    val p1a = trigger.stroke1.points.first()
    val p1b = trigger.stroke1.points.last()
    val p2a = trigger.stroke2.points.first()
    val p2b = trigger.stroke2.points.last()
    val a1 = normalizeBarAngle(kotlin.math.atan2((p1b.y - p1a.y).toDouble(), (p1b.x - p1a.x).toDouble()).toFloat())
    val a2 = normalizeBarAngle(kotlin.math.atan2((p2b.y - p2a.y).toDouble(), (p2b.x - p2a.x).toDouble()).toFloat())
    val sx = kotlin.math.cos(a1 * 2.0) + kotlin.math.cos(a2 * 2.0)
    val sy = kotlin.math.sin(a1 * 2.0) + kotlin.math.sin(a2 * 2.0)
    return normalizeBarAngle((0.5 * kotlin.math.atan2(sy, sx)).toFloat())
  }

  /**
   * Non-directional `=` detector: searches the last [MAX_MATH_RECENT_STROKES] strokes for the
   * most recent valid `=` pair regardless of whether `=` was drawn last, first, or in the middle
   * (e.g., `x²-2x+1=0`, `= 4/9`, `0 = x²-1`, or tilted equations).
   */
  fun detectEqualsSign(records: List<BrushMathStrokeRecord>): MathEqualsTrigger? {
    if (records.size < 3) return null
    val scale = safeScale(records)
    val pool =
      if (records.size > MAX_MATH_RECENT_STROKES) {
        records.subList(records.size - MAX_MATH_RECENT_STROKES, records.size)
      } else {
        records
      }
    // Pass 1: Horizontal / gently sloped `=` (most recent pair first).
    for (j in pool.size - 1 downTo 1) {
      val s2 = pool[j]
      if (!isHorizontalBar(s2, scale, maxSlopeRatio = 0.36f)) continue
      val lookbackStart = (j - 6).coerceAtLeast(0)
      for (i in j - 1 downTo lookbackStart) {
        val s1 = pool[i]
        if (!isHorizontalBar(s1, scale, maxSlopeRatio = 0.36f)) continue
        val trigger = buildEqualsTriggerIfValid(s1, s2, scale, pool, allowTilted = false)
        if (trigger != null) return trigger
      }
    }
    // Pass 2: Tilted / vertical `=` (only when surrounding strokes align with its axis).
    for (j in pool.size - 1 downTo 1) {
      val s2 = pool[j]
      if (extractStraightBar(s2, scale) == null) continue
      val lookbackStart = (j - 6).coerceAtLeast(0)
      for (i in j - 1 downTo lookbackStart) {
        val s1 = pool[i]
        if (extractStraightBar(s1, scale) == null) continue
        val trigger = buildEqualsTriggerIfValid(s1, s2, scale, pool, allowTilted = true)
        if (trigger != null) return trigger
      }
    }
    return null
  }

  /**
   * Returns a [MathEqualsTrigger] if the latest stroke pairs with an adjacent earlier horizontal
   * stroke to form a drawn `=` sign. Scale-invariant across zoom levels and paged/PDF canvases.
   */
  fun detectTrailingEqualsSign(records: List<BrushMathStrokeRecord>): MathEqualsTrigger? {
    if (records.size < 3) return null
    val scale = safeScale(records)
    val latest = records.last()
    if (!isHorizontalBar(latest, scale, maxSlopeRatio = 0.36f)) return null
    val lookbackStart = (records.size - 5).coerceAtLeast(0)
    for (i in records.size - 2 downTo lookbackStart) {
      val prev = records[i]
      if (!isHorizontalBar(prev, scale, maxSlopeRatio = 0.36f)) continue
      val trigger = buildEqualsTriggerIfValid(prev, latest, scale, records, allowTilted = false)
      if (trigger != null) return trigger
    }
    return null
  }

  private fun isRadicalStroke(record: BrushMathStrokeRecord, refHeight: Float): Boolean {
    val pts = record.points
    if (pts.size < 4) return false
    val b = record.bounds
    val w = b.width()
    val h = b.height()
    val s = if (record.renderScale.isFinite() && record.renderScale > 0.001f) record.renderScale else 1f
    val minW = max(14f / s, refHeight * 0.35f)
    val minH = max(12f / s, refHeight * 0.30f)
    if (w < minW || h < minH) return false
    var maxYIdx = 0
    for (i in pts.indices) {
      if (pts[i].y > pts[maxYIdx].y) maxYIdx = i
    }
    val bottomPt = pts[maxYIdx]
    val endPt = pts.last()
    val bottomInLeftHalf = bottomPt.x <= b.minX + w * 0.56f && bottomPt.y >= b.maxY - h * 0.24f
    val endAtTopRight = endPt.x >= b.maxX - w * 0.18f && endPt.y <= b.minY + h * 0.44f
    val hasRoof = (endPt.x - b.minX) > w * 0.55f && maxYIdx < pts.size - 1
    val dropsToVertex = bottomPt.y - pts.first().y >= h * 0.24f
    val risesHigherThanStart = pts.first().y >= endPt.y + h * 0.18f
    return bottomInLeftHalf && endAtTopRight && hasRoof && dropsToVertex && risesHigherThanStart
  }

  private fun findRadicalCheckPeak(record: BrushMathStrokeRecord, refHeight: Float): Offset? {
    val pts = record.points
    if (pts.size < 3) return null
    val b = record.bounds
    val w = b.width()
    val h = b.height()
    val s = if (record.renderScale.isFinite() && record.renderScale > 0.001f) record.renderScale else 1f
    if (h < max(12f / s, refHeight * 0.35f) || w < max(8f / s, refHeight * 0.16f)) return null
    if (w > h * 1.4f) return null
    var maxYIdx = 0
    for (i in pts.indices) {
      if (pts[i].y > pts[maxYIdx].y) maxYIdx = i
    }
    if (maxYIdx <= 0 || maxYIdx >= pts.size - 1) return null
    val startPt = pts.first()
    val bottomPt = pts[maxYIdx]
    val endPt = pts.last()
    val dropsDown = bottomPt.y - startPt.y >= h * 0.22f
    val risesToPeak = bottomPt.y - endPt.y >= h * 0.58f
    val risesHigherThanStart = startPt.y >= endPt.y + h * 0.18f
    val movesRight = endPt.x > bottomPt.x + w * 0.18f && endPt.x >= b.maxX - w * 0.20f
    val topPeak = endPt.y <= b.minY + h * 0.28f
    return if (dropsDown && risesToPeak && risesHigherThanStart && movesRight && topPeak) endPt else null
  }

  private fun findTwoStrokeRadicals(
    strokes: List<BrushMathStrokeRecord>,
    refHeight: Float,
    scale: Float,
  ): List<TwoStrokeRadicalMatch> {
    val bars = strokes.filter { isHorizontalBar(it, scale, maxSlopeRatio = 0.28f) }
    if (bars.isEmpty()) return emptyList()
    val usedBars = mutableSetOf<Long>()
    val matches = mutableListOf<TwoStrokeRadicalMatch>()
    for (rec in strokes) {
      if (rec.strokeId in usedBars) continue
      val peak = findRadicalCheckPeak(rec, refHeight) ?: continue
      val matchingBar =
        bars
          .filter { bar ->
            bar.strokeId != rec.strokeId &&
              bar.strokeId !in usedBars &&
              bar.bounds.width() >= max(16f / scale, refHeight * 0.32f) &&
              abs(bar.bounds.minX - peak.x) <= max(rec.bounds.width() * 0.72f, refHeight * 0.65f) &&
              abs(bar.bounds.centerY() - peak.y) <= max(rec.bounds.height() * 0.45f, refHeight * 0.50f) &&
              bar.bounds.maxX > peak.x + bar.bounds.width() * 0.50f
          }
          .minByOrNull { hypot(it.bounds.minX - peak.x, it.bounds.centerY() - peak.y) }
      if (matchingBar != null) {
        usedBars.add(matchingBar.strokeId)
        matches.add(TwoStrokeRadicalMatch(checkStroke = rec, roofBar = matchingBar))
      }
    }
    return matches
  }

  private fun hasFractionBarStructure(
    strokes: List<BrushMathStrokeRecord>,
    refHeight: Float,
    scale: Float,
  ): Boolean {
    val radicalRoofIds = findTwoStrokeRadicals(strokes, refHeight, scale).mapTo(HashSet()) { it.roofBar.strokeId }
    return strokes.any { bar ->
      if (bar.strokeId in radicalRoofIds || !isHorizontalBar(bar, scale, maxSlopeRatio = 0.36f)) return@any false
      val barW = bar.bounds.width()
      val barY = bar.bounds.centerY()
      val horizMin = bar.bounds.minX - barW * 0.45f
      val horizMax = bar.bounds.maxX + barW * 0.45f
      val hasAbove =
        strokes.any { o ->
          o.strokeId != bar.strokeId &&
            o.bounds.centerX() in horizMin..horizMax &&
            o.bounds.centerY() < barY - max(bar.bounds.height() * 0.5f, o.bounds.height() * 0.12f)
        }
      val hasBelow =
        strokes.any { o ->
          o.strokeId != bar.strokeId &&
            o.bounds.centerX() in horizMin..horizMax &&
            o.bounds.centerY() > barY + max(bar.bounds.height() * 0.5f, o.bounds.height() * 0.12f)
        }
      hasAbove && hasBelow
    }
  }

  suspend fun analyze2DExpression(
    allRecords: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
  ): Math2DAnalysisResult? {
    val trigger = detectEqualsSign(allRecords) ?: return null
    val scale = safeScale(allRecords)
    val eqIds = setOf(trigger.stroke1.strokeId, trigger.stroke2.strokeId)
    val recentPool =
      if (allRecords.size > MAX_MATH_RECENT_STROKES) {
        allRecords.subList(allRecords.size - MAX_MATH_RECENT_STROKES, allRecords.size)
      } else {
        allRecords
      }
    val eqAngle = equalsTriggerAngleRad(trigger)
    val shouldRotate = abs(Math.toDegrees(eqAngle.toDouble())) > 15.0
    val pivotX = trigger.bounds.centerX()
    val pivotY = trigger.bounds.centerY()
    val workingTrigger =
      if (shouldRotate) {
        val rs1 = rotateRecord(trigger.stroke1, pivotX, pivotY, -eqAngle)
        val rs2 = rotateRecord(trigger.stroke2, pivotX, pivotY, -eqAngle)
        val merged =
          StrokePointBounds(
            minX = min(rs1.bounds.minX, rs2.bounds.minX),
            maxX = max(rs1.bounds.maxX, rs2.bounds.maxX),
            minY = min(rs1.bounds.minY, rs2.bounds.minY),
            maxY = max(rs1.bounds.maxY, rs2.bounds.maxY),
          )
        MathEqualsTrigger(rs1, rs2, merged, merged.centerY(), trigger.height)
      } else {
        trigger
      }
    val workingPool =
      if (shouldRotate) {
        recentPool.map { rotateRecord(it, pivotX, pivotY, -eqAngle) }
      } else {
        recentPool
      }

    val candidates =
      workingPool
        .filter { it.strokeId !in eqIds }
        .filter { rec ->
          val verticalReach = max(workingTrigger.height * 5.8f, 340f / scale)
          val horizontalReach = max(workingTrigger.height * 22f, 1500f / scale)
          abs(rec.bounds.centerY() - workingTrigger.centerY) <= verticalReach &&
            abs(rec.bounds.centerX() - workingTrigger.bounds.centerX()) <= horizontalReach
        }
    if (candidates.isEmpty()) return null

    val lhsRaw = candidates.filter { it.bounds.centerX() < workingTrigger.bounds.minX + workingTrigger.bounds.width() * 0.15f }
    val rhsRaw = candidates.filter { it.bounds.centerX() > workingTrigger.bounds.maxX - workingTrigger.bounds.width() * 0.15f }
    var lhsStrokes = filterContiguousLine(lhsRaw, workingTrigger.bounds.minX, workingTrigger.centerY, workingTrigger.height, scale, isLeft = true)
    var rhsStrokes = filterContiguousLine(rhsRaw, workingTrigger.bounds.maxX, workingTrigger.centerY, workingTrigger.height, scale, isLeft = false)
    // Support reversed `= expr` (when nothing was written to the left of `=`, evaluate RHS as `expr=`).
    if (lhsStrokes.isEmpty() && rhsStrokes.isNotEmpty()) {
      lhsStrokes = rhsStrokes
      rhsStrokes = emptyList()
    }
    if (lhsStrokes.isEmpty()) return null

    val lineMetrics = computeLineMetrics(lhsStrokes + rhsStrokes, workingTrigger, scale)
    val refHeight = lineMetrics.refHeight
    val lhsHasFraction = hasFractionBarStructure(lhsStrokes, refHeight, scale)
    val rhsHasFraction = rhsStrokes.isNotEmpty() && hasFractionBarStructure(rhsStrokes, refHeight, scale)

    var evaluated: MathEvaluationResult? = null
    val lhsExprCands = parseRegionToExpressionCandidates(lhsStrokes, engine, refHeight, lineMetrics)
    val rhsExprCands =
      if (rhsStrokes.isNotEmpty()) {
        parseRegionToExpressionCandidates(rhsStrokes, engine, refHeight, lineMetrics)
      } else {
        listOf("")
      }
    if (lhsExprCands.isNotEmpty() && rhsExprCands.isNotEmpty()) {
      outer@ for (lCand in lhsExprCands) {
        if (lCand.isBlank()) continue
        for (rCand in rhsExprCands) {
          if (rhsStrokes.isNotEmpty() && rCand.isBlank()) continue
          val combined = if (rCand.isNotBlank()) "$lCand=$rCand" else "$lCand="
          val attempt = FreeCanvasMathEngine.evaluateExpression(combined, allowNamedFunctions = true)
          if (attempt != null) {
            evaluated = attempt
            break@outer
          }
        }
      }
    }

    // Whole-region ML Kit fallback ONLY when a side does NOT contain a vertical fraction bar
    // (prevents `4/9=` from ever collapsing to `49`!).
    if (evaluated == null && !lhsHasFraction && !rhsHasFraction) {
      val lhsBounds = mergeBounds(lhsStrokes.map { it.bounds })
      val lhsCandidates = lhsBounds?.let { recognizeCandidatesWithMlKit(lhsStrokes, it, engine) }.orEmpty()
      val rhsCandidates =
        if (rhsStrokes.isNotEmpty()) {
          val rhsBounds = mergeBounds(rhsStrokes.map { it.bounds })
          rhsBounds?.let { recognizeCandidatesWithMlKit(rhsStrokes, it, engine) }.orEmpty()
        } else {
          listOf("")
        }
      if (rhsStrokes.isEmpty() || rhsCandidates.isNotEmpty()) {
        outer@ for (lCand in lhsCandidates) {
          val cleanL = lCand.trimEnd('=')
          if (cleanL.isBlank()) continue
          for (rCand in rhsCandidates) {
            val cleanR = normalizeSingleZeroCandidate(rCand.trimStart('='), rhsStrokes, refHeight)
            if (rhsStrokes.isNotEmpty() && cleanR.isBlank()) continue
            val combined = if (cleanR.isNotBlank()) "$cleanL=$cleanR" else "$cleanL="
            val attempt =
              FreeCanvasMathEngine.evaluateExpression(combined, allowNamedFunctions = true)
                ?: FreeCanvasMathEngine.evaluateExpression(
                  disambiguateMathOcrDigits(cleanL) +
                    if (cleanR.isNotBlank()) "=${disambiguateMathOcrDigits(cleanR)}" else "=",
                  allowNamedFunctions = true,
                )
            if (attempt != null) {
              evaluated = attempt
              break@outer
            }
          }
        }
      }
    }
    val finalEvaluation = evaluated ?: return null

    val anchorRightXRot =
      if (rhsStrokes.isNotEmpty() || lhsRaw.isNotEmpty()) {
        max(workingTrigger.bounds.maxX, (lhsStrokes + rhsStrokes).maxOf { it.bounds.maxX })
      } else {
        workingTrigger.bounds.maxX
      }
    val finalAnchor =
      if (shouldRotate) {
        val cosA = kotlin.math.cos(eqAngle.toDouble()).toFloat()
        val sinA = kotlin.math.sin(eqAngle.toDouble()).toFloat()
        rotatePoint(Offset(anchorRightXRot, workingTrigger.centerY), pivotX, pivotY, cosA, sinA)
      } else {
        Offset(anchorRightXRot, workingTrigger.centerY)
      }
    val allExprStrokes = lhsStrokes + rhsStrokes
    val exprHeight =
      max(
        workingTrigger.height,
        allExprStrokes.map { it.bounds.height() }.sorted().let { hs -> hs[hs.size / 2] * 1.1f },
      ).coerceAtLeast(10f / scale)

    return Math2DAnalysisResult(
      evaluation = finalEvaluation,
      anchorLeftX = finalAnchor.x,
      anchorCenterY = finalAnchor.y,
      expressionHeight = exprHeight,
      color = trigger.stroke2.color,
      strokeWidthPx = trigger.stroke2.strokeWidthPx,
    )
  }

  private fun normalizeSingleZeroCandidate(
    raw: String,
    strokes: List<BrushMathStrokeRecord>,
    refHeight: Float,
  ): String {
    if ((raw == "O" || raw == "o" || raw == "D") && strokes.size == 1 && isClosedOvalLoop(strokes.first(), refHeight)) {
      return "0"
    }
    return raw
  }

  private fun computeLineMetrics(
    strokes: List<BrushMathStrokeRecord>,
    trigger: MathEqualsTrigger,
    scale: Float,
  ): LineMetrics {
    val nonBarHeights =
      strokes
        .filter { !isHorizontalBar(it, scale) }
        .map { it.bounds.height() }
        .filter { it > 0f }
        .sorted()
    val refHeight =
      if (nonBarHeights.isEmpty()) trigger.height
      else max(trigger.height, nonBarHeights[nonBarHeights.size / 2])
    val onLine =
      strokes.filter {
        !isHorizontalBar(it, scale) &&
          !isDot(it, refHeight) &&
          abs(it.bounds.centerY() - trigger.centerY) <= refHeight * 0.65f
      }
    val baselineBottomY =
      if (onLine.isEmpty()) trigger.bounds.maxY + refHeight * 0.25f
      else onLine.map { it.bounds.maxY }.sorted().let { it[it.size / 2] }
    val capTopY =
      if (onLine.isEmpty()) trigger.bounds.minY - refHeight * 0.25f
      else onLine.map { it.bounds.minY }.sorted().let { it[it.size / 2] }
    return LineMetrics(
      centerY = trigger.centerY,
      refHeight = refHeight,
      baselineBottomY = baselineBottomY,
      capTopY = capTopY,
    )
  }

  private fun filterContiguousLine(
    strokes: List<BrushMathStrokeRecord>,
    edgeX: Float,
    lineCenterY: Float,
    eqHeight: Float,
    scale: Float,
    isLeft: Boolean,
  ): List<BrushMathStrokeRecord> {
    if (strokes.isEmpty()) return emptyList()
    val maxGap = max(eqHeight * 5.0f, 280f / scale)
    val ordered =
      if (isLeft) strokes.sortedByDescending { it.bounds.maxX }
      else strokes.sortedBy { it.bounds.minX }
    val kept = mutableListOf<BrushMathStrokeRecord>()
    var frontierX = edgeX
    for (s in ordered) {
      val dist =
        if (isLeft) (frontierX - s.bounds.maxX)
        else (s.bounds.minX - frontierX)
      val yOk = abs(s.bounds.centerY() - lineCenterY) <= max(eqHeight * 5.6f, 340f / scale)
      if (yOk && dist <= maxGap) {
        kept.add(s)
        frontierX = if (isLeft) min(frontierX, s.bounds.minX) else max(frontierX, s.bounds.maxX)
      } else if (kept.isNotEmpty() && dist > maxGap * 1.5f) {
        break
      }
    }
    return kept.sortedBy { it.bounds.minX }
  }

  private fun isUpperRightSuperscriptCandidate(
    candidate: BrushMathStrokeRecord,
    baseBounds: StrokePointBounds,
    refHeight: Float,
    scale: Float,
  ): Boolean {
    if (isHorizontalBar(candidate, scale) || isDot(candidate, refHeight)) return false
    val baseW = baseBounds.width().coerceAtLeast(1f)
    val baseH = baseBounds.height().coerceAtLeast(1f)
    val candH = candidate.bounds.height()
    val relativelySmaller = candH <= baseH * 0.88f || candidate.bounds.maxY <= baseBounds.maxY - baseH * 0.18f
    if (!relativelySmaller) return false
    val raisedCenter = candidate.bounds.centerY() < baseBounds.minY + baseH * 0.48f
    val liftedBaseline = candidate.bounds.maxY < baseBounds.maxY - baseH * 0.15f
    val toRightSide =
      candidate.bounds.centerX() > baseBounds.maxX - baseW * 0.16f &&
        candidate.bounds.minX >= baseBounds.minX + baseW * 0.34f
    val closeHorizontally = (candidate.bounds.minX - baseBounds.maxX) <= baseH * 1.45f
    return raisedCenter && liftedBaseline && toRightSide && closeHorizontally
  }

  private fun computeLocalRefHeight(
    strokes: List<BrushMathStrokeRecord>,
    outerRefHeight: Float,
    scale: Float,
  ): Float {
    val heights =
      strokes
        .filter { !isHorizontalBar(it, scale) }
        .map { it.bounds.height() }
        .filter { it > 0f }
        .sorted()
    if (heights.isEmpty()) return outerRefHeight
    val median = heights[heights.size / 2]
    val p75 = heights[((heights.size - 1) * 3) / 4]
    val local = max(median, p75 * 0.88f)
    return local.coerceIn(min(outerRefHeight, max(6f / scale, local)), max(outerRefHeight, local))
  }

  private suspend fun recognizeSideWithFallback(
    strokes: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
    refHeight: Float,
  ): String? {
    val parsed = parseRegionToExpression(strokes, engine, refHeight)
    if (!parsed.isNullOrBlank()) return parsed
    if (hasFractionBarStructure(strokes, refHeight, safeScale(strokes))) return null
    val bounds = mergeBounds(strokes.map { it.bounds }) ?: return null
    val cands = recognizeCandidatesWithMlKit(strokes, bounds, engine)
    return cands.firstOrNull()?.let { normalizeSingleZeroCandidate(it, strokes, refHeight) }
  }

  private suspend fun parseRegionToExpression(
    strokes: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
    refHeight: Float,
    lineMetrics: LineMetrics? = null,
  ): String? = parseRegionToExpressionCandidates(strokes, engine, refHeight, lineMetrics).firstOrNull()

  private suspend fun parseRegionToExpressionCandidates(
    strokes: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
    refHeight: Float,
    lineMetrics: LineMetrics? = null,
  ): List<String> {
    if (strokes.isEmpty()) return emptyList()
    val scale = safeScale(strokes)
    val localRefHeight = computeLocalRefHeight(strokes, refHeight, scale)
    val consumed = mutableSetOf<Long>()
    val tokens = mutableListOf<CandidateToken>()

    // Pre-identify 2-stroke radical roof bars so they are never treated as fraction bars.
    val twoStrokeRadicals = findTwoStrokeRadicals(strokes, localRefHeight, scale)
    val radicalRoofBarIds = twoStrokeRadicals.mapTo(HashSet()) { it.roofBar.strokeId }

    // Pass 1: Horizontal fraction bars (and `÷` signs) FIRST.
    val fractionBars =
      strokes
        .filter {
          it.strokeId !in consumed &&
            it.strokeId !in radicalRoofBarIds &&
            isHorizontalBar(it, scale, maxSlopeRatio = 0.36f)
        }
        .sortedByDescending { it.bounds.width() }
    for (bar in fractionBars) {
      if (bar.strokeId in consumed) continue
      val barW = bar.bounds.width()
      val barH = bar.bounds.height()
      val barY = bar.bounds.centerY()
      val crossTol = max(barH * 0.6f, bar.strokeWidthPx * 0.8f)
      val isCrossed =
        strokes.any { other ->
          if (other.strokeId in consumed || other.strokeId == bar.strokeId) return@any false
          val otherH = other.bounds.height()
          val minSideExtent = max(crossTol, otherH * 0.28f)
          other.bounds.maxX >= bar.bounds.minX - crossTol &&
            other.bounds.minX <= bar.bounds.maxX + crossTol &&
            other.bounds.minY < barY - minSideExtent &&
            other.bounds.maxY > barY + minSideExtent
        }
      if (isCrossed) continue

      val vertTol = max(barH, max(12f / scale, bar.strokeWidthPx * 1.4f))
      val maxReachY = max(max(barW * 2.2f, localRefHeight * 2.8f), 280f / scale)
      val horizMin = bar.bounds.minX - barW * 0.45f
      val horizMax = bar.bounds.maxX + barW * 0.45f
      val above =
        strokes
          .filter { other ->
            other.strokeId !in consumed &&
              other.strokeId != bar.strokeId &&
              other.bounds.centerX() in horizMin..horizMax &&
              other.bounds.centerY() < barY &&
              other.bounds.maxY <= barY + max(vertTol, other.bounds.height() * 0.38f) &&
              (barY - other.bounds.centerY()) <= maxReachY
          }
          .toMutableList()
      val below =
        strokes
          .filter { other ->
            other.strokeId !in consumed &&
              other.strokeId != bar.strokeId &&
              other.bounds.centerX() in horizMin..horizMax &&
              other.bounds.centerY() > barY &&
              other.bounds.minY >= barY - max(vertTol, other.bounds.height() * 0.38f) &&
              (other.bounds.centerY() - barY) <= maxReachY
          }
          .toMutableList()
      if (above.isNotEmpty() && below.isNotEmpty()) {
        val aboveIds = above.mapTo(HashSet()) { it.strokeId }
        val belowIds = below.mapTo(HashSet()) { it.strokeId }
        for (extra in strokes) {
          if (extra.strokeId in consumed || extra.strokeId == bar.strokeId) continue
          if (extra.strokeId in aboveIds || extra.strokeId in belowIds) continue
          if (extra.bounds.centerY() > barY &&
            below.any { base -> isUpperRightSuperscriptCandidate(extra, base.bounds, localRefHeight, scale) }
          ) {
            below.add(extra)
            belowIds.add(extra.strokeId)
          } else if (extra.bounds.centerY() < barY &&
            above.any { base -> isUpperRightSuperscriptCandidate(extra, base.bounds, localRefHeight, scale) }
          ) {
            above.add(extra)
            aboveIds.add(extra.strokeId)
          }
        }
        consumed.add(bar.strokeId)
        above.forEach { consumed.add(it.strokeId) }
        below.forEach { consumed.add(it.strokeId) }
        if (above.size == 1 && below.size == 1 && isDot(above.first(), localRefHeight) && isDot(below.first(), localRefHeight)) {
          val union = mergeBounds(listOf(bar.bounds, above.first().bounds, below.first().bounds)) ?: bar.bounds
          tokens.add(CandidateToken(union, listOf("/")))
        } else {
          // Never drop the fraction bar: fall back per-side (above / below) separately!
          val num = recognizeSideWithFallback(above, engine, localRefHeight) ?: return emptyList()
          val den = recognizeSideWithFallback(below, engine, localRefHeight) ?: return emptyList()
          val union = mergeBounds((above + below + bar).map { it.bounds }) ?: bar.bounds
          tokens.add(CandidateToken(union, listOf("(($num)/($den))")))
        }
      }
    }

    // Pass 2a: Two-stroke radicals (V-check + separate horizontal roof bar).
    for (match in twoStrokeRadicals) {
      val check = match.checkStroke
      val roof = match.roofBar
      if (check.strokeId in consumed || roof.strokeId in consumed) continue
      val radicand =
        strokes.filter { other ->
          other.strokeId !in consumed &&
            other.strokeId != check.strokeId &&
            other.strokeId != roof.strokeId &&
            other.bounds.centerX() > check.bounds.centerX() &&
            other.bounds.centerX() < roof.bounds.maxX + roof.bounds.width() * 0.22f &&
            other.bounds.centerY() > roof.bounds.minY - max(12f / scale, check.bounds.height() * 0.20f) &&
            other.bounds.centerY() < max(check.bounds.maxY, roof.bounds.maxY + check.bounds.height()) + check.bounds.height() * 0.40f
        }
      if (radicand.isNotEmpty()) {
        consumed.add(check.strokeId)
        consumed.add(roof.strokeId)
        radicand.forEach { consumed.add(it.strokeId) }
        val inner = recognizeSideWithFallback(radicand, engine, localRefHeight) ?: return emptyList()
        val union = mergeBounds((radicand + check + roof).map { it.bounds }) ?: roof.bounds
        tokens.add(CandidateToken(union, listOf("sqrt($inner)")))
      }
    }

    // Pass 2b: Single-stroke radicals (`√`).
    for (rec in strokes.sortedByDescending { it.bounds.width() }) {
      if (rec.strokeId in consumed) continue
      if (!isRadicalStroke(rec, localRefHeight)) continue
      val radicand =
        strokes.filter { other ->
          other.strokeId !in consumed &&
            other.strokeId != rec.strokeId &&
            other.bounds.centerX() > rec.bounds.minX + rec.bounds.width() * 0.16f &&
            other.bounds.centerX() < rec.bounds.maxX + rec.bounds.width() * 0.20f &&
            other.bounds.centerY() > rec.bounds.minY - rec.bounds.height() * 0.10f &&
            other.bounds.centerY() < rec.bounds.maxY + rec.bounds.height() * 0.42f
        }
      if (radicand.isNotEmpty()) {
        consumed.add(rec.strokeId)
        radicand.forEach { consumed.add(it.strokeId) }
        val inner = recognizeSideWithFallback(radicand, engine, localRefHeight) ?: return emptyList()
        val union = mergeBounds((radicand + rec).map { it.bounds }) ?: rec.bounds
        tokens.add(CandidateToken(union, listOf("sqrt($inner)")))
      }
    }

    // Pass 2c: Cursive `x` (`)` + `(`), cursive `y` (`u`-cup + descender), geometric `+`, and diagonal `x`.
    val remPairList = strokes.filter { it.strokeId !in consumed }.sortedBy { it.bounds.minX }
    for (i in 0 until remPairList.size) {
      val first = remPairList[i]
      if (first.strokeId in consumed) continue
      for (j in i + 1 until min(remPairList.size, i + 4)) {
        val second = remPairList[j]
        if (second.strokeId in consumed) continue
        when {
          isCursiveXPair(first, second, localRefHeight) -> {
            consumed.add(first.strokeId)
            consumed.add(second.strokeId)
            val union = mergeBounds(listOf(first.bounds, second.bounds)) ?: first.bounds
            tokens.add(CandidateToken(union, listOf("x")))
            break
          }
          isCursiveYPair(first, second, localRefHeight) -> {
            consumed.add(first.strokeId)
            consumed.add(second.strokeId)
            val union = mergeBounds(listOf(first.bounds, second.bounds)) ?: first.bounds
            tokens.add(CandidateToken(union, listOf("y")))
            break
          }
          isPlusPair(first, second, scale, localRefHeight) -> {
            consumed.add(first.strokeId)
            consumed.add(second.strokeId)
            val union = mergeBounds(listOf(first.bounds, second.bounds)) ?: first.bounds
            tokens.add(CandidateToken(union, listOf("+")))
            break
          }
          isDiagonalXPair(first, second, scale, localRefHeight) -> {
            consumed.add(first.strokeId)
            consumed.add(second.strokeId)
            val union = mergeBounds(listOf(first.bounds, second.bounds)) ?: first.bounds
            tokens.add(CandidateToken(union, listOf("x", "*")))
            break
          }
        }
      }
    }

    // Pass 3: Group remaining strokes into symbol/word clusters left-to-right.
    val remaining = strokes.filter { it.strokeId !in consumed }.sortedBy { it.bounds.minX }
    val clusters = groupIntoSymbolClusters(remaining, localRefHeight, lineMetrics)
    for (cluster in clusters) {
      val bounds = mergeBounds(cluster.map { it.bounds }) ?: continue
      val options: List<String> =
        if (cluster.size == 1) {
          val single = cluster.first()
          val parenDir = parenCurveDirection(single, localRefHeight)
          when {
            isDot(single, localRefHeight) -> listOf(".")
            isHorizontalBar(single, scale, maxSlopeRatio = 0.30f) -> listOf("-")
            parenDir != null && !hasVerticalStemNeighbor(single, remaining, scale) -> listOf(parenDir.toString())
            else -> rankClusterCandidates(cluster, bounds, engine, localRefHeight, lineMetrics)
          }
        } else {
          rankClusterCandidates(cluster, bounds, engine, localRefHeight, lineMetrics)
        }
      if (options.isNotEmpty()) {
        tokens.add(CandidateToken(bounds, options))
      }
    }

    if (tokens.isEmpty()) return emptyList()
    val sortedTokens = tokens.sortedBy { it.bounds.minX }

    // Pass 4: Assemble tokens with superscript detection.
    fun assemble(choices: List<String>): String {
      val assembled = StringBuilder()
      var prevBounds: StrokePointBounds? = null
      var lastWasSuperscript = false
      for (idx in sortedTokens.indices) {
        val tokBounds = sortedTokens[idx].bounds
        val text = choices[idx]
        val pb = prevBounds
        val isSuperscript =
          pb != null &&
            text.isNotEmpty() &&
            text.all { it.isDigit() || it == '-' || it == '.' || it.lowercaseChar() in 'a'..'z' } &&
            tokBounds.height() < pb.height() * 0.86f &&
            tokBounds.centerY() < pb.minY + pb.height() * 0.46f &&
            tokBounds.maxY < pb.maxY - pb.height() * 0.14f &&
            tokBounds.minX >= pb.centerX() - pb.width() * 0.12f &&
            (tokBounds.minX - pb.maxX) <= pb.height() * 1.45f
        if (isSuperscript) {
          if (lastWasSuperscript && assembled.endsWith(")")) {
            assembled.deleteCharAt(assembled.length - 1)
            assembled.append(text).append(")")
          } else {
            assembled.append("^(").append(text).append(")")
          }
          lastWasSuperscript = true
        } else {
          assembled.append(text)
          prevBounds = tokBounds
          lastWasSuperscript = false
        }
      }
      return assembled.toString()
    }

    val baseChoices = sortedTokens.map { it.options.first() }
    val results = LinkedHashSet<String>()
    assemble(baseChoices).takeIf { it.isNotBlank() }?.let { results.add(it) }
    // Add bounded single-token alternative swaps (handles ambiguous cursive variables / digits like `x` vs `*` vs `t`).
    for (idx in sortedTokens.indices) {
      val opts = sortedTokens[idx].options
      if (opts.size <= 1) continue
      for (altIdx in 1 until min(opts.size, 4)) {
        val mutated = baseChoices.toMutableList()
        mutated[idx] = opts[altIdx]
        assemble(mutated).takeIf { it.isNotBlank() }?.let { results.add(it) }
        if (results.size >= 16) break
      }
      if (results.size >= 16) break
    }
    return results.toList()
  }

  private fun isSingleHorizontalBarCluster(cluster: List<BrushMathStrokeRecord>, scale: Float): Boolean =
    cluster.size == 1 && isHorizontalBar(cluster.first(), scale, maxSlopeRatio = 0.30f)

  private fun groupIntoSymbolClusters(
    strokes: List<BrushMathStrokeRecord>,
    refHeight: Float,
    lineMetrics: LineMetrics? = null,
  ): List<List<BrushMathStrokeRecord>> {
    if (strokes.isEmpty()) return emptyList()
    val scale = safeScale(strokes)
    val horizontalBars = strokes.filter { isHorizontalBar(it, scale, maxSlopeRatio = 0.34f) }
    val clusters = mutableListOf<MutableList<BrushMathStrokeRecord>>()
    for (s in strokes) {
      val sIsBar = isHorizontalBar(s, scale, maxSlopeRatio = 0.34f)
      val intersectPad = max(4f / scale, min(refHeight * 0.08f, s.strokeWidthPx * 1.0f))
      val intersecting =
        clusters.lastOrNull { cluster ->
          if (isSingleHorizontalBarCluster(cluster, scale) && !sIsBar) {
            // Only merge with a minus bar if the stroke clearly intersects it (like `+` or `t`).
            if (!boundsIntersectOrNear(cluster.first().bounds, s.bounds, pad = intersectPad * 0.5f)) {
              return@lastOrNull false
            }
          }
          val clusterBounds = mergeBounds(cluster.map { it.bounds }) ?: return@lastOrNull false
          if (isUpperRightSuperscriptCandidate(s, clusterBounds, refHeight, scale)) {
            return@lastOrNull false
          }
          cluster.any { existing -> boundsIntersectOrNear(existing.bounds, s.bounds, pad = intersectPad) }
        }
      if (intersecting != null) {
        intersecting.add(s)
        continue
      }
      val lastCluster = clusters.lastOrNull()
      if (lastCluster == null) {
        clusters.add(mutableListOf(s))
        continue
      }
      // Never glue a digit/letter right onto an isolated minus bar `-`!
      if (isSingleHorizontalBarCluster(lastCluster, scale) || sIsBar) {
        clusters.add(mutableListOf(s))
        continue
      }
      val clusterBounds = mergeBounds(lastCluster.map { it.bounds }) ?: s.bounds
      if (isUpperRightSuperscriptCandidate(s, clusterBounds, refHeight, scale)) {
        clusters.add(mutableListOf(s))
        continue
      }
      // Never merge two strokes separated vertically by a horizontal bar (protects `4/9`).
      val separatedByBar =
        horizontalBars.any { bar ->
          if (bar.strokeId == s.strokeId || lastCluster.any { it.strokeId == bar.strokeId }) return@any false
          val barY = bar.bounds.centerY()
          val sAbove = s.bounds.centerY() < barY
          val cBelow = clusterBounds.centerY() > barY
          val sBelow = s.bounds.centerY() > barY
          val cAbove = clusterBounds.centerY() < barY
          val barOverlapsX =
            bar.bounds.maxX >= min(s.bounds.minX, clusterBounds.minX) - bar.bounds.width() * 0.25f &&
              bar.bounds.minX <= max(s.bounds.maxX, clusterBounds.maxX) + bar.bounds.width() * 0.25f
          barOverlapsX && ((sAbove && cBelow) || (sBelow && cAbove))
        }
      if (separatedByBar) {
        clusters.add(mutableListOf(s))
        continue
      }
      val overlapX = min(s.bounds.maxX, clusterBounds.maxX) - max(s.bounds.minX, clusterBounds.minX)
      val overlapY = min(s.bounds.maxY, clusterBounds.maxY) - max(s.bounds.minY, clusterBounds.minY)
      val maxH = max(s.bounds.height(), clusterBounds.height()).coerceAtLeast(refHeight * 0.25f)
      val gapX = s.bounds.minX - clusterBounds.maxX
      // Strict vertical overlap requirement so stacked numbers (`4` above `9`) never merge.
      val sameRow = overlapY > -maxH * 0.04f && abs(s.bounds.centerY() - clusterBounds.centerY()) <= maxH * 0.60f
      val bothRaisedAboveBaseline =
        lineMetrics != null &&
          s.bounds.maxY < lineMetrics.baselineBottomY - lineMetrics.refHeight * 0.22f &&
          clusterBounds.maxY < lineMetrics.baselineBottomY - lineMetrics.refHeight * 0.22f
      val mergesMultiStrokeSymbol = overlapX > -maxH * 0.14f && sameRow
      if (mergesMultiStrokeSymbol) {
        lastCluster.add(s)
      } else if (gapX <= maxH * (if (bothRaisedAboveBaseline) 0.72f else 0.62f) && sameRow) {
        lastCluster.add(s)
      } else {
        clusters.add(mutableListOf(s))
      }
    }
    return clusters
  }

  private fun buildNormalizedInkStrokes(
    cluster: List<BrushMathStrokeRecord>,
    bounds: StrokePointBounds,
  ): Triple<List<HandwritingInkStroke>, Float, Float> {
    val rawW = bounds.width().coerceAtLeast(1f)
    val rawH = bounds.height().coerceAtLeast(1f)
    val maxDim = max(rawW, rawH)
    val coordScale =
      when {
        maxDim < 80f -> 140f / maxDim
        maxDim > 360f -> 240f / maxDim
        else -> 1f
      }
    val pad = 24f
    val chronoOrder = cluster.sortedBy { it.timestampsMs.firstOrNull() ?: it.strokeId }
    var runningT = 0L
    val inkStrokes =
      chronoOrder.map { rec ->
        val rawFirst = rec.timestampsMs.firstOrNull() ?: 0L
        val rawLast = rec.timestampsMs.lastOrNull() ?: (rawFirst + 40L)
        val strokeDur = (rawLast - rawFirst).coerceIn(16L, 4_000L)
        val count = rec.points.size
        val startT = runningT
        val mappedPts =
          rec.points.mapIndexed { idx, pt ->
            val relT =
              if (count <= 1) startT + strokeDur
              else startT + (strokeDur * idx) / (count - 1)
            HandwritingStrokePoint(
              x = (pt.x - bounds.minX) * coordScale + pad,
              y = (pt.y - bounds.minY) * coordScale + pad,
              tMs = relT,
            )
          }
        runningT = startT + strokeDur + 40L
        HandwritingInkStroke(mappedPts)
      }
    val areaW = (rawW * coordScale + pad * 2f).coerceAtLeast(48f)
    val areaH = (rawH * coordScale + pad * 2f).coerceAtLeast(48f)
    return Triple(inkStrokes, areaW, areaH)
  }

  private suspend fun rankClusterCandidates(
    cluster: List<BrushMathStrokeRecord>,
    bounds: StrokePointBounds,
    engine: HandwritingRecognizerEngine,
    refHeight: Float,
    lineMetrics: LineMetrics?,
  ): List<String> {
    val rawCandidates = recognizeCandidatesWithMlKit(cluster, bounds, engine)
    val isSingleClosedLoop = cluster.size == 1 && isClosedOvalLoop(cluster.first(), refHeight)
    val hasDescender =
      lineMetrics != null &&
        bounds.maxY > lineMetrics.baselineBottomY + lineMetrics.refHeight * 0.20f &&
        bounds.minY < lineMetrics.baselineBottomY - lineMetrics.refHeight * 0.15f
    val normalized =
      rawCandidates
        .map { normalizeRecognizedMathCluster(it) }
        .map { cand ->
          if (isSingleClosedLoop && (cand == "O" || cand == "o" || cand == "D" || cand == "Q")) "0"
          else cand
        }
        .filter { it.isNotEmpty() }
        .distinct()
        .toMutableList()
    if (isSingleClosedLoop && normalized.firstOrNull() != "0") {
      normalized.remove("0")
      normalized.add(0, "0")
    }
    if (hasDescender) {
      val descIdx = normalized.indexOfFirst { it.length == 1 && it[0].lowercaseChar() in charArrayOf('y', 'p', 'q', 'g', 'j') }
      if (descIdx > 0) {
        val promoted = normalized.removeAt(descIdx)
        normalized.add(0, promoted)
      }
    }
    return normalized
  }

  private suspend fun recognizeCandidatesWithMlKit(
    cluster: List<BrushMathStrokeRecord>,
    bounds: StrokePointBounds,
    engine: HandwritingRecognizerEngine,
  ): List<String> {
    val (inkStrokes, areaW, areaH) = buildNormalizedInkStrokes(cluster, bounds)
    return runCatching {
      engine.recognizeMathCandidates(
        strokes = inkStrokes,
        writingAreaWidth = areaW,
        writingAreaHeight = areaH,
      )
    }.getOrDefault(emptyList())
      .map { FreeCanvasMathEngine.normalizeMathInput(it, allowNamedFunctions = true) }
      .filter { it.isNotEmpty() }
      .distinct()
  }

  private fun normalizeRecognizedMathCluster(raw: String): String {
    val trimmed = raw.trim().replace(" ", "")
    return when (trimmed.lowercase()) {
      "×", "✕" -> "*"
      "÷" -> "/"
      "π", "pi" -> "pi"
      else -> FreeCanvasMathEngine.normalizeMathInput(trimmed, allowNamedFunctions = true)
    }
  }

  private fun disambiguateMathOcrDigits(raw: String): String {
    if (raw.isEmpty()) return raw
    return buildString(raw.length) {
      for (ch in raw) {
        when (ch) {
          'l', 'I', '|' -> append('1')
          'O' -> append('0')
          'S' -> append('5')
          'Z' -> append('2')
          else -> append(ch)
        }
      }
    }
  }

  private fun mergeBounds(boundsList: List<StrokePointBounds>): StrokePointBounds? {
    if (boundsList.isEmpty()) return null
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (b in boundsList) {
      if (b.minX < minX) minX = b.minX
      if (b.maxX > maxX) maxX = b.maxX
      if (b.minY < minY) minY = b.minY
      if (b.maxY > maxY) maxY = b.maxY
    }
    return StrokePointBounds(minX, maxX, minY, maxY)
  }
}
