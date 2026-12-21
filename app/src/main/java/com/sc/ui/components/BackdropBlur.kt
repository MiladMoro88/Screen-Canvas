package com.sc.ui.components

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.abs
import kotlin.math.roundToInt

const val POPUP_BACKDROP_BLUR_RADIUS_PX = 10f
const val POPUP_BLUR_ACTIVE_ALPHA = 0.70f

/**
 * When true (default), popups use continuous real-time live backdrop blur.
 * When false, popups capture a static pixel-perfect blurred snapshot of their resting background
 * position from the beginning of the slide-up animation and smoothly fade opacity 0% -> 100% /
 * 100% -> 0% with slide motion. Top bars always use live blur when blur is enabled.
 */
val LocalBlurEnabled = compositionLocalOf { true }
val LocalEnhancedBlurEnabled = compositionLocalOf { true }
/**
 * Darkening scrim alpha (0f..1f) rendered over blurred popup slices so light-mode popup
 * backdrops darken consistently with the surrounding screen scrim.
 */
val LocalBackdropScrimAlpha = compositionLocalOf { 0f }

/**
 * Controls which window insets a popup container applies around its centered content so static
 * blur snapshots on frame 0 match the exact final resting pixel coordinates.
 */
enum class StaticBlurInsetMode {
  SYSTEM_BARS,
  SYSTEM_BARS_AND_CUTOUT,
  NONE,
}

val LocalStaticBlurInsetMode = compositionLocalOf { StaticBlurInsetMode.SYSTEM_BARS }

internal fun computeEstimatedStaticBlurRestingY(
  windowHeightPx: Float,
  contentHeightPx: Float,
  safeTopPx: Float,
  safeBottomPx: Float,
  currentTargetY: Float,
): Float {
  val usableH = (windowHeightPx - safeTopPx - safeBottomPx).coerceAtLeast(contentHeightPx)
  val centeredY =
    (safeTopPx + ((usableH - contentHeightPx) * 0.5f).coerceAtLeast(0f)).roundToInt().toFloat()
  return minOf(currentTargetY, centeredY).coerceAtLeast(0f)
}

internal val BackdropBlurActiveSemanticsKey = SemanticsPropertyKey<Boolean>("BackdropBlurActive")

class BackdropCaptureState(
  val layer: GraphicsLayer,
) {
  var originInWindow: Offset by mutableStateOf(Offset.Zero)
  internal var originCoords: LayoutCoordinates? = null
  internal var captureTick: Long by mutableLongStateOf(0L)
  internal var blurTick: Long by mutableLongStateOf(0L)
  internal var activeConsumerCount: Int by mutableIntStateOf(0)
  internal var liveConsumerCount: Int by mutableIntStateOf(0)

  private val mainHandler = Handler(Looper.getMainLooper())
  private var consumerRefreshPosted = false
  private var autoCapturePosted = false
  private var remainingSelfDraws = 0
  internal var isRecording: Boolean = false
  internal var sawDeferredConsumerDuringRecord: Boolean = false
  internal var recordedSeq: Long = 0L
  internal var lastNotifiedSeq: Long = 0L
  internal var lastQueuedSeq: Long = -1L
  @Volatile internal var isCaptureActive: Boolean = false

  /** Forces both backdrop capture and all blurred consumers to refresh on the next frame. */
  fun invalidate() {
    remainingSelfDraws = 1
    captureTick++
    blurTick++
  }

  /** Refreshes blurred consumers without re-invoking the backdrop source capture pass. */
  fun invalidateConsumers() {
    if (remainingSelfDraws < 1) {
      remainingSelfDraws = 1
    }
    blurTick++
  }

  /** Triggers a one-shot backdrop capture if the layer has not been recorded yet. */
  fun requestInitialSnapshotIfEmpty() {
    val size = layer.size
    if (size.width <= 0 || size.height <= 0 || recordedSeq <= 0L) {
      invalidate()
    }
  }

  internal fun requestConsumerRefresh() {
    if (!isCaptureActive || activeConsumerCount <= 0) return
    if (consumerRefreshPosted || (recordedSeq > 0L && lastQueuedSeq == recordedSeq)) return
    val queuedSeq = recordedSeq
    lastQueuedSeq = queuedSeq
    consumerRefreshPosted = true
    mainHandler.post {
      consumerRefreshPosted = false
      if (isCaptureActive && activeConsumerCount > 0 && lastNotifiedSeq <= queuedSeq) {
        lastNotifiedSeq = recordedSeq
        if (remainingSelfDraws < 1) {
          remainingSelfDraws = 1
        }
        blurTick++
      }
    }
  }

  internal fun onWindowFrameDrawn() {
    if (!isCaptureActive || liveConsumerCount <= 0) {
      remainingSelfDraws = 0
      return
    }
    if (remainingSelfDraws > 0) {
      remainingSelfDraws--
      return
    }
    if (autoCapturePosted) return
    autoCapturePosted = true
    mainHandler.post {
      autoCapturePosted = false
      if (isCaptureActive && liveConsumerCount > 0) {
        remainingSelfDraws = 2
        captureTick++
        blurTick++
      }
    }
  }

  internal fun clearPendingAutoCapture() {
    autoCapturePosted = false
    remainingSelfDraws = 0
  }
}

@Composable
fun rememberBackdropCaptureState(): BackdropCaptureState {
  val layer = rememberGraphicsLayer()
  return remember(layer) { BackdropCaptureState(layer) }
}

@Composable
fun Modifier.captureBackdrop(
  state: BackdropCaptureState?,
  active: Boolean,
  scrollOffsetProvider: (() -> Int)? = null,
): Modifier {
  if (state == null) return this
  state.isCaptureActive = active
  val hostView = LocalView.current
  val shouldWatchWindowDraws = active && state.liveConsumerCount > 0
  DisposableEffect(hostView, state, shouldWatchWindowDraws) {
    if (shouldWatchWindowDraws) {
      val listener = ViewTreeObserver.OnDrawListener {
        state.onWindowFrameDrawn()
      }
      val vto = hostView.viewTreeObserver
      if (vto.isAlive) {
        vto.addOnDrawListener(listener)
      }
      onDispose {
        state.clearPendingAutoCapture()
        val currentVto = hostView.viewTreeObserver
        if (currentVto.isAlive) {
          currentVto.removeOnDrawListener(listener)
        }
      }
    } else {
      state.clearPendingAutoCapture()
      onDispose {}
    }
  }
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
      // Read captureTick and optional scrollOffsetProvider so updates re-record synchronously.
      state.captureTick
      scrollOffsetProvider?.invoke()
      state.sawDeferredConsumerDuringRecord = false
      state.isRecording = true
      try {
        state.layer.record {
          this@drawWithContent.drawContent()
        }
        state.recordedSeq++
      } finally {
        state.isRecording = false
      }
      drawLayer(state.layer)
      // Trigger a follow-up consumer pass whenever a fresh capture completes for active
      // consumers or when a consumer had to defer drawing while recording.
      if (
        state.sawDeferredConsumerDuringRecord ||
          (state.activeConsumerCount > 0 && state.recordedSeq != state.lastNotifiedSeq)
      ) {
        state.requestConsumerRefresh()
      }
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

private class BlurRecordHolder(
  var hasRecorded: Boolean = false,
  var lastSize: IntSize = IntSize.Zero,
  var restingTargetOrigin: Offset? = null,
  var staticSnapshotDone: Boolean = false,
  var staticRecordedOrigin: Offset = Offset.Zero,
  var lastRecordedTargetOrigin: Offset = Offset(Float.NaN, Float.NaN),
  var lastRecordedSeq: Long = -1L,
  var lastKnownY: Float = Float.NaN,
  var lockedAtRest: Boolean = false,
)

@Composable
fun Modifier.liveBackdropBlur(
  backdrop: BackdropCaptureState?,
  enabled: Boolean,
  shape: Shape = RectangleShape,
  radiusPx: Float = POPUP_BACKDROP_BLUR_RADIUS_PX,
  scrollOffsetProvider: (() -> Int)? = null,
  isDockedScrollChrome: Boolean = false,
  alwaysLive: Boolean = false,
  scrimOverlayAlpha: Float = LocalBackdropScrimAlpha.current,
  staticInsetMode: StaticBlurInsetMode = LocalStaticBlurInsetMode.current,
): Modifier {
  val enhancedBlur = LocalEnhancedBlurEnabled.current
  // Only alwaysLive chrome (top bars, Free Canvas overlay pill, collapsed bubble) drives
  // window-level OnDrawListener re-captures. Non-alwaysLive modal popups with Enhanced Blur ON
  // still re-slice the captured backdrop locally as they slide/resize without triggering a
  // recursive blur-on-blur re-capture loop across stacked modals.
  val isLiveSourceConsumer = alwaysLive
  val trackMovingCoords = enhancedBlur || alwaysLive
  val hostView = LocalView.current
  val blurredLayer = rememberGraphicsLayer()
  var targetOriginInWindow by remember { mutableStateOf(Offset.Zero) }
  val targetCoordsHolder = remember { BackdropCoordsHolder() }
  val blurRecordHolder = remember(backdrop, enabled, trackMovingCoords) { BlurRecordHolder() }
  val blurEffect =
    remember(enabled, radiusPx) {
      if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
      } else {
        null
      }
    }

  DisposableEffect(backdrop, enabled, isLiveSourceConsumer) {
    if (enabled && backdrop != null) {
      backdrop.activeConsumerCount++
      if (isLiveSourceConsumer) {
        backdrop.liveConsumerCount++
      }
      onDispose {
        backdrop.activeConsumerCount = (backdrop.activeConsumerCount - 1).coerceAtLeast(0)
        if (isLiveSourceConsumer) {
          backdrop.liveConsumerCount = (backdrop.liveConsumerCount - 1).coerceAtLeast(0)
        }
      }
    } else {
      onDispose {}
    }
  }

  LaunchedEffect(backdrop, enabled, isLiveSourceConsumer, trackMovingCoords, isDockedScrollChrome) {
    if (enabled && backdrop != null) {
      if (isLiveSourceConsumer) {
        withFrameNanos {
          if (backdrop.layer.size.width <= 0 || backdrop.layer.size.height <= 0) {
            backdrop.invalidate()
          } else {
            backdrop.invalidateConsumers()
          }
        }
      } else if (trackMovingCoords) {
        // Avoid forcing a redundant full re-capture when the backdrop already has a valid frame
        // (prevents nested modal flash/flicker when opening Enhanced Blur popups).
        withFrameNanos {
          if (backdrop.recordedSeq <= 0L || backdrop.layer.size.width <= 0 || backdrop.layer.size.height <= 0) {
            backdrop.invalidate()
          } else {
            backdrop.invalidateConsumers()
          }
        }
      } else if (isDockedScrollChrome) {
        withFrameNanos {
          backdrop.invalidate()
        }
        withFrameNanos {
          if (backdrop.layer.size.width <= 0 || backdrop.layer.size.height <= 0) {
            backdrop.invalidate()
          } else {
            backdrop.invalidateConsumers()
          }
        }
      } else {
        // Static popup mode: show resting-position blur immediately from frame 0 while fading
        // opacity 0% -> 100% with the slide-up animation, then lock exact coordinates at rest.
        blurRecordHolder.lockedAtRest = false
        withFrameNanos {
          if (backdrop.layer.size.width <= 0 || backdrop.layer.size.height <= 0) {
            backdrop.invalidate()
          } else {
            backdrop.invalidateConsumers()
          }
        }
        var startNanos = -1L
        var lastY = Float.NaN
        var lastX = Float.NaN
        var stableFrames = 0
        var hasLockedOnce = false
        while (true) {
          var shouldStop = false
          withFrameNanos { frameNanos ->
            if (startNanos < 0L) startNanos = frameNanos
            val coords = targetCoordsHolder.coords
            if (coords != null && coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
              val pos = coords.positionInWindow()
              val moved =
                lastY.isNaN() ||
                  lastX.isNaN() ||
                  abs(pos.y - lastY) >= 0.25f ||
                  abs(pos.x - lastX) >= 0.25f
              if (!moved) {
                stableFrames++
              } else {
                stableFrames = 0
              }
              lastY = pos.y
              lastX = pos.x
              val elapsedNanos = frameNanos - startNanos
              if (stableFrames >= 5 && elapsedNanos >= 240_000_000L) {
                val prevResting = blurRecordHolder.restingTargetOrigin
                val differs =
                  prevResting == null ||
                    abs(pos.y - prevResting.y) > 0.25f ||
                    abs(pos.x - prevResting.x) > 0.25f
                if (differs || !hasLockedOnce) {
                  blurRecordHolder.restingTargetOrigin = pos
                  blurRecordHolder.lockedAtRest = true
                  hasLockedOnce = true
                  if (differs) {
                    blurRecordHolder.staticSnapshotDone = false
                    if (backdrop.recordedSeq <= 0L) {
                      backdrop.invalidate()
                    } else {
                      backdrop.invalidateConsumers()
                    }
                  }
                }
                if (stableFrames >= 8 && elapsedNanos >= 900_000_000L) {
                  shouldStop = true
                }
              } else if (elapsedNanos >= 1_200_000_000L && !hasLockedOnce) {
                blurRecordHolder.restingTargetOrigin = pos
                blurRecordHolder.lockedAtRest = true
                blurRecordHolder.staticSnapshotDone = false
                hasLockedOnce = true
                backdrop.invalidateConsumers()
                shouldStop = true
              }
            } else if (frameNanos - startNanos >= 1_200_000_000L) {
              shouldStop = true
            }
          }
          if (shouldStop) break
        }
      }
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
      if (!enabled || blurEffect == null || backdrop == null) {
        return@drawBehind
      }
      // Always observe blurTick before early returns so consumers re-draw as soon as an
      // empty or mid-recording backdrop finishes capturing its first valid frame.
      backdrop.blurTick
      val width = size.width
      val height = size.height
      if (width <= 0.5f || height <= 0.5f) return@drawBehind
      val layerSize = backdrop.layer.size
      if (layerSize.width <= 0 || layerSize.height <= 0) return@drawBehind

      val targetSize =
        IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1))

      val backdropOrigin =
        backdrop.originCoords?.takeIf { it.isAttached }?.positionInWindow()
          ?: backdrop.originInWindow
      val currentTargetOrigin =
        targetCoordsHolder.coords?.takeIf { it.isAttached }?.positionInWindow()
          ?: targetOriginInWindow

      if (backdrop.isRecording) {
        backdrop.sawDeferredConsumerDuringRecord = true
        if (blurRecordHolder.hasRecorded) {
          drawLayer(blurredLayer)
          if (scrimOverlayAlpha > 0.004f) {
            drawRect(
              Color.Black.copy(alpha = (scrimOverlayAlpha * blurredLayer.alpha).coerceIn(0f, 1f))
            )
          }
        }
        return@drawBehind
      }

      if (blurredLayer.renderEffect != blurEffect) {
        blurredLayer.renderEffect = blurEffect
      }

      if (!trackMovingCoords) {
        // Static pixel-perfect blur mode:
        // From frame 0 of a popup's slide-up, snapshot the estimated resting position so the blur
        // smoothly fades 0% -> 100% during arrival, mirroring the 100% -> 0% slide-down dismiss.
        val isScrollingLive = isDockedScrollChrome && scrollOffsetProvider != null
        val scrollVal = if (isScrollingLive) scrollOffsetProvider.invoke() else 0
        val winH = hostView.height.toFloat().coerceAtLeast(height)
        val rootInsets = ViewCompat.getRootWindowInsets(hostView)
        val safeInsets =
          when (staticInsetMode) {
            StaticBlurInsetMode.NONE -> null
            StaticBlurInsetMode.SYSTEM_BARS ->
              rootInsets?.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
              )
            StaticBlurInsetMode.SYSTEM_BARS_AND_CUTOUT ->
              rootInsets?.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
              )
          }
        val safeTopPx = (safeInsets?.top ?: 0).toFloat()
        val safeBottomPx = (safeInsets?.bottom ?: 0).toFloat()
        val estimatedRestingY =
          if (isScrollingLive) {
            currentTargetOrigin.y
          } else {
            computeEstimatedStaticBlurRestingY(
              windowHeightPx = winH,
              contentHeightPx = height,
              safeTopPx = safeTopPx,
              safeBottomPx = safeBottomPx,
              currentTargetY = currentTargetOrigin.y,
            )
          }
        val lockedResting = blurRecordHolder.restingTargetOrigin
        val sizeChanged = blurRecordHolder.lastSize != targetSize
        val captureUpdated = blurRecordHolder.lastRecordedSeq != backdrop.recordedSeq
        val originChanged = blurRecordHolder.staticRecordedOrigin != backdropOrigin
        val recordTargetOrigin =
          when {
            isScrollingLive -> currentTargetOrigin
            blurRecordHolder.lockedAtRest && lockedResting != null -> lockedResting
            lockedResting != null && !sizeChanged -> lockedResting
            else -> Offset(currentTargetOrigin.x, estimatedRestingY)
          }
        val targetOriginMoved =
          blurRecordHolder.lockedAtRest &&
            (abs(recordTargetOrigin.y - blurRecordHolder.lastRecordedTargetOrigin.y) > 0.5f ||
              abs(recordTargetOrigin.x - blurRecordHolder.lastRecordedTargetOrigin.x) > 0.5f)
        val needsRecord =
          !blurRecordHolder.staticSnapshotDone ||
            captureUpdated ||
            originChanged ||
            sizeChanged ||
            targetOriginMoved ||
            isScrollingLive

        if (needsRecord) {
          val dx = backdropOrigin.x - recordTargetOrigin.x
          val dy = backdropOrigin.y - recordTargetOrigin.y
          blurredLayer.record(size = targetSize) {
            translate(left = dx, top = dy) {
              drawLayer(backdrop.layer)
            }
          }
          blurRecordHolder.hasRecorded = true
          blurRecordHolder.lastSize = targetSize
          blurRecordHolder.restingTargetOrigin = recordTargetOrigin
          blurRecordHolder.staticRecordedOrigin = backdropOrigin
          blurRecordHolder.lastRecordedTargetOrigin = recordTargetOrigin
          blurRecordHolder.lastRecordedSeq = backdrop.recordedSeq
          blurRecordHolder.staticSnapshotDone = true
        }
        if (isScrollingLive && scrollVal == Int.MIN_VALUE) {
          return@drawBehind
        }

        val restingY = blurRecordHolder.restingTargetOrigin?.y ?: currentTargetOrigin.y
        val slideDisplacement = (currentTargetOrigin.y - restingY).coerceAtLeast(0f)
        val fadeDistance = (winH - restingY).coerceAtLeast(height * 0.5f).coerceAtLeast(1f)
        val fadeAlpha =
          if (isScrollingLive || winH <= 1f || slideDisplacement <= 0.5f) {
            1f
          } else {
            (1f - (slideDisplacement / fadeDistance)).coerceIn(0f, 1f)
          }
        blurredLayer.alpha = fadeAlpha
        if (fadeAlpha > 0.004f) {
          drawLayer(blurredLayer)
          if (scrimOverlayAlpha > 0.004f) {
            drawRect(Color.Black.copy(alpha = (scrimOverlayAlpha * fadeAlpha).coerceIn(0f, 1f)))
          }
        }
        return@drawBehind
      }

      // Moving-coordinate blur mode (Enhanced Blur ON or alwaysLive chrome):
      // Re-slice only when backdrop content, coordinates, or size changed to avoid slide-up flicker.
      scrollOffsetProvider?.invoke()
      val needsLiveRecord =
        !blurRecordHolder.hasRecorded ||
          blurRecordHolder.lastSize != targetSize ||
          blurRecordHolder.lastRecordedSeq != backdrop.recordedSeq ||
          blurRecordHolder.staticRecordedOrigin != backdropOrigin ||
          blurRecordHolder.lastRecordedTargetOrigin != currentTargetOrigin
      if (needsLiveRecord) {
        val dx = backdropOrigin.x - currentTargetOrigin.x
        val dy = backdropOrigin.y - currentTargetOrigin.y
        blurredLayer.record(size = targetSize) {
          translate(left = dx, top = dy) {
            drawLayer(backdrop.layer)
          }
        }
        blurRecordHolder.hasRecorded = true
        blurRecordHolder.lastSize = targetSize
        blurRecordHolder.staticRecordedOrigin = backdropOrigin
        blurRecordHolder.lastRecordedTargetOrigin = currentTargetOrigin
        blurRecordHolder.lastRecordedSeq = backdrop.recordedSeq
      }
      blurredLayer.alpha = 1f
      blurRecordHolder.lastKnownY = currentTargetOrigin.y
      drawLayer(blurredLayer)
      if (scrimOverlayAlpha > 0.004f) {
        drawRect(Color.Black.copy(alpha = scrimOverlayAlpha.coerceIn(0f, 1f)))
      }
    }
}
