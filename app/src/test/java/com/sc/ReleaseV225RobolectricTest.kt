package com.sc

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.sc.drawing.DrawingUiState
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.components.freeCanvasSurroundColor
import com.sc.ui.computeSearchPopupMorphFrame
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.watercanvas.Vec2
import com.sc.watercanvas.WaterCanvasDifficulty
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterGamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV225RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `freeCanvasSurroundColor returns exact light and dark PDF surround colors`() {
    assertEquals(Color(0xFFE6E8EC), freeCanvasSurroundColor(Color.White))
    assertEquals(Color(0xFFE6E8EC), freeCanvasSurroundColor(Color(0xFFF5F5F5)))
    assertEquals(Color(0xFF0A0C10), freeCanvasSurroundColor(Color.Black))
    assertEquals(Color(0xFF0A0C10), freeCanvasSurroundColor(Color(0xFF1A1C22)))
  }

  @Test
  fun `changing water canvas difficulty clears all drawings and restores full ink`() {
    val repo = WaterCanvasRepository.createForTesting()
    val initialDifficulty = repo.state.value.difficulty
    val targetDifficulty =
      if (initialDifficulty == WaterCanvasDifficulty.HARD) WaterCanvasDifficulty.EASY
      else WaterCanvasDifficulty.HARD

    repo.startStroke(Vec2(120f, 380f))
    repo.appendWorldPoint(Vec2(240f, 380f))
    repo.appendWorldPoint(Vec2(360f, 380f))
    repo.finishStroke()

    // Ensure at least one stroke was drawn (or test with a fallback clear segment across world)
    if (repo.state.value.strokes.isEmpty()) {
      repo.startStroke(Vec2(80f, 520f))
      repo.appendWorldPoint(Vec2(220f, 520f))
      repo.appendWorldPoint(Vec2(360f, 520f))
      repo.finishStroke()
    }
    assertTrue("Expected drawn stroke before difficulty change", repo.state.value.strokes.isNotEmpty())
    assertTrue("Expected ink spent before difficulty change", repo.state.value.committedInkUsed > 0f)

    // Changing to same difficulty is a no-op
    repo.setDifficulty(initialDifficulty)
    assertTrue(repo.state.value.strokes.isNotEmpty())

    // Changing to a different difficulty wipes drawing & restores full ink
    repo.setDifficulty(targetDifficulty)
    val after = repo.state.value
    assertEquals(targetDifficulty, after.difficulty)
    assertEquals(WaterGamePhase.DRAWING, after.phase)
    assertTrue(after.strokes.isEmpty())
    assertEquals(null, after.activeStroke)
    assertTrue(after.undoHistory.isEmpty())
    assertTrue(after.redoHistory.isEmpty())
    assertEquals(0f, after.committedInkUsed, 0.001f)
    assertEquals(after.inkLimit, after.remainingInk, 0.001f)
  }

  @Test
  fun `computeSearchPopupMorphFrame expands outward from pill and fades results late`() {
    val origin = Rect(left = 32f, top = 920f, right = 1048f, bottom = 1060f)
    val targetPill = Rect(left = 48f, top = 120f, right = 1032f, bottom = 260f)
    val targetPopup = Rect(left = 24f, top = 96f, right = 1056f, bottom = 1480f)

    val start = computeSearchPopupMorphFrame(0f, origin, targetPill, targetPopup)
    val early = computeSearchPopupMorphFrame(0.25f, origin, targetPill, targetPopup)
    val end = computeSearchPopupMorphFrame(1f, origin, targetPill, targetPopup)

    assertEquals(origin.top, start.pillTopPx, 0.01f)
    assertEquals(0f, start.popupAlpha, 0.01f)
    assertEquals(0f, start.resultsAlpha, 0.01f)
    assertEquals(0f, start.scrimAlpha, 0.01f)

    assertTrue(early.popupAlpha > 0f)
    assertEquals(0f, early.resultsAlpha, 0.01f)
    assertTrue(early.pillTopPx < origin.top && early.pillTopPx > targetPill.top)

    assertEquals(targetPill.top, end.pillTopPx, 0.01f)
    assertEquals(targetPopup.left, end.popupLeftPx, 0.01f)
    assertEquals(targetPopup.height, end.popupHeightPx, 0.01f)
    assertEquals(1f, end.popupAlpha, 0.01f)
    assertEquals(1f, end.resultsAlpha, 0.01f)
    assertEquals(0.42f, end.scrimAlpha, 0.01f)
  }

  @Test
  fun `tapping search pill opens popup without scrolling main menu and filters results`() {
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
          onToggleAlignToEightAxis = {},
          onEraserSizeChange = {},
          onSaveGestureBindings = {},
          onToggleScreenAlwaysOn = {},
          onToggleAutoHideTopBarInFreeCanvas = {},
          onToggleRotateScreenIndependently = {},
          onToggleDisableBlur = {},
          onToggleEnhancedBlur = {},
          onSetSyncSettingsEnabled = {},
          onUnlockEasterEgg = {},
          onToggleEasterEgg = {},
          onForgetEasterEgg = {},
          onResetAllSettings = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val pillNode = composeTestRule.onNodeWithTag("settings_search_pill").performScrollTo()
    val boundsBeforeTap = pillNode.getUnclippedBoundsInRoot()
    pillNode.performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(450L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_search_popup_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_search_popup").assertIsDisplayed()
    val boundsAfterTap = composeTestRule.onNodeWithTag("settings_search_pill").getUnclippedBoundsInRoot()
    assertEquals(boundsBeforeTap.top.value, boundsAfterTap.top.value, 1.5f)

    composeTestRule.onNodeWithTag("settings_search_input").performTextInput("Blur")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_result_card_app_enable_blur").assertIsDisplayed()

    // Dedicated drag handle sits on top of the expanded search popup and dismisses it on swipe down
    composeTestRule.onNodeWithTag("settings_search_popup_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_search_popup_drag_handle").performTouchInput {
      swipeDown(startY = centerY, endY = centerY + 420f, durationMillis = 180L)
    }
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_search_popup_overlay").assertDoesNotExist()
  }

  @Test
  fun `swiping down on New dialog body dismisses it cleanly`() {
    var dismissed = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasNewDialog(
          resetKey = true,
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = { dismissed = true },
          onCreateNewEmptyCanvas = {},
          onImportPdf = {},
          onImportDcf = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").assertIsDisplayed()
    assertFalse(dismissed)

    // Drag down across the scrollable dialog body (not just the top handle)
    composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").performTouchInput {
      swipeDown(startY = centerY, endY = bottom + 220f, durationMillis = 200L)
    }
    composeTestRule.waitForIdle()
    assertTrue("Expected swiping down on New dialog to dismiss it", dismissed)
  }
}
