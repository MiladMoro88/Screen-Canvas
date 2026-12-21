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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

const val POPUP_BACKDROP_BLUR_RADIUS_PX = 10f
const val POPUP_BLUR_ACTIVE_ALPHA = 0.70f

/**
 * When true (default), every popup, top bar, and in-app overlay uses full real-time live blur.
 * When false, top bars and in-app overlays stay full live blur, while popups capture one frozen
 * full-frame blurred snapshot and dynamically crop/transform it to match their exact live window
 * position, size, and scale on every animation frame (mimicking live blur with pixel-perfect
 * resting alignment).
 */
val LocalBlurEnabled = compositionLocalOf { true }
val LocalEnhancedBlurEnabled = compositionLocalOf { true }

/**
 * Darkening scrim alpha (0f..1f) rendered over blurred popup slices so light-mode popup
 * backdrops darken consistently with the surrounding screen scrim.
 */
val LocalBackdropScrimAlpha = compositionLocalOf { 0f }

internal val BackdropBlurActiveSemanticsKey = SemanticsPropertyKey<Boolean>("BackdropBlurActive")

/**
 * 2D transform mapping a full-frame blurred backdrop layer into a consumer's local draw space,
 * keeping backdrop pixels locked to exact window coordinates across slide, resize, morph, and
 * scale animations.
 */
internal data class BackdropSliceTransform(
  val scaleX: Float,
  val scaleY: Float,
  val translateX: Float,
  val translateY: Float,
)

internal fun computeBackdropSliceTransform(
  backdropOriginInWindow: Offset,
  targetTopLeftInWindow: Offset,
  targetBottomRightInWindow: Offset,
  targetLocalWidth: Float,
  targetLocalHeight: Float,
): BackdropSliceTransform {
  val renderedW = targetBottomRightInWindow.x - targetTopLeftInWindow.x
  val renderedH = targetBottomRightInWindow.y - targetTopLeftInWindow.y
  val scaleX = if (abs(renderedW) > 0.01f) targetLocalWidth / renderedW else 1f
  val scaleY = if (abs(renderedH) > 0.01f) targetLocalHeight / renderedH else 1f
  return BackdropSliceTransform(
    scaleX = scaleX,
    scaleY = scaleY,
    translateX = backdropOriginInWindow.x - targetTopLeftInWindow.x,
    translateY = backdropOriginInWindow.y - targetTopLeftInWindow.y,
  )
}

internal enum class BackdropBlurMode {
  LIVE,
  SNAPSHOT_TRACKED,
}

internal fun resolveBackdropBlurMode(
  enhancedBlurEnabled: Boolean,
  alwaysLive: Boolean,
): BackdropBlurMode =
  if (enhancedBlurEnabled || alwaysLive) {
    BackdropBlurMode.LIVE
  } else {
    BackdropBlurMode.SNAPSHOT_TRACKED
  }

class BackdropCaptureState(
  val layer: GraphicsLayer,
  internal val blurredSnapshotLayer: GraphicsLayer? = null,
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
  internal var blurredSeq: Long = -1L
  internal var blurredSize: IntSize = IntSize.Zero
  internal var blurredRadiusPx: Float = -1f
  @Volatile internal var isCaptureActive: Boolean = false

  /** Forces both backdrop capture and all blurred consumers to refresh on the next frame. */
  fun invalidate() {
    remainingSelfDraws = 2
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

  internal fun ensureBlurredLayer(
    density: Density,
    layoutDirection: LayoutDirection,
    radiusPx: Float,
    blurEffect: BlurEffect,
  ): GraphicsLayer? {
    val target = blurredSnapshotLayer ?: return null
    val srcSize = layer.size
    if (srcSize.width <= 0 || srcSize.height <= 0 || isRecording) {
      return if (blurredSeq >= 0L && blurredSize.width > 0 && blurredSize.height > 0) target else null
    }
    val needsRebuild =
      blurredSeq != recordedSeq ||
        blurredSize != srcSize ||
        abs(blurredRadiusPx - radiusPx) > 0.01f
    if (needsRebuild) {
      if (target.renderEffect != blurEffect) {
        target.renderEffect = blurEffect
      }
      target.record(density = density, layoutDirection = layoutDirection, size = srcSize) {
        drawLayer(layer)
      }
      blurredSeq = recordedSeq
      blurredSize = srcSize
      blurredRadiusPx = radiusPx
    }
    return target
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
  val blurredLayer = rememberGraphicsLayer()
  return remember(layer, blurredLayer) { BackdropCaptureState(layer, blurredLayer) }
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

private class BackdropCoordsHolder(
  var coords: LayoutCoordinates? = null,
  var lastTopLeft: Offset = Offset(Float.NaN, Float.NaN),
  var lastBottomRight: Offset = Offset(Float.NaN, Float.NaN),
)

private class FrozenSnapshotHolder(
  var hasSnapshot: Boolean = false,
  var locked: Boolean = false,
  var openSeq: Long = -1L,
  var snapshotSize: IntSize = IntSize.Zero,
  var snapshotRadiusPx: Float = -1f,
  var snapshotBackdropOrigin: Offset = Offset.Zero,
)

@Composable
fun Modifier.liveBackdropBlur(
  backdrop: BackdropCaptureState?,
  enabled: Boolean,
  shape: Shape = RectangleShape,
  radiusPx: Float = POPUP_BACKDROP_BLUR_RADIUS_PX,
  scrollOffsetProvider: (() -> Int)? = null,
  @Suppress("UNUSED_PARAMETER") isDockedScrollChrome: Boolean = false,
  alwaysLive: Boolean = false,
  scrimOverlayAlpha: Float = LocalBackdropScrimAlpha.current,
): Modifier {
  val enhancedBlur = LocalEnhancedBlurEnabled.current
  val mode = resolveBackdropBlurMode(enhancedBlurEnabled = enhancedBlur, alwaysLive = alwaysLive)
  val isLiveMode = mode == BackdropBlurMode.LIVE
  val frozenSnapshotLayer = rememberGraphicsLayer()
  val frozenHolder = remember(backdrop, enabled, mode) { FrozenSnapshotHolder() }
  val targetCoordsHolder = remember { BackdropCoordsHolder() }
  var sliceTick by remember { mutableIntStateOf(0) }
  var targetOriginInWindow by remember { mutableStateOf(Offset.Zero) }
  val blurEffect =
    remember(enabled, radiusPx) {
      if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
      } else {
        null
      }
    }

  DisposableEffect(backdrop, enabled, isLiveMode) {
    if (enabled && backdrop != null) {
      backdrop.activeConsumerCount++
      if (isLiveMode) {
        backdrop.liveConsumerCount++
      }
      onDispose {
        backdrop.activeConsumerCount = (backdrop.activeConsumerCount - 1).coerceAtLeast(0)
        if (isLiveMode) {
          backdrop.liveConsumerCount = (backdrop.liveConsumerCount - 1).coerceAtLeast(0)
        }
      }
    } else {
      onDispose {}
    }
  }

  // Trigger a fresh source capture on open (once for snapshot mode, or when empty for live mode).
  LaunchedEffect(backdrop, enabled, mode) {
    if (!enabled || backdrop == null) return@LaunchedEffect
    if (!isLiveMode && frozenHolder.openSeq < 0L) {
      frozenHolder.openSeq = backdrop.recordedSeq
    }
    withFrameNanos {
      if (!isLiveMode || backdrop.recordedSeq <= 0L || backdrop.layer.size.width <= 0 || backdrop.layer.size.height <= 0) {
        backdrop.invalidate()
      } else {
        backdrop.invalidateConsumers()
      }
    }
  }

  // Track exact live window bounds during real draw frames (slide, scale, morph, swipe) with zero
  // idle CPU usage and no self-scheduling Compose frame loop.
  val hostView = LocalView.current
  DisposableEffect(hostView, enabled, backdrop) {
    if (!enabled || backdrop == null) {
      return@DisposableEffect onDispose {}
    }
    val preDrawListener = ViewTreeObserver.OnPreDrawListener {
      val coords = targetCoordsHolder.coords
      if (coords != null && coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
        val w = coords.size.width.toFloat()
        val h = coords.size.height.toFloat()
        val tl = coords.localToWindow(Offset.Zero)
        val br = coords.localToWindow(Offset(w, h))
        val lastTL = targetCoordsHolder.lastTopLeft
        val lastBR = targetCoordsHolder.lastBottomRight
        val changed =
          lastTL.x.isNaN() ||
            abs(tl.x - lastTL.x) >= 0.1f ||
            abs(tl.y - lastTL.y) >= 0.1f ||
            abs(br.x - lastBR.x) >= 0.1f ||
            abs(br.y - lastBR.y) >= 0.1f
        if (changed) {
          targetCoordsHolder.lastTopLeft = tl
          targetCoordsHolder.lastBottomRight = br
          sliceTick++
        }
      }
      true
    }
    val vto = hostView.viewTreeObserver
    if (vto.isAlive) {
      vto.addOnPreDrawListener(preDrawListener)
    }
    onDispose {
      val currentVto = hostView.viewTreeObserver
      if (currentVto.isAlive) {
        currentVto.removeOnPreDrawListener(preDrawListener)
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
      // Observe reactive ticks before early returns so consumers update immediately after capture
      // and on every transform/scale/position frame.
      backdrop.blurTick
      sliceTick
      targetOriginInWindow
      scrollOffsetProvider?.invoke()

      val width = size.width
      val height = size.height
      if (width <= 0.5f || height <= 0.5f) return@drawBehind
      val coords = targetCoordsHolder.coords?.takeIf { it.isAttached }
      val targetTopLeft = coords?.localToWindow(Offset.Zero) ?: targetOriginInWindow
      val targetBottomRight =
        coords?.localToWindow(Offset(width, height))
          ?: Offset(targetTopLeft.x + width, targetTopLeft.y + height)

      val liveBackdropOrigin =
        backdrop.originCoords?.takeIf { it.isAttached }?.positionInWindow()
          ?: backdrop.originInWindow

      if (isLiveMode) {
        if (backdrop.isRecording) {
          backdrop.sawDeferredConsumerDuringRecord = true
        }
        val blurredLayer =
          backdrop.ensureBlurredLayer(
            density = this,
            layoutDirection = layoutDirection,
            radiusPx = radiusPx,
            blurEffect = blurEffect,
          )
        if (blurredLayer != null) {
          val transform =
            computeBackdropSliceTransform(
              backdropOriginInWindow = liveBackdropOrigin,
              targetTopLeftInWindow = targetTopLeft,
              targetBottomRightInWindow = targetBottomRight,
              targetLocalWidth = width,
              targetLocalHeight = height,
            )
          withTransform({
            scale(scaleX = transform.scaleX, scaleY = transform.scaleY, pivot = Offset.Zero)
            translate(left = transform.translateX, top = transform.translateY)
          }) {
            drawLayer(blurredLayer)
          }
          if (scrimOverlayAlpha > 0.004f) {
            drawRect(Color.Black.copy(alpha = scrimOverlayAlpha.coerceIn(0f, 1f)))
          }
        }
        return@drawBehind
      }

      // Unified Snapshot-Tracked Mode (Enhanced Blur OFF, non-overlay/non-topbar popups):
      // Freeze one full-frame blurred snapshot of what is underneath (giving authentic edge bleed
      // matching full live blur), then crop & transform it pixel-perfectly relative to live
      // position, size, and scale on every frame of slide-up, slide-down, morph, or drag.
      val srcSize = backdrop.layer.size
      val gotFreshPostOpenFrame =
        !frozenHolder.locked &&
          frozenHolder.openSeq >= 0L &&
          backdrop.recordedSeq > frozenHolder.openSeq
      val needsSnapshotCapture =
        !backdrop.isRecording &&
          backdrop.recordedSeq > 0L &&
          srcSize.width > 0 &&
          srcSize.height > 0 &&
          (!frozenHolder.hasSnapshot ||
            gotFreshPostOpenFrame ||
            frozenHolder.snapshotSize != srcSize ||
            abs(frozenHolder.snapshotRadiusPx - radiusPx) > 0.01f)
      if (needsSnapshotCapture) {
        if (frozenSnapshotLayer.renderEffect != blurEffect) {
          frozenSnapshotLayer.renderEffect = blurEffect
        }
        frozenSnapshotLayer.record(
          density = this,
          layoutDirection = layoutDirection,
          size = srcSize,
        ) {
          drawLayer(backdrop.layer)
        }
        frozenHolder.hasSnapshot = true
        if (gotFreshPostOpenFrame) {
          frozenHolder.locked = true
        }
        frozenHolder.snapshotSize = srcSize
        frozenHolder.snapshotRadiusPx = radiusPx
        frozenHolder.snapshotBackdropOrigin = liveBackdropOrigin
      }
      if (frozenHolder.hasSnapshot) {
        val transform =
          computeBackdropSliceTransform(
            backdropOriginInWindow = frozenHolder.snapshotBackdropOrigin,
            targetTopLeftInWindow = targetTopLeft,
            targetBottomRightInWindow = targetBottomRight,
            targetLocalWidth = width,
            targetLocalHeight = height,
          )
        withTransform({
          scale(scaleX = transform.scaleX, scaleY = transform.scaleY, pivot = Offset.Zero)
          translate(left = transform.translateX, top = transform.translateY)
        }) {
          drawLayer(frozenSnapshotLayer)
        }
        if (scrimOverlayAlpha > 0.004f) {
          drawRect(Color.Black.copy(alpha = scrimOverlayAlpha.coerceIn(0f, 1f)))
        }
      }
    }
}
