package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasCloseEdge
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasPdfPage
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.filterStrokesForPdfPage
import com.sc.freecanvas.resolveFreeCanvasOutsideClosePlan
import com.sc.freecanvas.writeAnnotatedPdfSlotToStream
import com.sc.overlay.OverlayDoubleTapGuard
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV2210RobolectricTest {

  @Test
  fun `enableTouchMode keeps touch mode active on repeated clicks in DrawingRepository and FreeCanvasRepository`() {
    val drawingRepo = DrawingRepository.createForTesting()
    drawingRepo.selectTool(DrawingTool.BRUSH)
    assertFalse(drawingRepo.state.value.isScreenInteractable)

    drawingRepo.enableTouchMode()
    assertTrue(drawingRepo.state.value.isScreenInteractable)

    // Repeated clicks must stay in touch mode instead of returning to Brush
    drawingRepo.enableTouchMode()
    assertTrue(drawingRepo.state.value.isScreenInteractable)

    // Gesture toggleTouchMode still switches back
    drawingRepo.toggleTouchMode()
    assertFalse(drawingRepo.state.value.isScreenInteractable)

    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.selectTool(DrawingTool.BRUSH)
    assertFalse(freeRepo.state.value.isTouchMode)

    assertTrue(freeRepo.enableTouchMode())
    assertTrue(freeRepo.state.value.isTouchMode)

    assertTrue(freeRepo.enableTouchMode())
    assertTrue(freeRepo.state.value.isTouchMode)

    freeRepo.toggleTouchMode()
    assertFalse(freeRepo.state.value.isTouchMode)
  }

  @Test
  fun `resolveFreeCanvasOutsideClosePlan handles landscape and portrait edge variants`() {
    // Landscape (no sticky top bar): occluded top button still slides completely off-screen upward
    val landscapeAbove =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(40f, -20f, 300f, 80f),
        fullWidthPx = 2400f,
        fullHeightPx = 1080f,
        defaultHeightPx = 100f,
        stickyTopBarActive = false,
        stickyTopBarBottomPx = 0f,
        viewportBottomInsetPx = 0f,
        anchorMarginPx = 24f,
        isClosing = true,
      )
    assertNotNull(landscapeAbove)
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, landscapeAbove!!.edge)
    assertFalse(landscapeAbove.slidesToButtonPosition)
    assertTrue(landscapeAbove.buttonExitRect.bottom <= 0f)

    // Landscape below viewport: fully off-screen slides completely below fullHeightPx
    val landscapeBelow =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(40f, 1180f, 300f, 1280f),
        fullWidthPx = 2400f,
        fullHeightPx = 1080f,
        defaultHeightPx = 100f,
        stickyTopBarActive = false,
        stickyTopBarBottomPx = 0f,
        viewportBottomInsetPx = 0f,
        anchorMarginPx = 24f,
        isClosing = true,
      )
    assertNotNull(landscapeBelow)
    assertEquals(FreeCanvasCloseEdge.BELOW_VIEWPORT, landscapeBelow!!.edge)
    assertFalse(landscapeBelow.slidesToButtonPosition)
    assertTrue(landscapeBelow.buttonExitRect.top >= 1080f)

    // Portrait under sticky top bar: slides to exact button top position under top bar
    val portraitUnderTopBar =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(40f, 60f, 300f, 160f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 100f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 0f,
        anchorMarginPx = 24f,
        isClosing = true,
      )
    assertNotNull(portraitUnderTopBar)
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, portraitUnderTopBar!!.edge)
    assertTrue(portraitUnderTopBar.slidesToButtonPosition)
    assertEquals(60f, portraitUnderTopBar.buttonExitRect.top, 0.01f)

    // Portrait fully above screen: slides completely off-screen upward
    val portraitFullyAbove =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = Rect(40f, -200f, 300f, -100f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 100f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        viewportBottomInsetPx = 0f,
        anchorMarginPx = 24f,
        isClosing = true,
      )
    assertNotNull(portraitFullyAbove)
    assertEquals(FreeCanvasCloseEdge.ABOVE_VIEWPORT, portraitFullyAbove!!.edge)
    assertFalse(portraitFullyAbove.slidesToButtonPosition)
    assertTrue(portraitFullyAbove.buttonExitRect.bottom <= 0f)
  }

  @Test
  fun `OverlayDoubleTapGuard excludes Undo and Redo button bounds while allowing taps elsewhere`() {
    val guard = OverlayDoubleTapGuard()
    val undoKey = Any()
    val redoKey = Any()
    guard.updateExcludedRect(undoKey, Rect(100f, 200f, 180f, 280f))
    guard.updateExcludedRect(redoKey, Rect(100f, 290f, 180f, 370f))

    assertTrue(guard.isWindowPointExcluded(140f, 240f))
    assertTrue(guard.isWindowPointExcluded(140f, 330f))
    assertFalse(guard.isWindowPointExcluded(140f, 150f))
    assertFalse(guard.isWindowPointExcluded(40f, 240f))

    guard.removeExcludedRect(undoKey)
    assertFalse(guard.isWindowPointExcluded(140f, 240f))
    assertTrue(guard.isWindowPointExcluded(140f, 330f))
  }

  @Test
  fun `filterStrokesForPdfPage excludes out-of-page drawings and writeAnnotatedPdfSlotToStream writes valid PDF`() {
    val page1 = FreeCanvasPdfPage(pageIndex = 0, left = 100f, top = 0f, width = 600f, height = 800f)
    val page2 = FreeCanvasPdfPage(pageIndex = 1, left = 100f, top = 840f, width = 600f, height = 800f)
    val insidePage1 =
      DrawingStroke(
        id = 1L,
        tool = DrawingTool.BRUSH,
        color = Color.Black,
        strokeWidthPx = 4f,
        points = listOf(Offset(200f, 200f), Offset(300f, 300f)),
      )
    val outsideBoth =
      DrawingStroke(
        id = 2L,
        tool = DrawingTool.BRUSH,
        color = Color.Red,
        strokeWidthPx = 4f,
        points = listOf(Offset(1000f, 200f), Offset(1100f, 300f)),
      )

    val filteredPage1 = filterStrokesForPdfPage(listOf(insidePage1, outsideBoth), page1)
    assertEquals(listOf(1L), filteredPage1.map { it.id })

    val filteredPage2 = filterStrokesForPdfPage(listOf(insidePage1, outsideBoth), page2)
    assertTrue(filteredPage2.isEmpty())

    val pdfDoc =
      FreeCanvasPdfDocument(
        pdfFileId = "missing_test_pdf",
        totalWidth = 800f,
        totalHeight = 1640f,
        pageGap = 40f,
        pages = listOf(page1, page2),
      )
    val slot =
      FreeCanvasSaveSlot(
        id = 99L,
        name = "AnnotatedDoc",
        updatedAtMs = 1L,
        strokes = listOf(insidePage1, outsideBoth),
        schemaMetadataJson = pdfDoc.toSchemaMetadataJson(),
      )
    val out = ByteArrayOutputStream()
    writeAnnotatedPdfSlotToStream(
      outputStream = out,
      slot = slot,
      uiState = FreeCanvasUiState(),
      context = null,
    )
    val pdfBytes = out.toByteArray()
    val header = pdfBytes.decodeToString(startIndex = 0, endIndex = minOf(pdfBytes.size, 8))
    assertTrue("Expected valid %PDF- header but got: $header", header.startsWith("%PDF-"))
    assertTrue("Expected non-empty PDF bytes", pdfBytes.size > 200)
  }
}
