package com.sc.freecanvas

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

internal data class MathEvaluationResult(
  val displayExpression: String,
  val resultText: String,
  val insertText: String,
  val isEquation: Boolean,
)

/**
 * Pure Kotlin math normalizer, recursive-descent expression parser, evaluator (degrees default),
 * and single-variable equation solver for any English letter variable (`a`–`z`). Zero external dependencies.
 */
internal object FreeCanvasMathEngine {
  private const val EPS = 1e-9
  private const val SYM_EPS = 1e-5
  private const val DEG_TO_RAD = PI / 180.0
  private const val RAD_TO_DEG = 180.0 / PI

  fun normalizeMathInput(raw: String, allowNamedFunctions: Boolean): String {
    if (raw.isEmpty()) return ""
    val sb = StringBuilder(raw.length + 8)
    for (ch in raw) {
      when (ch) {
        '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF' -> Unit
        in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
        in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
        '×', '·', '⋅', '✕', '✖', '∗' -> sb.append('*')
        '÷', '∕', '⁄' -> sb.append('/')
        '−', '–', '—', '‐', '‑', '‒' -> sb.append('-')
        '،' -> sb.append(',')
        '٫' -> sb.append('.')
        '√' -> if (allowNamedFunctions) sb.append("sqrt") else sb.append(ch)
        'π', 'Π' -> if (allowNamedFunctions) sb.append("pi") else sb.append(ch)
        '²' -> sb.append("^2")
        '³' -> sb.append("^3")
        '⁰' -> sb.append("^0")
        '¹' -> sb.append("^1")
        '⁴' -> sb.append("^4")
        '⁵' -> sb.append("^5")
        '⁶' -> sb.append("^6")
        '⁷' -> sb.append("^7")
        '⁸' -> sb.append("^8")
        '⁹' -> sb.append("^9")
        '（', '［', '｛' -> sb.append('(')
        '）', '］', '｝' -> sb.append(')')
        '[', '{' -> sb.append('(')
        ']', '}' -> sb.append(')')
        '＝' -> sb.append('=')
        else -> sb.append(ch)
      }
    }
    var out = sb.toString().replace("\\s+".toRegex(), "")
    // Common handwriting OCR fixups inside math context only.
    // Convert `x`/`X` used strictly between digits (e.g. `2x3` -> `2*3`) while preserving variables
    // like `2x+4=10`, `2x(x+1)=0`, `2n+4=10`, `3A=9`.
    out = out.replace("(?<=[0-9)\\]])[xX](?=[0-9])".toRegex(), "*")
    return out
  }

  /**
   * Evaluates a handwriting textbox line when an `=` has just been written.
   * Supports trailing expressions like `"My answer is 2+2="` or `"sqrt(169)="`,
   * as well as equations with `x` like `"x^2=9"` or `"2x+4=10"`.
   */
  fun evaluateFromHandwritingLine(
    lineText: String,
    language: HandwritingLanguage,
  ): MathEvaluationResult? {
    val lastLine = lineText.substringAfterLast('\n').trim()
    if (!lastLine.contains('=')) return null
    val allowNamed = language == HandwritingLanguage.ENGLISH

    // Try taking the whole expression first, then progressively trimming leading prose words.
    val candidateSubstrings = buildList {
      add(lastLine)
      val tokens = lastLine.split(Regex("\\s+"))
      if (tokens.size > 1) {
        for (start in 1 until tokens.size) {
          val slice = tokens.subList(start, tokens.size).joinToString("")
          if (slice.contains('=')) add(slice)
        }
      }
    }
    for (candidate in candidateSubstrings) {
      val result = evaluateExpression(candidate, allowNamedFunctions = allowNamed)
      if (result != null) return result
    }
    return null
  }

  /**
   * Evaluates either a direct expression ending with `=` (e.g. `"2+2="`, `"sqrt(169)="`)
   * or an equation with `x` on one/both sides (e.g. `"x^2=9"`, `"2x+4=10"`).
   */
  fun evaluateExpression(
    rawExpression: String,
    allowNamedFunctions: Boolean = true,
  ): MathEvaluationResult? {
    val normalized = normalizeMathInput(rawExpression, allowNamedFunctions)
    if (normalized.isEmpty()) return null

    // Ignore multiple `=` signs.
    val eqCount = normalized.count { it == '=' }
    if (eqCount > 1) return null

    val hasEquals = eqCount == 1
    val lhsRaw = if (hasEquals) normalized.substringBefore('=') else normalized
    val rhsRaw = if (hasEquals) normalized.substringAfter('=') else ""
    if (lhsRaw.isBlank()) return null

    // Case 1: Evaluation (no RHS or empty RHS after `=`).
    if (rhsRaw.isBlank()) {
      val expr = parse(lhsRaw, allowNamedFunctions) ?: return null
      if (expr.variables().isNotEmpty()) return null
      val value = expr.eval(0.0)
      if (!value.isFinite()) return null
      val formatted = formatNumber(value)
      val displayExpr = formatDisplayExpression(lhsRaw)
      return MathEvaluationResult(
        displayExpression = "$displayExpr = $formatted",
        resultText = formatted,
        insertText = formatted,
        isEquation = false,
      )
    }

    // Case 2: Equation with RHS present -> solve for the single variable (any letter `a`–`z`).
    val lhsExpr = parse(lhsRaw, allowNamedFunctions) ?: return null
    val rhsExpr = parse(rhsRaw, allowNamedFunctions) ?: return null
    val diffExpr = Expr.Binary(Expr.Op.SUB, lhsExpr, rhsExpr)
    val vars = diffExpr.variables()
    if (vars.size != 1) return null
    val varName = vars.single()

    val roots = solveForVariable(diffExpr) ?: return null
    if (roots.isEmpty()) return null
    val formattedRoots = formatRoots(roots)
    val lhsDisp = formatDisplayExpression(lhsRaw)
    val rhsDisp = formatDisplayExpression(rhsRaw)
    return MathEvaluationResult(
      displayExpression = "$lhsDisp = $rhsDisp, $varName=$formattedRoots",
      resultText = "$varName=$formattedRoots",
      insertText = ", $varName=$formattedRoots",
      isEquation = true,
    )
  }

  private fun formatDisplayExpression(normalized: String): String =
    normalized
      .replace("pi", "π")
      .replace("sqrt", "√")
      .replace("*", "×")

  internal fun formatNumber(value: Double): String {
    if (!value.isFinite()) return ""
    val cleaned = if (abs(value) < 1e-10) 0.0 else value
    val roundedInt = cleaned.roundToLong()
    if (abs(cleaned - roundedInt.toDouble()) < 1e-9 && abs(cleaned) < 1e15) {
      return roundedInt.toString()
    }
    return BigDecimal.valueOf(cleaned)
      .setScale(6, RoundingMode.HALF_UP)
      .stripTrailingZeros()
      .toPlainString()
  }

  private fun formatRoots(rawRoots: List<Double>): String {
    val deduped = deduplicateRoots(rawRoots)
    if (deduped.size == 2) {
      val a = deduped[0]
      val b = deduped[1]
      if (abs(a + b) < SYM_EPS && abs(a) > SYM_EPS) {
        return "±${formatNumber(abs(a))}"
      }
    }
    // Sort nicely by descending positive or ascending? Put positive first when mixed, else ascending.
    val sorted =
      if (deduped.size == 2 && deduped[0] * deduped[1] < 0) {
        deduped.sortedByDescending { it }
      } else {
        deduped.sorted()
      }
    return sorted.joinToString(", ") { formatNumber(it) }
  }

  private fun deduplicateRoots(roots: List<Double>): List<Double> {
    val result = mutableListOf<Double>()
    for (r in roots) {
      if (!r.isFinite()) continue
      val snapped = if (abs(r) < 1e-9) 0.0 else r
      if (result.none { abs(it - snapped) < 1e-4 }) {
        result.add(snapped)
      }
    }
    return result
  }

  private fun solveForVariable(fExpr: Expr): List<Double>? {
    fun f(v: Double): Double = runCatching { fExpr.eval(v) }.getOrDefault(Double.NaN)

    // 1. Try exact linear / quadratic polynomial probe first (fast & clean for school algebra).
    val f0 = f(0.0)
    val f1 = f(1.0)
    val fm1 = f(-1.0)
    val f2 = f(2.0)
    val fm2 = f(-2.0)
    if (f0.isFinite() && f1.isFinite() && fm1.isFinite() && f2.isFinite() && fm2.isFinite()) {
      val c = f0
      val a = (f1 + fm1) * 0.5 - c
      val b = (f1 - fm1) * 0.5
      val matchesPoly =
        abs(f(2.0) - (a * 4.0 + b * 2.0 + c)) < 1e-6 &&
          abs(f(-2.0) - (a * 4.0 - b * 2.0 + c)) < 1e-6 &&
          abs(f(3.5) - (a * 12.25 + b * 3.5 + c)) < 1e-6 &&
          abs(f(-4.2) - (a * 17.64 - b * 4.2 + c)) < 1e-6
      if (matchesPoly) {
        return when {
          abs(a) < EPS && abs(b) < EPS -> null
          abs(a) < EPS -> listOf(-c / b)
          else -> {
            val disc = b * b - 4.0 * a * c
            when {
              disc < -1e-9 -> emptyList()
              abs(disc) <= 1e-9 -> listOf(-b / (2.0 * a))
              else -> {
                val s = sqrt(disc.coerceAtLeast(0.0))
                listOf((-b - s) / (2.0 * a), (-b + s) / (2.0 * a))
              }
            }
          }
        }
      }
    }

    // 2. General numerical root finding: dense scan + bisection + Newton polish.
    val candidates = mutableListOf<Double>()
    val grids =
      listOf(
        Triple(-25.0, 25.0, 0.25),
        Triple(-360.0, 360.0, 2.0),
        Triple(-1000.0, 1000.0, 5.0),
      )
    for ((start, end, step) in grids) {
      var x = start
      var prevY = f(x)
      while (x < end) {
        val nextX = (x + step).coerceAtMost(end)
        val nextY = f(nextX)
        if (prevY.isFinite() && nextY.isFinite()) {
          if (abs(prevY) < 1e-8) {
            candidates.add(x)
          } else if (prevY * nextY < 0.0) {
            bisect(::f, x, nextX)?.let { root ->
              if (abs(f(root)) < 1e-5) candidates.add(root)
            }
          }
        } else if (prevY.isFinite() && abs(prevY) < 1e-8) {
          candidates.add(x)
        }
        x = nextX
        prevY = nextY
      }
      if (candidates.size >= 4) break
    }
    return deduplicateRoots(candidates).take(4).ifEmpty { null }
  }

  private fun bisect(f: (Double) -> Double, lowStart: Double, highStart: Double): Double? {
    var lo = lowStart
    var hi = highStart
    var fLo = f(lo)
    var fHi = f(hi)
    if (!fLo.isFinite() || !fHi.isFinite() || fLo * fHi > 0.0) return null
    repeat(60) {
      val mid = (lo + hi) * 0.5
      val fMid = f(mid)
      if (!fMid.isFinite()) return null
      if (abs(fMid) < 1e-11 || abs(hi - lo) < 1e-11) return mid
      if (fLo * fMid <= 0.0) {
        hi = mid
        fHi = fMid
      } else {
        lo = mid
        fLo = fMid
      }
    }
    return (lo + hi) * 0.5
  }

  private sealed interface Expr {
    fun eval(varValue: Double): Double
    fun collectVariables(out: MutableSet<String>)

    fun variables(): Set<String> = mutableSetOf<String>().also(::collectVariables)

    data class NumberLit(val value: Double) : Expr {
      override fun eval(varValue: Double): Double = value
      override fun collectVariables(out: MutableSet<String>) = Unit
    }

    data class Var(val name: String) : Expr {
      override fun eval(varValue: Double): Double = varValue
      override fun collectVariables(out: MutableSet<String>) {
        out.add(name)
      }
    }

    enum class Op { ADD, SUB, MUL, DIV, POW }

    data class Binary(val op: Op, val left: Expr, val right: Expr) : Expr {
      override fun eval(varValue: Double): Double {
        val l = left.eval(varValue)
        val r = right.eval(varValue)
        return when (op) {
          Op.ADD -> l + r
          Op.SUB -> l - r
          Op.MUL -> l * r
          Op.DIV -> if (abs(r) < 1e-15) Double.NaN else l / r
          Op.POW -> l.pow(r)
        }
      }

      override fun collectVariables(out: MutableSet<String>) {
        left.collectVariables(out)
        right.collectVariables(out)
      }
    }

    data class UnaryMinus(val inner: Expr) : Expr {
      override fun eval(varValue: Double): Double = -inner.eval(varValue)
      override fun collectVariables(out: MutableSet<String>) {
        inner.collectVariables(out)
      }
    }

    data class FuncCall(val name: String, val arg: Expr) : Expr {
      override fun eval(varValue: Double): Double {
        val v = arg.eval(varValue)
        return when (name) {
          "sqrt" -> if (v < 0.0) Double.NaN else sqrt(v)
          "sin" -> sin(v * DEG_TO_RAD)
          "cos" -> cos(v * DEG_TO_RAD)
          "tan" -> {
            val mod = ((v % 180.0) + 180.0) % 180.0
            if (abs(mod - 90.0) < 1e-9) Double.NaN else tan(v * DEG_TO_RAD)
          }
          "asin" -> if (v < -1.0 || v > 1.0) Double.NaN else asin(v) * RAD_TO_DEG
          "acos" -> if (v < -1.0 || v > 1.0) Double.NaN else acos(v) * RAD_TO_DEG
          "atan" -> atan(v) * RAD_TO_DEG
          "log" -> if (v <= 0.0) Double.NaN else log10(v)
          "ln" -> if (v <= 0.0) Double.NaN else ln(v)
          "abs" -> abs(v)
          else -> Double.NaN
        }
      }

      override fun collectVariables(out: MutableSet<String>) {
        arg.collectVariables(out)
      }
    }
  }

  private sealed interface Token {
    data class Num(val value: Double) : Token
    data class Ident(val text: String) : Token
    data class Sym(val ch: Char) : Token
  }

  private val supportedFunctions =
    setOf("sqrt", "sin", "cos", "tan", "asin", "acos", "atan", "log", "ln", "abs")

  private fun tokenize(input: String, allowNamedFunctions: Boolean): List<Token>? {
    val tokens = mutableListOf<Token>()
    var i = 0
    while (i < input.length) {
      val ch = input[i]
      when {
        ch.isDigit() || ch == '.' -> {
          val start = i
          var dotCount = 0
          while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
            if (input[i] == '.') dotCount++
            if (dotCount > 1) return null
            i++
          }
          val numStr = input.substring(start, i)
          val value = numStr.toDoubleOrNull() ?: return null
          tokens.add(Token.Num(value))
        }
        ch.isLetter() -> {
          val start = i
          while (i < input.length && input[i].isLetter()) i++
          val word = input.substring(start, i).lowercase()
          // Split known function names, `pi`, `e`, and `x` when written run-together (e.g., `2sin`, `xsin`, `pix`).
          var pos = 0
          while (pos < word.length) {
            val matchedFunc =
              if (allowNamedFunctions) {
                supportedFunctions
                  .sortedByDescending { it.length }
                  .firstOrNull { word.startsWith(it, startIndex = pos) }
              } else null
            when {
              matchedFunc != null -> {
                tokens.add(Token.Ident(matchedFunc))
                pos += matchedFunc.length
              }
              allowNamedFunctions && word.startsWith("pi", startIndex = pos) -> {
                tokens.add(Token.Num(PI))
                pos += 2
              }
              allowNamedFunctions && word[pos] == 'e' -> {
                tokens.add(Token.Num(Math.E))
                pos += 1
              }
              word[pos] in 'a'..'z' -> {
                tokens.add(Token.Ident(word[pos].toString()))
                pos += 1
              }
              else -> return null
            }
          }
        }
        ch in charArrayOf('+', '-', '*', '/', '^', '(', ')') -> {
          tokens.add(Token.Sym(ch))
          i++
        }
        else -> return null
      }
    }
    return tokens.ifEmpty { null }
  }

  private fun parse(input: String, allowNamedFunctions: Boolean): Expr? {
    val tokens = tokenize(input, allowNamedFunctions) ?: return null
    val parser = Parser(tokens)
    val expr = parser.parseAddSub() ?: return null
    return if (parser.isAtEnd) expr else null
  }

  private class Parser(private val tokens: List<Token>) {
    private var idx = 0
    val isAtEnd: Boolean
      get() = idx >= tokens.size

    private fun peek(): Token? = tokens.getOrNull(idx)

    private fun consume(): Token = tokens[idx++]

    private fun matchSym(ch: Char): Boolean {
      val t = peek()
      if (t is Token.Sym && t.ch == ch) {
        idx++
        return true
      }
      return false
    }

    fun parseAddSub(): Expr? {
      var left = parseMulDiv() ?: return null
      while (true) {
        when {
          matchSym('+') -> {
            val right = parseMulDiv() ?: return null
            left = Expr.Binary(Expr.Op.ADD, left, right)
          }
          matchSym('-') -> {
            val right = parseMulDiv() ?: return null
            left = Expr.Binary(Expr.Op.SUB, left, right)
          }
          else -> break
        }
      }
      return left
    }

    private fun startsImplicitFactor(t: Token?): Boolean =
      when (t) {
        is Token.Num -> true
        is Token.Ident -> true
        is Token.Sym -> t.ch == '('
        null -> false
      }

    private fun parseMulDiv(): Expr? {
      var left = parseUnary() ?: return null
      while (true) {
        when {
          matchSym('*') -> {
            val right = parseUnary() ?: return null
            left = Expr.Binary(Expr.Op.MUL, left, right)
          }
          matchSym('/') -> {
            val right = parseUnary() ?: return null
            left = Expr.Binary(Expr.Op.DIV, left, right)
          }
          startsImplicitFactor(peek()) -> {
            val right = parsePower() ?: return null
            left = Expr.Binary(Expr.Op.MUL, left, right)
          }
          else -> break
        }
      }
      return left
    }

    private fun parseUnary(): Expr? {
      if (matchSym('+')) return parseUnary()
      if (matchSym('-')) {
        val inner = parseUnary() ?: return null
        return Expr.UnaryMinus(inner)
      }
      return parsePower()
    }

    private fun parsePower(): Expr? {
      val base = parsePrimary() ?: return null
      if (matchSym('^')) {
        val exponent = parseUnary() ?: return null
        return Expr.Binary(Expr.Op.POW, base, exponent)
      }
      return base
    }

    private fun parsePrimary(): Expr? {
      val t = peek() ?: return null
      return when (t) {
        is Token.Num -> {
          consume()
          Expr.NumberLit(t.value)
        }
        is Token.Ident -> {
          consume()
          if (t.text in supportedFunctions) {
            val arg =
              if (matchSym('(')) {
                val inside = parseAddSub() ?: return null
                if (!matchSym(')')) return null
                inside
              } else {
                parseUnary() ?: return null
              }
            Expr.FuncCall(t.text, arg)
          } else if (t.text.length == 1 && t.text[0] in 'a'..'z') {
            Expr.Var(t.text)
          } else {
            null
          }
        }
        is Token.Sym -> {
          if (t.ch == '(') {
            consume()
            val inside = parseAddSub() ?: return null
            if (!matchSym(')')) return null
            inside
          } else {
            null
          }
        }
      }
    }
  }
}
