package com.sc

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.sc.freecanvas.FreeCanvasDcfCodec
import com.sc.freecanvas.FreeCanvasImageItem
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasPdfStorage
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasRemovePageConfirmDialog
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.isImageCoveringViewport
import com.sc.freecanvas.isTextCoveringViewport
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV251RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun pdfAppendAndRemovePagesShiftElementsAndKeepOriginalPdfUntouched() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pdfBytes = FreeCanvasPdfStorage.createTestPdfBytes(listOf(600 to 800, 600 to 800))
    val srcTempFile = File(context.cacheDir, "v251_append_remove.pdf").apply { writeBytes(pdfBytes) }
    val repo = FreeCanvasRepository.createForTesting(context)
    try {
      runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))
      repo.setPagePreset(FreeCanvasPagePreset.A5)
      repo.setPageRotated(true)
      val imported = runBlocking { repo.importPdfFromUri(context, Uri.fromFile(srcTempFile)) }
      assertNotNull("Expected importPdfFromUri to succeed for valid synthetic PDF", imported)
      val initialDoc = repo.state.value.activePdfDocument
      assertNotNull("Expected activePdfDocument after PDF import", initialDoc)
      assertEquals(2, initialDoc!!.pages.size)
      val storedPdfFile = FreeCanvasPdfStorage.pdfFileForId(context, initialDoc.pdfFileId)
      val originalStoredBytes = storedPdfFile.readBytes()

      // Draw a stroke on page 2 (index 1)
      val p2StrokeStart = Offset(120f, initialDoc.pages[1].top + 120f)
      repo.startStrokeAtCanvasPoint(p2StrokeStart)
      repo.appendCanvasPoints(listOf(Offset(200f, initialDoc.pages[1].top + 180f)))
      repo.finishStroke()

      val inserted = repo.appendPageAfter(0)
      assertEquals(1, inserted)
      val afterAppend = repo.state.value.activePdfDocument!!
      assertEquals(3, afterAppend.pages.size)
      assertTrue(afterAppend.pages[1].isBlankAppended)
      assertEquals(-1, afterAppend.pages[1].sourcePdfPageIndex)
      assertEquals(1190f, afterAppend.pages[1].width, 0.5f)
      assertEquals(842f, afterAppend.pages[1].height, 0.5f)
      assertEquals(1, afterAppend.pages[2].sourcePdfPageIndex)

      val shiftedStroke = repo.state.value.strokes.single()
      assertTrue(shiftedStroke.points.first().y > p2StrokeStart.y + 500f)

      // DCF ZIP round-trip preserves isBlankAppended & sourcePdfPageIndex
      val slot =
        FreeCanvasSaveSlot(
          id = 50L,
          name = "PDF Edit",
          updatedAtMs = 1_700_000_000_000L,
          lightBackgroundColor = Color.White,
          darkBackgroundColor = Color(0xFF101216),
          activeBackgroundOverride = null,
          pageDecoration = FreeCanvasPageDecoration.BLANK,
          strokes = repo.state.value.strokes,
          textItems = emptyList(),
          schemaMetadataJson = afterAppend.toSchemaMetadataJson(),
        )
      val zipBytes = FreeCanvasDcfCodec.encodeDcfZipBytes(slot = slot)
      val decoded = FreeCanvasDcfCodec.decodeDcfPackage(zipBytes)
      assertNotNull(decoded)
      val parsedRoundTrip =
        FreeCanvasPdfDocument.parseFromSchemaMetadataJson(decoded!!.payloads.single().schemaMetadataJson)
      assertNotNull(parsedRoundTrip)
      assertEquals(3, parsedRoundTrip!!.pages.size)
      assertTrue(parsedRoundTrip.pages[1].isBlankAppended)
      assertEquals(1, parsedRoundTrip.pages[2].sourcePdfPageIndex)

      // Removing original page 1 only hides it in layout; original PDF file stays untouched
      assertTrue(repo.removePageAt(0))
      val afterRemove = repo.state.value.activePdfDocument!!
      assertEquals(2, afterRemove.pages.size)
      assertTrue(afterRemove.pages[0].isBlankAppended)
      assertEquals(1, afterRemove.pages[1].sourcePdfPageIndex)
      assertTrue(storedPdfFile.readBytes().contentEquals(originalStoredBytes))

      // Cannot remove the last remaining page
      assertTrue(repo.removePageAt(0))
      assertEquals(1, repo.state.value.activePdfDocument!!.pages.size)
      assertFalse(repo.removePageAt(0))
    } finally {
      srcTempFile.delete()
    }
  }

  @Test
  fun viewportCoverageGuardDisablesSelectionWhenItemFillsViewport() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val bigImage =
      FreeCanvasImageItem(
        id = 1L,
        imageFileId = "big.png",
        centerX = 500f,
        centerY = 500f,
        widthWorld = 1600f,
        heightWorld = 1600f,
        rotationDegrees = 0f,
      )
    val zoomedInState =
      FreeCanvasUiState(
        viewportSize = IntSize(400, 800),
        panOffset = Offset(-300f, -100f),
        zoom = 1f,
      )
    val zoomedOutState =
      FreeCanvasUiState(
        viewportSize = IntSize(2000, 2000),
        panOffset = Offset.Zero,
        zoom = 0.5f,
      )
    assertTrue(isImageCoveringViewport(bigImage, zoomedInState, viewW = 400f, viewH = 800f))
    assertFalse(isImageCoveringViewport(bigImage, zoomedOutState, viewW = 2000f, viewH = 2000f))

    val bigText =
      FreeCanvasTextItem(
        id = 2L,
        text = "Zoomed in heading\nSecond line\nThird line",
        centerX = 200f,
        centerY = 200f,
        fontSizeWorld = 180f,
        rotationDegrees = 0f,
      )
    assertTrue(
      isTextCoveringViewport(
        item = bigText,
        stateNow = zoomedInState.copy(panOffset = Offset(-300f, -300f), zoom = 2f),
        context = context,
        viewW = 200f,
        viewH = 200f,
      )
    )
    assertFalse(
      isTextCoveringViewport(
        item = bigText,
        stateNow = zoomedOutState.copy(zoom = 0.1f),
        context = context,
        viewW = 2000f,
        viewH = 2000f,
      )
    )
  }

  @Test
  fun quickActionsShowsRemovePageInPdfEditModeDisabledForSinglePage() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(0f, 0f, 200f, 56f),
          fallbackTopBarBottomPx = 56,
          fallbackTopBarWidthPx = 400,
          isInfiniteCanvas = false,
          isPagedCanvas = false,
          isPdfEditMode = true,
          canRemovePage = false,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onRemovePage = {},
          onInsertImage = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("quick_actions_append_page_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_remove_page_button").assertIsDisplayed().assertIsNotEnabled()
  }

  @Test
  fun removePageConfirmDialogDisplaysAndDispatchesDelete() {
    var confirmClicks = 0
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasRemovePageConfirmDialog(
          pageNumber = 2,
          isPdfCanvas = true,
          disableBlur = true,
          backdrop = null,
          onDismiss = {},
          onConfirmDelete = { confirmClicks++ },
        )
      }
    }
    composeTestRule.onNodeWithTag("remove_page_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("remove_page_confirm_delete_button").performClick()
    assertEquals(1, confirmClicks)
  }
}
