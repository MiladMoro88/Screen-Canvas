package com.sc.drawing

import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlin.math.min

internal object StrokeEraseHelper {
  fun eraseTouchedStrokes(
    strokes: List<DrawingStroke>,
    segA: Offset,
    segB: Offset,
    eraserRadius: Float,
  ): List<DrawingStroke> {
    if (strokes.isEmpty()) return strokes
    var removedAny = false
    for (stroke in strokes) {
      if (strokeIntersectsEraserCapsule(stroke, segA, segB, eraserRadius)) {
        removedAny = true
        break
      }
    }
    if (!removedAny) return strokes
    return strokes.filterNot { strokeIntersectsEraserCapsule(it, segA, segB, eraserRadius) }
  }

  fun eraseTouchedStrokesBatch(
    strokes: List<DrawingStroke>,
    initialAnchor: Offset,
    points: List<Offset>,
    eraserRadius: Float,
  ): List<DrawingStroke> {
    if (strokes.isEmpty() || points.isEmpty()) return strokes
    if (points.size == 1) {
      return eraseTouchedStrokes(strokes, initialAnchor, points[0], eraserRadius)
    }

    var batchMinX = initialAnchor.x
    var batchMaxX = initialAnchor.x
    var batchMinY = initialAnchor.y
    var batchMaxY = initialAnchor.y
    for (pt in points) {
      if (pt.x < batchMinX) batchMinX = pt.x
      if (pt.x > batchMaxX) batchMaxX = pt.x
      if (pt.y < batchMinY) batchMinY = pt.y
      if (pt.y > batchMaxY) batchMaxY = pt.y
    }

    var kept: ArrayList<DrawingStroke>? = null
    for (idx in strokes.indices) {
      val stroke = strokes[idx]
      val hit =
        strokeIntersectsAnySegmentInBatch(
          stroke = stroke,
          batchMinX = batchMinX,
          batchMaxX = batchMaxX,
          batchMinY = batchMinY,
          batchMaxY = batchMaxY,
          initialAnchor = initialAnchor,
          points = points,
          eraserRadius = eraserRadius,
        )
      if (hit) {
        if (kept == null) {
          kept = ArrayList<DrawingStroke>(strokes.size - 1)
          for (prevIdx in 0 until idx) {
            kept.add(strokes[prevIdx])
          }
        }
      } else {
        kept?.add(stroke)
      }
    }
    return kept ?: strokes
  }

  private fun strokeIntersectsAnySegmentInBatch(
    stroke: DrawingStroke,
    batchMinX: Float,
    batchMaxX: Float,
    batchMinY: Float,
    batchMaxY: Float,
    initialAnchor: Offset,
    points: List<Offset>,
    eraserRadius: Float,
  ): Boolean {
    if (stroke.isEraser || stroke.points.isEmpty()) return false
    val hitRadius = eraserRadius + (stroke.strokeWidthPx * 0.5f).coerceAtLeast(0.5f)
    var sMinX = Float.POSITIVE_INFINITY
    var sMaxX = Float.NEGATIVE_INFINITY
    var sMinY = Float.POSITIVE_INFINITY
    var sMaxY = Float.NEGATIVE_INFINITY
    for (pt in stroke.points) {
      if (pt.x < sMinX) sMinX = pt.x
      if (pt.x > sMaxX) sMaxX = pt.x
      if (pt.y < sMinY) sMinY = pt.y
      if (pt.y > sMaxY) sMaxY = pt.y
    }
    if (
      sMaxX < batchMinX - hitRadius ||
        sMinX > batchMaxX + hitRadius ||
        sMaxY < batchMinY - hitRadius ||
        sMinY > batchMaxY + hitRadius
    ) {
      return false
    }

    val hitRadiusSq = hitRadius * hitRadius
    var segA = initialAnchor
    for (pt in points) {
      val segB = pt
      val capMinX = min(segA.x, segB.x) - hitRadius
      val capMaxX = max(segA.x, segB.x) + hitRadius
      val capMinY = min(segA.y, segB.y) - hitRadius
      val capMaxY = max(segA.y, segB.y) + hitRadius
      if (
        sMaxX >= capMinX &&
          sMinX <= capMaxX &&
          sMaxY >= capMinY &&
          sMinY <= capMaxY
      ) {
        if (strokeGeometryIntersectsSegment(stroke, segA, segB, hitRadiusSq)) {
          return true
        }
      }
      segA = segB
    }
    return false
  }

  fun strokeIntersectsEraserCapsule(
    stroke: DrawingStroke,
    segA: Offset,
    segB: Offset,
    eraserRadius: Float,
  ): Boolean {
    if (stroke.isEraser || stroke.points.isEmpty()) return false
    val hitRadius = eraserRadius + (stroke.strokeWidthPx * 0.5f).coerceAtLeast(0.5f)
    val hitRadiusSq = hitRadius * hitRadius

    val capMinX = min(segA.x, segB.x) - hitRadius
    val capMaxX = max(segA.x, segB.x) + hitRadius
    val capMinY = min(segA.y, segB.y) - hitRadius
    val capMaxY = max(segA.y, segB.y) + hitRadius

    var sMinX = Float.POSITIVE_INFINITY
    var sMaxX = Float.NEGATIVE_INFINITY
    var sMinY = Float.POSITIVE_INFINITY
    var sMaxY = Float.NEGATIVE_INFINITY
    for (pt in stroke.points) {
      if (pt.x < sMinX) sMinX = pt.x
      if (pt.x > sMaxX) sMaxX = pt.x
      if (pt.y < sMinY) sMinY = pt.y
      if (pt.y > sMaxY) sMaxY = pt.y
    }
    if (sMaxX < capMinX || sMinX > capMaxX || sMaxY < capMinY || sMinY > capMaxY) {
      return false
    }

    return strokeGeometryIntersectsSegment(stroke, segA, segB, hitRadiusSq)
  }

  private fun strokeGeometryIntersectsSegment(
    stroke: DrawingStroke,
    segA: Offset,
    segB: Offset,
    hitRadiusSq: Float,
  ): Boolean {
    if (stroke.points.size == 1) {
      return pointToSegmentDistSq(stroke.points[0], segA, segB) <= hitRadiusSq
    }
    for (i in 0 until stroke.points.lastIndex) {
      if (segmentToSegmentDistSq(segA, segB, stroke.points[i], stroke.points[i + 1]) <= hitRadiusSq) {
        return true
      }
    }
    if (stroke.isFilled && stroke.points.size >= 3) {
      val mid = Offset((segA.x + segB.x) * 0.5f, (segA.y + segB.y) * 0.5f)
      if (
        isPointInPolygon(segA, stroke.points) ||
          isPointInPolygon(segB, stroke.points) ||
          isPointInPolygon(mid, stroke.points)
      ) {
        return true
      }
    }
    return false
  }

  private fun isPointInPolygon(pt: Offset, polygon: List<Offset>): Boolean {
    if (polygon.size < 3) return false
    var inside = false
    var j = polygon.lastIndex
    for (i in polygon.indices) {
      val pi = polygon[i]
      val pj = polygon[j]
      val intersects =
        ((pi.y > pt.y) != (pj.y > pt.y)) &&
          (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / ((pj.y - pi.y).takeIf { kotlin.math.abs(it) > 1e-6f } ?: 1e-6f) + pi.x)
      if (intersects) inside = !inside
      j = i
    }
    return inside
  }

  private fun segmentToSegmentDistSq(
    p1: Offset,
    p2: Offset,
    q1: Offset,
    q2: Offset,
  ): Float {
    if (segmentsCrossStrictly(p1, p2, q1, q2)) return 0f
    return minOf(
      pointToSegmentDistSq(p1, q1, q2),
      pointToSegmentDistSq(p2, q1, q2),
      pointToSegmentDistSq(q1, p1, p2),
      pointToSegmentDistSq(q2, p1, p2),
    )
  }

  private fun segmentsCrossStrictly(
    p1: Offset,
    p2: Offset,
    q1: Offset,
    q2: Offset,
  ): Boolean {
    val d1 = orient2d(q1, q2, p1)
    val d2 = orient2d(q1, q2, p2)
    val d3 = orient2d(p1, p2, q1)
    val d4 = orient2d(p1, p2, q2)
    return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
      ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
  }

  private fun orient2d(a: Offset, b: Offset, c: Offset): Float =
    (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

  private fun pointToSegmentDistSq(p: Offset, a: Offset, b: Offset): Float {
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    if (lenSq <= 1e-6f) {
      val dx = p.x - a.x
      val dy = p.y - a.y
      return dx * dx + dy * dy
    }
    val t = (((p.x - a.x) * abX + (p.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * abX
    val projY = a.y + t * abY
    val dx = p.x - projX
    val dy = p.y - projY
    return dx * dx + dy * dy
  }
}
