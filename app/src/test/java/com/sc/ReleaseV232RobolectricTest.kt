package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasPdfIncrementalExporter
import com.sc.freecanvas.FreeCanvasPdfPage
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.overlay.OverlayActiveToolKind
import com.sc.overlay.resolveBubbleIconOutlineColor
import com.sc.ui.FreeCanvasCard
import com.sc.ui.theme.ScreenCanvasTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV232RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `bubble icon outline appears only for extreme brush and highlighter colors`() {
    val darkWhiteOutline =
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.BRUSH,
        iconColor = Color(0xFF0A0A0A),
        isDarkTheme = true,
      )
    assertNotNull(darkWhiteOutline)
    assertEquals(Color.White.copy(alpha = 0.85f), darkWhiteOutline)

    val darkHlOutline =
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.HIGHLIGHTER,
        iconColor = Color.Black,
        isDarkTheme = true,
      )
    assertNotNull(darkHlOutline)
    assertEquals(Color.White.copy(alpha = 0.85f), darkHlOutline)

    val lightBlackOutline =
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.BRUSH,
        iconColor = Color(0xFFFDFDFD),
        isDarkTheme = false,
      )
    assertNotNull(lightBlackOutline)
    assertEquals(Color.Black.copy(alpha = 0.75f), lightBlackOutline)

    val lightHlOutline =
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.HIGHLIGHTER,
        iconColor = Color.White,
        isDarkTheme = false,
      )
    assertNotNull(lightHlOutline)
    assertEquals(Color.Black.copy(alpha = 0.75f), lightHlOutline)

    // Default yellow highlighter (luminance ~0.801) stays unbordered in light mode.
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.HIGHLIGHTER,
        iconColor = Color(0xFFFFEA00),
        isDarkTheme = false,
      )
    )
    // Medium colors stay unbordered in both themes.
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.BRUSH,
        iconColor = Color(0xFF3B82F6),
        isDarkTheme = true,
      )
    )
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.BRUSH,
        iconColor = Color(0xFF3B82F6),
        isDarkTheme = false,
      )
    )
    // Non-brush/highlighter tools never get outlined.
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.ERASER,
        iconColor = Color.Black,
        isDarkTheme = true,
      )
    )
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.TEXT,
        iconColor = Color.White,
        isDarkTheme = false,
      )
    )
    assertNull(
      resolveBubbleIconOutlineColor(
        toolKind = OverlayActiveToolKind.TOUCH,
        iconColor = Color.Black,
        isDarkTheme = true,
      )
    )
  }

  @Test
  fun `incremental PDF export passes unmodified PDF through byte for byte`() {
    val tempPdf = createSyntheticClassicPdf(pageCount = 6)
    try {
      val origBytes = tempPdf.readBytes()
      val pages =
        (0 until 6).map { i ->
          FreeCanvasPdfPage(pageIndex = i, width = 200f, height = 300f, left = 0f, top = i * 320f)
        }
      val pdfDoc =
        FreeCanvasPdfDocument(
          pdfFileId = "test_passthrough",
          sourceFileName = "sample.pdf",
          pages = pages,
          pageGap = 20f,
          totalWidth = 200f,
          totalHeight = 6 * 320f,
        )
      val out = ByteArrayOutputStream()
      val progressValues = mutableListOf<Float>()
      val ok =
        FreeCanvasPdfIncrementalExporter.tryExportIncremental(
          pdfFile = tempPdf,
          outputStream = out,
          pdfDoc = pdfDoc,
          perPageContent = pages.map { Triple(it, emptyList(), emptyList()) },
          bgColor = Color.White,
          context = null,
          uiState = FreeCanvasUiState(),
          onProgress = { progressValues.add(it) },
        )
      assertTrue(ok)
      assertArrayEquals(origBytes, out.toByteArray())
      assertTrue(progressValues.isNotEmpty())
      assertEquals(1f, progressValues.last(), 0.001f)
    } finally {
      tempPdf.delete()
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `incremental PDF export appends overlay only for modified page`() {
    val tempPdf = createSyntheticClassicPdf(pageCount = 12)
    try {
      val origBytes = tempPdf.readBytes()
      val pages =
        (0 until 12).map { i ->
          FreeCanvasPdfPage(pageIndex = i, width = 200f, height = 300f, left = 0f, top = i * 320f)
        }
      val pdfDoc =
        FreeCanvasPdfDocument(
          pdfFileId = "test_incremental",
          sourceFileName = "twelve.pdf",
          pages = pages,
          pageGap = 20f,
          totalWidth = 200f,
          totalHeight = 12 * 320f,
        )
      val targetPage = pages[3]
      val stroke =
        DrawingStroke(
          id = 1L,
          points = listOf(Offset(20f, targetPage.top + 30f), Offset(140f, targetPage.top + 120f)),
          color = Color.Red,
          strokeWidthPx = 6f,
          tool = DrawingTool.BRUSH,
        )
      val perPage =
        pages.map { page ->
          if (page.pageIndex == 3) Triple(page, listOf(stroke), emptyList<com.sc.freecanvas.FreeCanvasTextItem>())
          else Triple(page, emptyList<DrawingStroke>(), emptyList<com.sc.freecanvas.FreeCanvasTextItem>())
        }
      val out = ByteArrayOutputStream()
      val progressValues = mutableListOf<Float>()
      val ok =
        FreeCanvasPdfIncrementalExporter.tryExportIncremental(
          pdfFile = tempPdf,
          outputStream = out,
          pdfDoc = pdfDoc,
          perPageContent = perPage,
          bgColor = Color.White,
          context = null,
          uiState = FreeCanvasUiState(),
          onProgress = { progressValues.add(it) },
        )
      assertTrue(ok)
      val resultBytes = out.toByteArray()
      assertTrue(resultBytes.size > origBytes.size)
      // Original PDF prefix must remain 100% untouched byte-for-byte.
      assertArrayEquals(origBytes, resultBytes.copyOfRange(0, origBytes.size))
      val appended =
        resultBytes.copyOfRange(origBytes.size, resultBytes.size).toString(Charsets.ISO_8859_1)
      assertTrue(appended.contains("/Prev "))
      assertTrue(appended.contains("/SCAnn"))
      assertTrue(appended.contains("xref"))
      assertTrue(appended.trimEnd().endsWith("%%EOF"))
      assertEquals(1, Regex("/SCAnn\\d+\\s+\\d+\\s+0\\s+R").findAll(appended).count())
      assertEquals(1f, progressValues.last(), 0.001f)
      for (i in 1 until progressValues.size) {
        assertTrue(progressValues[i] >= progressValues[i - 1])
      }
    } finally {
      tempPdf.delete()
    }
  }

  @Test
  fun `main menu saves box renders and animates newly added save row`() {
    val stateHolder = androidx.compose.runtime.mutableStateOf(FreeCanvasUiState())
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasCard(
          freeCanvasState = stateHolder.value,
          onOpenFreeCanvas = {},
          onOpenSaveSlot = { _, _ -> },
          onClickNew = {},
          onFreeCanvasBoundsChanged = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("main_menu_free_canvas_saves_box").assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_free_canvas_empty_saves").assertIsDisplayed()

    val save1 =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Save 1",
        strokes = emptyList(),
        updatedAtMs = 1L,
      )
    composeTestRule.runOnIdle {
      stateHolder.value = stateHolder.value.copy(saveSlots = listOf(save1))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("main_menu_save_slot_0").assertIsDisplayed()
  }

  private fun createSyntheticClassicPdf(pageCount: Int): File {
    val objects = ArrayList<String>()
    // Obj 1: Catalog, Obj 2: Pages
    val pageObjNums = (0 until pageCount).map { 3 + it * 2 }
    objects.add("<< /Type /Catalog /Pages 2 0 R >>")
    objects.add(
      "<< /Type /Pages /Count $pageCount /Kids [${pageObjNums.joinToString(" ") { "$it 0 R" }}] >>"
    )
    for (i in 0 until pageCount) {
      val contentObjNum = 4 + i * 2
      val stream = "q\n0.2 0.2 0.2 rg\n10 10 40 20 re\nf\nQ\n"
      objects.add(
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 300] /Resources << >> /Contents $contentObjNum 0 R >>"
      )
      objects.add("<< /Length ${stream.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n$stream\nendstream")
    }
    val sb = StringBuilder("%PDF-1.4\n")
    val offsets = ArrayList<Int>()
    objects.forEachIndexed { idx, body ->
      offsets.add(sb.toString().toByteArray(Charsets.ISO_8859_1).size)
      sb.append("${idx + 1} 0 obj\n$body\nendobj\n")
    }
    val xrefPos = sb.toString().toByteArray(Charsets.ISO_8859_1).size
    sb.append("xref\n0 ${objects.size + 1}\n")
    sb.append("0000000000 65535 f \n")
    for (off in offsets) {
      sb.append(String.format(Locale.US, "%010d 00000 n \n", off))
    }
    sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
    val file = File.createTempFile("sc_v232_test_", ".pdf")
    file.writeBytes(sb.toString().toByteArray(Charsets.ISO_8859_1))
    return file
  }
}
