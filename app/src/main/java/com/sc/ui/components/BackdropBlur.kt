package com.sc.ui.components

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

const val POPUP_BACKDROP_BLUR_RADIUS_PX = 10f
const val POPUP_BLUR_ACTIVE_ALPHA = 0.70f

internal val BackdropBlurActiveSemanticsKey = SemanticsPropertyKey<Boolean>("BackdropBlurActive")

class BackdropCaptureState(
  val layer: GraphicsLayer,
) {
  var originInWindow: Offset by mutableStateOf(Offset.Zero)
  internal var originCoords: LayoutCoordinates? = null
  internal var captureTick: Long by mutableLongStateOf(0L)
  internal var blurTick: Long by mutableLongStateOf(0L)

  private val mainHandler = Handler(Looper.getMainLooper())
  private var consumerRefreshPosted = false
  internal var isRecording: Boolean = false
  @Volatile internal var isCaptureActive: Boolean = false

  /** Forces both backdrop capture and all blurred consumers to refresh on the next frame. */
  fun invalidate() {
    captureTick++
    blurTick++
  }

  /** Refreshes blurred consumers without re-invoking the backdrop source capture pass. */
  fun invalidateConsumers() {
    blurTick++
  }

  internal fun requestConsumerRefresh() {
    if (consumerRefreshPosted) return
    consumerRefreshPosted = true
    mainHandler.post {
      consumerRefreshPosted = false
      blurTick++
    }
  }
}

@Composable
fun rememberBackdropCaptureState(): BackdropCaptureState {
  val layer = rememberGraphicsLayer()
  return remember(layer) { BackdropCaptureState(layer) }
}

fun Modifier.captureBackdrop(
  state: BackdropCaptureState?,
  active: Boolean,
  scrollOffsetProvider: (() -> Int)? = null,
): Modifier {
  if (state == null) return this
  state.isCaptureActive = active
  return this
    .onGloballyPositioned { coords ->
      state.originCoords = coords
      if (!active) return@onGloballyPositioned
      val pos = coords.positionInWindow()
      if (pos != state.originInWindow) {
        state.originInWindow = pos
      }
    }
    .drawWithContent {
      if (!active || state.isRecording) {
        drawContent()
        return@drawWithContent
      }
      // Read captureTick and optional scrollOffsetProvider so scroll/pan updates re-record synchronously.
      state.captureTick
      scrollOffsetProvider?.invoke()
      state.isRecording = true
      try {
        state.layer.record {
          this@drawWithContent.drawContent()
        }
      } finally {
        state.isRecording = false
      }
      drawLayer(state.layer)
      // Always coalesce a consumer refresh so blurred overlays using distinct/no scrollOffsetProviders stay live.
      state.requestConsumerRefresh()
    }
}

/**
 * Draws only the bottom-left rounded arc, bottom horizontal edge, and bottom-right rounded arc of
 * a docked top bar (leaving the top and straight vertical left/right edges completely unbordered so
 * strokes never collide with curved display corners or camera cutouts).
 */
fun Modifier.bottomCurvedTopBarBorder(
  color: Color,
  cornerRadius: Dp = 24.dp,
  strokeWidth: Dp = 1.dp,
): Modifier =
  this.drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    if (strokePx > 0f && color.alpha > 0f && size.width > 0f && size.height > 0f) {
      val halfStroke = strokePx * 0.5f
      val r = cornerRadius.toPx().coerceAtMost(size.width * 0.5f).coerceAtMost(size.height)
      if (r > halfStroke) {
        val leftRect =
          Rect(
            left = halfStroke,
            top = size.height - 2f * r + halfStroke,
            right = 2f * r - halfStroke,
            bottom = size.height - halfStroke,
          )
        val rightRect =
          Rect(
            left = size.width - 2f * r + halfStroke,
            top = size.height - 2f * r + halfStroke,
            right = size.width - halfStroke,
            bottom = size.height - halfStroke,
          )
        val borderPath =
          Path().apply {
            arcTo(
              rect = leftRect,
              startAngleDegrees = 180f,
              sweepAngleDegrees = -90f,
              forceMoveTo = true,
            )
            lineTo(size.width - r, size.height - halfStroke)
            arcTo(
              rect = rightRect,
              startAngleDegrees = 90f,
              sweepAngleDegrees = -90f,
              forceMoveTo = false,
            )
          }
        drawPath(
          path = borderPath,
          color = color,
          style = Stroke(width = strokePx, cap = StrokeCap.Butt),
        )
      } else {
        val y = size.height - halfStroke
        drawLine(
          color = color,
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = strokePx,
          cap = StrokeCap.Butt,
        )
      }
    }
  }

fun Modifier.endCurvedSideBarBorder(
  color: Color,
  cornerRadius: Dp = 24.dp,
  strokeWidth: Dp = 1.dp,
): Modifier =
  this.drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    if (strokePx > 0f && color.alpha > 0f && size.width > 0f && size.height > 0f) {
      val halfStroke = strokePx * 0.5f
      val r = cornerRadius.toPx().coerceAtMost(size.height * 0.5f).coerceAtMost(size.width)
      if (r > halfStroke) {
        val topRect =
          Rect(
            left = size.width - 2f * r + halfStroke,
            top = halfStroke,
            right = size.width - halfStroke,
            bottom = 2f * r - halfStroke,
          )
        val bottomRect =
          Rect(
            left = size.width - 2f * r + halfStroke,
            top = size.height - 2f * r + halfStroke,
            right = size.width - halfStroke,
            bottom = size.height - halfStroke,
          )
        val borderPath =
          Path().apply {
            arcTo(
              rect = topRect,
              startAngleDegrees = 270f,
              sweepAngleDegrees = 90f,
              forceMoveTo = true,
            )
            lineTo(size.width - halfStroke, size.height - r)
            arcTo(
              rect = bottomRect,
              startAngleDegrees = 0f,
              sweepAngleDegrees = 90f,
              forceMoveTo = false,
            )
          }
        drawPath(
          path = borderPath,
          color = color,
          style = Stroke(width = strokePx, cap = StrokeCap.Butt),
        )
      } else {
        val x = size.width - halfStroke
        drawLine(
          color = color,
          start = Offset(x, 0f),
          end = Offset(x, size.height),
          strokeWidth = strokePx,
          cap = StrokeCap.Butt,
        )
      }
    }
  }

private class BackdropCoordsHolder(var coords: LayoutCoordinates? = null)

@Composable
fun Modifier.liveBackdropBlur(
  backdrop: BackdropCaptureState?,
  enabled: Boolean,
  shape: Shape = RectangleShape,
  radiusPx: Float = POPUP_BACKDROP_BLUR_RADIUS_PX,
  scrollOffsetProvider: (() -> Int)? = null,
): Modifier {
  val blurredLayer = rememberGraphicsLayer()
  var targetOriginInWindow by remember { mutableStateOf(Offset.Zero) }
  val targetCoordsHolder = remember { BackdropCoordsHolder() }
  val blurEffect =
    remember(enabled, radiusPx) {
      if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
      } else {
        null
      }
    }

  LaunchedEffect(backdrop, enabled) {
    if (enabled && backdrop != null) {
      withFrameNanos { backdrop.invalidate() }
      withFrameNanos { backdrop.invalidateConsumers() }
    }
  }

  return this
    .semantics {
      this[BackdropBlurActiveSemanticsKey] =
        enabled && backdrop != null && backdrop.isCaptureActive
    }
    .clip(shape)
    .onGloballyPositioned { coords ->
      targetCoordsHolder.coords = coords
      if (!enabled) return@onGloballyPositioned
      val pos = coords.positionInWindow()
      if (pos != targetOriginInWindow) {
        targetOriginInWindow = pos
      }
    }
    .drawBehind {
      if (!enabled || blurEffect == null || backdrop == null || backdrop.isRecording) {
        return@drawBehind
      }
      // Subscribe to blurTick and optional scrollOffsetProvider so scroll updates blur in the same frame.
      backdrop.blurTick
      scrollOffsetProvider?.invoke()
      val backdropOrigin =
        backdrop.originCoords?.takeIf { it.isAttached }?.positionInWindow()
          ?: backdrop.originInWindow
      val currentTargetOrigin =
        targetCoordsHolder.coords?.takeIf { it.isAttached }?.positionInWindow()
          ?: targetOriginInWindow

      val width = size.width
      val height = size.height
      if (width <= 0.5f || height <= 0.5f) return@drawBehind
      val layerSize = backdrop.layer.size
      if (layerSize.width <= 0 || layerSize.height <= 0) return@drawBehind

      if (blurredLayer.renderEffect != blurEffect) {
        blurredLayer.renderEffect = blurEffect
      }
      val dx = backdropOrigin.x - currentTargetOrigin.x
      val dy = backdropOrigin.y - currentTargetOrigin.y
      blurredLayer.record(
        size = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
      ) {
        translate(left = dx, top = dy) {
          drawLayer(backdrop.layer)
        }
      }
      drawLayer(blurredLayer)
    }
}
