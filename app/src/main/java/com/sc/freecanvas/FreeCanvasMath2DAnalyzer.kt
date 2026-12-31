package com.sc.freecanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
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
  fun recordStroke(stroke: DrawingStroke, startTimeMs: Long, endTimeMs: Long) {
    val bounds = stroke.pointBounds() ?: return
    if (stroke.points.isEmpty()) return
    val duration = (endTimeMs - startTimeMs).coerceAtLeast(16L)
    val count = stroke.points.size
    val timestamps =
      List(count) { idx ->
        if (count == 1) endTimeMs
        else startTimeMs + (duration * idx) / (count - 1)
      }
    records.addLast(
      BrushMathStrokeRecord(
        strokeId = stroke.id,
        points = stroke.points,
        timestampsMs = timestamps,
        bounds = bounds,
        color = stroke.color,
        strokeWidthPx = stroke.strokeWidthPx,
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
  fun snapshot(): List<BrushMathStrokeRecord> = records.toList()

  @Synchronized
  fun clear() {
    records.clear()
  }
}

/**
 * Hybrid geometric + ML Kit Digital Ink (`en-US`) 2D math expression analyzer for brush strokes.
 * Supports fractions, radicals (`√`), superscript exponents, arithmetic, constants (`π`, `e`),
 * standard functions (`sin`, `cos`, `tan`, `sqrt`, `log`, `ln`), and single-variable `x` equations.
 */
internal object FreeCanvasMath2DAnalyzer {
  private fun StrokePointBounds.width(): Float = (maxX - minX).coerceAtLeast(0f)
  private fun StrokePointBounds.height(): Float = (maxY - minY).coerceAtLeast(0f)
  private fun StrokePointBounds.centerX(): Float = (minX + maxX) * 0.5f
  private fun StrokePointBounds.centerY(): Float = (minY + maxY) * 0.5f

  private fun isHorizontalBar(record: BrushMathStrokeRecord): Boolean {
    val w = record.bounds.width()
    val h = record.bounds.height()
    if (w < 10f) return false
    return h <= max(20f, w * 0.42f)
  }

  private fun isDot(record: BrushMathStrokeRecord): Boolean {
    val w = record.bounds.width()
    val h = record.bounds.height()
    return w <= 16f && h <= 16f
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

  private fun isVerticalParen(record: BrushMathStrokeRecord): Char? {
    val pts = record.points
    if (pts.size < 4) return null
    val w = record.bounds.width()
    val h = record.bounds.height()
    if (h < 24f || w > h * 0.72f || w < h * 0.06f) return null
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
   * stroke to form a drawn `=` sign.
   */
  fun detectTrailingEqualsSign(records: List<BrushMathStrokeRecord>): MathEqualsTrigger? {
    if (records.size < 3) return null
    val latest = records.last()
    if (!isHorizontalBar(latest)) return null
    val latestW = latest.bounds.width()
    // Reject huge horizontal fraction bars as equals signs.
    if (latestW > 260f) return null

    // Look back at the previous few strokes for the matching parallel bar.
    val lookbackStart = (records.size - 5).coerceAtLeast(0)
    for (i in records.size - 2 downTo lookbackStart) {
      val prev = records[i]
      if (!isHorizontalBar(prev)) continue
      val prevW = prev.bounds.width()
      if (prevW > 260f) continue
      val ratio = min(latestW, prevW) / max(latestW, prevW).coerceAtLeast(1f)
      if (ratio < 0.36f) continue
      val overlapX = min(latest.bounds.maxX, prev.bounds.maxX) - max(latest.bounds.minX, prev.bounds.minX)
      if (overlapX < min(latestW, prevW) * 0.30f) continue
      val dy = abs(latest.bounds.centerY() - prev.bounds.centerY())
      val minGap = max(4f, min(latestW, prevW) * 0.09f)
      val maxGap = max(92f, max(latestW, prevW) * 1.55f)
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

  private fun isRadicalStroke(record: BrushMathStrokeRecord): Boolean {
    val pts = record.points
    if (pts.size < 4) return false
    val b = record.bounds
    val w = b.width()
    val h = b.height()
    if (w < 26f || h < 18f) return false
    // Find lowest point (the bottom vertex of the √ check mark) and top-right end point.
    var maxYIdx = 0
    for (i in pts.indices) {
      if (pts[i].y > pts[maxYIdx].y) maxYIdx = i
    }
    val bottomPt = pts[maxYIdx]
    val endPt = pts.last()
    val bottomInLeftHalf = bottomPt.x <= b.minX + w * 0.56f && bottomPt.y >= b.maxY - h * 0.24f
    val endAtTopRight = endPt.x >= b.maxX - w * 0.18f && endPt.y <= b.minY + h * 0.42f
    // Ensure roof portion exists between peak and end.
    val hasRoof = (endPt.x - b.minX) > w * 0.60f && maxYIdx < pts.size - 1
    return bottomInLeftHalf && endAtTopRight && hasRoof
  }

  suspend fun analyze2DExpression(
    allRecords: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
  ): Math2DAnalysisResult? {
    val trigger = detectTrailingEqualsSign(allRecords) ?: return null
    val eqIds = setOf(trigger.stroke1.strokeId, trigger.stroke2.strokeId)
    val candidates =
      allRecords
        .filter { it.strokeId !in eqIds }
        .filter { rec ->
          // Keep strokes reasonably near the equals sign's line of sight (avoid distant canvas doodles).
          val verticalReach = max(trigger.height * 5.2f, 320f)
          val horizontalReach = max(trigger.height * 18f, 1400f)
          abs(rec.bounds.centerY() - trigger.centerY) <= verticalReach &&
            abs(rec.bounds.centerX() - trigger.bounds.centerX()) <= horizontalReach
        }
    if (candidates.isEmpty()) return null

    // Keep only the contiguous horizontal expression block closest to the `=` sign.
    val lhsRaw = candidates.filter { it.bounds.centerX() < trigger.bounds.minX + trigger.bounds.width() * 0.15f }
    val rhsRaw = candidates.filter { it.bounds.centerX() > trigger.bounds.maxX - trigger.bounds.width() * 0.15f }
    val lhsStrokes = filterContiguousLine(lhsRaw, trigger.bounds.minX, trigger.centerY, trigger.height, isLeft = true)
    val rhsStrokes = filterContiguousLine(rhsRaw, trigger.bounds.maxX, trigger.centerY, trigger.height, isLeft = false)
    if (lhsStrokes.isEmpty()) return null

    var evaluated: MathEvaluationResult? = null
    val lhsExpr = parseRegionToExpression(lhsStrokes, engine)
    val rhsExpr =
      if (rhsStrokes.isNotEmpty()) {
        parseRegionToExpression(rhsStrokes, engine)
      } else {
        ""
      }
    if (lhsExpr != null && rhsExpr != null) {
      val combined = if (rhsExpr.isNotBlank()) "$lhsExpr=$rhsExpr" else "$lhsExpr="
      evaluated = FreeCanvasMathEngine.evaluateExpression(combined, allowNamedFunctions = true)
    }

    // Fallback: ask ML Kit directly for the whole LHS (and RHS) stroke groups as natural expressions.
    if (evaluated == null) {
      val lhsBounds = mergeBounds(lhsStrokes.map { it.bounds })
      val lhsWhole = lhsBounds?.let { recognizeClusterWithMlKit(lhsStrokes, it, engine) }
      val rhsWhole =
        if (rhsStrokes.isNotEmpty()) {
          val rhsBounds = mergeBounds(rhsStrokes.map { it.bounds })
          rhsBounds?.let { recognizeClusterWithMlKit(rhsStrokes, it, engine) }
        } else {
          ""
        }
      if (!lhsWhole.isNullOrBlank() && rhsWhole != null) {
        val combinedWhole = if (rhsWhole.isNotBlank()) "$lhsWhole=$rhsWhole" else "$lhsWhole="
        evaluated = FreeCanvasMathEngine.evaluateExpression(combinedWhole, allowNamedFunctions = true)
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
      ).coerceIn(32f, 160f)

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
    isLeft: Boolean,
  ): List<BrushMathStrokeRecord> {
    if (strokes.isEmpty()) return emptyList()
    val maxGap = max(eqHeight * 4.5f, 280f)
    val ordered =
      if (isLeft) strokes.sortedByDescending { it.bounds.maxX }
      else strokes.sortedBy { it.bounds.minX }
    val kept = mutableListOf<BrushMathStrokeRecord>()
    var frontierX = edgeX
    for (s in ordered) {
      val dist =
        if (isLeft) (frontierX - s.bounds.maxX)
        else (s.bounds.minX - frontierX)
      val yOk = abs(s.bounds.centerY() - lineCenterY) <= max(eqHeight * 4.8f, 320f)
      if (yOk && dist <= maxGap) {
        kept.add(s)
        frontierX = if (isLeft) min(frontierX, s.bounds.minX) else max(frontierX, s.bounds.maxX)
      } else if (kept.isNotEmpty() && dist > maxGap * 1.5f) {
        break
      }
    }
    return kept.sortedBy { it.bounds.minX }
  }

  private suspend fun parseRegionToExpression(
    strokes: List<BrushMathStrokeRecord>,
    engine: HandwritingRecognizerEngine,
  ): String? {
    if (strokes.isEmpty()) return null
    val consumed = mutableSetOf<Long>()

    data class SpatialToken(
      val bounds: StrokePointBounds,
      val text: String,
    )

    val tokens = mutableListOf<SpatialToken>()

    // Pass 1: Radicals (`√`) covering radicand strokes inside their horizontal roof span.
    for (rec in strokes.sortedByDescending { it.bounds.width() }) {
      if (rec.strokeId in consumed) continue
      if (!isRadicalStroke(rec)) continue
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
        val inner = parseRegionToExpression(radicand, engine) ?: return null
        tokens.add(SpatialToken(rec.bounds, "sqrt($inner)"))
      }
    }

    // Pass 2: Horizontal fraction bars with numerator above AND denominator below.
    val fractionBars =
      strokes
        .filter { it.strokeId !in consumed && isHorizontalBar(it) }
        .sortedByDescending { it.bounds.width() }
    for (bar in fractionBars) {
      if (bar.strokeId in consumed) continue
      val barW = bar.bounds.width()
      val barY = bar.bounds.centerY()
      val above =
        strokes.filter { other ->
          other.strokeId !in consumed &&
            other.strokeId != bar.strokeId &&
            other.bounds.centerX() in (bar.bounds.minX - barW * 0.22f)..(bar.bounds.maxX + barW * 0.22f) &&
            other.bounds.maxY <= barY + max(12f, bar.bounds.height()) &&
            (barY - other.bounds.centerY()) <= max(barW * 1.6f, 260f)
        }
      val below =
        strokes.filter { other ->
          other.strokeId !in consumed &&
            other.strokeId != bar.strokeId &&
            other.bounds.centerX() in (bar.bounds.minX - barW * 0.22f)..(bar.bounds.maxX + barW * 0.22f) &&
            other.bounds.minY >= barY - max(12f, bar.bounds.height()) &&
            (other.bounds.centerY() - barY) <= max(barW * 1.6f, 260f)
        }
      if (above.isNotEmpty() && below.isNotEmpty()) {
        consumed.add(bar.strokeId)
        above.forEach { consumed.add(it.strokeId) }
        below.forEach { consumed.add(it.strokeId) }
        val num = parseRegionToExpression(above, engine) ?: return null
        val den = parseRegionToExpression(below, engine) ?: return null
        val union =
          mergeBounds((above + below + bar).map { it.bounds }) ?: bar.bounds
        tokens.add(SpatialToken(union, "(($num)/($den))"))
      }
    }

    // Pass 3: Group remaining strokes into symbol/word clusters left-to-right.
    val remaining = strokes.filter { it.strokeId !in consumed }.sortedBy { it.bounds.minX }
    val clusters = groupIntoSymbolClusters(remaining)
    for (cluster in clusters) {
      val bounds = mergeBounds(cluster.map { it.bounds }) ?: continue
      val recognized =
        if (cluster.size == 1) {
          val single = cluster.first()
          when {
            isDot(single) -> "."
            isHorizontalBar(single) -> "-"
            isVerticalParen(single) != null -> isVerticalParen(single).toString()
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
    for (tok in sortedTokens) {
      val pb = prevBounds
      val isSuperscript =
        pb != null &&
          tok.text.all { it.isDigit() || it == '-' || it == 'x' || it == '.' } &&
          tok.bounds.height() < pb.height() * 0.80f &&
          tok.bounds.centerY() < pb.minY + pb.height() * 0.40f &&
          (tok.bounds.minX - pb.maxX) <= pb.height() * 1.25f
      if (isSuperscript) {
        assembled.append("^(").append(tok.text).append(")")
      } else {
        assembled.append(tok.text)
        prevBounds = tok.bounds
      }
    }
    return assembled.toString().ifBlank { null }
  }

  private fun groupIntoSymbolClusters(
    strokes: List<BrushMathStrokeRecord>,
  ): List<List<BrushMathStrokeRecord>> {
    if (strokes.isEmpty()) return emptyList()
    val clusters = mutableListOf<MutableList<BrushMathStrokeRecord>>()
    for (s in strokes) {
      // First check if this stroke physically intersects an existing cluster (e.g., `+`, `×`, `÷`, `4`, `5`, `7`).
      val intersecting =
        clusters.lastOrNull { cluster ->
          cluster.any { existing -> boundsIntersectOrNear(existing.bounds, s.bounds, pad = 6f) }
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
      val overlapX =
        min(s.bounds.maxX, clusterBounds.maxX) - max(s.bounds.minX, clusterBounds.minX)
      val maxH = max(s.bounds.height(), clusterBounds.height()).coerceAtLeast(16f)
      val gapX = s.bounds.minX - clusterBounds.maxX
      val sameRow = abs(s.bounds.centerY() - clusterBounds.centerY()) <= maxH * 0.90f
      val mergesMultiStrokeSymbol = overlapX > -maxH * 0.14f && sameRow
      val isCloseSubscriptOrExponent =
        s.bounds.height() < clusterBounds.height() * 0.68f &&
          s.bounds.centerY() < clusterBounds.minY + clusterBounds.height() * 0.36f
      if (mergesMultiStrokeSymbol && !isCloseSubscriptOrExponent) {
        lastCluster.add(s)
      } else if (gapX <= maxH * 0.42f && sameRow && !isCloseSubscriptOrExponent && !isHorizontalBar(s)) {
        lastCluster.add(s)
      } else {
        clusters.add(mutableListOf(s))
      }
    }
    return clusters
  }

  private suspend fun recognizeClusterWithMlKit(
    cluster: List<BrushMathStrokeRecord>,
    bounds: StrokePointBounds,
    engine: HandwritingRecognizerEngine,
  ): String? {
    val inkStrokes =
      cluster.map { rec ->
        HandwritingInkStroke(
          rec.points.mapIndexed { idx, pt ->
            HandwritingStrokePoint(
              x = pt.x - bounds.minX + 16f,
              y = pt.y - bounds.minY + 16f,
              tMs = rec.timestampsMs.getOrElse(idx) { idx * 16L },
            )
          }
        )
      }
    val raw =
      runCatching {
        engine.recognize(
          strokes = inkStrokes,
          writingAreaWidth = (bounds.width() + 32f).coerceAtLeast(32f),
          writingAreaHeight = (bounds.height() + 32f).coerceAtLeast(32f),
          preContext = "",
        )
      }.getOrNull() ?: return null
    return normalizeRecognizedMathCluster(raw)
  }

  private fun normalizeRecognizedMathCluster(raw: String): String {
    val trimmed = raw.trim().replace(" ", "")
    return when (trimmed.lowercase()) {
      "l", "|", "i" -> "1"
      "o" -> "0"
      "s" -> "5"
      "z" -> "2"
      "×", "✕" -> "*"
      "÷" -> "/"
      "π", "pi", "n" -> if (trimmed == "π" || trimmed.equals("pi", ignoreCase = true)) "pi" else trimmed
      else -> FreeCanvasMathEngine.normalizeMathInput(trimmed, allowNamedFunctions = true)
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
