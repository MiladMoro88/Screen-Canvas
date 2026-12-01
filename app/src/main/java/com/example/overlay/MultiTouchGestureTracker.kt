package com.example.overlay

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.example.drawing.GestureAction
import com.example.drawing.GestureDefaults
import com.example.drawing.GestureFeedbackKind
import com.example.drawing.GestureTrigger
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

internal data class MultiTouchSyncResult(
  val action: GestureAction = GestureAction.NONE,
  val consumedChord: Boolean = false,
  val kind: GestureFeedbackKind = GestureFeedbackKind.TAP_CHORD,
  val fingerPositions: List<Offset> = emptyList(),
  val tapCount: Int = 1,
  val swipeDeltaY: Float = 0f,
  val swipeDeltaX: Float = 0f,
)

internal data class MultiTouchAsyncGesture(
  val action: GestureAction,
  val kind: GestureFeedbackKind,
  val fingerPositions: List<Offset>,
  val tapCount: Int = 1,
  val swipeDeltaY: Float = 0f,
  val swipeDeltaX: Float = 0f,
)

internal class MultiTouchGestureTracker(
  private val pinchThresholdPx: Float,
  private val swipeThresholdPx: Float = pinchThresholdPx * 1.15f,
  private val tapSlopPx: Float = pinchThresholdPx * 0.7f,
  private val onAsyncAction: (MultiTouchAsyncGesture) -> Unit = {},
) {
  companion object {
    const val HOLD_DURATION_MS = 750L
    const val MULTI_TAP_TIMEOUT_MS = 280L
  }

  private val handler = Handler(Looper.getMainLooper())

  private var currentBindings: Map<GestureTrigger, GestureAction> = GestureDefaults.defaultBindings

  var pinchTracking: Boolean = false
    private set
  var pinchTriggered: Boolean = false
    private set
  var chordConsumed: Boolean = false
    private set
  var maxPointerCount: Int = 0
    private set

  private var chordMovedBeyondTapSlop: Boolean = false
  private var singleTouchMovedSinceDown: Boolean = false
  private var chordHoldExpired: Boolean = false
  private var activeHoldFingerCount: Int = 0
  private var activeHoldTapPrefixCount: Int = 0
  private var activeHoldFingerPositions: List<Offset> = emptyList()
  private var latestMaxChordPositions: List<Offset> = emptyList()

  private var initialPinchSpan: Float = 0f
  private var pointerId0: Int = -1
  private var pointerId1: Int = -1
  private var initialX0: Float = 0f
  private var initialX1: Float = 0f
  private var initialY0: Float = 0f
  private var initialY1: Float = 0f
  private var initialMidX: Float = 0f
  private var initialMidY: Float = 0f

  private val pointerInitialX = HashMap<Int, Float>(6)
  private val pointerInitialY = HashMap<Int, Float>(6)
  private val chordStartX = HashMap<Int, Float>(6)
  private val chordStartY = HashMap<Int, Float>(6)

  private var pendingTapFingerCount: Int = 0
  private var pendingTapCount: Int = 0
  private var pendingTapFingerPositions: List<Offset> = emptyList()

  private val holdRunnable = Runnable {
    val fingers = activeHoldFingerCount
    val prefixCount = activeHoldTapPrefixCount
    val holdPositions = activeHoldFingerPositions
    if (fingers in 2..4 && !chordConsumed && !chordMovedBeyondTapSlop) {
      chordHoldExpired = true
      clearPendingMultiTap()
      val trigger = holdTriggerFor(fingers, prefixCount)
      val action = trigger?.let { currentBindings[it] } ?: GestureAction.NONE
      if (action != GestureAction.NONE) {
        chordConsumed = true
        onAsyncAction(
          MultiTouchAsyncGesture(
            action = action,
            kind = GestureFeedbackKind.HOLD_CHORD,
            fingerPositions = holdPositions,
            tapCount = prefixCount + 1,
          )
        )
      }
    }
  }

  private val pendingTapTimeoutRunnable = Runnable {
    val fingers = pendingTapFingerCount
    val count = pendingTapCount
    val positions = pendingTapFingerPositions
    clearPendingMultiTap()
    if (maxPointerCount == 1 && singleTouchMovedSinceDown) {
      return@Runnable
    }
    if (fingers in 2..4 && count > 0) {
      val action = resolveTimedTapAction(fingers, count)
      if (action != GestureAction.NONE) {
        onAsyncAction(
          MultiTouchAsyncGesture(
            action = action,
            kind = GestureFeedbackKind.TAP_CHORD,
            fingerPositions = positions,
            tapCount = count,
          )
        )
      }
    }
  }

  fun reset() {
    cancelHoldTimer()
    clearPendingMultiTap()
    resetChordState()
  }

  private fun resetChordState() {
    cancelHoldTimer()
    pinchTracking = false
    pinchTriggered = false
    chordConsumed = false
    maxPointerCount = 0
    chordMovedBeyondTapSlop = false
    singleTouchMovedSinceDown = false
    chordHoldExpired = false
    activeHoldFingerCount = 0
    activeHoldTapPrefixCount = 0
    activeHoldFingerPositions = emptyList()
    latestMaxChordPositions = emptyList()
    initialPinchSpan = 0f
    pointerId0 = -1
    pointerId1 = -1
    initialX0 = 0f
    initialX1 = 0f
    initialY0 = 0f
    initialY1 = 0f
    initialMidX = 0f
    initialMidY = 0f
    pointerInitialX.clear()
    pointerInitialY.clear()
    chordStartX.clear()
    chordStartY.clear()
  }

  private fun cancelHoldTimer() {
    handler.removeCallbacks(holdRunnable)
  }

  private fun scheduleHoldTimer(fingerCount: Int, positions: List<Offset>) {
    cancelHoldTimer()
    if (fingerCount in 2..4 && !chordConsumed && !chordMovedBeyondTapSlop && !chordHoldExpired) {
      activeHoldFingerCount = fingerCount
      activeHoldTapPrefixCount =
        if (pendingTapFingerCount == fingerCount) pendingTapCount else 0
      activeHoldFingerPositions = positions
      handler.postDelayed(holdRunnable, HOLD_DURATION_MS)
    }
  }

  private fun clearPendingMultiTap() {
    handler.removeCallbacks(pendingTapTimeoutRunnable)
    pendingTapFingerCount = 0
    pendingTapCount = 0
    pendingTapFingerPositions = emptyList()
  }

  fun onMotionEvent(
    ev: MotionEvent,
    bindings: Map<GestureTrigger, GestureAction> = GestureDefaults.defaultBindings,
    detectPinch: Boolean = true,
  ): MultiTouchSyncResult {
    currentBindings = bindings
    val actionMasked = ev.actionMasked

    if (actionMasked == MotionEvent.ACTION_DOWN) {
      resetChordState()
      maxPointerCount = 1
      recordAllPointerPositions(ev)
      latestMaxChordPositions = snapshotPositions(ev)
      return MultiTouchSyncResult()
    }

    if (actionMasked == MotionEvent.ACTION_CANCEL) {
      resetChordState()
      clearPendingMultiTap()
      return MultiTouchSyncResult()
    }

    if (actionMasked == MotionEvent.ACTION_UP) {
      val wasMultiTouch = maxPointerCount >= 2
      val peakFingers = maxPointerCount
      val alreadyConsumed = chordConsumed
      val holdExpired = chordHoldExpired
      val movedBeyondSlop = chordMovedBeyondTapSlop
      val capturedPositions = latestMaxChordPositions
      resetChordState()

      if (wasMultiTouch && !alreadyConsumed && !holdExpired && !movedBeyondSlop && peakFingers in 2..4) {
        val tapResult = handleTapUp(peakFingers, capturedPositions)
        return MultiTouchSyncResult(
          action = tapResult.first,
          consumedChord = true,
          kind = GestureFeedbackKind.TAP_CHORD,
          fingerPositions = capturedPositions,
          tapCount = tapResult.second,
        )
      }
      if (!wasMultiTouch) {
        clearPendingMultiTap()
      }
      return MultiTouchSyncResult(consumedChord = wasMultiTouch)
    }

    maxPointerCount = max(maxPointerCount, ev.pointerCount)
    if (ev.pointerCount >= maxPointerCount) {
      latestMaxChordPositions = snapshotPositions(ev)
    }

    if (actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
      recordAllPointerPositions(ev)
      snapshotChordStarts(ev)
      val currentPositions = snapshotPositions(ev)
      latestMaxChordPositions = currentPositions
      if (pendingTapFingerCount != 0 && maxPointerCount > pendingTapFingerCount) {
        clearPendingMultiTap()
      } else if (
        pendingTapCount > 0 &&
          ev.pointerCount == pendingTapFingerCount &&
          maxPointerCount == pendingTapFingerCount
      ) {
        // Pause tap-completion timeout while the next chord is being held so a double/triple
        // tap-and-hold doesn't prematurely resolve into a prior tap before HOLD_DURATION_MS.
        handler.removeCallbacks(pendingTapTimeoutRunnable)
      }
      if (maxPointerCount >= 3) {
        pinchTracking = false
      }
      if (ev.pointerCount in 2..4 && !chordConsumed && !chordMovedBeyondTapSlop) {
        scheduleHoldTimer(ev.pointerCount, currentPositions)
      } else {
        cancelHoldTimer()
      }
    } else if (actionMasked == MotionEvent.ACTION_POINTER_UP) {
      cancelHoldTimer()
      if (maxPointerCount >= 3) {
        pinchTracking = false
      }
      return MultiTouchSyncResult(consumedChord = maxPointerCount >= 2)
    }

    // Track tap slop for stationary Hold and Tap/Double/Triple Tap gestures
    if (actionMasked == MotionEvent.ACTION_MOVE) {
      if (maxPointerCount == 1 && !singleTouchMovedSinceDown && ev.pointerCount == 1) {
        val id = ev.getPointerId(0)
        val ix = pointerInitialX[id]
        val iy = pointerInitialY[id]
        if (ix != null && iy != null && hypot(ev.getX(0) - ix, ev.getY(0) - iy) > tapSlopPx * 0.35f) {
          singleTouchMovedSinceDown = true
          clearPendingMultiTap()
        }
      }
      if (ev.pointerCount == activeHoldFingerCount && !chordHoldExpired) {
        activeHoldFingerPositions = snapshotPositions(ev)
      }
      if (!chordMovedBeyondTapSlop && hasAnyPointerMovedBeyondSlop(ev)) {
        chordMovedBeyondTapSlop = true
        cancelHoldTimer()
        clearPendingMultiTap()
      }
    }

    if (chordConsumed) {
      return MultiTouchSyncResult(consumedChord = maxPointerCount >= 2)
    }

    if (ev.pointerCount == 2 && maxPointerCount == 2) {
      when (actionMasked) {
        MotionEvent.ACTION_POINTER_DOWN -> {
          if (!pinchTriggered) {
            pointerId0 = ev.getPointerId(0)
            pointerId1 = ev.getPointerId(1)
            val x0 = ev.getX(0)
            val y0 = ev.getY(0)
            val x1 = ev.getX(1)
            val y1 = ev.getY(1)
            initialX0 = x0
            initialX1 = x1
            initialY0 = y0
            initialY1 = y1
            initialMidX = (x0 + x1) * 0.5f
            initialMidY = (y0 + y1) * 0.5f
            initialPinchSpan = hypot(x1 - x0, y1 - y0)
            pinchTracking = true
          }
        }
        MotionEvent.ACTION_MOVE -> {
          if (pinchTracking && !pinchTriggered) {
            val idx0 = ev.findPointerIndex(pointerId0).takeIf { it >= 0 } ?: 0
            val rawIdx1 = ev.findPointerIndex(pointerId1).takeIf { it >= 0 } ?: 1
            val idx1 = if (rawIdx1 == idx0) (if (idx0 == 0) 1 else 0) else rawIdx1
            val x0 = ev.getX(idx0)
            val y0 = ev.getY(idx0)
            val x1 = ev.getX(idx1)
            val y1 = ev.getY(idx1)
            val fingerPts = listOf(Offset(x0, y0), Offset(x1, y1))
            val span = hypot(x1 - x0, y1 - y0)
            val spanDelta = span - initialPinchSpan
            val absSpanDelta = abs(spanDelta)

            val dx0 = x0 - initialX0
            val dx1 = x1 - initialX1
            val dy0 = y0 - initialY0
            val dy1 = y1 - initialY1
            val sameVerticalDirection = (dy0 > 0f && dy1 > 0f) || (dy0 < 0f && dy1 < 0f)
            val sameHorizontalDirection = (dx0 > 0f && dx1 > 0f) || (dx0 < 0f && dx1 < 0f)
            val midDx = ((x0 + x1) * 0.5f) - initialMidX
            val midDy = ((y0 + y1) * 0.5f) - initialMidY
            val absMidDy = abs(midDy)
            val absMidDx = abs(midDx)

            val pinchInAction =
              currentBindings[GestureTrigger.TWO_FINGER_PINCH_IN] ?: GestureAction.NONE
            val pinchOutAction =
              currentBindings[GestureTrigger.TWO_FINGER_PINCH_OUT] ?: GestureAction.NONE

            if (detectPinch && spanDelta <= -pinchThresholdPx && pinchInAction != GestureAction.NONE) {
              pinchTriggered = true
              chordConsumed = true
              cancelHoldTimer()
              clearPendingMultiTap()
              return MultiTouchSyncResult(
                action = pinchInAction,
                consumedChord = true,
                kind = GestureFeedbackKind.PINCH_IN,
                fingerPositions = fingerPts,
              )
            } else if (detectPinch && spanDelta >= pinchThresholdPx && pinchOutAction != GestureAction.NONE) {
              pinchTriggered = true
              chordConsumed = true
              cancelHoldTimer()
              clearPendingMultiTap()
              return MultiTouchSyncResult(
                action = pinchOutAction,
                consumedChord = true,
                kind = GestureFeedbackKind.PINCH_OUT,
                fingerPositions = fingerPts,
              )
            } else if (
              sameVerticalDirection &&
                absMidDy >= swipeThresholdPx &&
                absMidDy > absMidDx * 1.2f &&
                absSpanDelta < pinchThresholdPx &&
                absMidDy > absSpanDelta * 1.35f
            ) {
              val swipeTrigger =
                if (midDy < 0f) GestureTrigger.TWO_FINGER_SWIPE_UP
                else GestureTrigger.TWO_FINGER_SWIPE_DOWN
              val swipeAction = actionFor(swipeTrigger)
              if (swipeAction != GestureAction.NONE) {
                pinchTriggered = true
                chordConsumed = true
                cancelHoldTimer()
                clearPendingMultiTap()
                return MultiTouchSyncResult(
                  action = swipeAction,
                  consumedChord = true,
                  kind = GestureFeedbackKind.SWIPE_VERTICAL,
                  fingerPositions = fingerPts,
                  swipeDeltaY = midDy,
                )
              }
            } else if (
              sameHorizontalDirection &&
                absMidDx >= swipeThresholdPx &&
                absMidDx > absMidDy * 1.25f &&
                absSpanDelta < pinchThresholdPx &&
                absMidDx > absSpanDelta * 1.35f
            ) {
              val swipeTrigger =
                if (midDx < 0f) GestureTrigger.TWO_FINGER_SWIPE_LEFT
                else GestureTrigger.TWO_FINGER_SWIPE_RIGHT
              val swipeAction = actionFor(swipeTrigger)
              if (swipeAction != GestureAction.NONE) {
                pinchTriggered = true
                chordConsumed = true
                cancelHoldTimer()
                clearPendingMultiTap()
                return MultiTouchSyncResult(
                  action = swipeAction,
                  consumedChord = true,
                  kind = GestureFeedbackKind.SWIPE_HORIZONTAL,
                  fingerPositions = fingerPts,
                  swipeDeltaX = midDx,
                )
              }
            }
          }
        }
      }
      return MultiTouchSyncResult(consumedChord = true)
    }

    if (
      actionMasked == MotionEvent.ACTION_MOVE &&
        ev.pointerCount in 3..4 &&
        ev.pointerCount == maxPointerCount
    ) {
      val swipeResult = detectMultiFingerSwipe(ev)
      if (swipeResult != null) {
        chordConsumed = true
        cancelHoldTimer()
        clearPendingMultiTap()
        return swipeResult
      }
    }

    if (!detectPinch) {
      pinchTracking = false
    }

    return MultiTouchSyncResult(consumedChord = maxPointerCount >= 2)
  }

  private fun detectMultiFingerSwipe(ev: MotionEvent): MultiTouchSyncResult? {
    val count = ev.pointerCount
    if (count !in 3..4) return null
    var sumDx = 0f
    var sumDy = 0f
    var posXCount = 0
    var negXCount = 0
    var posYCount = 0
    var negYCount = 0
    for (i in 0 until count) {
      val id = ev.getPointerId(i)
      val sx = chordStartX[id] ?: pointerInitialX[id] ?: return null
      val sy = chordStartY[id] ?: pointerInitialY[id] ?: return null
      val dx = ev.getX(i) - sx
      val dy = ev.getY(i) - sy
      sumDx += dx
      sumDy += dy
      if (dx > 0f) posXCount++ else if (dx < 0f) negXCount++
      if (dy > 0f) posYCount++ else if (dy < 0f) negYCount++
    }
    val meanDx = sumDx / count
    val meanDy = sumDy / count
    val absMeanDx = abs(meanDx)
    val absMeanDy = abs(meanDy)

    val allSameX = posXCount == count || negXCount == count
    val allSameY = posYCount == count || negYCount == count

    if (allSameX && absMeanDx >= swipeThresholdPx && absMeanDx > absMeanDy * 1.25f) {
      val trigger =
        when {
          count == 3 && meanDx < 0f -> GestureTrigger.THREE_FINGER_SWIPE_LEFT
          count == 3 -> GestureTrigger.THREE_FINGER_SWIPE_RIGHT
          meanDx < 0f -> GestureTrigger.FOUR_FINGER_SWIPE_LEFT
          else -> GestureTrigger.FOUR_FINGER_SWIPE_RIGHT
        }
      val action = actionFor(trigger)
      if (action != GestureAction.NONE) {
        return MultiTouchSyncResult(
          action = action,
          consumedChord = true,
          kind = GestureFeedbackKind.SWIPE_HORIZONTAL,
          fingerPositions = snapshotPositions(ev),
          swipeDeltaX = meanDx,
        )
      }
    }

    if (allSameY && absMeanDy >= swipeThresholdPx && absMeanDy > absMeanDx * 1.25f) {
      val trigger =
        when {
          count == 3 && meanDy < 0f -> GestureTrigger.THREE_FINGER_SWIPE_UP
          count == 3 -> GestureTrigger.THREE_FINGER_SWIPE_DOWN
          meanDy < 0f -> GestureTrigger.FOUR_FINGER_SWIPE_UP
          else -> GestureTrigger.FOUR_FINGER_SWIPE_DOWN
        }
      val action = actionFor(trigger)
      if (action != GestureAction.NONE) {
        return MultiTouchSyncResult(
          action = action,
          consumedChord = true,
          kind = GestureFeedbackKind.SWIPE_VERTICAL,
          fingerPositions = snapshotPositions(ev),
          swipeDeltaY = meanDy,
        )
      }
    }
    return null
  }

  private fun snapshotChordStarts(ev: MotionEvent) {
    chordStartX.clear()
    chordStartY.clear()
    for (i in 0 until ev.pointerCount) {
      val id = ev.getPointerId(i)
      chordStartX[id] = ev.getX(i)
      chordStartY[id] = ev.getY(i)
    }
  }

  private fun snapshotPositions(ev: MotionEvent): List<Offset> =
    List(ev.pointerCount) { idx -> Offset(ev.getX(idx), ev.getY(idx)) }

  private fun recordAllPointerPositions(ev: MotionEvent) {
    for (i in 0 until ev.pointerCount) {
      val id = ev.getPointerId(i)
      if (!pointerInitialX.containsKey(id)) {
        pointerInitialX[id] = ev.getX(i)
        pointerInitialY[id] = ev.getY(i)
      }
    }
  }

  private fun hasAnyPointerMovedBeyondSlop(ev: MotionEvent): Boolean {
    for (i in 0 until ev.pointerCount) {
      val id = ev.getPointerId(i)
      val ix = pointerInitialX[id] ?: continue
      val iy = pointerInitialY[id] ?: continue
      if (hypot(ev.getX(i) - ix, ev.getY(i) - iy) > tapSlopPx) {
        return true
      }
    }
    return false
  }

  private fun handleTapUp(
    fingerCount: Int,
    positions: List<Offset>,
  ): Pair<GestureAction, Int> {
    val tapAction = actionFor(tapTriggerFor(fingerCount))
    val doubleAction = actionFor(doubleTapTriggerFor(fingerCount))
    val tripleAction = actionFor(tripleTapTriggerFor(fingerCount))
    val doubleTapHoldAction = actionFor(doubleTapHoldTriggerFor(fingerCount))
    val tripleTapHoldAction = actionFor(tripleTapHoldTriggerFor(fingerCount))

    if (tapAction == GestureAction.NONE &&
      doubleAction == GestureAction.NONE &&
      tripleAction == GestureAction.NONE &&
      doubleTapHoldAction == GestureAction.NONE &&
      tripleTapHoldAction == GestureAction.NONE
    ) {
      clearPendingMultiTap()
      return GestureAction.NONE to 1
    }

    if (pendingTapFingerCount != fingerCount) {
      clearPendingMultiTap()
    }

    val nextCount = pendingTapCount + 1
    if (nextCount == 1) {
      val needsWaitForNextChord =
        doubleAction != GestureAction.NONE ||
          tripleAction != GestureAction.NONE ||
          doubleTapHoldAction != GestureAction.NONE ||
          tripleTapHoldAction != GestureAction.NONE
      if (!needsWaitForNextChord) {
        clearPendingMultiTap()
        return tapAction to 1
      }
      pendingTapFingerCount = fingerCount
      pendingTapCount = 1
      pendingTapFingerPositions = positions
      handler.removeCallbacks(pendingTapTimeoutRunnable)
      handler.postDelayed(pendingTapTimeoutRunnable, MULTI_TAP_TIMEOUT_MS)
      return GestureAction.NONE to 1
    }

    if (nextCount == 2) {
      val needsWaitForThirdChord =
        tripleAction != GestureAction.NONE || tripleTapHoldAction != GestureAction.NONE
      if (!needsWaitForThirdChord) {
        clearPendingMultiTap()
        return doubleAction to 2
      }
      pendingTapFingerCount = fingerCount
      pendingTapCount = 2
      pendingTapFingerPositions = positions
      handler.removeCallbacks(pendingTapTimeoutRunnable)
      handler.postDelayed(pendingTapTimeoutRunnable, MULTI_TAP_TIMEOUT_MS)
      return GestureAction.NONE to 2
    }

    // 3rd tap (or more)
    clearPendingMultiTap()
    val resolved = if (tripleAction != GestureAction.NONE) tripleAction else GestureAction.NONE
    return resolved to 3
  }

  private fun resolveTimedTapAction(fingerCount: Int, tapCount: Int): GestureAction {
    return when (tapCount) {
      1 -> actionFor(tapTriggerFor(fingerCount))
      2 -> actionFor(doubleTapTriggerFor(fingerCount))
      else -> actionFor(tripleTapTriggerFor(fingerCount))
    }
  }

  private fun actionFor(trigger: GestureTrigger?): GestureAction {
    if (trigger == null) return GestureAction.NONE
    return currentBindings[trigger] ?: GestureAction.NONE
  }

  private fun tapTriggerFor(fingerCount: Int): GestureTrigger? =
    when (fingerCount) {
      2 -> GestureTrigger.TWO_FINGER_TAP
      3 -> GestureTrigger.THREE_FINGER_TAP
      4 -> GestureTrigger.FOUR_FINGER_TAP
      else -> null
    }

  private fun doubleTapTriggerFor(fingerCount: Int): GestureTrigger? =
    when (fingerCount) {
      2 -> GestureTrigger.TWO_FINGER_DOUBLE_TAP
      3 -> GestureTrigger.THREE_FINGER_DOUBLE_TAP
      4 -> GestureTrigger.FOUR_FINGER_DOUBLE_TAP
      else -> null
    }

  private fun tripleTapTriggerFor(fingerCount: Int): GestureTrigger? =
    when (fingerCount) {
      2 -> GestureTrigger.TWO_FINGER_TRIPLE_TAP
      3 -> GestureTrigger.THREE_FINGER_TRIPLE_TAP
      4 -> GestureTrigger.FOUR_FINGER_TRIPLE_TAP
      else -> null
    }

  private fun holdTriggerFor(fingerCount: Int, tapPrefixCount: Int = 0): GestureTrigger? =
    when (tapPrefixCount) {
      0 ->
        when (fingerCount) {
          2 -> GestureTrigger.TWO_FINGER_HOLD
          3 -> GestureTrigger.THREE_FINGER_HOLD
          4 -> GestureTrigger.FOUR_FINGER_HOLD
          else -> null
        }
      1 -> doubleTapHoldTriggerFor(fingerCount)
      else -> tripleTapHoldTriggerFor(fingerCount)
    }

  private fun doubleTapHoldTriggerFor(fingerCount: Int): GestureTrigger? =
    when (fingerCount) {
      2 -> GestureTrigger.TWO_FINGER_DOUBLE_TAP_HOLD
      3 -> GestureTrigger.THREE_FINGER_DOUBLE_TAP_HOLD
      4 -> GestureTrigger.FOUR_FINGER_DOUBLE_TAP_HOLD
      else -> null
    }

  private fun tripleTapHoldTriggerFor(fingerCount: Int): GestureTrigger? =
    when (fingerCount) {
      2 -> GestureTrigger.TWO_FINGER_TRIPLE_TAP_HOLD
      3 -> GestureTrigger.THREE_FINGER_TRIPLE_TAP_HOLD
      4 -> GestureTrigger.FOUR_FINGER_TRIPLE_TAP_HOLD
      else -> null
    }
}
