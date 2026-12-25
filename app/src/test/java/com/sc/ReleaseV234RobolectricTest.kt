package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.sc.drawing.OverlayDirection
import com.sc.freecanvas.FREE_CANVAS_BASE_WORLD_SCALE
import com.sc.freecanvas.FREE_CANVAS_DEFAULT_ZOOM
import com.sc.freecanvas.FREE_CANVAS_MAX_ZOOM
import com.sc.freecanvas.FREE_CANVAS_MIN_ZOOM
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.computeTextEditorWorldBoxMetrics
import com.sc.freecanvas.computeVisibleTextPlacementCenter
import com.sc.overlay.computeCenteredBubbleOrigin
import com.sc.overlay.computeExpandedPillOriginFromBubble
import com.sc.ui.components.freeCanvasDotDiameter
import com.sc.ui.components.freeCanvasPageDecorationSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV234RobolectricTest {

  @Test
  fun `rebaselined free canvas zoom treats 1_5x world scale as 1x with unchanged min and max`() {
    assertEquals(1.0f, FREE_CANVAS_DEFAULT_ZOOM, 0.0001f)
    assertEquals(1.5f, FREE_CANVAS_BASE_WORLD_SCALE, 0.0001f)
    assertEquals(0.125f, FREE_CANVAS_MIN_ZOOM, 0.0001f)
    assertEquals(40.0f, FREE_CANVAS_MAX_ZOOM, 0.0001f)

    val repo = FreeCanvasRepository.createForTesting()
    repo.updateViewportSize(IntSize(1080, 2400))
    assertEquals(1.0f, repo.state.value.zoom, 0.0001f)
    assertEquals(1.5f, repo.state.value.renderScale, 0.0001f)

    val target = repo.computeTouchDoubleTapTargetZoom()
    assertEquals(2.25f, target, 0.001f)

    // Max zoom 40x now delivers 60x effective world scale (1.5x more zoom-in headroom)
    repo.applyFocalZoomTo(FREE_CANVAS_MAX_ZOOM, Offset(540f, 1200f))
    assertEquals(40.0f, repo.state.value.zoom, 0.001f)
    assertEquals(60.0f, repo.state.value.renderScale, 0.001f)
  }

  @Test
  fun `large dotted and densely large dotted templates are registered with larger diameters`() {
    assertTrue(FreeCanvasPageDecoration.LARGE_DOTTED.isDotGrid)
    assertTrue(FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED.isDotGrid)
    assertEquals(
      freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.DOTTED),
      freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.LARGE_DOTTED),
      0.001f,
    )
    assertEquals(
      freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.DENSELY_DOTTED),
      freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED),
      0.001f,
    )
    val baseW = 1.5f
    assertTrue(
      freeCanvasDotDiameter(FreeCanvasPageDecoration.LARGE_DOTTED, baseW) >
        freeCanvasDotDiameter(FreeCanvasPageDecoration.DOTTED, baseW) * 1.8f
    )
    assertTrue(
      freeCanvasDotDiameter(FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED, baseW) >
        freeCanvasDotDiameter(FreeCanvasPageDecoration.DENSELY_DOTTED, baseW) * 1.8f
    )
  }

  @Test
  fun `textbox editor world metrics match placed textbox formulas without oversized min width`() {
    val fontSize = 36f
    val regular = computeTextEditorWorldBoxMetrics(fontSize, checkboxEveryLine = false)
    assertEquals(16f, regular.padXWorld, 0.001f)
    assertEquals(12f, regular.padYWorld, 0.001f)
    assertEquals(fontSize * 1.4f, regular.minWidthWorld, 0.001f)
    assertEquals(600f, regular.maxWidthWorld, 0.001f)
    assertEquals(fontSize * 1.15f, regular.minHeightWorld, 0.001f)

    val checkbox = computeTextEditorWorldBoxMetrics(fontSize, checkboxEveryLine = true)
    val expectedGutter = (fontSize * 0.78f) + (fontSize * 0.34f)
    assertEquals(expectedGutter + fontSize * 1.2f, checkbox.minWidthWorld, 0.001f)
    assertEquals(expectedGutter + 504f, checkbox.maxWidthWorld, 0.001f)
  }

  @Test
  fun `initial text placement centers in unobstructed area excluding topbar and overlay pill`() {
    val viewport = IntSize(1080, 2400)
    // Top bar occupies y=[0..160], vertical pill on right occupies x=[930..1060]
    val centerRightPill =
      computeVisibleTextPlacementCenter(
        viewportSize = viewport,
        topBarBottomPx = 160,
        topBarLeftPx = 0,
        pillBounds = Rect(left = 930f, top = 600f, right = 1060f, bottom = 1400f),
      )
    assertEquals(930f * 0.5f, centerRightPill.x, 0.5f)
    assertEquals((160f + 2400f) * 0.5f, centerRightPill.y, 0.5f)

    // Landscape: top bar on left x=[0..140], horizontal pill along bottom y=[2200..2360]
    val centerBottomPill =
      computeVisibleTextPlacementCenter(
        viewportSize = IntSize(2400, 1080),
        topBarBottomPx = 0,
        topBarLeftPx = 140,
        pillBounds = Rect(left = 700f, top = 920f, right = 1700f, bottom = 1060f),
      )
    assertEquals((140f + 2400f) * 0.5f, centerBottomPill.x, 0.5f)
    assertEquals(920f * 0.5f, centerBottomPill.y, 0.5f)
  }

  @Test
  fun `overlay bubble collapse and expand on top half produces zero vertical drift`() {
    val pillX = 930
    val pillY = 180 // upper half of screen
    val pillW = 140
    val pillH = 760
    val bubbleSize = 144

    val (bubbleX, bubbleY) =
      computeCenteredBubbleOrigin(
        pillX = pillX,
        pillY = pillY,
        pillW = pillW,
        pillH = pillH,
        bubbleW = bubbleSize,
        bubbleH = bubbleSize,
        direction = OverlayDirection.VERTICAL,
      )
    // Bubble center matches pill center vertically
    assertEquals(pillY + pillH / 2, bubbleY + bubbleSize / 2)

    // Expanding without dragging restores exact pre-collapse origin (0px shift)
    val (expandedX, expandedY) =
      computeExpandedPillOriginFromBubble(
        preCollapsePillX = pillX,
        preCollapsePillY = pillY,
        preCollapsePillW = pillW,
        preCollapsePillH = pillH,
        bubbleX = bubbleX,
        bubbleY = bubbleY,
        bubbleW = bubbleSize,
        bubbleH = bubbleSize,
        targetPillW = pillW,
        targetPillH = pillH,
        direction = OverlayDirection.VERTICAL,
        bubbleDraggedSinceCollapse = false,
      )
    assertEquals(pillX, expandedX)
    assertEquals(pillY, expandedY)

    // Expanding after dragging centers around the dragged bubble's vertical center
    val draggedBubbleY = 1400
    val (_, draggedExpandedY) =
      computeExpandedPillOriginFromBubble(
        preCollapsePillX = pillX,
        preCollapsePillY = pillY,
        preCollapsePillW = pillW,
        preCollapsePillH = pillH,
        bubbleX = bubbleX,
        bubbleY = draggedBubbleY,
        bubbleW = bubbleSize,
        bubbleH = bubbleSize,
        targetPillW = pillW,
        targetPillH = pillH,
        direction = OverlayDirection.VERTICAL,
        bubbleDraggedSinceCollapse = true,
      )
    assertEquals(draggedBubbleY + (bubbleSize - pillH) / 2, draggedExpandedY)
  }
}
