package com.sc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.sc.ui.components.BackdropBlurMode
import com.sc.ui.components.LocalEnhancedBlurEnabled
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.computeBackdropSliceTransform
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.components.resolveBackdropBlurMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV229RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `resolveBackdropBlurMode enforces live blur for enhanced on and always-live chrome`() {
    assertEquals(
      BackdropBlurMode.LIVE,
      resolveBackdropBlurMode(enhancedBlurEnabled = true, alwaysLive = false),
    )
    assertEquals(
      BackdropBlurMode.LIVE,
      resolveBackdropBlurMode(enhancedBlurEnabled = true, alwaysLive = true),
    )
    assertEquals(
      BackdropBlurMode.LIVE,
      resolveBackdropBlurMode(enhancedBlurEnabled = false, alwaysLive = true),
    )
    assertEquals(
      BackdropBlurMode.SNAPSHOT_TRACKED,
      resolveBackdropBlurMode(enhancedBlurEnabled = false, alwaysLive = false),
    )
  }

  @Test
  fun `computeBackdropSliceTransform aligns unscaled slides, scales, and non-zero origins`() {
    // Pure slide down over origin (0, 0)
    val slide =
      computeBackdropSliceTransform(
        backdropOriginInWindow = Offset.Zero,
        targetTopLeftInWindow = Offset(120f, 640f),
        targetBottomRightInWindow = Offset(920f, 1440f),
        targetLocalWidth = 800f,
        targetLocalHeight = 800f,
      )
    assertEquals(1f, slide.scaleX, 0.001f)
    assertEquals(1f, slide.scaleY, 0.001f)
    assertEquals(-120f, slide.translateX, 0.001f)
    assertEquals(-640f, slide.translateY, 0.001f)

    // Popup visually scaled to 0.5x horizontally and 0.8x vertically with non-zero backdrop origin
    val scaled =
      computeBackdropSliceTransform(
        backdropOriginInWindow = Offset(40f, 100f),
        targetTopLeftInWindow = Offset(200f, 500f),
        targetBottomRightInWindow = Offset(400f, 900f),
        targetLocalWidth = 400f,
        targetLocalHeight = 500f,
      )
    assertEquals(2f, scaled.scaleX, 0.001f)
    assertEquals(1.25f, scaled.scaleY, 0.001f)
    assertEquals(-160f, scaled.translateX, 0.001f)
    assertEquals(-400f, scaled.translateY, 0.001f)

    // Degenerate zero-size window rect safely falls back to unit scale
    val degenerate =
      computeBackdropSliceTransform(
        backdropOriginInWindow = Offset.Zero,
        targetTopLeftInWindow = Offset(10f, 20f),
        targetBottomRightInWindow = Offset(10f, 20f),
        targetLocalWidth = 300f,
        targetLocalHeight = 200f,
      )
    assertEquals(1f, degenerate.scaleX, 0.001f)
    assertEquals(1f, degenerate.scaleY, 0.001f)
    assertEquals(-10f, degenerate.translateX, 0.001f)
    assertEquals(-20f, degenerate.translateY, 0.001f)
  }

  @Test
  fun `liveBackdropBlur composes cleanly across enhanced on, off, and alwaysLive modes`() {
    composeTestRule.setContent {
      val backdrop = rememberBackdropCaptureState()
      Box(Modifier.fillMaxSize().captureBackdrop(backdrop, active = true)) {
        CompositionLocalProvider(LocalEnhancedBlurEnabled provides true) {
          Box(
            Modifier.size(120.dp)
              .liveBackdropBlur(backdrop = backdrop, enabled = true, alwaysLive = false)
              .testTag("blur_enhanced_on_popup")
          )
        }
        CompositionLocalProvider(LocalEnhancedBlurEnabled provides false) {
          Box(
            Modifier.size(120.dp)
              .liveBackdropBlur(backdrop = backdrop, enabled = true, alwaysLive = false)
              .testTag("blur_enhanced_off_popup")
          )
          Box(
            Modifier.size(120.dp)
              .liveBackdropBlur(backdrop = backdrop, enabled = true, alwaysLive = true)
              .testTag("blur_enhanced_off_topbar")
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("blur_enhanced_on_popup").assertExists()
    composeTestRule.onNodeWithTag("blur_enhanced_off_popup").assertExists()
    composeTestRule.onNodeWithTag("blur_enhanced_off_topbar").assertExists()
  }
}
