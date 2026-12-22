package com.sc

import com.sc.freecanvas.computeFreeCanvasCloseTopBarSlideProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV2211RobolectricTest {

  @Test
  fun `top bar slide progress is zero when shrink or sticky top bar is inactive`() {
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 0.9f,
        isShrinkActive = false,
        stickyTopBarActive = true,
        isOutsideCloseActive = false,
      ),
      0.0001f,
    )
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 0.9f,
        isShrinkActive = true,
        stickyTopBarActive = false,
        isOutsideCloseActive = true,
      ),
      0.0001f,
    )
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 1.0f,
        isShrinkActive = false,
        stickyTopBarActive = false,
        isOutsideCloseActive = false,
      ),
      0.0001f,
    )
  }

  @Test
  fun `in-viewport close ramps monotonically from 0_62 to 1_0 and reverses identically`() {
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(0f, true, true, false),
      0.0001f,
    )
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(0.62f, true, true, false),
      0.0001f,
    )

    val forward =
      listOf(0.65f, 0.72f, 0.81f, 0.90f, 1.0f).map { t ->
        computeFreeCanvasCloseTopBarSlideProgress(t, true, true, false)
      }
    for (i in 1 until forward.size) {
      assertTrue(
        "Expected monotonic increase from ${forward[i - 1]} to ${forward[i]}",
        forward[i] > forward[i - 1],
      )
    }
    assertEquals(1f, forward.last(), 0.0001f)

    // Mid-gesture reversal produces identical progress values for identical back progress.
    val midForward = computeFreeCanvasCloseTopBarSlideProgress(0.81f, true, true, false)
    val midReversed = computeFreeCanvasCloseTopBarSlideProgress(0.81f, true, true, false)
    assertEquals(midForward, midReversed, 0.0001f)
    assertEquals(
      0.5f,
      computeFreeCanvasCloseTopBarSlideProgress(0.81f, true, true, false),
      0.0001f,
    )
  }

  @Test
  fun `outside close ramps monotonically from 0_56 to 1_0 and clamps extremes`() {
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(-0.2f, true, true, true),
      0.0001f,
    )
    assertEquals(
      0f,
      computeFreeCanvasCloseTopBarSlideProgress(0.56f, true, true, true),
      0.0001f,
    )

    val pLow = computeFreeCanvasCloseTopBarSlideProgress(0.60f, true, true, true)
    val pMid = computeFreeCanvasCloseTopBarSlideProgress(0.78f, true, true, true)
    val pHigh = computeFreeCanvasCloseTopBarSlideProgress(0.95f, true, true, true)
    assertTrue(pLow > 0f)
    assertTrue(pMid > pLow)
    assertTrue(pHigh > pMid)
    assertEquals(0.5f, pMid, 0.0001f)

    // Outside close begins earlier than in-viewport close at the same closeT.
    val inViewportAt060 = computeFreeCanvasCloseTopBarSlideProgress(0.60f, true, true, false)
    assertEquals(0f, inViewportAt060, 0.0001f)
    assertTrue(pLow > inViewportAt060)

    assertEquals(
      1f,
      computeFreeCanvasCloseTopBarSlideProgress(1.0f, true, true, true),
      0.0001f,
    )
    assertEquals(
      1f,
      computeFreeCanvasCloseTopBarSlideProgress(1.35f, true, true, true),
      0.0001f,
    )
  }
}
