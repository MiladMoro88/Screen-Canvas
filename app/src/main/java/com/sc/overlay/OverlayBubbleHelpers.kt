package com.sc.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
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
  return (minor + 5.dp).coerceAtLeast(49.dp)
}


/**
 * Tracks window bounds of child controls (such as Undo and Redo buttons) whose rapid taps
 * should never trigger the overlay's double-tap-to-collapse gesture.
 */
class OverlayDoubleTapGuard {
  private val excludedRects = HashMap<Any, Rect>()

  fun updateExcludedRect(key: Any, rect: Rect) {
    excludedRects[key] = rect
  }

  fun removeExcludedRect(key: Any) {
    excludedRects.remove(key)
  }

  fun isWindowPointExcluded(windowX: Float, windowY: Float): Boolean {
    for (rect in excludedRects.values) {
      if (rect.contains(Offset(windowX, windowY))) {
        return true
      }
    }
    return false
  }
}

val LocalOverlayDoubleTapGuard = compositionLocalOf<OverlayDoubleTapGuard?> { null }

fun Modifier.excludeFromOverlayDoubleTap(): Modifier = composed {
  val guard = LocalOverlayDoubleTapGuard.current ?: return@composed this
  val key = remember { Any() }
  DisposableEffect(guard, key) {
    onDispose { guard.removeExcludedRect(key) }
  }
  onGloballyPositioned { coords ->
    if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
      val pos = coords.positionInWindow()
      guard.updateExcludedRect(
        key,
        Rect(pos.x, pos.y, pos.x + coords.size.width, pos.y + coords.size.height),
      )
    } else {
      guard.removeExcludedRect(key)
    }
  }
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
  val guard = LocalOverlayDoubleTapGuard.current
  val hostWindowPos = remember { floatArrayOf(0f, 0f) }
  this
    .onGloballyPositioned { coords ->
      if (coords.isAttached) {
        val pos = coords.positionInWindow()
        hostWindowPos[0] = pos.x
        hostWindowPos[1] = pos.y
      }
    }
    .pointerInput(enabled, onDoubleTap, guard) {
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
          val downWinX = hostWindowPos[0] + downPos.x
          val downWinY = hostWindowPos[1] + downPos.y
          if (guard?.isWindowPointExcluded(downWinX, downWinY) == true) {
            lastTapUpTimeMs = -1L
            continue
          }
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
          val upWinX = hostWindowPos[0] + upPos.x
          val upWinY = hostWindowPos[1] + upPos.y
          if (guard?.isWindowPointExcluded(upWinX, upWinY) == true) {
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

/**
 * Returns an opposite-colored thin outline tint when a Brush or Highlighter icon is too dark in
 * dark mode or too light in light mode to stay legible inside the collapsed overlay bubble.
 */
fun resolveBubbleIconOutlineColor(
  toolKind: OverlayActiveToolKind,
  iconColor: Color,
  isDarkTheme: Boolean,
): Color? {
  if (toolKind != OverlayActiveToolKind.BRUSH && toolKind != OverlayActiveToolKind.HIGHLIGHTER) {
    return null
  }
  val lum = iconColor.luminance()
  return when {
    isDarkTheme && lum <= 0.12f -> Color.White.copy(alpha = 0.85f)
    !isDarkTheme && lum >= 0.86f -> Color.Black.copy(alpha = 0.75f)
    else -> null
  }
}

private val BUBBLE_ICON_OUTLINE_OFFSETS =
  arrayOf(
    1.dp to 0.dp,
    (-1).dp to 0.dp,
    0.dp to 1.dp,
    0.dp to (-1).dp,
    0.72.dp to 0.72.dp,
    (-0.72).dp to 0.72.dp,
    0.72.dp to (-0.72).dp,
    (-0.72).dp to (-0.72).dp,
  )

@Composable
fun OverlayBubbleIcon(
  toolKind: OverlayActiveToolKind,
  tint: Color,
  iconSize: Dp,
  modifier: Modifier = Modifier,
  isDarkTheme: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
) {
  val outlineColor = resolveBubbleIconOutlineColor(toolKind, tint, isDarkTheme)
  if (outlineColor != null) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier.testTag("overlay_bubble_icon_outlined"),
    ) {
      for ((dx, dy) in BUBBLE_ICON_OUTLINE_OFFSETS) {
        when (toolKind) {
          OverlayActiveToolKind.BRUSH ->
            Icon(
              imageVector = Icons.Rounded.Brush,
              contentDescription = null,
              tint = outlineColor,
              modifier = Modifier.offset(x = dx, y = dy).size(iconSize),
            )
          OverlayActiveToolKind.HIGHLIGHTER ->
            Icon(
              painter = painterResource(id = R.drawable.ic_highlighter_tool),
              contentDescription = null,
              tint = outlineColor,
              modifier = Modifier.offset(x = dx, y = dy).size(iconSize),
            )
          else -> Unit
        }
      }
      when (toolKind) {
        OverlayActiveToolKind.BRUSH ->
          Icon(
            imageVector = Icons.Rounded.Brush,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
          )
        OverlayActiveToolKind.HIGHLIGHTER ->
          Icon(
            painter = painterResource(id = R.drawable.ic_highlighter_tool),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
          )
        else -> Unit
      }
    }
    return
  }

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

const val OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS = 5_000L

data class OverlayPositionKey(
  val isLandscape: Boolean,
  val direction: com.sc.drawing.OverlayDirection,
)

data class OverlaySessionPlacement(
  val xFraction: Float,
  val yFraction: Float,
  val anchoredRight: Boolean,
  val anchoredBottom: Boolean = false,
)

/**
 * Temporary in-memory store remembering user-dragged overlay positions per orientation
 * and direction during the current app/overlay session. Never persisted to DataStore.
 */
class OverlaySessionPositionMemory {
  private val positions = HashMap<OverlayPositionKey, OverlaySessionPlacement>()
  private val bubblePositions = HashMap<OverlayPositionKey, OverlaySessionPlacement>()

  fun get(isLandscape: Boolean, direction: com.sc.drawing.OverlayDirection): OverlaySessionPlacement? =
    positions[OverlayPositionKey(isLandscape, direction)]

  fun put(
    isLandscape: Boolean,
    direction: com.sc.drawing.OverlayDirection,
    placement: OverlaySessionPlacement,
  ) {
    positions[OverlayPositionKey(isLandscape, direction)] = placement
  }

  fun getBubble(
    isLandscape: Boolean,
    direction: com.sc.drawing.OverlayDirection,
  ): OverlaySessionPlacement? =
    bubblePositions[OverlayPositionKey(isLandscape, direction)]

  fun putBubble(
    isLandscape: Boolean,
    direction: com.sc.drawing.OverlayDirection,
    placement: OverlaySessionPlacement,
  ) {
    bubblePositions[OverlayPositionKey(isLandscape, direction)] = placement
  }

  fun clear() {
    positions.clear()
    bubblePositions.clear()
  }

  companion object {
    val freeCanvasSession = OverlaySessionPositionMemory()
  }
}

/**
 * Observes any pointer down/move/up inside the overlay subtree without consuming events,
 * so the 5-second inactivity auto-collapse timer resets whenever the user interacts with it.
 */
fun Modifier.observeOverlayInteraction(
  enabled: Boolean = true,
  onInteraction: () -> Unit,
): Modifier = composed {
  if (!enabled) return@composed this
  pointerInput(enabled, onInteraction) {
    awaitPointerEventScope {
      while (true) {
        awaitPointerEvent(PointerEventPass.Initial)
        onInteraction()
      }
    }
  }
}

