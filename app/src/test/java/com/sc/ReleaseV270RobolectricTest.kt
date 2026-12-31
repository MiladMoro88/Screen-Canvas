package com.sc

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.TextPaint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasMath2DAnalyzer
import com.sc.freecanvas.FreeCanvasMathEngine
import com.sc.freecanvas.FreeCanvasMathResultPopup
import com.sc.freecanvas.FreeCanvasMathStrokeBuffer
import com.sc.freecanvas.FreeCanvasMathStrokeRenderer
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingModelStatusStore
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.MathSuggestionState
import com.sc.freecanvas.buildCheckboxTextLayout
import com.sc.freecanvas.isLineFirstStrongRtl
import kotlinx.coroutines.runBlocking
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
class ReleaseV270RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun mathEngineEvaluatesEnglishArithmeticTrigRootsAndConstantsInDegrees() {
    assertEquals("4", FreeCanvasMathEngine.evaluateExpression("2+2=")?.resultText)
    assertEquals("13", FreeCanvasMathEngine.evaluateExpression("sqrt(169)=")?.resultText)
    assertEquals("0.5", FreeCanvasMathEngine.evaluateExpression("sin(30)=")?.resultText)
    assertEquals("1", FreeCanvasMathEngine.evaluateExpression("cos(0)=")?.resultText)
    assertEquals("1", FreeCanvasMathEngine.evaluateExpression("tan(45)=")?.resultText)
    assertEquals("2", FreeCanvasMathEngine.evaluateExpression("log(100)=")?.resultText)
    assertEquals("14", FreeCanvasMathEngine.evaluateExpression("2*(3+4)=")?.resultText)
    assertEquals("16", FreeCanvasMathEngine.evaluateExpression("2^4=")?.resultText)
    assertEquals("3.141593", FreeCanvasMathEngine.evaluateExpression("pi=")?.resultText)
    // Paren-less named functions and unary sign
    assertEquals("13", FreeCanvasMathEngine.evaluateExpression("sqrt169=")?.resultText)
    assertEquals("0.5", FreeCanvasMathEngine.evaluateExpression("sin30=")?.resultText)
    assertEquals("-0.5", FreeCanvasMathEngine.evaluateExpression("sin-30=")?.resultText)
    assertEquals("1", FreeCanvasMathEngine.evaluateExpression("cos0=")?.resultText)
    assertEquals("1", FreeCanvasMathEngine.evaluateExpression("tan45=")?.resultText)
    assertEquals("2", FreeCanvasMathEngine.evaluateExpression("log100=")?.resultText)
  }

  @Test
  fun mathEngineSupportsPersianDigitsAndOperatorsButDisablesNamedFunctions() {
    val arithmetic =
      FreeCanvasMathEngine.evaluateFromHandwritingLine("۱۲ + ۸ × ۲ =", HandwritingLanguage.PERSIAN)
    assertNotNull(arithmetic)
    assertEquals("28", arithmetic?.resultText)
    assertEquals("28", arithmetic?.insertText)

    val power =
      FreeCanvasMathEngine.evaluateFromHandwritingLine("۳^۲ =", HandwritingLanguage.PERSIAN)
    assertEquals("9", power?.resultText)

    val persianTrig =
      FreeCanvasMathEngine.evaluateFromHandwritingLine("sin(30)=", HandwritingLanguage.PERSIAN)
    assertNull("Named English functions should not trigger in Persian mode", persianTrig)
  }

  @Test
  fun mathEngineSolvesEquationsAndFormatsSymmetricRootsAsPlusMinus() {
    val linear = FreeCanvasMathEngine.evaluateExpression("2x+4=10")
    assertNotNull(linear)
    assertTrue(linear!!.isEquation)
    assertEquals("x=3", linear.resultText)
    assertEquals(", x=3", linear.insertText)

    val quadraticSym = FreeCanvasMathEngine.evaluateExpression("x^2=9")
    assertNotNull(quadraticSym)
    assertEquals("x=±3", quadraticSym!!.resultText)
    assertEquals(", x=±3", quadraticSym.insertText)

    val quadraticDistinct = FreeCanvasMathEngine.evaluateExpression("x^2-5x+6=0")
    assertNotNull(quadraticDistinct)
    assertEquals("x=2, 3", quadraticDistinct!!.resultText)

    val trigEq = FreeCanvasMathEngine.evaluateExpression("sin(x)=0.5")
    assertNotNull(trigEq)
    assertTrue(trigEq!!.resultText.contains("30"))
  }

  @Test
  fun mathFunctionsDetectionDefaultsToFalseAndPromptsForEnglishWhenMissing() {
    val state = FreeCanvasUiState()
    assertFalse(state.mathFunctionsDetectionEnabled)
    assertFalse(HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(false, emptySet()))
    assertTrue(HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true, emptySet()))
    assertTrue(
      HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(
        true,
        setOf(HandwritingLanguage.PERSIAN),
      )
    )
    assertFalse(
      HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(
        true,
        setOf(HandwritingLanguage.ENGLISH),
      )
    )
    assertFalse(
      HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(
        true,
        setOf(HandwritingLanguage.ENGLISH, HandwritingLanguage.PERSIAN),
      )
    )
  }

  @Test
  fun strokeBufferKeepsLast25StrokesAndDetectsEqualsPairAnd2DFraction() = runBlocking {
    val buffer = FreeCanvasMathStrokeBuffer()
    fun strokeOf(id: Long, pts: List<Offset>): DrawingStroke =
      DrawingStroke(id = id, points = pts, color = Color.Black, strokeWidthPx = 8f, tool = DrawingTool.BRUSH)

    // Verify rolling buffer capacity (25)
    for (i in 1L..30L) {
      buffer.recordStroke(
        strokeOf(i, listOf(Offset(i * 5f, 100f), Offset(i * 5f + 2f, 120f))),
        startTimeMs = i * 100L,
        endTimeMs = i * 100L + 50L,
      )
    }
    assertEquals(25, buffer.snapshot().size)
    assertEquals(6L, buffer.snapshot().first().strokeId)

    // Build a 2D fraction: (10 / 2) =
    buffer.clear()
    // Numerator "10" above bar
    buffer.recordStroke(strokeOf(1, listOf(Offset(110f, 50f), Offset(160f, 95f))), 0L, 40L)
    // Fraction bar
    buffer.recordStroke(strokeOf(2, listOf(Offset(90f, 115f), Offset(185f, 115f))), 50L, 90L)
    // Denominator "2" below bar
    buffer.recordStroke(strokeOf(3, listOf(Offset(120f, 130f), Offset(155f, 175f))), 100L, 140L)
    // Equals sign pair
    buffer.recordStroke(strokeOf(4, listOf(Offset(215f, 105f), Offset(265f, 105f))), 150L, 190L)
    buffer.recordStroke(strokeOf(5, listOf(Offset(215f, 125f), Offset(265f, 125f))), 200L, 240L)

    val trigger = FreeCanvasMath2DAnalyzer.detectTrailingEqualsSign(buffer.snapshot())
    assertNotNull("Parallel horizontal bars should trigger equals detection", trigger)

    val fakeEngine =
      object : HandwritingRecognizerEngine {
        override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) {
          onStatus(HandwritingModelStatus.READY)
        }

        override suspend fun recognize(
          strokes: List<HandwritingInkStroke>,
          writingAreaWidth: Float,
          writingAreaHeight: Float,
          preContext: String,
        ): String? {
          val avgStrokeIdWidth = writingAreaWidth
          // Numerator cluster (10) is slightly wider (50+32=82) than denominator (35+32=67)
          return if (avgStrokeIdWidth > 75f) "10" else "2"
        }

        override fun close() {}
      }

    val analyzed = FreeCanvasMath2DAnalyzer.analyze2DExpression(buffer.snapshot(), fakeEngine)
    assertNotNull(analyzed)
    assertEquals("5", analyzed?.evaluation?.resultText)
    assertTrue(analyzed!!.anchorLeftX >= 265f)
  }

  @Test
  fun strokeRendererCreatesAlignedUndoableBrushStrokes() {
    val repo = FreeCanvasRepository.createForTesting()
    val eval = FreeCanvasMathEngine.evaluateExpression("x^2=9")!!
    val resultStrokes =
      FreeCanvasMathStrokeRenderer.renderResultStrokes(
        text = eval.insertText,
        anchorLeftX = 300f,
        anchorCenterY = 200f,
        expressionHeight = 60f,
        color = Color.Blue,
        strokeWidthPx = 6f,
        allocateStrokeId = { 100L },
        allocateZOrder = { 10L },
      )
    assertTrue(resultStrokes.isNotEmpty())
    assertTrue(resultStrokes.all { it.points.size >= 2 && it.color == Color.Blue })
    assertTrue(resultStrokes.all { it.points.all { pt -> pt.x > 300f } })

    val beforeCount = repo.state.value.strokes.size
    val analysis =
      com.sc.freecanvas.Math2DAnalysisResult(
        evaluation = eval,
        anchorLeftX = 300f,
        anchorCenterY = 200f,
        expressionHeight = 60f,
        color = Color.Blue,
        strokeWidthPx = 6f,
      )
    assertTrue(repo.insertMathResultStrokes(analysis))
    assertTrue(repo.state.value.strokes.size > beforeCount)
    assertEquals(1, repo.state.value.undoHistory.size)
  }

  @Test
  fun checkboxPlacementIsPerLineRightForPersianAndLeftForEnglish() {
    assertFalse(isLineFirstStrongRtl("Hello world"))
    assertTrue(isLineFirstStrongRtl("سلام دنیا"))
    assertFalse(isLineFirstStrongRtl("123 English"))
    assertTrue(isLineFirstStrongRtl("۱۲۳ فارسی"))

    val paint = TextPaint().apply { textSize = 36f }
    val layout = buildCheckboxTextLayout("English line\nخط فارسی", paint, 36f)
    assertEquals(2, layout.lines.size)
    val enLine = layout.lines[0]
    val faLine = layout.lines[1]
    assertFalse(enLine.isRtl)
    assertTrue(faLine.isRtl)
    assertTrue(
      "English line checkbox must sit on the left half",
      enLine.checkboxCenterX < layout.totalWidth * 0.5f,
    )
    assertTrue(
      "Persian line checkbox must sit on the right half",
      faLine.checkboxCenterX > layout.totalWidth * 0.5f,
    )
  }

  @Test
  fun sharedHandwritingModelStatusStoreSyncsDownloadAndDelete() {
    HandwritingModelStatusStore.updateFromStatusMap(
      mapOf(HandwritingLanguage.ENGLISH to false, HandwritingLanguage.PERSIAN to false)
    )
    assertTrue(HandwritingModelStatusStore.downloaded.value.isEmpty())
    HandwritingModelStatusStore.markDownloaded(listOf(HandwritingLanguage.ENGLISH))
    assertEquals(setOf(HandwritingLanguage.ENGLISH), HandwritingModelStatusStore.downloaded.value)
    HandwritingModelStatusStore.markDeleted(HandwritingLanguage.ENGLISH)
    assertTrue(HandwritingModelStatusStore.downloaded.value.isEmpty())
  }

  @Test
  fun mathResultPopupDisplaysAndCallsOnAcceptWhenTapped() {
    var accepted: MathSuggestionState? = null
    val suggestion =
      mutableStateOf<MathSuggestionState?>(
        MathSuggestionState(
          id = 1L,
          evaluation = FreeCanvasMathEngine.evaluateExpression("sqrt(169)=")!!,
        )
      )
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasMathResultPopup(
          suggestion = suggestion.value,
          onAccept = { accepted = it },
          onDismiss = { suggestion.value = null },
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(300L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("math_result_popup").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mathematical result:").assertIsDisplayed()
    composeTestRule.onNodeWithTag("math_result_popup").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.waitForIdle()
    assertNotNull(accepted)
    assertEquals("13", accepted?.evaluation?.resultText)
  }

  @Test
  fun mathResultPopupAutoDismissesAfterFiveSeconds() {
    val suggestion =
      mutableStateOf<MathSuggestionState?>(
        MathSuggestionState(
          id = 2L,
          evaluation = FreeCanvasMathEngine.evaluateExpression("2+2=")!!,
        )
      )
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasMathResultPopup(
          suggestion = suggestion.value,
          onAccept = {},
          onDismiss = { suggestion.value = null },
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(300L)
    assertNotNull(suggestion.value)
    composeTestRule.mainClock.advanceTimeBy(3_000L)
    composeTestRule.waitForIdle()
    assertNotNull("Popup must still be visible after 3s now that timeout is 5s", suggestion.value)
    composeTestRule.mainClock.advanceTimeBy(2_000L)
    composeTestRule.waitForIdle()
    assertNull(suggestion.value)
  }

  @Test
  fun deadCenterTextPlacementIgnoresOverlayAndTopBarBounds() {
    val center =
      com.sc.freecanvas.computeVisibleTextPlacementCenter(
        viewportSize = androidx.compose.ui.unit.IntSize(1080, 2400),
        topBarBottomPx = 240,
        topBarLeftPx = 120,
        pillBounds = androidx.compose.ui.geometry.Rect(920f, 600f, 1060f, 1600f),
      )
    assertEquals(540f, center.x, 0.01f)
    assertEquals(1200f, center.y, 0.01f)
  }

  @Test
  fun persianHandwritingPunctuationNormalizesToPersianSymbolsOutsideMath() {
    assertEquals(
      "سلام، خوبی؟ بله؛",
      com.sc.freecanvas.HandwritingTextFormatter.normalizePersianHandwritingText("سلام, خوبی? بله;"),
    )
    assertEquals(
      "1,5+2=",
      com.sc.freecanvas.HandwritingTextFormatter.normalizePersianHandwritingText("1,5+2="),
    )
  }

  @Test
  fun crossPageDrawingInPagedCanvasClipsGapAndUndoesAsOneGesture() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.createNewPagedCanvasSlot()
    repo.appendPageAfter(0)
    repo.setSeamlessPages(false)
    val layout = repo.state.value.effectivePagedLayout!!
    val pageW = layout.pageWidth
    val pageH = layout.pageHeight
    val gap = layout.pageGap(seamless = false)
    val page1StartY = pageH + gap
    repo.updateViewportSize(androidx.compose.ui.unit.IntSize(pageW.toInt(), (pageH * 2.5f).toInt()))
    repo.setZoomAndPanExact(1f, Offset.Zero)
    val scale = repo.state.value.renderScale
    val pan = repo.state.value.panOffset
    fun toView(x: Float, visY: Float) = Offset(x * scale + pan.x, visY * scale + pan.y)

    repo.startStrokeAtViewPoint(toView(100f, pageH - 120f))
    repo.appendViewPoints(
      listOf(
        toView(100f, pageH - 20f),
        toView(100f, pageH + gap * 0.5f), // inside gap — must be excluded
        toView(100f, page1StartY + 20f),
        toView(100f, page1StartY + 120f),
      )
    )
    repo.finishStroke()

    val strokes = repo.state.value.strokes
    assertEquals("Cross-page stroke should split into two page segments", 2, strokes.size)
    assertTrue(strokes[0].points.all { layout.pageIndexAtDocY(it.y) == 0 })
    assertTrue(strokes[1].points.all { layout.pageIndexAtDocY(it.y) == 1 })

    repo.undo()
    assertTrue("Single undo must remove both cross-page segments", repo.state.value.strokes.isEmpty())
  }

  @Test
  fun modelDownloadAndDeleteDialogsExposeDragHandles() {
    val downloadVisible = androidx.compose.animation.core.MutableTransitionState(true)
    val deleteVisible = androidx.compose.animation.core.MutableTransitionState(true)
    composeTestRule.setContent {
      MaterialTheme {
        com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog(
          state =
            com.sc.freecanvas.HandwritingModelDownloadState.ConfirmRequired(
              availableLanguages = listOf(HandwritingLanguage.ENGLISH),
              selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
            ),
          visibleState = downloadVisible,
          disableBlur = true,
          backdrop = null,
          onStartDownload = {},
          onRetryDownload = {},
          onDone = {},
          onCancel = {},
        )
        com.sc.freecanvas.FreeCanvasHandwritingModelDeleteDialog(
          visibleState = deleteVisible,
          disableBlur = true,
          backdrop = null,
          onConfirmDelete = {},
          onCancel = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("handwriting_model_download_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_delete_drag_handle").assertIsDisplayed()
  }
}
