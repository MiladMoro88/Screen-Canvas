package com.sc

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.AppLanguage
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.ui.AppLanguageSection
import com.sc.ui.components.localizedLabel
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.createLocalizedContext
import com.sc.ui.theme.detectSystemDefaultLanguage
import com.sc.ui.theme.detectTextLayoutDirection
import com.sc.ui.theme.wrapWithStrongBidiIsolate
import java.util.Locale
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
class ReleaseV236RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `AppLanguageSection has no separate title above English and Persian buttons`() {
    var picked: AppLanguage? = null
    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.ENGLISH) {
        AppLanguageSection(
          selectedLanguage = AppLanguage.ENGLISH,
          onSelectLanguage = { picked = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("app_language_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_language_selector").assertIsDisplayed()
    composeTestRule.onNodeWithText("App Settings").assertDoesNotExist()
    composeTestRule.onNodeWithText("App Language").assertIsDisplayed()
    composeTestRule.onNodeWithText("English").assertIsDisplayed()
    composeTestRule.onNodeWithText("فارسی").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_language_persian").performClick()
    assertEquals(AppLanguage.PERSIAN, picked)
  }

  @Test
  fun `Rubik Free Canvas font maps light as normal and regular as bold`() {
    assertEquals(R.font.rubik_light, FreeCanvasFontOption.RUBIK.fontResId)
    assertEquals(R.font.rubik, FreeCanvasFontOption.RUBIK.boldResId)
    assertEquals(R.font.rubik_light_italic, FreeCanvasFontOption.RUBIK.italicResId)
    assertEquals(R.font.rubik_italic, FreeCanvasFontOption.RUBIK.boldItalicResId)
  }

  @Test
  fun `detectTextLayoutDirection determines direction from first strong character`() {
    assertEquals(LayoutDirection.Ltr, detectTextLayoutDirection("Downloads/ScreenCanvas"))
    assertEquals(LayoutDirection.Ltr, detectTextLayoutDirection("/storage/emulated/0/دانلودها"))
    assertEquals(LayoutDirection.Ltr, detectTextLayoutDirection("123/English"))
    assertEquals(LayoutDirection.Rtl, detectTextLayoutDirection("دانلودها/ScreenCanvas"))
    assertEquals(LayoutDirection.Rtl, detectTextLayoutDirection("  بوم آزاد/فایل.dcf"))
    assertTrue(wrapWithStrongBidiIsolate("Downloads/ScreenCanvas").startsWith('\u2066'))
    assertTrue(wrapWithStrongBidiIsolate("دانلودها/فایل").startsWith('\u2067'))
  }

  @Test
  fun `detectSystemDefaultLanguage picks Persian only for Persian system locales`() {
    assertEquals(AppLanguage.PERSIAN, detectSystemDefaultLanguage(Locale.forLanguageTag("fa")))
    assertEquals(AppLanguage.PERSIAN, detectSystemDefaultLanguage(Locale.forLanguageTag("fa-IR")))
    assertEquals(AppLanguage.ENGLISH, detectSystemDefaultLanguage(Locale.forLanguageTag("en-US")))
    assertEquals(AppLanguage.ENGLISH, detectSystemDefaultLanguage(Locale.forLanguageTag("de-DE")))
  }

  @Test
  fun `gesture triggers, finger groups, and actions resolve Persian localized labels`() {
    var observedGroup = ""
    var observedTrigger = ""
    var observedAction = ""

    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.PERSIAN) {
        observedGroup = GestureFingerGroup.THREE_FINGERS.localizedLabel()
        observedTrigger = GestureTrigger.THREE_FINGER_DOUBLE_TAP.localizedLabel()
        observedAction = GestureAction.SELECT_BRUSH.localizedLabel()
      }
    }

    composeTestRule.waitForIdle()
    assertEquals("۳ انگشت", observedGroup)
    assertEquals("دو بار ضربه", observedTrigger)
    assertEquals("انتخاب قلم‌مو", observedAction)
    assertNotEquals(GestureTrigger.THREE_FINGER_DOUBLE_TAP.label, observedTrigger)
    assertNotEquals(GestureAction.SELECT_BRUSH.label, observedAction)
  }

  @Test
  fun `quick settings tile and shortcut strings are localized in Persian`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val faCtx = createLocalizedContext(ctx, AppLanguage.PERSIAN)
    assertNotEquals(ctx.getString(R.string.qs_tile_active), faCtx.getString(R.string.qs_tile_active))
    assertNotEquals(ctx.getString(R.string.qs_tile_inactive), faCtx.getString(R.string.qs_tile_inactive))
    assertNotEquals(ctx.getString(R.string.launch_overlay), faCtx.getString(R.string.launch_overlay))
    assertNotEquals(ctx.getString(R.string.water_canvas_title), faCtx.getString(R.string.water_canvas_title))
  }
}
