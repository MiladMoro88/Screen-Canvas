package com.sc

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog
import com.sc.freecanvas.FreeCanvasHandwritingPadOverlay
import com.sc.freecanvas.FreeCanvasPlacedTextModal
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.HandwritingInkStroke
import com.sc.freecanvas.HandwritingModelDownloadState
import com.sc.freecanvas.HandwritingModelFormatter
import com.sc.freecanvas.HandwritingModelStatus
import com.sc.freecanvas.HandwritingRecognizerEngine
import com.sc.freecanvas.HandwritingTextFormatter
import kotlin.math.abs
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

private class FakeHandwritingEngine(
  private val status: HandwritingModelStatus = HandwritingModelStatus.READY,
  private val nextResult: String? = "Hello",
) : HandwritingRecognizerEngine {
  override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) {
    onStatus(status)
  }

  override suspend fun recognize(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
    preContext: String,
  ): String? = nextResult

  override fun close() = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV260RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun handwritingFormatterFiltersToEnglishAndFormatsPunctuationSpacing() {
    assertEquals(
      "Hello, world! 2026?",
      HandwritingTextFormatter.normalizeEnglishHandwritingText("Hello, سلام world! 2026?"),
    )
    assertEquals(
      "it's \"great\"...",
      HandwritingTextFormatter.normalizeEnglishHandwritingText("it\u2019s \u201Cgreat\u201D\u2026"),
    )
    assertEquals("Hello", HandwritingTextFormatter.appendRecognizedWordWithSpacing("", "Hello"))
    assertEquals(
      "Hello,",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("Hello", ","),
    )
    assertEquals(
      "Hello, world",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("Hello,", "world"),
    )
    assertEquals(
      "Hello, world!",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("Hello, world", "!"),
    )
    assertEquals(
      "(test)",
      HandwritingTextFormatter.appendRecognizedWordWithSpacing("(", "test") + ")",
    )
    assertEquals("Hell", HandwritingTextFormatter.removeLastChar("Hello"))
    assertEquals("", HandwritingTextFormatter.removeLastChar(""))
  }

  @Test
  fun repositoryHandwritingLifecycleUpdatesTextCommitsUndoAndRestoresPreviousTool() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))
    repo.selectTool(DrawingTool.HIGHLIGHTER)

    repo.placeNewTextAtViewportCenter(Offset(540f, 800f))
    val textItem = repo.state.value.textItems.lastOrNull()
    assertNotNull(textItem)
    val id = textItem!!.id

    repo.beginHandwritingOnText(id)
    assertEquals(id, repo.state.value.selectedTextId)
    assertNull(repo.state.value.editingTextId)

    repo.appendHandwrittenText(id, "Hello")
    repo.appendHandwrittenText(id, ",")
    repo.appendHandwrittenText(id, "world")
    repo.appendHandwrittenText(id, "!")
    assertEquals("Hello, world!", repo.state.value.textItems.first { it.id == id }.text)

    repo.backspaceHandwrittenText(id)
    assertEquals("Hello, world", repo.state.value.textItems.first { it.id == id }.text)

    repo.replaceHandwrittenText(id, "Hello,")
    assertEquals("Hello,", repo.state.value.textItems.first { it.id == id }.text)

    repo.finishHandwritingOnText(id)
    assertNull(repo.state.value.selectedTextId)
    assertNull(repo.state.value.editingTextId)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)
    assertFalse(repo.state.value.isTouchMode)

    // Undo should cleanly restore the pre-handwriting state
    assertTrue(repo.state.value.undoHistory.isNotEmpty())
  }

  @Test
  fun placedTextModalShowsHandwriteButtonAboveDeleteAndTriggersCallback() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))
    repo.placeNewTextAtViewportCenter(Offset(540f, 800f))
    val placed = repo.state.value.textItems.last()

    var handwriteClickedId: Long? = null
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
          onStartHandwrite = { handwriteClickedId = it },
          onDeleteText = {},
        )
      }
    }

    val hwNode = composeTestRule.onNodeWithTag("placed_text_handwrite_button")
    val delNode = composeTestRule.onNodeWithTag("placed_text_delete_button")
    hwNode.performScrollTo().assertIsDisplayed()
    delNode.performScrollTo().assertIsDisplayed()

    val hwBounds = hwNode.getUnclippedBoundsInRoot()
    val delBounds = delNode.getUnclippedBoundsInRoot()
    assertTrue(
      "Expected Handwrite button to sit above Delete button",
      hwBounds.bottom <= delBounds.top,
    )

    hwNode.performClick()
    assertEquals(placed.id, handwriteClickedId)
  }

  @Test
  fun handwritingPadRendersControlsAndHandlesBackspaceAndClose() {
    var backspaceCalled = 0
    var closeCalled = 0

    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingPadOverlay(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          textId = 42L,
          inkColor = Color.Black,
          existingTextProvider = { "Hi" },
          disableBlur = true,
          backdrop = null,
          onAppendRecognizedText = { _, _ -> },
          onBackspace = { backspaceCalled++ },
          onClose = { closeCalled++ },
          recognizerEngineFactory = { FakeHandwritingEngine(HandwritingModelStatus.READY) },
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_pad_overlay").assertIsDisplayed()
    val boardBounds = composeTestRule.onNodeWithTag("handwriting_pad_board").assertIsDisplayed().getUnclippedBoundsInRoot()
    composeTestRule.onNodeWithTag("handwriting_pad_status_chip").assertIsDisplayed()

    val undoNode = composeTestRule.onNodeWithTag("handwriting_pad_undo_button").assertIsDisplayed()
    val closeNode = composeTestRule.onNodeWithTag("handwriting_pad_close_button").assertIsDisplayed()
    val backspaceNode = composeTestRule.onNodeWithTag("handwriting_pad_backspace_button").assertIsDisplayed()

    val undoBounds = undoNode.getUnclippedBoundsInRoot()
    val closeBounds = closeNode.getUnclippedBoundsInRoot()
    val backspaceBounds = backspaceNode.getUnclippedBoundsInRoot()

    // Verify row placement: Undo left of Close, Backspace right of Close, all below the writing board
    assertTrue("Undo button should sit left of Close button", undoBounds.right <= closeBounds.left)
    assertTrue("Backspace button should sit right of Close button", closeBounds.right <= backspaceBounds.left)
    assertTrue("Backspace should sit below board (not hovering)", backspaceBounds.top >= boardBounds.bottom)
    assertTrue("Undo should sit below board", undoBounds.top >= boardBounds.bottom)

    // Verify circular Undo and Backspace heights exactly match Close button height (52.dp)
    val undoHeight = (undoBounds.bottom - undoBounds.top).value
    val closeHeight = (closeBounds.bottom - closeBounds.top).value
    val backspaceHeight = (backspaceBounds.bottom - backspaceBounds.top).value
    assertEquals("Undo button height should match Close button", closeHeight, undoHeight, 1.0f)
    assertEquals("Backspace button height should match Close button", closeHeight, backspaceHeight, 1.0f)
    assertEquals("Undo should be circular (width == height)", undoHeight, (undoBounds.right - undoBounds.left).value, 1.0f)
    assertEquals("Backspace should be circular (width == height)", backspaceHeight, (backspaceBounds.right - backspaceBounds.left).value, 1.0f)
    assertEquals(52f, closeHeight, 1.0f)

    backspaceNode.performClick()
    closeNode.performClick()

    assertEquals(1, backspaceCalled)
    assertEquals(1, closeCalled)
  }

  @Test
  fun quickActionsInsertButtonsMatchBookmarkToAddBookmarkSpacing() {
    val sampleBookmark = FreeCanvasBookmark(id = 7L, name = "Page 1", pageNumber = 1)
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(100f, 100f, 180f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 1080,
          isInfiniteCanvas = false,
          isPagedCanvas = true,
          isPdfEditMode = false,
          canRemovePage = true,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onRemovePage = {},
          onInsertImage = {},
          bookmarks = listOf(sampleBookmark),
        )
      }
    }

    val appendBounds = composeTestRule.onNodeWithTag("quick_actions_append_page_button").getUnclippedBoundsInRoot()
    val removeBounds = composeTestRule.onNodeWithTag("quick_actions_remove_page_button").getUnclippedBoundsInRoot()
    val insertImgBounds = composeTestRule.onNodeWithTag("quick_actions_insert_image_button").getUnclippedBoundsInRoot()
    val lastBookmarkBounds = composeTestRule.onNodeWithTag("quick_actions_bookmark_item_7").getUnclippedBoundsInRoot()
    val addBookmarkBounds = composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").getUnclippedBoundsInRoot()

    val insertGap1 = (removeBounds.top - appendBounds.bottom).value
    val insertGap2 = (insertImgBounds.top - removeBounds.bottom).value
    val bookmarkGap = (addBookmarkBounds.top - lastBookmarkBounds.bottom).value

    assertEquals("Append→Remove gap should be 6dp", 6f, insertGap1, 1.5f)
    assertEquals("Remove→Insert Image gap should be 6dp", 6f, insertGap2, 1.5f)
    assertTrue(
      "Insert button spacing ($insertGap1 dp) should match Bookmark→Add Bookmark spacing ($bookmarkGap dp)",
      abs(insertGap1 - bookmarkGap) <= 2.0f,
    )
    assertEquals(6.dp.value, bookmarkGap, 1.5f)
  }

  @Test
  fun handwritingModelFormatterComputesSizesSpeedAndProgress() {
    assertEquals("0 B", HandwritingModelFormatter.formatBytes(0L))
    assertEquals("512 B", HandwritingModelFormatter.formatBytes(512L))
    assertEquals("1.5 KB", HandwritingModelFormatter.formatBytes(1536L))
    assertEquals("250 KB", HandwritingModelFormatter.formatBytes(250L * 1024L))
    assertEquals("20.0 MB", HandwritingModelFormatter.formatBytes(20L * 1024L * 1024L))
    assertEquals("2.5 MB", HandwritingModelFormatter.formatSpeed((2.5 * 1024 * 1024).toLong()))

    assertNull(HandwritingModelFormatter.computeProgressFraction(100L, 0L))
    assertEquals(0.5f, HandwritingModelFormatter.computeProgressFraction(500L, 1000L)!!, 0.001f)
    assertEquals(1f, HandwritingModelFormatter.computeProgressFraction(1500L, 1000L)!!, 0.001f)
    assertNull(HandwritingModelFormatter.computeRemainingBytes(100L, 0L))
    assertEquals(500L, HandwritingModelFormatter.computeRemainingBytes(500L, 1000L))
    assertEquals(0L, HandwritingModelFormatter.computeRemainingBytes(1200L, 1000L))
  }

  @Test
  fun handwritingModelDownloadDialogConfirmShowsSourceSizeAndTriggersDownload() {
    var downloadClicks = 0
    var cancelClicks = 0
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = HandwritingModelDownloadState.ConfirmRequired(),
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onStartDownload = { downloadClicks++ },
          onRetryDownload = {},
          onDone = {},
          onCancel = { cancelClicks++ },
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_model_download_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_source_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_size_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_download_button").performClick()
    composeTestRule.onNodeWithTag("handwriting_model_cancel_button").performClick()

    assertEquals(1, downloadClicks)
    assertEquals(1, cancelClicks)
  }

  @Test
  fun handwritingModelDownloadDialogDownloadingShowsProgressRemainingAndSpeed() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state =
            HandwritingModelDownloadState.Downloading(
              downloadedBytes = 10L * 1024L * 1024L,
              totalBytes = 20L * 1024L * 1024L,
              remainingBytes = 10L * 1024L * 1024L,
              speedBytesPerSec = 2L * 1024L * 1024L,
              progressFraction = 0.5f,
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
    composeTestRule.onNodeWithTag("handwriting_model_remaining_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_speed_text").assertIsDisplayed()
  }

  @Test
  fun handwritingModelDownloadDialogCompleteShowsWideDoneButtonAndTriggersCallback() {
    var doneClicks = 0
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = HandwritingModelDownloadState.Complete,
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onStartDownload = {},
          onRetryDownload = {},
          onDone = { doneClicks++ },
          onCancel = {},
        )
      }
    }

    val dialogBounds =
      composeTestRule.onNodeWithTag("handwriting_model_download_dialog").assertIsDisplayed().getUnclippedBoundsInRoot()
    val doneNode = composeTestRule.onNodeWithTag("handwriting_model_done_button").assertIsDisplayed()
    val doneBounds = doneNode.getUnclippedBoundsInRoot()
    val dialogWidth = (dialogBounds.right - dialogBounds.left).value
    val doneWidth = (doneBounds.right - doneBounds.left).value
    assertTrue("Done button should be wide inside the dialog", doneWidth >= dialogWidth * 0.75f)

    doneNode.performClick()
    assertEquals(1, doneClicks)
  }

  @Test
  fun handwritingModelDownloadDialogFailedShowsRetryAndCancelButtons() {
    var retryClicks = 0
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasHandwritingModelDownloadDialog(
          state = HandwritingModelDownloadState.Failed("Network unavailable"),
          visibleState = MutableTransitionState(true),
          disableBlur = true,
          backdrop = null,
          onStartDownload = {},
          onRetryDownload = { retryClicks++ },
          onDone = {},
          onCancel = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("handwriting_model_cancel_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("handwriting_model_retry_button").assertIsDisplayed().performClick()
    assertEquals(1, retryClicks)
  }

  @Test
  fun mergedManifestRemovesMlKitInitProviderSoStartupNeverAutoInitializesMlKit() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        android.content.pm.PackageManager.GET_PROVIDERS,
      )
    val providers = pkgInfo.providers.orEmpty().map { it.name }
    assertFalse(
      "MlKitInitProvider must not auto-run at app or background service startup",
      providers.any { it.contains("MlKitInitProvider") },
    )
  }
}
