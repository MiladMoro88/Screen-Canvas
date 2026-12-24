package com.sc.ui.theme

import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import com.sc.drawing.AppLanguage
import java.util.Locale

private class LocalizedContextWrapper(
  base: Context,
  private val localizedResources: Resources,
) : ContextWrapper(base) {
  override fun getResources(): Resources = localizedResources

  override fun getAssets(): AssetManager = localizedResources.assets
}

fun buildLocalizedConfiguration(baseConfig: Configuration, language: AppLanguage): Configuration {
  val locale = Locale.forLanguageTag(language.code)
  return Configuration(baseConfig).apply {
    setLocale(locale)
    setLocales(LocaleList(locale))
    setLayoutDirection(locale)
  }
}

/**
 * Wraps [base] so resource lookups use [language] while keeping the underlying Activity/Service
 * context chain intact for lifecycle owners, activity launchers, and window managers.
 */
fun createLocalizedContext(base: Context, language: AppLanguage): Context {
  val localizedConfig = buildLocalizedConfiguration(base.resources.configuration, language)
  val configContext = base.createConfigurationContext(localizedConfig)
  return LocalizedContextWrapper(base = base, localizedResources = configContext.resources)
}

/**
 * Detects whether the device's primary system language is Persian on clean install.
 */
fun detectSystemDefaultLanguage(
  systemLocale: Locale =
    runCatching {
      val locales = Resources.getSystem().configuration.locales
      if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }.getOrDefault(Locale.getDefault())
): AppLanguage {
  val lang = systemLocale.language.lowercase(Locale.ROOT)
  return if (lang == "fa" || lang == "fas" || lang == "per") AppLanguage.PERSIAN
  else AppLanguage.ENGLISH
}

/**
 * Determines layout direction from the first strong directional character in [text].
 * Persian/Arabic letters yield [LayoutDirection.Rtl]; English/Latin letters and non-RTL
 * paths default to [LayoutDirection.Ltr].
 */
fun detectTextLayoutDirection(text: String): LayoutDirection {
  var i = 0
  while (i < text.length) {
    val cp = text.codePointAt(i)
    when (Character.getDirectionality(cp)) {
      Character.DIRECTIONALITY_RIGHT_TO_LEFT,
      Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return LayoutDirection.Rtl
      Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return LayoutDirection.Ltr
    }
    i += Character.charCount(cp)
  }
  return LayoutDirection.Ltr
}

/**
 * Isolates [text] with Unicode bidi isolate marks matching its first strong directional character
 * so paths embedded inside RTL sentences remain readable in their own direction.
 */
fun wrapWithStrongBidiIsolate(text: String): String {
  if (text.isEmpty()) return text
  val isolateStart =
    if (detectTextLayoutDirection(text) == LayoutDirection.Rtl) '\u2067' else '\u2066'
  return "$isolateStart$text\u2069"
}

/**
 * Applies per-app locale on Android 13+ (API 33+) so OS-managed surfaces such as static launcher
 * shortcuts and the Quick Settings tile label also reflect the selected in-app language.
 */
fun applySystemAppLocale(context: Context, language: AppLanguage) {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
  runCatching {
    val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
    val desired = LocaleList.forLanguageTags(language.code)
    if (localeManager.applicationLocales != desired) {
      localeManager.applicationLocales = desired
    }
  }
}
