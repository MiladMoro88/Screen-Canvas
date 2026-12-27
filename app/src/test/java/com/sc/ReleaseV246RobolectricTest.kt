package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasSaveInfoModal
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.watercanvas.WaterCanvasDifficulty
import com.sc.watercanvas.WaterCanvasLevelGenerator
import com.sc.watercanvas.pointToSegmentDistance
import com.sc.watercanvas.segmentToSegmentDistance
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
class ReleaseV246RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `quick actions view-only pdf shows import to edit and hides save now and insert`() {
    var importClicked = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(24f, 80f, 360f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 0,
          isInfiniteCanvas = false,
          isPagedCanvas = false,
          isPdfViewMode = true,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onImportToEdit = { importClicked = true },
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
          bookmarks = listOf(FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Page 1")),
          isCurrentBookmarked = false,
          onJumpToBookmark = {},
          onAddBookmark = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("quick_actions_import_to_edit_button").performClick()
    assertTrue(importClicked)
    composeTestRule.onNodeWithTag("quick_actions_save_now_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_insert_image_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_append_page_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("Insert").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").performScrollTo().assertExists()
  }

  @Test
  fun `quick actions shows remove bookmark when current page is bookmarked`() {
    var toggled = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(24f, 80f, 360f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 0,
          isInfiniteCanvas = false,
          isPagedCanvas = true,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
          bookmarks =
            listOf(
              FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Intro"),
              FreeCanvasBookmark(id = 2L, pageNumber = 2, name = "Chapter 2"),
            ),
          isCurrentBookmarked = true,
          onJumpToBookmark = {},
          onAddBookmark = { toggled = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("quick_actions_save_now_button").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_insert_image_button").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_remove_bookmark_button").performScrollTo().performClick()
    assertTrue(toggled)
  }

  @Test
  fun `save info modal in view-only pdf mode shows import to edit instead of save now`() {
    var importClicked = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasSaveInfoModal(
          visible = true,
          visibleState = MutableTransitionState(true),
          uiState = FreeCanvasUiState(isPdfViewMode = true, pdfViewDisplayName = "Guide.pdf"),
          slot = null,
          isPdfViewMode = true,
          pdfStoragePath = "/tmp/Guide.pdf",
          currentPage = 1,
          totalPages = 3,
          bookmarks = emptyList(),
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onRenameSave = {},
          onExportAsImage = {},
          onExportAsPdf = {},
          onExportAsFile = {},
          onJumpToPage = {},
          onToggleBookmark = {},
          onRenameBookmark = { _, _ -> },
          onSaveNow = null,
          onImportToEdit = { importClicked = true },
          onDeleteSave = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("save_info_save_now_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("save_info_import_to_edit_button").performScrollTo().performClick()
    assertTrue(importClicked)
  }

  @Test
  fun `water canvas moving catch box respects easy medium hard extreme impossible rules`() {
    val seed = 4242L
    // Easy never moves even at high levels
    for (lvl in listOf(46, 55, 56, 70, 100)) {
      val easy = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.EASY, seed)
      assertFalse("Easy L$lvl must never have moving catch box", easy.targetBox.isMoving)
      assertEquals(0f, easy.targetBox.oscillationAmplitude, 0.001f)
    }

    // Medium stays stationary in first moving group (L46..55), moves slowly & small in L56+
    for (lvl in listOf(46, 50, 55)) {
      val med = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.MEDIUM, seed)
      assertFalse("Medium L$lvl (<56) must remain stationary", med.targetBox.isMoving)
    }
    val med56 = WaterCanvasLevelGenerator.generateLevel(56, WaterCanvasDifficulty.MEDIUM, seed)
    val hard56 = WaterCanvasLevelGenerator.generateLevel(56, WaterCanvasDifficulty.HARD, seed)
    val extreme56 = WaterCanvasLevelGenerator.generateLevel(56, WaterCanvasDifficulty.EXTREME, seed)
    val impossible56 =
      WaterCanvasLevelGenerator.generateLevel(56, WaterCanvasDifficulty.IMPOSSIBLE, seed)

    assertTrue("Medium L56+ must move gently", med56.targetBox.isMoving)
    assertTrue(
      "Medium L56+ amplitude (${med56.targetBox.oscillationAmplitude}) must be much smaller than Hard (${hard56.targetBox.oscillationAmplitude})",
      med56.targetBox.oscillationAmplitude < hard56.targetBox.oscillationAmplitude,
    )
    assertTrue(
      "Medium L56+ speed (${med56.targetBox.oscillationSpeedRadPerSec}) must be much slower than Hard (${hard56.targetBox.oscillationSpeedRadPerSec})",
      med56.targetBox.oscillationSpeedRadPerSec < hard56.targetBox.oscillationSpeedRadPerSec,
    )
    assertTrue(med56.targetBox.oscillationAmplitude in 36f..60f)
    assertTrue(med56.targetBox.oscillationSpeedRadPerSec in 0.45f..0.78f)

    // Hard, Extreme, Impossible preserve identical base oscillation profile
    assertEquals(hard56.targetBox.baseOscillationAmplitude, extreme56.targetBox.oscillationAmplitude, 0.01f)
    assertEquals(hard56.targetBox.baseOscillationAmplitude, impossible56.targetBox.oscillationAmplitude, 0.01f)
    assertEquals(hard56.targetBox.baseOscillationSpeedRadPerSec, extreme56.targetBox.oscillationSpeedRadPerSec, 0.01f)
    assertEquals(hard56.targetBox.baseOscillationSpeedRadPerSec, impossible56.targetBox.oscillationSpeedRadPerSec, 0.01f)

    // Switching difficulty mid-level rescales oscillation losslessly
    val easyToHard = WaterCanvasLevelGenerator.rescaleLevelForDifficulty(
      WaterCanvasLevelGenerator.generateLevel(60, WaterCanvasDifficulty.EASY, seed),
      WaterCanvasDifficulty.HARD,
    )
    assertTrue(easyToHard.targetBox.isMoving)
    val hardToEasy = WaterCanvasLevelGenerator.rescaleLevelForDifficulty(easyToHard, WaterCanvasDifficulty.EASY)
    assertFalse(hardToEasy.targetBox.isMoving)
    val easyToMed = WaterCanvasLevelGenerator.rescaleLevelForDifficulty(hardToEasy, WaterCanvasDifficulty.MEDIUM)
    assertTrue(easyToMed.targetBox.isMoving)
    assertTrue(easyToMed.targetBox.oscillationAmplitude < easyToHard.targetBox.oscillationAmplitude)
  }

  @Test
  fun `water canvas high level obstacles keep generous flowing air gaps`() {
    val seed = 9191L
    val minAirGapSeg = WaterCanvasLevelGenerator.MIN_OBSTACLE_AIR_GAP_HIGH - 0.5f
    val minAirGapCircleSeg = WaterCanvasLevelGenerator.MIN_CIRCLE_TO_SEG_AIR_GAP - 0.5f
    val minAirGapCircleCircle = WaterCanvasLevelGenerator.MIN_CIRCLE_TO_CIRCLE_AIR_GAP - 0.5f

    for (lvl in 56..110) {
      val level = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.EASY, seed)
      val groups =
        level.obstacles.map { listOf(it) } + level.curvedObstacles.map { it.segments() }
      for (i in groups.indices) {
        for (j in i + 1 until groups.size) {
          for (s1 in groups[i]) {
            for (s2 in groups[j]) {
              val airGap = segmentToSegmentDistance(s1.a, s1.b, s2.a, s2.b) - s1.halfWidth - s2.halfWidth
              assertTrue(
                "L$lvl obstacle air gap too tight ($airGap < $minAirGapSeg)",
                airGap >= minAirGapSeg,
              )
            }
          }
        }
      }
      val allSegs = groups.flatten()
      for (c in level.circles) {
        for (seg in allSegs) {
          val airGap = pointToSegmentDistance(c.center, seg.a, seg.b) - seg.halfWidth - c.radius
          assertTrue(
            "L$lvl circle-to-seg air gap too tight ($airGap < $minAirGapCircleSeg)",
            airGap >= minAirGapCircleSeg,
          )
        }
      }
      for (i in level.circles.indices) {
        for (j in i + 1 until level.circles.size) {
          val c1 = level.circles[i]
          val c2 = level.circles[j]
          val airGap = c1.center.distanceTo(c2.center) - c1.radius - c2.radius
          assertTrue(
            "L$lvl circle-to-circle air gap too tight ($airGap < $minAirGapCircleCircle)",
            airGap >= minAirGapCircleCircle,
          )
        }
      }
    }
  }
}
