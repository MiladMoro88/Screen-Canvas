package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FREE_CANVAS_DEFAULT_ZOOM
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasHistorySnapshot
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasType
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.PendingFreeCanvasViewportRestore
import com.sc.freecanvas.computeFreeCanvasCenteredPan
import com.sc.freecanvas.normalizePagedCanvasBoundsForHistoryRestore
import com.sc.freecanvas.pagedCanvasStrokeRenderPageSpan
import com.sc.freecanvas.trimPagedCanvasEdgeEmptyPages
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV241RobolectricTest {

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

  private fun textOnPage(id: Long, pageIndex: Int, layout: FreeCanvasPagedLayout): FreeCanvasTextItem {
    val baseY = pageIndex * layout.pageHeight
    return FreeCanvasTextItem(
      id = id,
      text = "Note $id",
      centerX = 250f,
      centerY = baseY + 400f,
      fontSizeWorld = 24f,
      colorIndex = 0,
    )
  }

  @Test
  fun `center viewpoint and new infinite canvas both center origin at viewport middle`() {
    val repo = FreeCanvasRepository.createForTesting()
    val viewport = IntSize(1080, 2400)
    repo.updateViewportSize(viewport)
    repo.createNewInfiniteCanvasSlot()

    val expectedCenter = Offset(viewport.width / 2f, viewport.height / 2f)
    val afterCreate = repo.state.value
    assertTrue(afterCreate.isInfiniteCanvas)
    assertEquals(expectedCenter, afterCreate.panOffset)
    assertEquals(
      expectedCenter,
      computeFreeCanvasCenteredPan(
        viewportSize = viewport,
        zoom = FREE_CANVAS_DEFAULT_ZOOM,
        originCentered = true,
      ),
    )

    // Pan away and zoom, then center viewpoint (non-animated)
    repo.applyTwoFingerTransform(
      panDelta = Offset(-320f, 540f),
      zoomFactor = 2.0f,
      focalViewPoint = expectedCenter,
    )
    repo.centerViewpoint(animate = false)
    assertEquals(expectedCenter, repo.state.value.panOffset)

    // Animated center viewpoint sets exact same target
    repo.applyTwoFingerTransform(
      panDelta = Offset(180f, -410f),
      zoomFactor = 1f,
      focalViewPoint = expectedCenter,
    )
    repo.centerViewpoint(animate = true)
    assertEquals(expectedCenter, repo.state.value.pendingAnimatedPanTarget)

    // Manual pan/zoom cancels any in-flight animated pan target immediately
    val tokenBeforePan = repo.state.value.pendingAnimatedPanToken
    repo.applyTwoFingerTransform(
      panDelta = Offset(40f, -20f),
      zoomFactor = 1f,
      focalViewPoint = expectedCenter,
    )
    assertEquals(null, repo.state.value.pendingAnimatedPanTarget)
    assertTrue(repo.state.value.pendingAnimatedPanToken > tokenBeforePan)

    // Across multiple zoom levels, Center Viewpoint always maps world (0, 0) to exact viewport middle
    val zoomMultipliers = listOf(0.25f, 0.5f, 1.0f, 2.0f, 5.0f, 10.0f)
    for (targetZoom in zoomMultipliers) {
      val currentZoom = repo.state.value.zoom.coerceAtLeast(0.001f)
      repo.applyTwoFingerTransform(
        panDelta = Offset(275f, -390f),
        zoomFactor = targetZoom / currentZoom,
        focalViewPoint = Offset(120f, 340f),
      )
      repo.centerViewpoint(animate = false)
      val st = repo.state.value
      assertEquals(expectedCenter.x, st.panOffset.x, 0.01f)
      assertEquals(expectedCenter.y, st.panOffset.y, 0.01f)
      val originOnScreen = Offset(0f * st.renderScale + st.panOffset.x, 0f * st.renderScale + st.panOffset.y)
      assertEquals(expectedCenter.x, originOnScreen.x, 0.01f)
      assertEquals(expectedCenter.y, originOnScreen.y, 0.01f)
    }
  }

  @Test
  fun `paged border active stroke render span covers adjacent pages with width bleed`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 4)
    val borderStroke =
      DrawingStroke(
        id = 10L,
        points = listOf(Offset(200f, layout.pageHeight - 2f), Offset(400f, layout.pageHeight - 1f)),
        color = Color.Black,
        strokeWidthPx = 28f,
        tool = DrawingTool.BRUSH,
      )
    assertEquals(0..1, pagedCanvasStrokeRenderPageSpan(borderStroke, layout))
    // When only page 1 is visible, span still includes page 1 so the bleed renders live
    assertEquals(1..1, pagedCanvasStrokeRenderPageSpan(borderStroke, layout, minPageIndex = 1, maxPageIndex = 2))

    val multiPageBrush =
      DrawingStroke(
        id = 11L,
        points = listOf(Offset(200f, layout.pageHeight * 1.5f)),
        color = Color.Black,
        strokeWidthPx = layout.pageHeight * 2f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    assertEquals(0..2, pagedCanvasStrokeRenderPageSpan(multiPageBrush, layout))
  }

  @Test
  fun `leading empty pages trim to at most one and shift strokes texts bookmarks and pan`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 4)
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Paged",
        updatedAtMs = 1L,
        strokes = emptyList(),
        bookmarks =
          listOf(
            FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Dropped"),
            FreeCanvasBookmark(id = 2L, pageNumber = 4, name = "Drawn"),
          ),
        schemaMetadataJson = """{"canvasType":"paged","pagedLayout":${layout.toJson()}}""",
      )
    val initialPan = Offset(0f, -layout.pageHeight * 2f)
    val state =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        strokes = listOf(strokeOnPage(id = 1L, pageIndex = 3, layout = layout)),
        textItems = listOf(textOnPage(id = 2L, pageIndex = 3, layout = layout)),
        saveSlots = listOf(slot),
        activeSaveSlotId = slot.id,
        seamlessPages = true,
        zoom = 1f,
        viewportSize = IntSize(1190, 1684),
        panOffset = initialPan,
        pendingRestoreViewport = PendingFreeCanvasViewportRestore(panX = 0f, panY = -layout.pageHeight * 3f, zoom = 1f),
      )

    val trimmed = trimPagedCanvasEdgeEmptyPages(state)
    // [E, E, E, D] -> [E, D] (dropped 2 leading empty pages)
    assertEquals(2, trimmed.effectivePagedLayout?.safePageCount)
    assertEquals(layout.pageHeight + 120f, trimmed.strokes.first().points.first().y, 0.01f)
    assertEquals(layout.pageHeight + 400f, trimmed.textItems.first().centerY, 0.01f)

    val updatedSlot = trimmed.saveSlots.first()
    assertEquals(listOf("Drawn"), updatedSlot.bookmarks.map { it.name })
    assertEquals(2, updatedSlot.bookmarks.first().pageNumber)
    assertEquals(0f, trimmed.panOffset.y, 0.01f)
    assertNotNull(trimmed.pendingRestoreViewport)
    assertEquals(-layout.pageHeight, trimmed.pendingRestoreViewport!!.panY, 0.01f)
  }

  @Test
  fun `trailing and combined edge empty pages trim to at most one`() {
    val layoutTrailing = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 4)
    val trailingState =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layoutTrailing,
        strokes = listOf(strokeOnPage(id = 1L, pageIndex = 0, layout = layoutTrailing)),
      )
    val trimmedTrailing = trimPagedCanvasEdgeEmptyPages(trailingState)
    // [D, E, E, E] -> [D, E]
    assertEquals(2, trimmedTrailing.effectivePagedLayout?.safePageCount)
    assertEquals(120f, trimmedTrailing.strokes.first().points.first().y, 0.01f)

    val layoutBoth = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 5)
    val bothState =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layoutBoth,
        strokes = listOf(strokeOnPage(id = 1L, pageIndex = 2, layout = layoutBoth)),
      )
    val trimmedBoth = trimPagedCanvasEdgeEmptyPages(bothState)
    // [E, E, D, E, E] -> [E, D, E]
    assertEquals(3, trimmedBoth.effectivePagedLayout?.safePageCount)
    assertEquals(layoutBoth.pageHeight + 120f, trimmedBoth.strokes.first().points.first().y, 0.01f)
  }

  @Test
  fun `middle empty pages stay untouched and all-empty collapses to single page`() {
    val layoutMiddle = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 4)
    val middleState =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layoutMiddle,
        strokes =
          listOf(
            strokeOnPage(id = 1L, pageIndex = 0, layout = layoutMiddle),
            strokeOnPage(id = 2L, pageIndex = 3, layout = layoutMiddle),
          ),
      )
    val afterMiddleTrim = trimPagedCanvasEdgeEmptyPages(middleState)
    // [D, E, E, D] unchanged
    assertEquals(4, afterMiddleTrim.effectivePagedLayout?.safePageCount)

    val emptyState =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 5),
        strokes = emptyList(),
        textItems = emptyList(),
      )
    val afterEmptyTrim = trimPagedCanvasEdgeEmptyPages(emptyState)
    // [E, E, E, E, E] -> [E]
    assertEquals(1, afterEmptyTrim.effectivePagedLayout?.safePageCount)
  }

  @Test
  fun `undo restore expands trimmed leading page cleanly`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 3)
    val d0 = strokeOnPage(id = 1L, pageIndex = 0, layout = layout)
    val d2 = strokeOnPage(id = 2L, pageIndex = 2, layout = layout)
    val beforeErase =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        strokes = listOf(d2), // d0 just erased -> [E, E, D2]
        undoHistory = listOf(FreeCanvasHistorySnapshot(strokes = listOf(d0, d2))),
      )
    val afterTrim = trimPagedCanvasEdgeEmptyPages(beforeErase)
    // Trimmed to [E, D2] (shifted by -1 pageH); undo snapshot also shifted by -1 pageH so d0.y < 0
    assertEquals(2, afterTrim.effectivePagedLayout?.safePageCount)
    val restoredRaw =
      afterTrim.copy(
        strokes = afterTrim.undoHistory.last().strokes,
        undoHistory = emptyList(),
      )
    val restored = trimPagedCanvasEdgeEmptyPages(normalizePagedCanvasBoundsForHistoryRestore(restoredRaw))
    assertEquals(3, restored.effectivePagedLayout?.safePageCount)
    assertEquals(120f, restored.strokes.first { it.id == 1L }.points.first().y, 0.01f)
    assertEquals(2f * layout.pageHeight + 120f, restored.strokes.first { it.id == 2L }.points.first().y, 0.01f)
  }

  @Test
  fun `quick actions menu and new dialog render cleanly in v241`() {
    val visibleState = MutableTransitionState(true)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = visibleState,
          isLandscape = false,
          anchorRectInRoot = Rect(16f, 16f, 200f, 80f),
          fallbackTopBarBottomPx = 80,
          fallbackTopBarWidthPx = 80,
          isInfiniteCanvas = true,
          isPagedCanvas = false,
          isPdfViewMode = false,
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
    composeTestRule.onNodeWithTag("free_canvas_quick_actions_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_center_viewpoint_button").assertIsDisplayed()
  }

  @Test
  fun `new dialog paged canvas button renders cleanly in v241`() {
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
    composeTestRule.onNodeWithTag("free_canvas_new_paged_canvas_button").assertIsDisplayed()
  }
}
