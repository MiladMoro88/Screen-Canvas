package com.sc.freecanvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI

/**
 * Lightweight AST nodes for the zero-dependency Jetpack Compose LaTeX renderer.
 * Runs instantaneously offline inside both Free Canvas and system overlay windows.
 */
internal sealed interface LatexNode {
  data class TextRun(val text: String, val italic: Boolean = false) : LatexNode
  data class Group(val children: List<LatexNode>) : LatexNode
  data class Fraction(val numerator: LatexNode, val denominator: LatexNode) : LatexNode
  data class Sqrt(val radicand: LatexNode) : LatexNode
  data class Power(val base: LatexNode, val exponent: LatexNode) : LatexNode
  data class Subscript(val base: LatexNode, val sub: LatexNode) : LatexNode
  data class Abs(val inner: LatexNode) : LatexNode
}

internal object FreeCanvasLatexParser {
  fun parse(latex: String): LatexNode = Parser(latex).parseSequence(stopChar = null)

  private class Parser(private val src: String) {
    private var idx = 0

    private fun peek(): Char? = src.getOrNull(idx)

    private fun skipSpaces() {
      while (idx < src.length && src[idx] == ' ') idx++
    }

    private fun parseArg(): LatexNode {
      skipSpaces()
      return when (peek()) {
        '{' -> {
          idx++
          val content = parseSequence(stopChar = '}')
          if (peek() == '}') idx++
          content
        }
        '\\' -> parseCommand()
        null -> LatexNode.TextRun("")
        else -> LatexNode.TextRun(src[idx++].toString(), italic = src[idx - 1].isLetter())
      }
    }

    private fun parseCommand(): LatexNode {
      idx++ // consume '\'
      if (idx >= src.length) return LatexNode.TextRun("")
      // Single non-letter control escape (e.g. `\;`, `\,`, `\{`, `\}`)
      val first = src[idx]
      if (!first.isLetter()) {
        idx++
        return when (first) {
          ';', ',', ' ' -> LatexNode.TextRun(" ")
          '{' -> LatexNode.TextRun("{")
          '}' -> LatexNode.TextRun("}")
          else -> LatexNode.TextRun(first.toString())
        }
      }
      val start = idx
      while (idx < src.length && src[idx].isLetter()) idx++
      val cmd = src.substring(start, idx)
      return when (cmd) {
        "frac" -> {
          val num = parseArg()
          val den = parseArg()
          LatexNode.Fraction(num, den)
        }
        "sqrt" -> {
          val inner = parseArg()
          LatexNode.Sqrt(inner)
        }
        "left" -> {
          skipSpaces()
          val open = peek()
          if (open == '|') {
            idx++
            val inner = parseSequenceUntilRightAbs()
            LatexNode.Abs(inner)
          } else {
            val ch = if (idx < src.length) src[idx++].toString() else ""
            LatexNode.TextRun(ch)
          }
        }
        "right" -> {
          skipSpaces()
          val ch = if (idx < src.length) src[idx++].toString() else ""
          LatexNode.TextRun(ch)
        }
        "pi" -> LatexNode.TextRun("π", italic = false)
        "times" -> LatexNode.TextRun(" × ")
        "div" -> LatexNode.TextRun(" ÷ ")
        "cdot" -> LatexNode.TextRun(" · ")
        "pm" -> LatexNode.TextRun("±")
        "sin", "cos", "tan", "arcsin", "arccos", "arctan", "log", "ln", "abs" ->
          LatexNode.TextRun(cmd, italic = false)
        else -> LatexNode.TextRun(cmd, italic = false)
      }
    }

    private fun parseSequenceUntilRightAbs(): LatexNode {
      val nodes = mutableListOf<LatexNode>()
      while (idx < src.length) {
        if (src.startsWith("\\right|", startIndex = idx)) {
          idx += "\\right|".length
          break
        }
        nodes.add(parseAtom())
      }
      return collapse(nodes)
    }

    private fun parseAtom(): LatexNode {
      var atom: LatexNode =
        when (val ch = peek() ?: return LatexNode.TextRun("")) {
          '\\' -> parseCommand()
          '{' -> {
            idx++
            val inner = parseSequence(stopChar = '}')
            if (peek() == '}') idx++
            inner
          }
          ' ' -> {
            skipSpaces()
            LatexNode.TextRun(" ")
          }
          '=' -> {
            idx++
            LatexNode.TextRun(" = ")
          }
          '+' -> {
            idx++
            LatexNode.TextRun(" + ")
          }
          '-' -> {
            idx++
            LatexNode.TextRun(" - ")
          }
          ',' -> {
            idx++
            LatexNode.TextRun(", ")
          }
          in '0'..'9', '.' -> {
            val start = idx
            while (idx < src.length && (src[idx].isDigit() || src[idx] == '.')) idx++
            LatexNode.TextRun(src.substring(start, idx), italic = false)
          }
          in 'a'..'z', in 'A'..'Z' -> {
            idx++
            LatexNode.TextRun(ch.toString(), italic = true)
          }
          else -> {
            idx++
            LatexNode.TextRun(ch.toString(), italic = false)
          }
        }

      while (idx < src.length) {
        when (peek()) {
          '^' -> {
            idx++
            val exp = parseArg()
            atom = LatexNode.Power(atom, exp)
          }
          '_' -> {
            idx++
            val sub = parseArg()
            atom = LatexNode.Subscript(atom, sub)
          }
          else -> break
        }
      }
      return atom
    }

    fun parseSequence(stopChar: Char?): LatexNode {
      val nodes = mutableListOf<LatexNode>()
      while (idx < src.length) {
        val ch = src[idx]
        if (stopChar != null && ch == stopChar) break
        nodes.add(parseAtom())
      }
      return collapse(nodes)
    }

    private fun collapse(nodes: List<LatexNode>): LatexNode {
      if (nodes.isEmpty()) return LatexNode.TextRun("")
      if (nodes.size == 1) return nodes.first()
      // Clean adjacent whitespace so spacing stays balanced.
      val merged = mutableListOf<LatexNode>()
      for (n in nodes) {
        val isBlank = n is LatexNode.TextRun && n.text.isBlank()
        if (isBlank && (merged.isEmpty() || (merged.last() is LatexNode.TextRun && (merged.last() as LatexNode.TextRun).text.endsWith(" ")))) {
          continue
        }
        merged.add(n)
      }
      if (merged.lastOrNull() is LatexNode.TextRun && (merged.last() as LatexNode.TextRun).text.isBlank()) {
        merged.removeAt(merged.lastIndex)
      }
      return if (merged.size == 1) merged.first() else LatexNode.Group(merged)
    }
  }
}

/**
 * Renders a LaTeX math expression natively with Jetpack Compose vector primitives
 * (crisp stacked fractions, scaling radical roofs, raised superscripts, and italic variables).
 */
@Composable
internal fun FreeCanvasMathLatexText(
  latex: String,
  color: Color = LocalContentColor.current,
  fontSize: TextUnit = 16.sp,
  fontWeight: FontWeight = FontWeight.SemiBold,
  modifier: Modifier = Modifier,
) {
  val parsed = remember(latex) { FreeCanvasLatexParser.parse(latex) }
  Box(
    modifier = modifier.horizontalScroll(rememberScrollState()),
    contentAlignment = Alignment.CenterStart,
  ) {
    LatexNodeView(
      node = parsed,
      color = color,
      fontSize = fontSize,
      fontWeight = fontWeight,
      depth = 0,
    )
  }
}

@Composable
private fun LatexNodeView(
  node: LatexNode,
  color: Color,
  fontSize: TextUnit,
  fontWeight: FontWeight,
  depth: Int,
) {
  val baseStyle = LocalTextStyle.current
  when (node) {
    is LatexNode.TextRun -> {
      Text(
        text = node.text,
        color = color,
        style =
          baseStyle.copy(
            fontSize = fontSize,
            lineHeight = fontSize * 1.15f,
            fontWeight = fontWeight,
            fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
          ),
        maxLines = 1,
        softWrap = false,
      )
    }
    is LatexNode.Group -> {
      Row(verticalAlignment = Alignment.CenterVertically) {
        for (child in node.children) {
          LatexNodeView(
            node = child,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            depth = depth,
          )
        }
      }
    }
    is LatexNode.Fraction -> {
      val innerSize = (fontSize.value * (if (depth == 0) 0.80f else 0.85f)).coerceAtLeast(10f).sp
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 3.dp).width(IntrinsicSize.Max),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
        ) {
          LatexNodeView(
            node = node.numerator,
            color = color,
            fontSize = innerSize,
            fontWeight = fontWeight,
            depth = depth + 1,
          )
        }
        Spacer(
          modifier =
            Modifier.fillMaxWidth()
              .height(1.5.dp)
              .drawBehind {
                drawLine(
                  color = color,
                  start = Offset(0f, size.height * 0.5f),
                  end = Offset(size.width, size.height * 0.5f),
                  strokeWidth = size.height,
                  cap = StrokeCap.Round,
                )
              }
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
        ) {
          LatexNodeView(
            node = node.denominator,
            color = color,
            fontSize = innerSize,
            fontWeight = fontWeight,
            depth = depth + 1,
          )
        }
      }
    }
    is LatexNode.Sqrt -> {
      val strokeDp: Dp = if (depth == 0) 1.5.dp else 1.25.dp
      val hookWidthDp: Dp = (fontSize.value * 0.62f).coerceIn(7f, 13f).dp
      Box(
        modifier =
          Modifier.padding(horizontal = 1.dp, vertical = 1.dp)
            .drawBehind {
              val sw = strokeDp.toPx()
              val hookW = hookWidthDp.toPx()
              val topY = sw * 0.75f
              val bottomY = size.height - sw * 0.6f
              val midY = topY + (bottomY - topY) * 0.56f
              val path =
                Path().apply {
                  moveTo(sw * 0.5f, midY)
                  lineTo(hookW * 0.36f, bottomY)
                  lineTo(hookW * 0.88f, topY)
                  lineTo(size.width - sw * 0.5f, topY)
                }
              drawPath(
                path = path,
                color = color,
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }
            .padding(start = hookWidthDp, top = 3.dp, end = 2.dp, bottom = 1.dp),
        contentAlignment = Alignment.Center,
      ) {
        LatexNodeView(
          node = node.radicand,
          color = color,
          fontSize = fontSize,
          fontWeight = fontWeight,
          depth = depth + 1,
        )
      }
    }
    is LatexNode.Power -> {
      val expSize = (fontSize.value * 0.66f).coerceAtLeast(9f).sp
      val liftDp = (fontSize.value * 0.32f).dp
      Row(verticalAlignment = Alignment.Top) {
        LatexNodeView(
          node = node.base,
          color = color,
          fontSize = fontSize,
          fontWeight = fontWeight,
          depth = depth,
        )
        Box(modifier = Modifier.offset(y = -liftDp).padding(end = 1.dp)) {
          LatexNodeView(
            node = node.exponent,
            color = color,
            fontSize = expSize,
            fontWeight = fontWeight,
            depth = depth + 1,
          )
        }
      }
    }
    is LatexNode.Subscript -> {
      val subSize = (fontSize.value * 0.66f).coerceAtLeast(9f).sp
      val dropDp = (fontSize.value * 0.24f).dp
      Row(verticalAlignment = Alignment.Bottom) {
        LatexNodeView(
          node = node.base,
          color = color,
          fontSize = fontSize,
          fontWeight = fontWeight,
          depth = depth,
        )
        Box(modifier = Modifier.offset(y = dropDp).padding(end = 1.dp)) {
          LatexNodeView(
            node = node.sub,
            color = color,
            fontSize = subSize,
            fontWeight = fontWeight,
            depth = depth + 1,
          )
        }
      }
    }
    is LatexNode.Abs -> {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 1.dp)) {
        LatexVerticalBar(color = color)
        Box(modifier = Modifier.padding(horizontal = 2.dp)) {
          LatexNodeView(
            node = node.inner,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            depth = depth + 1,
          )
        }
        LatexVerticalBar(color = color)
      }
    }
  }
}

@Composable
private fun LatexVerticalBar(color: Color) {
  Canvas(modifier = Modifier.width(2.dp).height(18.dp)) {
    drawLine(
      color = color,
      start = Offset(size.width * 0.5f, 0f),
      end = Offset(size.width * 0.5f, size.height),
      strokeWidth = 1.4.dp.toPx(),
      cap = StrokeCap.Round,
    )
  }
}

// Keep unused PI import clean check
@Suppress("unused")
private val LATEX_PI_UNUSED_GUARD = PI
