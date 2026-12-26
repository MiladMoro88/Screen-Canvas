package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.VIEWPOINT_MARKER_FADE_IN_MS
import com.sc.freecanvas.VIEWPOINT_MARKER_FADE_OUT_MS
import com.sc.freecanvas.VIEWPOINT_MARKER_STOP_DEBOUNCE_MS
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV244RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `viewpoint marker fade in and fade out durations are exactly 300ms`() {
    assertEquals(300, VIEWPOINT_MARKER_FADE_IN_MS)
    assertEquals(300, VIEWPOINT_MARKER_FADE_OUT_MS)
    assertTrue(VIEWPOINT_MARKER_STOP_DEBOUNCE_MS in 50L..150L)
  }

  @Test
  fun `quick actions renders bookmarks group with iconless bookmark buttons and add button`() {
    var jumpedBookmark: FreeCanvasBookmark? = null
    var addClicked = false
    val bookmarks =
      listOf(
        FreeCanvasBookmark(id = 10L, pageNumber = 1, name = "Chapter One"),
        FreeCanvasBookmark(id = 20L, pageNumber = 3, name = "Diagram", isCoordinate = true, coordX = 12, coordY = -8),
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(24f, 80f, 360f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 0,
          isInfiniteCanvas = true,
          isPagedCanvas = false,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
          bookmarks = bookmarks,
          onJumpToBookmark = { jumpedBookmark = it },
          onAddBookmark = { addClicked = true },
        )
      }
    }

    composeTestRule.onNodeWithText("Bookmarks").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_bookmark_item_10").performScrollTo().performClick()
    assertEquals(10L, jumpedBookmark?.id)

    composeTestRule.onNodeWithTag("quick_actions_bookmark_item_20").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").performScrollTo().performClick()
    assertTrue(addClicked)
  }

  @Test
  fun `quick actions with no bookmarks shows only add bookmark button`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(24f, 80f, 360f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 0,
          isInfiniteCanvas = false,
          isPagedCanvas = true,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
          bookmarks = emptyList(),
        )
      }
    }

    composeTestRule.onNodeWithText("Bookmarks").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_actions_bookmark_item_10").assertDoesNotExist()
  }

  @Test
  fun `persian strings exist for v244 quick actions add bookmark`() {
    val context = RuntimeEnvironment.getApplication()
    val faConfig = android.content.res.Configuration(context.resources.configuration)
    faConfig.setLocale(java.util.Locale.forLanguageTag("fa"))
    val faResources = context.createConfigurationContext(faConfig).resources

    val en = context.getString(R.string.quick_actions_add_bookmark)
    val fa = faResources.getString(R.string.quick_actions_add_bookmark)
    assertTrue(en.isNotBlank())
    assertTrue(fa.isNotBlank())
    assertTrue(en != fa)
  }
}
