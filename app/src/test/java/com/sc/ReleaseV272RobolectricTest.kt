package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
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
class ReleaseV272RobolectricTest {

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

  private fun recognizerReturning(mapByFirstPtY: (Float, Float, Float) -> String): HandwritingRecognizerEngine =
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
      ): List<String> {
        val allPts = strokes.flatMap { it.points }
        val minY = allPts.minOfOrNull { it.y } ?: 0f
        return listOf(mapByFirstPtY(writingAreaWidth, writingAreaHeight, minY))
      }

      override fun close() {}
    }

  @Test
  fun erasedStrokesAreImmediatelyForgottenInFreeCanvas() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.setMathFunctionsDetection(true)
    repo.setStrokeEraserEnabled(true)

    // Draw stroke 1 ("old expression")
    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(100f, 180f)))
    repo.finishStroke()
    // Draw stroke 2 ("keep me")
    repo.startStrokeAtCanvasPoint(Offset(300f, 100f))
    repo.appendCanvasPoints(listOf(Offset(300f, 180f)))
    repo.finishStroke()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)

    // Stroke-erase stroke 1
    repo.selectTool(DrawingTool.ERASER)
    repo.startStrokeAtCanvasPoint(Offset(100f, 140f))
    repo.appendCanvasPoints(listOf(Offset(104f, 140f)))
    repo.finishStroke()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)
    assertEquals(300f, repo.mathStrokeBuffer.snapshot().first().points.first().x, 1f)

    // Area-erase stroke 2
    repo.setStrokeEraserEnabled(false)
    repo.startStrokeAtCanvasPoint(Offset(298f, 140f))
    repo.appendCanvasPoints(listOf(Offset(304f, 140f)))
    repo.finishStroke()
    assertTrue("Area-erased stroke must be removed from mathStrokeBuffer", repo.mathStrokeBuffer.snapshot().isEmpty())

    // Clear / resetCanvasSession / resetToEmptyCanvas clear buffer and pending candidate
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(120f, 160f)))
    repo.finishStroke()
    repo.startStrokeAtCanvasPoint(Offset(150f, 120f))
    repo.appendCanvasPoints(listOf(Offset(210f, 120f)))
    repo.finishStroke()
    repo.startStrokeAtCanvasPoint(Offset(150f, 145f))
    repo.appendCanvasPoints(listOf(Offset(210f, 145f)))
    repo.finishStroke()
    assertNotNull(repo.brushMathCandidate.value)

    repo.clearCanvas()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)

    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(120f, 160f)))
    repo.finishStroke()
    repo.resetCanvasSession()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)

    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(120f, 160f)))
    repo.finishStroke()
    repo.resetToEmptyCanvas()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)
  }

  @Test
  fun erasedAndUndoneStrokesAreForgottenInOverlayDrawingRepository() {
    val repo = DrawingRepository.createForTesting()
    repo.setMathFunctionsDetection(true)
    repo.setStrokeEraserEnabled(true)

    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(listOf(Offset(100f, 180f)))
    repo.finishStroke()
    repo.startStroke(Offset(300f, 100f))
    repo.appendPoints(listOf(Offset(300f, 180f)))
    repo.finishStroke()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)

    // Stroke-erase first stroke
    repo.selectTool(DrawingTool.ERASER)
    repo.startStroke(Offset(100f, 140f))
    repo.appendPoints(listOf(Offset(105f, 140f)))
    repo.finishStroke()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)

    // Area-erase second stroke
    repo.setStrokeEraserEnabled(false)
    repo.startStroke(Offset(298f, 140f))
    repo.appendPoints(listOf(Offset(305f, 140f)))
    repo.finishStroke()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())

    // Draw stroke + undo removes it from buffer; redo puts it back
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(50f, 50f))
    repo.appendPoints(listOf(Offset(90f, 120f)))
    repo.finishStroke()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)

    repo.undo()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)

    repo.redo()
    assertEquals("Redo must restore brush stroke into mathStrokeBuffer", 1, repo.mathStrokeBuffer.snapshot().size)
  }

  @Test
  fun undoAndRedoRestoreAndRemoveBrushAndErasedStrokesInFreeCanvas() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.setMathFunctionsDetection(true)
    repo.setStrokeEraserEnabled(true)

    // Draw stroke A and B
    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(100f, 180f)))
    repo.finishStroke()
    repo.startStrokeAtCanvasPoint(Offset(200f, 100f))
    repo.appendCanvasPoints(listOf(Offset(200f, 180f)))
    repo.finishStroke()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)

    // Undo stroke B -> buffer drops to 1; redo -> back to 2
    repo.undo()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)
    repo.redo()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)

    // Stroke-erase A -> drops to 1; undo erase -> restores A (back to 2)
    repo.selectTool(DrawingTool.ERASER)
    repo.startStrokeAtCanvasPoint(Offset(100f, 140f))
    repo.appendCanvasPoints(listOf(Offset(104f, 140f)))
    repo.finishStroke()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)
    repo.undo()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)

    // Area-erase B -> drops to 1; undo area erase -> restores B (back to 2)
    repo.setStrokeEraserEnabled(false)
    repo.startStrokeAtCanvasPoint(Offset(198f, 140f))
    repo.appendCanvasPoints(listOf(Offset(204f, 140f)))
    repo.finishStroke()
    assertEquals(1, repo.mathStrokeBuffer.snapshot().size)
    repo.undo()
    assertEquals(2, repo.mathStrokeBuffer.snapshot().size)
  }

  @Test
  fun fractionDenominatorPowerDetectsTwoSquaredAcrossSnugAndOverhangingLayouts() = runBlocking {
    val engine =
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
        ): List<String> {
          // Assert the base `2` and exponent `²` were NEVER merged into a single cluster!
          if (strokes.size != 1) return listOf("2") // simulate ML Kit dropping superscript when merged
          // Identify numerator `1` (narrow aspect) vs `2` / `²`
          val rawW = writingAreaWidth
          val rawH = writingAreaHeight
          return if (rawW < rawH * 0.65f) listOf("1") else listOf("2")
        }

        override fun close() {}
      }

    // Case A: Snug `2²` right next to base `2` and rising close to the fraction bar
    val snug = FreeCanvasMathStrokeBuffer()
    snug.recordStroke(strokeOf(1, listOf(Offset(145f, 45f), Offset(145f, 95f))), 0L, 40L) // "1"
    snug.recordStroke(strokeOf(2, listOf(Offset(95f, 110f), Offset(215f, 110f))), 60L, 90L) // bar
    snug.recordStroke(strokeOf(3, listOf(Offset(115f, 128f), Offset(160f, 128f), Offset(115f, 180f), Offset(162f, 180f))), 110L, 150L) // "2"
    // `²`: snug horizontally (gap = 4px), slightly touching bar line (minY = 104 < barY 110, centerY = 123 > barY)
    snug.recordStroke(strokeOf(4, listOf(Offset(166f, 104f), Offset(196f, 104f), Offset(166f, 142f), Offset(198f, 142f))), 170L, 200L) // "²"
    snug.recordStroke(strokeOf(5, listOf(Offset(240f, 98f), Offset(295f, 98f))), 220L, 250L) // "="
    snug.recordStroke(strokeOf(6, listOf(Offset(240f, 122f), Offset(295f, 122f))), 270L, 300L)

    val resSnug = FreeCanvasMath2DAnalyzer.analyze2DExpression(snug.snapshot(), engine)
    assertNotNull("Snug 1/2^2 fraction must evaluate", resSnug)
    assertEquals("0.25", resSnug!!.evaluation.resultText)

    // Case B: `²` overhanging past the right edge of the fraction bar
    val overhang = FreeCanvasMathStrokeBuffer()
    overhang.recordStroke(strokeOf(1, listOf(Offset(145f, 45f), Offset(145f, 95f))), 0L, 40L) // "1"
    overhang.recordStroke(strokeOf(2, listOf(Offset(100f, 110f), Offset(195f, 110f))), 60L, 90L) // shorter bar
    overhang.recordStroke(strokeOf(3, listOf(Offset(130f, 130f), Offset(176f, 130f), Offset(130f, 184f), Offset(178f, 184f))), 110L, 150L) // "2"
    // `²` sits past bar.maxX (centerX = 204 > 195 + 9.5)
    overhang.recordStroke(strokeOf(4, listOf(Offset(188f, 116f), Offset(218f, 116f), Offset(188f, 150f), Offset(220f, 150f))), 170L, 200L) // "²"
    overhang.recordStroke(strokeOf(5, listOf(Offset(250f, 98f), Offset(305f, 98f))), 220L, 250L) // "="
    overhang.recordStroke(strokeOf(6, listOf(Offset(250f, 122f), Offset(305f, 122f))), 270L, 300L)

    val resOverhang = FreeCanvasMath2DAnalyzer.analyze2DExpression(overhang.snapshot(), engine)
    assertNotNull("Overhanging 1/2^2 fraction must evaluate", resOverhang)
    assertEquals("0.25", resOverhang!!.evaluation.resultText)
  }

  @Test
  fun consecutiveSuperscriptDigitsMergeIntoSingleExponent() = runBlocking {
    val engine =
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
        ): List<String> {
          if (strokes.size == 2) return listOf("10")
          if (strokes.size != 1) return listOf("2")
          return when {
            writingAreaWidth < writingAreaHeight * 0.55f -> listOf("1")
            writingAreaWidth < writingAreaHeight * 0.85f -> listOf("0")
            else -> listOf("2")
          }
        }

        override fun close() {}
      }

    val buf = FreeCanvasMathStrokeBuffer()
    buf.recordStroke(strokeOf(1, listOf(Offset(60f, 100f), Offset(115f, 100f), Offset(60f, 165f), Offset(118f, 165f))), 0L, 40L) // "2"
    buf.recordStroke(strokeOf(2, listOf(Offset(130f, 82f), Offset(130f, 118f))), 60L, 90L) // "1"
    buf.recordStroke(strokeOf(3, listOf(Offset(145f, 82f), Offset(168f, 82f), Offset(168f, 118f), Offset(145f, 118f))), 110L, 140L) // "0"
    buf.recordStroke(strokeOf(4, listOf(Offset(195f, 120f), Offset(250f, 120f))), 160L, 190L) // "="
    buf.recordStroke(strokeOf(5, listOf(Offset(195f, 142f), Offset(250f, 142f))), 210L, 240L)

    val result = FreeCanvasMath2DAnalyzer.analyze2DExpression(buf.snapshot(), engine)
    assertNotNull(result)
    assertEquals("1024", result!!.evaluation.resultText)
  }
}
