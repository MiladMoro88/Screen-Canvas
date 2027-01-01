package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathEngine
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.HandwritingTextFormatter
import com.sc.freecanvas.MAX_MATH_RECENT_STROKES
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV273RobolectricTest {

  private fun strokeOf(
    id: Long,
    pts: List<Offset>,
    width: Float = 6f,
    tool: DrawingTool = DrawingTool.BRUSH,
  ): DrawingStroke =
    DrawingStroke(
      id = id,
      points = pts,
      color = Color.Black,
      strokeWidthPx = width,
      tool = tool,
    )

  private fun simpleEngine(
    candidatesFor: (List<HandwritingInkStroke>, Float, Float) -> List<String>,
  ): HandwritingRecognizerEngine =
    object : HandwritingRecognizerEngine {
      override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) =
        onStatus(HandwritingModelStatus.READY)

      override suspend fun recognize(
        strokes: List<HandwritingInkStroke>,
        writingAreaWidth: Float,
        writingAreaHeight: Float,
        preContext: String,
      ): String? = recognizeMathCandidates(strokes, writingAreaWidth, writingAreaHeight).firstOrNull()

      override suspend fun recognizeMathCandidates(
        strokes: List<HandwritingInkStroke>,
        writingAreaWidth: Float,
        writingAreaHeight: Float,
      ): List<String> = candidatesFor(strokes, writingAreaWidth, writingAreaHeight)

      override fun close() {}
    }

  @Test
  fun maxRecentStrokesIsCappedAt20() {
    assertEquals(20, MAX_MATH_RECENT_STROKES)
    val buffer = FreeCanvasMathStrokeBuffer()
    for (i in 1L..28L) {
      buffer.recordStroke(
        strokeOf(i, listOf(Offset(i * 10f, 100f), Offset(i * 10f + 4f, 120f))),
        startTimeMs = i * 50L,
        endTimeMs = i * 50L + 30L,
      )
    }
    assertEquals(20, buffer.snapshot().size)
    assertEquals(9L, buffer.snapshot().first().strokeId)
  }

  @Test
  fun keyboardRepeatedSuperscriptsEvaluateProperly() {
    val twoPowTwelve = FreeCanvasMathEngine.evaluateFromHandwritingLine("2¹²=", HandwritingLanguage.ENGLISH)
    assertNotNull("2¹²= must evaluate", twoPowTwelve)
    assertEquals("4096", twoPowTwelve!!.resultText)

    val twoPowTen = FreeCanvasMathEngine.evaluateFromHandwritingLine("2¹⁰=", HandwritingLanguage.ENGLISH)
    assertNotNull("2¹⁰= must evaluate", twoPowTen)
    assertEquals("1024", twoPowTen!!.resultText)

    val twoPowNegThree = FreeCanvasMathEngine.evaluateFromHandwritingLine("2⁻³=", HandwritingLanguage.ENGLISH)
    assertNotNull("2⁻³= must evaluate", twoPowNegThree)
    assertEquals("0.125", twoPowNegThree!!.resultText)

    val xSq = FreeCanvasMathEngine.evaluateFromHandwritingLine("x²=1", HandwritingLanguage.ENGLISH)
    assertNotNull("x²=1 must solve", xSq)
    assertEquals("x=±1", xSq!!.resultText)

    val pSq = FreeCanvasMathEngine.evaluateFromHandwritingLine("p²=1", HandwritingLanguage.ENGLISH)
    assertNotNull("p²=1 must solve", pSq)
    assertEquals("p=±1", pSq!!.resultText)
  }

  @Test
  fun cursiveXAndYAndOtherCursiveLettersNormalizeInTextAndMath() {
    // Cursive x forms
    assertEquals("x=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine(")(²=1", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("x=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine("χ²=1", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("x=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine("×²=1", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("x=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine("𝑥²=1", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("x=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine("𝓍²=1", HandwritingLanguage.ENGLISH)?.resultText)
    // Regular multiplication between digits must still multiply
    assertEquals("6", FreeCanvasMathEngine.evaluateFromHandwritingLine("2×3=", HandwritingLanguage.ENGLISH)?.resultText)

    // Cursive y and other cursive/script/Greek lookalike letters
    assertEquals("y=±2", FreeCanvasMathEngine.evaluateFromHandwritingLine("γ²=4", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("y=±2", FreeCanvasMathEngine.evaluateFromHandwritingLine("υ²=4", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("y=±2", FreeCanvasMathEngine.evaluateFromHandwritingLine("𝑦²=4", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("y=±2", FreeCanvasMathEngine.evaluateFromHandwritingLine("𝓎²=4", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("a=3", FreeCanvasMathEngine.evaluateFromHandwritingLine("𝑎+2=5", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("p=±1", FreeCanvasMathEngine.evaluateFromHandwritingLine("ρ²=1", HandwritingLanguage.ENGLISH)?.resultText)
    assertEquals("y", HandwritingTextFormatter.normalizeEnglishHandwritingText("𝓎"))
    assertEquals("xy", HandwritingTextFormatter.normalizeMathHandwritingText("𝓍𝓎"))
  }

  @Test
  fun brushTwoStrokeSqrtOverFourPreservesDivisionSlashAndEvaluates() = runBlocking {
    val engine =
      simpleEngine { strokes, _, _ ->
        when {
          strokes.size == 3 -> listOf("169")
          else -> listOf("4")
        }
      }

    val buf = FreeCanvasMathStrokeBuffer()
    // 2-stroke radical check mark (`\ /`) + separate horizontal roof bar above `169`
    buf.recordStroke(
      strokeOf(1, listOf(Offset(55f, 82f), Offset(68f, 118f), Offset(92f, 44f))),
      0L,
      40L,
    )
    buf.recordStroke(
      strokeOf(2, listOf(Offset(94f, 44f), Offset(225f, 44f))),
      50L,
      80L,
    )
    // Radicand `169` (3 strokes under roof bar)
    buf.recordStroke(strokeOf(3, listOf(Offset(110f, 62f), Offset(110f, 112f))), 100L, 120L)
    buf.recordStroke(
      strokeOf(4, listOf(Offset(150f, 62f), Offset(132f, 92f), Offset(152f, 112f), Offset(134f, 92f))),
      130L,
      160L,
    )
    buf.recordStroke(
      strokeOf(5, listOf(Offset(195f, 62f), Offset(175f, 68f), Offset(195f, 88f), Offset(192f, 112f))),
      170L,
      200L,
    )
    // Fraction bar below sqrt(169)
    buf.recordStroke(strokeOf(6, listOf(Offset(50f, 134f), Offset(232f, 134f))), 220L, 250L)
    // Denominator `4` below fraction bar
    buf.recordStroke(
      strokeOf(7, listOf(Offset(132f, 152f), Offset(118f, 184f), Offset(158f, 184f))),
      270L,
      300L,
    )
    // Trailing `=`
    buf.recordStroke(strokeOf(8, listOf(Offset(258f, 124f), Offset(315f, 124f))), 320L, 350L)
    buf.recordStroke(strokeOf(9, listOf(Offset(258f, 146f), Offset(315f, 146f))), 370L, 400L)

    val result = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull("2-stroke sqrt(169)/4= must evaluate", result)
    assertEquals("3.25", result!!.evaluation.resultText)
    assertTrue(
      "displayExpression must retain '/' slash: ${result.evaluation.displayExpression}",
      result.evaluation.displayExpression.contains('/'),
    )
    assertTrue(
      "displayExpression must contain '√': ${result.evaluation.displayExpression}",
      result.evaluation.displayExpression.contains('√'),
    )
  }

  @Test
  fun brushCursiveXAndYPairsAndClosedZeroAreHandledProperly() = runBlocking {
    // 1. Cursive `x` (`)` + `(`) squared = 1 -> x=±1
    val engineForX = simpleEngine { _, _, _ -> listOf("2") }
    val xBuf = FreeCanvasMathStrokeBuffer()
    // Left arc `)` bulging right
    xBuf.recordStroke(
      strokeOf(1, listOf(Offset(60f, 90f), Offset(78f, 108f), Offset(82f, 126f), Offset(78f, 144f), Offset(60f, 162f))),
      0L,
      40L,
    )
    // Right arc `(` bulging left
    xBuf.recordStroke(
      strokeOf(2, listOf(Offset(106f, 90f), Offset(88f, 108f), Offset(84f, 126f), Offset(88f, 144f), Offset(106f, 162f))),
      60L,
      100L,
    )
    // Superscript `2`
    xBuf.recordStroke(
      strokeOf(3, listOf(Offset(116f, 70f), Offset(142f, 70f), Offset(116f, 102f), Offset(144f, 102f))),
      120L,
      150L,
    )
    // `=`
    xBuf.recordStroke(strokeOf(4, listOf(Offset(168f, 118f), Offset(222f, 118f))), 170L, 200L)
    xBuf.recordStroke(strokeOf(5, listOf(Offset(168f, 140f), Offset(222f, 140f))), 220L, 250L)

    // Note: without RHS `x^2=` should not solve; add RHS `1`
    val xEqBuf = FreeCanvasMathStrokeBuffer()
    xBuf.snapshot().take(3).forEachIndexed { idx, r ->
      xEqBuf.recordStroke(strokeOf(idx + 1L, r.points), idx * 50L, idx * 50L + 30L)
    }
    xEqBuf.recordStroke(strokeOf(4, listOf(Offset(246f, 94f), Offset(246f, 158f))), 180L, 210L) // RHS `1`
    xEqBuf.recordStroke(strokeOf(5, listOf(Offset(168f, 118f), Offset(222f, 118f))), 230L, 260L) // `=`
    xEqBuf.recordStroke(strokeOf(6, listOf(Offset(168f, 140f), Offset(222f, 140f))), 280L, 310L)
    val xEngine =
      simpleEngine { strokes, w, h ->
        if (w < h * 0.55f && strokes.size == 1) listOf("1") else listOf("2")
      }
    val xRes = FreeCanvasMath2DAnalyzer.analyze2DExpression(xEqBuf.snapshot(), xEngine)
    assertNotNull("Cursive x²=1 must solve", xRes)
    assertEquals("x=±1", xRes!!.evaluation.resultText)

    // 2. Non-empty RHS safeguard: if RHS recognition returns empty, p²=1 must NEVER collapse to e=2.718282
    val badEngine =
      simpleEngine { _, _, _ ->
        listOf("e") // simulate catastrophic LHS misread as Euler's constant
      }
    val pBuf = FreeCanvasMathStrokeBuffer()
    pBuf.recordStroke(strokeOf(1, listOf(Offset(60f, 90f), Offset(60f, 175f))), 0L, 40L) // stem
    pBuf.recordStroke(strokeOf(2, listOf(Offset(62f, 92f), Offset(98f, 108f), Offset(62f, 134f))), 50L, 80L) // loop
    pBuf.recordStroke(strokeOf(3, listOf(Offset(200f, 96f), Offset(200f, 152f))), 100L, 130L) // RHS `1`
    pBuf.recordStroke(strokeOf(4, listOf(Offset(128f, 114f), Offset(180f, 114f))), 150L, 180L) // `=`
    pBuf.recordStroke(strokeOf(5, listOf(Offset(128f, 136f), Offset(180f, 136f))), 200L, 230L)
    val emptyRhsEngine =
      simpleEngine { strokes, _, _ ->
        if (strokes.size >= 2) listOf("e") else emptyList()
      }
    val pRes = FreeCanvasMath2DAnalyzer.analyze2DExpression(pBuf.snapshot(), emptyRhsEngine)
    assertNull("Non-empty RHS must never collapse to e=2.718282", pRes)

    // 3. Cursive `y` (u-cup + descender) squared = 4 -> y=±2
    val yBuf = FreeCanvasMathStrokeBuffer()
    yBuf.recordStroke(
      strokeOf(1, listOf(Offset(60f, 96f), Offset(68f, 132f), Offset(86f, 132f), Offset(96f, 96f))),
      0L,
      40L,
    ) // u-cup
    yBuf.recordStroke(
      strokeOf(2, listOf(Offset(96f, 96f), Offset(96f, 184f))),
      50L,
      80L,
    ) // descender tail
    yBuf.recordStroke(
      strokeOf(3, listOf(Offset(110f, 70f), Offset(138f, 70f), Offset(110f, 102f), Offset(140f, 102f))),
      90L,
      120L,
    ) // `²`
    yBuf.recordStroke(
      strokeOf(4, listOf(Offset(244f, 96f), Offset(232f, 134f), Offset(276f, 134f))),
      140L,
      170L,
    ) // RHS `4`
    yBuf.recordStroke(strokeOf(5, listOf(Offset(166f, 114f), Offset(216f, 114f))), 190L, 220L) // `=`
    yBuf.recordStroke(strokeOf(6, listOf(Offset(166f, 136f), Offset(216f, 136f))), 240L, 270L)
    val yEngine =
      simpleEngine { strokes, w, h ->
        // Superscript `2` is roughly square; RHS `4` is taller or we check first-stroke shape via pt count
        val ptsCount = strokes.firstOrNull()?.points?.size ?: 0
        if (ptsCount == 4) listOf("2") else listOf("4")
      }
    val yRes = FreeCanvasMath2DAnalyzer.analyze2DExpression(yBuf.snapshot(), yEngine)
    assertNotNull("Cursive y²=4 must solve", yRes)
    assertEquals("y=±2", yRes!!.evaluation.resultText)

    // 4. Closed oval `0` must be sent to ML Kit (NOT stolen as `(` or `)`)
    var zeroSentToMlKit = false
    val zeroEngine =
      simpleEngine { _, _, _ ->
        zeroSentToMlKit = true
        listOf("0")
      }
    val zeroBuf = FreeCanvasMathStrokeBuffer()
    zeroBuf.recordStroke(
      strokeOf(
        1,
        listOf(
          Offset(80f, 80f),
          Offset(60f, 112f),
          Offset(80f, 146f),
          Offset(100f, 112f),
          Offset(80f, 82f),
        ),
      ),
      0L,
      50L,
    )
    zeroBuf.recordStroke(strokeOf(2, listOf(Offset(130f, 102f), Offset(185f, 102f))), 70L, 100L)
    zeroBuf.recordStroke(strokeOf(3, listOf(Offset(130f, 124f), Offset(185f, 124f))), 120L, 150L)
    val zeroRes = FreeCanvasMath2DAnalyzer.analyze2DExpression(zeroBuf.snapshot(), zeroEngine)
    assertTrue("Closed oval `0` must be recognized by ML Kit, not swallowed as paren", zeroSentToMlKit)
    assertNotNull("0= must evaluate", zeroRes)
    assertEquals("0", zeroRes!!.evaluation.resultText)

    // Silence unused-variable warning
    assertNotNull(engineForX)
    assertNotNull(badEngine)
  }

  @Test
  fun diagonalLineIsNotMistakenForFractionOrEqualsBar() {
    val buf = FreeCanvasMathStrokeBuffer()
    buf.recordStroke(strokeOf(1, listOf(Offset(50f, 80f), Offset(80f, 140f))), 0L, 40L)
    buf.recordStroke(strokeOf(2, listOf(Offset(100f, 100f), Offset(160f, 145f))), 50L, 90L) // steep diagonal ~37°
    buf.recordStroke(strokeOf(3, listOf(Offset(100f, 125f), Offset(160f, 170f))), 100L, 140L) // steep diagonal ~37°
    assertNull(
      "Steep diagonal strokes must not trigger '=' detection",
      FreeCanvasMath2DAnalyzer.detectTrailingEqualsSign(buf.snapshot()),
    )
  }

  @Test
  fun latexGenerationAndParserWorkForFractionsRadicalsAndPowers() {
    val sqrtFrac = FreeCanvasMathEngine.evaluateExpression("sqrt(169)/4=")!!
    assertEquals("\\frac{\\sqrt{169}}{4} = 3.25", sqrtFrac.latexExpression)

    val pow = FreeCanvasMathEngine.evaluateExpression("2¹²=")!!
    assertEquals("2^{12} = 4096", pow.latexExpression)

    val eq = FreeCanvasMathEngine.evaluateExpression("x²=1")!!
    assertEquals("x^{2} = 1,\\; x = \\pm 1", eq.latexExpression)

    val piExpr = FreeCanvasMathEngine.evaluateExpression("2*pi=")!!
    assertEquals("2\\pi = 6.283185", piExpr.latexExpression)

    val parsed = com.sc.freecanvas.FreeCanvasLatexParser.parse(sqrtFrac.latexExpression)
    assertTrue("Parsed LaTeX AST must be a Group", parsed is com.sc.freecanvas.LatexNode.Group)
    val firstChild = (parsed as com.sc.freecanvas.LatexNode.Group).children.first()
    assertTrue("First LaTeX child must be Fraction", firstChild is com.sc.freecanvas.LatexNode.Fraction)
    val num = (firstChild as com.sc.freecanvas.LatexNode.Fraction).numerator
    assertTrue("Fraction numerator must be Sqrt", num is com.sc.freecanvas.LatexNode.Sqrt)
  }
}
