package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun Modifier.verticalScrollEdgeFade(
  scrollState: ScrollState,
  topFadeHeight: Dp = 20.dp,
  bottomFadeHeight: Dp = 24.dp,
): Modifier {
  val canScrollBackward by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
  val canScrollForward by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
  val topStrengthState =
    animateFloatAsState(
      targetValue = if (canScrollBackward) 1f else 0f,
      animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
      label = "scrollTopEdgeFade",
    )
  val bottomStrengthState =
    animateFloatAsState(
      targetValue = if (canScrollForward) 1f else 0f,
      animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
      label = "scrollBottomEdgeFade",
    )

  return this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
      drawContent()
      val topStrength = topStrengthState.value
      val topFadePx = topFadeHeight.toPx().coerceAtMost(size.height * 0.35f)
      if (topFadePx > 0f && topStrength > 0.001f) {
        drawRect(
          brush =
            Brush.verticalGradient(
              colors = listOf(Color.Black.copy(alpha = 1f - topStrength), Color.Black),
              startY = 0f,
              endY = topFadePx,
            ),
          topLeft = Offset.Zero,
          size = Size(size.width, topFadePx),
          blendMode = BlendMode.DstIn,
        )
      }
      val bottomStrength = bottomStrengthState.value
      val bottomFadePx = bottomFadeHeight.toPx().coerceAtMost(size.height * 0.35f)
      if (bottomFadePx > 0f && bottomStrength > 0.001f) {
        val startY = (size.height - bottomFadePx).coerceAtLeast(0f)
        drawRect(
          brush =
            Brush.verticalGradient(
              colors = listOf(Color.Black, Color.Black.copy(alpha = 1f - bottomStrength)),
              startY = startY,
              endY = size.height,
            ),
          topLeft = Offset(0f, startY),
          size = Size(size.width, size.height - startY),
          blendMode = BlendMode.DstIn,
        )
      }
    }
}

@Stable
internal class SwipeDownDismissState(
  internal val dismissThresholdPx: Float,
  private val scope: CoroutineScope,
  private val onDismissProvider: () -> Unit,
) {
  private var liveOffsetPx by mutableFloatStateOf(0f)
  private var springBackJob: Job? = null
  var isDragging: Boolean by mutableStateOf(false)
    private set

  val offsetPx: Float
    get() = liveOffsetPx.coerceAtLeast(0f)

  fun snapZero() {
    springBackJob?.cancel()
    springBackJob = null
    isDragging = false
    liveOffsetPx = 0f
  }

  fun dragBy(deltaY: Float): Float {
    springBackJob?.cancel()
    springBackJob = null
    isDragging = true
    val prev = liveOffsetPx.coerceAtLeast(0f)
    val next = (prev + deltaY).coerceAtLeast(0f)
    val consumed = next - prev
    liveOffsetPx = next
    return consumed
  }

  fun settle(velocityY: Float): Boolean {
    isDragging = false
    val current = liveOffsetPx.coerceAtLeast(0f)
    if (current <= 0.5f) {
      snapZero()
      return false
    }
    val shouldDismiss =
      current >= dismissThresholdPx ||
        (velocityY > 750f && current >= dismissThresholdPx * 0.25f)
    if (shouldDismiss) {
      springBackJob?.cancel()
      springBackJob = null
      onDismissProvider()
      return true
    }
    springBackJob?.cancel()
    springBackJob =
      scope.launch {
        val anim = Animatable(current)
        anim.animateTo(
          targetValue = 0f,
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = Spring.StiffnessMediumLow,
            ),
        ) {
          liveOffsetPx = value.coerceAtLeast(0f)
        }
        liveOffsetPx = 0f
      }
    return false
  }
}

@Composable
internal fun rememberSwipeDownDismissState(
  dismissThreshold: Dp = 84.dp,
  resetKey: Any? = Unit,
  onDismiss: () -> Unit,
): SwipeDownDismissState {
  val density = LocalDensity.current
  val thresholdPx = with(density) { dismissThreshold.toPx() }.coerceAtLeast(48f)
  val scope = rememberCoroutineScope()
  val latestDismiss = rememberUpdatedState(onDismiss)
  val state =
    remember(thresholdPx, scope) {
      SwipeDownDismissState(
        dismissThresholdPx = thresholdPx,
        scope = scope,
        onDismissProvider = { latestDismiss.value() },
      )
    }
  var wasOpen by remember { mutableStateOf(false) }
  LaunchedEffect(resetKey, state) {
    val isOpen =
      when (resetKey) {
        is Boolean -> resetKey
        null -> false
        else -> true
      }
    if (isOpen && (!wasOpen || resetKey !is Boolean)) {
      state.snapZero()
    }
    wasOpen = isOpen
  }
  return state
}

internal fun Modifier.swipeDownDismissHandle(
  state: SwipeDownDismissState,
  enabled: Boolean = true,
): Modifier {
  if (!enabled) return this
  return this.pointerInput(state, enabled) {
    val velocityTracker = VelocityTracker()
    detectVerticalDragGestures(
      onDragStart = { velocityTracker.resetTracking() },
      onVerticalDrag = { change, dragAmount ->
        val current = state.offsetPx
        if (dragAmount > 0f || current > 0f) {
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          val consumed = state.dragBy(dragAmount)
          if (consumed != 0f || current > 0f) {
            change.consume()
          }
        }
      },
      onDragEnd = {
        val vy = velocityTracker.calculateVelocity().y
        state.settle(vy)
      },
      onDragCancel = {
        state.settle(0f)
      },
    )
  }
}

@Composable
internal fun rememberSwipeDownNestedScrollConnection(
  state: SwipeDownDismissState,
  enabled: Boolean = true,
): NestedScrollConnection {
  return remember(state, enabled) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!enabled) return Offset.Zero
        if (source == NestedScrollSource.UserInput && available.y < 0f && state.offsetPx > 0f) {
          val consumedY = state.dragBy(available.y)
          return Offset(0f, consumedY)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (!enabled) return Offset.Zero
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
          val consumedY = state.dragBy(available.y)
          return Offset(0f, consumedY)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (!enabled || state.offsetPx <= 0.5f) return Velocity.Zero
        state.settle(available.y)
        return available
      }
    }
  }
}

internal fun Modifier.applySwipeDownDismiss(state: SwipeDownDismissState): Modifier =
  this.graphicsLayer {
    val dy = state.offsetPx
    if (dy > 0.01f) {
      translationY = dy
      val fadeT = (dy / (state.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
      alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
    }
  }

@Composable
internal fun PopupDragHandleBar(
  modifier: Modifier = Modifier,
  width: Dp = 36.dp,
  height: Dp = 4.dp,
  verticalPadding: Dp = 6.dp,
  color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f),
  testTag: String? = null,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(vertical = verticalPadding)
        .let { base -> if (testTag != null) base.testTag(testTag) else base },
  ) {
    Box(
      modifier =
        Modifier
          .width(width)
          .height(height)
          .clip(CircleShape)
          .background(color)
    )
  }
}
