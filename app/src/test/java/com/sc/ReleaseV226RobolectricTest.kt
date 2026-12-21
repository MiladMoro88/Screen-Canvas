package com.sc

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlaySize
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasSaveIndexCache
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.TextPaletteSection
import com.sc.freecanvas.computeFreeCanvasHostZIndex
import com.sc.freecanvas.resolveFreeCanvasMorphTargetRect
import com.sc.overlay.OverlayActiveToolKind
import com.sc.overlay.overlayBubbleDiameterFor
import com.sc.overlay.overlaySizeSpec
import com.sc.overlay.resolveOverlayActiveToolKind
import com.sc.ui.MainMenuSettingsCard
import com.sc.ui.MenuSettingsCallbacks
import com.sc.ui.components.BrushPaletteSection
import com.sc.ui.components.HighlightPaletteSection
import com.sc.ui.components.resolveSelectedPaletteSlot
import com.sc.ui.computeSearchPopupMorphFrame
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV226RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun noOpCallbacks() =
    MenuSettingsCallbacks(
      onToggleScreenAlwaysOn = {},
      onToggleAutoHideTopBarInFreeCanvas = {},
      onToggleRotateScreenIndependently = {},
      onToggleDisableBlur = {},
      onToggleEnhancedBlur = {},
      onToggleEasterEgg = {},
      onSelectOverlayDirection = {},
      onToggleOverlayHorizontalLtr = {},
      onSelectOverlaySize = {},
      onSelectOverlayTransparency = {},
      onOverlayBrushSizeChange = {},
      onOverlayHighlightSizeChange = {},
      onOverlayHighlightOpacityChange = {},
      onOverlayEraserSizeChange = {},
      onToggleOverlayStrokeEraser = {},
      onToggleOverlayShapeAutoCorrection = {},
      onToggleOverlayAlignToEightAxis = {},
      onOpenOverlayGestures = {},
      onSelectFreeCanvasBg = {},
      onOpenFreeCanvasBgPicker = {},
      onSelectFreeCanvasPageDecoration = {},
      onSelectFreeCanvasPageDecorationType = {},
      onSelectFreeCanvasDirection = {},
      onToggleFreeCanvasHorizontalLtr = {},
      onSelectFreeCanvasSize = {},
      onSelectFreeCanvasTransparency = {},
      onFreeCanvasBrushSizeChange = {},
      onFreeCanvasHighlightSizeChange = {},
      onFreeCanvasHighlightOpacityChange = {},
      onFreeCanvasTextSizeChange = {},
      onSelectFreeCanvasFont = { _, _ -> },
      onImportFontClick = {},
      onRequestDeleteFont = {},
      onFreeCanvasEraserSizeChange = {},
      onToggleFreeCanvasStrokeEraser = {},
      onToggleAutoSave = {},
      onToggleAutoSaveManualOnly = {},
      onToggleSaveViewpointLocation = {},
      onTogglePreserveCanvasBg = {},
      onBrowseExportLocation = {},
      onResetExportLocation = {},
      onOpenFreeCanvasGestures = {},
      onToggleFreeCanvasShapeAutoCorrection = {},
      onToggleFreeCanvasAlignToEightAxis = {},
      onToggleRelativeSizeScaling = {},
      onOpenPalettePicker = {},
      onToggleSyncSettings = {},
    )

  @Test
  fun `resolveSelectedPaletteSlot defaults to zero and matches exact color`() {
    val palette = CanvasPalette.colors.map { it.color }
    assertEquals(0, resolveSelectedPaletteSlot(palette, null))
    assertEquals(0, resolveSelectedPaletteSlot(palette, Color(0xFF123456)))
    assertEquals(3, resolveSelectedPaletteSlot(palette, palette[3]))
    assertEquals(palette.lastIndex, resolveSelectedPaletteSlot(palette, palette.last()))
  }

  @Test
  fun `palette sections mark default slot selected and invoke long press callback`() {
    val brushPalette = CanvasPalette.colors.map { it.color }
    val highlightPalette = CanvasHighlightPalette.colors.map { it.color }
    var longPressedBrush = -1
    var longPressedHighlight = -1
    var longPressedText = -1

    composeTestRule.setContent {
      ScreenCanvasTheme(darkTheme = true) {
        Column {
          BrushPaletteSection(
            paletteColors = brushPalette,
            selectedColor = brushPalette[0],
            onClickSlot = {},
            onLongPressSlot = { longPressedBrush = it },
          )
          HighlightPaletteSection(
            paletteColors = highlightPalette,
            selectedColor = highlightPalette[2],
            onClickSlot = {},
            onLongPressSlot = { longPressedHighlight = it },
          )
          TextPaletteSection(
            paletteColors = FreeCanvasTextPalette.defaultPaletteColors,
            selectedColorIndex = 0,
            onClickSlot = {},
            onLongPressSlot = { longPressedText = it },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("app_palette_circle_0").assertIsSelected()
    composeTestRule.onNodeWithTag("app_highlight_palette_circle_2").assertIsSelected()
    composeTestRule.onNodeWithTag("text_default_color_swatch_1").assertIsSelected()

    composeTestRule.onNodeWithTag("app_palette_circle_2").performTouchInput { longClick() }
    composeTestRule.onNodeWithTag("app_highlight_palette_circle_1").performTouchInput { longClick() }
    composeTestRule.onNodeWithTag("text_default_color_swatch_3").performTouchInput { longClick() }

    assertEquals(2, longPressedBrush)
    assertEquals(1, longPressedHighlight)
    assertEquals(3, longPressedText)
  }

  @Test
  fun `search popup morph stays fully opaque throughout open and close progress`() {
    val origin = Rect(40f, 800f, 960f, 920f)
    val targetPill = Rect(40f, 120f, 960f, 240f)
    val targetPopup = Rect(24f, 96f, 976f, 1400f)

    assertEquals(0f, computeSearchPopupMorphFrame(0f, origin, targetPill, targetPopup).popupAlpha, 0.001f)
    listOf(0.05f, 0.1f, 0.25f, 0.4f, 0.65f, 0.8f, 1f).forEach { p ->
      val frame = computeSearchPopupMorphFrame(p, origin, targetPill, targetPopup)
      assertEquals("Expected opaque popup at progress=$p", 1f, frame.popupAlpha, 0.001f)
    }
  }

  @Test
  fun `synced general settings wraps overlay gestures in exclusive tools group box`() {
    composeTestRule.setContent {
      ScreenCanvasTheme(darkTheme = false) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          MainMenuSettingsCard(
            uiState = DrawingUiState(syncSettingsEnabled = true),
            freeCanvasState = FreeCanvasUiState(),
            callbacks = noOpCallbacks(),
            onClickResetSettings = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("settings_group_general").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(1_000L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("general_overlay_group_tools").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `free canvas morph target and zIndex handle button behind top bar safely`() {
    val (fallbackRect, fallbackBehind) =
      resolveFreeCanvasMorphTargetRect(
        rawBounds = Rect(0f, 0f, 0f, 0f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 160f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        isClosing = true,
      )
    assertFalse(fallbackBehind)
    assertTrue(fallbackRect.width > 100f && fallbackRect.height > 100f)

    val (tuckedRect, isBehind) =
      resolveFreeCanvasMorphTargetRect(
        rawBounds = Rect(80f, 40f, 1000f, 200f),
        fullWidthPx = 1080f,
        fullHeightPx = 2400f,
        defaultHeightPx = 160f,
        stickyTopBarActive = true,
        stickyTopBarBottomPx = 220f,
        isClosing = true,
      )
    assertTrue(isBehind)
    assertEquals(80f, tuckedRect.left, 0.01f)
    assertEquals(1000f, tuckedRect.right, 0.01f)
    assertEquals(2f, computeFreeCanvasHostZIndex(true, true, true, 0.5f, 220f), 0.001f)
    assertEquals(2f, computeFreeCanvasHostZIndex(true, true, true, 0.8f, 220f), 0.001f)
    assertEquals(10f, computeFreeCanvasHostZIndex(true, true, true, 0.9f, 220f), 0.001f)
    assertEquals(10f, computeFreeCanvasHostZIndex(true, true, false, 0.5f, 220f), 0.001f)
  }

  @Test
  fun `overlay bubble helpers resolve tool kind and minimum diameter`() {
    assertEquals(OverlayActiveToolKind.BRUSH, resolveOverlayActiveToolKind(DrawingTool.BRUSH, false))
    assertEquals(OverlayActiveToolKind.HIGHLIGHTER, resolveOverlayActiveToolKind(DrawingTool.HIGHLIGHTER, false))
    assertEquals(OverlayActiveToolKind.ERASER, resolveOverlayActiveToolKind(DrawingTool.ERASER, false))
    assertEquals(OverlayActiveToolKind.TEXT, resolveOverlayActiveToolKind(DrawingTool.BRUSH, false, isTextToolActive = true))
    assertEquals(OverlayActiveToolKind.TOUCH, resolveOverlayActiveToolKind(DrawingTool.ERASER, true, isTextToolActive = true))

    OverlaySize.entries.forEach { size ->
      val spec = overlaySizeSpec(size)
      val minor = spec.buttonSize + spec.padMinor * 2
      val bubble = overlayBubbleDiameterFor(spec)
      assertTrue(bubble >= 48.dp)
      assertTrue(bubble > minor)
    }
  }

  @Test
  fun `save index cache diff detects unchanged added changed and removed slots`() {
    val slot1 =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Alpha",
        strokes = emptyList(),
        updatedAtMs = 100L,
        bookmarks = listOf(FreeCanvasBookmark(id = 1L, pageNumber = 2, name = "Intro")),
      )
    val slot2 =
      FreeCanvasSaveSlot(
        id = 2L,
        name = "Beta",
        strokes = emptyList(),
        updatedAtMs = 200L,
      )
    val slot3 =
      FreeCanvasSaveSlot(
        id = 3L,
        name = "Gamma",
        strokes = emptyList(),
        updatedAtMs = 300L,
      )
    val slot2Renamed = slot2.copy(name = "Beta Edited", updatedAtMs = 250L)

    val cached = listOf(slot1, slot2, slot3).map(FreeCanvasSaveIndexCache::toCacheEntry)
    val incoming =
      listOf(
        slot1,
        slot2Renamed,
        FreeCanvasSaveSlot(id = 4L, name = "Delta", strokes = emptyList(), updatedAtMs = 400L),
      )
        .map(FreeCanvasSaveIndexCache::toCacheEntry)

    val diff = FreeCanvasSaveIndexCache.computeSaveSlotCacheDiff(cached, incoming)
    assertEquals(listOf(1L), diff.unchanged.map { it.id })
    assertEquals(listOf(2L, 4L), diff.addedOrChanged.map { it.id })
    assertEquals(listOf(3L), diff.removedIds)

    val merged = FreeCanvasSaveIndexCache.mergeCacheEntries(diff, incoming.map { it.id })
    assertEquals(listOf(1L, 2L, 4L), merged.map { it.id })
    assertEquals("Beta Edited", merged[1].name)

    val roundTripped =
      FreeCanvasSaveIndexCache.decodeIndexJson(FreeCanvasSaveIndexCache.encodeIndexJson(merged))
    assertEquals(merged, roundTripped)

    val context = ApplicationProvider.getApplicationContext<Context>()
    FreeCanvasSaveIndexCache.saveCachedEntries(context, merged)
    assertEquals(merged, FreeCanvasSaveIndexCache.loadCachedEntries(context))
  }

  @Test
  fun `jumped to page toast string prefix matches localized message`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val templatePrefix =
      context.getString(R.string.free_canvas_save_info_jumped_page_toast, 0).substringBefore("0")
    val actual = context.getString(R.string.free_canvas_save_info_jumped_page_toast, 12)
    assertTrue(actual.startsWith(templatePrefix))
  }
}
