package com.sc.freecanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.StrokeEraseHelper
import com.sc.drawing.StrokePointBounds
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val MAX_MATH_RECENT_STROKES = 25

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

    // Collect brush strokes from liveStrokes along with their list index so area erasers
    // only occlude brush strokes drawn earlier in the layer stack.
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
 * Hybrid geometric + ML Kit Digital Ink (`en-US`) 2D math expression analyzer for brush strokes.
 * Scale-invariant across infinite canvas zoom levels, paged canvases, and PDFs.
 * Supports fractions, radicals (`√`), division (`÷`), superscript exponents, arithmetic,
 * constants (`π`, `e`), standard functions (`sin`, `cos`, `tan`, `sqrt`, `log`, `ln`),
 * and single-variable equations using any single English letter.
 */
internal object FreeCanvasMath2DAnalyzer {
  private fun StrokePointBounds.width(): Float = (maxX - minX).coerceAtLeast(0f)
  private fun StrokePointBounds.height(): Float = (maxY - minY).coerceAtLeast(0f)
  private fun StrokePointBounds.centerX(): Float = (minX + maxX) * 0.5f
  private fun StrokePointBounds.centerY(): Float = (minY + maxY) * 0.5f

  private fun safeScale(records: List<BrushMathStrokeRecord>): Float {
    val s = records.lastOrNull()?.renderScale ?: 1f
    return if (s.isFinite() && s > 0.001f) s else 1f
  }

  private fun isHorizontalBar(record: BrushMathStrokeRecord, scale: Float = record.renderScale): Boolean {
    val s = if (scale.isFinite() && scale > 0.001f) scale else 1f
    val w = record.bounds.width()
    val h = record.bounds.height()
    val minW = max(2f, min(10f / s, record.strokeWidthPx * 1.15f).coerceAtLeast(1.5f))
    if (w < minW) return false
    val maxH = max(max(20f / s, record.strokeWidthPx * 2.2f), w * 0.46f)
    return h <= maxH
  }

  private fun isDot(record: BrushMathStrokeRecord, refHeight: Float): Boolean {
    val w = record.bounds.width()
    val h = record.bounds.height()
    val limit = max(max(16f / record.renderScale, record.strokeWidthPx * 2.2f), refHeight * 0.28f)
    return w <= limit && h <= limit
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

  private fun isVerticalParen(record: BrushMathStrokeRecord, refHeight: Float): Char? {
    val pts = record.points
    if (pts.size < 4) return null
    val w = record.bounds.width()
    val h = record.bounds.height()
    val minH = max(12f / record.renderScale, refHeight * 0.45f)
    if (h < minH || w > h * 0.72f || w < h * 0.06f) return null
    val midPt = pts[pts.size / 2]
    val endAvgX = (pts.first().x + pts.last().x) * 0.5f
    val bulge = midPt.x - endAvgX
    return when {
      bulge < -w * 0.24f -> '('
      bulge > w * 0.24f -> ')'
      else -> null
    }
  }

  /**
   * Returns a [MathEqualsTrigger] if the latest stroke pairs with an adjacent earlier horizontal
   * stroke to form a drawn `=` sign. Scale-invariant across zoom levels and paged/PDF canvases.
   */
  fun detectTrailingEqualsSign(records: List<BrushMathStrokeRecord>): MathEqualsTrigger? {
    if (records.size < 3) return null
    val scale = safeScale(records)
    val latest = records.last()
    if (!isHorizontalBar(latest, scale)) return null
    val latestW = latest.bounds.width()
    if (latestW <= 0f) return null

    // Look back at the previous few strokes for the matching parallel bar.
    val lookbackStart = (records.size - 5).coerceAtLeast(0)
    for (i in records.size - 2 downTo lookbackStart) {
      val prev = records[i]
      if (!isHorizontalBar(prev, scale)) continue
      val prevW = prev.bounds.width()
      if (prevW <= 0f) continue
      val minW = min(latestW, prevW)
      val maxW = max(latestW, prevW)
      val ratio = minW / maxW.coerceAtLeast(1e-3f)
      if (ratio < 0.34f) continue
      val overlapX = min(latest.bounds.maxX, prev.bounds.maxX) - max(latest.bounds.minX, prev.bounds.minX)
      if (overlapX < minW * 0.28f) continue
      val dy = abs(latest.bounds.centerY() - prev.bounds.centerY())
      val avgStrokeW = (latest.strokeWidthPx + prev.strokeWidthPx) * 0.5f
      val minGap = max(min(4f / scale, avgStrokeW * 0.4f), minW * 0.08f)
      val maxGap = max(max(92f / scale, avgStrokeW * 8f), maxW * 1.75f)
      if (dy !in minGap..maxGap) continue

      val merged =
        StrokePointBounds(
          minX = min(latest.bounds.minX, prev.bounds.minX),
          maxX = max(latest.bounds.maxX, prev.bounds.maxX),
          minY = min(latest.bounds.minY, prev.bounds.minY),
          maxY = max(latest.bounds.maxY, prev.bounds.maxY),
        )
      return MathEqualsTrigger(
        stroke1 = prev,
        stroke2 = latest,
        bounds = merged,
        centerY = merged.centerY(),
        height = max(merged.height() * 2.1f, merged.width() * 1.15f),
      )
    }
    return null
  }

  private fun isRadicalStroke(record: BrushMathStrokeRecord, refHeight: Float): Boolean {
    val pts = record.points
    if (pts.size < 4) return false
    val b = record.bounds
    val w = b.width()
    val h = b.height()
    val minW = max(14f / record.renderScale, refHeight * 0.35f)
    val minH = max(12f / record.renderScale, refHeight * 0.30f)
    if (w < minW || h < minH) return false
    // Find lowest point (the bottom vertex of the √ check mark) and top-right end point.
    var maxYIdx = 0
    for (i in pts.indices) {
      if (pts[i].y > pts[maxYIdx].y) maxYIdx = i
    }
    val bottomPt = pts[maxYIdx]
    val endPt = pts.last()
    val bottomInLeftHalf = bottomPt.x <= b.minX + w * 0.56f && bottomPt.y >= b.maxY - h * 0.24f
    val endAtTopRight = endPt.x >= b.maxX - w * 0.18f && endPt.y <= b.minY + h * 0.42f
    val hasRoof = (endPt.x - b.minX) > w * 0.60f && maxYIdx < pts.size - 1
    return bottomInLeftHalf && endAtTopRight && hasRoof
  }

  suspend fun analyze2DExpression(
    allRecords: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
  ): Math2DAnalysisResult? {
    val trigger = detectTrailingEqualsSign(allRecords) ?: return null
    val scale = safeScale(allRecords)
    val eqIds = setOf(trigger.stroke1.strokeId, trigger.stroke2.strokeId)
    val candidates =
      allRecords
        .filter { it.strokeId !in eqIds }
        .filter { rec ->
          val verticalReach = max(trigger.height * 5.6f, 320f / scale)
          val horizontalReach = max(trigger.height * 20f, 1400f / scale)
          abs(rec.bounds.centerY() - trigger.centerY) <= verticalReach &&
            abs(rec.bounds.centerX() - trigger.bounds.centerX()) <= horizontalReach
        }
    if (candidates.isEmpty()) return null

    val lhsRaw = candidates.filter { it.bounds.centerX() < trigger.bounds.minX + trigger.bounds.width() * 0.15f }
    val rhsRaw = candidates.filter { it.bounds.centerX() > trigger.bounds.maxX - trigger.bounds.width() * 0.15f }
    val lhsStrokes = filterContiguousLine(lhsRaw, trigger.bounds.minX, trigger.centerY, trigger.height, scale, isLeft = true)
    val rhsStrokes = filterContiguousLine(rhsRaw, trigger.bounds.maxX, trigger.centerY, trigger.height, scale, isLeft = false)
    if (lhsStrokes.isEmpty()) return null

    val refHeight =
      (lhsStrokes + rhsStrokes)
        .map { it.bounds.height() }
        .filter { it > 0f }
        .sorted()
        .let { hs -> if (hs.isEmpty()) trigger.height else max(trigger.height, hs[hs.size / 2]) }

    var evaluated: MathEvaluationResult? = null
    val lhsExpr = parseRegionToExpression(lhsStrokes, engine, refHeight)
    val rhsExpr =
      if (rhsStrokes.isNotEmpty()) {
        parseRegionToExpression(rhsStrokes, engine, refHeight)
      } else {
        ""
      }
    if (lhsExpr != null && rhsExpr != null) {
      val combined = if (rhsExpr.isNotBlank()) "$lhsExpr=$rhsExpr" else "$lhsExpr="
      evaluated = FreeCanvasMathEngine.evaluateExpression(combined, allowNamedFunctions = true)
    }

    // Fallback: ask ML Kit directly for ranked candidates of whole LHS (and RHS) stroke groups.
    if (evaluated == null) {
      val lhsBounds = mergeBounds(lhsStrokes.map { it.bounds })
      val lhsCandidates = lhsBounds?.let { recognizeCandidatesWithMlKit(lhsStrokes, it, engine) }.orEmpty()
      val rhsCandidates =
        if (rhsStrokes.isNotEmpty()) {
          val rhsBounds = mergeBounds(rhsStrokes.map { it.bounds })
          rhsBounds?.let { recognizeCandidatesWithMlKit(rhsStrokes, it, engine) }.orEmpty()
        } else {
          listOf("")
        }
      outer@ for (lCand in lhsCandidates) {
        val cleanL = lCand.trimEnd('=')
        if (cleanL.isBlank()) continue
        for (rCand in rhsCandidates) {
          val cleanR = rCand.trimStart('=')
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
    val finalEvaluation = evaluated ?: return null

    val anchorRightX =
      if (rhsStrokes.isNotEmpty()) {
        rhsStrokes.maxOf { it.bounds.maxX }
      } else {
        trigger.bounds.maxX
      }
    val allExprStrokes = lhsStrokes + rhsStrokes
    val exprHeight =
      max(
        trigger.height,
        allExprStrokes.map { it.bounds.height() }.sorted().let { hs -> hs[hs.size / 2] * 1.1f },
      ).coerceAtLeast(10f / scale)

    return Math2DAnalysisResult(
      evaluation = finalEvaluation,
      anchorLeftX = anchorRightX,
      anchorCenterY = trigger.centerY,
      expressionHeight = exprHeight,
      color = trigger.stroke2.color,
      strokeWidthPx = trigger.stroke2.strokeWidthPx,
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
      val yOk = abs(s.bounds.centerY() - lineCenterY) <= max(eqHeight * 5.4f, 320f / scale)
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

  private suspend fun parseRegionToExpression(
    strokes: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
    refHeight: Float,
  ): String? {
    if (strokes.isEmpty()) return null
    val scale = safeScale(strokes)
    val localRefHeight = computeLocalRefHeight(strokes, refHeight, scale)
    val consumed = mutableSetOf<Long>()

    data class SpatialToken(
      val bounds: StrokePointBounds,
      val text: String,
    )

    val tokens = mutableListOf<SpatialToken>()

    // Pass 1: Radicals (`√`) covering radicand strokes inside their horizontal roof span.
    for (rec in strokes.sortedByDescending { it.bounds.width() }) {
      if (rec.strokeId in consumed) continue
      if (!isRadicalStroke(rec, localRefHeight)) continue
      val radicand =
        strokes.filter { other ->
          other.strokeId !in consumed &&
            other.strokeId != rec.strokeId &&
            other.bounds.centerX() > rec.bounds.minX + rec.bounds.width() * 0.16f &&
            other.bounds.centerX() < rec.bounds.maxX + rec.bounds.width() * 0.18f &&
            other.bounds.centerY() > rec.bounds.minY - rec.bounds.height() * 0.08f &&
            other.bounds.centerY() < rec.bounds.maxY + rec.bounds.height() * 0.40f
        }
      if (radicand.isNotEmpty()) {
        consumed.add(rec.strokeId)
        radicand.forEach { consumed.add(it.strokeId) }
        val inner = parseRegionToExpression(radicand, engine, localRefHeight) ?: return null
        tokens.add(SpatialToken(rec.bounds, "sqrt($inner)"))
      }
    }

    // Pass 2: Horizontal fraction bars (and `÷` signs) with strokes above AND below.
    val fractionBars =
      strokes
        .filter { it.strokeId !in consumed && isHorizontalBar(it, scale) }
        .sortedByDescending { it.bounds.width() }
    for (bar in fractionBars) {
      if (bar.strokeId in consumed) continue
      val barW = bar.bounds.width()
      val barH = bar.bounds.height()
      val barY = bar.bounds.centerY()
      // Ignore horizontal bars crossed meaningfully on both sides by another stroke (e.g. `+`, `4`, `7`, `f`, `t`),
      // while allowing denominator/numerator exponents that only graze the fraction bar edge.
      val crossTol = max(barH * 0.6f, bar.strokeWidthPx * 0.8f)
      val isCrossed =
        strokes.any { other ->
          if (other.strokeId in consumed || other.strokeId == bar.strokeId) return@any false
          val otherH = other.bounds.height()
          val minSideExtent = max(crossTol, otherH * 0.22f)
          other.bounds.maxX >= bar.bounds.minX - crossTol &&
            other.bounds.minX <= bar.bounds.maxX + crossTol &&
            other.bounds.minY < barY - minSideExtent &&
            other.bounds.maxY > barY + minSideExtent
        }
      if (isCrossed) continue

      val vertTol = max(barH, max(12f / scale, bar.strokeWidthPx * 1.4f))
      val maxReachY = max(barW * 1.9f, 280f / scale)
      val horizMin = bar.bounds.minX - barW * 0.28f
      val horizMax = bar.bounds.maxX + barW * 0.34f
      val above =
        strokes
          .filter { other ->
            other.strokeId !in consumed &&
              other.strokeId != bar.strokeId &&
              other.bounds.centerX() in horizMin..horizMax &&
              other.bounds.centerY() < barY &&
              other.bounds.maxY <= barY + max(vertTol, other.bounds.height() * 0.35f) &&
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
              other.bounds.minY >= barY - max(vertTol, other.bounds.height() * 0.35f) &&
              (other.bounds.centerY() - barY) <= maxReachY
          }
          .toMutableList()
      // Pull in any adjacent upper-right exponent strokes belonging to the numerator/denominator
      // even if they slightly overhang the right end of the fraction bar.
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
          tokens.add(SpatialToken(union, "/"))
        } else {
          val num = parseRegionToExpression(above, engine, localRefHeight) ?: return null
          val den = parseRegionToExpression(below, engine, localRefHeight) ?: return null
          val union = mergeBounds((above + below + bar).map { it.bounds }) ?: bar.bounds
          tokens.add(SpatialToken(union, "(($num)/($den))"))
        }
      }
    }

    // Pass 3: Group remaining strokes into symbol/word clusters left-to-right.
    val remaining = strokes.filter { it.strokeId !in consumed }.sortedBy { it.bounds.minX }
    val clusters = groupIntoSymbolClusters(remaining, localRefHeight)
    for (cluster in clusters) {
      val bounds = mergeBounds(cluster.map { it.bounds }) ?: continue
      val recognized =
        if (cluster.size == 1) {
          val single = cluster.first()
          when {
            isDot(single, localRefHeight) -> "."
            isHorizontalBar(single, scale) -> "-"
            isVerticalParen(single, localRefHeight) != null -> isVerticalParen(single, localRefHeight).toString()
            else -> recognizeClusterWithMlKit(cluster, bounds, engine)
          }
        } else {
          recognizeClusterWithMlKit(cluster, bounds, engine)
        }
      if (!recognized.isNullOrBlank()) {
        tokens.add(SpatialToken(bounds, recognized))
      }
    }

    if (tokens.isEmpty()) return null
    val sortedTokens = tokens.sortedBy { it.bounds.minX }
    // Pass 4: Convert superscript tokens (smaller & positioned upper-right of previous base token).
    val assembled = StringBuilder()
    var prevBounds: StrokePointBounds? = null
    var lastWasSuperscript = false
    for (tok in sortedTokens) {
      val pb = prevBounds
      val isSuperscript =
        pb != null &&
          tok.text.all { it.isDigit() || it == '-' || it == '.' || it.lowercaseChar() in 'a'..'z' } &&
          tok.bounds.height() < pb.height() * 0.86f &&
          tok.bounds.centerY() < pb.minY + pb.height() * 0.46f &&
          tok.bounds.maxY < pb.maxY - pb.height() * 0.14f &&
          tok.bounds.minX >= pb.centerX() - pb.width() * 0.12f &&
          (tok.bounds.minX - pb.maxX) <= pb.height() * 1.45f
      if (isSuperscript) {
        if (lastWasSuperscript && assembled.endsWith(")")) {
          assembled.deleteCharAt(assembled.length - 1)
          assembled.append(tok.text).append(")")
        } else {
          assembled.append("^(").append(tok.text).append(")")
        }
        lastWasSuperscript = true
      } else {
        assembled.append(tok.text)
        prevBounds = tok.bounds
        lastWasSuperscript = false
      }
    }
    return assembled.toString().ifBlank { null }
  }

  private fun groupIntoSymbolClusters(
    strokes: List<BrushMathStrokeRecord>,
    refHeight: Float,
  ): List<List<BrushMathStrokeRecord>> {
    if (strokes.isEmpty()) return emptyList()
    val scale = safeScale(strokes)
    val clusters = mutableListOf<MutableList<BrushMathStrokeRecord>>()
    for (s in strokes) {
      val intersectPad = max(4f / scale, min(refHeight * 0.08f, s.strokeWidthPx * 1.0f))
      val intersecting =
        clusters.lastOrNull { cluster ->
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
      val clusterBounds = mergeBounds(lastCluster.map { it.bounds }) ?: s.bounds
      val isExponent = isUpperRightSuperscriptCandidate(s, clusterBounds, refHeight, scale)
      if (isExponent) {
        clusters.add(mutableListOf(s))
        continue
      }
      val overlapX =
        min(s.bounds.maxX, clusterBounds.maxX) - max(s.bounds.minX, clusterBounds.minX)
      val maxH = max(s.bounds.height(), clusterBounds.height()).coerceAtLeast(refHeight * 0.25f)
      val gapX = s.bounds.minX - clusterBounds.maxX
      val sameRow = abs(s.bounds.centerY() - clusterBounds.centerY()) <= maxH * 0.90f
      val mergesMultiStrokeSymbol = overlapX > -maxH * 0.14f && sameRow
      if (mergesMultiStrokeSymbol) {
        lastCluster.add(s)
      } else if (gapX <= maxH * 0.42f && sameRow && !isHorizontalBar(s, scale)) {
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
    // Preserve normal 44..360 coordinates directly; rescale small exponents & extreme zoomed clusters.
    val coordScale =
      when {
        maxDim < 44f -> 120f / maxDim
        maxDim > 360f -> 240f / maxDim
        else -> 1f
      }
    val pad = 16f
    // Sort strokes chronologically when generating ML Kit timestamps, then emit strictly monotonic 0-based ms.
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
    val areaW = (rawW * coordScale + pad * 2f).coerceAtLeast(32f)
    val areaH = (rawH * coordScale + pad * 2f).coerceAtLeast(32f)
    return Triple(inkStrokes, areaW, areaH)
  }

  private suspend fun recognizeClusterWithMlKit(
    cluster: List<BrushMathStrokeRecord>,
    bounds: StrokePointBounds,
    engine: HandwritingRecognizerEngine,
  ): String? {
    val candidates = recognizeCandidatesWithMlKit(cluster, bounds, engine)
    val first = candidates.firstOrNull() ?: return null
    return normalizeRecognizedMathCluster(first)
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
