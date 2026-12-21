package com.sc

import androidx.compose.ui.geometry.Rect
import com.sc.freecanvas.FreeCanvasCloseEdge
import com.sc.freecanvas.resolveFreeCanvasOutsideClosePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV228RobolectricTest {

  @Test
  fun `button occluded under top bar slides to exact button location`() {
    val underTopBar = Rect(left = 90f, top = 80f, right = 990f, bottom = 220f)
    val plan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = underTopBar,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 240f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    assertNotNull(plan)
    plan!!
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, plan.edge)
    assertTrue(plan.slidesToButtonPosition)
    assertEquals(underTopBar.top, plan.buttonExitRect.top, 0.01f)
    assertEquals(underTopBar.bottom, plan.buttonExitRect.bottom, 0.01f)
  }

  @Test
  fun `button fully scrolled above screen exits completely off-screen`() {
    val fullyAbove = Rect(left = 90f, top = -220f, right = 990f, bottom = -80f)
    val plan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = fullyAbove,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 240f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )
    assertNotNull(plan)
    plan!!
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, plan.edge)
    assertFalse(plan.slidesToButtonPosition)
    assertTrue(plan.buttonExitRect.bottom < 0f)
  }

  @Test
  fun `button partially below bottom edge slides to exact button location while fully below exits off-screen`() {
    val partialBelow = Rect(left = 90f, top = 2350f, right = 990f, bottom = 2490f)
    val partialPlan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = partialBelow,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 240f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )!!
    assertEquals(FreeCanvasCloseEdge.BELOW_VIEWPORT, partialPlan.edge)
    assertTrue(partialPlan.slidesToButtonPosition)
    assertEquals(partialBelow.top, partialPlan.buttonExitRect.top, 0.01f)

    val fullyBelow = Rect(left = 90f, top = 2450f, right = 990f, bottom = 2590f)
    val fullPlan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = fullyBelow,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 140f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 240f,
        viewportBottomInsetPx = 80f,
        anchorMarginPx = 36f,
        isClosing = true,
      )!!
    assertEquals(FreeCanvasCloseEdge.BELOW_VIEWPORT, fullPlan.edge)
    assertFalse(fullPlan.slidesToButtonPosition)
    assertTrue(fullPlan.buttonExitRect.top > 2400f)
  }
}
