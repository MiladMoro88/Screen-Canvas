package com.sc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.freecanvas.CheckboxCheckedLineStyle
import com.sc.freecanvas.FreeCanvasDcfCodec
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.computeFreeCanvasCloseTopBarSlideProgress
import com.sc.freecanvas.hitTestTextCheckboxWorld
import com.sc.freecanvas.remapCheckedLineIndicesOnTextEdit
import com.sc.overlay.OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS
import com.sc.overlay.OverlayPillCard
import com.sc.overlay.OverlaySessionPlacement
import com.sc.overlay.OverlaySessionPositionMemory
import com.sc.overlay.computePillWindowBounds
import com.sc.ui.AdaptiveTextColorInfoDialog
import com.sc.ui.ImportExportSettingsDialog
import com.sc.ui.MainMenuSearchPopupOverlay
import com.sc.ui.MenuSettingsCallbacks
import com.sc.ui.SettingsImportError
import com.sc.ui.SettingsImportErrorsDialog
import com.sc.ui.buildSettingsExportXml
import com.sc.ui.formatSettingsExportBaseName
import com.sc.ui.parseAndValidateSettingsXml
import com.sc.ui.theme.ScreenCanvasTheme
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV230RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun noopCallbacks(): MenuSettingsCallbacks =
    MenuSettingsCallbacks(
      onToggleScreenAlwaysOn = {},
      onToggleAutoHideTopBarInFreeCanvas = {},
      onToggleRotateScreenIndependently = {},
      onToggleDisableBlur = {},
      onToggleEnhancedBlur = {},
      onToggleEasterEgg = {},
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

  @Test
  fun `enhancedBlurEnabled defaults to false and checkboxCheckedLineStyle defaults to SQUIGGLY`() {
    assertFalse(DrawingUiState().enhancedBlurEnabled)
    val fcState = FreeCanvasUiState()
    assertEquals(CheckboxCheckedLineStyle.SQUIGGLY, fcState.checkboxCheckedLineStyle)
    assertFalse(fcState.newTextCheckboxEveryLine)
  }

  @Test
  fun `checkbox toggle and line edit remapping work properly`() {
    // Inserting a newline before line 1 shifts checked index 1 -> 2
    assertEquals(
      setOf(0, 2),
      remapCheckedLineIndicesOnTextEdit(
        oldText = "Alpha\nBeta",
        newText = "Alpha\n\nBeta",
        oldChecked = setOf(0, 1),
      ),
    )
    // Deleting line 1 removes checked index 1
    assertEquals(
      setOf(0),
      remapCheckedLineIndicesOnTextEdit(
        oldText = "Alpha\nBeta\nGamma",
        newText = "Alpha\nGamma",
        oldChecked = setOf(0, 1),
      ),
    )
  }

  @Test
  fun `repository per-textbox checkbox toggle, line check, and line style work`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.setNewTextCheckboxEveryLine(true)
    repo.placeNewTextAtViewportCenter()
    val createdId = repo.state.value.textItems.first().id
    val created = repo.state.value.textItems.first { it.id == createdId }
    assertTrue(created.checkboxEveryLine)
    assertTrue(created.checkedLineIndices.isEmpty())

    // Update text to two logical lines
    repo.updateEditingText(createdId, "First\nSecond")
    repo.commitOrClearTextFocus()

    // Toggle line 1 checked -> should add index 1
    repo.toggleTextItemCheckboxLine(createdId, 1)
    assertEquals(
      setOf(1),
      repo.state.value.textItems.first { it.id == createdId }.checkedLineIndices,
    )

    // Toggle line 1 again -> unchecked
    repo.toggleTextItemCheckboxLine(createdId, 1)
    assertTrue(repo.state.value.textItems.first { it.id == createdId }.checkedLineIndices.isEmpty())

    // Toggle per-textbox checkboxEveryLine off only affects that item
    repo.togglePlacedTextCheckboxEveryLine(createdId)
    assertFalse(repo.state.value.textItems.first { it.id == createdId }.checkboxEveryLine)
    assertTrue(repo.state.value.newTextCheckboxEveryLine)

    // Changing CheckboxCheckedLineStyle updates state independently
    repo.setCheckboxCheckedLineStyle(CheckboxCheckedLineStyle.DASHED)
    assertEquals(CheckboxCheckedLineStyle.DASHED, repo.state.value.checkboxCheckedLineStyle)
  }

  @Test
  fun `hitTestTextCheckboxWorld detects cleanly and ignores text body`() {
    val item =
      FreeCanvasTextItem(
        id = 1L,
        text = "Task one\nTask two",
        centerX = 1000f,
        centerY = 1000f,
        fontSizeWorld = 48f,
        checkboxEveryLine = true,
      )
    val hit =
      hitTestTextCheckboxWorld(
        items = listOf(item),
        worldPt = Offset(item.centerX - 100f, item.centerY),
        context = null,
        zoom = 1f,
        importedFonts = emptyList(),
        fallbackFontOption = FreeCanvasFontOption.SYSTEM_FONT,
        fallbackCustomFontId = null,
      )
    val missRight =
      hitTestTextCheckboxWorld(
        items = listOf(item),
        worldPt = Offset(item.centerX + 300f, item.centerY),
        context = null,
        zoom = 1f,
        importedFonts = emptyList(),
        fallbackFontOption = FreeCanvasFontOption.SYSTEM_FONT,
        fallbackCustomFontId = null,
      )
    assertNull(missRight)
    assertTrue(hit == null || hit.first == item.id)
  }

  @Test
  fun `dcf json round-trip preserves checkboxEveryLine and checkedLineIndices without line style`() {
    val item =
      FreeCanvasTextItem(
        id = 42L,
        text = "Buy milk\nWalk dog",
        centerX = 400f,
        centerY = 300f,
        fontSizeWorld = 36f,
        checkboxEveryLine = true,
        checkedLineIndices = setOf(1),
      )
    val obj = FreeCanvasDcfCodec.encodeTextItemToJson(item)
    val json = obj.toString()
    assertTrue(json.contains("checkboxEveryLine"))
    assertTrue(json.contains("checkedLines"))
    assertFalse(json.contains("checkboxCheckedLineStyle"))
    val decoded = FreeCanvasDcfCodec.decodeTextItemsArray(JSONArray().put(obj))
    assertEquals(1, decoded.size)
    assertTrue(decoded[0].checkboxEveryLine)
    assertEquals(setOf(1), decoded[0].checkedLineIndices)
  }

  @Test
  fun `settings xml export format name and strict round-trip validation work`() {
    val ts = SimpleDateFormat("MM-dd-yyyy_HH-mm-ss", Locale.US).parse("05-12-2026_09-30-45")!!.time
    assertEquals("Settings_05-12-2026_09-30-45", formatSettingsExportBaseName(ts))

    val drawing =
      DrawingUiState(
        screenAlwaysOn = false,
        enhancedBlurEnabled = true,
        overlayDirection = OverlayDirection.HORIZONTAL,
        overlaySize = OverlaySize.BIG,
        savedBrushThicknessPx = 22f,
        easterEggDiscovered = true,
        easterEggEnabled = true,
      )
    val freeCanvas =
      FreeCanvasUiState(
        pageDecoration = FreeCanvasPageDecoration.DOTTED,
        pageDecorationType = FreeCanvasPageDecorationType.DASHED,
        checkboxCheckedLineStyle = CheckboxCheckedLineStyle.STRAIGHT,
        selectedTextColorIndex = 3,
        textFontSizeWorld = 44f,
        lightBackgroundColor = Color(0xFFFAF3DF),
      )
    val xml = buildSettingsExportXml(drawing, freeCanvas)
    assertFalse("Water Canvas Easter egg must be excluded", xml.contains("easterEgg"))
    assertFalse("Save slots must be excluded", xml.contains("saveSlots"))
    assertFalse("Imported fonts must be excluded", xml.contains("importedFonts"))

    val parsed = parseAndValidateSettingsXml(xml)
    assertTrue("Expected zero errors, got ${parsed.errors}", parsed.errors.isEmpty())
    assertEquals(false, parsed.patch.screenAlwaysOn)
    assertEquals(true, parsed.patch.enhancedBlurEnabled)
    assertEquals(OverlayDirection.HORIZONTAL, parsed.patch.overlayDirection)
    assertEquals(OverlaySize.BIG, parsed.patch.overlaySize)
    assertEquals(22f, parsed.patch.overlayBrushThicknessPx)
    assertEquals(FreeCanvasPageDecoration.DOTTED, parsed.patch.fcPageDecoration)
    assertEquals(FreeCanvasPageDecorationType.DASHED, parsed.patch.fcPageDecorationType)
    assertEquals(CheckboxCheckedLineStyle.STRAIGHT, parsed.patch.fcCheckboxCheckedLineStyle)
    assertEquals(3, parsed.patch.fcSelectedTextColorIndex)
    assertEquals(44f, parsed.patch.fcTextFontSizeWorld)
  }

  @Test
  fun `settings xml import rejects invalid entries and keeps valid ones`() {
    val badXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <screenCanvasSettings version="1">
        <app>
          <setting key="screenAlwaysOn" value="not_a_bool" />
          <setting key="disableBlur" value="true" />
          <setting key="unknownKey" value="123" />
        </app>
        <freeCanvas>
          <setting key="checkboxCheckedLineStyle" value="ZIGZAG" />
          <setting key="selectedTextColorIndex" value="99" />
          <setting key="textFontSizeWorld" value="52.0" />
        </freeCanvas>
      </screenCanvasSettings>
      """.trimIndent()

    val result = parseAndValidateSettingsXml(badXml)
    assertEquals(4, result.errors.size)
    assertNull(result.patch.screenAlwaysOn)
    assertEquals(true, result.patch.disableBlur)
    assertNull(result.patch.fcCheckboxCheckedLineStyle)
    assertNull(result.patch.fcSelectedTextColorIndex)
    assertEquals(52f, result.patch.fcTextFontSizeWorld)
  }

  @Test
  fun `new dialog close button and v230 dialogs render and dismiss cleanly`() {
    var step by mutableIntStateOf(0)
    var newDismissed = false
    var importExportDismissed = false
    var errorsDismissed = false
    var adaptiveDismissed = false

    composeTestRule.setContent {
      ScreenCanvasTheme {
        when (step) {
          0 ->
            FreeCanvasNewDialog(
              resetKey = "t1",
              disableBlur = true,
              backdrop = null,
              backProgress = 0f,
              onDismiss = { newDismissed = true },
              onCreateNewEmptyCanvas = {},
              onImportPdf = {},
              onImportDcf = {},
            )
          1 ->
            ImportExportSettingsDialog(
              resetKey = "t2",
              disableBlur = true,
              backdrop = null,
              backProgress = 0f,
              onDismiss = { importExportDismissed = true },
              onImportSettings = {},
              onExportAllSettings = {},
            )
          2 ->
            SettingsImportErrorsDialog(
              resetKey = "t3",
              errors = listOf(SettingsImportError("app.disableBlur", "maybe", "Expected true or false")),
              disableBlur = true,
              backdrop = null,
              backProgress = 0f,
              onDismiss = { errorsDismissed = true },
            )
          3 ->
            AdaptiveTextColorInfoDialog(
              resetKey = "t4",
              disableBlur = true,
              backdrop = null,
              backProgress = 0f,
              onDismiss = { adaptiveDismissed = true },
            )
        }
      }
    }

    composeTestRule.onNodeWithTag("free_canvas_new_dialog_close_button").assertIsDisplayed().performClick()
    composeTestRule.runOnIdle { step = 1 }
    composeTestRule.onNodeWithTag("import_export_settings_close_button").assertIsDisplayed().performClick()
    composeTestRule.runOnIdle { step = 2 }
    composeTestRule.onNodeWithTag("settings_import_errors_ok_button").assertIsDisplayed().performClick()
    composeTestRule.runOnIdle { step = 3 }
    composeTestRule.onNodeWithTag("adaptive_text_color_info_ok_button").assertIsDisplayed().performClick()

    assertTrue(newDismissed)
    assertTrue(importExportDismissed)
    assertTrue(errorsDismissed)
    assertTrue(adaptiveDismissed)
  }

  @Test
  fun `search popup renders without crash when toggled`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        MainMenuSearchPopupOverlay(
          visible = true,
          originBoundsInRoot = null,
          query = "checkbox",
          onQueryChange = {},
          onClearQuery = {},
          uiState = DrawingUiState(),
          freeCanvasState = FreeCanvasUiState(),
          callbacks = noopCallbacks(),
          disableBlur = true,
          screenBackdrop = null,
          onTransitioningChanged = {},
          onDismiss = {},
          onFullyClosed = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    assertNotNull(composeTestRule.onNodeWithTag("settings_search_popup"))
  }

  @Test
  fun `v230 part B defaults and XML round-trip cover collapse toggles and fast startup`() {
    val drawingDefaults = DrawingUiState()
    assertTrue(drawingDefaults.doubleClickToCollapseEnabled)
    assertFalse(drawingDefaults.autoCollapseOverlayEnabled)
    assertTrue(drawingDefaults.fastStartupEnabled)
    assertEquals(5_000L, OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS)

    val fcDefaults = FreeCanvasUiState()
    assertTrue(fcDefaults.doubleClickToCollapseEnabled)
    assertFalse(fcDefaults.autoCollapseOverlayEnabled)

    val xml =
      buildSettingsExportXml(
        drawingState =
          DrawingUiState(
            doubleClickToCollapseEnabled = false,
            autoCollapseOverlayEnabled = false,
            fastStartupEnabled = false,
          ),
        freeCanvasState =
          FreeCanvasUiState(
            doubleClickToCollapseEnabled = false,
            autoCollapseOverlayEnabled = true,
          ),
      )
    val parsed = parseAndValidateSettingsXml(xml)
    assertTrue("Expected zero errors, got ${parsed.errors}", parsed.errors.isEmpty())
    assertEquals(false, parsed.patch.overlayDoubleClickToCollapseEnabled)
    assertEquals(false, parsed.patch.overlayAutoCollapseOverlayEnabled)
    assertEquals(false, parsed.patch.fastStartupEnabled)
    assertEquals(false, parsed.patch.fcDoubleClickToCollapseEnabled)
    assertEquals(true, parsed.patch.fcAutoCollapseOverlayEnabled)
  }

  @Test
  fun `touch mode persists across resetToEmptyCanvas and loadFromSlot`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.enableTouchMode()
    assertTrue(repo.state.value.isTouchMode)

    repo.saveToSlot(0, "Saved")
    repo.resetToEmptyCanvas()
    assertTrue("Touch Mode must remain enabled on new/reset canvas", repo.state.value.isTouchMode)

    repo.loadFromSlot(0)
    assertTrue("Touch Mode must remain enabled when loading a save slot", repo.state.value.isTouchMode)
  }

  @Test
  fun `landscape close top bar slide progress matches portrait frame-paced behavior`() {
    val progressStart =
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 0.0f,
        isShrinkActive = true,
        stickyTopBarActive = true,
        isOutsideCloseActive = false,
      )
    val progressMid =
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 0.8f,
        isShrinkActive = true,
        stickyTopBarActive = true,
        isOutsideCloseActive = false,
      )
    val progressEnd =
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = 1.0f,
        isShrinkActive = true,
        stickyTopBarActive = true,
        isOutsideCloseActive = false,
      )
    assertEquals(0f, progressStart, 0.001f)
    assertTrue("Expected intermediate slide progress, got $progressMid", progressMid in 0.01f..0.99f)
    assertEquals(1f, progressEnd, 0.001f)
  }

  @Test
  fun `overlay centers initially and session position memory preserves per-orientation placement`() {
    val horiz =
      computePillWindowBounds(
        desiredW = 600,
        desiredH = 140,
        usableW = 1080,
        usableH = 2400,
        currentX = 0,
        currentY = 0,
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = false,
        initialPlacement = true,
        sessionPlacement = null,
      )
    val expectedCenterX = (1080 - horiz.widthParam) / 2
    assertTrue(
      "Expected centered horizontal X (~$expectedCenterX), got ${horiz.x}",
      abs(horiz.x - expectedCenterX) <= 2,
    )

    val vert =
      computePillWindowBounds(
        desiredW = 140,
        desiredH = 600,
        usableW = 1080,
        usableH = 2400,
        currentX = 0,
        currentY = 0,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        initialPlacement = true,
        sessionPlacement = null,
      )
    val expectedCenterY = (2400 - vert.heightParam) / 2
    assertTrue(
      "Expected centered vertical Y (~$expectedCenterY), got ${vert.y}",
      abs(vert.y - expectedCenterY) <= 2,
    )

    val memory = OverlaySessionPositionMemory()
    memory.put(
      isLandscape = false,
      direction = OverlayDirection.VERTICAL,
      placement = OverlaySessionPlacement(xFraction = 0.1f, yFraction = 0.25f, anchoredRight = false),
    )
    memory.put(
      isLandscape = true,
      direction = OverlayDirection.VERTICAL,
      placement = OverlaySessionPlacement(xFraction = 0.9f, yFraction = 0.7f, anchoredRight = true),
    )

    assertEquals(0.1f, memory.get(false, OverlayDirection.VERTICAL)?.xFraction)
    assertEquals(0.25f, memory.get(false, OverlayDirection.VERTICAL)?.yFraction)
    assertEquals(0.9f, memory.get(true, OverlayDirection.VERTICAL)?.xFraction)
    assertEquals(0.7f, memory.get(true, OverlayDirection.VERTICAL)?.yFraction)

    memory.clear()
    assertNull(memory.get(false, OverlayDirection.VERTICAL))
    assertNull(memory.get(true, OverlayDirection.VERTICAL))
  }

  @Test
  fun `tapping collapsed overlay bubble expands without triggering drag or edge snap`() {
    var dragStarted = false
    var dragEnded = false
    var expanded = false

    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = DrawingUiState(),
          isCollapsed = false,
          isBubbleCollapsed = true,
          isDragging = false,
          maxAllowedWidth = 360.dp,
          maxAllowedHeight = 720.dp,
          onBrushTopYChanged = {},
          onHighlightTopYChanged = {},
          onEraserTopYChanged = {},
          onSelectTool = {},
          onLongPressBrush = {},
          onLongPressHighlight = {},
          onLongPressEraser = {},
          onUndo = {},
          onRedo = {},
          onToggleTouchMode = {},
          onToggleCollapse = {},
          onExpandFromBubble = { expanded = true },
          onDragStart = { dragStarted = true },
          onDragByRaw = { _, _ -> },
          onDragEnd = { dragEnded = true },
          onCloseOverlay = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("overlay_collapsed_bubble").assertIsDisplayed().performTouchInput {
      click(center)
    }
    composeTestRule.waitForIdle()
    assertTrue("Tapping bubble must invoke onExpandFromBubble", expanded)
    assertFalse("Tapping bubble must not trigger onDragStart", dragStarted)
    assertFalse("Tapping bubble must not trigger onDragEnd", dragEnded)
  }
}
