package com.sc.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlin.math.floor

/**
 * Single-line button label that avoids SubcomposeLayout (`BoxWithConstraints`) on normal fits and
 * only shrinks font size dynamically when `Text` reports horizontal overflow.
 */
@Composable
fun SingleLineAutoSizeText(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  style: TextStyle = LocalTextStyle.current,
  fontWeight: FontWeight? = null,
  textAlign: TextAlign? = null,
  minVisualFontSizeSp: Float = 7f,
  onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
  val textMeasurer = rememberTextMeasurer(cacheSize = 0)
  val density = LocalDensity.current
  val effectiveStyle =
    remember(style, fontWeight) {
      if (fontWeight != null) style.copy(fontWeight = fontWeight) else style
    }
  val baseSp = if (effectiveStyle.fontSize.isSpecified) effectiveStyle.fontSize.value else 14f
  val fontScale = density.fontScale.coerceAtLeast(1f)
  val minSp = (minVisualFontSizeSp / fontScale).coerceAtLeast(4f).coerceAtMost(baseSp)

  var overflowFit by
    remember(text, effectiveStyle, minSp, baseSp, density.density, fontScale) {
      mutableStateOf<Pair<Int, Float>?>(null)
    }

  val resolvedStyle =
    remember(effectiveStyle, overflowFit, baseSp) {
      val fittedSp = overflowFit?.second
      if (fittedSp == null || fittedSp >= baseSp) {
        effectiveStyle
      } else {
        val scaledLineHeight =
          if (effectiveStyle.lineHeight.isSpecified && baseSp > 0f) {
            (effectiveStyle.lineHeight.value * (fittedSp / baseSp)).sp
          } else {
            effectiveStyle.lineHeight
          }
        effectiveStyle.copy(fontSize = fittedSp.sp, lineHeight = scaledLineHeight)
      }
    }

  Text(
    text = text,
    modifier = modifier,
    color = color,
    style = resolvedStyle,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    textAlign = textAlign,
    onTextLayout = { result ->
      val maxWidthPx = result.layoutInput.constraints.maxWidth
      val minWidthPx = result.layoutInput.constraints.minWidth
      val ellipsized = result.lineCount > 0 && result.isLineEllipsized(0)
      val atTightBoundary = minWidthPx != maxWidthPx && result.size.width >= maxWidthPx - 1
      val needsFitCheck = result.hasVisualOverflow || ellipsized || atTightBoundary
      val currentFit = overflowFit
      if (
        needsFitCheck &&
          maxWidthPx != Constraints.Infinity &&
          maxWidthPx > 0 &&
          (currentFit == null || kotlin.math.abs(currentFit.first - maxWidthPx) >= 4)
      ) {
        fun fits(sp: Float): Boolean {
          val measured =
            textMeasurer.measure(
              text = text,
              style = effectiveStyle.copy(fontSize = sp.sp),
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Clip,
              constraints = Constraints(),
            )
          return measured.size.width <= maxWidthPx
        }

        if (!fits(baseSp)) {
          val computedSp =
            if (!fits(minSp)) {
              minSp
            } else {
              var low = minSp
              var high = baseSp
              repeat(10) {
                val mid = (low + high) * 0.5f
                if (fits(mid)) low = mid else high = mid
              }
              (floor(low * 4f) / 4f).coerceIn(minSp, baseSp)
            }
          overflowFit = maxWidthPx to computedSp
        }
      } else if (
        !needsFitCheck &&
          currentFit != null &&
          maxWidthPx != Constraints.Infinity &&
          maxWidthPx > currentFit.first + 4 &&
          currentFit.second < baseSp
      ) {
        // Container widened: allow restoring larger size cleanly if needed.
        overflowFit = null
      }
      onTextLayout?.invoke(result)
    },
  )
}
