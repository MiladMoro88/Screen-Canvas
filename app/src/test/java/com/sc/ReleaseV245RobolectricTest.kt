package com.sc

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasSaveIndexCache
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.ui.MainMenuUiCache
import com.sc.ui.theme.ScreenCanvasTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV245RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Before
  fun setUp() {
    AppCacheManager.resetInMemoryStateForTesting()
    val ctx = RuntimeEnvironment.getApplication()
    AppCacheManager.metaFile(ctx).delete()
    FreeCanvasSaveIndexCache.invalidate(ctx)
    MainMenuUiCache.clearAll()
  }

  @Test
  fun `app cache metadata writes on first run and invalidates on version change`() {
    val ctx = RuntimeEnvironment.getApplication()
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Note 1",
        strokes = emptyList(),
        updatedAtMs = 100L,
      )
    val entry = FreeCanvasSaveIndexCache.toCacheEntry(slot)

    // First validation initializes metadata for version 95 / 2.4.4
    val first =
      AppCacheManager.validateAndPrepare(
        context = ctx,
        currentVersionCode = 95,
        currentVersionName = "2.4.4",
        nowMs = 1000L,
      )
    assertTrue(first.invalidated)
    assertTrue(AppCacheManager.metaFile(ctx).isFile)

    FreeCanvasSaveIndexCache.saveCachedEntries(
      context = ctx,
      entries = listOf(entry),
      appVersionCode = 95,
      appVersionName = "2.4.4",
    )
    assertTrue(File(ctx.filesDir, FreeCanvasSaveIndexCache.CACHE_FILE_NAME).isFile)

    // Matching version keeps cache intact
    val same =
      AppCacheManager.validateAndPrepare(
        context = ctx,
        currentVersionCode = 95,
        currentVersionName = "2.4.4",
        nowMs = 2000L,
      )
    assertFalse(same.invalidated)
    assertTrue(File(ctx.filesDir, FreeCanvasSaveIndexCache.CACHE_FILE_NAME).isFile)

    // Version bump invalidates metadata and deletes stale menu saves cache
    val bumped =
      AppCacheManager.validateAndPrepare(
        context = ctx,
        currentVersionCode = 96,
        currentVersionName = "2.4.5",
        nowMs = 3000L,
      )
    assertTrue(bumped.invalidated)
    assertEquals(95, bumped.previousVersionCode)
    assertEquals("2.4.4", bumped.previousVersionName)
    assertFalse(File(ctx.filesDir, FreeCanvasSaveIndexCache.CACHE_FILE_NAME).isFile)
    val meta = AppCacheManager.readMetadata(ctx)
    assertNotNull(meta)
    assertEquals(96, meta?.versionCode)
    assertEquals("2.4.5", meta?.versionName)
  }

  @Test
  fun `save index cache rejects mismatched app version and hashes schema and coordinate bookmarks`() {
    val baseSlot =
      FreeCanvasSaveSlot(
        id = 7L,
        name = "Infinite Canvas",
        strokes = emptyList(),
        updatedAtMs = 500L,
        schemaMetadataJson = """{"layoutMode":"infinite"}""",
        bookmarks =
          listOf(
            FreeCanvasBookmark(
              id = 1L,
              pageNumber = 1,
              name = "Origin",
              isCoordinate = true,
              coordX = 0,
              coordY = 0,
            )
          ),
      )
    val entry = FreeCanvasSaveIndexCache.toCacheEntry(baseSlot)
    val encoded =
      FreeCanvasSaveIndexCache.encodeIndexJson(
        entries = listOf(entry),
        appVersionCode = 96,
        appVersionName = "2.4.5",
      )

    assertEquals(
      1,
      FreeCanvasSaveIndexCache.decodeIndexJson(
        raw = encoded,
        expectedVersionCode = 96,
        expectedVersionName = "2.4.5",
      ).size,
    )
    assertTrue(
      FreeCanvasSaveIndexCache.decodeIndexJson(
        raw = encoded,
        expectedVersionCode = 95,
        expectedVersionName = "2.4.4",
      ).isEmpty()
    )

    val movedBookmark =
      baseSlot.copy(
        bookmarks =
          listOf(
            baseSlot.bookmarks.first().copy(coordX = 120, coordY = -45)
          )
      )
    val changedSchema =
      baseSlot.copy(schemaMetadataJson = """{"layoutMode":"paged"}""")

    assertNotEquals(
      FreeCanvasSaveIndexCache.computeContentSignature(baseSlot),
      FreeCanvasSaveIndexCache.computeContentSignature(movedBookmark),
    )
    assertNotEquals(
      FreeCanvasSaveIndexCache.computeContentSignature(baseSlot),
      FreeCanvasSaveIndexCache.computeContentSignature(changedSchema),
    )
  }

  @Test
  fun `fast startup keeps lightweight prewarm bounds and main menu cache warms cleanly`() {
    assertTrue(FastStartupService.MAX_PREWARMED_PDF_THUMBNAILS <= 6)
    assertTrue(FastStartupService.MAX_PREWARMED_IMPORTED_FONTS <= 4)

    val ctx = RuntimeEnvironment.getApplication()
    AppCacheManager.warmMainMenuAndGuiCache(
      context = ctx,
      currentVersionCode = 96,
      currentVersionName = "2.4.5",
      nowMs = 4000L,
    )
    val meta = AppCacheManager.readMetadata(ctx)
    assertNotNull(meta)
    assertEquals(4000L, meta?.lastGuiPrewarmAtMs)
    assertNotNull(MainMenuUiCache.getLauncherBackgroundDrawable(ctx))
  }

  @Test
  fun `quick actions renders compact buttons and bookmarks cleanly`() {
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
          bookmarks = listOf(FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Top")),
          onJumpToBookmark = {},
          onAddBookmark = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("quick_actions_save_now_button").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_center_viewpoint_button").assertExists()
    composeTestRule.onNodeWithTag("quick_actions_insert_image_button").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("quick_actions_bookmark_item_1").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("quick_actions_add_bookmark_button").performScrollTo().assertExists()
  }
}
