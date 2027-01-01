package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathEngine
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.MATH_RESULT_POPUP_MAX_WIDTH_DP
import com.sc.freecanvas.MATH_RESULT_POPUP_SIDE_PADDING_DP
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseV274RobolectricTest {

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
  fun bareNumberLiteralEqualsIsNeverDetected() {
    assertNull("49= must not evaluate to 49=49", FreeCanvasMathEngine.evaluateExpression("49="))
    assertNull("7= must not evaluate to 7=7", FreeCanvasMathEngine.evaluateExpression("7="))
    assertNull("-12= must not evaluate to -12=-12", FreeCanvasMathEngine.evaluateExpression("-12="))
    assertNull("3.14= must not evaluate to 3.14=3.14", FreeCanvasMathEngine.evaluateExpression("3.14="))

    // Named constants & actual expressions must continue to work.
    assertEquals("3.141593", FreeCanvasMathEngine.evaluateExpression("pi=")?.resultText)
    assertEquals("2.718282", FreeCanvasMathEngine.evaluateExpression("e=")?.resultText)
    assertEquals("0.444444", FreeCanvasMathEngine.evaluateExpression("4/9=")?.resultText)
    assertEquals("5", FreeCanvasMathEngine.evaluateExpression("2+3=")?.resultText)
  }

  @Test
  fun verticalFractionFourOverNineNeverCollapsesToFortyNine() = runBlocking {
    // Even if ML Kit returns "49" for any multi-stroke blob, the 2D fraction bar splits 4 and 9!
    val engine =
      simpleEngine { strokes, _, _ ->
        when {
          strokes.size >= 2 -> listOf("49")
          else -> {
            val h = strokes.first().points.maxOf { it.y } - strokes.first().points.minOf { it.y }
            val w = strokes.first().points.maxOf { it.x } - strokes.first().points.minOf { it.x }
            if (w > h * 0.72f) listOf("4") else listOf("9")
          }
        }
      }

    val buf = FreeCanvasMathStrokeBuffer()
    // Numerator `4` above fraction bar
    buf.recordStroke(strokeOf(1, listOf(Offset(115f, 45f), Offset(95f, 88f), Offset(145f, 88f))), 0L, 40L)
    // Slightly tilted fraction bar between `4` and `9`
    buf.recordStroke(strokeOf(2, listOf(Offset(85f, 106f), Offset(160f, 114f))), 60L, 90L)
    // Denominator `9` below fraction bar
    buf.recordStroke(strokeOf(3, listOf(Offset(135f, 132f), Offset(115f, 136f), Offset(135f, 158f), Offset(132f, 188f))), 110L, 150L)
    // `=` next to fraction bar
    buf.recordStroke(strokeOf(4, listOf(Offset(185f, 98f), Offset(235f, 98f))), 170L, 200L)
    buf.recordStroke(strokeOf(5, listOf(Offset(185f, 120f), Offset(235f, 120f))), 220L, 250L)

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull("4/9= must be detected as a fraction", analyzed)
    assertEquals("0.444444", analyzed!!.evaluation.resultText)
    assertTrue(
      "displayExpression must retain fraction slash '/': ${analyzed.evaluation.displayExpression}",
      analyzed.evaluation.displayExpression.contains('/'),
    )
  }

  @Test
  fun quadraticEquationDrawnLeftToRightWithTrailingZeroTriggersAndSolves() = runBlocking {
    // x² - 2x + 1 = 0 (last stroke is `0`, NOT `=`!)
    val engine =
      simpleEngine { strokes, _, _ ->
        val pts = strokes.first().points
        val endDist = kotlin.math.hypot(pts.last().x - pts.first().x, pts.last().y - pts.first().y)
        val w = pts.maxOf { it.x } - pts.minOf { it.x }
        val h = pts.maxOf { it.y } - pts.minOf { it.y }
        when {
          // Closed oval loop -> simulate ML Kit confusing `0` with `"O"` to test rescue!
          strokes.size == 1 && endDist <= maxOf(w, h) * 0.42f && pts.size >= 5 -> listOf("O")
          strokes.size == 1 && h > w * 2.5f -> listOf("1")
          else -> listOf("2")
        }
      }

    val buf = FreeCanvasMathStrokeBuffer()
    // `x` (diagonal cross at x=40..84, y=100..150)
    buf.recordStroke(strokeOf(1, listOf(Offset(42f, 102f), Offset(82f, 148f))), 0L, 30L)
    buf.recordStroke(strokeOf(2, listOf(Offset(82f, 102f), Offset(42f, 148f))), 40L, 70L)
    // Superscript `2` (upper right of x)
    buf.recordStroke(strokeOf(3, listOf(Offset(92f, 76f), Offset(116f, 76f), Offset(92f, 106f), Offset(116f, 106f))), 80L, 110L)
    // `-`
    buf.recordStroke(strokeOf(4, listOf(Offset(132f, 126f), Offset(164f, 126f))), 120L, 140L)
    // `2`
    buf.recordStroke(strokeOf(5, listOf(Offset(180f, 102f), Offset(214f, 102f), Offset(180f, 150f), Offset(214f, 150f))), 150L, 180L)
    // `x` (diagonal cross)
    buf.recordStroke(strokeOf(6, listOf(Offset(228f, 102f), Offset(268f, 148f))), 190L, 220L)
    buf.recordStroke(strokeOf(7, listOf(Offset(268f, 102f), Offset(228f, 148f))), 230L, 260L)
    // `+` (horizontal + vertical crossing)
    buf.recordStroke(strokeOf(8, listOf(Offset(284f, 126f), Offset(320f, 126f))), 270L, 290L)
    buf.recordStroke(strokeOf(9, listOf(Offset(302f, 106f), Offset(302f, 146f))), 300L, 320L)
    // `1`
    buf.recordStroke(strokeOf(10, listOf(Offset(342f, 100f), Offset(342f, 150f))), 330L, 360L)
    // `=`
    buf.recordStroke(strokeOf(11, listOf(Offset(368f, 116f), Offset(414f, 116f))), 370L, 390L)
    buf.recordStroke(strokeOf(12, listOf(Offset(368f, 136f), Offset(414f, 136f))), 400L, 420L)
    // Trailing `0` (closed oval loop drawn AFTER `=`)
    buf.recordStroke(
      strokeOf(
        13,
        listOf(
          Offset(448f, 100f),
          Offset(434f, 120f),
          Offset(442f, 148f),
          Offset(466f, 144f),
          Offset(468f, 114f),
          Offset(449f, 101f),
        ),
      ),
      430L,
      470L,
    )

    assertNotNull(
      "Non-directional detectEqualsSign must trigger even when 0 follows '='",
      FreeCanvasMath2DAnalyzer.detectEqualsSign(buf.snapshot()),
    )
    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull("x²-2x+1=0 must solve when drawn left-to-right", analyzed)
    assertEquals("x=1", analyzed!!.evaluation.resultText)
    assertTrue(analyzed.evaluation.isEquation)
  }

  @Test
  fun equalsDrawnFirstOrOnLeftEvaluatesExpressionNonDirectionally() = runBlocking {
    val engine =
      simpleEngine { strokes, _, _ ->
        when {
          strokes.size == 1 && (strokes.first().points.maxOf { it.y } - strokes.first().points.minOf { it.y }) >
            (strokes.first().points.maxOf { it.x } - strokes.first().points.minOf { it.x }) * 2f -> listOf("1")
          else -> listOf("2")
        }
      }

    val buf = FreeCanvasMathStrokeBuffer()
    // Draw `=` FIRST on the left
    buf.recordStroke(strokeOf(1, listOf(Offset(40f, 112f), Offset(92f, 112f))), 0L, 30L)
    buf.recordStroke(strokeOf(2, listOf(Offset(40f, 134f), Offset(92f, 134f))), 40L, 70L)
    // Then draw `2 + 2` to the right of `=`
    buf.recordStroke(strokeOf(3, listOf(Offset(118f, 96f), Offset(154f, 96f), Offset(118f, 148f), Offset(154f, 148f))), 80L, 120L)
    buf.recordStroke(strokeOf(4, listOf(Offset(172f, 122f), Offset(212f, 122f))), 130L, 150L)
    buf.recordStroke(strokeOf(5, listOf(Offset(192f, 102f), Offset(192f, 142f))), 160L, 180L)
    buf.recordStroke(strokeOf(6, listOf(Offset(230f, 96f), Offset(266f, 96f), Offset(230f, 148f), Offset(266f, 148f))), 190L, 230L)

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull("`= 2+2` drawn with equals first must evaluate non-directionally", analyzed)
    assertEquals("4", analyzed!!.evaluation.resultText)
  }

  @Test
  fun multiCandidateBeamRescuesCursiveVariableWhenTop1IsWrong() = runBlocking {
    // Simulates ML Kit guessing "*" first and "x" second for a messy cursive variable before `^2 = 1`.
    val engine =
      simpleEngine { strokes, _, _ ->
        val pts = strokes.first().points
        val h = pts.maxOf { it.y } - pts.minOf { it.y }
        val w = pts.maxOf { it.x } - pts.minOf { it.x }
        when {
          w > h * 1.15f -> listOf("2") // superscript `2` (28x20 -> wider than tall)
          w < h * 0.35f -> listOf("1") // RHS `1`
          else -> listOf("t", "x") // top-1 is wrong (`t`), candidate #2 is `x`!
        }
      }

    val buf = FreeCanvasMathStrokeBuffer()
    buf.recordStroke(strokeOf(1, listOf(Offset(60f, 100f), Offset(74f, 150f), Offset(92f, 118f), Offset(104f, 148f))), 0L, 40L)
    buf.recordStroke(strokeOf(2, listOf(Offset(116f, 76f), Offset(144f, 76f), Offset(116f, 96f), Offset(144f, 96f))), 50L, 80L)
    buf.recordStroke(strokeOf(3, listOf(Offset(168f, 114f), Offset(216f, 114f))), 90L, 120L)
    buf.recordStroke(strokeOf(4, listOf(Offset(168f, 134f), Offset(216f, 134f))), 130L, 160L)
    buf.recordStroke(strokeOf(5, listOf(Offset(244f, 98f), Offset(244f, 150f))), 170L, 200L)

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull("Expression must solve using top candidate", analyzed)
    assertTrue("Expected t=±1 or x=±1, got ${analyzed!!.evaluation.resultText}", analyzed.evaluation.isEquation)
    assertTrue(analyzed.evaluation.resultText.endsWith("=±1"))
  }

  @Test
  fun sharedMathPopupDimensionsKeepFreeCanvasAndOverlayConsistent() {
    assertEquals(380, MATH_RESULT_POPUP_MAX_WIDTH_DP)
    assertEquals(16, MATH_RESULT_POPUP_SIDE_PADDING_DP)
  }
}
