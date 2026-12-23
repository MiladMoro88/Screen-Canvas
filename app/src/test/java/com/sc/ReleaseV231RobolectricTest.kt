package com.sc

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.SharedCanvasSettings
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.exportFreeCanvasSlotToPng
import com.sc.freecanvas.tonedDownCheckedLineColorArgb
import com.sc.freecanvas.writeSlotAsPdfToStream
import com.sc.overlay.OverlaySessionPlacement
import com.sc.overlay.OverlaySessionPositionMemory
import com.sc.overlay.computeBubbleSessionPlacement
import com.sc.overlay.computePillWindowBounds
import com.sc.overlay.overlayBubbleDiameterFor
import com.sc.overlay.overlaySizeSpec
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV231RobolectricTest {

  @Test
  fun `auto collapse defaults to false across drawing, free canvas, and shared settings`() {
    assertFalse(DrawingUiState().autoCollapseOverlayEnabled)
    assertFalse(FreeCanvasUiState().autoCollapseOverlayEnabled)
    val shared =
      SharedCanvasSettings(
        overlayDirection = OverlayDirection.VERTICAL,
        horizontalLeftToRight = true,
        overlaySize = OverlaySize.MEDIUM,
        overlayTransparency = OverlayTransparency.OPAQUE,
        savedBrushThicknessPx = 10f,
        paletteColors = emptyList(),
        selectedColor = Color.Black,
        savedHighlightThicknessPx = 20f,
        highlightOpacityPercent = 45,
        highlightPaletteColors = emptyList(),
        selectedHighlightColor = Color.Yellow,
        eraserThicknessPx = 24f,
        strokeEraserEnabled = false,
        shapeAutoCorrectionEnabled = true,
        alignToEightAxisEnabled = false,
      )
    assertFalse(shared.autoCollapseOverlayEnabled)
  }

  @Test
  fun `collapsed bubble diameter shrinks while staying strictly bigger than pill outer width`() {
    val oldDiameters =
      mapOf(
        OverlaySize.SMALL to 52.dp,
        OverlaySize.MEDIUM to 59.dp,
        OverlaySize.BIG to 66.dp,
      )
    OverlaySize.entries.forEach { size ->
      val spec = overlaySizeSpec(size)
      val outerPillWidth = spec.buttonSize + spec.padMinor * 2 + 4.dp
      val bubbleDiameter = overlayBubbleDiameterFor(spec)
      assertTrue(
        "Expected bubble ($bubbleDiameter) > outer pill width ($outerPillWidth) for $size",
        bubbleDiameter > outerPillWidth,
      )
      assertTrue(
        "Expected bubble ($bubbleDiameter) < old diameter (${oldDiameters[size]}) for $size",
        bubbleDiameter < oldDiameters.getValue(size),
      )
    }
  }

  @Test
  fun `checked checkbox strikethrough line opacity is boosted yet still translucent`() {
    val argb = tonedDownCheckedLineColorArgb(Color.Black.toArgb())
    val alpha = AndroidColor.alpha(argb)
    // Higher than v2.3.0's 0.56f (~143), still strictly below fully opaque 255.
    assertTrue("Expected alpha > 170, was $alpha", alpha > 170)
    assertTrue("Expected alpha < 255, was $alpha", alpha < 255)
  }

  @Test
  fun `bubble session memory preserves exact Y across orientation tilt without shifting down`() {
    val memory = OverlaySessionPositionMemory()
    val portraitUsableW = 1080
    val portraitUsableH = 2200
    val landscapeUsableW = 2200
    val landscapeUsableH = 1000
    val bubblePx = 150

    // Save an expanded pill position at a completely different Y to confirm isolation.
    memory.put(
      isLandscape = false,
      direction = OverlayDirection.VERTICAL,
      placement =
        OverlaySessionPlacement(
          xFraction = 1f,
          yFraction = 0.85f,
          anchoredRight = true,
        ),
    )

    val initialY = 640
    val placement =
      computeBubbleSessionPlacement(
        x = portraitUsableW - bubblePx,
        y = initialY,
        bubbleW = bubblePx,
        bubbleH = bubblePx,
        usableW = portraitUsableW,
        usableH = portraitUsableH,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
      )
    memory.putBubble(false, OverlayDirection.VERTICAL, placement)

    // Tilt to landscape and snap bubble there.
    memory.putBubble(
      true,
      OverlayDirection.VERTICAL,
      computeBubbleSessionPlacement(
        x = 0,
        y = 320,
        bubbleW = bubblePx,
        bubbleH = bubblePx,
        usableW = landscapeUsableW,
        usableH = landscapeUsableH,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = false,
      ),
    )

    // Tilt back to portrait: must restore portrait bubble Y (not expanded pill Y or shifted).
    val restored = memory.getBubble(false, OverlayDirection.VERTICAL)
    assertNotNull(restored)
    val bounds =
      computePillWindowBounds(
        desiredW = bubblePx,
        desiredH = bubblePx,
        usableW = portraitUsableW,
        usableH = portraitUsableH,
        currentX = 0,
        currentY = 0,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        initialPlacement = false,
        sessionPlacement = restored,
      )
    assertEquals(initialY, bounds.y)
    assertEquals(true, restored!!.anchoredRight)

    // Expanded pill slot remains intact and independent.
    val expanded = memory.get(false, OverlayDirection.VERTICAL)
    assertEquals(0.85f, expanded!!.yFraction, 0.001f)
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `cropBitmapToTopSquare outputs exact square RGB_565 bitmap anchored at top`() {
    val src = Bitmap.createBitmap(200, 320, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(src)
    val paint = Paint()
    paint.color = AndroidColor.RED
    canvas.drawRect(0f, 0f, 200f, 200f, paint)
    paint.color = AndroidColor.BLUE
    canvas.drawRect(0f, 200f, 200f, 320f, paint)

    val squared = FreeCanvasPdfBitmapCache.cropBitmapToTopSquare(src, 192)
    try {
      assertEquals(192, squared.width)
      assertEquals(192, squared.height)
      assertEquals(Bitmap.Config.RGB_565, squared.config)
      // Bottom edge of the top-square crop should still be inside the red top region, not blue.
      val bottomCenterPixel = squared.getPixel(96, 180)
      assertTrue(
        "Expected red-dominant pixel from top crop, got ${Integer.toHexString(bottomCenterPixel)}",
        AndroidColor.red(bottomCenterPixel) > 200 && AndroidColor.blue(bottomCenterPixel) < 50,
      )
    } finally {
      src.recycle()
      if (!squared.isRecycled) squared.recycle()
    }
  }

  @Test
  fun `PNG and PDF export helpers report monotonic progress up to 1f`() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    val slot =
      FreeCanvasSaveSlot(
        id = 101L,
        name = "ProgressTest",
        strokes = emptyList(),
        textItems = emptyList(),
        updatedAtMs = 1L,
      )
    val uiState = FreeCanvasUiState()

    val pdfProgress = mutableListOf<Float>()
    val pdfOut = ByteArrayOutputStream()
    writeSlotAsPdfToStream(
      outputStream = pdfOut,
      slot = slot,
      uiState = uiState,
      context = context,
      onProgress = { pdfProgress.add(it) },
    )
    assertTrue("Expected PDF bytes", pdfOut.size() > 0)
    assertTrue("Expected multiple PDF progress updates", pdfProgress.size >= 3)
    assertEquals(1f, pdfProgress.last(), 0.001f)
    for (i in 1 until pdfProgress.size) {
      assertTrue(
        "PDF progress should be monotonic: ${pdfProgress[i - 1]} -> ${pdfProgress[i]}",
        pdfProgress[i] >= pdfProgress[i - 1],
      )
    }

    val pngProgress = mutableListOf<Float>()
    exportFreeCanvasSlotToPng(
      context = context,
      slot = slot,
      uiState = uiState,
      onProgress = { pngProgress.add(it) },
    )
    assertTrue("Expected multiple PNG progress updates", pngProgress.size >= 3)
    assertEquals(1f, pngProgress.last(), 0.001f)
    for (i in 1 until pngProgress.size) {
      assertTrue(
        "PNG progress should be monotonic: ${pngProgress[i - 1]} -> ${pngProgress[i]}",
        pngProgress[i] >= pngProgress[i - 1],
      )
    }
  }
}
