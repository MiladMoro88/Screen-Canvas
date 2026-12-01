package com.example.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val ExpressiveShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
  )

object ScreenCanvasThemeCache {
  @Volatile private var cachedUiNightMask: Int = -1
  @Volatile private var cachedLightScheme: ColorScheme? = null
  @Volatile private var cachedDarkScheme: ColorScheme? = null

  fun warmUp(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val appCtx = context.applicationContext ?: context
    val nightMask = appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    val isNight = nightMask == Configuration.UI_MODE_NIGHT_YES
    // Warm the active mode first, then populate the alternate scheme lazily without blocking UI.
    resolveDynamicScheme(appCtx, darkTheme = isNight, nightMask = nightMask)
    resolveDynamicScheme(appCtx, darkTheme = !isNight, nightMask = nightMask)
  }

  internal fun resolveDynamicScheme(
    context: Context,
    darkTheme: Boolean,
    nightMask: Int,
  ): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      return if (darkTheme) ExpressiveDarkColorScheme else ExpressiveLightColorScheme
    }
    if (cachedUiNightMask != nightMask) {
      synchronized(this) {
        if (cachedUiNightMask != nightMask) {
          cachedLightScheme = null
          cachedDarkScheme = null
          cachedUiNightMask = nightMask
        }
      }
    }
    val existing = if (darkTheme) cachedDarkScheme else cachedLightScheme
    if (existing != null) return existing
    // Compute outside any monitor lock so the main thread never stalls on background warmup.
    val built =
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    synchronized(this) {
      if (cachedUiNightMask == nightMask) {
        val raced = if (darkTheme) cachedDarkScheme else cachedLightScheme
        if (raced != null) return raced
        if (darkTheme) cachedDarkScheme = built else cachedLightScheme = built
      }
    }
    return built
  }
}

@Composable
fun ScreenCanvasTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val configuration = LocalConfiguration.current
  val nightMask = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
  val colorScheme =
    remember(darkTheme, dynamicColor, nightMask) {
      when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
          ScreenCanvasThemeCache.resolveDynamicScheme(
            context = context.applicationContext ?: context,
            darkTheme = darkTheme,
            nightMask = nightMask,
          )
        darkTheme -> ExpressiveDarkColorScheme
        else -> ExpressiveLightColorScheme
      }
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = ExpressiveTypography,
    shapes = ExpressiveShapes,
    content = content,
  )
}
