package com.sc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sc.drawing.DrawingUiState
import com.sc.freecanvas.FreeCanvasPdfDocument
import com.sc.freecanvas.FreeCanvasPdfPage
import com.sc.freecanvas.FreeCanvasPdfScrollbar
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.MenuSettingsCallbacks
import com.sc.ui.applyValidatedSettingsImport
import com.sc.ui.buildSettingsExportXml
import com.sc.ui.parseAndValidateSettingsXml
import com.sc.watercanvas.WaterCanvasDifficulty
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV252RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  private fun noopCallbacks(
    onToggleEasterEgg: (Boolean) -> Unit = {},
  ) = MenuSettingsCallbacks(
    onToggleScreenAlwaysOn = {},
    onToggleAutoHideTopBarInFreeCanvas = {},
    onToggleRotateScreenIndependently = {},
    onToggleDisableBlur = {},
    onToggleEnhancedBlur = {},
    onToggleEasterEgg = onToggleEasterEgg,
    onSelectOverlayDirection = {},
    onToggleOverlayHorizontalLtr = {},
    onSelectOverlaySize = {},
    onSelectOverlayTransparency = {},
    onOverlayBrushSizeChange = {},
    onOverlayHighlightSizeChange = {},
    onOverlayHighlightOpacityChange = {},
    onOverlayEraserSizeChange = {},
    onToggleOverlayStrokeEraser = {},
    onToggleOverlayShapeAutoCorrection = {},
    onToggleOverlayAlignToEightAxis = {},
    onOpenOverlayGestures = {},
    onSelectFreeCanvasBg = {},
    onOpenFreeCanvasBgPicker = {},
    onSelectFreeCanvasPageDecoration = {},
    onSelectFreeCanvasPageDecorationType = {},
    onSelectFreeCanvasDirection = {},
    onToggleFreeCanvasHorizontalLtr = {},
    onSelectFreeCanvasSize = {},
    onSelectFreeCanvasTransparency = {},
    onFreeCanvasBrushSizeChange = {},
    onFreeCanvasHighlightSizeChange = {},
    onFreeCanvasHighlightOpacityChange = {},
    onFreeCanvasTextSizeChange = {},
    onSelectFreeCanvasFont = { _, _ -> },
    onImportFontClick = {},
    onRequestDeleteFont = {},
    onFreeCanvasEraserSizeChange = {},
    onToggleFreeCanvasStrokeEraser = {},
    onToggleAutoSave = {},
    onToggleAutoSaveManualOnly = {},
    onToggleSaveViewpointLocation = {},
    onTogglePreserveCanvasBg = {},
    onBrowseExportLocation = {},
    onResetExportLocation = {},
    onOpenFreeCanvasGestures = {},
    onToggleFreeCanvasShapeAutoCorrection = {},
    onToggleFreeCanvasAlignToEightAxis = {},
    onToggleRelativeSizeScaling = {},
    onOpenPalettePicker = {},
    onToggleSyncSettings = {},
  )

  private fun samplePdfDoc(): FreeCanvasPdfDocument =
    FreeCanvasPdfDocument(
      pdfFileId = "test-doc",
      pages =
        listOf(
          FreeCanvasPdfPage(pageIndex = 0, left = 0f, top = 0f, width = 600f, height = 900f),
          FreeCanvasPdfPage(pageIndex = 1, left = 0f, top = 924f, width = 600f, height = 900f),
          FreeCanvasPdfPage(pageIndex = 2, left = 0f, top = 1848f, width = 600f, height = 900f),
        ),
      pageGap = 24f,
      totalWidth = 600f,
      totalHeight = 2748f,
    )

  @Test
  fun settingsXmlExportsAndRestoresWaterCanvasStateAndProgress() {
    val drawingState =
      DrawingUiState(
        easterEggDiscovered = true,
        easterEggEnabled = false,
      )
    val waterState =
      WaterCanvasUiState(
        levelNumber = 42,
        score = 13_750,
        levelSeed = -9876543210123L,
        difficulty = WaterCanvasDifficulty.EXTREME,
        introSeen = true,
      )

    val xml =
      buildSettingsExportXml(
        drawingState = drawingState,
        freeCanvasState = FreeCanvasUiState(),
        waterCanvasState = waterState,
      )

    assertTrue(xml.contains("<waterCanvas>"))
    assertTrue(xml.contains("key=\"discovered\" value=\"true\""))
    assertTrue(xml.contains("key=\"enabled\" value=\"false\""))
    assertTrue(xml.contains("key=\"levelNumber\" value=\"42\""))
    assertTrue(xml.contains("key=\"score\" value=\"13750\""))
    assertTrue(xml.contains("key=\"levelSeed\" value=\"-9876543210123\""))
    assertTrue(xml.contains("key=\"difficulty\" value=\"EXTREME\""))
    assertTrue(xml.contains("key=\"introSeen\" value=\"true\""))

    val parsed = parseAndValidateSettingsXml(xml)
    assertTrue("Expected zero validation errors, got: ${parsed.errors}", parsed.errors.isEmpty())
    assertEquals(true, parsed.patch.waterCanvasDiscovered)
    assertEquals(false, parsed.patch.waterCanvasEnabled)
    assertEquals(42, parsed.patch.waterCanvasLevelNumber)
    assertEquals(13_750, parsed.patch.waterCanvasScore)
    assertEquals(-9876543210123L, parsed.patch.waterCanvasLevelSeed)
    assertEquals(WaterCanvasDifficulty.EXTREME, parsed.patch.waterCanvasDifficulty)
    assertEquals(true, parsed.patch.waterCanvasIntroSeen)

    var capturedDiscovered: Boolean? = null
    var capturedEnabled: Boolean? = null
    val fcRepo = FreeCanvasRepository.createForTesting()
    val waterRepo = WaterCanvasRepository.createForTesting()

    applyValidatedSettingsImport(
      result = parsed,
      callbacks = noopCallbacks(),
      onSetSyncSettingsEnabled = {},
      onSelectOverlayColor = {},
      onSelectOverlayHighlightColor = {},
      onUpdateOverlayPaletteColor = { _, _ -> },
      onUpdateOverlayHighlightPaletteColor = { _, _ -> },
      onSaveOverlayGestureBindings = {},
      currentOverlayGestures = emptyMap(),
      freeCanvasRepo = fcRepo,
      waterCanvasRepo = waterRepo,
      onSetEasterEggState = { d, e ->
        capturedDiscovered = d
        capturedEnabled = e
      },
    )

    assertEquals(true, capturedDiscovered)
    assertEquals(false, capturedEnabled)
    assertEquals(42, waterRepo.state.value.levelNumber)
    assertEquals(13_750, waterRepo.state.value.score)
    assertEquals(-9876543210123L, waterRepo.state.value.levelSeed)
    assertEquals(WaterCanvasDifficulty.EXTREME, waterRepo.state.value.difficulty)
    assertTrue(waterRepo.state.value.introSeen)
    assertEquals(42, waterRepo.state.value.level.levelNumber)
  }

  @Test
  fun legacySettingsXmlWithoutWaterCanvasImportsCleanlyAndPreservesProgress() {
    val legacyXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <screenCanvasSettings version="1">
        <app>
          <setting key="screenAlwaysOn" value="true" />
        </app>
      </screenCanvasSettings>
      """.trimIndent()

    val parsed = parseAndValidateSettingsXml(legacyXml)
    assertTrue(parsed.errors.isEmpty())
    assertNull(parsed.patch.waterCanvasDiscovered)
    assertNull(parsed.patch.waterCanvasEnabled)
    assertNull(parsed.patch.waterCanvasLevelNumber)

    val waterRepo = WaterCanvasRepository.createForTesting()
    waterRepo.applyImportedState(
      levelNumber = 19,
      score = 4200,
      levelSeed = 777L,
      difficulty = WaterCanvasDifficulty.HARD,
      introSeen = true,
    )
    var easterEggSetterCalled = false

    applyValidatedSettingsImport(
      result = parsed,
      callbacks = noopCallbacks(),
      onSetSyncSettingsEnabled = {},
      onSelectOverlayColor = {},
      onSelectOverlayHighlightColor = {},
      onUpdateOverlayPaletteColor = { _, _ -> },
      onUpdateOverlayHighlightPaletteColor = { _, _ -> },
      onSaveOverlayGestureBindings = {},
      currentOverlayGestures = emptyMap(),
      freeCanvasRepo = FreeCanvasRepository.createForTesting(),
      waterCanvasRepo = waterRepo,
      onSetEasterEggState = { _, _ -> easterEggSetterCalled = true },
    )

    assertFalse(easterEggSetterCalled)
    assertEquals(19, waterRepo.state.value.levelNumber)
    assertEquals(4200, waterRepo.state.value.score)
    assertEquals(777L, waterRepo.state.value.levelSeed)
    assertEquals(WaterCanvasDifficulty.HARD, waterRepo.state.value.difficulty)
    assertTrue(waterRepo.state.value.introSeen)
  }

  @Test
  fun invalidWaterCanvasXmlValuesAreRejected() {
    val badXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <screenCanvasSettings version="1">
        <waterCanvas>
          <setting key="enabled" value="maybe" />
          <setting key="levelNumber" value="0" />
          <setting key="score" value="-5" />
          <setting key="levelSeed" value="not_a_long" />
          <setting key="difficulty" value="SUPER_HARD" />
        </waterCanvas>
      </screenCanvasSettings>
      """.trimIndent()

    val parsed = parseAndValidateSettingsXml(badXml)
    assertEquals(5, parsed.errors.size)
    assertEquals(0, parsed.appliedCount)
  }

  @Test
  fun pdfScrollbarStaysPinnedToLeftEdgeInRtlPortrait() {
    val doc = samplePdfDoc()
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
          Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
            val density = LocalDensity.current
            val vp = with(density) { IntSize(400.dp.roundToPx(), 800.dp.roundToPx()) }
            FreeCanvasPdfScrollbar(
              pdfDocument = doc,
              panOffset = Offset.Zero,
              zoom = 1f,
              viewportSize = vp,
              viewportCentered = true,
              panZoomRevision = 1L,
              topBarBottomPx = with(density) { 56.dp.roundToPx() },
              topBarLeftPx = 0,
              canvasBackgroundColor = Color.White,
              minZoom = 0.25f,
              maxZoom = 8f,
              onGrabStart = {},
              onScrollFractionChange = {},
            )
          }
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.mainClock.advanceTimeBy(120)

    val touchBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_touch_area").getUnclippedBoundsInRoot()
    val thumbBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_thumb").getUnclippedBoundsInRoot()
    val bubbleBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_page_bubble").getUnclippedBoundsInRoot()

    // In portrait RTL, touch area starts at 2.dp and thumb starts at 2.dp + 4.dp = 6.dp
    assertEquals(2f, touchBounds.left.value, 1.5f)
    assertEquals(6f, thumbBounds.left.value, 1.5f)
    assertTrue(
      "Expected page bubble (${bubbleBounds.left}) to sit to the right of the thumb (${thumbBounds.right})",
      bubbleBounds.left > thumbBounds.right,
    )
  }

  @Test
  fun pdfScrollbarStaysPinnedBesideLeftTopBarInRtlLandscape() {
    val doc = samplePdfDoc()
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
          Box(modifier = Modifier.size(width = 800.dp, height = 400.dp)) {
            val density = LocalDensity.current
            val vp = with(density) { IntSize(800.dp.roundToPx(), 400.dp.roundToPx()) }
            FreeCanvasPdfScrollbar(
              pdfDocument = doc,
              panOffset = Offset.Zero,
              zoom = 1f,
              viewportSize = vp,
              viewportCentered = true,
              panZoomRevision = 1L,
              topBarBottomPx = 0,
              topBarLeftPx = with(density) { 64.dp.roundToPx() },
              canvasBackgroundColor = Color.White,
              minZoom = 0.25f,
              maxZoom = 8f,
              onGrabStart = {},
              onScrollFractionChange = {},
            )
          }
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.mainClock.advanceTimeBy(120)

    val touchBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_touch_area").getUnclippedBoundsInRoot()
    val thumbBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_thumb").getUnclippedBoundsInRoot()
    val bubbleBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_page_bubble").getUnclippedBoundsInRoot()

    // In landscape RTL, touch area starts right beside the 64.dp left top bar (+2.dp = 66.dp), thumb at 70.dp
    assertEquals(66f, touchBounds.left.value, 1.5f)
    assertEquals(70f, thumbBounds.left.value, 1.5f)
    assertTrue(
      "Expected page bubble (${bubbleBounds.left}) to sit to the right of the thumb (${thumbBounds.right})",
      bubbleBounds.left > thumbBounds.right,
    )
  }
}
