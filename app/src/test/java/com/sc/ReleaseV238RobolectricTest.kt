package com.sc

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.AppLanguage
import com.sc.drawing.DrawingRepository
import com.sc.drawing.OverlayDirection
import com.sc.overlay.OverlayPopover
import com.sc.freecanvas.FREE_CANVAS_MIN_ZOOM
import com.sc.freecanvas.FreeCanvasToolOverlay
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.AppLanguageSection
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.createLocalizedContext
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
class ReleaseV238RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `all three dynamic shortcuts translate to Persian and English without static ID collisions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val staticIds = mutableListOf<String>()
    val parser = context.resources.getXml(R.xml.shortcuts)
    while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
      if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "shortcut") {
        parser.getAttributeValue("http://schemas.android.com/apk/res/android", "shortcutId")?.let {
          staticIds.add(it)
        }
      }
      parser.next()
    }
    parser.close()
    assertTrue(staticIds.isEmpty())

    DrawingRepository.syncSystemShortcuts(
      context = context,
      waterCanvasEnabled = true,
      language = AppLanguage.PERSIAN,
    )
    val faContext = createLocalizedContext(context, AppLanguage.PERSIAN)
    val faShortcuts = ShortcutManagerCompat.getDynamicShortcuts(context).associateBy { it.id }

    assertEquals(3, faShortcuts.size)
    assertEquals(
      faContext.getString(R.string.launch_overlay),
      faShortcuts[DrawingRepository.LAUNCH_OVERLAY_SHORTCUT_ID]?.shortLabel?.toString(),
    )
    assertEquals(
      faContext.getString(R.string.free_canvas_button),
      faShortcuts[DrawingRepository.FREE_CANVAS_SHORTCUT_ID]?.shortLabel?.toString(),
    )
    assertEquals(
      faContext.getString(R.string.water_canvas_title),
      faShortcuts[DrawingRepository.WATER_CANVAS_SHORTCUT_ID]?.shortLabel?.toString(),
    )
    assertFalse(
      faShortcuts.containsKey("launch_overlay") || faShortcuts.containsKey("open_free_canvas")
    )

    DrawingRepository.syncSystemShortcuts(
      context = context,
      waterCanvasEnabled = true,
      language = AppLanguage.ENGLISH,
    )
    val enContext = createLocalizedContext(context, AppLanguage.ENGLISH)
    val enShortcuts = ShortcutManagerCompat.getDynamicShortcuts(context).associateBy { it.id }
    assertEquals(
      enContext.getString(R.string.launch_overlay),
      enShortcuts[DrawingRepository.LAUNCH_OVERLAY_SHORTCUT_ID]?.shortLabel?.toString(),
    )
    assertEquals(
      enContext.getString(R.string.free_canvas_button),
      enShortcuts[DrawingRepository.FREE_CANVAS_SHORTCUT_ID]?.shortLabel?.toString(),
    )
    assertEquals(
      enContext.getString(R.string.water_canvas_title),
      enShortcuts[DrawingRepository.WATER_CANVAS_SHORTCUT_ID]?.shortLabel?.toString(),
    )
  }

  @Test
  fun `auto rotation display resolution and angle hysteresis prevent rapid landscape flipping`() {
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.resolveOrientationFromDisplay(Surface.ROTATION_90, Configuration.ORIENTATION_LANDSCAPE),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
      MainActivity.resolveOrientationFromDisplay(Surface.ROTATION_270, Configuration.ORIENTATION_LANDSCAPE),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.resolveOrientationFromDisplay(Surface.ROTATION_0, Configuration.ORIENTATION_PORTRAIT),
    )

    // Mild tilt from portrait stays portrait
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.classifySensorOrientation(3.2f, 9.2f, 0.5f, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    )
    // Strong landscape tilt transitions to landscape
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.classifySensorOrientation(9.1f, 1.5f, 0.5f, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    )
    // Dead-zone tilt while already in landscape preserves landscape (no rapid snap back)
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.classifySensorOrientation(6.5f, 7.0f, 0.5f, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    )
    // Nearly flat device preserves current orientation (z/g = 9.5/9.72 > 0.80)
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.classifySensorOrientation(0.5f, 2.0f, 9.5f, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    )
    // Clear upright rotation returns to portrait
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.classifySensorOrientation(1.0f, 9.5f, 0.5f, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    )
  }

  @Test
  fun `AppLanguageSection displays localized App Language title in English and Persian`() {
    var lang by mutableStateOf(AppLanguage.ENGLISH)
    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = lang) {
        AppLanguageSection(
          selectedLanguage = lang,
          onSelectLanguage = { lang = it },
        )
      }
    }

    composeTestRule.onNodeWithText("App Language").assertIsDisplayed()

    composeTestRule.runOnIdle { lang = AppLanguage.PERSIAN }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("زبان برنامه").assertIsDisplayed()
  }

  @Test
  fun `free canvas minimum zoom allows zooming out twice as far`() {
    assertEquals(0.125f, FREE_CANVAS_MIN_ZOOM, 0.0001f)
  }

  @Test
  fun `unit_px_value formats px in English and پیکسل in Persian`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val enContext = createLocalizedContext(context, AppLanguage.ENGLISH)
    val faContext = createLocalizedContext(context, AppLanguage.PERSIAN)

    assertEquals("24 px", enContext.getString(R.string.unit_px_value, 24))
    val faValue = faContext.getString(R.string.unit_px_value, 24)
    assertTrue("Expected Persian px label to contain پیکسل, got: $faValue", faValue.contains("پیکسل"))
  }

  @Test
  fun `vertical FreeCanvasToolOverlay remains visible on screen in Persian RTL mode`() {
    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.PERSIAN) {
        Box(modifier = Modifier.fillMaxSize().testTag("free_canvas_test_root")) {
          FreeCanvasToolOverlay(
            uiState = FreeCanvasUiState(overlayDirection = OverlayDirection.VERTICAL),
            chromeVisible = true,
            disableBlur = true,
            isCollapsed = false,
            openPopover = OverlayPopover.NONE,
            backdrop = null,
            topBarBottomPx = 0,
            onDismissPopover = {},
            onSelectTool = {},
            onClickTextTool = {},
            onLongPressBrush = {},
            onLongPressHighlight = {},
            onLongPressEraser = {},
            onUndo = {},
            onRedo = {},
            onToggleCollapse = {},
            onClearCanvas = {},
            onBrushThicknessChange = {},
            onSelectColor = {},
            onHighlightThicknessChange = {},
            onHighlightOpacityChange = {},
            onSelectHighlightColor = {},
            onEraserThicknessChange = {},
            onUpdateBrushPaletteColor = { _, _ -> },
            onResetBrushPaletteColor = {},
            onUpdateHighlightPaletteColor = { _, _ -> },
            onResetHighlightPaletteColor = {},
            onSelectSize = {},
            onSelectTransparency = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val rootBounds = composeTestRule.onNodeWithTag("free_canvas_test_root").getUnclippedBoundsInRoot()
    val pillNode = composeTestRule.onNodeWithTag("free_canvas_vertical_pill")
    pillNode.assertIsDisplayed()
    val pillBounds = pillNode.getUnclippedBoundsInRoot()
    assertNotNull(pillBounds)
    assertTrue(
      "Expected vertical pill left bound >= 0 in Persian RTL, got ${pillBounds.left}",
      pillBounds.left.value >= rootBounds.left.value,
    )
    assertTrue(
      "Expected vertical pill right bound <= root right (${rootBounds.right}) in Persian RTL, got ${pillBounds.right}",
      pillBounds.right.value <= rootBounds.right.value + 1f,
    )
  }
}
