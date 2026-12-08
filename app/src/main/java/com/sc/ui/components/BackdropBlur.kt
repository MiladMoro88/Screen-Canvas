package com.sc.ui.components

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

const val POPUP_BACKDROP_BLUR_RADIUS_PX = 10f
const val POPUP_BLUR_ACTIVE_ALPHA = 0.70f
private const val BLUR_DOWNSAMPLE_SCALE = 0.375f

class BackdropCaptureState(
  val layer: GraphicsLayer,
) {
  var originInWindow: Offset by mutableStateOf(Offset.Zero)
  internal var captureTick: Long by mutableLongStateOf(0L)
  internal var blurTick: Long by mutableLongStateOf(0L)

  private val mainHandler = Handler(Looper.getMainLooper())
  private var consumerRefreshPosted = false
  private var lastObservedScrollOffset: Int = Int.MIN_VALUE
  internal var isRecording: Boolean = false

  /** Forces both backdrop capture and all blurred consumers to refresh on the next frame. */
  fun invalidate() {
    captureTick++
    blurTick++
  }

  /** Refreshes blurred consumers without re-invoking the backdrop source capture pass. */
  fun invalidateConsumers() {
    blurTick++
  }

  internal fun requestConsumerRefreshIfContentChanged(currentScrollOffset: Int) {
    val scrollChanged = currentScrollOffset != lastObservedScrollOffset
    lastObservedScrollOffset = currentScrollOffset
    // When scroll offset changed, consumers sharing the same scrollOffsetProvider already redraw in this frame.
    if (scrollChanged) return
    requestConsumerRefresh()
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
  return this
    .onGloballyPositioned { coords ->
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
      // Read captureTick and optional scrollOffsetProvider so scroll frames capture synchronously.
      state.captureTick
      val scrollOffset = scrollOffsetProvider?.invoke() ?: 0
      state.isRecording = true
      try {
        state.layer.record {
          this@drawWithContent.drawContent()
        }
      } finally {
        state.isRecording = false
      }
      drawLayer(state.layer)
      // Only post a coalesced consumer refresh when static content changed outside scroll updates.
      state.requestConsumerRefreshIfContentChanged(scrollOffset)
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
    if (strokePx <= 0f || color.alpha <= 0f || size.width <= 0f || size.height <= 0f) {
      return@drawWithContent
    }
    val halfStroke = strokePx * 0.5f
    val r = cornerRadius.toPx().coerceAtMost(size.width * 0.5f).coerceAtMost(size.height)
    val path = Path()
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
      path.arcTo(
        rect = leftRect,
        startAngleDegrees = 180f,
        sweepAngleDegrees = -90f,
        forceMoveTo = true,
      )
      path.lineTo(size.width - r, size.height - halfStroke)
      path.arcTo(
        rect = rightRect,
        startAngleDegrees = 90f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false,
      )
    } else {
      val y = size.height - halfStroke
      path.moveTo(0f, y)
      path.lineTo(size.width, y)
    }
    drawPath(
      path = path,
      color = color,
      style = Stroke(width = strokePx, cap = StrokeCap.Butt),
    )
  }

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
  val downsampledBlurEffect =
    remember(enabled, radiusPx) {
      if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val scaledRadius = (radiusPx * BLUR_DOWNSAMPLE_SCALE).coerceAtLeast(1f)
        BlurEffect(scaledRadius, scaledRadius, TileMode.Clamp)
      } else {
        null
      }
    }
  val fullResBlurEffect =
    remember(enabled, radiusPx) {
      if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
      } else {
        null
      }
    }

  return this
    .clip(shape)
    .onGloballyPositioned { coords ->
      if (!enabled) return@onGloballyPositioned
      val pos = coords.positionInWindow()
      if (pos != targetOriginInWindow) {
        targetOriginInWindow = pos
      }
    }
    .drawBehind {
      if (!enabled || downsampledBlurEffect == null || fullResBlurEffect == null || backdrop == null || backdrop.isRecording) {
        return@drawBehind
      }
      // Subscribe to blurTick and optional scrollOffsetProvider so scroll updates blur in the same frame.
      backdrop.blurTick
      scrollOffsetProvider?.invoke()
      val backdropOrigin = backdrop.originInWindow
      val currentTargetOrigin = targetOriginInWindow

      val width = size.width
      val height = size.height
      if (width <= 0.5f || height <= 0.5f) return@drawBehind
      val layerSize = backdrop.layer.size
      if (layerSize.width <= 0 || layerSize.height <= 0) return@drawBehind

      val useDownsample = width >= 24f && height >= 24f && radiusPx >= 3f
      val recordWidth =
        if (useDownsample) (width * BLUR_DOWNSAMPLE_SCALE).roundToInt().coerceAtLeast(8)
        else width.roundToInt().coerceAtLeast(1)
      val recordHeight =
        if (useDownsample) (height * BLUR_DOWNSAMPLE_SCALE).roundToInt().coerceAtLeast(8)
        else height.roundToInt().coerceAtLeast(1)
      val actualScaleX = recordWidth.toFloat() / width
      val actualScaleY = recordHeight.toFloat() / height
      val activeEffect = if (useDownsample) downsampledBlurEffect else fullResBlurEffect

      if (blurredLayer.renderEffect != activeEffect) {
        blurredLayer.renderEffect = activeEffect
      }
      val dx = backdropOrigin.x - currentTargetOrigin.x
      val dy = backdropOrigin.y - currentTargetOrigin.y
      blurredLayer.record(size = IntSize(recordWidth, recordHeight)) {
        scale(scaleX = actualScaleX, scaleY = actualScaleY, pivot = Offset.Zero) {
          translate(left = dx, top = dy) {
            drawLayer(backdrop.layer)
          }
        }
      }
      scale(scaleX = 1f / actualScaleX, scaleY = 1f / actualScaleY, pivot = Offset.Zero) {
        drawLayer(blurredLayer)
      }
    }
}
