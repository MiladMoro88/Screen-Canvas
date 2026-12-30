package com.sc

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.sc.freecanvas.FreeCanvasHandwritingModelDeleteDialog
import com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog
import com.sc.freecanvas.FreeCanvasHandwritingPadOverlay
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingCheckboxGestureDetector
import com.sc.freecanvas.HandwritingDetectionModelsSection
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingLanguagePreference
import com.sc.freecanvas.HandwritingModelDownloadState
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.HandwritingStrokePoint
import com.sc.freecanvas.HandwritingTextFormatter
import com.sc.freecanvas.computeHandwritingSlideShiftPx
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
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
class ReleaseV263RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun mlKitSupportsPersianLanguageTag() {
    val faId = DigitalInkRecognitionModelIdentifier.fromLanguageTag(HandwritingLanguage.PERSIAN.languageTag)
    val enId = DigitalInkRecognitionModelIdentifier.fromLanguageTag(HandwritingLanguage.ENGLISH.languageTag)
    assertNotNull("ML Kit should recognize Persian 'fa' language tag", faId)
    assertNotNull("ML Kit should recognize English 'en-US' language tag", enId)
    assertEquals("فا", HandwritingLanguage.PERSIAN.badgeLabel)
    assertEquals("En", HandwritingLanguage.ENGLISH.badgeLabel)
    assertTrue(HandwritingLanguage.PERSIAN.isRtl)
    assertFalse(HandwritingLanguage.ENGLISH.isRtl)
  }

  @Test
  fun persianNormalizationAndNewlineSpacingWorkCorrectly() {
    assertEquals(
      "سلام دنیا، خوبی؟",
      HandwritingTextFormatter.normalizeHandwritingText("سلام دنیا، خوبی؟", HandwritingLanguage.PERSIAN),
    )
    assertEquals(
      "می‌روم",
      HandwritingTextFormatter.normalizeHandwritingText("می\u200Cروم", HandwritingLanguage.PERSIAN),
    )
    // No space prepended immediately after newline
    assertEquals(
      "Hello\nWorld",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("Hello\n", "World", HandwritingLanguage.ENGLISH),
    )
    assertEquals(
      "سلام\nدنیا",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("سلام\n", "دنیا", HandwritingLanguage.PERSIAN),
    )
  }

  @Test
  fun handwritingLanguagePreferenceStaysIndependentAfterInitialLaunch() {
    assertEquals(
      HandwritingLanguage.PERSIAN,
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = true,
        downloadedLanguages = setOf(HandwritingLanguage.ENGLISH, HandwritingLanguage.PERSIAN),
        storedLanguage = null,
      ),
    )
    assertEquals(
      HandwritingLanguage.ENGLISH,
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = true,
        downloadedLanguages = setOf(HandwritingLanguage.ENGLISH, HandwritingLanguage.PERSIAN),
        storedLanguage = HandwritingLanguage.ENGLISH,
      ),
    )
    // Only one model downloaded → always force that model
    assertEquals(
      HandwritingLanguage.PERSIAN,
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = false,
        downloadedLanguages = setOf(HandwritingLanguage.PERSIAN),
        storedLanguage = HandwritingLanguage.ENGLISH,
      ),
    )
  }

  @Test
  fun slideShiftMovesRightForPersianRtlAndLeftForEnglishLtr() {
    val stroke =
      HandwritingInkStroke(
        listOf(
          HandwritingStrokePoint(200f, 100f, 0L),
          HandwritingStrokePoint(400f, 100f, 50L),
        )
      )
    val ltrShift = computeHandwritingSlideShiftPx(listOf(stroke), boardWidthPx = 1000f, isRtl = false)
    val rtlShift = computeHandwritingSlideShiftPx(listOf(stroke), boardWidthPx = 1000f, isRtl = true)
    assertTrue("LTR English shift must be negative (slide left), got $ltrShift", ltrShift < 0f)
    assertTrue("RTL Persian shift must be positive (slide right), got $rtlShift", rtlShift > 0f)
  }

  @Test
  fun checkboxGestureDetectorMatchesSquareAndRoundedSquareOnly() {
    // Crisp square
    val squarePts = mutableListOf<HandwritingStrokePoint>()
    for (i in 0..10) squarePts.add(HandwritingStrokePoint(100f + i * 10f, 100f, i * 10L))
    for (i in 1..10) squarePts.add(HandwritingStrokePoint(200f, 100f + i * 10f, (10 + i) * 10L))
    for (i in 1..10) squarePts.add(HandwritingStrokePoint(200f - i * 10f, 200f, (20 + i) * 10L))
    for (i in 1..10) squarePts.add(HandwritingStrokePoint(100f, 200f - i * 10f, (30 + i) * 10L))
    assertTrue(
      "Square should be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(squarePts)),
    )

    // Rounded square (corner radius = 20% of side)
    val roundedPts = mutableListOf<HandwritingStrokePoint>()
    val r = 20f
    val centers =
      listOf(
        Triple(200f - r, 100f + r, -90.0),
        Triple(200f - r, 200f - r, 0.0),
        Triple(100f + r, 200f - r, 90.0),
        Triple(100f + r, 100f + r, 180.0),
      )
    var t = 0L
    for ((cx, cy, startDeg) in centers) {
      for (step in 0..8) {
        val rad = (startDeg + step * (90.0 / 8.0)) * PI / 180.0
        roundedPts.add(HandwritingStrokePoint((cx + r * cos(rad)).toFloat(), (cy + r * sin(rad)).toFloat(), t))
        t += 5L
      }
    }
    roundedPts.add(roundedPts.first())
    assertTrue(
      "Rounded square should be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(roundedPts)),
    )

    // Circle (must NOT trigger checkbox gesture)
    val circlePts =
      (0..36).map { i ->
        val rad = i * (2.0 * PI / 36.0)
        HandwritingStrokePoint((150f + 50f * cos(rad)).toFloat(), (150f + 50f * sin(rad)).toFloat(), i * 10L)
      }
    assertFalse(
      "Circle should NOT be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(circlePts)),
    )

    // Straight line (must NOT trigger)
    val linePts = (0..10).map { i -> HandwritingStrokePoint(100f + i * 15f, 150f, i * 10L) }
    assertFalse(
      "Straight line should NOT be detected as checkbox gesture",
      HandwritingCheckboxGestureDetector.isSquareOrRoundedSquare(HandwritingInkStroke(linePts)),
    )
  }

  @Test
  fun handwritingPadShowsLanguageSwitcherOnlyWhenBothModelsDownloadedAndHandlesNewline() {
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
        ): String? = null

        override fun close() = Unit
      }

    var switchedTo: HandwritingLanguage? = null
    var newlineCount = 0
    val downloadedState = androidx.compose.runtime.mutableStateOf(setOf(HandwritingLanguage.ENGLISH))

    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingPadOverlay(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          textId = 1L,
          inkColor = Color.Black,
          existingTextProvider = { "" },
          disableBlur = true,
          backdrop = null,
          activeLanguage = HandwritingLanguage.ENGLISH,
          downloadedLanguages = downloadedState.value,
          onSwitchLanguage = { switchedTo = it },
          onNewline = { newlineCount++ },
          onAppendRecognizedText = { _, _ -> },
          onBackspace = {},
          onClose = {},
          recognizerEngineFactory = { fakeEngine },
        )
      }
    }

    // Hidden when only 1 model is downloaded; READY badge never displayed
    composeTestRule.onNodeWithTag("handwriting_pad_language_switch_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("handwriting_pad_status_chip").assertDoesNotExist()
    val newlineNode = composeTestRule.onNodeWithTag("handwriting_pad_newline_button").assertIsDisplayed()
    newlineNode.performClick()
    assertEquals(1, newlineCount)

    // Visible when both models are downloaded, positioned right of Newline & left of Close
    composeTestRule.runOnIdle {
      downloadedState.value = setOf(HandwritingLanguage.ENGLISH, HandwritingLanguage.PERSIAN)
    }
    val switchNode = composeTestRule.onNodeWithTag("handwriting_pad_language_switch_button").assertIsDisplayed()
    val newlineBounds = newlineNode.getUnclippedBoundsInRoot()
    val switchBounds = switchNode.getUnclippedBoundsInRoot()
    val closeBounds = composeTestRule.onNodeWithTag("handwriting_pad_close_button").getUnclippedBoundsInRoot()
    assertTrue("Newline must sit left of language switcher", newlineBounds.right <= switchBounds.left)
    assertTrue("Language switcher must sit left of Close", switchBounds.right <= closeBounds.left)

    composeTestRule.onNodeWithText("En").assertIsDisplayed()
    switchNode.performClick()
    assertEquals(HandwritingLanguage.PERSIAN, switchedTo)
  }

  @Test
  fun multiSelectDownloadDialogTogglesLanguagesAndUpdatesDownloadButton() {
    val dialogState =
      androidx.compose.runtime.mutableStateOf<HandwritingModelDownloadState>(
        HandwritingModelDownloadState.ConfirmRequired(
          availableLanguages = listOf(HandwritingLanguage.PERSIAN, HandwritingLanguage.ENGLISH),
          selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
        )
      )

    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = dialogState.value,
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onToggleLanguageSelection = { lang ->
            val current = dialogState.value as HandwritingModelDownloadState.ConfirmRequired
            val next =
              if (lang in current.selectedLanguages) current.selectedLanguages - lang
              else current.selectedLanguages + lang
            dialogState.value = current.copy(selectedLanguages = next)
          },
          onStartDownload = {},
          onRetryDownload = {},
          onDone = {},
          onCancel = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_model_download_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_language_selector").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_option_fa").performClick()
    composeTestRule.runOnIdle {
      val s = dialogState.value as HandwritingModelDownloadState.ConfirmRequired
      assertEquals(setOf(HandwritingLanguage.ENGLISH, HandwritingLanguage.PERSIAN), s.selectedLanguages)
    }
    composeTestRule.onNodeWithTag("handwriting_model_download_button").assertIsEnabled()

    // Deselect both → Download button disables
    composeTestRule.onNodeWithTag("handwriting_model_option_fa").performClick()
    composeTestRule.onNodeWithTag("handwriting_model_option_en-US").performClick()
    composeTestRule.onNodeWithTag("handwriting_model_download_button").assertIsNotEnabled()
  }

  @Test
  fun deleteDialogShowsDragHandleAndModelSpecificTitle() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDeleteDialog(
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          language = HandwritingLanguage.PERSIAN,
          onConfirmDelete = {},
          onCancel = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("handwriting_model_delete_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithText("Delete Persian Model?").assertIsDisplayed()
  }

  @Test
  fun textSettingsModelsListShowsDownloadAndTrashIconButtons() {
    var downloadRequested: HandwritingLanguage? = null
    var deleteRequested: HandwritingLanguage? = null

    composeTestRule.setContent {
      MaterialTheme {
        HandwritingDetectionModelsSection(
          downloadedLanguages = setOf(HandwritingLanguage.ENGLISH),
          onDownloadModel = { downloadRequested = it },
          onDeleteModel = { deleteRequested = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_detection_settings_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_models_list_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_download_btn_fa").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("handwriting_model_delete_btn_en-US").assertIsDisplayed().performClick()

    assertEquals(HandwritingLanguage.PERSIAN, downloadRequested)
    assertEquals(HandwritingLanguage.ENGLISH, deleteRequested)
  }

  @Test
  fun repositoryAppendsNewlineAndEnablesCheckboxEveryLine() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.placeNewTextAtViewportCenter()
    val id = repo.state.value.textItems.last().id
    repo.setTextItemCheckboxEveryLine(id, true)
    assertTrue(repo.state.value.textItems.first { it.id == id }.checkboxEveryLine)
    repo.appendHandwrittenText(id, "سلام", HandwritingLanguage.PERSIAN)
    repo.appendNewlineToText(id)
    repo.appendHandwrittenText(id, "دنیا", HandwritingLanguage.PERSIAN)
    assertEquals("سلام\nدنیا", repo.state.value.textItems.first { it.id == id }.text)
  }
}
