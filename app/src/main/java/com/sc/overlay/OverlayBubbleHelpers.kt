package com.sc.overlay

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingTool
import kotlin.math.hypot

/**
 * Tool kind displayed inside the collapsed circular overlay bubble.
 */
enum class OverlayActiveToolKind {
  BRUSH,
  HIGHLIGHTER,
  ERASER,
  TEXT,
  TOUCH,
}

/**
 * Resolves which bare tool icon should appear inside the collapsed overlay bubble.
 */
fun resolveOverlayActiveToolKind(
  selectedTool: DrawingTool,
  isTouchMode: Boolean,
  isTextToolActive: Boolean = false,
): OverlayActiveToolKind =
  when {
    isTouchMode -> OverlayActiveToolKind.TOUCH
    isTextToolActive -> OverlayActiveToolKind.TEXT
    selectedTool == DrawingTool.HIGHLIGHTER -> OverlayActiveToolKind.HIGHLIGHTER
    selectedTool == DrawingTool.ERASER -> OverlayActiveToolKind.ERASER
    else -> OverlayActiveToolKind.BRUSH
  }

/**
 * Computes the collapsed circular bubble diameter so it is slightly bigger than the
 * overlay pill's minor dimension.
 */
internal fun overlayBubbleDiameterFor(spec: OverlaySizeSpec): Dp {
  val minor = spec.buttonSize + spec.padMinor * 2
  return (minor + 8.dp).coerceAtLeast(48.dp)
}

/**
 * Observes double-taps across an entire composable subtree (including child buttons)
 * on [PointerEventPass.Initial] without consuming normal taps, long-presses, or drags.
 */
fun Modifier.detectOverlayDoubleTap(
  enabled: Boolean = true,
  onDoubleTap: () -> Unit,
): Modifier = composed {
  if (!enabled) return@composed this
  pointerInput(enabled, onDoubleTap) {
    val timeoutMs = viewConfiguration.doubleTapTimeoutMillis
    val touchSlop = viewConfiguration.touchSlop
    var lastTapUpTimeMs = -1L
    var lastTapUpX = 0f
    var lastTapUpY = 0f
    awaitPointerEventScope {
      while (true) {
        val downEvent = awaitPointerEvent(PointerEventPass.Initial)
        if (downEvent.changes.size != 1) continue
        val downChange = downEvent.changes.first()
        if (!downChange.pressed || downChange.previousPressed) continue
        val pointerId = downChange.id
        val downTimeMs = downChange.uptimeMillis
        val downPos = downChange.position
        var movedTooFar = false
        var upTimeMs = -1L
        var upPos = downPos
        var multiTouch = false

        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          if (event.changes.size > 1) {
            multiTouch = true
            break
          }
          val change = event.changes.firstOrNull { it.id == pointerId } ?: break
          if (hypot(change.position.x - downPos.x, change.position.y - downPos.y) > touchSlop) {
            movedTooFar = true
          }
          if (change.changedToUpIgnoreConsumed()) {
            upTimeMs = change.uptimeMillis
            upPos = change.position
            break
          }
        }

        if (multiTouch || movedTooFar || upTimeMs < 0L) {
          lastTapUpTimeMs = -1L
          continue
        }
        val pressDuration = upTimeMs - downTimeMs
        if (pressDuration > 320L) {
          lastTapUpTimeMs = -1L
          continue
        }

        val elapsedSinceLast = upTimeMs - lastTapUpTimeMs
        val distFromLast = hypot(upPos.x - lastTapUpX, upPos.y - lastTapUpY)
        if (lastTapUpTimeMs >= 0L && elapsedSinceLast in 1L..timeoutMs && distFromLast <= touchSlop * 2.5f) {
          lastTapUpTimeMs = -1L
          onDoubleTap()
        } else {
          lastTapUpTimeMs = upTimeMs
          lastTapUpX = upPos.x
          lastTapUpY = upPos.y
        }
      }
    }
  }
}

@Composable
fun OverlayBubbleIcon(
  toolKind: OverlayActiveToolKind,
  tint: Color,
  iconSize: Dp,
  modifier: Modifier = Modifier,
) {
  when (toolKind) {
    OverlayActiveToolKind.BRUSH ->
      Icon(
        imageVector = Icons.Rounded.Brush,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(iconSize),
      )
    OverlayActiveToolKind.HIGHLIGHTER ->
      Icon(
        painter = painterResource(id = R.drawable.ic_highlighter_tool),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(iconSize),
      )
    OverlayActiveToolKind.ERASER ->
      Icon(
        painter = painterResource(id = R.drawable.ic_eraser_tool),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(iconSize),
      )
    OverlayActiveToolKind.TEXT ->
      Icon(
        imageVector = Icons.Rounded.Title,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(iconSize),
      )
    OverlayActiveToolKind.TOUCH ->
      Icon(
        imageVector = Icons.Rounded.TouchApp,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(iconSize),
      )
  }
}
