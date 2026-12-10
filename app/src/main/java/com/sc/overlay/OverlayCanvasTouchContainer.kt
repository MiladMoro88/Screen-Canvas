package com.sc.overlay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.ui.geometry.Offset
import com.sc.drawing.DrawingRepository
import com.sc.drawing.GestureAction

internal class OverlayCanvasContainer(
  context: Context,
  private val repository: DrawingRepository,
  private val onCanvasTouchDown: () -> Unit,
  private val onGestureAction: (MultiTouchAsyncGesture) -> Unit,
) : FrameLayout(context) {

  init {
    isHapticFeedbackEnabled = true
  }

  private val multiTouchTracker =
    MultiTouchGestureTracker(
      pinchThresholdPx = 28f * context.resources.displayMetrics.density,
      onAsyncAction = { gesture ->
        cancelSingleStrokeTracking()
        onGestureAction(gesture)
      },
    )
  private val holdJitterRadiusPx = 10f * context.resources.displayMetrics.density
  private val holdHandler = Handler(Looper.getMainLooper())

  private var trackingSingleStroke = false
  private var shapeCorrectedThisStroke = false
  private var holdAnchorPoint: Offset? = null
  private val scratchMovePoints = ArrayList<Offset>(16)

  private val holdRefineRunnable = Runnable {
    if (
      trackingSingleStroke &&
        !shapeCorrectedThisStroke &&
        !repository.state.value.isScreenInteractable
    ) {
      if (repository.refineActiveStroke()) {
        shapeCorrectedThisStroke = true
      }
    }
  }

  private fun scheduleHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
    holdHandler.postDelayed(holdRefineRunnable, SHAPE_CORRECTION_HOLD_MS)
  }

  private fun cancelHoldCheck() {
    holdHandler.removeCallbacks(holdRefineRunnable)
  }

  private fun cancelSingleStrokeTracking() {
    cancelHoldCheck()
    trackingSingleStroke = false
    shapeCorrectedThisStroke = false
    holdAnchorPoint = null
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    cancelSingleStrokeTracking()
    multiTouchTracker.reset()
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
      onCanvasTouchDown()
    }

    if (repository.state.value.isScreenInteractable) {
      cancelSingleStrokeTracking()
      multiTouchTracker.reset()
      return false
    }

    val mtResult =
      multiTouchTracker.onMotionEvent(
        ev = ev,
        bindings = repository.state.value.gestureBindings,
        detectPinch = true,
      )
    if (mtResult.action != GestureAction.NONE) {
      cancelSingleStrokeTracking()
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

    if (ev.pointerCount >= 2 || mtResult.consumedChord) {
      cancelSingleStrokeTracking()
      repository.cancelActiveStroke()
      return true
    }

    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        runCatching { requestUnbufferedDispatch(ev) }
        val startPt = Offset(ev.x, ev.y)
        trackingSingleStroke = true
        shapeCorrectedThisStroke = false
        holdAnchorPoint = startPt
        repository.startStroke(startPt)
        scheduleHoldCheck()
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        if (trackingSingleStroke && !shapeCorrectedThisStroke) {
          scratchMovePoints.clear()
          for (h in 0 until ev.historySize) {
            scratchMovePoints.add(Offset(ev.getHistoricalX(h), ev.getHistoricalY(h)))
          }
          val currentPt = Offset(ev.x, ev.y)
          scratchMovePoints.add(currentPt)
          repository.appendPoints(scratchMovePoints)

          val anchor = holdAnchorPoint
          if (anchor == null || (currentPt - anchor).getDistance() > holdJitterRadiusPx) {
            holdAnchorPoint = currentPt
            scheduleHoldCheck()
          }
        }
        return true
      }
      MotionEvent.ACTION_UP -> {
        cancelHoldCheck()
        holdAnchorPoint = null
        shapeCorrectedThisStroke = false
        if (trackingSingleStroke) {
          trackingSingleStroke = false
          repository.finishStroke()
        }
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        cancelHoldCheck()
        holdAnchorPoint = null
        shapeCorrectedThisStroke = false
        trackingSingleStroke = false
        repository.cancelActiveStroke()
        return true
      }
    }
    return super.dispatchTouchEvent(ev)
  }
}
