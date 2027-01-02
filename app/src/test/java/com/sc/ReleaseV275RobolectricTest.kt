package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathEngine
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseV275RobolectricTest {

  private fun strokeOf(id: Long, pts: List<Offset>, width: Float = 8f): DrawingStroke =
    DrawingStroke(id = id, points = pts, color = Color.Black, strokeWidthPx = width, tool = DrawingTool.BRUSH)

  private fun simpleEngine(
    recognizeFn: (strokes: List<HandwritingInkStroke>, areaW: Float, areaH: Float) -> List<String>,
  ): HandwritingRecognizerEngine =
    object : HandwritingRecognizerEngine {
      override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) =
        onStatus(HandwritingModelStatus.READY)

      override suspend fun recognize(
        strokes: List<HandwritingInkStroke>,
        writingAreaWidth: Float,
        writingAreaHeight: Float,
        preContext: String,
      ): String? = recognizeFn(strokes, writingAreaWidth, writingAreaHeight).firstOrNull()

      override suspend fun recognizeMathCandidates(
        strokes: List<HandwritingInkStroke>,
        writingAreaWidth: Float,
        writingAreaHeight: Float,
      ): List<String> = recognizeFn(strokes, writingAreaWidth, writingAreaHeight)

      override fun close() {}
    }

  @Test
  fun brushMathNeverDetectsBareEOrPiConstants() = runBlocking {
    // Even if ML Kit guesses "e" or "pi" for a random squiggle beside `=`, brush math must reject it.
    assertNull(FreeCanvasMathEngine.evaluateExpression("e=", allowBareConstants = false))
    assertNull(FreeCanvasMathEngine.evaluateExpression("pi=", allowBareConstants = false))
    // Keyboard typing (default allowBareConstants = true) keeps constants working.
    assertEquals("2.718282", FreeCanvasMathEngine.evaluateExpression("e=")?.resultText)
    assertEquals("3.141593", FreeCanvasMathEngine.evaluateExpression("pi=")?.resultText)

    val buf = FreeCanvasMathStrokeBuffer()
    buf.recordStroke(strokeOf(1, listOf(Offset(50f, 80f), Offset(90f, 110f), Offset(55f, 135f), Offset(95f, 132f))), 0L, 40L)
    buf.recordStroke(strokeOf(2, listOf(Offset(130f, 100f), Offset(180f, 100f))), 60L, 90L)
    buf.recordStroke(strokeOf(3, listOf(Offset(130f, 122f), Offset(180f, 122f))), 110L, 140L)

    val eEngine = simpleEngine { _, _, _ -> listOf("e") }
    assertNull("Random drawing must never trigger e=2.718282", FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), eEngine))

    val piEngine = simpleEngine { _, _, _ -> listOf("pi") }
    assertNull("Random drawing must never trigger pi=3.141593", FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), piEngine))
  }

  @Test
  fun radicalWithUnrecognizedRadicandNeverFallsBackToBareConstantE() = runBlocking {
    val engine =
      simpleEngine { strokes, _, _ ->
        // Simulate ML Kit returning "e" for whole-region fallback and empty for radicand.
        if (strokes.size >= 4) listOf("e") else emptyList()
      }

    val buf = FreeCanvasMathStrokeBuffer()
    // 1-stroke radical covering `121`
    buf.recordStroke(
      strokeOf(
        1,
        listOf(
          Offset(48f, 92f),
          Offset(62f, 126f),
          Offset(84f, 44f),
          Offset(210f, 44f),
        ),
      ),
      0L,
      50L,
    )
    // Radicand `121`
    buf.recordStroke(strokeOf(2, listOf(Offset(102f, 62f), Offset(102f, 118f))), 60L, 80L)
    buf.recordStroke(strokeOf(3, listOf(Offset(124f, 62f), Offset(154f, 62f), Offset(124f, 118f), Offset(154f, 118f))), 90L, 120L)
    buf.recordStroke(strokeOf(4, listOf(Offset(176f, 62f), Offset(176f, 118f))), 130L, 150L)
    // `=`
    buf.recordStroke(strokeOf(5, listOf(Offset(235f, 80f), Offset(285f, 80f))), 170L, 200L)
    buf.recordStroke(strokeOf(6, listOf(Offset(235f, 102f), Offset(285f, 102f))), 220L, 250L)

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNull("Unparsed sqrt(121) must never fall back to e=2.718282", analyzed)
  }

  @Test
  fun equalsDetectionIsIndependentOfStrokeOrderAndDistantStrokesDoNotRetrigger() = runBlocking {
    val engine =
      simpleEngine { strokes, _, _ ->
        val pts = strokes.first().points
        val w = pts.maxOf { it.x } - pts.minOf { it.x }
        val h = pts.maxOf { it.y } - pts.minOf { it.y }
        if (w > h * 0.5f) listOf("2") else listOf("1")
      }

    // Draw top bar of `=` FIRST, then unrelated nearby math strokes, then bottom bar of `=` 8 strokes later!
    val buf = FreeCanvasMathStrokeBuffer()
    buf.recordStroke(strokeOf(1, listOf(Offset(260f, 112f), Offset(312f, 112f))), 0L, 20L) // top bar of `=`
    buf.recordStroke(strokeOf(2, listOf(Offset(60f, 94f), Offset(96f, 94f), Offset(60f, 146f), Offset(96f, 146f))), 30L, 60L) // `2`
    buf.recordStroke(strokeOf(3, listOf(Offset(118f, 120f), Offset(158f, 120f))), 70L, 90L) // `+` h
    buf.recordStroke(strokeOf(4, listOf(Offset(138f, 100f), Offset(138f, 140f))), 100L, 120L) // `+` v
    buf.recordStroke(strokeOf(5, listOf(Offset(180f, 94f), Offset(216f, 94f), Offset(180f, 146f), Offset(216f, 146f))), 130L, 160L) // `2`
    // Random extra strokes far away to widen stroke index gap past 6
    buf.recordStroke(strokeOf(6, listOf(Offset(2400f, 2400f), Offset(2460f, 2440f))), 170L, 190L)
    buf.recordStroke(strokeOf(7, listOf(Offset(2500f, 2400f), Offset(2560f, 2460f))), 200L, 220L)
    buf.recordStroke(strokeOf(8, listOf(Offset(2600f, 2400f), Offset(2650f, 2450f))), 230L, 250L)
    buf.recordStroke(strokeOf(9, listOf(Offset(2700f, 2400f), Offset(2760f, 2450f))), 260L, 280L)
    // Bottom bar of `=` drawn LAST (index gap = 9 from stroke 1!)
    buf.recordStroke(strokeOf(10, listOf(Offset(260f, 134f), Offset(312f, 134f))), 290L, 310L)

    val analyzed =
      FreeCanvasMath2DAnalyzer.analyze2DExpression(
        buf.snapshot(),
        engine,
        preferredNearStrokeId = 10L,
      )
    assertNotNull("2+2= must detect even when `=` bars are 9 strokes apart in drawing order", analyzed)
    assertEquals("4", analyzed!!.evaluation.resultText)
    assertTrue("sourceStrokeIds must include both `=` bars and `2+2` strokes", analyzed.sourceStrokeIds.containsAll(setOf(1L, 2L, 3L, 4L, 5L, 10L)))
    assertFalse("sourceStrokeIds must exclude distant unrelated strokes", 6L in analyzed.sourceStrokeIds)

    // A distant unrelated stroke must NOT re-trigger the `=` sign at (260, 123).
    assertNull(
      "Distant stroke must not re-trigger an old '=' pair",
      FreeCanvasMath2DAnalyzer.detectEqualsSign(buf.snapshot(), preferredNearStrokeId = 9L),
    )
  }

  @Test
  fun appendedBlankPdfPageMatchesAdjacentPdfPageDimensions() {
    val repo = FreeCanvasRepository.createForTesting()
    val a4Pdf =
      FreeCanvasPdfDocument.buildFromPageSizes(
        pdfFileId = "test_a4_pdf",
        pageSizes = listOf(595f to 842f, 595f to 842f),
        sourceFileName = "sample_a4.pdf",
      )
    // Seed active PDF document via internal state copy helper in test by reflecting _state? No — use public API if present, else verify through helper.
    val stateField = FreeCanvasRepository::class.java.getDeclaredField("_state")
    stateField.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    val stateFlow = stateField.get(repo) as kotlinx.coroutines.flow.MutableStateFlow<com.sc.freecanvas.FreeCanvasUiState>
    stateFlow.value = stateFlow.value.copy(activePdfDocument = a4Pdf, isPdfViewMode = false)

    val insertedIndex = repo.appendPageAfter(0)
    assertEquals(1, insertedIndex)
    val updatedDoc = repo.state.value.activePdfDocument!!
    assertEquals(3, updatedDoc.pages.size)
    val appendedPage = updatedDoc.pages[1]
    assertTrue(appendedPage.isBlankAppended)
    assertEquals("Appended blank page width must match A4 PDF page width (595pt)", 595f, appendedPage.width, 0.1f)
    assertEquals("Appended blank page height must match A4 PDF page height (842pt)", 842f, appendedPage.height, 0.1f)
  }
}
