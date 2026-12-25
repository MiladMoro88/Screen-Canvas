package com.sc

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FREE_CANVAS_BASE_WORLD_SCALE
import com.sc.freecanvas.FreeCanvasExportFormatDialog
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasType
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.FreeCanvasViewportExportCrop
import com.sc.freecanvas.INFINITE_CANVAS_MAX_EXPORT_PX
import com.sc.freecanvas.LEGACY_CANVAS_HALF_SPAN
import com.sc.freecanvas.PAGED_CANVAS_SEPARATED_GAP
import com.sc.freecanvas.buildCanvasPdfExportPages
import com.sc.freecanvas.exportFreeCanvasSlotToPdf
import com.sc.freecanvas.migrateLegacyCanvasSlotToInfinite
import com.sc.freecanvas.resolveInfiniteCanvasExportCrop
import com.sc.ui.theme.ScreenCanvasTheme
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
class ReleaseV240RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `legacy canvas slot migrates coordinates and saved pan to infinite origin`() {
    val zoom = 2f
    val legacyStroke =
      DrawingStroke(
        id = 1L,
        points = listOf(Offset(4100f, 3900f), Offset(4200f, 4050f)),
        color = Color.Black,
        strokeWidthPx = 4f,
        tool = DrawingTool.BRUSH,
      )
    val legacyText =
      FreeCanvasTextItem(
        id = 2L,
        text = "Hello",
        centerX = 4300f,
        centerY = 4150f,
        fontSizeWorld = 24f,
        colorIndex = 0,
      )
    val legacySlot =
      FreeCanvasSaveSlot(
        id = 10L,
        name = "Legacy",
        updatedAtMs = 1L,
        strokes = listOf(legacyStroke),
        textItems = listOf(legacyText),
        hasSavedViewport = true,
        viewportPanX = 500f,
        viewportPanY = 300f,
        viewportZoom = zoom,
        schemaMetadataJson = null,
      )

    val migrated = migrateLegacyCanvasSlotToInfinite(legacySlot)
    assertTrue(migrated.isInfiniteCanvas)
    assertEquals(FreeCanvasType.INFINITE, migrated.canvasType)

    val pt0 = migrated.strokes.first().points.first()
    assertEquals(4100f - LEGACY_CANVAS_HALF_SPAN, pt0.x, 0.01f)
    assertEquals(3900f - LEGACY_CANVAS_HALF_SPAN, pt0.y, 0.01f)

    assertEquals(4300f - LEGACY_CANVAS_HALF_SPAN, migrated.textItems.first().centerX, 0.01f)
    assertEquals(4150f - LEGACY_CANVAS_HALF_SPAN, migrated.textItems.first().centerY, 0.01f)

    val scale = zoom * FREE_CANVAS_BASE_WORLD_SCALE
    assertEquals(500f + LEGACY_CANVAS_HALF_SPAN * scale, migrated.viewportPanX, 0.1f)
    assertEquals(300f + LEGACY_CANVAS_HALF_SPAN * scale, migrated.viewportPanY, 0.1f)

    // Re-running migration is idempotent.
    val migratedAgain = migrateLegacyCanvasSlotToInfinite(migrated)
    assertEquals(migrated.strokes.first().points.first(), migratedAgain.strokes.first().points.first())
  }

  @Test
  fun `infinite canvas export uses tight bounds under 8000px and falls back to viewport over 8000px`() {
    val smallStroke =
      DrawingStroke(
        id = 1L,
        points = listOf(Offset(-200f, -100f), Offset(300f, 400f)),
        color = Color.Black,
        strokeWidthPx = 8f,
        tool = DrawingTool.BRUSH,
      )
    val viewport = FreeCanvasViewportExportCrop(left = -50f, top = -50f, right = 550f, bottom = 750f)

    val smallDecision =
      resolveInfiniteCanvasExportCrop(
        strokes = listOf(smallStroke),
        textItems = emptyList(),
        currentViewport = viewport,
        isFullImageExport = true,
      )
    assertFalse(smallDecision.usedViewportFallback)
    assertTrue(smallDecision.right - smallDecision.left <= INFINITE_CANVAS_MAX_EXPORT_PX)

    val hugeStroke =
      DrawingStroke(
        id = 2L,
        points = listOf(Offset(-5000f, 0f), Offset(5000f, 100f)),
        color = Color.Black,
        strokeWidthPx = 8f,
        tool = DrawingTool.BRUSH,
      )
    val hugeDecision =
      resolveInfiniteCanvasExportCrop(
        strokes = listOf(hugeStroke),
        textItems = emptyList(),
        currentViewport = viewport,
        isFullImageExport = true,
      )
    assertTrue(hugeDecision.usedViewportFallback)
    assertEquals(viewport.left, hugeDecision.left, 0.01f)
    assertEquals(viewport.top, hugeDecision.top, 0.01f)
    assertEquals(viewport.right, hugeDecision.right, 0.01f)
    assertEquals(viewport.bottom, hugeDecision.bottom, 0.01f)
  }

  @Test
  fun `infinite canvas rejects pdf export`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val infiniteSlot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Infinite",
        updatedAtMs = 1L,
        strokes = emptyList(),
        schemaMetadataJson = """{"canvasType":"infinite","migratedInfiniteOrigin":true}""",
      )
    assertTrue(infiniteSlot.isInfiniteCanvas)
    assertTrue(
      buildCanvasPdfExportPages(
        slot = infiniteSlot,
        fallbackBackgroundColor = Color.White,
        fallbackDecoration = FreeCanvasPageDecoration.BLANK,
        fallbackDecorationType = com.sc.freecanvas.FreeCanvasPageDecorationType.SOLID,
        preserveBackground = true,
      ).isEmpty()
    )
    val res = exportFreeCanvasSlotToPdf(context, infiniteSlot, FreeCanvasUiState())
    assertFalse(res.success)
  }

  @Test
  fun `paged canvas presets rotate dimensions and keep canonical doc coords independent of seamless toggle`() {
    val portraitA4 = FreeCanvasPagePreset.A4.resolvedSize(rotated = false)
    val landscapeA4 = FreeCanvasPagePreset.A4.resolvedSize(rotated = true)
    assertEquals(portraitA4.first, landscapeA4.second, 0.01f)
    assertEquals(portraitA4.second, landscapeA4.first, 0.01f)

    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A4, rotated = false, pageCount = 3)
    assertEquals(0f, layout.pageGap(seamless = true), 0.01f)
    assertEquals(PAGED_CANVAS_SEPARATED_GAP, layout.pageGap(seamless = false), 0.01f)

    val docYPage2 = layout.pageHeight * 1.5f
    val visualSeparated = layout.docYToVisualY(docYPage2, seamless = false)
    val visualSeamless = layout.docYToVisualY(docYPage2, seamless = true)
    assertEquals(docYPage2 + PAGED_CANVAS_SEPARATED_GAP, visualSeparated, 0.01f)
    assertEquals(docYPage2, visualSeamless, 0.01f)

    val roundTripped = FreeCanvasPagedLayout.parseFromSchemaMetadataJson(layout.toJson().toString().let { """{"canvasType":"paged","pagedLayout":$it}""" })
    assertNotNull(roundTripped)
    assertEquals(FreeCanvasPagePreset.A4, roundTripped!!.preset)
    assertEquals(3, roundTripped.safePageCount)
    assertEquals(layout.pageWidth, roundTripped.pageWidth, 0.01f)
  }

  @Test
  fun `paged canvas pdf export emits one page per layout page with isolated strokes`() {
    val layout = FreeCanvasPagedLayout(preset = FreeCanvasPagePreset.A5, rotated = false, pageCount = 2)
    val s1 =
      DrawingStroke(
        id = 1L,
        points = listOf(Offset(100f, 100f), Offset(200f, 200f)),
        color = Color.Black,
        strokeWidthPx = 4f,
        tool = DrawingTool.BRUSH,
      )
    val s2 =
      DrawingStroke(
        id = 2L,
        points = listOf(Offset(100f, layout.pageHeight + 120f), Offset(220f, layout.pageHeight + 240f)),
        color = Color.Blue,
        strokeWidthPx = 4f,
        tool = DrawingTool.BRUSH,
      )
    val slot =
      FreeCanvasSaveSlot(
        id = 2L,
        name = "Notes",
        updatedAtMs = 1L,
        strokes = listOf(s1, s2),
        schemaMetadataJson = """{"canvasType":"paged","pagedLayout":${layout.toJson()}}""",
      )

    val pages =
      buildCanvasPdfExportPages(
        slot = slot,
        fallbackBackgroundColor = Color.White,
        fallbackDecoration = FreeCanvasPageDecoration.BLANK,
        fallbackDecorationType = com.sc.freecanvas.FreeCanvasPageDecorationType.SOLID,
        preserveBackground = true,
      )
    assertEquals(2, pages.size)
    assertTrue(pages[0].isPagedCanvas)
    assertEquals(listOf(1L), pages[0].strokes.map { it.id })
    assertEquals(listOf(2L), pages[1].strokes.map { it.id })
  }

  @Test
  fun `new dialog shows both Infinite and Paged canvas buttons`() {
    var infiniteClicked = false
    var pagedClicked = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasNewDialog(
          resetKey = true,
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = {},
          onCreateNewInfiniteCanvas = { infiniteClicked = true },
          onCreateNewPagedCanvas = { pagedClicked = true },
          onImportPdf = {},
          onImportDcf = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("free_canvas_new_paged_canvas_button").assertIsDisplayed().performClick()
    assertTrue(infiniteClicked)
    assertTrue(pagedClicked)
  }

  @Test
  fun `export format dialog hides pdf button for infinite canvas`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasExportFormatDialog(
          slotName = "Infinite",
          showPdfExport = false,
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = {},
          onExportAsImage = {},
          onExportAsPdf = {},
          onExportAsFile = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("free_canvas_export_as_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_export_as_pdf_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_export_as_file_button").assertIsDisplayed()
  }

  @Test
  fun `quick actions menu shows viewpoint only on infinite and append page only on paged`() {
    val visibleInfinite = MutableTransitionState(true)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = visibleInfinite,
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
    composeTestRule.onNodeWithTag("quick_actions_save_now_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_center_viewpoint_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_append_page_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_insert_image_button").assertIsDisplayed()
  }

  @Test
  fun `quick actions menu on paged canvas shows append page and hides viewpoint`() {
    val visiblePaged = MutableTransitionState(true)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = visiblePaged,
          isLandscape = false,
          anchorRectInRoot = Rect(16f, 16f, 200f, 80f),
          fallbackTopBarBottomPx = 80,
          fallbackTopBarWidthPx = 80,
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
        )
      }
    }
    composeTestRule.onNodeWithTag("quick_actions_save_now_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_center_viewpoint_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_actions_append_page_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_insert_image_button").assertIsDisplayed()
  }
}
