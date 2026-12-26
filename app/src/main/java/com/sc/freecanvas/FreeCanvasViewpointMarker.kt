package com.sc.freecanvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal const val VIEWPOINT_MARKER_STOP_DEBOUNCE_MS = 90L
internal const val VIEWPOINT_MARKER_FADE_IN_MS = 300
internal const val VIEWPOINT_MARKER_FADE_OUT_MS = 300
private val VIEWPOINT_MARKER_GRAY = Color(0xFF8E9299)

internal fun computeViewpointMarkerWorldRect(
  panOffset: Offset,
  renderScale: Float,
  viewportSize: IntSize,
): Rect? {
  if (viewportSize.width <= 0 || viewportSize.height <= 0) return null
  if (!renderScale.isFinite() || renderScale <= 0f) return null
  if (!panOffset.x.isFinite() || !panOffset.y.isFinite()) return null
  val left = (-panOffset.x) / renderScale
  val top = (-panOffset.y) / renderScale
  val right = (viewportSize.width.toFloat() - panOffset.x) / renderScale
  val bottom = (viewportSize.height.toFloat() - panOffset.y) / renderScale
  if (!left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite()) return null
  return Rect(left = left, top = top, right = right, bottom = bottom)
}

internal fun projectWorldRectToScreen(
  worldRect: Rect,
  panOffset: Offset,
  renderScale: Float,
): Rect =
  Rect(
    left = worldRect.left * renderScale + panOffset.x,
    top = worldRect.top * renderScale + panOffset.y,
    right = worldRect.right * renderScale + panOffset.x,
    bottom = worldRect.bottom * renderScale + panOffset.y,
  )

/**
 * Non-blocking overlay for Infinite Canvases that captures the initial viewport rectangle in world
 * coordinates when viewpoint movement begins, then renders a fading soft gray blurry border around
 * where that previous viewport went as the user pans, zooms, centers, or jumps to a bookmark.
 *
 * Fade-in starts immediately when movement begins and completes in [VIEWPOINT_MARKER_FADE_IN_MS]
 * (300ms) uninterrupted across continuous pan/zoom frames; fade-out starts as soon as movement
 * stops and completes in [VIEWPOINT_MARKER_FADE_OUT_MS] (300ms).
 */
@Composable
internal fun FreeCanvasViewpointMarkerOverlay(
  enabled: Boolean,
  isInfiniteCanvas: Boolean,
  panOffset: Offset,
  renderScale: Float,
  viewportSize: IntSize,
  panZoomRevision: Long,
  viewportCentered: Boolean,
  modifier: Modifier = Modifier,
) {
  var hasInitialized by remember { mutableStateOf(false) }
  var lastPanOffset by remember { mutableStateOf(panOffset) }
  var lastRenderScale by remember { mutableFloatStateOf(renderScale) }
  var lastViewportSize by remember { mutableStateOf(viewportSize) }
  var anchorWorldRect by remember { mutableStateOf<Rect?>(null) }
  var isMoving by remember { mutableStateOf(false) }
  var movementTick by remember { mutableLongStateOf(0L) }
  val markerAlpha = remember { Animatable(0f) }

  LaunchedEffect(
    enabled,
    isInfiniteCanvas,
    viewportCentered,
    panOffset,
    renderScale,
    viewportSize,
    panZoomRevision,
  ) {
    if (!enabled || !isInfiniteCanvas) {
      hasInitialized = false
      anchorWorldRect = null
      isMoving = false
      lastPanOffset = panOffset
      lastRenderScale = renderScale
      lastViewportSize = viewportSize
      if (markerAlpha.value > 0f) {
        markerAlpha.snapTo(0f)
      }
      return@LaunchedEffect
    }
    if (
      !viewportCentered ||
        viewportSize.width <= 0 ||
        viewportSize.height <= 0 ||
        !renderScale.isFinite() ||
        renderScale <= 0f
    ) {
      return@LaunchedEffect
    }
    if (!hasInitialized) {
      hasInitialized = true
      lastPanOffset = panOffset
      lastRenderScale = renderScale
      lastViewportSize = viewportSize
      return@LaunchedEffect
    }

    val panDelta = (panOffset - lastPanOffset).getDistance()
    val scaleDelta = abs(renderScale - lastRenderScale)
    val moved = panDelta > 0.5f || scaleDelta > 0.0005f
    if (!moved) {
      lastViewportSize = viewportSize
      return@LaunchedEffect
    }

    if (anchorWorldRect == null) {
      anchorWorldRect =
        computeViewpointMarkerWorldRect(
          panOffset = lastPanOffset,
          renderScale = lastRenderScale,
          viewportSize = lastViewportSize,
        ) ?: computeViewpointMarkerWorldRect(
          panOffset = panOffset,
          renderScale = renderScale,
          viewportSize = viewportSize,
        )
    }

    lastPanOffset = panOffset
    lastRenderScale = renderScale
    lastViewportSize = viewportSize
    isMoving = true
    movementTick += 1L
  }

  // Detects movement end without touching markerAlpha, so continuous pan/zoom frames never cancel
  // or restart the active 300ms fade-in animation.
  LaunchedEffect(movementTick, isMoving, enabled, isInfiniteCanvas) {
    if (!enabled || !isInfiniteCanvas || !isMoving) return@LaunchedEffect
    delay(VIEWPOINT_MARKER_STOP_DEBOUNCE_MS)
    isMoving = false
  }

  // Single alpha driver: starts immediately at movement start/stop and completes in 300ms.
  LaunchedEffect(isMoving, enabled, isInfiniteCanvas) {
    if (!enabled || !isInfiniteCanvas) {
      markerAlpha.snapTo(0f)
      anchorWorldRect = null
      return@LaunchedEffect
    }
    if (isMoving) {
      val remainingMs =
        (VIEWPOINT_MARKER_FADE_IN_MS * (1f - markerAlpha.value)).roundToInt()
          .coerceIn(1, VIEWPOINT_MARKER_FADE_IN_MS)
      markerAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
      )
    } else if (anchorWorldRect != null) {
      val remainingMs =
        (VIEWPOINT_MARKER_FADE_OUT_MS * markerAlpha.value).roundToInt()
          .coerceIn(1, VIEWPOINT_MARKER_FADE_OUT_MS)
      markerAlpha.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
      )
      anchorWorldRect = null
    }
  }

  val activeAnchor = anchorWorldRect
  val alpha = markerAlpha.value
  if (enabled && isInfiniteCanvas && activeAnchor != null && alpha > 0.004f) {
    Canvas(modifier = modifier.fillMaxSize().testTag("free_canvas_viewpoint_marker")) {
      val projected = projectWorldRectToScreen(activeAnchor, panOffset, renderScale)
      val minSidePx = 10.dp.toPx()
      val center = projected.center
      val drawnWidth = projected.width.coerceAtLeast(minSidePx)
      val drawnHeight = projected.height.coerceAtLeast(minSidePx)
      val topLeft = Offset(center.x - drawnWidth * 0.5f, center.y - drawnHeight * 0.5f)
      val rectSize = Size(drawnWidth, drawnHeight)
      val cornerPx = minOf(12.dp.toPx(), minOf(drawnWidth, drawnHeight) * 0.25f)
      val cornerRadius = CornerRadius(cornerPx, cornerPx)

      drawRoundRect(
        color = VIEWPOINT_MARKER_GRAY.copy(alpha = 0.055f * alpha),
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = cornerRadius,
      )

      val blurLayers =
        listOf(
          18.dp.toPx() to 0.09f,
          11.dp.toPx() to 0.15f,
          6.dp.toPx() to 0.22f,
          3.dp.toPx() to 0.30f,
          1.5.dp.toPx() to 0.56f,
        )
      blurLayers.forEach { (strokeWidthPx, layerAlpha) ->
        drawRoundRect(
          color = VIEWPOINT_MARKER_GRAY.copy(alpha = layerAlpha * alpha),
          topLeft = topLeft,
          size = rectSize,
          cornerRadius = cornerRadius,
          style =
            Stroke(
              width = strokeWidthPx,
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
            ),
        )
      }
    }
  }
}
