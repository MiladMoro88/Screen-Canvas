package com.sc.freecanvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sc.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun FreeCanvasPdfScrollbar(
  pdfDocument: FreeCanvasPdfDocument,
  panOffset: Offset,
  zoom: Float,
  viewportSize: IntSize,
  viewportCentered: Boolean,
  panZoomRevision: Long,
  topBarBottomPx: Int,
  topBarLeftPx: Int = 0,
  canvasBackgroundColor: Color,
  minZoom: Float,
  maxZoom: Float,
  onGrabStart: () -> Unit,
  onScrollFractionChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!viewportCentered || viewportSize.width <= 0 || viewportSize.height <= 0) return

  val metrics =
    computePdfScrollMetrics(
      doc = pdfDocument,
      panOffset = panOffset,
      zoom = zoom,
      viewportSize = viewportSize,
      minZoom = minZoom,
      maxZoom = maxZoom,
    )
  if (!metrics.isScrollable) return

  val density = LocalDensity.current
  var isDragging by remember { mutableStateOf(false) }
  var isBarVisible by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(metrics.currentFraction) }
  var lastInteractionToken by remember { mutableLongStateOf(0L) }

  LaunchedEffect(panZoomRevision, isDragging) {
    if (panZoomRevision > 0L || isDragging) {
      isBarVisible = true
      lastInteractionToken++
    }
  }

  LaunchedEffect(isBarVisible, isDragging, lastInteractionToken) {
    if (isBarVisible && !isDragging) {
      delay(300)
      isBarVisible = false
    }
  }

  val barAlpha by
    animateFloatAsState(
      targetValue = if (isBarVisible || isDragging) 1f else 0f,
      animationSpec =
        tween(
          durationMillis = if (isBarVisible || isDragging) 140 else 360,
          easing = FastOutSlowInEasing,
        ),
      label = "pdfLeftScrollbarAlpha",
    )

  if (barAlpha <= 0.01f && !isDragging && !isBarVisible) return

  val activeFraction = if (isDragging) dragFraction else metrics.currentFraction
  val topMarginDp = if (topBarBottomPx > 0) with(density) { topBarBottomPx.toDp() } + 10.dp else 14.dp
  val startMarginDp = with(density) { topBarLeftPx.toDp() } + 2.dp
  val bottomMarginDp = 18.dp
  val isLightBg = canvasBackgroundColor.luminance() >= 0.5f
  val trackColor =
    if (isLightBg) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
  val thumbIdleColor =
    if (isLightBg) Color(0xFF475569).copy(alpha = 0.72f)
    else Color(0xFFE2E8F0).copy(alpha = 0.76f)
  val thumbColor =
    if (isDragging) MaterialTheme.colorScheme.primary else thumbIdleColor
  val scrollbarDesc = stringResource(R.string.cd_pdf_scrollbar)

  val ambientLayoutDirection = LocalLayoutDirection.current
  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .absolutePadding(top = topMarginDp, bottom = bottomMarginDp, left = startMarginDp)
        .alpha(barAlpha),
    contentAlignment = AbsoluteAlignment.TopLeft,
  ) {
    val trackHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(120f) }
    val thumbHeightDp = 52.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx().coerceAtMost(trackHeightPx * 0.45f) }
    val travelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbTopPx = (activeFraction.coerceIn(0f, 1f) * travelPx)

    // Keep physical left-edge geometry LTR so Persian (RTL) doesn't mirror the Row or push the thumb past the pill.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxHeight(),
      ) {
        // Wide 48dp-minimum touch target on the left edge for comfortable dragging without stealing canvas center
        Box(
          modifier =
            Modifier
              .width(48.dp)
              .fillMaxHeight()
              .semantics { contentDescription = scrollbarDesc }
              .pointerInput(travelPx, thumbHeightPx, metrics.isScrollable) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  down.consume()
                  onGrabStart()
                  isDragging = true
                  isBarVisible = true
                  val initialFrac =
                    ((down.position.y - thumbHeightPx * 0.5f) / travelPx).coerceIn(0f, 1f)
                  dragFraction = initialFrac
                  onScrollFractionChange(initialFrac)
                  try {
                    while (true) {
                      val event = awaitPointerEvent()
                      val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                      if (change == null || !change.pressed) {
                        break
                      }
                      change.consume()
                      val nextFrac =
                        ((change.position.y - thumbHeightPx * 0.5f) / travelPx).coerceIn(0f, 1f)
                      dragFraction = nextFrac
                      onScrollFractionChange(nextFrac)
                      lastInteractionToken++
                    }
                  } finally {
                    isDragging = false
                    lastInteractionToken++
                  }
                }
              }
              .testTag("free_canvas_pdf_scrollbar_touch_area"),
          contentAlignment = Alignment.TopStart,
        ) {
          // Subtle vertical track
          Box(
            modifier =
              Modifier
                .padding(start = 6.dp)
                .width(if (isDragging) 6.dp else 4.dp)
                .fillMaxHeight()
                .background(trackColor, CircleShape)
          )

          // Thumb indicator pill
          Box(
            modifier =
              Modifier
                .padding(start = 4.dp)
                .offset { IntOffset(0, thumbTopPx.roundToInt()) }
                .width(if (isDragging) 10.dp else 7.dp)
                .height(thumbHeightDp)
                .background(thumbColor, CircleShape)
                .testTag("free_canvas_pdf_scrollbar_thumb")
          )
        }

        // Google Drive-style floating Page X/N pill docked closely beside the scrollbar thumb
        AnimatedVisibility(
          visible = isDragging || isBarVisible,
          enter =
            fadeIn(tween(120, easing = FastOutSlowInEasing)) +
              scaleIn(initialScale = 0.88f, animationSpec = tween(120, easing = FastOutSlowInEasing)),
          exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
              scaleOut(targetScale = 0.90f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
          modifier =
            Modifier.absoluteOffset {
              val bubbleOffsetX = -with(density) { 18.dp.roundToPx() }
              val bubbleOffsetY =
                (thumbTopPx + thumbHeightPx * 0.5f - with(density) { 18.dp.toPx() })
                  .coerceIn(0f, (trackHeightPx - with(density) { 36.dp.toPx() }).coerceAtLeast(0f))
              IntOffset(x = bubbleOffsetX, y = bubbleOffsetY.roundToInt())
            },
        ) {
          val currentPage =
            if (isDragging) {
              val targetWorldY =
                activeFraction *
                  (pdfDocument.totalHeight -
                    (viewportSize.height / zoom.coerceAtLeast(minZoom)) * 0.25f)
                    .coerceAtLeast(0f) +
                  (viewportSize.height / zoom.coerceAtLeast(minZoom)) * 0.25f
              pdfDocument.currentPageNumberAtWorldY(targetWorldY)
            } else {
              metrics.currentPage
            }
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.20f)),
            modifier =
              Modifier
                .widthIn(min = 78.dp)
                .testTag("free_canvas_pdf_page_bubble"),
          ) {
            CompositionLocalProvider(LocalLayoutDirection provides ambientLayoutDirection) {
              Text(
                text =
                  stringResource(
                    R.string.free_canvas_pdf_page_indicator,
                    currentPage.coerceIn(1, metrics.pageCount),
                    metrics.pageCount,
                  ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }
      }
    }
  }
}
