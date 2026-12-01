package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Material 3 Expressive "Studio Atelier" Palette
val CoralPrimaryLight = Color(0xFFD83B1E)
val OnCoralLight = Color(0xFFFFFFFF)
val CoralContainerLight = Color(0xFFFFDAD2)
val OnCoralContainerLight = Color(0xFF3E0600)

val MintSecondaryLight = Color(0xFF006B54)
val OnMintLight = Color(0xFFFFFFFF)
val MintContainerLight = Color(0xFF7AF8D4)
val OnMintContainerLight = Color(0xFF002018)

val VioletTertiaryLight = Color(0xFF5D3FD3)
val OnVioletLight = Color(0xFFFFFFFF)
val VioletContainerLight = Color(0xFFE6DEFF)
val OnVioletContainerLight = Color(0xFF1A0063)

val StudioBackgroundLight = Color(0xFFFBF8FF)
val StudioSurfaceLight = Color(0xFFF5F0FA)
val StudioSurfaceContainerLight = Color(0xFFEDE6F6)
val StudioSurfaceContainerHighLight = Color(0xFFE4DCF0)
val StudioOnSurfaceLight = Color(0xFF1C1926)
val StudioOnSurfaceVariantLight = Color(0xFF4B4559)
val StudioOutlineLight = Color(0xFF7C748B)

// Dark Theme Tokens
val CoralPrimaryDark = Color(0xFFFF8A6F)
val OnCoralDark = Color(0xFF5F1504)
val CoralContainerDark = Color(0xFF8C2109)
val OnCoralContainerDark = Color(0xFFFFDAD2)

val MintSecondaryDark = Color(0xFF5CE0BA)
val OnMintDark = Color(0xFF00382B)
val MintContainerDark = Color(0xFF00513F)
val OnMintContainerDark = Color(0xFF7AF8D4)

val VioletTertiaryDark = Color(0xFFC9BAFF)
val OnVioletDark = Color(0xFF2D0A9D)
val VioletContainerDark = Color(0xFF4425B8)
val OnVioletContainerDark = Color(0xFFE6DEFF)

val StudioBackgroundDark = Color(0xFF12101A)
val StudioSurfaceDark = Color(0xFF181523)
val StudioSurfaceContainerDark = Color(0xFF221E30)
val StudioSurfaceContainerHighDark = Color(0xFF2C273D)
val StudioOnSurfaceDark = Color(0xFFECE6F7)
val StudioOnSurfaceVariantDark = Color(0xFFCAC2D9)
val StudioOutlineDark = Color(0xFF948CA4)

val ExpressiveLightColorScheme =
  lightColorScheme(
    primary = CoralPrimaryLight,
    onPrimary = OnCoralLight,
    primaryContainer = CoralContainerLight,
    onPrimaryContainer = OnCoralContainerLight,
    secondary = MintSecondaryLight,
    onSecondary = OnMintLight,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = OnMintContainerLight,
    tertiary = VioletTertiaryLight,
    onTertiary = OnVioletLight,
    tertiaryContainer = VioletContainerLight,
    onTertiaryContainer = OnVioletContainerLight,
    background = StudioBackgroundLight,
    onBackground = StudioOnSurfaceLight,
    surface = StudioSurfaceLight,
    onSurface = StudioOnSurfaceLight,
    surfaceVariant = StudioSurfaceContainerLight,
    onSurfaceVariant = StudioOnSurfaceVariantLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F4FC),
    surfaceContainer = StudioSurfaceContainerLight,
    surfaceContainerHigh = StudioSurfaceContainerHighLight,
    surfaceContainerHighest = Color(0xFFDDD4EC),
    outline = StudioOutlineLight,
  )

val ExpressiveDarkColorScheme =
  darkColorScheme(
    primary = CoralPrimaryDark,
    onPrimary = OnCoralDark,
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = OnCoralContainerDark,
    secondary = MintSecondaryDark,
    onSecondary = OnMintDark,
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = OnMintContainerDark,
    tertiary = VioletTertiaryDark,
    onTertiary = OnVioletDark,
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = OnVioletContainerDark,
    background = StudioBackgroundDark,
    onBackground = StudioOnSurfaceDark,
    surface = StudioSurfaceDark,
    onSurface = StudioOnSurfaceDark,
    surfaceVariant = StudioSurfaceContainerDark,
    onSurfaceVariant = StudioOnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF0D0B14),
    surfaceContainerLow = Color(0xFF1A1726),
    surfaceContainer = StudioSurfaceContainerDark,
    surfaceContainerHigh = StudioSurfaceContainerHighDark,
    surfaceContainerHighest = Color(0xFF36314A),
    outline = StudioOutlineDark,
  )

// Overlay Status Pill Tokens
val OverlayStatusActiveBgLight = Color(0xFFDFF7E6)
val OverlayStatusActiveBorderLight = Color(0xFF86EFAC)
val OverlayStatusActiveDotLight = Color(0xFF16A34A)
val OverlayStatusActiveTextLight = Color(0xFF0E6B32)

val OverlayStatusInactiveBgLight = Color(0xFFFDE2E2)
val OverlayStatusInactiveBorderLight = Color(0xFFFCA5A5)
val OverlayStatusInactiveDotLight = Color(0xFFDC2626)
val OverlayStatusInactiveTextLight = Color(0xFFB42318)

val OverlayStatusActiveBgDark = Color(0xFF0D3B22)
val OverlayStatusActiveBorderDark = Color(0xFF166534)
val OverlayStatusActiveDotDark = Color(0xFF4ADE80)
val OverlayStatusActiveTextDark = Color(0xFF86EFAC)

val OverlayStatusInactiveBgDark = Color(0xFF4C1414)
val OverlayStatusInactiveBorderDark = Color(0xFF991B1B)
val OverlayStatusInactiveDotDark = Color(0xFFF87171)
val OverlayStatusInactiveTextDark = Color(0xFFFCA5A5)
