package com.sc

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.sc.drawing.DrawingUiState
import com.sc.freecanvas.FreeCanvasHost
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.computeFreeCanvasMorphVisualState
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV224RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `morph visual state starts at save slot corner radius and eases cleanly to zero`() {
    val startRect = Rect(left = 40f, top = 400f, right = 1040f, bottom = 580f)
    val start =
      computeFreeCanvasMorphVisualState(
        rawProgress = 0f,
        startRect = startRect,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        startCornerDp = 18f,
      )
    val end =
      computeFreeCanvasMorphVisualState(
        rawProgress = 1f,
        startRect = startRect,
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        startCornerDp = 18f,
      )
    assertEquals(18f, start.cornerDpValue, 0.01f)
    assertEquals(1f, start.labelAlpha, 0.01f)
    assertEquals(0f, end.cornerDpValue, 0.01f)
    assertEquals(0f, end.labelAlpha, 0.01f)
  }

  @Test
  fun `enable blur is the first item inside App settings`() {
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
    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("screen_always_on_card")
      .performScrollTo()
      .assertIsDisplayed()
    val blurBounds =
      composeTestRule.onNodeWithTag("enable_blur_card").getUnclippedBoundsInRoot()
    val screenAlwaysOnBounds =
      composeTestRule.onNodeWithTag("screen_always_on_card").getUnclippedBoundsInRoot()
    assertTrue(
      "Enable Blur should appear above Screen Always On (first item in App settings)",
      blurBounds.bottom <= screenAlwaysOnBounds.top + 4.dp,
    )
  }

  @Test
  fun `opening a save slot morphs save slot entry content with fading background overlay`() {
    composeTestRule.mainClock.autoAdvance = false
    val repo = FreeCanvasRepository.createForTesting()
    val testSlot =
      FreeCanvasSaveSlot(
        id = 1,
        name = "Chemistry Notes",
        lightBackgroundColor = Color.White,
        strokes = emptyList(),
        textItems = emptyList(),
        updatedAtMs = 1_700_000_000_000L,
      )
    val state =
      FreeCanvasUiState(
        lightBackgroundColor = Color.White,
        saveSlots = listOf(testSlot),
      )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasHost(
          visible = true,
          originBoundsInRoot = Rect(16f, 120f, 304f, 174f),
          openOriginBoundsInRoot = Rect(16f, 180f, 304f, 252f),
          openOriginSaveSlot = testSlot,
          openOriginSaveSlotIndex = 0,
          uiState = state,
          repository = repo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_morph_background_overlay").assertExists()
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_morph_save_slot_content").assertExists()
    composeTestRule.onNodeWithTag("free_canvas_morph_save_slot_content").assertIsDisplayed()
  }
}
