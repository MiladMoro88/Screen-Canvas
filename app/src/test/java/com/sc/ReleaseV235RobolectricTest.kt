package com.sc

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.AppLanguage
import com.sc.drawing.DrawingRepository
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.AppLanguageSection
import com.sc.ui.buildSettingsExportXml
import com.sc.ui.parseAndValidateSettingsXml
import com.sc.ui.theme.ExpressiveTypography
import com.sc.ui.theme.PersianRubikTypography
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.createLocalizedContext
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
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
class ReleaseV235RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `appLanguage defaults to ENGLISH, updates via repository, and round-trips through XML`() {
    val repo = DrawingRepository.createForTesting()
    assertEquals(AppLanguage.ENGLISH, repo.state.value.appLanguage)
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
    assertEquals(AppLanguage.PERSIAN, AppLanguage.fromCode("fa"))
    assertEquals(AppLanguage.PERSIAN, AppLanguage.fromCode("persian"))

    repo.setAppLanguage(AppLanguage.PERSIAN)
    assertEquals(AppLanguage.PERSIAN, repo.state.value.appLanguage)

    val xml = buildSettingsExportXml(repo.state.value, FreeCanvasUiState())
    assertTrue(xml.contains("<setting key=\"appLanguage\" value=\"fa\" />"))

    val parsed = parseAndValidateSettingsXml(xml)
    assertEquals(AppLanguage.PERSIAN, parsed.patch.appLanguage)
    assertTrue(parsed.errors.isEmpty())

    val invalidXml = xml.replace("value=\"fa\"", "value=\"xx\"")
    val parsedInvalid = parseAndValidateSettingsXml(invalidXml)
    assertTrue(parsedInvalid.errors.any { it.key.endsWith("appLanguage") })
  }

  @Test
  fun `Rubik is bundled as a Free Canvas built-in font option`() {
    val rubik = FreeCanvasFontOption.fromId("rubik")
    assertEquals(FreeCanvasFontOption.RUBIK, rubik)
    assertTrue(rubik.fontResId != 0)
    assertTrue(rubik.boldResId != 0)
    assertTrue(rubik.italicResId != 0)
    assertTrue(rubik.boldItalicResId != 0)

    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Rubik", context.getString(R.string.font_rubik))

    val faContext = createLocalizedContext(context, AppLanguage.PERSIAN)
    assertEquals("روبیک", faContext.getString(R.string.font_rubik))
  }

  @Test
  fun `ScreenCanvasTheme switches layout direction, locale, and Rubik typography for Persian`() {
    var observedDirection: LayoutDirection? = null
    var observedTypography = ExpressiveTypography
    var observedConfigDirection = -1

    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.PERSIAN) {
        observedDirection = LocalLayoutDirection.current
        observedTypography = MaterialTheme.typography
        observedConfigDirection = LocalConfiguration.current.layoutDirection
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(LayoutDirection.Rtl, observedDirection)
    assertEquals(PersianRubikTypography.bodyMedium.fontFamily, observedTypography.bodyMedium.fontFamily)
    assertEquals(android.view.View.LAYOUT_DIRECTION_RTL, observedConfigDirection)
  }

  @Test
  fun `ScreenCanvasTheme keeps LTR and ExpressiveTypography for English`() {
    var observedDirection: LayoutDirection? = null
    var observedTypography = PersianRubikTypography

    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.ENGLISH) {
        observedDirection = LocalLayoutDirection.current
        observedTypography = MaterialTheme.typography
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(LayoutDirection.Ltr, observedDirection)
    assertEquals(ExpressiveTypography.bodyMedium.fontFamily, observedTypography.bodyMedium.fontFamily)
  }

  @Test
  fun `AppLanguageSection displays English and Persian buttons and invokes callback`() {
    var selected: AppLanguage? = null
    composeTestRule.setContent {
      ScreenCanvasTheme(appLanguage = AppLanguage.ENGLISH) {
        AppLanguageSection(
          selectedLanguage = AppLanguage.ENGLISH,
          onSelectLanguage = { selected = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("app_language_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_language_selector").assertIsDisplayed()
    composeTestRule.onNodeWithText("English").assertIsDisplayed()
    composeTestRule.onNodeWithText("فارسی").assertIsDisplayed()

    composeTestRule.onNodeWithTag("app_language_persian").performClick()
    assertEquals(AppLanguage.PERSIAN, selected)
  }

  @Test
  fun `values-fa strings match all keys and format placeholders of default strings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val faContext = createLocalizedContext(context, AppLanguage.PERSIAN)
    assertNotEquals(
      context.getString(R.string.settings_title),
      faContext.getString(R.string.settings_title),
    )

    val enFile = File("src/main/res/values/strings.xml")
    val faFile = File("src/main/res/values-fa/strings.xml")
    if (enFile.exists() && faFile.exists()) {
      fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
          val el = nodes.item(i)
          val name = el.attributes.getNamedItem("name").nodeValue
          map[name] = el.textContent ?: ""
        }
        return map
      }
      val enStrings = parseStrings(enFile)
      val faStrings = parseStrings(faFile)
      val missing = enStrings.keys - faStrings.keys
      assertTrue("Missing Persian keys: $missing", missing.isEmpty())

      val placeholderRegex = Regex("%\\d+\\$[sd]|%%")
      val mismatches = mutableListOf<String>()
      enStrings.forEach { (key, enVal) ->
        val faVal = faStrings[key] ?: return@forEach
        val enTokens = placeholderRegex.findAll(enVal).map { it.value }.sorted().toList()
        val faTokens = placeholderRegex.findAll(faVal).map { it.value }.sorted().toList()
        if (enTokens != faTokens) {
          mismatches.add("$key: en=$enTokens fa=$faTokens")
        }
      }
      assertTrue("Format placeholder mismatches: $mismatches", mismatches.isEmpty())
    }
  }
}
