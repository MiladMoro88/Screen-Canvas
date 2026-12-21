package com.sc

import androidx.compose.ui.geometry.Rect
import com.sc.freecanvas.FreeCanvasCloseEdge
import com.sc.freecanvas.resolveFreeCanvasOutsideClosePlan
import com.sc.ui.components.StaticBlurInsetMode
import com.sc.ui.components.computeEstimatedStaticBlurRestingY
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

  @Test
  fun `computeEstimatedStaticBlurRestingY matches NONE, SYSTEM_BARS, and SYSTEM_BARS_AND_CUTOUT insets`() {
    val winH = 2400f
    val popupH = 800f
    val slidingY = 1900f

    // Centered dialog with no system-bar padding
    val noneY =
      computeEstimatedStaticBlurRestingY(
        windowHeightPx = winH,
        contentHeightPx = popupH,
        safeTopPx = 0f,
        safeBottomPx = 0f,
        currentTargetY = slidingY,
      )
    assertEquals(800f, noneY, 0.01f)

    // statusBars (110) + navigationBars (64) -> usable 2226 -> centered 110 + 713 = 823
    val systemBarsY =
      computeEstimatedStaticBlurRestingY(
        windowHeightPx = winH,
        contentHeightPx = popupH,
        safeTopPx = 110f,
        safeBottomPx = 64f,
        currentTargetY = slidingY,
      )
    assertEquals(823f, systemBarsY, 0.01f)

    // With taller cutout (136) + nav (64) -> usable 2200 -> centered 136 + 700 = 836
    val cutoutY =
      computeEstimatedStaticBlurRestingY(
        windowHeightPx = winH,
        contentHeightPx = popupH,
        safeTopPx = 136f,
        safeBottomPx = 64f,
        currentTargetY = slidingY,
      )
    assertEquals(836f, cutoutY, 0.01f)

    // Sanity check enum values exist
    assertEquals(3, StaticBlurInsetMode.entries.size)
  }
}
