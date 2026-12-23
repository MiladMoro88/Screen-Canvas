package com.sc

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFingerGroup
import com.sc.freecanvas.FreeCanvasGestureDefaults
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasSaveInfoModal
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.computeFullResPdfPngDimensions
import com.sc.freecanvas.formatExportImageBaseName
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.ui.WelcomeCard
import com.sc.ui.components.ActiveStrokePathCache
import com.sc.ui.components.GestureConfiguratorModal
import com.sc.ui.components.LocalBlurEnabled
import com.sc.ui.components.LocalEnhancedBlurEnabled
import com.sc.ui.theme.ScreenCanvasTheme
import androidx.compose.animation.core.MutableTransitionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV223RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `png export filename starts with save name and includes date and time`() {
    val cal = SimpleDateFormat("MM-dd-yyyy_HH-mm-ss", Locale.US)
    val ts = cal.parse("04-15-2026_14-05-09")!!.time
    assertEquals("Physics_Notes_04-15-2026_14-05-09", formatExportImageBaseName("Physics_Notes", ts))
    assertEquals("FreeCanvas_04-15-2026_14-05-09", formatExportImageBaseName("", ts))
    assertEquals("FreeCanvas_04-15-2026_14-05-09", formatExportImageBaseName(null, ts))
  }

  @Test
  fun `long pdf png export preserves crisp width and full height without 2048 height cap`() {
    val (outW, outH) = computeFullResPdfPngDimensions(cropWidth = 1000f, cropHeight = 4000f)
    assertEquals(2048, outW)
    assertTrue("Expected full height around 8192px, got $outH", outH in 8180..8200)
  }

  @Test
  fun `enhanced blur defaults to disabled and Appearance subgroup string is defined`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse(DrawingUiState().enhancedBlurEnabled)
    assertEquals("Appearance", context.getString(R.string.settings_group_appearance))
    assertEquals("Save Now", context.getString(R.string.free_canvas_save_now))
  }

  @Test
  fun `active stroke path cache reuses highlighter path when stroke is unchanged`() {
    val cache = ActiveStrokePathCache()
    val stroke =
      DrawingStroke(
        id = 12L,
        points = listOf(Offset(10f, 10f), Offset(100f, 10f), Offset(200f, 20f)),
        color = Color(0x80FFEE00),
        strokeWidthPx = 40f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    val first = cache.pathForHighlighterStroke(stroke, 40f)
    val second = cache.pathForHighlighterStroke(stroke, 40f)
    assertSame("Unchanged active highlighter stroke must hit path cache", first, second)
  }

  @Test
  fun `persistActiveSlotViewportIfChanged silently updates viewport without changing unsaved or updatedAt`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.ensureInitialSlotOnOpen()
    repo.startStrokeAtCanvasPoint(Offset(50f, 50f))
    repo.finishStroke()
    val saved = repo.saveToSlot(0, customName = "Viewport Test")
    assertNotNull(saved)
    val originalUpdatedAt = saved!!.updatedAtMs
    repo.setSaveViewpointLocationEnabled(true)
    repo.setPanOffsetExact(Offset(-120f, -240f))
    assertFalse("Panning alone must not mark canvas unsaved", repo.state.value.hasUnsavedChanges)
    val persisted = repo.persistActiveSlotViewportIfChanged()
    assertTrue(persisted)
    val updated = repo.state.value.saveSlots.first { it.id == saved.id }
    assertTrue(updated.hasSavedViewport)
    assertEquals(originalUpdatedAt, updated.updatedAtMs)
    assertFalse(repo.state.value.hasUnsavedChanges)
    assertFalse("Calling again with unchanged viewport is a no-op", repo.persistActiveSlotViewportIfChanged())
  }

  @Test
  fun `free canvas gesture configurator hides two finger tab`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        GestureConfiguratorModal(
          visible = true,
          savedBindings = FreeCanvasGestureDefaults.defaultBindings,
          availableFingerGroups = FreeCanvasGestureDefaults.supportedFingerGroups,
          availableActions = FreeCanvasGestureDefaults.supportedActions,
          onDismiss = {},
          onSave = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    assertFalse(FreeCanvasGestureDefaults.supportedFingerGroups.contains(GestureFingerGroup.TWO_FINGERS))
    composeTestRule.onNodeWithText("2 Fingers").assertDoesNotExist()
    composeTestRule.onNodeWithText("3 Fingers").assertIsDisplayed()
    composeTestRule.onNodeWithText("4 Fingers").assertIsDisplayed()
  }

  @Test
  fun `save info modal displays Save Now button and triggers callback`() {
    var saveClicks = 0
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Note 1",
        strokes = emptyList(),
        textItems = emptyList(),
        lightBackgroundColor = Color.White,
        darkBackgroundColor = Color(0xFF14161A),
        activeBackgroundOverride = null,
        pageDecoration = FreeCanvasPageDecoration.BLANK,
        updatedAtMs = 1000L,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        CompositionLocalProvider(
          LocalBlurEnabled provides false,
          LocalEnhancedBlurEnabled provides false,
        ) {
          FreeCanvasSaveInfoModal(
            visible = true,
            visibleState = MutableTransitionState(true),
            uiState = FreeCanvasUiState(saveSlots = listOf(slot), activeSaveSlotId = 1L),
            slot = slot,
            isPdfViewMode = false,
            pdfStoragePath = null,
            currentPage = 1,
            totalPages = 1,
            bookmarks = emptyList(),
            disableBlur = true,
            canvasBackdrop = null,
            onDismiss = {},
            onRenameSave = {},
            onExportAsImage = {},
            onExportAsPdf = {},
            onExportAsFile = {},
            onJumpToPage = {},
            onToggleBookmark = {},
            onRenameBookmark = { _, _ -> },
            onSaveNow = { saveClicks++ },
            onDeleteSave = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_info_save_now_button").assertIsDisplayed().performClick()
    assertEquals(1, saveClicks)
  }

  @Test
  fun `welcome card renders full color app icon`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        WelcomeCard(morphToWaterCanvas = false)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("welcome_app_icon_color").assertIsDisplayed()
  }
}
