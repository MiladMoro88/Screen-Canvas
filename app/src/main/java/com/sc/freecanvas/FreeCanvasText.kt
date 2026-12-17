package com.sc.freecanvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.FontRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.sc.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FreeCanvasFontOption(
  val id: String,
  val displayName: String,
  @FontRes val fontResId: Int,
  @FontRes val boldResId: Int,
  @FontRes val italicResId: Int,
  @FontRes val boldItalicResId: Int,
) {
  SYSTEM_FONT("system_font", "System Font", 0, 0, 0, 0),
  COMIC_SANS(
    "comic_sans",
    "Comic Sans",
    R.font.comic_neue,
    R.font.comic_neue_bold,
    R.font.comic_neue_italic,
    R.font.comic_neue_bold_italic,
  ),
  VERDANA(
    "verdana",
    "Verdana",
    R.font.pt_sans,
    R.font.pt_sans_bold,
    R.font.pt_sans_italic,
    R.font.pt_sans_bold_italic,
  ),
  MONTSERRAT(
    "montserrat",
    "Montserrat",
    R.font.montserrat,
    R.font.montserrat_bold,
    R.font.montserrat_italic,
    R.font.montserrat_bold_italic,
  ),
  PLAYFAIR_DISPLAY(
    "playfair_display",
    "Playfair Display",
    R.font.playfair_display,
    R.font.playfair_display_bold,
    R.font.playfair_display_italic,
    R.font.playfair_display_bold_italic,
  ),
  ROBOTO_MONO(
    "roboto_mono",
    "Roboto Mono",
    R.font.roboto_mono,
    R.font.roboto_mono_bold,
    R.font.roboto_mono_italic,
    R.font.roboto_mono_bold_italic,
  ),
  LOBSTER_TWO(
    "lobster_two",
    "Lobster Two",
    R.font.lobster_two,
    R.font.lobster_two_bold,
    R.font.lobster_two_italic,
    R.font.lobster_two_bold_italic,
  );

  fun composeFontFamily(): FontFamily {
    if (fontResId == 0) {
      return FontFamily.Default
    }
    return FontFamily(
      Font(resId = fontResId, weight = FontWeight.Normal, style = FontStyle.Normal),
      Font(resId = boldResId, weight = FontWeight.Bold, style = FontStyle.Normal),
      Font(resId = italicResId, weight = FontWeight.Normal, style = FontStyle.Italic),
      Font(resId = boldItalicResId, weight = FontWeight.Bold, style = FontStyle.Italic),
    )
  }

  fun loadAndroidTypeface(
    context: Context?,
    isBold: Boolean = false,
    isItalic: Boolean = false,
  ): Typeface {
    val styleMask = (if (isBold) Typeface.BOLD else 0) or (if (isItalic) Typeface.ITALIC else 0)
    if (fontResId == 0 || context == null) return Typeface.defaultFromStyle(styleMask)
    val targetResId =
      when {
        isBold && isItalic -> boldItalicResId
        isBold -> boldResId
        isItalic -> italicResId
        else -> fontResId
      }
    val loaded = runCatching { ResourcesCompat.getFont(context, targetResId) }.getOrNull()
    if (loaded != null) return loaded
    val base = runCatching { ResourcesCompat.getFont(context, fontResId) }.getOrNull() ?: Typeface.DEFAULT
    return Typeface.create(base, styleMask)
  }

  companion object {
    fun fromId(raw: String?): FreeCanvasFontOption {
      if (raw.isNullOrBlank()) return SYSTEM_FONT
      if (raw.equals("pacifico", ignoreCase = true)) return LOBSTER_TWO
      return entries.firstOrNull {
        it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
      } ?: SYSTEM_FONT
    }
  }
}

object FreeCanvasTextPalette {
  const val MIN_FONT_SIZE_WORLD = 16f
  const val MAX_FONT_SIZE_WORLD = 120f
  const val MAX_PLACED_TEXT_SLIDER_FONT_SIZE_WORLD = 250f
  const val DEFAULT_FONT_SIZE_WORLD = 44f
  const val MIN_PINCH_FONT_SIZE_WORLD = 10f
  const val MAX_PINCH_FONT_SIZE_WORLD = 4000f
  const val DEFAULT_TEXT_PLACEHOLDER = "Type Anything"

  val LIGHT_BG_AUTO_TEXT_COLOR = Color(0xFF14111D)
  val DARK_BG_AUTO_TEXT_COLOR = Color(0xFFFFFFFF)

  val defaultPaletteColors: List<Color?> =
    listOf(
      null,
      Color(0xFFE53935),
      Color(0xFF1E88E5),
      Color(0xFF2E7D32),
      Color(0xFF8E24AA),
    )

  val paletteColors: List<Color?>
    get() = defaultPaletteColors

  fun resolveContrastAutoColor(canvasBackgroundColor: Color): Color {
    return if (FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)) {
      LIGHT_BG_AUTO_TEXT_COLOR
    } else {
      DARK_BG_AUTO_TEXT_COLOR
    }
  }

  fun resolvePdfAwareAutoColor(
    worldX: Float,
    worldY: Float,
    canvasBackgroundColor: Color,
    pdfDocument: FreeCanvasPdfDocument?,
    pdfPageBitmapProvider: ((Int) -> Bitmap?)?,
  ): Color {
    if (pdfDocument == null) {
      return resolveContrastAutoColor(canvasBackgroundColor)
    }
    val page =
      pdfDocument.pages.firstOrNull {
        worldX >= it.left && worldX <= it.right && worldY >= it.top && worldY <= it.bottom
      } ?: return resolveContrastAutoColor(canvasBackgroundColor)

    val bitmap = pdfPageBitmapProvider?.invoke(page.pageIndex)
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
      // Unloaded PDF pages render with a light paper sheet background
      return LIGHT_BG_AUTO_TEXT_COLOR
    }

    val nx = ((worldX - page.left) / page.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val ny = ((worldY - page.top) / page.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val cx = (nx * (bitmap.width - 1)).roundToInt().coerceIn(0, bitmap.width - 1)
    val cy = (ny * (bitmap.height - 1)).roundToInt().coerceIn(0, bitmap.height - 1)
    val step = max(2, minOf(bitmap.width, bitmap.height) / 48)
    var lumSum = 0f
    var sampleCount = 0
    for (dy in -1..1) {
      for (dx in -1..1) {
        val sx = (cx + dx * step).coerceIn(0, bitmap.width - 1)
        val sy = (cy + dy * step).coerceIn(0, bitmap.height - 1)
        val pixel = bitmap.getPixel(sx, sy)
        val a = android.graphics.Color.alpha(pixel) / 255f
        val r = (android.graphics.Color.red(pixel) / 255f) * a + (1f - a)
        val g = (android.graphics.Color.green(pixel) / 255f) * a + (1f - a)
        val b = (android.graphics.Color.blue(pixel) / 255f) * a + (1f - a)
        lumSum += Color(r, g, b, 1f).luminance()
        sampleCount++
      }
    }
    val avgLum = if (sampleCount > 0) lumSum / sampleCount else 1f
    return if (avgLum >= 0.45f) LIGHT_BG_AUTO_TEXT_COLOR else DARK_BG_AUTO_TEXT_COLOR
  }

  fun resolveColor(
    colorIndex: Int,
    customColorArgb: Int? = null,
    canvasBackgroundColor: Color,
    palette: List<Color?> = defaultPaletteColors,
  ): Color {
    if (customColorArgb != null) return Color(customColorArgb)
    val preset = palette.getOrNull(colorIndex)
    return preset ?: resolveContrastAutoColor(canvasBackgroundColor)
  }
}

data class FreeCanvasTextItem(
  val id: Long,
  val text: String,
  val centerX: Float,
  val centerY: Float,
  val fontSizeWorld: Float = FreeCanvasTextPalette.DEFAULT_FONT_SIZE_WORLD,
  val colorIndex: Int = 0,
  val customColorArgb: Int? = null,
  val rotationDegrees: Float = 0f,
  val fontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  val customFontId: String? = null,
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val isUnderline: Boolean = false,
  val isStrikethrough: Boolean = false,
  val zOrder: Long = 0L,
) {
  val center: Offset
    get() = Offset(centerX, centerY)

  val effectiveFontId: String
    get() = customFontId?.takeIf { it.isNotBlank() } ?: fontOption.id

  private fun isImportedFamilyRetrievable(
    context: Context?,
    family: ImportedFontFamily,
  ): Boolean {
    if (!family.hasNormal) return false
    if (context == null) return true
    val fileName = family.normalFileName ?: return false
    val f = FreeCanvasFontStorage.variantFile(context.filesDir, family.id, fileName)
    return f.isFile && f.length() > 0L
  }

  fun findImportedFamily(
    importedFonts: List<ImportedFontFamily>,
    context: Context? = null,
  ): ImportedFontFamily? =
    customFontId?.let { id ->
      importedFonts.firstOrNull { it.id == id }?.takeIf { isImportedFamilyRetrievable(context, it) }
    }

  private fun resolveFallbackFamilyOrOption(
    importedFonts: List<ImportedFontFamily>,
    fallbackFontOption: FreeCanvasFontOption,
    fallbackCustomFontId: String?,
    context: Context? = null,
  ): Pair<ImportedFontFamily?, FreeCanvasFontOption> {
    val fbCustom =
      fallbackCustomFontId
        ?.takeIf { it.isNotBlank() && it != customFontId }
        ?.let { fbId ->
          importedFonts
            .firstOrNull { it.id == fbId }
            ?.takeIf { isImportedFamilyRetrievable(context, it) }
        }
    return fbCustom to fallbackFontOption
  }

  fun resolveEffectiveDisplayName(
    importedFonts: List<ImportedFontFamily>,
    fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
    fallbackCustomFontId: String? = null,
    context: Context? = null,
    optionLabel: (FreeCanvasFontOption) -> String,
  ): String {
    if (!customFontId.isNullOrBlank()) {
      val direct = findImportedFamily(importedFonts, context)
      if (direct != null) return direct.displayName
      val (fbCustom, fbOption) =
        resolveFallbackFamilyOrOption(
          importedFonts = importedFonts,
          fallbackFontOption = fallbackFontOption,
          fallbackCustomFontId = fallbackCustomFontId,
          context = context,
        )
      return fbCustom?.displayName ?: optionLabel(fbOption)
    }
    return optionLabel(fontOption)
  }

  fun supportsBoldStyle(
    importedFonts: List<ImportedFontFamily>,
    fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
    fallbackCustomFontId: String? = null,
    context: Context? = null,
  ): Boolean {
    if (customFontId.isNullOrBlank()) return true
    val direct = findImportedFamily(importedFonts, context)
    if (direct != null) return direct.supportsBold
    val (fbCustom, _) =
      resolveFallbackFamilyOrOption(
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
        context = context,
      )
    return fbCustom?.supportsBold ?: true
  }

  fun supportsItalicStyle(
    importedFonts: List<ImportedFontFamily>,
    fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
    fallbackCustomFontId: String? = null,
    context: Context? = null,
  ): Boolean {
    if (customFontId.isNullOrBlank()) return true
    val direct = findImportedFamily(importedFonts, context)
    if (direct != null) return direct.supportsItalic
    val (fbCustom, _) =
      resolveFallbackFamilyOrOption(
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
        context = context,
      )
    return fbCustom?.supportsItalic ?: true
  }

  fun resolveComposeFontFamily(
    context: Context?,
    importedFonts: List<ImportedFontFamily> = emptyList(),
    fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
    fallbackCustomFontId: String? = null,
  ): FontFamily {
    if (!customFontId.isNullOrBlank()) {
      val direct = findImportedFamily(importedFonts, context)
      if (direct != null) {
        val loaded = FreeCanvasFontStorage.tryComposeFontFamily(context, direct)
        if (loaded != null) return loaded
      }
      val (fbCustom, fbOption) =
        resolveFallbackFamilyOrOption(
          importedFonts = importedFonts,
          fallbackFontOption = fallbackFontOption,
          fallbackCustomFontId = fallbackCustomFontId,
          context = context,
        )
      if (fbCustom != null) {
        val fbLoaded = FreeCanvasFontStorage.tryComposeFontFamily(context, fbCustom)
        if (fbLoaded != null) return fbLoaded
      }
      return fbOption.composeFontFamily()
    }
    return fontOption.composeFontFamily()
  }

  fun resolveAndroidTypeface(
    context: Context?,
    importedFonts: List<ImportedFontFamily> = emptyList(),
    fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
    fallbackCustomFontId: String? = null,
  ): Typeface {
    if (!customFontId.isNullOrBlank()) {
      val direct = findImportedFamily(importedFonts, context)
      if (direct != null) {
        val loaded =
          FreeCanvasFontStorage.tryLoadAndroidTypeface(
            context = context,
            family = direct,
            isBold = isBold,
            isItalic = isItalic,
          )
        if (loaded != null) return loaded
      }
      val (fbCustom, fbOption) =
        resolveFallbackFamilyOrOption(
          importedFonts = importedFonts,
          fallbackFontOption = fallbackFontOption,
          fallbackCustomFontId = fallbackCustomFontId,
          context = context,
        )
      if (fbCustom != null) {
        val fbLoaded =
          FreeCanvasFontStorage.tryLoadAndroidTypeface(
            context = context,
            family = fbCustom,
            isBold = isBold,
            isItalic = isItalic,
          )
        if (fbLoaded != null) return fbLoaded
      }
      return fbOption.loadAndroidTypeface(
        context = context,
        isBold = isBold,
        isItalic = isItalic,
      )
    }
    return fontOption.loadAndroidTypeface(
      context = context,
      isBold = isBold,
      isItalic = isItalic,
    )
  }

  fun resolvedColor(
    canvasBackgroundColor: Color,
    palette: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
    pdfDocument: FreeCanvasPdfDocument? = null,
    pdfPageBitmapProvider: ((Int) -> Bitmap?)? = null,
  ): Color {
    if (customColorArgb != null) return Color(customColorArgb)
    val preset = palette.getOrNull(colorIndex)
    if (preset != null) return preset
    return if (pdfDocument != null) {
      FreeCanvasTextPalette.resolvePdfAwareAutoColor(
        worldX = centerX,
        worldY = centerY,
        canvasBackgroundColor = canvasBackgroundColor,
        pdfDocument = pdfDocument,
        pdfPageBitmapProvider = pdfPageBitmapProvider,
      )
    } else {
      FreeCanvasTextPalette.resolveContrastAutoColor(canvasBackgroundColor)
    }
  }
}

data class MeasuredTextWorldBox(
  val widthWorld: Float,
  val heightWorld: Float,
  val padXWorld: Float,
  val padYWorld: Float,
) {
  val totalWidthWorld: Float
    get() = widthWorld + padXWorld * 2f

  val totalHeightWorld: Float
    get() = heightWorld + padYWorld * 2f
}

internal fun snapTextRotationFourAxes(rawDegrees: Float, thresholdDeg: Float = 8f): Float {
  var normalized = rawDegrees % 360f
  if (normalized < 0f) normalized += 360f
  val nearestAxis = round(normalized / 90f) * 90f
  val snapped =
    if (abs(normalized - nearestAxis) <= thresholdDeg) {
      nearestAxis
    } else {
      normalized
    }
  var finalDeg = snapped % 360f
  if (finalDeg < 0f) finalDeg += 360f
  if (abs(finalDeg - 360f) < 1e-3f) finalDeg = 0f
  return finalDeg
}

private fun createTextPaintForWorld(
  item: FreeCanvasTextItem,
  colorArgb: Int,
  context: Context?,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): TextPaint {
  return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorArgb
    textSize = item.fontSizeWorld.coerceAtLeast(6f)
    typeface =
      item.resolveAndroidTypeface(
        context = context,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    isUnderlineText = item.isUnderline
    isStrikeThruText = item.isStrikethrough
  }
}

private fun buildWorldStaticLayout(
  displayText: String,
  paint: TextPaint,
  maxLineWidthWorld: Int,
): StaticLayout {
  val lines = displayText.split('\n')
  var longestLinePx = 0f
  for (line in lines) {
    val w = paint.measureText(line)
    if (w > longestLinePx) longestLinePx = w
  }
  val widthPx = maxOf(1, kotlin.math.ceil(longestLinePx).toInt().coerceAtMost(maxLineWidthWorld))
  return StaticLayout.Builder.obtain(displayText, 0, displayText.length, paint, widthPx)
    .setAlignment(Layout.Alignment.ALIGN_CENTER)
    .setIncludePad(false)
    .build()
}

internal fun measureTextItemWorldBox(
  item: FreeCanvasTextItem,
  context: Context?,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): MeasuredTextWorldBox {
  val displayText =
    if (item.text.isEmpty()) FreeCanvasTextPalette.DEFAULT_TEXT_PLACEHOLDER else item.text
  val paint =
    createTextPaintForWorld(
      item = item,
      colorArgb = android.graphics.Color.BLACK,
      context = context,
      importedFonts = importedFonts,
      fallbackFontOption = fallbackFontOption,
      fallbackCustomFontId = fallbackCustomFontId,
    )
  val maxWidth = max(600, (item.fontSizeWorld * 14f).roundToInt())
  val layout = buildWorldStaticLayout(displayText, paint, maxWidth)
  var widest = 0f
  for (i in 0 until layout.lineCount) {
    widest = max(widest, layout.getLineWidth(i))
  }
  val wWorld = max(widest, item.fontSizeWorld * 1.4f)
  val hWorld = max(layout.height.toFloat(), item.fontSizeWorld * 1.15f)
  val padX = max(16f, item.fontSizeWorld * 0.40f)
  val padY = max(12f, item.fontSizeWorld * 0.28f)
  return MeasuredTextWorldBox(
    widthWorld = wWorld,
    heightWorld = hWorld,
    padXWorld = padX,
    padYWorld = padY,
  )
}

internal fun computeTextItemsWorldBounds(
  items: List<FreeCanvasTextItem>,
  context: Context?,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): RectF? {
  if (items.isEmpty()) return null
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  for (item in items) {
    val box =
      measureTextItemWorldBox(
        item = item,
        context = context,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    val hw = box.totalWidthWorld * 0.5f
    val hh = box.totalHeightWorld * 0.5f
    val rad = item.rotationDegrees * (PI.toFloat() / 180f)
    val absC = abs(cos(rad))
    val absS = abs(sin(rad))
    val boundHalfW = hw * absC + hh * absS
    val boundHalfH = hw * absS + hh * absC
    minX = minOf(minX, item.centerX - boundHalfW)
    maxX = maxOf(maxX, item.centerX + boundHalfW)
    minY = minOf(minY, item.centerY - boundHalfH)
    maxY = maxOf(maxY, item.centerY + boundHalfH)
  }
  if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) return null
  return RectF(minX, minY, maxX, maxY)
}

private fun worldPointToLocalTextSpace(item: FreeCanvasTextItem, worldPt: Offset): Offset {
  val dx = worldPt.x - item.centerX
  val dy = worldPt.y - item.centerY
  val rad = -item.rotationDegrees * (PI.toFloat() / 180f)
  val c = cos(rad)
  val s = sin(rad)
  return Offset(dx * c - dy * s, dx * s + dy * c)
}

internal fun hitTestTextItemsWorld(
  items: List<FreeCanvasTextItem>,
  worldPt: Offset,
  context: Context,
  zoom: Float,
  extraScreenPaddingPx: Float = 22f,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): FreeCanvasTextItem? {
  if (items.isEmpty()) return null
  val safeZoom = zoom.coerceAtLeast(0.05f)
  val extraWorld = extraScreenPaddingPx / safeZoom
  for (item in items.sortedByDescending { it.zOrder }) {
    val box =
      measureTextItemWorldBox(
        item = item,
        context = context,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    val local = worldPointToLocalTextSpace(item, worldPt)
    if (
      abs(local.x) <= box.totalWidthWorld * 0.5f + extraWorld &&
        abs(local.y) <= box.totalHeightWorld * 0.5f + extraWorld
    ) {
      return item
    }
  }
  return null
}

internal fun isPointNearSelectedTextWorld(
  item: FreeCanvasTextItem,
  worldPt: Offset,
  context: Context,
  zoom: Float,
  extraMarginScreenPx: Float = 72f,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
): Boolean {
  val safeZoom = zoom.coerceAtLeast(0.05f)
  val extraWorld = extraMarginScreenPx / safeZoom
  val box =
    measureTextItemWorldBox(
      item = item,
      context = context,
      importedFonts = importedFonts,
      fallbackFontOption = fallbackFontOption,
      fallbackCustomFontId = fallbackCustomFontId,
    )
  val local = worldPointToLocalTextSpace(item, worldPt)
  return abs(local.x) <= box.totalWidthWorld * 0.5f + extraWorld &&
    abs(local.y) <= box.totalHeightWorld * 0.5f + extraWorld
}

internal fun drawSingleFreeCanvasTextItemOnAndroidCanvas(
  canvas: AndroidCanvas,
  item: FreeCanvasTextItem,
  canvasBackgroundColor: Color,
  context: Context?,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  pdfDocument: FreeCanvasPdfDocument? = null,
  pdfPageBitmapProvider: ((Int) -> Bitmap?)? = null,
) {
  if (item.text.isEmpty()) return
  val textColor =
    item.resolvedColor(
      canvasBackgroundColor = canvasBackgroundColor,
      palette = textPaletteColors,
      pdfDocument = pdfDocument,
      pdfPageBitmapProvider = pdfPageBitmapProvider,
    ).toArgb()
  val paint =
    createTextPaintForWorld(
      item = item,
      colorArgb = textColor,
      context = context,
      importedFonts = importedFonts,
      fallbackFontOption = fallbackFontOption,
      fallbackCustomFontId = fallbackCustomFontId,
    )
  val maxWidth = max(600, (item.fontSizeWorld * 14f).roundToInt())
  val layout = buildWorldStaticLayout(item.text, paint, maxWidth)
  canvas.save()
  canvas.translate(item.centerX, item.centerY)
  if (abs(item.rotationDegrees) > 0.01f) {
    canvas.rotate(item.rotationDegrees)
  }
  canvas.translate(-layout.width * 0.5f, -layout.height * 0.5f)
  layout.draw(canvas)
  canvas.restore()
}

internal fun drawFreeCanvasTextItemsOnAndroidCanvas(
  canvas: AndroidCanvas,
  items: List<FreeCanvasTextItem>,
  canvasBackgroundColor: Color,
  context: Context?,
  skipEditingId: Long? = null,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  pdfDocument: FreeCanvasPdfDocument? = null,
  pdfPageBitmapProvider: ((Int) -> Bitmap?)? = null,
) {
  for (item in items) {
    if (skipEditingId != null && item.id == skipEditingId) continue
    drawSingleFreeCanvasTextItemOnAndroidCanvas(
      canvas = canvas,
      item = item,
      canvasBackgroundColor = canvasBackgroundColor,
      context = context,
      textPaletteColors = textPaletteColors,
      importedFonts = importedFonts,
      fallbackFontOption = fallbackFontOption,
      fallbackCustomFontId = fallbackCustomFontId,
      pdfDocument = pdfDocument,
      pdfPageBitmapProvider = pdfPageBitmapProvider,
    )
  }
}

@Composable
internal fun FreeCanvasTextLayer(
  textItems: List<FreeCanvasTextItem>,
  selectedTextId: Long?,
  editingTextId: Long?,
  focusRequestToken: Long = 0L,
  deletingText: FreeCanvasDeletingText? = null,
  canvasBackgroundColor: Color,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  activePdfDocument: FreeCanvasPdfDocument? = null,
  pdfPageBitmapProvider: ((Int) -> Bitmap?)? = null,
  renderCommittedText: Boolean = true,
  panOffset: Offset,
  zoom: Float,
  onUpdateEditingText: (Long, String) -> Unit,
  onCommitEditingText: () -> Unit,
  onDeletingTextFinished: (Long) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val isLightPaper = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  val borderColor =
    if (isLightPaper) Color(0xFF2563EB).copy(alpha = 0.88f)
    else Color(0xFF93C5FD).copy(alpha = 0.92f)
  val placeholderColor =
    if (isLightPaper) Color(0xFF6B7280).copy(alpha = 0.78f)
    else Color(0xFFD1D5DB).copy(alpha = 0.72f)

  val deleteAnim = remember { Animatable(0f) }
  LaunchedEffect(deletingText?.animId) {
    val activeDelete = deletingText
    if (activeDelete != null) {
      deleteAnim.snapTo(0f)
      deleteAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      )
      onDeletingTextFinished(activeDelete.animId)
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val visibleItems = remember(textItems) { textItems }

    Canvas(modifier = Modifier.fillMaxSize().testTag("free_canvas_text_layer")) {
      withTransform({
        translate(left = panOffset.x, top = panOffset.y)
        scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
      }) {
        if (renderCommittedText) {
          drawFreeCanvasTextItemsOnAndroidCanvas(
            canvas = drawContext.canvas.nativeCanvas,
            items = visibleItems,
            canvasBackgroundColor = canvasBackgroundColor,
            context = context,
            skipEditingId = editingTextId,
            textPaletteColors = textPaletteColors,
            importedFonts = importedFonts,
            fallbackFontOption = fallbackFontOption,
            fallbackCustomFontId = fallbackCustomFontId,
            pdfDocument = activePdfDocument,
            pdfPageBitmapProvider = pdfPageBitmapProvider,
          )
        }

        val selectedItem =
          if (selectedTextId != null && selectedTextId != editingTextId) {
            visibleItems.firstOrNull { it.id == selectedTextId }
          } else {
            null
          }
        if (selectedItem != null) {
          val box =
            measureTextItemWorldBox(
              item = selectedItem,
              context = context,
              importedFonts = importedFonts,
              fallbackFontOption = fallbackFontOption,
              fallbackCustomFontId = fallbackCustomFontId,
            )
          val invZoom = 1f / zoom.coerceAtLeast(0.05f)
          val strokeW = (2.dp.toPx() * invZoom)
          val dashOn = (6.dp.toPx() * invZoom)
          val dashOff = (4.5.dp.toPx() * invZoom)
          val cornerR = (12.dp.toPx() * invZoom)
          withTransform({
            translate(left = selectedItem.centerX, top = selectedItem.centerY)
            rotate(degrees = selectedItem.rotationDegrees, pivot = Offset.Zero)
          }) {
            drawRoundRect(
              color = borderColor,
              topLeft = Offset(-box.totalWidthWorld * 0.5f, -box.totalHeightWorld * 0.5f),
              size = Size(box.totalWidthWorld, box.totalHeightWorld),
              cornerRadius = CornerRadius(cornerR, cornerR),
              style =
                Stroke(
                  width = strokeW,
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                ),
            )
          }
        }

        val activeDelete = deletingText
        if (activeDelete != null) {
          val t = deleteAnim.value.coerceIn(0f, 1f)
          val scale = (1f - t).coerceIn(0f, 1f)
          val alpha = (1f - t * t).coerceIn(0f, 1f)
          if (scale > 0.01f && alpha > 0.01f) {
            val item = activeDelete.item
            val targetWorld = activeDelete.targetWorldPos
            val cx =
              if (targetWorld != null) item.centerX + (targetWorld.x - item.centerX) * (0.35f * t)
              else item.centerX
            val cy =
              if (targetWorld != null) item.centerY + (targetWorld.y - item.centerY) * (0.35f * t)
              else item.centerY
            val displayString =
              if (item.text.isEmpty()) FreeCanvasTextPalette.DEFAULT_TEXT_PLACEHOLDER else item.text
            val baseColor =
              if (item.text.isEmpty()) placeholderColor
              else item.resolvedColor(
                canvasBackgroundColor = canvasBackgroundColor,
                palette = textPaletteColors,
                pdfDocument = activePdfDocument,
                pdfPageBitmapProvider = pdfPageBitmapProvider,
              )
            val fadedColor = baseColor.copy(alpha = baseColor.alpha * alpha)
            val paint =
              createTextPaintForWorld(
                item = item,
                colorArgb = fadedColor.toArgb(),
                context = context,
                importedFonts = importedFonts,
                fallbackFontOption = fallbackFontOption,
                fallbackCustomFontId = fallbackCustomFontId,
              )
            val maxWidth = max(600, (item.fontSizeWorld * 14f).roundToInt())
            val layout = buildWorldStaticLayout(displayString, paint, maxWidth)
            val box =
              measureTextItemWorldBox(
                item = item,
                context = context,
                importedFonts = importedFonts,
                fallbackFontOption = fallbackFontOption,
                fallbackCustomFontId = fallbackCustomFontId,
              )
            val invZoom = 1f / zoom.coerceAtLeast(0.05f)
            val strokeW = (2.dp.toPx() * invZoom)
            val dashOn = (6.dp.toPx() * invZoom)
            val dashOff = (4.5.dp.toPx() * invZoom)
            val cornerR = (12.dp.toPx() * invZoom)

            withTransform({
              translate(left = cx, top = cy)
              rotate(degrees = item.rotationDegrees, pivot = Offset.Zero)
              scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            }) {
              drawRoundRect(
                color = borderColor.copy(alpha = borderColor.alpha * alpha * 0.7f),
                topLeft = Offset(-box.totalWidthWorld * 0.5f, -box.totalHeightWorld * 0.5f),
                size = Size(box.totalWidthWorld, box.totalHeightWorld),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style =
                  Stroke(
                    width = strokeW,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                  ),
              )
              val nativeCanvas = drawContext.canvas.nativeCanvas
              nativeCanvas.save()
              nativeCanvas.translate(-layout.width * 0.5f, -layout.height * 0.5f)
              layout.draw(nativeCanvas)
              nativeCanvas.restore()
            }
          }
        }
      }
    }

    val editingItem =
      if (editingTextId != null) {
        visibleItems.firstOrNull { it.id == editingTextId }
      } else {
        null
      }

    if (editingItem != null) {
      val focusRequester = remember(editingItem.id) { FocusRequester() }
      val keyboardController = LocalSoftwareKeyboardController.current
      var editorSize by remember(editingItem.id) { mutableStateOf(IntSize.Zero) }
      var fieldValue by
        remember(editingItem.id) {
          mutableStateOf(
            TextFieldValue(
              text = editingItem.text,
              selection = TextRange(editingItem.text.length),
            )
          )
        }
      LaunchedEffect(editingItem.text) {
        if (fieldValue.text != editingItem.text) {
          fieldValue =
            fieldValue.copy(
              text = editingItem.text,
              selection = TextRange(editingItem.text.length),
            )
        }
      }
      LaunchedEffect(editingItem.id, focusRequestToken) {
        focusRequester.requestFocus()
        keyboardController?.show()
      }

      val viewCenter =
        Offset(
          x = editingItem.centerX * zoom + panOffset.x,
          y = editingItem.centerY * zoom + panOffset.y,
        )
      val baseFontSp =
        (editingItem.fontSizeWorld / (density.density * density.fontScale).coerceAtLeast(0.5f))
          .coerceIn(6f, 240f)
          .sp
      val textColor =
        editingItem.resolvedColor(
          canvasBackgroundColor = canvasBackgroundColor,
          palette = textPaletteColors,
          pdfDocument = activePdfDocument,
          pdfPageBitmapProvider = pdfPageBitmapProvider,
        )
      val fontFamily =
        remember(
          editingItem.fontOption,
          editingItem.customFontId,
          importedFonts,
          fallbackFontOption,
          fallbackCustomFontId,
        ) {
          editingItem.resolveComposeFontFamily(
            context = context,
            importedFonts = importedFonts,
            fallbackFontOption = fallbackFontOption,
            fallbackCustomFontId = fallbackCustomFontId,
          )
        }
      val effectiveWeight =
        if (
          editingItem.isBold &&
            editingItem.supportsBoldStyle(
              importedFonts = importedFonts,
              fallbackFontOption = fallbackFontOption,
              fallbackCustomFontId = fallbackCustomFontId,
              context = context,
            )
        ) {
          FontWeight.Bold
        } else {
          FontWeight.Normal
        }
      val effectiveStyle =
        if (
          editingItem.isItalic &&
            editingItem.supportsItalicStyle(
              importedFonts = importedFonts,
              fallbackFontOption = fallbackFontOption,
              fallbackCustomFontId = fallbackCustomFontId,
              context = context,
            )
        ) {
          FontStyle.Italic
        } else {
          FontStyle.Normal
        }
      val effectiveDecoration =
        when {
          editingItem.isUnderline && editingItem.isStrikethrough ->
            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
          editingItem.isUnderline -> TextDecoration.Underline
          editingItem.isStrikethrough -> TextDecoration.LineThrough
          else -> TextDecoration.None
        }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.wrapContentSize(unbounded = true)
            .onSizeChanged { editorSize = it }
            .offset {
              IntOffset(
                x = (viewCenter.x - editorSize.width * 0.5f).roundToInt(),
                y = (viewCenter.y - editorSize.height * 0.5f).roundToInt(),
              )
            }
            .graphicsLayer {
              scaleX = zoom
              scaleY = zoom
              rotationZ = editingItem.rotationDegrees
            }
            .drawBehind {
              val invZoom = 1f / zoom.coerceAtLeast(0.05f)
              val strokeW = (2.dp.toPx() * invZoom)
              val dashOn = (6.dp.toPx() * invZoom)
              val dashOff = (4.5.dp.toPx() * invZoom)
              val cornerR = (12.dp.toPx() * invZoom)
              drawRoundRect(
                color = borderColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(cornerR, cornerR),
                style =
                  Stroke(
                    width = strokeW,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                  ),
              )
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .widthIn(min = 120.dp, max = 560.dp),
      ) {
        BasicTextField(
          value = fieldValue,
          onValueChange = { updated ->
            fieldValue = updated
            onUpdateEditingText(editingItem.id, updated.text)
          },
          textStyle =
            TextStyle(
              color = textColor,
              fontSize = baseFontSp,
              fontFamily = fontFamily,
              fontWeight = effectiveWeight,
              fontStyle = effectiveStyle,
              textDecoration = effectiveDecoration,
              textAlign = TextAlign.Center,
            ),
          cursorBrush = SolidColor(textColor),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Sentences,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { onCommitEditingText() }),
          decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center) {
              if (fieldValue.text.isEmpty()) {
                Text(
                  text = FreeCanvasTextPalette.DEFAULT_TEXT_PLACEHOLDER,
                  color = placeholderColor,
                  fontSize = baseFontSp,
                  fontFamily = fontFamily,
                  fontWeight = effectiveWeight,
                  fontStyle = effectiveStyle,
                  textDecoration = effectiveDecoration,
                  textAlign = TextAlign.Center,
                )
              }
              innerTextField()
            }
          },
          modifier =
            Modifier.focusRequester(focusRequester)
              .testTag("free_canvas_active_text_editor"),
        )
      }
    }
  }
}

@Composable
internal fun FreeCanvasPreviewTextOverlay(
  textItems: List<FreeCanvasTextItem>,
  canvasBackgroundColor: Color,
  worldBounds: RectF,
  scale: Float,
  centerOffsetX: Float,
  centerOffsetY: Float,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  fallbackFontOption: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
  modifier: Modifier = Modifier,
) {
  if (textItems.isEmpty()) return
  val context = LocalContext.current
  val boundsCenterX = worldBounds.centerX()
  val boundsCenterY = worldBounds.centerY()

  Canvas(modifier = modifier.fillMaxSize()) {
    withTransform({
      translate(left = centerOffsetX, top = centerOffsetY)
      scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
      translate(left = -boundsCenterX, top = -boundsCenterY)
    }) {
      drawFreeCanvasTextItemsOnAndroidCanvas(
        canvas = drawContext.canvas.nativeCanvas,
        items = textItems,
        canvasBackgroundColor = canvasBackgroundColor,
        context = context,
        skipEditingId = null,
        textPaletteColors = textPaletteColors,
        importedFonts = importedFonts,
        fallbackFontOption = fallbackFontOption,
        fallbackCustomFontId = fallbackCustomFontId,
      )
    }
  }
}
