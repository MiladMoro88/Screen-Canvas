package com.sc.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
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
