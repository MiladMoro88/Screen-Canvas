package com.sc

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sc.drawing.DrawingUiState
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV2212RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `portrait scrolled top bar slides in cleanly and stays displayed after scroll`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          onToggleStrokeEraser = {},
          onToggleShapeAutoCorrection = {},
          onToggleDisableBlur = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Top bar is absent at the very top of the menu.
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertDoesNotExist()

    // Scroll down past the header threshold so the unified sticky top bar slides in at full opacity.
    composeTestRule.onNodeWithTag("settings_box").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
  }

  @Test
  fun `closing free canvas returns button visible without leaving host active`() {
    val freeCanvasRepo = FreeCanvasRepository.createForTesting()
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(),
          freeCanvasUiState = FreeCanvasUiState(),
          freeCanvasRepository = freeCanvasRepo,
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          onToggleStrokeEraser = {},
          onToggleShapeAutoCorrection = {},
          onToggleDisableBlur = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_close_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(900L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().assertIsDisplayed()
    assertEquals(false, freeCanvasRepo.state.value.hasUnsavedChanges)
  }
}
