package com.sc

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import com.sc.freecanvas.FreeCanvasCloseEdge
import com.sc.freecanvas.computeFreeCanvasOutsideCloseVisualState
import com.sc.freecanvas.resolveFreeCanvasOutsideClosePlan
import com.sc.ui.components.PredictiveBackImeDismissHandler
import com.sc.ui.components.rememberIsImeVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV227RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `resolveFreeCanvasOutsideClosePlan returns null when not closing or inside viewport or invalid bounds`() {
    val insideBounds = Rect(left = 80f, top = 400f, right = 1000f, bottom = 540f)
    assertNull(
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(left = 80f, top = -200f, right = 1000f, bottom = -60f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = false,
      )
    )
    assertNull(
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = insideBounds,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    )
    assertNull(
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(left = 0f, top = -100f, right = 0.5f, bottom = -50f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    )
  }

  @Test
  fun `resolveFreeCanvasOutsideClosePlan returns ABOVE_VIEWPORT plan anchored below sticky top bar`() {
    val aboveBounds = Rect(left = 90f, top = 120f, right = 990f, bottom = 260f)
    val plan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = aboveBounds,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    assertNotNull(plan)
    plan!!
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, plan.edge)
    assertEquals(90f, plan.buttonAnchorRect.left, 0.01f)
    assertEquals(990f, plan.buttonAnchorRect.right, 0.01f)
    assertEquals(256f, plan.buttonAnchorRect.top, 0.01f)
    assertEquals(140f, plan.buttonAnchorRect.height, 0.01f)
    assertTrue(plan.slidesToButtonPosition)
    assertEquals(aboveBounds.top, plan.buttonExitRect.top, 0.01f)
  }

  @Test
  fun `resolveFreeCanvasOutsideClosePlan returns BELOW_VIEWPORT plan anchored above bottom inset`() {
    val belowBounds = Rect(left = 90f, top = 2320f, right = 990f, bottom = 2460f)
    val plan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = belowBounds,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    assertNotNull(plan)
    plan!!
    assertEquals(FreeCanvasCloseEdge.BELOW_VIEWPORT, plan.edge)
    assertEquals(90f, plan.buttonAnchorRect.left, 0.01f)
    assertEquals(990f, plan.buttonAnchorRect.right, 0.01f)
    assertEquals(2284f, plan.buttonAnchorRect.bottom, 0.01f)
    assertTrue(plan.slidesToButtonPosition)
    assertEquals(belowBounds.top, plan.buttonExitRect.top, 0.01f)
  }

  @Test
  fun `computeFreeCanvasOutsideCloseVisualState collapses in stage 1 and slides button out in stage 2`() {
    val plan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(left = 90f, top = -100f, right = 990f, bottom = 40f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )!!

    // Stage 1: closeT = 0.0 (rawVisualProgress = 1.0)
    val startState = computeFreeCanvasOutsideCloseVisualState(1f, plan, 1080f, 2400f)
    assertFalse(startState.isButtonSlidePhase)
    assertEquals(0f, startState.tintAlpha, 0.01f)
    assertEquals(1080f, startState.morphVisual.widthPx, 0.5f)
    assertEquals(2400f, startState.morphVisual.heightPx, 0.5f)

    // Stage 1 mid: closeT = 0.45 (rawVisualProgress = 0.55)
    val midCollapse = computeFreeCanvasOutsideCloseVisualState(0.55f, plan, 1080f, 2400f)
    assertFalse(midCollapse.isButtonSlidePhase)
    assertTrue(midCollapse.tintAlpha in 0.01f..0.99f)

    // Stage 2 start: closeT = 0.62 (rawVisualProgress = 0.38)
    val slideStart = computeFreeCanvasOutsideCloseVisualState(0.38f, plan, 1080f, 2400f)
    assertTrue(slideStart.isButtonSlidePhase)
    assertEquals(1f, slideStart.tintAlpha, 0.001f)
    assertEquals(1f, slideStart.morphVisual.labelAlpha, 0.001f)
    assertEquals(27f, slideStart.morphVisual.cornerDpValue, 0.001f)
    assertEquals(plan.buttonAnchorRect.top, slideStart.morphVisual.topPx, 0.5f)

    // Stage 2 mid: closeT = 0.81 (rawVisualProgress = 0.19)
    val slideMid = computeFreeCanvasOutsideCloseVisualState(0.19f, plan, 1080f, 2400f)
    assertTrue(slideMid.isButtonSlidePhase)
    assertTrue(slideMid.morphVisual.topPx < plan.buttonAnchorRect.top)
    assertTrue(slideMid.morphVisual.topPx > plan.buttonExitRect.top)

    // Stage 2 end: closeT = 1.0 (rawVisualProgress = 0.0)
    val slideEnd = computeFreeCanvasOutsideCloseVisualState(0f, plan, 1080f, 2400f)
    assertTrue(slideEnd.isButtonSlidePhase)
    assertEquals(1f, slideEnd.slideOutProgress, 0.001f)
    assertEquals(plan.buttonExitRect.top, slideEnd.morphVisual.topPx, 0.5f)
  }

  @Test
  fun `PredictiveBackImeDismissHandler and rememberIsImeVisible compose cleanly`() {
    var observedVisible = true
    composeTestRule.setContent {
      observedVisible = rememberIsImeVisible()
      PredictiveBackImeDismissHandler(enabled = true)
    }
    composeTestRule.waitForIdle()
    assertFalse(observedVisible)
  }
}
