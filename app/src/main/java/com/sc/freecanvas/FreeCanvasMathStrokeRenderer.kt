package com.sc.freecanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates handwritten-style vector [DrawingStroke]s for evaluated math results
 * aligned right after the user's drawn `=` sign (or RHS for equations).
 */
internal object FreeCanvasMathStrokeRenderer {
  private data class GlyphDef(
    val advance: Float,
    val strokes: List<List<Pair<Float, Float>>>,
  )

  private fun arcPts(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    startDeg: Float,
    endDeg: Float,
    steps: Int = 12,
  ): List<Pair<Float, Float>> =
    (0..steps).map { i ->
      val deg = startDeg + (endDeg - startDeg) * (i.toFloat() / steps)
      val rad = deg * (PI.toFloat() / 180f)
      (cx + cos(rad) * rx) to (cy + sin(rad) * ry)
    }

  private val glyphs: Map<Char, GlyphDef> =
    mapOf(
      '0' to
        GlyphDef(
          advance = 0.66f,
          strokes = listOf(arcPts(0.30f, 0.50f, 0.25f, 0.44f, -90f, 270f, 16)),
        ),
      '1' to
        GlyphDef(
          advance = 0.44f,
          strokes = listOf(listOf(0.10f to 0.22f, 0.24f to 0.06f, 0.24f to 0.94f)),
        ),
      '2' to
        GlyphDef(
          advance = 0.66f,
          strokes =
            listOf(
              arcPts(0.30f, 0.28f, 0.24f, 0.22f, 200f, 385f, 10) +
                listOf(0.06f to 0.94f, 0.56f to 0.92f)
            ),
        ),
      '3' to
        GlyphDef(
          advance = 0.64f,
          strokes =
            listOf(
              arcPts(0.28f, 0.28f, 0.22f, 0.22f, 205f, 445f, 10) +
                arcPts(0.29f, 0.72f, 0.24f, 0.23f, -85f, 160f, 10)
            ),
        ),
      '4' to
        GlyphDef(
          advance = 0.68f,
          strokes =
            listOf(
              listOf(0.46f to 0.94f, 0.46f to 0.06f, 0.06f to 0.64f, 0.60f to 0.62f)
            ),
        ),
      '5' to
        GlyphDef(
          advance = 0.64f,
          strokes =
            listOf(
              listOf(0.52f to 0.08f, 0.14f to 0.08f, 0.12f to 0.46f) +
                arcPts(0.31f, 0.70f, 0.24f, 0.24f, 215f, 495f, 12)
            ),
        ),
      '6' to
        GlyphDef(
          advance = 0.66f,
          strokes =
            listOf(
              listOf(0.48f to 0.08f, 0.26f to 0.24f, 0.10f to 0.56f) +
                arcPts(0.31f, 0.70f, 0.24f, 0.24f, 180f, 540f, 14)
            ),
        ),
      '7' to
        GlyphDef(
          advance = 0.62f,
          strokes = listOf(listOf(0.06f to 0.10f, 0.54f to 0.08f, 0.20f to 0.94f)),
        ),
      '8' to
        GlyphDef(
          advance = 0.66f,
          strokes =
            listOf(
              arcPts(0.30f, 0.28f, 0.20f, 0.21f, -90f, 270f, 12),
              arcPts(0.30f, 0.72f, 0.24f, 0.23f, -90f, 270f, 12),
            ),
        ),
      '9' to
        GlyphDef(
          advance = 0.66f,
          strokes =
            listOf(
              arcPts(0.30f, 0.30f, 0.23f, 0.23f, 0f, 360f, 12),
              listOf(0.53f to 0.30f, 0.42f to 0.94f),
            ),
        ),
      '.' to
        GlyphDef(
          advance = 0.28f,
          strokes = listOf(listOf(0.12f to 0.88f, 0.16f to 0.92f)),
        ),
      ',' to
        GlyphDef(
          advance = 0.34f,
          strokes = listOf(listOf(0.18f to 0.82f, 0.10f to 1.08f)),
        ),
      '-' to
        GlyphDef(
          advance = 0.56f,
          strokes = listOf(listOf(0.08f to 0.54f, 0.48f to 0.53f)),
        ),
      '+' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              listOf(0.08f to 0.52f, 0.54f to 0.51f),
              listOf(0.31f to 0.28f, 0.30f to 0.75f),
            ),
        ),
      '=' to
        GlyphDef(
          advance = 0.64f,
          strokes =
            listOf(
              listOf(0.08f to 0.40f, 0.56f to 0.39f),
              listOf(0.08f to 0.64f, 0.56f to 0.63f),
            ),
        ),
      '±' to
        GlyphDef(
          advance = 0.66f,
          strokes =
            listOf(
              listOf(0.10f to 0.42f, 0.56f to 0.41f),
              listOf(0.33f to 0.18f, 0.32f to 0.64f),
              listOf(0.10f to 0.82f, 0.56f to 0.81f),
            ),
        ),
      'a' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              arcPts(0.28f, 0.66f, 0.21f, 0.26f, 0f, 360f, 12),
              listOf(0.49f to 0.42f, 0.50f to 0.92f),
            ),
        ),
      'b' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              listOf(0.12f to 0.08f, 0.12f to 0.92f),
              arcPts(0.32f, 0.66f, 0.20f, 0.26f, 180f, -180f, 12),
            ),
        ),
      'c' to
        GlyphDef(
          advance = 0.56f,
          strokes = listOf(arcPts(0.32f, 0.66f, 0.21f, 0.26f, 35f, 325f, 12)),
        ),
      'd' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              arcPts(0.28f, 0.66f, 0.20f, 0.26f, 0f, 360f, 12),
              listOf(0.48f to 0.08f, 0.49f to 0.92f),
            ),
        ),
      'e' to
        GlyphDef(
          advance = 0.60f,
          strokes =
            listOf(
              listOf(0.10f to 0.65f, 0.50f to 0.64f) +
                arcPts(0.30f, 0.66f, 0.20f, 0.26f, 0f, -310f, 12)
            ),
        ),
      'f' to
        GlyphDef(
          advance = 0.48f,
          strokes =
            listOf(
              arcPts(0.36f, 0.22f, 0.13f, 0.14f, -30f, -180f, 8) +
                listOf(0.23f to 0.22f, 0.23f to 0.92f),
              listOf(0.08f to 0.44f, 0.38f to 0.43f),
            ),
        ),
      'g' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              arcPts(0.28f, 0.62f, 0.20f, 0.22f, 0f, 360f, 12),
              listOf(0.48f to 0.42f, 0.48f to 0.96f) +
                arcPts(0.30f, 0.96f, 0.18f, 0.18f, 0f, 165f, 8),
            ),
        ),
      'h' to
        GlyphDef(
          advance = 0.60f,
          strokes =
            listOf(
              listOf(0.12f to 0.08f, 0.12f to 0.92f),
              arcPts(0.31f, 0.58f, 0.19f, 0.18f, 180f, 360f, 8) +
                listOf(0.50f to 0.58f, 0.50f to 0.92f),
            ),
        ),
      'i' to
        GlyphDef(
          advance = 0.34f,
          strokes =
            listOf(
              listOf(0.17f to 0.42f, 0.17f to 0.92f),
              listOf(0.15f to 0.20f, 0.19f to 0.24f),
            ),
        ),
      'j' to
        GlyphDef(
          advance = 0.40f,
          strokes =
            listOf(
              listOf(0.26f to 0.42f, 0.26f to 0.96f) +
                arcPts(0.14f, 0.96f, 0.12f, 0.16f, 0f, 155f, 8),
              listOf(0.24f to 0.20f, 0.28f to 0.24f),
            ),
        ),
      'k' to
        GlyphDef(
          advance = 0.58f,
          strokes =
            listOf(
              listOf(0.12f to 0.08f, 0.12f to 0.92f),
              listOf(0.46f to 0.40f, 0.13f to 0.66f, 0.48f to 0.92f),
            ),
        ),
      'l' to
        GlyphDef(
          advance = 0.36f,
          strokes = listOf(listOf(0.18f to 0.08f, 0.18f to 0.92f)),
        ),
      'm' to
        GlyphDef(
          advance = 0.80f,
          strokes =
            listOf(
              listOf(0.10f to 0.40f, 0.10f to 0.92f),
              arcPts(0.25f, 0.56f, 0.15f, 0.16f, 180f, 360f, 8) +
                listOf(0.40f to 0.56f, 0.40f to 0.92f),
              arcPts(0.55f, 0.56f, 0.15f, 0.16f, 180f, 360f, 8) +
                listOf(0.70f to 0.56f, 0.70f to 0.92f),
            ),
        ),
      'n' to
        GlyphDef(
          advance = 0.60f,
          strokes =
            listOf(
              listOf(0.12f to 0.40f, 0.12f to 0.92f),
              arcPts(0.31f, 0.58f, 0.19f, 0.18f, 180f, 360f, 8) +
                listOf(0.50f to 0.58f, 0.50f to 0.92f),
            ),
        ),
      'o' to
        GlyphDef(
          advance = 0.62f,
          strokes = listOf(arcPts(0.30f, 0.66f, 0.21f, 0.26f, -90f, 270f, 14)),
        ),
      'p' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              listOf(0.12f to 0.40f, 0.12f to 1.14f),
              arcPts(0.32f, 0.64f, 0.20f, 0.24f, 180f, -180f, 12),
            ),
        ),
      'q' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              arcPts(0.28f, 0.64f, 0.20f, 0.24f, 0f, 360f, 12),
              listOf(0.48f to 0.40f, 0.48f to 1.14f),
            ),
        ),
      'r' to
        GlyphDef(
          advance = 0.48f,
          strokes =
            listOf(
              listOf(0.12f to 0.40f, 0.12f to 0.92f),
              arcPts(0.27f, 0.56f, 0.15f, 0.16f, 180f, 315f, 8),
            ),
        ),
      's' to
        GlyphDef(
          advance = 0.56f,
          strokes =
            listOf(
              arcPts(0.28f, 0.52f, 0.17f, 0.13f, -20f, -230f, 8) +
                arcPts(0.28f, 0.78f, 0.18f, 0.14f, -110f, 155f, 8)
            ),
        ),
      't' to
        GlyphDef(
          advance = 0.48f,
          strokes =
            listOf(
              listOf(0.22f to 0.14f, 0.22f to 0.86f, 0.34f to 0.92f),
              listOf(0.08f to 0.40f, 0.38f to 0.39f),
            ),
        ),
      'u' to
        GlyphDef(
          advance = 0.60f,
          strokes =
            listOf(
              listOf(0.12f to 0.40f, 0.12f to 0.74f) +
                arcPts(0.31f, 0.74f, 0.19f, 0.18f, 180f, 0f, 8) +
                listOf(0.50f to 0.74f, 0.50f to 0.40f),
              listOf(0.50f to 0.74f, 0.51f to 0.92f),
            ),
        ),
      'v' to
        GlyphDef(
          advance = 0.58f,
          strokes = listOf(listOf(0.08f to 0.40f, 0.29f to 0.92f, 0.50f to 0.40f)),
        ),
      'w' to
        GlyphDef(
          advance = 0.78f,
          strokes =
            listOf(
              listOf(0.08f to 0.40f, 0.22f to 0.92f, 0.39f to 0.52f, 0.56f to 0.92f, 0.70f to 0.40f)
            ),
        ),
      'x' to
        GlyphDef(
          advance = 0.62f,
          strokes =
            listOf(
              listOf(0.08f to 0.36f, 0.52f to 0.92f),
              listOf(0.50f to 0.36f, 0.10f to 0.92f),
            ),
        ),
      'y' to
        GlyphDef(
          advance = 0.58f,
          strokes =
            listOf(
              listOf(0.10f to 0.40f, 0.30f to 0.88f),
              listOf(0.50f to 0.40f, 0.18f to 1.14f),
            ),
        ),
      'z' to
        GlyphDef(
          advance = 0.56f,
          strokes =
            listOf(
              listOf(0.08f to 0.42f, 0.48f to 0.41f, 0.08f to 0.92f, 0.50f to 0.91f)
            ),
        ),
      ' ' to GlyphDef(advance = 0.34f, strokes = emptyList()),
    )

  /**
   * Converts [text] (e.g. `"13"`, `"0.5"`, `", x=±3"`, `", n=4"`) into real [DrawingStroke]s aligned to
   * `[anchorLeftX, anchorCenterY]` at height `expressionHeight`.
   */
  fun renderResultStrokes(
    text: String,
    anchorLeftX: Float,
    anchorCenterY: Float,
    expressionHeight: Float,
    color: Color,
    strokeWidthPx: Float,
    allocateStrokeId: () -> Long,
    allocateZOrder: () -> Long,
  ): List<DrawingStroke> {
    if (text.isBlank()) return emptyList()
    val capHeight = expressionHeight.coerceIn(8f, 600f)
    val topY = anchorCenterY - capHeight * 0.5f
    var cursorX = anchorLeftX + capHeight * 0.28f
    val result = mutableListOf<DrawingStroke>()

    text.forEachIndexed { charIndex, ch ->
      val glyph = glyphs[ch] ?: glyphs[ch.lowercaseChar()]
      if (glyph == null) {
        cursorX += capHeight * 0.38f
        return@forEachIndexed
      }
      // Subtle deterministic handwritten slant/wobble so output blends with brush ink.
      val charTilt = ((charIndex % 3) - 1) * 0.015f
      val charYOffset = ((charIndex % 5) - 2) * capHeight * 0.009f
      for (polyline in glyph.strokes) {
        if (polyline.size < 2) continue
        val pts =
          polyline.mapIndexed { ptIdx, (nx, ny) ->
            val wobbleX = sin((charIndex * 7 + ptIdx * 3).toDouble()).toFloat() * capHeight * 0.008f
            val wobbleY = cos((charIndex * 5 + ptIdx * 4).toDouble()).toFloat() * capHeight * 0.008f
            val slantX = (0.5f - ny) * capHeight * (0.045f + charTilt)
            Offset(
              x = cursorX + nx * capHeight + slantX + wobbleX,
              y = topY + ny * capHeight + charYOffset + wobbleY,
            )
          }
        result.add(
          DrawingStroke(
            id = allocateStrokeId(),
            points = pts,
            color = color,
            strokeWidthPx = strokeWidthPx,
            tool = DrawingTool.BRUSH,
            useSharpSegments = false,
            zOrder = allocateZOrder(),
          )
        )
      }
      cursorX += glyph.advance * capHeight
    }
    return result
  }
}
