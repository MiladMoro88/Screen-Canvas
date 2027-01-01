package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.SettingsSyncCoordinator
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathEngine
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.FreeCanvasMathStrokeRenderer
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingCheckboxGestureDetector
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.HandwritingStrokePoint
import com.sc.freecanvas.HandwritingTextFormatter
import com.sc.freecanvas.Math2DAnalysisResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV271RobolectricTest {

  @Test
  fun mathEngineSolvesEquationsForAnySingleEnglishLetterVariable() {
    val eqN = FreeCanvasMathEngine.evaluateExpression("2n+4=10")
    assertNotNull(eqN)
    assertTrue(eqN!!.isEquation)
    assertEquals("n=3", eqN.resultText)
    assertEquals(", n=3", eqN.insertText)

    val eqUpperN = FreeCanvasMathEngine.evaluateExpression("3N-3=6")
    assertNotNull(eqUpperN)
    assertEquals("n=3", eqUpperN!!.resultText)

    val eqY = FreeCanvasMathEngine.evaluateExpression("y^2=9")
    assertNotNull(eqY)
    assertEquals("y=±3", eqY!!.resultText)
    assertEquals(", y=±3", eqY.insertText)

    val eqA = FreeCanvasMathEngine.evaluateExpression("3a-1=8")
    assertNotNull(eqA)
    assertEquals("a=3", eqA!!.resultText)

    val eqT = FreeCanvasMathEngine.evaluateExpression("sin(t)=0.5")
    assertNotNull(eqT)
    assertTrue(eqT!!.resultText.startsWith("t="))
    assertTrue(eqT.resultText.contains("30"))

    val eqR = FreeCanvasMathEngine.evaluateExpression("2pi*r=2pi")
    assertNotNull(eqR)
    assertEquals("r=1", eqR!!.resultText)

    // Keep Euler's constant `e` and multiplication `2x3` intact
    assertEquals("1", FreeCanvasMathEngine.evaluateExpression("ln(e)=")?.resultText)
    assertEquals("6", FreeCanvasMathEngine.evaluateExpression("2x3=")?.resultText)
    assertEquals("x=1, 0".replace("1, 0", "0, 1"), FreeCanvasMathEngine.evaluateExpression("x(x-1)=0")?.resultText)

    // Multi-variable equations and prose words are rejected
    assertNull(FreeCanvasMathEngine.evaluateExpression("x+y=5"))
    assertNull(FreeCanvasMathEngine.evaluateExpression("hello=5"))
    assertNull(FreeCanvasMathEngine.evaluateExpression("n="))
  }

  @Test
  fun math2DDetectsEqualsScaleInvariantlyOnPagedAndZoomedCanvases() = runBlocking {
    fun strokeOf(id: Long, pts: List<Offset>, width: Float = 15f): DrawingStroke =
      DrawingStroke(id = id, points = pts, color = Color.Black, strokeWidthPx = width, tool = DrawingTool.BRUSH)

    // 1. Huge world coordinates (e.g., high-res Paged Canvas where `=` bar is 420f wide > old 260f cap)
    val pagedBuffer = FreeCanvasMathStrokeBuffer()
    pagedBuffer.recordStroke(strokeOf(1, listOf(Offset(200f, 100f), Offset(320f, 380f)), 32f), 1000L, 1100L, renderScale = 0.43f)
    pagedBuffer.recordStroke(strokeOf(2, listOf(Offset(420f, 200f), Offset(840f, 200f)), 32f), 1200L, 1300L, renderScale = 0.43f)
    pagedBuffer.recordStroke(strokeOf(3, listOf(Offset(420f, 310f), Offset(840f, 310f)), 32f), 1400L, 1500L, renderScale = 0.43f)
    assertNotNull(
      "Wide equals sign on zoomed-out Paged Canvas must trigger detection",
      FreeCanvasMath2DAnalyzer.detectTrailingEqualsSign(pagedBuffer.snapshot()),
    )

    // 2. Tiny world coordinates (e.g., zoomed-in Infinite Canvas where `=` bar is 8f wide < old 10f min)
    val zoomedBuffer = FreeCanvasMathStrokeBuffer()
    zoomedBuffer.recordStroke(strokeOf(1, listOf(Offset(10f, 10f), Offset(18f, 24f)), 2.5f), 1000L, 1100L, renderScale = 6f)
    zoomedBuffer.recordStroke(strokeOf(2, listOf(Offset(22f, 14f), Offset(30f, 14f)), 2.5f), 1200L, 1300L, renderScale = 6f)
    zoomedBuffer.recordStroke(strokeOf(3, listOf(Offset(22f, 20f), Offset(30f, 20f)), 2.5f), 1400L, 1500L, renderScale = 6f)
    assertNotNull(
      "Small world-unit equals sign on zoomed-in Infinite Canvas must trigger detection",
      FreeCanvasMath2DAnalyzer.detectTrailingEqualsSign(zoomedBuffer.snapshot()),
    )

    // 3. Monotonic 0-based timestamps passed to ML Kit engine even if strokes were spatial-ordered out of time order
    val observedTimestamps = mutableListOf<List<Long>>()
    val fakeEngine =
      object : HandwritingRecognizerEngine {
        override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) =
          onStatus(HandwritingModelStatus.READY)

        override suspend fun recognize(
          strokes: List<HandwritingInkStroke>,
          writingAreaWidth: Float,
          writingAreaHeight: Float,
          preContext: String,
        ): String? = null

        override suspend fun recognizeMathCandidates(
          strokes: List<HandwritingInkStroke>,
          writingAreaWidth: Float,
          writingAreaHeight: Float,
        ): List<String> {
          observedTimestamps.add(strokes.flatMap { s -> s.points.map { it.tMs } })
          return listOf("2n+4", "2+2")
        }

        override fun close() {}
      }

    // Build `2n+4 =` with deliberate out-of-order epoch timestamps
    val exprBuffer = FreeCanvasMathStrokeBuffer()
    val epoch = 1_798_706_000_000L
    exprBuffer.recordStroke(strokeOf(1, listOf(Offset(100f, 100f), Offset(140f, 150f)), 8f), epoch + 500L, epoch + 600L)
    exprBuffer.recordStroke(strokeOf(2, listOf(Offset(155f, 100f), Offset(195f, 150f)), 8f), epoch + 100L, epoch + 200L)
    exprBuffer.recordStroke(strokeOf(3, listOf(Offset(210f, 115f), Offset(265f, 115f)), 8f), epoch + 700L, epoch + 760L)
    exprBuffer.recordStroke(strokeOf(4, listOf(Offset(210f, 138f), Offset(265f, 138f)), 8f), epoch + 800L, epoch + 860L)

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(exprBuffer.snapshot(), fakeEngine)
    assertNotNull(analyzed)
    assertTrue("Whole-region fallback should receive 0-based monotonic timestamps", observedTimestamps.isNotEmpty())
    for (seq in observedTimestamps) {
      assertEquals(0L, seq.first())
      for (i in 1 until seq.size) {
        assertTrue("Timestamps must be non-decreasing: $seq", seq[i] >= seq[i - 1])
      }
    }
  }

  @Test
  fun mathNormalizationPreservesOperatorsAndDivisionSignParsesCleanly() = runBlocking {
    assertEquals("2*3", HandwritingTextFormatter.normalizeMathHandwritingText("2 × 3"))
    assertEquals("10/2", HandwritingTextFormatter.normalizeMathHandwritingText("10 ÷ 2"))
    assertEquals("sqrt169", HandwritingTextFormatter.normalizeMathHandwritingText("√169"))
    assertEquals("2pi", HandwritingTextFormatter.normalizeMathHandwritingText("2π"))
    assertEquals("n^2-9", HandwritingTextFormatter.normalizeMathHandwritingText("n² − 9"))

    // 10 ÷ 2 =
    fun strokeOf(id: Long, pts: List<Offset>): DrawingStroke =
      DrawingStroke(id = id, points = pts, color = Color.Black, strokeWidthPx = 8f, tool = DrawingTool.BRUSH)

    val buffer = FreeCanvasMathStrokeBuffer()
    // "10"
    buffer.recordStroke(strokeOf(1, listOf(Offset(40f, 80f), Offset(90f, 140f))), 0L, 40L)
    // "÷": dot above, bar, dot below
    buffer.recordStroke(strokeOf(2, listOf(Offset(128f, 92f), Offset(132f, 94f))), 60L, 80L)
    buffer.recordStroke(strokeOf(3, listOf(Offset(110f, 112f), Offset(152f, 112f))), 100L, 120L)
    buffer.recordStroke(strokeOf(4, listOf(Offset(128f, 130f), Offset(132f, 132f))), 140L, 160L)
    // "2"
    buffer.recordStroke(strokeOf(5, listOf(Offset(172f, 82f), Offset(212f, 140f))), 180L, 220L)
    // "="
    buffer.recordStroke(strokeOf(6, listOf(Offset(235f, 102f), Offset(285f, 102f))), 240L, 260L)
    buffer.recordStroke(strokeOf(7, listOf(Offset(235f, 124f), Offset(285f, 124f))), 280L, 300L)

    val fakeEngine =
      object : HandwritingRecognizerEngine {
        override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) =
          onStatus(HandwritingModelStatus.READY)

        override suspend fun recognize(
          strokes: List<HandwritingInkStroke>,
          writingAreaWidth: Float,
          writingAreaHeight: Float,
          preContext: String,
        ): String? = if (writingAreaWidth / writingAreaHeight > 0.82f) "10" else "2"

        override fun close() {}
      }

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buffer.snapshot(), fakeEngine)
    assertNotNull(analyzed)
    assertEquals("5", analyzed!!.evaluation.resultText)
  }

  @Test
  fun strokeRendererCoversAllEnglishLettersAndRepositoryEmitsBrushMathCandidate() {
    for (ch in 'a'..'z') {
      val strokes =
        FreeCanvasMathStrokeRenderer.renderResultStrokes(
          text = ", $ch=3",
          anchorLeftX = 100f,
          anchorCenterY = 100f,
          expressionHeight = 50f,
          color = Color.Black,
          strokeWidthPx = 4f,
          allocateStrokeId = { 1L },
          allocateZOrder = { 1L },
        )
      // ',', letter, '=', '3' => at least 4 strokes for every single letter
      assertTrue("Expected strokes for variable '$ch'", strokes.size >= 4)
    }

    val repo = FreeCanvasRepository.createForTesting()
    repo.setMathFunctionsDetection(true)
    // Draw a symbol + `=` pair via real start/append/finishStroke flow
    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(140f, 150f)))
    repo.finishStroke()

    repo.startStrokeAtCanvasPoint(Offset(180f, 115f))
    repo.appendCanvasPoints(listOf(Offset(230f, 115f)))
    repo.finishStroke()

    repo.startStrokeAtCanvasPoint(Offset(180f, 138f))
    repo.appendCanvasPoints(listOf(Offset(230f, 138f)))
    repo.finishStroke()

    assertNotNull(
      "Repository finishStroke must emit brushMathCandidate when math detection is enabled",
      repo.brushMathCandidate.value,
    )
    assertEquals(3, repo.brushMathCandidate.value!!.second.size)
  }

  @Test
  fun checkboxGestureAcceptsGappedAndImperfectSquaresButRejectsCirclesAndOvals() {
    // Square with a ~20px gap near the closing corner
    val gappedPts = mutableListOf<HandwritingStrokePoint>()
    for (i in 0..8) gappedPts.add(HandwritingStrokePoint(120f + i * 10f, 100f, i * 10L))
    for (i in 1..10) gappedPts.add(HandwritingStrokePoint(200f, 100f + i * 10f, (8 + i) * 10L))
    for (i in 1..10) gappedPts.add(HandwritingStrokePoint(200f - i * 10f, 200f, (18 + i) * 10L))
    for (i in 1..8) gappedPts.add(HandwritingStrokePoint(100f, 200f - i * 10f, (28 + i) * 10L))
    assertTrue(
      "Square with small corner gap should still enable checkbox mode",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(gappedPts)),
    )

    // Slightly wobbly/imperfect hand-drawn square
    val wobblyPts =
      listOf(
        HandwritingStrokePoint(102f, 104f, 0L),
        HandwritingStrokePoint(145f, 96f, 20L),
        HandwritingStrokePoint(198f, 103f, 40L),
        HandwritingStrokePoint(206f, 148f, 60L),
        HandwritingStrokePoint(196f, 196f, 80L),
        HandwritingStrokePoint(150f, 205f, 100L),
        HandwritingStrokePoint(104f, 194f, 120L),
        HandwritingStrokePoint(96f, 152f, 140L),
        HandwritingStrokePoint(109f, 114f, 160L),
      )
    assertTrue(
      "Wobbly hand-drawn square with slight gap should enable checkbox mode",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(wobblyPts)),
    )

    // Fast 5-point square flick
    val fastPts =
      listOf(
        HandwritingStrokePoint(100f, 100f, 0L),
        HandwritingStrokePoint(190f, 100f, 16L),
        HandwritingStrokePoint(190f, 190f, 32L),
        HandwritingStrokePoint(100f, 190f, 48L),
        HandwritingStrokePoint(104f, 112f, 64L),
      )
    assertTrue(
      "Fast 5-point square should enable checkbox mode",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(fastPts)),
    )

    // Circle & oval must still be rejected
    val circlePts =
      (0..36).map { i ->
        val rad = i * (2.0 * PI / 36.0)
        HandwritingStrokePoint((150f + 50f * cos(rad)).toFloat(), (150f + 50f * sin(rad)).toFloat(), i * 10L)
      }
    assertFalse(
      "Circle must NOT be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(circlePts)),
    )

    val ovalPts =
      (0..36).map { i ->
        val rad = i * (2.0 * PI / 36.0)
        HandwritingStrokePoint((150f + 65f * cos(rad)).toFloat(), (150f + 42f * sin(rad)).toFloat(), i * 10L)
      }
    assertFalse(
      "Oval must NOT be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(ovalPts)),
    )
  }

  @Test
  fun overlayDrawingRepositoryEmitsBrushMathCandidateAndInsertsUndoableStrokes() {
    val repo = DrawingRepository.createForTesting()
    assertFalse(repo.state.value.mathFunctionsDetectionEnabled)

    repo.setMathFunctionsDetection(true)
    assertTrue(repo.state.value.mathFunctionsDetectionEnabled)

    // Draw "1 =" in overlay brush coordinates
    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(listOf(Offset(140f, 150f)))
    repo.finishStroke()

    repo.startStroke(Offset(180f, 115f))
    repo.appendPoints(listOf(Offset(230f, 115f)))
    repo.finishStroke()

    repo.startStroke(Offset(180f, 138f))
    repo.appendPoints(listOf(Offset(230f, 138f)))
    repo.finishStroke()

    val emitted = repo.brushMathCandidate.value
    assertNotNull("Overlay DrawingRepository must emit brushMathCandidate on trailing =", emitted)
    assertEquals(3, emitted!!.second.size)

    // Inserting math result strokes adds undoable strokes and clears buffer
    val eval = FreeCanvasMathEngine.evaluateExpression("2+2=")
    assertNotNull(eval)
    val beforeCount = repo.state.value.strokes.size
    val inserted =
      repo.insertMathResultStrokes(
        Math2DAnalysisResult(
          evaluation = eval!!,
          anchorLeftX = 240f,
          anchorCenterY = 126f,
          expressionHeight = 50f,
          color = Color.Black,
          strokeWidthPx = 6f,
        )
      )
    assertTrue(inserted)
    assertTrue(repo.state.value.strokes.size > beforeCount)
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())

    repo.undo()
    assertEquals(beforeCount, repo.state.value.strokes.size)

    // Clearing canvas and resetting session clear pending candidate & buffer
    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(listOf(Offset(140f, 150f)))
    repo.finishStroke()
    repo.clearCanvas()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)

    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(listOf(Offset(140f, 150f)))
    repo.finishStroke()
    repo.resetOverlaySession()
    assertTrue(repo.mathStrokeBuffer.snapshot().isEmpty())
    assertNull(repo.brushMathCandidate.value)
  }

  @Test
  fun settingsSyncCoordinatorSyncsMathFunctionsDetectionWhenEnabledOnly() {
    val overlayRepo = DrawingRepository.createForTesting()
    val freeCanvasRepo = FreeCanvasRepository.createForTesting()
    SettingsSyncCoordinator.bind(overlayRepo, freeCanvasRepo)

    // Unsynced: independent toggles
    overlayRepo.setSyncSettingsEnabled(false)
    overlayRepo.setMathFunctionsDetection(true)
    assertFalse(freeCanvasRepo.state.value.mathFunctionsDetectionEnabled)

    freeCanvasRepo.setMathFunctionsDetection(true)
    overlayRepo.setMathFunctionsDetection(false)
    assertTrue(freeCanvasRepo.state.value.mathFunctionsDetectionEnabled)

    // Synced: Free Canvas mirrors to Overlay on enable, and updates flow bidirectionally
    freeCanvasRepo.setMathFunctionsDetection(false)
    overlayRepo.setMathFunctionsDetection(true)
    SettingsSyncCoordinator.enableSyncOverridingOverlay(overlayRepo, freeCanvasRepo)
    assertFalse(overlayRepo.state.value.mathFunctionsDetectionEnabled)

    overlayRepo.setMathFunctionsDetection(true)
    assertTrue(freeCanvasRepo.state.value.mathFunctionsDetectionEnabled)

    freeCanvasRepo.setMathFunctionsDetection(false)
    assertFalse(overlayRepo.state.value.mathFunctionsDetectionEnabled)
  }

  @Test
  fun brushMathCandidateCollectorDoesNotSelfCancelBeforeRecognitionCompletes() = runBlocking {
    val repo = DrawingRepository.createForTesting()
    repo.setMathFunctionsDetection(true)

    var deliveredResult: String? = null
    val collectorJob =
      launch {
        repo.brushMathCandidate.collectLatest { active ->
          if (active == null) return@collectLatest
          val (token, _) = active
          try {
            // Simulate async model check + ML Kit recognition
            delay(25L)
            deliveredResult = "4"
          } finally {
            repo.consumeBrushMathCandidate(token)
          }
        }
      }

    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(listOf(Offset(140f, 150f)))
    repo.finishStroke()
    repo.startStroke(Offset(180f, 115f))
    repo.appendPoints(listOf(Offset(230f, 115f)))
    repo.finishStroke()
    repo.startStroke(Offset(180f, 138f))
    repo.appendPoints(listOf(Offset(230f, 138f)))
    repo.finishStroke()

    delay(80L)
    collectorJob.cancel()

    assertEquals("4", deliveredResult)
    assertNull("Candidate token must be consumed after collector finishes", repo.brushMathCandidate.value)
  }
}
