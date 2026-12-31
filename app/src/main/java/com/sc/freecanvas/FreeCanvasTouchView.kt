package com.sc.freecanvas

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScrollCaptureCallback
import android.view.ScrollCaptureSession
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.OverScroller
import androidx.annotation.RequiresApi
import java.util.function.Consumer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.overlay.MultiTouchAsyncGesture
import com.sc.overlay.MultiTouchGestureTracker
import com.sc.overlay.SHAPE_CORRECTION_HOLD_MS
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
internal fun FreeCanvasTouchSurface(
  repository: FreeCanvasRepository,
  isStatusBarHidden: Boolean = false,
  systemBarRevealToken: Long = 0L,
  onCanvasTouchDown: () -> Unit,
  onUserActivity: () -> Unit = {},
  onGestureAction: (MultiTouchAsyncGesture) -> Unit,
  onLongPressTextItem: (Long) -> Unit = {},
  onLongPressImageItem: (Long) -> Unit = {},
  onDoubleTapTextItem: ((Long) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val latestTouchDown = rememberUpdatedState(onCanvasTouchDown)
  val latestUserActivity = rememberUpdatedState(onUserActivity)
  val latestGestureAction = rememberUpdatedState(onGestureAction)
  val latestLongPressText = rememberUpdatedState(onLongPressTextItem)
  val latestLongPressImage = rememberUpdatedState(onLongPressImageItem)
  val latestDoubleTapText = rememberUpdatedState(onDoubleTapTextItem)

  AndroidView(
    factory = { ctx ->
      FreeCanvasTouchContainer(
        context = ctx,
        repository = repository,
        onCanvasTouchDown = { latestTouchDown.value() },
        onUserActivity = { latestUserActivity.value() },
        onGestureAction = { gesture -> latestGestureAction.value(gesture) },
        onLongPressTextItem = { textId -> latestLongPressText.value(textId) },
        onLongPressImageItem = { imageId -> latestLongPressImage.value(imageId) },
        onDoubleTapTextItem = { textId ->
          val cb = latestDoubleTapText.value
          if (cb != null) cb(textId) else repository.requestTextFocus(textId)
        },
      ).apply {
        setStatusBarHidden(isStatusBarHidden)
        onSystemBarRevealTokenChanged(systemBarRevealToken)
      }
    },
    update = { container ->
      container.setStatusBarHidden(isStatusBarHidden)
      container.onSystemBarRevealTokenChanged(systemBarRevealToken)
    },
    modifier = modifier.testTag("free_canvas_touch_surface"),
  )
}

@SuppressLint("ViewConstructor")
internal class FreeCanvasTouchContainer(
  context: Context,
  private val repository: FreeCanvasRepository,
  private val onCanvasTouchDown: () -> Unit,
  private val onUserActivity: () -> Unit = {},
  private val onGestureAction: (MultiTouchAsyncGesture) -> Unit,
  private val onLongPressTextItem: (Long) -> Unit = {},
  private val onLongPressImageItem: (Long) -> Unit = {},
  private val onDoubleTapTextItem: ((Long) -> Unit)? = null,
) : FrameLayout(context) {

  init {
    isHapticFeedbackEnabled = true
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
      val statusVisible = insets.isVisible(WindowInsetsCompat.Type.statusBars())
      val statusTop = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top
      if (statusTop > 0) {
        currentStatusBarTopPx = statusTop
      }
      handleStatusBarVisibilityChanged(statusVisible)
      insets
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      setupScrollCaptureCallback()
    }
  }

  @RequiresApi(Build.VERSION_CODES.S)
  private fun setupScrollCaptureCallback() {
    var initialPan = Offset.Zero
    var minPanY = 0f
    var maxPanY = 0f
    val viewLoc = IntArray(2)
    setScrollCaptureCallback(
      object : ScrollCaptureCallback {
        override fun onScrollCaptureSearch(
          signal: CancellationSignal,
          onReady: Consumer<AndroidRect>,
        ) {
          if (signal.isCanceled || width <= 0 || height <= 0) {
            onReady.accept(AndroidRect())
            return
          }
          val (lo, hi) = repository.computeVerticalPanRange()
          if (hi - lo > 1f) {
            onReady.accept(AndroidRect(0, 0, width, height))
          } else {
            onReady.accept(AndroidRect())
          }
        }

        override fun onScrollCaptureStart(
          session: ScrollCaptureSession,
          signal: CancellationSignal,
          onReady: Runnable,
        ) {
          stopTouchNavFling()
          initialPan = repository.state.value.panOffset
          val (lo, hi) = repository.computeVerticalPanRange()
          minPanY = lo
          maxPanY = hi
          onReady.run()
        }

        override fun onScrollCaptureImageRequest(
          session: ScrollCaptureSession,
          signal: CancellationSignal,
          captureArea: AndroidRect,
          onComplete: Consumer<AndroidRect>,
        ) {
          if (signal.isCanceled || width <= 0 || height <= 0) {
            onComplete.accept(AndroidRect())
            return
          }
          val reqTop = captureArea.top
          val reqHeight = captureArea.height().coerceIn(1, height)
          val targetPanY = (initialPan.y - reqTop).coerceIn(minPanY, maxPanY)
          val actualScrollTop = (initialPan.y - targetPanY).roundToInt()
          repository.setPanOffsetExact(Offset(initialPan.x, targetPanY))
          postDelayed(
            {
              if (signal.isCanceled) {
                onComplete.accept(AndroidRect())
                return@postDelayed
              }
              val drawn =
                runCatching {
                  val surface = session.surface
                  if (!surface.isValid) {
                    false
                  } else {
                    getLocationInWindow(viewLoc)
                    val canvas = surface.lockCanvas(null)
                    try {
                      canvas.save()
                      canvas.translate(-viewLoc[0].toFloat(), -viewLoc[1].toFloat())
                      rootView.draw(canvas)
                      canvas.restore()
                    } finally {
                      surface.unlockCanvasAndPost(canvas)
                    }
                    true
                  }
                }.getOrDefault(false)
              if (drawn) {
                onComplete.accept(
                  AndroidRect(
                    captureArea.left.coerceIn(0, width),
                    actualScrollTop,
                    captureArea.right.coerceIn(0, width),
                    actualScrollTop + reqHeight,
                  )
                )
              } else {
                onComplete.accept(AndroidRect())
              }
            },
            72L,
          )
        }

        override fun onScrollCaptureEnd(onReady: Runnable) {
          repository.setPanOffsetExact(initialPan)
          onReady.run()
        }
      }
    )
  }

  private val multiTouchTracker =
    MultiTouchGestureTracker(
      pinchThresholdPx = 28f * context.resources.displayMetrics.density,
      onAsyncAction = { gesture ->
        cancelSingleStrokeTracking()
        onGestureAction(gesture)
      },
    )
  private val density = context.resources.displayMetrics.density
  private val viewConfig = ViewConfiguration.get(context)
  private val holdJitterRadiusPx = 10f * density
  private val touchSlopPx = viewConfig.scaledTouchSlop.toFloat().coerceAtLeast(10f * density)
  private val edgeBackSlopPx = 48f * density
  private val topEdgeStatusSlopPx = 42f * density
  private val topBarPullZonePx = 36f * density
  private val holdHandler = Handler(Looper.getMainLooper())

  private var currentStatusBarTopPx = 0
  private var lastStatusBarsVisible: Boolean? = null
  private var explicitStatusBarHidden = false
  private var lastSystemBarRevealToken = repository.systemBarRevealToken.value
  private var suppressRemainingGestureUntilUp = false
  private var bufferingTopEdgeSwipe = false
  private val topEdgeBufferPoints = ArrayList<Offset>(16)
  private var trackingSingleStroke = false
  private var shapeCorrectedThisStroke = false
  private var holdAnchorPoint: Offset? = null
  private var lastRawGestureBindings: Map<GestureTrigger, GestureAction>? = null
  private var cachedSanitizedBindings: Map<GestureTrigger, GestureAction> =
    FreeCanvasGestureDefaults.defaultBindings
  private val scratchMovePoints = ArrayList<Offset>(16)

  private var downViewPt: Offset = Offset.Zero
  private var hitTextIdOnDown: Long? = null
  private var hitTextWasSelectedOnDown: Boolean = false
  private var hitCheckboxTargetOnDown: Pair<Long, Int>? = null
  private var suppressStrokeForTextTap: Boolean = false
  private var movedPastSlopSinceDown: Boolean = false
  private var trackingSingleTextDrag: Boolean = false
  private var triggeredTextLongPress: Boolean = false
  private var prevSingleTextViewPt: Offset = Offset.Zero
  private var lastTappedTextId: Long? = null
  private var lastTappedTextTimeMs: Long = 0L
  private var lastTappedTextViewPt: Offset = Offset.Zero
  private val textLongPressTimeoutMs =
    ViewConfiguration.getLongPressTimeout().toLong().coerceIn(350L, 650L)
  private var hitImageIdOnDown: Long? = null
  private var hitImageWasSelectedOnDown: Boolean = false
  private var suppressStrokeForImageTap: Boolean = false
  private var trackingSingleImageDrag: Boolean = false
  private var triggeredImageLongPress: Boolean = false
  private var prevSingleImageViewPt: Offset = Offset.Zero

  private var navPointerId0: Int = -1
  private var navPointerId1: Int = -1
  private var startNavCentroid: Offset = Offset.Zero
  private var prevNavCentroid: Offset = Offset.Zero
  private var prevNavSpan: Float = 0f
  private var prevNavAngleDeg: Float = 0f
  private var trackingTwoFingerNav: Boolean = false
  private var trackingTwoFingerText: Boolean = false
  private var twoFingerTextMovedPastSlop: Boolean = false
  private var trackingTwoFingerImage: Boolean = false
  private var twoFingerImageMovedPastSlop: Boolean = false

  private val doubleTapTimeoutMs =
    ViewConfiguration.getDoubleTapTimeout().toLong().coerceIn(220L, 420L)
  private val doubleTapSlopPx =
    viewConfig.scaledDoubleTapSlop.toFloat().coerceAtLeast(36f * density)
  private val minFlingVelocityPx =
    viewConfig.scaledMinimumFlingVelocity.toFloat().coerceAtLeast(50f)
  private val maxFlingVelocityPx =
    viewConfig.scaledMaximumFlingVelocity.toFloat().coerceAtLeast(4000f)
  private val doubleTapZoomDragSensitivity = 0.0085f / density.coerceAtLeast(1f)
  private val flingScroller = OverScroller(context)
  private var velocityTracker: VelocityTracker? = null
  private var isFlingRunning = false
  private var lastFlingX = 0
  private var lastFlingY = 0
  private var zoomAnimator: ValueAnimator? = null
  private var touchNavActive = false
  private var prevTouchNavPt = Offset.Zero
  private var touchNavMoved = false
  private var lastSingleTapUpMs = 0L
  private var lastSingleTapDownPt = Offset.Zero
  private var isDoubleTapSequenceActive = false
  private var isDoubleTapDragZooming = false
  private var doubleTapAnchorPt = Offset.Zero
  private var prevDoubleTapDragY = 0f

  private val flingRunnable =
    object : Runnable {
      override fun run() {
        if (!isFlingRunning) return
        if (flingScroller.computeScrollOffset()) {
          val currX = flingScroller.currX
          val currY = flingScroller.currY
          val dx = (currX - lastFlingX).toFloat()
          val dy = (currY - lastFlingY).toFloat()
          lastFlingX = currX
          lastFlingY = currY
          if (dx != 0f || dy != 0f) {
            onUserActivity()
            repository.applySingleFingerTouchPan(Offset(dx, dy))
          }
          if (!flingScroller.isFinished) {
            postOnAnimation(this)
          } else {
            isFlingRunning = false
          }
        } else {
          isFlingRunning = false
        }
      }
    }

  private val holdRefineRunnable = Runnable {
    if (trackingSingleStroke && !shapeCorrectedThisStroke) {
      if (repository.refineActiveStroke()) {
        shapeCorrectedThisStroke = true
      }
    }
  }

  private val textLongPressRunnable = Runnable {
    val targetId = hitTextIdOnDown
    if (
      targetId != null &&
        !movedPastSlopSinceDown &&
        !trackingSingleTextDrag &&
        multiTouchTracker.maxPointerCount <= 1 &&
        !multiTouchTracker.chordConsumed
    ) {
      triggeredTextLongPress = true
      hitTextIdOnDown = null
      suppressStrokeForTextTap = true
      performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      repository.selectText(targetId)
      onLongPressTextItem(targetId)
    }
  }

  private val imageLongPressRunnable = Runnable {
    val targetId = hitImageIdOnDown
    if (
      targetId != null &&
        !movedPastSlopSinceDown &&
        !trackingSingleImageDrag &&
        multiTouchTracker.maxPointerCount <= 1 &&
        !multiTouchTracker.chordConsumed
    ) {
      triggeredImageLongPress = true
      hitImageIdOnDown = null
      suppressStrokeForImageTap = true
      performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      repository.selectImage(targetId)
      onLongPressImageItem(targetId)
    }
  }

  private fun scheduleHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
    holdHandler.postDelayed(holdRefineRunnable, SHAPE_CORRECTION_HOLD_MS)
  }

  private fun cancelHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
  }

  private fun scheduleTextLongPressCheck() {
    holdHandler.removeCallbacks(textLongPressRunnable)
    holdHandler.postDelayed(textLongPressRunnable, textLongPressTimeoutMs)
  }

  private fun cancelTextLongPressCheck() {
    holdHandler.removeCallbacks(textLongPressRunnable)
  }

  private fun scheduleImageLongPressCheck() {
    holdHandler.removeCallbacks(imageLongPressRunnable)
    holdHandler.postDelayed(imageLongPressRunnable, textLongPressTimeoutMs)
  }

  private fun cancelImageLongPressCheck() {
    holdHandler.removeCallbacks(imageLongPressRunnable)
  }

  private fun stopTouchNavFling() {
    isFlingRunning = false
    flingScroller.forceFinished(true)
    removeCallbacks(flingRunnable)
  }

  private fun stopTouchNavZoomAnim() {
    zoomAnimator?.cancel()
    zoomAnimator = null
  }

  private fun recycleVelocityTracker() {
    velocityTracker?.recycle()
    velocityTracker = null
  }

  private fun resetTouchNavSingleFingerState(clearDoubleTapHistory: Boolean = false) {
    touchNavActive = false
    prevTouchNavPt = Offset.Zero
    touchNavMoved = false
    isDoubleTapSequenceActive = false
    isDoubleTapDragZooming = false
    doubleTapAnchorPt = Offset.Zero
    prevDoubleTapDragY = 0f
    recycleVelocityTracker()
    if (clearDoubleTapHistory) {
      lastSingleTapUpMs = 0L
      lastSingleTapDownPt = Offset.Zero
    }
  }

  private fun cancelSingleStrokeTracking() {
    cancelHoldCheck()
    cancelTextLongPressCheck()
    cancelImageLongPressCheck()
    if (trackingSingleTextDrag) {
      repository.cancelSelectedTextDrag()
    }
    if (trackingSingleImageDrag) {
      repository.cancelSelectedImageDrag()
    }
    bufferingTopEdgeSwipe = false
    topEdgeBufferPoints.clear()
    trackingSingleStroke = false
    shapeCorrectedThisStroke = false
    holdAnchorPoint = null
    hitTextIdOnDown = null
    hitTextWasSelectedOnDown = false
    suppressStrokeForTextTap = false
    movedPastSlopSinceDown = false
    trackingSingleTextDrag = false
    triggeredTextLongPress = false
    prevSingleTextViewPt = Offset.Zero
    hitImageIdOnDown = null
    hitImageWasSelectedOnDown = false
    suppressStrokeForImageTap = false
    trackingSingleImageDrag = false
    triggeredImageLongPress = false
    prevSingleImageViewPt = Offset.Zero
  }

  private fun isStatusBarCurrentlyHidden(): Boolean =
    explicitStatusBarHidden || (lastStatusBarsVisible == false)

  internal fun setStatusBarHidden(hidden: Boolean) {
    explicitStatusBarHidden = hidden
  }

  internal fun onSystemBarRevealTokenChanged(token: Long) {
    if (token != lastSystemBarRevealToken) {
      lastSystemBarRevealToken = token
      onSystemStatusBarRevealed()
    }
  }

  private fun flushTopEdgeBufferAndStartStroke(targetPt: Offset) {
    if (!bufferingTopEdgeSwipe) return
    bufferingTopEdgeSwipe = false
    val seed = topEdgeBufferPoints.firstOrNull() ?: downViewPt
    trackingSingleStroke = true
    shapeCorrectedThisStroke = false
    holdAnchorPoint = targetPt
    repository.startStrokeAtViewPoint(seed)
    val trailingCount = topEdgeBufferPoints.size - 1
    if (trailingCount > 0) {
      val trailing = ArrayList<Offset>(trailingCount)
      for (i in 1 until topEdgeBufferPoints.size) {
        trailing.add(topEdgeBufferPoints[i])
      }
      repository.appendViewPoints(trailing)
    }
    topEdgeBufferPoints.clear()
    scheduleHoldCheck()
  }

  private fun resetTwoFingerNav(allowTrashDelete: Boolean = true) {
    if (trackingTwoFingerText) {
      repository.endSelectedTextTransform(allowTrashDelete = allowTrashDelete)
    }
    if (trackingTwoFingerImage) {
      repository.endSelectedImageTransform(allowTrashDelete = allowTrashDelete)
    }
    navPointerId0 = -1
    navPointerId1 = -1
    startNavCentroid = Offset.Zero
    prevNavCentroid = Offset.Zero
    prevNavSpan = 0f
    prevNavAngleDeg = 0f
    trackingTwoFingerNav = false
    trackingTwoFingerText = false
    twoFingerTextMovedPastSlop = false
    trackingTwoFingerImage = false
    twoFingerImageMovedPastSlop = false
  }

  internal fun handleStatusBarVisibilityChanged(statusBarsVisible: Boolean) {
    val prevVisible = lastStatusBarsVisible
    lastStatusBarsVisible = statusBarsVisible
    if (prevVisible == false && statusBarsVisible) {
      onSystemStatusBarRevealed()
    }
  }

  internal fun onSystemStatusBarRevealed() {
    cancelSingleStrokeTracking()
    resetTwoFingerNav(allowTrashDelete = false)
    multiTouchTracker.reset()
    suppressRemainingGestureUntilUp = true
    repository.cancelOrRollbackRecentEdgeStroke()
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    val rootInsets = ViewCompat.getRootWindowInsets(this)
    if (rootInsets != null) {
      val top = rootInsets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top
      if (top > 0) currentStatusBarTopPx = top
      lastStatusBarsVisible = rootInsets.isVisible(WindowInsetsCompat.Type.statusBars())
    }
    ViewCompat.requestApplyInsets(this)
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    parent?.requestDisallowInterceptTouchEvent(false)
    cancelSingleStrokeTracking()
    resetTwoFingerNav()
    resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
    stopTouchNavFling()
    stopTouchNavZoomAnim()
    multiTouchTracker.reset()
    suppressRemainingGestureUntilUp = false
  }

  override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
    super.onWindowFocusChanged(hasWindowFocus)
    if (!hasWindowFocus) {
      parent?.requestDisallowInterceptTouchEvent(false)
      cancelSingleStrokeTracking()
      resetTwoFingerNav(allowTrashDelete = false)
      resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
      stopTouchNavFling()
      stopTouchNavZoomAnim()
      multiTouchTracker.reset()
      suppressRemainingGestureUntilUp = true
      repository.cancelOrRollbackRecentEdgeStroke()
    }
  }

  private fun animateTouchDoubleTapZoom(focalPt: Offset) {
    stopTouchNavFling()
    stopTouchNavZoomAnim()
    val snapshot = repository.state.value
    val startZoom = snapshot.zoom.coerceIn(snapshot.minZoom, snapshot.maxZoom)
    val targetZoom = repository.computeTouchDoubleTapTargetZoom(snapshot)
    onUserActivity()
    if (abs(targetZoom - startZoom) < 0.002f) return
    val anim =
      ValueAnimator.ofFloat(startZoom, targetZoom).apply {
        duration = 210L
        interpolator = DecelerateInterpolator()
        addUpdateListener { va ->
          val z = (va.animatedValue as? Float) ?: return@addUpdateListener
          repository.applyFocalZoomTo(z, focalPt)
        }
      }
    zoomAnimator = anim
    anim.start()
  }

  private fun handleTouchNavigationSingleFinger(ev: MotionEvent): Boolean {
    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        onUserActivity()
        stopTouchNavFling()
        stopTouchNavZoomAnim()
        val pt = Offset(ev.x, ev.y)
        if (!pt.x.isFinite() || !pt.y.isFinite()) return true
        val now = SystemClock.uptimeMillis()
        val isSecondTap =
          lastSingleTapUpMs > 0L &&
            (now - lastSingleTapUpMs) <= doubleTapTimeoutMs &&
            (pt - lastSingleTapDownPt).getDistance() <= doubleTapSlopPx
        touchNavActive = true
        downViewPt = pt
        prevTouchNavPt = pt
        touchNavMoved = false
        isDoubleTapDragZooming = false
        isDoubleTapSequenceActive = isSecondTap
        doubleTapAnchorPt = if (isSecondTap) pt else Offset.Zero
        prevDoubleTapDragY = pt.y
        if (isSecondTap) {
          lastSingleTapUpMs = 0L
        }
        recycleVelocityTracker()
        velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        if (!touchNavActive) {
          val pt = Offset(ev.x, ev.y)
          if (!pt.x.isFinite() || !pt.y.isFinite()) return true
          touchNavActive = true
          downViewPt = pt
          prevTouchNavPt = pt
          touchNavMoved = false
          recycleVelocityTracker()
          velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
          return true
        }
        val pt = Offset(ev.x, ev.y)
        if (!pt.x.isFinite() || !pt.y.isFinite()) return true
        velocityTracker?.addMovement(ev)
        if (isDoubleTapSequenceActive) {
          if (!isDoubleTapDragZooming) {
            if ((pt - doubleTapAnchorPt).getDistance() >= touchSlopPx) {
              isDoubleTapDragZooming = true
              touchNavMoved = true
              prevDoubleTapDragY = pt.y
              onUserActivity()
            }
            return true
          }
          val dy = pt.y - prevDoubleTapDragY
          prevDoubleTapDragY = pt.y
          if (abs(dy) > 0.01f) {
            onUserActivity()
            // Google Maps style: drag down zooms in, drag up zooms out around double-tap anchor
            val factor = exp((dy * doubleTapZoomDragSensitivity).toDouble()).toFloat().coerceIn(0.75f, 1.35f)
            repository.applyTwoFingerTransform(
              panDelta = Offset.Zero,
              zoomFactor = factor,
              focalViewPoint = doubleTapAnchorPt,
            )
          }
          return true
        }
        if (!touchNavMoved && (pt - downViewPt).getDistance() >= touchSlopPx) {
          touchNavMoved = true
        }
        val delta = pt - prevTouchNavPt
        prevTouchNavPt = pt
        if (touchNavMoved && (delta.x != 0f || delta.y != 0f)) {
          onUserActivity()
          repository.applySingleFingerTouchPan(delta)
        }
        return true
      }
      MotionEvent.ACTION_UP -> {
        if (!touchNavActive) return true
        val pt = Offset(ev.x, ev.y)
        if (isDoubleTapSequenceActive && !isDoubleTapDragZooming) {
          val anchor = if (doubleTapAnchorPt != Offset.Zero) doubleTapAnchorPt else pt
          resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
          animateTouchDoubleTapZoom(anchor)
          return true
        }
        if (isDoubleTapDragZooming) {
          onUserActivity()
          resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
          return true
        }
        if (!touchNavMoved) {
          val stateNow = repository.state.value
          if (stateNow.textItems.isNotEmpty()) {
            val worldPt = stateNow.viewToCanvas(pt)
            val hitCheckbox =
              hitTestTextCheckboxWorld(
                items = stateNow.textItems,
                worldPt = worldPt,
                context = context,
                zoom = stateNow.renderScale,
                importedFonts = stateNow.importedFonts,
                fallbackFontOption = stateNow.defaultTextFont,
                fallbackCustomFontId = stateNow.defaultCustomFontId,
              )
            if (hitCheckbox != null) {
              onUserActivity()
              repository.toggleTextItemCheckboxLine(hitCheckbox.first, hitCheckbox.second)
              resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
              return true
            }
          }
          lastSingleTapUpMs = SystemClock.uptimeMillis()
          lastSingleTapDownPt = downViewPt
          resetTouchNavSingleFingerState(clearDoubleTapHistory = false)
          return true
        }
        onUserActivity()
        velocityTracker?.let { vt ->
          vt.addMovement(ev)
          vt.computeCurrentVelocity(1000, maxFlingVelocityPx)
          val vx = vt.xVelocity
          val vy = vt.yVelocity
          if (vx.isFinite() && vy.isFinite() && hypot(vx, vy) >= minFlingVelocityPx) {
            lastFlingX = 0
            lastFlingY = 0
            flingScroller.fling(
              0,
              0,
              vx.roundToInt(),
              vy.roundToInt(),
              -250_000,
              250_000,
              -250_000,
              250_000,
            )
            if (!flingScroller.isFinished) {
              isFlingRunning = true
              postOnAnimation(flingRunnable)
            }
          }
        }
        resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
        stopTouchNavFling()
        stopTouchNavZoomAnim()
        return true
      }
    }
    return true
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN,
      MotionEvent.ACTION_POINTER_DOWN -> {
        parent?.requestDisallowInterceptTouchEvent(true)
      }
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        parent?.requestDisallowInterceptTouchEvent(false)
      }
    }

    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
      onCanvasTouchDown()
    }

    val stateSnapshot = repository.state.value
    if (stateSnapshot.isPdfViewMode) {
      if (ev.pointerCount >= 3) {
        resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
        resetTwoFingerNav(allowTrashDelete = false)
        stopTouchNavFling()
        stopTouchNavZoomAnim()
        return true
      }
      if (ev.pointerCount == 2) {
        resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
        stopTouchNavFling()
        stopTouchNavZoomAnim()
        handleTwoFingerTransform(ev)
        return true
      }
      return handleTouchNavigationSingleFinger(ev)
    }

    val rawBindings = stateSnapshot.gestureBindings
    if (rawBindings !== lastRawGestureBindings) {
      lastRawGestureBindings = rawBindings
      cachedSanitizedBindings = FreeCanvasGestureDefaults.sanitizeBindings(rawBindings)
    }
    val mtResult =
      multiTouchTracker.onMotionEvent(
        ev = ev,
        bindings = cachedSanitizedBindings,
        detectPinch = false,
      )
    if (mtResult.action != GestureAction.NONE) {
      cancelSingleStrokeTracking()
      resetTwoFingerNav(allowTrashDelete = false)
      resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
      stopTouchNavFling()
      stopTouchNavZoomAnim()
      onGestureAction(
        MultiTouchAsyncGesture(
          action = mtResult.action,
          kind = mtResult.kind,
          fingerPositions = mtResult.fingerPositions,
          tapCount = mtResult.tapCount,
          swipeDeltaY = mtResult.swipeDeltaY,
          swipeDeltaX = mtResult.swipeDeltaX,
        )
      )
      return true
    }

    if (ev.pointerCount >= 3 || multiTouchTracker.maxPointerCount >= 3) {
      cancelSingleStrokeTracking()
      resetTwoFingerNav(allowTrashDelete = false)
      resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
      stopTouchNavFling()
      stopTouchNavZoomAnim()
      repository.cancelActiveStroke()
      return true
    }

    if (ev.pointerCount == 2) {
      if (trackingSingleTextDrag) {
        // Transition seamlessly from 1-finger move to 2-finger pinch/rotate on the same text
        repository.endSelectedTextTransform(allowTrashDelete = false)
        trackingSingleTextDrag = false
      }
      if (trackingSingleImageDrag) {
        // Transition seamlessly from 1-finger move to 2-finger pinch/rotate on the same image
        repository.endSelectedImageTransform(allowTrashDelete = false)
        trackingSingleImageDrag = false
      }
      cancelSingleStrokeTracking()
      resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
      stopTouchNavFling()
      stopTouchNavZoomAnim()
      repository.cancelActiveStroke()
      handleTwoFingerTransform(ev)
      return true
    }

    if (mtResult.consumedChord || ev.pointerCount >= 2) {
      cancelSingleStrokeTracking()
      resetTwoFingerNav(allowTrashDelete = false)
      resetTouchNavSingleFingerState(clearDoubleTapHistory = true)
      stopTouchNavFling()
      stopTouchNavZoomAnim()
      repository.cancelActiveStroke()
      return true
    }

    if (stateSnapshot.isTouchMode) {
      cancelSingleStrokeTracking()
      resetTwoFingerNav(allowTrashDelete = false)
      return handleTouchNavigationSingleFinger(ev)
    }

    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        runCatching { requestUnbufferedDispatch(ev) }
        resetTwoFingerNav()
        suppressRemainingGestureUntilUp = false
        val startPt = Offset(ev.x, ev.y)
        if (!startPt.x.isFinite() || !startPt.y.isFinite()) return true
        downViewPt = startPt
        movedPastSlopSinceDown = false
        val topSlopPx = maxOf(topEdgeStatusSlopPx, currentStatusBarTopPx.toFloat() + 14f * density)
        val startedFromEdge =
          (width > 0 && (startPt.x <= edgeBackSlopPx || startPt.x >= width - edgeBackSlopPx)) ||
            startPt.y <= topSlopPx
        if (startedFromEdge) {
          repository.markActiveStrokeStartedFromEdge()
        }

        val stateNow = repository.state.value
        val hadTextFocus = stateNow.selectedTextId != null || stateNow.editingTextId != null
        val hadImageFocus = stateNow.selectedImageId != null
        val worldPtOnDown = stateNow.viewToCanvas(startPt)
        val hitCheckbox =
          if (stateNow.textItems.isNotEmpty()) {
            hitTestTextCheckboxWorld(
              items = stateNow.textItems,
              worldPt = worldPtOnDown,
              context = context,
              zoom = stateNow.renderScale,
              importedFonts = stateNow.importedFonts,
              fallbackFontOption = stateNow.defaultTextFont,
              fallbackCustomFontId = stateNow.defaultCustomFontId,
            )
          } else {
            null
          }
        if (hitCheckbox != null) {
          hitCheckboxTargetOnDown = hitCheckbox
          hitTextIdOnDown = null
          hitTextWasSelectedOnDown = false
          hitImageIdOnDown = null
          hitImageWasSelectedOnDown = false
          suppressStrokeForTextTap = true
          suppressStrokeForImageTap = false
          trackingSingleTextDrag = false
          trackingSingleImageDrag = false
          triggeredTextLongPress = false
          triggeredImageLongPress = false
          trackingSingleStroke = false
          shapeCorrectedThisStroke = false
          holdAnchorPoint = null
          return true
        }
        hitCheckboxTargetOnDown = null
        val hitItemRaw =
          if (stateNow.textItems.isNotEmpty()) {
            hitTestTextItemsWorld(
              items = stateNow.textItems,
              worldPt = worldPtOnDown,
              context = context,
              zoom = stateNow.renderScale,
              importedFonts = stateNow.importedFonts,
              fallbackFontOption = stateNow.defaultTextFont,
              fallbackCustomFontId = stateNow.defaultCustomFontId,
            )
          } else {
            null
          }
        val hitItem =
          hitItemRaw?.takeUnless { candidate ->
            isTextCoveringViewport(
              item = candidate,
              stateNow = stateNow,
              context = context,
              viewW = width.toFloat(),
              viewH = height.toFloat(),
            )
          }
        val hitImageRaw =
          if (stateNow.imageItems.isNotEmpty()) {
            hitTestImageItemsWorld(
              items = stateNow.imageItems,
              worldPt = worldPtOnDown,
              zoom = stateNow.renderScale,
            )
          } else {
            null
          }
        val hitImage =
          hitImageRaw?.takeUnless { candidate ->
            isImageCoveringViewport(
              item = candidate,
              stateNow = stateNow,
              viewW = width.toFloat(),
              viewH = height.toFloat(),
            )
          }
        val pickImage =
          hitImage != null &&
            (hitItem == null || hitImage.zOrder > hitItem.zOrder)
        if (pickImage && hitImage != null) {
          hitImageIdOnDown = hitImage.id
          hitImageWasSelectedOnDown = hitImage.id == stateNow.selectedImageId
          hitTextIdOnDown = null
          hitTextWasSelectedOnDown = false
          suppressStrokeForTextTap = false
          suppressStrokeForImageTap = true
          trackingSingleTextDrag = false
          trackingSingleImageDrag = false
          triggeredTextLongPress = false
          triggeredImageLongPress = false
          prevSingleImageViewPt = startPt
          trackingSingleStroke = false
          shapeCorrectedThisStroke = false
          holdAnchorPoint = null
          scheduleImageLongPressCheck()
          return true
        }
        if (hitItem != null) {
          hitTextIdOnDown = hitItem.id
          hitTextWasSelectedOnDown =
            (hitItem.id == stateNow.selectedTextId) || (hitItem.id == stateNow.editingTextId)
          hitImageIdOnDown = null
          hitImageWasSelectedOnDown = false
          suppressStrokeForTextTap = true
          suppressStrokeForImageTap = false
          trackingSingleTextDrag = false
          trackingSingleImageDrag = false
          triggeredTextLongPress = false
          triggeredImageLongPress = false
          prevSingleTextViewPt = startPt
          trackingSingleStroke = false
          shapeCorrectedThisStroke = false
          holdAnchorPoint = null
          scheduleTextLongPressCheck()
          return true
        }
        if (hadTextFocus || hadImageFocus) {
          if (hadTextFocus) {
            repository.commitOrClearTextFocus()
          }
          if (hadImageFocus) {
            repository.selectImage(null)
          }
          hitTextIdOnDown = null
          hitTextWasSelectedOnDown = false
          hitImageIdOnDown = null
          hitImageWasSelectedOnDown = false
          suppressStrokeForTextTap = true
          suppressStrokeForImageTap = false
          trackingSingleTextDrag = false
          trackingSingleImageDrag = false
          trackingSingleStroke = false
          shapeCorrectedThisStroke = false
          holdAnchorPoint = null
          return true
        }

        hitTextIdOnDown = null
        hitTextWasSelectedOnDown = false
        hitImageIdOnDown = null
        hitImageWasSelectedOnDown = false
        suppressStrokeForTextTap = false
        suppressStrokeForImageTap = false
        trackingSingleTextDrag = false
        trackingSingleImageDrag = false
        val bufferTopZonePx = maxOf(topBarPullZonePx, currentStatusBarTopPx.toFloat() + 8f * density)
        if (isStatusBarCurrentlyHidden() && startPt.y <= bufferTopZonePx) {
          bufferingTopEdgeSwipe = true
          topEdgeBufferPoints.clear()
          topEdgeBufferPoints.add(startPt)
          trackingSingleStroke = false
          shapeCorrectedThisStroke = false
          holdAnchorPoint = startPt
          return true
        }
        bufferingTopEdgeSwipe = false
        topEdgeBufferPoints.clear()
        trackingSingleStroke = true
        shapeCorrectedThisStroke = false
        holdAnchorPoint = startPt
        repository.startStrokeAtViewPoint(startPt)
        scheduleHoldCheck()
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        if (suppressRemainingGestureUntilUp) return true
        val currentPt = Offset(ev.x, ev.y)
        if (bufferingTopEdgeSwipe) {
          for (h in 0 until ev.historySize) {
            val hx = ev.getHistoricalX(h)
            val hy = ev.getHistoricalY(h)
            if (hx.isFinite() && hy.isFinite()) {
              topEdgeBufferPoints.add(Offset(hx, hy))
            }
          }
          if (currentPt.x.isFinite() && currentPt.y.isFinite()) {
            topEdgeBufferPoints.add(currentPt)
            val dx = currentPt.x - downViewPt.x
            val dy = currentPt.y - downViewPt.y
            val dist = (currentPt - downViewPt).getDistance()
            if (dy >= 16f * density && dy > abs(dx) * 1.15f) {
              cancelSingleStrokeTracking()
              suppressRemainingGestureUntilUp = true
              repository.cancelOrRollbackRecentEdgeStroke()
              return true
            } else if (abs(dx) >= 14f * density || dy < -8f * density || dist >= 40f * density) {
              flushTopEdgeBufferAndStartStroke(currentPt)
              return true
            }
          }
          return true
        }
        if (currentPt.x.isFinite() && currentPt.y.isFinite()) {
          if (!movedPastSlopSinceDown && (currentPt - downViewPt).getDistance() > touchSlopPx) {
            movedPastSlopSinceDown = true
            cancelTextLongPressCheck()
            cancelImageLongPressCheck()
            if (triggeredTextLongPress || triggeredImageLongPress) {
              return true
            }
            val touchedImageId = hitImageIdOnDown
            val touchedTextId = hitTextIdOnDown
            if (
              touchedImageId != null &&
                !trackingSingleImageDrag &&
                ev.pointerCount == 1 &&
                multiTouchTracker.maxPointerCount <= 1 &&
                !multiTouchTracker.chordConsumed
            ) {
              if (hitImageWasSelectedOnDown) {
                trackingSingleImageDrag = true
                prevSingleImageViewPt = downViewPt
                repository.beginSingleFingerImageDrag(touchedImageId, initialPointerView = currentPt)
              } else {
                // Unselected image: dragging with one finger draws using the active tool
                hitImageIdOnDown = null
                hitImageWasSelectedOnDown = false
                suppressStrokeForImageTap = false
                val stateNow = repository.state.value
                if (stateNow.selectedTextId != null || stateNow.editingTextId != null) {
                  repository.commitOrClearTextFocus()
                }
                if (stateNow.selectedImageId != null) {
                  repository.selectImage(null)
                }
                trackingSingleStroke = true
                shapeCorrectedThisStroke = false
                holdAnchorPoint = downViewPt
                repository.startStrokeAtViewPoint(downViewPt)
                scheduleHoldCheck()
              }
            } else if (
              touchedTextId != null &&
                !trackingSingleTextDrag &&
                ev.pointerCount == 1 &&
                multiTouchTracker.maxPointerCount <= 1 &&
                !multiTouchTracker.chordConsumed
            ) {
              if (hitTextWasSelectedOnDown) {
                trackingSingleTextDrag = true
                prevSingleTextViewPt = downViewPt
                repository.beginSingleFingerTextDrag(touchedTextId, initialPointerView = currentPt)
              } else {
                // Unselected text: dragging with one finger draws using the active tool
                hitTextIdOnDown = null
                hitTextWasSelectedOnDown = false
                suppressStrokeForTextTap = false
                val stateNow = repository.state.value
                if (stateNow.selectedTextId != null || stateNow.editingTextId != null) {
                  repository.commitOrClearTextFocus()
                }
                if (stateNow.selectedImageId != null) {
                  repository.selectImage(null)
                }
                trackingSingleStroke = true
                shapeCorrectedThisStroke = false
                holdAnchorPoint = downViewPt
                repository.startStrokeAtViewPoint(downViewPt)
                scheduleHoldCheck()
              }
            } else if (
              (suppressStrokeForTextTap && touchedTextId == null) ||
                (suppressStrokeForImageTap && touchedImageId == null)
            ) {
              // If user touched empty space after focus and dragged past slop, start stroke cleanly
              suppressStrokeForTextTap = false
              suppressStrokeForImageTap = false
            }
          }
          if (triggeredTextLongPress || triggeredImageLongPress) {
            return true
          }
          if (trackingSingleImageDrag) {
            val deltaView = currentPt - prevSingleImageViewPt
            prevSingleImageViewPt = currentPt
            repository.dragSelectedImageByViewDelta(deltaView, pointerView = currentPt)
            return true
          }
          if (trackingSingleTextDrag) {
            val deltaView = currentPt - prevSingleTextViewPt
            prevSingleTextViewPt = currentPt
            repository.dragSelectedTextByViewDelta(deltaView, pointerView = currentPt)
            return true
          }
        }
        if (suppressStrokeForTextTap || suppressStrokeForImageTap) {
          return true
        }
        if (
          !trackingSingleStroke &&
            !shapeCorrectedThisStroke &&
            ev.pointerCount == 1 &&
            multiTouchTracker.maxPointerCount <= 1 &&
            !multiTouchTracker.chordConsumed
        ) {
          val recoverPt = Offset(ev.x, ev.y)
          if (recoverPt.x.isFinite() && recoverPt.y.isFinite()) {
            resetTwoFingerNav()
            trackingSingleStroke = true
            holdAnchorPoint = recoverPt
            if (repository.state.value.activeStroke == null) {
              val seedPt =
                if (movedPastSlopSinceDown && downViewPt.x.isFinite() && downViewPt.y.isFinite()) {
                  downViewPt
                } else {
                  recoverPt
                }
              repository.startStrokeAtViewPoint(seedPt)
            }
            scheduleHoldCheck()
          }
        }
        if (trackingSingleStroke && !shapeCorrectedThisStroke) {
          scratchMovePoints.clear()
          for (h in 0 until ev.historySize) {
            val hx = ev.getHistoricalX(h)
            val hy = ev.getHistoricalY(h)
            if (hx.isFinite() && hy.isFinite()) {
              scratchMovePoints.add(Offset(hx, hy))
            }
          }
          if (currentPt.x.isFinite() && currentPt.y.isFinite()) {
            scratchMovePoints.add(currentPt)
            val anchor = holdAnchorPoint
            if (anchor == null || (currentPt - anchor).getDistance() > holdJitterRadiusPx) {
              holdAnchorPoint = currentPt
              scheduleHoldCheck()
            }
          }
          if (scratchMovePoints.isNotEmpty()) {
            repository.appendViewPoints(scratchMovePoints)
          }
        }
        return true
      }
      MotionEvent.ACTION_UP -> {
        cancelHoldCheck()
        cancelTextLongPressCheck()
        cancelImageLongPressCheck()
        resetTwoFingerNav()
        if (suppressRemainingGestureUntilUp) {
          suppressRemainingGestureUntilUp = false
          cancelSingleStrokeTracking()
          repository.cancelOrRollbackRecentEdgeStroke()
          return true
        }
        if (bufferingTopEdgeSwipe) {
          val endPt = Offset(ev.x, ev.y)
          val finiteEnd = endPt.x.isFinite() && endPt.y.isFinite()
          val dx = if (finiteEnd) endPt.x - downViewPt.x else 0f
          val dy = if (finiteEnd) endPt.y - downViewPt.y else 0f
          if (dy >= 14f * density && dy > abs(dx) * 1.15f) {
            cancelSingleStrokeTracking()
            repository.cancelOrRollbackRecentEdgeStroke()
          } else {
            if (finiteEnd && topEdgeBufferPoints.lastOrNull() != endPt) {
              topEdgeBufferPoints.add(endPt)
            }
            flushTopEdgeBufferAndStartStroke(if (finiteEnd) endPt else downViewPt)
            trackingSingleStroke = false
            repository.finishStroke()
          }
          return true
        }
        if (triggeredTextLongPress || triggeredImageLongPress) {
          triggeredTextLongPress = false
          triggeredImageLongPress = false
          hitTextIdOnDown = null
          hitTextWasSelectedOnDown = false
          hitImageIdOnDown = null
          hitImageWasSelectedOnDown = false
          suppressStrokeForTextTap = false
          suppressStrokeForImageTap = false
          movedPastSlopSinceDown = false
          holdAnchorPoint = null
          shapeCorrectedThisStroke = false
          return true
        }
        if (trackingSingleImageDrag) {
          trackingSingleImageDrag = false
          prevSingleImageViewPt = Offset.Zero
          hitImageIdOnDown = null
          hitImageWasSelectedOnDown = false
          suppressStrokeForImageTap = false
          movedPastSlopSinceDown = false
          holdAnchorPoint = null
          shapeCorrectedThisStroke = false
          repository.endSelectedImageTransform(allowTrashDelete = true)
          return true
        }
        if (trackingSingleTextDrag) {
          trackingSingleTextDrag = false
          prevSingleTextViewPt = Offset.Zero
          hitTextIdOnDown = null
          hitTextWasSelectedOnDown = false
          suppressStrokeForTextTap = false
          movedPastSlopSinceDown = false
          holdAnchorPoint = null
          shapeCorrectedThisStroke = false
          repository.endSelectedTextTransform(allowTrashDelete = true)
          return true
        }
        val tappedCheckbox = hitCheckboxTargetOnDown
        hitCheckboxTargetOnDown = null
        val tappedImageId = hitImageIdOnDown
        val tappedTextId = hitTextIdOnDown
        val wasTapOnCheckbox =
          tappedCheckbox != null &&
            !movedPastSlopSinceDown &&
            multiTouchTracker.maxPointerCount <= 1
        val wasTapOnImage =
          tappedImageId != null &&
            !movedPastSlopSinceDown &&
            multiTouchTracker.maxPointerCount <= 1
        val wasTapOnText =
          tappedTextId != null &&
            !movedPastSlopSinceDown &&
            multiTouchTracker.maxPointerCount <= 1
        hitTextIdOnDown = null
        hitTextWasSelectedOnDown = false
        hitImageIdOnDown = null
        hitImageWasSelectedOnDown = false
        suppressStrokeForTextTap = false
        suppressStrokeForImageTap = false
        movedPastSlopSinceDown = false
        holdAnchorPoint = null
        shapeCorrectedThisStroke = false

        if (wasTapOnCheckbox && tappedCheckbox != null) {
          performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
          repository.toggleTextItemCheckboxLine(tappedCheckbox.first, tappedCheckbox.second)
          return true
        }

        if (wasTapOnImage && tappedImageId != null) {
          repository.selectImage(tappedImageId)
          return true
        }

        if (wasTapOnText) {
          val now = SystemClock.uptimeMillis()
          val doubleTapWindowMs = maxOf(doubleTapTimeoutMs, 300L)
          val isDoubleTap =
            lastTappedTextId == tappedTextId &&
              (now - lastTappedTextTimeMs) <= doubleTapWindowMs &&
              (downViewPt - lastTappedTextViewPt).getDistance() <= touchSlopPx * 4f
          val currentState = repository.state.value
          val tappedItem = currentState.textItems.firstOrNull { it.id == tappedTextId }
          if (isDoubleTap) {
            lastTappedTextId = null
            lastTappedTextTimeMs = 0L
            val cb = onDoubleTapTextItem
            if (cb != null) {
              cb(tappedTextId)
            } else {
              repository.requestTextFocus(tappedTextId)
            }
          } else if (
            currentState.editingTextId == tappedTextId ||
              (tappedItem != null && tappedItem.text.isBlank())
          ) {
            lastTappedTextId = tappedTextId
            lastTappedTextTimeMs = now
            lastTappedTextViewPt = downViewPt
            repository.requestTextFocus(tappedTextId)
          } else {
            lastTappedTextId = tappedTextId
            lastTappedTextTimeMs = now
            lastTappedTextViewPt = downViewPt
            repository.selectText(tappedTextId)
          }
          return true
        }

        if (trackingSingleStroke || repository.state.value.activeStroke != null) {
          trackingSingleStroke = false
          repository.finishStroke()
        }
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        hitCheckboxTargetOnDown = null
        cancelSingleStrokeTracking()
        resetTwoFingerNav(allowTrashDelete = false)
        suppressRemainingGestureUntilUp = false
        repository.cancelOrRollbackRecentEdgeStroke()
        return true
      }
    }
    return super.dispatchTouchEvent(ev)
  }

  private fun computeTwoFingerAngleDeg(x0: Float, y0: Float, x1: Float, y1: Float): Float =
    Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()

  private fun shouldEngageSelectedText(pt0: Offset, pt1: Offset, centroid: Offset): Boolean {
    val stateNow = repository.state.value
    val selectedId = stateNow.selectedTextId ?: return false
    val selectedItem = stateNow.textItems.firstOrNull { it.id == selectedId } ?: return false
    if (
      isTextCoveringViewport(
        item = selectedItem,
        stateNow = stateNow,
        context = context,
        viewW = width.toFloat(),
        viewH = height.toFloat(),
      )
    ) {
      return false
    }
    return isPointNearSelectedTextWorld(
      item = selectedItem,
      worldPt = stateNow.viewToCanvas(centroid),
      context = context,
      zoom = stateNow.renderScale,
      importedFonts = stateNow.importedFonts,
      fallbackFontOption = stateNow.defaultTextFont,
      fallbackCustomFontId = stateNow.defaultCustomFontId,
    ) ||
      isPointNearSelectedTextWorld(
        item = selectedItem,
        worldPt = stateNow.viewToCanvas(pt0),
        context = context,
        zoom = stateNow.renderScale,
        importedFonts = stateNow.importedFonts,
        fallbackFontOption = stateNow.defaultTextFont,
        fallbackCustomFontId = stateNow.defaultCustomFontId,
      ) ||
      isPointNearSelectedTextWorld(
        item = selectedItem,
        worldPt = stateNow.viewToCanvas(pt1),
        context = context,
        zoom = stateNow.renderScale,
        importedFonts = stateNow.importedFonts,
        fallbackFontOption = stateNow.defaultTextFont,
        fallbackCustomFontId = stateNow.defaultCustomFontId,
      )
  }

  private fun shouldEngageSelectedImage(pt0: Offset, pt1: Offset, centroid: Offset): Boolean {
    val stateNow = repository.state.value
    val selectedId = stateNow.selectedImageId ?: return false
    val selectedItem = stateNow.imageItems.firstOrNull { it.id == selectedId } ?: return false
    if (
      isImageCoveringViewport(
        item = selectedItem,
        stateNow = stateNow,
        viewW = width.toFloat(),
        viewH = height.toFloat(),
      )
    ) {
      return false
    }
    val padWorld = (22f / stateNow.renderScale.coerceAtLeast(0.05f)).coerceAtLeast(16f)
    return selectedItem.containsPoint(stateNow.viewToCanvas(centroid), hitPaddingWorld = padWorld) ||
      selectedItem.containsPoint(stateNow.viewToCanvas(pt0), hitPaddingWorld = padWorld) ||
      selectedItem.containsPoint(stateNow.viewToCanvas(pt1), hitPaddingWorld = padWorld)
  }

  private fun handleTwoFingerTransform(ev: MotionEvent) {
    when (ev.actionMasked) {
      MotionEvent.ACTION_POINTER_DOWN -> {
        navPointerId0 = ev.getPointerId(0)
        navPointerId1 = ev.getPointerId(1)
        val x0 = ev.getX(0)
        val y0 = ev.getY(0)
        val x1 = ev.getX(1)
        val y1 = ev.getY(1)
        if (!x0.isFinite() || !y0.isFinite() || !x1.isFinite() || !y1.isFinite()) return
        val pt0 = Offset(x0, y0)
        val pt1 = Offset(x1, y1)
        val centroid = Offset((x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        startNavCentroid = centroid
        prevNavCentroid = centroid
        prevNavSpan = hypot(x1 - x0, y1 - y0)
        prevNavAngleDeg = computeTwoFingerAngleDeg(x0, y0, x1, y1)
        trackingTwoFingerNav = true
        trackingTwoFingerImage = shouldEngageSelectedImage(pt0, pt1, centroid)
        trackingTwoFingerText = !trackingTwoFingerImage && shouldEngageSelectedText(pt0, pt1, centroid)
        twoFingerTextMovedPastSlop = false
        twoFingerImageMovedPastSlop = false
        when {
          trackingTwoFingerImage -> repository.beginSelectedImageTransform()
          trackingTwoFingerText -> repository.beginSelectedTextTransform()
          else -> onUserActivity()
        }
      }
      MotionEvent.ACTION_MOVE -> {
        val idx0 = ev.findPointerIndex(navPointerId0).takeIf { it >= 0 } ?: 0
        val rawIdx1 = ev.findPointerIndex(navPointerId1).takeIf { it >= 0 } ?: 1
        val idx1 = if (rawIdx1 == idx0) (if (idx0 == 0) 1 else 0) else rawIdx1
        val x0 = ev.getX(idx0)
        val y0 = ev.getY(idx0)
        val x1 = ev.getX(idx1)
        val y1 = ev.getY(idx1)
        if (!x0.isFinite() || !y0.isFinite() || !x1.isFinite() || !y1.isFinite()) return
        val pt0 = Offset(x0, y0)
        val pt1 = Offset(x1, y1)
        val centroid = Offset((x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        val span = hypot(x1 - x0, y1 - y0)
        val angleDeg = computeTwoFingerAngleDeg(x0, y0, x1, y1)
        if (!centroid.x.isFinite() || !centroid.y.isFinite() || !span.isFinite()) return
        if (!trackingTwoFingerNav) {
          navPointerId0 = ev.getPointerId(idx0)
          navPointerId1 = ev.getPointerId(idx1)
          startNavCentroid = centroid
          prevNavCentroid = centroid
          prevNavSpan = span
          prevNavAngleDeg = angleDeg
          trackingTwoFingerNav = true
          trackingTwoFingerImage = shouldEngageSelectedImage(pt0, pt1, centroid)
          trackingTwoFingerText = !trackingTwoFingerImage && shouldEngageSelectedText(pt0, pt1, centroid)
          twoFingerTextMovedPastSlop = false
          twoFingerImageMovedPastSlop = false
          if (trackingTwoFingerImage) {
            repository.beginSelectedImageTransform()
          } else if (trackingTwoFingerText) {
            repository.beginSelectedTextTransform()
          }
          return
        }
        val panDelta = centroid - prevNavCentroid
        val zoomFactor =
          if (prevNavSpan > 8f && span > 8f) {
            (span / prevNavSpan).coerceIn(0.6f, 1.6f)
          } else {
            1f
          }
        if (trackingTwoFingerImage) {
          if (!twoFingerImageMovedPastSlop && (centroid - startNavCentroid).getDistance() > touchSlopPx) {
            twoFingerImageMovedPastSlop = true
          }
          var rotDelta = angleDeg - prevNavAngleDeg
          while (rotDelta > 180f) rotDelta -= 360f
          while (rotDelta < -180f) rotDelta += 360f
          if (abs(rotDelta) > 45f) rotDelta = 0f
          if (panDelta != Offset.Zero || zoomFactor != 1f || abs(rotDelta) > 0.01f) {
            repository.transformSelectedImage(
              panDeltaView = panDelta,
              scaleFactor = zoomFactor,
              rotationDeltaDeg = rotDelta,
              pointerView = centroid,
              markDragging = twoFingerImageMovedPastSlop,
            )
          }
          prevNavAngleDeg = angleDeg
        } else if (trackingTwoFingerText) {
          if (!twoFingerTextMovedPastSlop && (centroid - startNavCentroid).getDistance() > touchSlopPx) {
            twoFingerTextMovedPastSlop = true
          }
          var rotDelta = angleDeg - prevNavAngleDeg
          while (rotDelta > 180f) rotDelta -= 360f
          while (rotDelta < -180f) rotDelta += 360f
          if (abs(rotDelta) > 45f) rotDelta = 0f
          if (panDelta != Offset.Zero || zoomFactor != 1f || abs(rotDelta) > 0.01f) {
            repository.transformSelectedText(
              panDeltaView = panDelta,
              scaleFactor = zoomFactor,
              rotationDeltaDeg = rotDelta,
              pointerView = centroid,
              markDragging = twoFingerTextMovedPastSlop,
            )
          }
          prevNavAngleDeg = angleDeg
        } else if (panDelta != Offset.Zero || zoomFactor != 1f) {
          // 2-finger pan/zoom runs without gesture animations, ripples, or HUD banners
          onUserActivity()
          repository.applyTwoFingerTransform(
            panDelta = panDelta,
            zoomFactor = zoomFactor,
            focalViewPoint = centroid,
          )
        }
        prevNavCentroid = centroid
        if (span > 8f || prevNavSpan <= 8f) {
          prevNavSpan = span
        }
      }
      MotionEvent.ACTION_POINTER_UP,
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        resetTwoFingerNav(allowTrashDelete = ev.actionMasked != MotionEvent.ACTION_CANCEL)
      }
    }
  }
}

internal fun isImageCoveringViewport(
  item: FreeCanvasImageItem,
  stateNow: FreeCanvasUiState,
  viewW: Float,
  viewH: Float,
): Boolean {
  if (viewW <= 0f || viewH <= 0f) return false
  val corners =
    arrayOf(
      Offset(0f, 0f),
      Offset(viewW, 0f),
      Offset(viewW, viewH),
      Offset(0f, viewH),
    )
  return corners.all { screenPt ->
    item.containsPoint(stateNow.viewToCanvas(screenPt), hitPaddingWorld = 0f)
  }
}

internal fun isTextCoveringViewport(
  item: FreeCanvasTextItem,
  stateNow: FreeCanvasUiState,
  context: Context,
  viewW: Float,
  viewH: Float,
): Boolean {
  if (viewW <= 0f || viewH <= 0f) return false
  val box =
    measureTextItemWorldBox(
      item = item,
      context = context,
      importedFonts = stateNow.importedFonts,
      fallbackFontOption = stateNow.defaultTextFont,
      fallbackCustomFontId = stateNow.defaultCustomFontId,
    )
  val halfW = box.totalWidthWorld * 0.5f
  val halfH = box.totalHeightWorld * 0.5f
  val corners =
    arrayOf(
      Offset(0f, 0f),
      Offset(viewW, 0f),
      Offset(viewW, viewH),
      Offset(0f, viewH),
    )
  return corners.all { screenPt ->
    val local = worldPointToLocalTextSpace(item, stateNow.viewToCanvas(screenPt))
    abs(local.x) <= halfW && abs(local.y) <= halfH
  }
}
