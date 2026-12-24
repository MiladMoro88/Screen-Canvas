package com.sc.overlay

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackKind
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize

internal const val OVERLAY_ANIM_MS = 180
internal const val SHAPE_CORRECTION_HOLD_MS = 750L
internal const val EDGE_SNAP_MARGIN_PX = 8
internal val OVERLAY_COLLAPSE_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val POPUP_ENTER_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val POPUP_EXIT_EASING = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

internal fun shouldHorizontalOverlayStartCollapsed(
  direction: OverlayDirection,
  isPortrait: Boolean,
): Boolean = direction == OverlayDirection.HORIZONTAL && isPortrait

internal fun computePillOpenTranslation(
  direction: OverlayDirection,
  anchoredRight: Boolean,
  remainingFraction: Float,
  widthPx: Float,
  heightPx: Float,
): Offset {
  val f = remainingFraction.coerceIn(0f, 1f)
  if (f == 0f) return Offset.Zero
  return when (direction) {
    OverlayDirection.VERTICAL ->
      Offset(x = if (anchoredRight) widthPx * f else -widthPx * f, y = 0f)
    OverlayDirection.HORIZONTAL ->
      Offset(x = 0f, y = -heightPx * f)
  }
}

internal data class PillWindowBounds(
  val widthParam: Int,
  val heightParam: Int,
  val x: Int,
  val y: Int,
)

internal fun computePillWindowBounds(
  desiredW: Int,
  desiredH: Int,
  usableW: Int,
  usableH: Int,
  currentX: Int,
  currentY: Int,
  direction: OverlayDirection,
  anchoredRight: Boolean,
  initialPlacement: Boolean,
  sessionPlacement: OverlaySessionPlacement? = null,
): PillWindowBounds {
  val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val effectiveW = desiredW.coerceAtMost(maxUsableW)
  val effectiveH = desiredH.coerceAtMost(maxUsableH)
  val overflowsW = desiredW >= maxUsableW
  val overflowsH = desiredH >= maxUsableH
  val widthParam = effectiveW
  val heightParam = effectiveH
  val maxX = (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
  val maxY = (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
  val rangeX = (maxX - EDGE_SNAP_MARGIN_PX).coerceAtLeast(0)
  val rangeY = (maxY - EDGE_SNAP_MARGIN_PX).coerceAtLeast(0)

  val nextX =
    when {
      overflowsW -> EDGE_SNAP_MARGIN_PX
      sessionPlacement != null ->
        if (direction == OverlayDirection.VERTICAL) {
          if (sessionPlacement.anchoredRight) maxX else EDGE_SNAP_MARGIN_PX
        } else {
          (EDGE_SNAP_MARGIN_PX + (rangeX * sessionPlacement.xFraction.coerceIn(0f, 1f)))
            .toInt()
            .coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
        }
      initialPlacement ->
        if (direction == OverlayDirection.HORIZONTAL) {
          ((usableW - effectiveW) / 2).coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
        } else {
          maxX
        }
      direction == OverlayDirection.VERTICAL -> if (anchoredRight) maxX else EDGE_SNAP_MARGIN_PX
      else -> currentX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
    }

  val nextY =
    when {
      overflowsH -> EDGE_SNAP_MARGIN_PX
      sessionPlacement != null ->
        if (direction == OverlayDirection.HORIZONTAL) {
          if (sessionPlacement.anchoredBottom) maxY else EDGE_SNAP_MARGIN_PX
        } else {
          (EDGE_SNAP_MARGIN_PX + (rangeY * sessionPlacement.yFraction.coerceIn(0f, 1f)))
            .toInt()
            .coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
        }
      initialPlacement ->
        if (direction == OverlayDirection.HORIZONTAL) EDGE_SNAP_MARGIN_PX
        else ((usableH - effectiveH) / 2).coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
      direction == OverlayDirection.HORIZONTAL -> {
        val centerY = currentY + effectiveH / 2
        if (centerY > usableH / 2) maxY else EDGE_SNAP_MARGIN_PX
      }
      else -> currentY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
    }

  return PillWindowBounds(
    widthParam = widthParam,
    heightParam = heightParam,
    x = nextX,
    y = nextY,
  )
}

internal fun computeBubbleSessionPlacement(
  x: Int,
  y: Int,
  bubbleW: Int,
  bubbleH: Int,
  usableW: Int,
  usableH: Int,
  direction: OverlayDirection,
  anchoredRight: Boolean,
): OverlaySessionPlacement {
  val safeW = bubbleW.coerceAtLeast(1)
  val safeH = bubbleH.coerceAtLeast(1)
  val maxX = (usableW - safeW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
  val maxY = (usableH - safeH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
  val rangeX = (maxX - EDGE_SNAP_MARGIN_PX).coerceAtLeast(1)
  val rangeY = (maxY - EDGE_SNAP_MARGIN_PX).coerceAtLeast(1)
  val clampedX = x.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
  val clampedY = y.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
  return OverlaySessionPlacement(
    xFraction = ((clampedX - EDGE_SNAP_MARGIN_PX).toFloat() / rangeX).coerceIn(0f, 1f),
    yFraction = ((clampedY - EDGE_SNAP_MARGIN_PX).toFloat() / rangeY).coerceIn(0f, 1f),
    anchoredRight = anchoredRight,
    anchoredBottom = direction == OverlayDirection.HORIZONTAL && clampedY + safeH / 2 > usableH / 2,
  )
}

internal data class EdgeSnapTarget(
  val x: Int,
  val y: Int,
  val anchoredRight: Boolean,
)

internal fun computeEdgeSnapTarget(
  startX: Int,
  startY: Int,
  w: Int,
  h: Int,
  usableW: Int,
  usableH: Int,
  direction: OverlayDirection,
  previousAnchoredRight: Boolean,
  resetToDefaultEdge: Boolean,
): EdgeSnapTarget {
  val maxUsableW = (usableW - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val maxUsableH = (usableH - EDGE_SNAP_MARGIN_PX * 2).coerceAtLeast(1)
  val effectiveW = w.coerceAtMost(maxUsableW)
  val effectiveH = h.coerceAtMost(maxUsableH)
  val overflowsW = effectiveW >= maxUsableW
  val overflowsH = effectiveH >= maxUsableH

  val targetX: Int
  val targetY: Int
  if (direction == OverlayDirection.HORIZONTAL) {
    val maxX = (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    targetX =
      when {
        overflowsW -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> maxX
        else -> startX.coerceIn(EDGE_SNAP_MARGIN_PX, maxX)
      }
    targetY =
      when {
        overflowsH -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> EDGE_SNAP_MARGIN_PX
        else -> {
          val centerY = startY + effectiveH / 2
          if (centerY < usableH / 2) {
            EDGE_SNAP_MARGIN_PX
          } else {
            (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
          }
        }
      }
  } else {
    val maxY = (usableH - effectiveH - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
    targetX =
      when {
        overflowsW -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge ->
          (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
        else -> {
          val centerX = startX + effectiveW / 2
          if (centerX < usableW / 2) {
            EDGE_SNAP_MARGIN_PX
          } else {
            (usableW - effectiveW - EDGE_SNAP_MARGIN_PX).coerceAtLeast(EDGE_SNAP_MARGIN_PX)
          }
        }
      }
    targetY =
      when {
        overflowsH -> EDGE_SNAP_MARGIN_PX
        resetToDefaultEdge -> ((usableH - effectiveH) / 2).coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
        else -> startY.coerceIn(EDGE_SNAP_MARGIN_PX, maxY)
      }
  }

  val nextAnchoredRight =
    if (overflowsW) {
      previousAnchoredRight
    } else {
      resetToDefaultEdge || (targetX + effectiveW / 2) > (usableW / 2)
    }

  return EdgeSnapTarget(
    x = targetX,
    y = targetY,
    anchoredRight = nextAnchoredRight,
  )
}

internal enum class OverlayPopover {
  NONE,
  BRUSH_SETTINGS,
  HIGHLIGHT_SETTINGS,
  TEXT_SETTINGS,
  CLEAR_CONFIRM,
  GESTURE_OVERLAY_SIZE_PICKER,
  GESTURE_OVERLAY_TRANSPARENCY_PICKER,
  GESTURE_BRUSH_SIZE_SLIDER,
  GESTURE_BRUSH_COLOR_PICKER,
  GESTURE_HIGHLIGHT_SIZE_SLIDER,
  GESTURE_HIGHLIGHT_OPACITY_SLIDER,
  GESTURE_HIGHLIGHT_COLOR_PICKER,
  GESTURE_ERASER_SIZE_SLIDER,
  GESTURE_SETTINGS,
  ;

  val isCenteredGesturePopup: Boolean
    get() =
      when (this) {
        NONE,
        BRUSH_SETTINGS,
        HIGHLIGHT_SETTINGS,
        TEXT_SETTINGS,
        CLEAR_CONFIRM -> false
        GESTURE_OVERLAY_SIZE_PICKER,
        GESTURE_OVERLAY_TRANSPARENCY_PICKER,
        GESTURE_BRUSH_SIZE_SLIDER,
        GESTURE_BRUSH_COLOR_PICKER,
        GESTURE_HIGHLIGHT_SIZE_SLIDER,
        GESTURE_HIGHLIGHT_OPACITY_SLIDER,
        GESTURE_HIGHLIGHT_COLOR_PICKER,
        GESTURE_ERASER_SIZE_SLIDER,
        GESTURE_SETTINGS -> true
      }
}

internal enum class ClickAnimStyle {
  TILT_WIGGLE,
  KICK_CCW,
  KICK_CW,
  PULSE_POP,
  POP_TEXT,
}

internal data class OverlaySizeSpec(
  val buttonSize: Dp,
  val toolIconSize: Dp,
  val historyIconSize: Dp,
  val compactBtnSize: Dp,
  val chevronIconSize: Dp,
  val closeIconSize: Dp,
  val handleMajor: Dp,
  val handleMinor: Dp,
  val handleIconSize: Dp,
  val cornerRadius: Dp,
  val padMajor: Dp,
  val padMinor: Dp,
  val spacing: Dp,
  val dividerLength: Dp,
)

internal fun overlaySizeSpec(size: OverlaySize): OverlaySizeSpec =
  when (size) {
    OverlaySize.SMALL ->
      OverlaySizeSpec(
        buttonSize = 36.dp,
        toolIconSize = 18.dp,
        historyIconSize = 17.dp,
        compactBtnSize = 28.dp,
        chevronIconSize = 18.dp,
        closeIconSize = 16.dp,
        handleMajor = 34.dp,
        handleMinor = 18.dp,
        handleIconSize = 16.dp,
        cornerRadius = 24.dp,
        padMajor = 5.dp,
        padMinor = 4.dp,
        spacing = 4.dp,
        dividerLength = 22.dp,
      )
    OverlaySize.MEDIUM ->
      OverlaySizeSpec(
        buttonSize = 41.dp,
        toolIconSize = 20.dp,
        historyIconSize = 19.dp,
        compactBtnSize = 32.dp,
        chevronIconSize = 19.dp,
        closeIconSize = 17.dp,
        handleMajor = 39.dp,
        handleMinor = 21.dp,
        handleIconSize = 17.dp,
        cornerRadius = 28.dp,
        padMajor = 6.dp,
        padMinor = 5.dp,
        spacing = 4.5.dp,
        dividerLength = 24.dp,
      )
    OverlaySize.BIG ->
      OverlaySizeSpec(
        buttonSize = 46.dp,
        toolIconSize = 21.dp,
        historyIconSize = 20.dp,
        compactBtnSize = 36.dp,
        chevronIconSize = 20.dp,
        closeIconSize = 18.dp,
        handleMajor = 44.dp,
        handleMinor = 24.dp,
        handleIconSize = 18.dp,
        cornerRadius = 32.dp,
        padMajor = 7.dp,
        padMinor = 6.dp,
        spacing = 5.dp,
        dividerLength = 26.dp,
      )
  }

internal fun vibrateWithFallback(
  vibrator: Vibrator,
  kind: GestureFeedbackKind,
  action: GestureAction,
  sdkInt: Int = Build.VERSION.SDK_INT,
) {
  if (sdkInt >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val effectId =
      when {
        kind == GestureFeedbackKind.HOLD_CHORD ||
          action == GestureAction.CLEAR_CANVAS ||
          action == GestureAction.CLOSE_OVERLAY -> VibrationEffect.EFFECT_HEAVY_CLICK
        kind == GestureFeedbackKind.PINCH_IN ||
          kind == GestureFeedbackKind.PINCH_OUT ||
          kind == GestureFeedbackKind.SWIPE_VERTICAL -> VibrationEffect.EFFECT_CLICK
        else -> VibrationEffect.EFFECT_TICK
      }
    vibrator.vibrate(VibrationEffect.createPredefined(effectId))
  } else {
    val durationMs =
      if (kind == GestureFeedbackKind.HOLD_CHORD || action == GestureAction.CLEAR_CANVAS) {
        28L
      } else {
        18L
      }
    if (sdkInt >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      vibrator.vibrate(
        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
      )
    } else {
      @Suppress("DEPRECATION") vibrator.vibrate(durationMs)
    }
  }
}

internal fun computeCenteredBubbleOrigin(
  pillX: Int,
  pillY: Int,
  pillW: Int,
  pillH: Int,
  bubbleW: Int,
  bubbleH: Int,
  direction: OverlayDirection,
): Pair<Int, Int> {
  val x =
    if (direction == OverlayDirection.HORIZONTAL && pillW > 0) {
      pillX + (pillW - bubbleW) / 2
    } else {
      pillX
    }
  val y =
    if (direction == OverlayDirection.VERTICAL && pillH > 0) {
      pillY + (pillH - bubbleH) / 2
    } else {
      pillY
    }
  return x to y
}

internal fun computeExpandedPillOriginFromBubble(
  preCollapsePillX: Int,
  preCollapsePillY: Int,
  preCollapsePillW: Int,
  preCollapsePillH: Int,
  bubbleX: Int,
  bubbleY: Int,
  bubbleW: Int,
  bubbleH: Int,
  targetPillW: Int,
  targetPillH: Int,
  direction: OverlayDirection,
  bubbleDraggedSinceCollapse: Boolean,
): Pair<Int, Int> {
  if (!bubbleDraggedSinceCollapse && preCollapsePillW > 0 && preCollapsePillH > 0) {
    return preCollapsePillX to preCollapsePillY
  }
  val x =
    if (direction == OverlayDirection.HORIZONTAL && bubbleW > 0) {
      bubbleX + (bubbleW - targetPillW) / 2
    } else {
      bubbleX
    }
  val y =
    if (direction == OverlayDirection.VERTICAL && bubbleH > 0) {
      bubbleY + (bubbleH - targetPillH) / 2
    } else {
      bubbleY
    }
  return x to y
}
