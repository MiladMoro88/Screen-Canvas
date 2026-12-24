package com.sc

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.AppLanguage
import com.sc.ui.components.GesturesSection
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.createLocalizedContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV237RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `GesturesSection active count pill translates into Persian`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val faCtx = createLocalizedContext(ctx, AppLanguage.PERSIAN)
    val expectedEn = ctx.getString(R.string.gestures_active_count, 3)
    val expectedFa = faCtx.getString(R.string.gestures_active_count, 3)

    assertEquals("3 active", expectedEn)
    assertTrue(expectedFa.contains("فعال"))
    assertNotEquals(expectedEn, expectedFa)

    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.PERSIAN) {
        GesturesSection(activeGestureCount = 3, onOpenConfigurator = {})
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(expectedFa).assertIsDisplayed()
    composeTestRule.onNodeWithText(expectedEn).assertDoesNotExist()
  }

  @Test
  fun `MainActivity handles locale and layoutDirection changes without recreation`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val info =
      ctx.packageManager.getActivityInfo(ComponentName(ctx, MainActivity::class.java), 0)
    assertTrue(
      "MainActivity must handle CONFIG_LOCALE to prevent language-switch flash",
      (info.configChanges and ActivityInfo.CONFIG_LOCALE) != 0,
    )
    assertTrue(
      "MainActivity must handle CONFIG_LAYOUT_DIRECTION to prevent language-switch flash",
      (info.configChanges and ActivityInfo.CONFIG_LAYOUT_DIRECTION) != 0,
    )
  }
}
