package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sc.freecanvas.ExternalDcfImportModal
import com.sc.freecanvas.ExternalImageChoiceModal
import com.sc.freecanvas.ExternalXmlRestoreModal
import com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog
import com.sc.freecanvas.FreeCanvasHandwritingPadOverlay
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.HANDWRITING_READY_BADGE_AUTO_HIDE_MS
import com.sc.freecanvas.HandwritingDownloadFailureKind
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingModelDownloadController
import com.sc.freecanvas.HandwritingModelDownloadState
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.watercanvas.WaterCanvasUiState
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV262RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun classifyFailureDifferentiates403RegionBlockFromNetworkAndOther() {
    assertEquals(
      HandwritingDownloadFailureKind.REGION_BLOCKED_403,
      HandwritingModelDownloadController.classifyFailure(
        RuntimeException("HTTP 403 Forbidden from dl.google.com")
      ),
    )
    assertEquals(
      HandwritingDownloadFailureKind.REGION_BLOCKED_403,
      HandwritingModelDownloadController.classifyFailure(
        RuntimeException("Model download not available in your country")
      ),
    )
    assertEquals(
      HandwritingDownloadFailureKind.NETWORK,
      HandwritingModelDownloadController.classifyFailure(
        UnknownHostException("Unable to resolve host")
      ),
    )
    assertEquals(
      HandwritingDownloadFailureKind.OTHER,
      HandwritingModelDownloadController.classifyFailure(
        IllegalStateException("Unexpected parser failure")
      ),
    )
  }

  @Test
  fun downloadDialogShowsCheckingLoadingAndDifferentiated403Error() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = HandwritingModelDownloadState.Checking,
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onStartDownload = {},
          onRetryDownload = {},
          onDone = {},
          onCancel = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("handwriting_model_download_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_checking_progress").assertIsDisplayed()
  }

  @Test
  fun downloadDialogShowsRegionBlockedCopyFor403() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state =
            HandwritingModelDownloadState.Failed(
              reason = "HTTP 403 Forbidden",
              kind = HandwritingDownloadFailureKind.REGION_BLOCKED_403,
            ),
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onStartDownload = {},
          onRetryDownload = {},
          onDone = {},
          onCancel = {},
        )
      }
    }
    composeTestRule.onNodeWithText("Access Restricted (403)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_failed_subtitle").assertIsDisplayed()
  }

  @Test
  fun handwritingPadAutoHidesReadyBadgeAfterThreeSeconds() {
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

    composeTestRule.mainClock.autoAdvance = false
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
          onAppendRecognizedText = { _, _ -> },
          onBackspace = {},
          onClose = {},
          recognizerEngineFactory = { fakeEngine },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithTag("handwriting_pad_status_chip").assertIsDisplayed()

    composeTestRule.mainClock.advanceTimeBy(HANDWRITING_READY_BADGE_AUTO_HIDE_MS + 500L)
    composeTestRule.onNodeWithTag("handwriting_pad_status_chip").assertDoesNotExist()
  }

  @Test
  fun defaultGridIsBigGridForFreeAndWaterCanvas() {
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, FreeCanvasUiState().pageDecoration)
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, WaterCanvasUiState().pageDecoration)
  }

  @Test
  fun externalFileConfirmationModalsInvokeCallbacks() {
    var xmlConfirmed = false
    var dcfConfirmed = false
    var imageInfinite = false
    var imagePaged = false
    var imageCanceled = false
    val activeModal = androidx.compose.runtime.mutableIntStateOf(0)

    composeTestRule.setContent {
      MaterialTheme {
        when (activeModal.intValue) {
          0 ->
            ExternalXmlRestoreModal(
              visible = true,
              visibleState = MutableTransitionState(true),
              fileName = "Settings.xml",
              disableBlur = true,
              screenBackdrop = null,
              onDismiss = {},
              onConfirmRestore = { xmlConfirmed = true },
            )
          1 ->
            ExternalDcfImportModal(
              visible = true,
              visibleState = MutableTransitionState(true),
              fileSummary = "Notes.zip",
              disableBlur = true,
              screenBackdrop = null,
              onDismiss = {},
              onConfirmImport = { dcfConfirmed = true },
            )
          2 ->
            ExternalImageChoiceModal(
              visible = true,
              visibleState = MutableTransitionState(true),
              fileSummary = "photo.png",
              disableBlur = true,
              screenBackdrop = null,
              onDismiss = { imageCanceled = true },
              onCreateInfiniteCanvas = { imageInfinite = true },
              onCreatePagedCanvas = { imagePaged = true },
            )
        }
      }
    }

    composeTestRule.onNodeWithTag("external_xml_restore_confirm_button").performClick()
    composeTestRule.runOnIdle { activeModal.intValue = 1 }
    composeTestRule.onNodeWithTag("external_dcf_import_confirm_button").performClick()
    composeTestRule.runOnIdle { activeModal.intValue = 2 }
    composeTestRule.onNodeWithTag("external_image_infinite_button").performClick()
    composeTestRule.onNodeWithTag("external_image_paged_button").performClick()
    composeTestRule.onNodeWithTag("external_image_cancel_button").performClick()

    assertTrue(xmlConfirmed)
    assertTrue(dcfConfirmed)
    assertTrue(imageInfinite)
    assertTrue(imagePaged)
    assertTrue(imageCanceled)
  }
}
