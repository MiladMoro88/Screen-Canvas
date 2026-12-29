package com.sc

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.sc.freecanvas.FreeCanvasHandwritingModelDeleteDialog
import com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog
import com.sc.freecanvas.FreeCanvasPlacedTextModal
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingModelDownloadState
import com.sc.freecanvas.HandwritingModelFormatter
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.rememberBackdropCaptureState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV261RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun placedTextModalPinsHandwriteAndDeleteAndHandlesLongPressHandwrite() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))
    repo.placeNewTextAtViewportCenter(Offset(540f, 800f))
    val placed = repo.state.value.textItems.last()
    assertNotNull(placed)

    var longPressedId: Long? = null
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasPlacedTextModal(
          visible = true,
          visibleState = MutableTransitionState(true),
          item = placed,
          textPaletteColors = listOf(null),
          canvasBackgroundColor = Color.White,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onFontSizeSliderStart = {},
          onFontSizeChange = { _, _ -> },
          onFontSizeSliderEnd = {},
          onSelectFont = { _, _, _ -> },
          onSelectPaletteColor = { _, _ -> },
          onOpenCustomColorPicker = {},
          onStartHandwrite = {},
          onLongPressHandwrite = { longPressedId = it },
          onDeleteText = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("placed_text_pinned_actions").assertIsDisplayed()
    val hwNode = composeTestRule.onNodeWithTag("placed_text_handwrite_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("placed_text_delete_button").assertIsDisplayed()

    hwNode.performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    assertEquals(placed.id, longPressedId)
  }

  @Test
  fun downloadDialogUsesRealCompressedSizeAndHidesRemainingLabel() {
    assertEquals(10_457_976L, HandwritingModelFormatter.ESTIMATED_EN_US_MODEL_BYTES)

    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state =
            HandwritingModelDownloadState.Downloading(
              downloadedBytes = 4L * 1024L * 1024L,
              totalBytes = HandwritingModelFormatter.ESTIMATED_EN_US_MODEL_BYTES,
              speedBytesPerSec = 1_500_000L,
              progressFraction = 0.4f,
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

    composeTestRule.onNodeWithTag("handwriting_model_progress_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_speed_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_remaining_text").assertDoesNotExist()
  }

  @Test
  fun downloadDialogFailedHidesRawJavaExceptionCodename() {
    val rawException = "java.net.UnknownHostException: Unable to resolve host \"dl.google.com\""
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = HandwritingModelDownloadState.Failed(rawException),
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

    composeTestRule.onNodeWithTag("handwriting_model_cancel_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_retry_button").assertIsDisplayed()
    composeTestRule.onNode(hasText("UnknownHostException", substring = true)).assertDoesNotExist()
    composeTestRule.onNode(hasText(rawException, substring = true)).assertDoesNotExist()
  }

  @Test
  fun deleteModelDialogRendersAndTriggersCancelAndDeleteCallbacks() {
    var cancelClicks = 0
    var deleteClicks = 0
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDeleteDialog(
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onConfirmDelete = { deleteClicks++ },
          onCancel = { cancelClicks++ },
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_model_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_delete_cancel_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("handwriting_model_delete_confirm_button").assertIsDisplayed().performClick()

    assertEquals(1, cancelClicks)
    assertEquals(1, deleteClicks)
  }

  @Test
  fun deleteModelDialogRendersSafelyWithActiveBackdropCaptureSibling() {
    composeTestRule.setContent {
      MaterialTheme {
        val topModalBackdrop = rememberBackdropCaptureState()
        Box(modifier = Modifier.fillMaxSize()) {
          Box(
            modifier = Modifier.fillMaxSize().captureBackdrop(state = topModalBackdrop, active = true)
          )
          FreeCanvasHandwritingModelDeleteDialog(
            visibleState = MutableTransitionState(true),
            disableBlur = false,
            backdrop = topModalBackdrop,
            onConfirmDelete = {},
            onCancel = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("handwriting_model_delete_dialog").assertIsDisplayed()
  }
}
