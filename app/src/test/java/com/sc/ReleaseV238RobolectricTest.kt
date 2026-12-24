package com.sc

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.AppLanguage
import com.sc.drawing.DrawingRepository
import com.sc.ui.AppLanguageSection
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.createLocalizedContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
  fun `all system shortcuts translate into Persian and switch back to English`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val faCtx = createLocalizedContext(ctx, AppLanguage.PERSIAN)

    DrawingRepository.syncSystemShortcuts(
      context = ctx,
      waterCanvasEnabled = true,
      language = AppLanguage.PERSIAN,
    )
    val faShortcuts = ShortcutManagerCompat.getDynamicShortcuts(ctx).associateBy { it.id }
    assertEquals(3, faShortcuts.size)
    assertEquals(
      faCtx.getString(R.string.launch_overlay),
      faShortcuts[DrawingRepository.LAUNCH_OVERLAY_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertEquals(
      faCtx.getString(R.string.free_canvas_button),
      faShortcuts[DrawingRepository.FREE_CANVAS_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertEquals(
      faCtx.getString(R.string.water_canvas_title),
      faShortcuts[DrawingRepository.WATER_CANVAS_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertNotEquals(
      ctx.getString(R.string.launch_overlay),
      faShortcuts[DrawingRepository.LAUNCH_OVERLAY_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertNotEquals(
      ctx.getString(R.string.free_canvas_button),
      faShortcuts[DrawingRepository.FREE_CANVAS_SHORTCUT_ID]?.shortLabel.toString(),
    )

    DrawingRepository.syncSystemShortcuts(
      context = ctx,
      waterCanvasEnabled = true,
      language = AppLanguage.ENGLISH,
    )
    val enShortcuts = ShortcutManagerCompat.getDynamicShortcuts(ctx).associateBy { it.id }
    assertEquals(
      ctx.getString(R.string.launch_overlay),
      enShortcuts[DrawingRepository.LAUNCH_OVERLAY_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertEquals(
      ctx.getString(R.string.free_canvas_button),
      enShortcuts[DrawingRepository.FREE_CANVAS_SHORTCUT_ID]?.shortLabel.toString(),
    )
    assertEquals(
      ctx.getString(R.string.water_canvas_title),
      enShortcuts[DrawingRepository.WATER_CANVAS_SHORTCUT_ID]?.shortLabel.toString(),
    )
  }

  @Test
  fun `sensor orientation resolver preserves reverse landscape and hysteresis avoids jitter`() {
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
    // Mild upward tilt while in landscape must stay in landscape instead of flapping to portrait
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.classifySensorOrientation(
        x = 6.2f,
        y = 3.8f,
        z = 2.0f,
        currentOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      ),
    )
    // Clear upright tilt switches cleanly back to portrait
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.classifySensorOrientation(
        x = 0.5f,
        y = 9.2f,
        z = 1.2f,
        currentOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      ),
    )
  }

  @Test
  fun `AppLanguageSection displays App Language title in English and Persian`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val faCtx = createLocalizedContext(ctx, AppLanguage.PERSIAN)
    assertEquals("App Language", ctx.getString(R.string.app_language_title))
    assertEquals("زبان برنامه", faCtx.getString(R.string.app_language_title))

    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.PERSIAN) {
        AppLanguageSection(selectedLanguage = AppLanguage.PERSIAN, onSelectLanguage = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("زبان برنامه").assertIsDisplayed()
  }
}
