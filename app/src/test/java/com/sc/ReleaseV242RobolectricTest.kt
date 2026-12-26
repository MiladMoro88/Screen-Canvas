package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasDcfCodec
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveInfoModal
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasType
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.trimPagedCanvasEdgeEmptyPages
import com.sc.ui.theme.ScreenCanvasTheme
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
class ReleaseV242RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun strokeOnPage(id: Long, pageIndex: Int, layout: FreeCanvasPagedLayout): DrawingStroke {
    val baseY = pageIndex * layout.pageHeight
    return DrawingStroke(
      id = id,
      points = listOf(Offset(100f, baseY + 120f), Offset(300f, baseY + 260f)),
      color = Color.Black,
      strokeWidthPx = 4f,
      tool = DrawingTool.BRUSH,
    )
  }

  @Test
  fun `trimPagedCanvasEdgeEmptyPages sets fade flags and animated camera targets when enabled`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 5)
    val viewport = IntSize(1080, 2400)
    val initial =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        strokes = listOf(strokeOnPage(1L, 3, layout)),
        viewportSize = viewport,
        panOffset = Offset(0f, -200f),
        zoom = 0.8f,
        lastTrimFadeToken = 2L,
      )

    val trimmed =
      trimPagedCanvasEdgeEmptyPages(
        state = initial,
        preservePanAnchoring = true,
        animateTrimTransition = true,
      )
    assertEquals(3, trimmed.effectivePagedLayout?.safePageCount)
    assertTrue(trimmed.lastTrimFadeLeading)
    assertFalse(trimmed.lastTrimFadeTrailing)
    assertEquals(3L, trimmed.lastTrimFadeToken)
    assertNotNull(trimmed.pendingAnimatedPanTarget)
    assertNull(trimmed.pendingAnimatedZoomTarget)
  }

  @Test
  fun `all empty trim with animateTrimTransition queues both pan and zoom targets`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 4)
    val viewport = IntSize(1080, 2400)
    val initial =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        strokes = emptyList(),
        viewportSize = viewport,
        panOffset = Offset(-350f, -2200f),
        zoom = 2.0f,
      )

    val trimmed =
      trimPagedCanvasEdgeEmptyPages(
        state = initial,
        preservePanAnchoring = true,
        animateTrimTransition = true,
      )
    assertEquals(1, trimmed.effectivePagedLayout?.safePageCount)
    assertTrue(trimmed.lastTrimFadeLeading)
    assertFalse(trimmed.lastTrimFadeTrailing)
    assertNotNull(trimmed.pendingAnimatedPanTarget)
    assertNotNull(trimmed.pendingAnimatedZoomTarget)
    assertEquals(Offset(-350f, -2200f), trimmed.panOffset)
    assertEquals(2.0f, trimmed.zoom, 0.0001f)
  }

  @Test
  fun `infinite canvas coordinate bookmark rounds viewport center toggles teleports renames and transfers on save`() {
    val repo = FreeCanvasRepository.createForTesting()
    val viewport = IntSize(1000, 2000)
    repo.updateViewportSize(viewport)
    repo.resetToEmptyCanvas()

    // Move viewport so center sits near (123.6, -456.4) in world coordinates
    val scale = repo.state.value.renderScale
    repo.setPanOffsetExact(Offset(500f - 123.6f * scale, 1000f - (-456.4f) * scale))
    val (cx, cy) = repo.currentInfiniteViewportCenterCoord()
    assertEquals(124, cx)
    assertEquals(-456, cy)

    // Bookmark on unsaved temporary canvas -> stored in temporaryBookmarks
    assertTrue(repo.toggleBookmarkForInfiniteCoord(cx, cy))
    val tempBm = repo.state.value.temporaryBookmarks.single()
    assertTrue(tempBm.isCoordinate)
    assertEquals(124, tempBm.coordX)
    assertEquals(-456, tempBm.coordY)
    assertEquals("(124,-456)", tempBm.name)
    assertEquals("(124,-456)", tempBm.formatCoordTag())

    // Rename temporary bookmark + temporary save
    repo.renameBookmark(tempBm.id, "Origin Spot")
    assertEquals("Origin Spot", repo.state.value.temporaryBookmarks.single().name)
    repo.renameTemporarySave("Draft Sketch")
    assertEquals("Draft Sketch", repo.state.value.temporarySaveName)

    // Blank rename falls back to coordinate tag
    repo.renameBookmark(tempBm.id, "   ")
    assertEquals("(124,-456)", repo.state.value.temporaryBookmarks.single().name)
    repo.renameBookmark(tempBm.id, "Origin Spot")

    // Saving transfers temporarySaveName & temporaryBookmarks into real slot
    val saved = repo.saveToSlot(0)
    assertNotNull(saved)
    assertEquals("Draft Sketch", saved!!.name)
    assertEquals(1, saved.bookmarks.size)
    assertEquals("Origin Spot", saved.bookmarks.single().name)
    assertTrue(repo.state.value.temporaryBookmarks.isEmpty())
    assertNull(repo.state.value.temporarySaveName)

    // Teleporting brings (124,-456) to exact screen center
    assertTrue(repo.jumpToCoordinate(124, -456, animate = false))
    val afterJump = repo.currentInfiniteViewportCenterCoord()
    assertEquals(124 to -456, afterJump)

    // Removing coordinate bookmark works cleanly
    assertFalse(repo.toggleBookmarkForInfiniteCoord(124, -456))
    assertTrue(repo.state.value.saveSlots.single().bookmarks.isEmpty())
  }

  @Test
  fun `dcf bookmarks xml round trips coordinate bookmarks without deduplicating pageNumber`() {
    val slot =
      FreeCanvasSaveSlot(
        id = 7L,
        name = "Infinite Map",
        strokes = emptyList(),
        bookmarks =
          listOf(
            FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Alpha", isCoordinate = true, coordX = 10, coordY = -20),
            FreeCanvasBookmark(id = 2L, pageNumber = 1, name = "Beta", isCoordinate = true, coordX = 500, coordY = 300),
          ),
      )

    val xml = FreeCanvasDcfCodec.encodeDcfBookmarksXml(slot)
    assertTrue(xml.contains("isCoordinate=\"true\""))
    assertTrue(xml.contains("coordX=\"10\""))
    assertTrue(xml.contains("coordY=\"-20\""))
    assertTrue(xml.contains("coordX=\"500\""))
    assertTrue(xml.contains("coordY=\"300\""))

    val decoded = FreeCanvasDcfCodec.decodeDcfBookmarksXml(xml)
    assertNotNull(decoded)
    assertEquals(2, decoded!!.size)
    assertEquals("Alpha", decoded[0].name)
    assertEquals(10, decoded[0].coordX)
    assertEquals(-20, decoded[0].coordY)
    assertTrue(decoded[0].isCoordinate)
    assertEquals("Beta", decoded[1].name)
    assertEquals(500, decoded[1].coordX)
    assertEquals(300, decoded[1].coordY)
    assertTrue(decoded[1].isCoordinate)
  }

  @Test
  fun `save info modal displays temporary save label and coordinate bookmark tags`() {
    val bm = FreeCanvasBookmark(id = 11L, pageNumber = 1, name = "My Point", isCoordinate = true, coordX = 42, coordY = -7)
    val state = FreeCanvasUiState(canvasType = FreeCanvasType.INFINITE)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasSaveInfoModal(
          visible = true,
          visibleState = MutableTransitionState(true),
          uiState = state,
          slot = null,
          isPdfViewMode = false,
          isTemporarySave = true,
          isInfiniteCanvas = true,
          currentCoordX = 42,
          currentCoordY = -7,
          showPdfExport = false,
          pdfStoragePath = null,
          currentPage = 1,
          totalPages = 1,
          bookmarks = listOf(bm),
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
          onSaveNow = {},
          onDeleteSave = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_info_temporary_save_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_info_group_location").assertExists()
    composeTestRule.onNodeWithTag("save_info_current_coords_label", useUnmergedTree = true)
      .assertTextEquals("(42,-7)")
    composeTestRule.onNodeWithTag("save_info_bookmark_tag_11", useUnmergedTree = true)
      .assertTextEquals("(42,-7)")
    composeTestRule.onNodeWithTag("save_info_rename_bookmark_11").assertExists()
  }

  @Test
  fun `quick actions menu anchors at least 10px away from top bar`() {
    val barBottomPx = 120
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          isInfiniteCanvas = true,
          isPagedCanvas = false,
          isPdfViewMode = false,
          anchorRectInRoot = Rect(24f, 20f, 360f, 100f),
          fallbackTopBarBottomPx = barBottomPx,
          fallbackTopBarWidthPx = 0,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    val bounds = composeTestRule.onNodeWithTag("free_canvas_quick_actions_menu").fetchSemanticsNode().boundsInRoot
    assertTrue("Quick Actions should start >= 10px below top bar", bounds.top >= barBottomPx + 10f)
  }

  @Test
  fun `new dialog renders high contrast paged canvas button`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasNewDialog(
          resetKey = true,
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = {},
          onCreateNewInfiniteCanvas = {},
          onCreateNewPagedCanvas = {},
          onImportPdf = {},
          onImportDcf = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_new_paged_canvas_button").assertIsDisplayed()
  }

  @Test
  fun `default paged canvas size ratio is A4`() {
    assertEquals(FreeCanvasPagePreset.A4, FreeCanvasUiState().pagePreset)
    assertEquals(FreeCanvasPagePreset.A4, FreeCanvasPagedLayout().preset)
    assertEquals(FreeCanvasPagePreset.A4, FreeCanvasPagePreset.fromName(null))
    assertEquals(FreeCanvasPagePreset.A4, FreeCanvasPagePreset.fromName("unknown"))
    val repo = FreeCanvasRepository.createForTesting()
    repo.updateViewportSize(IntSize(1080, 2400))
    val created = repo.createNewPagedCanvasSlot()
    assertEquals(FreeCanvasPagePreset.A4, created.pagedLayout?.preset)
    assertEquals(1190f, created.pagedLayout?.pageWidth ?: 0f, 0.01f)
    assertEquals(1684f, created.pagedLayout?.pageHeight ?: 0f, 0.01f)
  }
}
