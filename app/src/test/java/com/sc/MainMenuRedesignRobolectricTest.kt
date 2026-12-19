package com.sc

import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.RefinedShapeKind
import com.sc.drawing.SettingsSyncCoordinator
import com.sc.drawing.ShapeCorrector
import com.sc.drawing.drawingDataStore
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveInfoModal
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.freeCanvasDataStore
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.components.buildHighlighterStrokePath
import com.sc.ui.theme.ScreenCanvasTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainMenuRedesignRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun segPts(a: Offset, b: Offset, steps: Int): List<Offset> =
    (0..steps).map { i ->
      val t = i / steps.toFloat()
      Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    }

  private fun rotatePt(p: Offset, pivot: Offset, degrees: Float): Offset {
    val rad = degrees * (PI / 180.0)
    val dx = p.x - pivot.x
    val dy = p.y - pivot.y
    return Offset(
      (pivot.x + dx * cos(rad) - dy * sin(rad)).toFloat(),
      (pivot.y + dx * sin(rad) + dy * cos(rad)).toFloat(),
    )
  }

  @Test
  fun `main menu displays 4-card redesign with welcome, overlay preview, free canvas saves, and settings card`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val sampleSlot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Sketch 1",
        strokes = emptyList(),
        updatedAtMs = 1_000L,
      )
    val freeState =
      FreeCanvasUiState(
        saveSlots = listOf(sampleSlot),
        activeSaveSlotId = 1L,
      )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState =
            DrawingUiState(
              overlayDirection = OverlayDirection.HORIZONTAL,
              overlayTransparency = OverlayTransparency.SEMI_TRANSPARENT,
            ),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          freeCanvasUiState = freeState,
          freeCanvasRepository = freeRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Welcome Card
    composeTestRule.onNodeWithTag("welcome_card").performScrollTo().assertIsDisplayed()
    // 2. Overlay Card + adaptive preview + button + status pill
    composeTestRule.onNodeWithTag("overlay_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_screen_preview").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_preview_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("launch_overlay_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_status_pill").assertIsDisplayed()

    val previewPortrait =
      composeTestRule.onNodeWithTag("overlay_screen_preview").getUnclippedBoundsInRoot()
    val overlayBtnBounds =
      composeTestRule.onNodeWithTag("launch_overlay_button").getUnclippedBoundsInRoot()
    assertTrue(
      "Portrait overlay preview should be taller than wide ($previewPortrait)",
      (previewPortrait.bottom - previewPortrait.top) >= (previewPortrait.right - previewPortrait.left),
    )
    assertTrue(
      "Show Overlay button should overlap faded lower section of preview (btn=$overlayBtnBounds, preview=$previewPortrait)",
      overlayBtnBounds.top < previewPortrait.bottom,
    )

    // 3. Free Canvas Card + saves box + floating New pill inside box + slot card
    composeTestRule.onNodeWithTag("free_canvas_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_free_canvas_saves_box").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_free_canvas_new_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_save_slot_0").assertIsDisplayed()

    val savesBoxBounds =
      composeTestRule.onNodeWithTag("main_menu_free_canvas_saves_box").getUnclippedBoundsInRoot()
    val newBtnBounds =
      composeTestRule.onNodeWithTag("main_menu_free_canvas_new_button").getUnclippedBoundsInRoot()
    val savesBoxWidth = savesBoxBounds.right - savesBoxBounds.left
    val newBtnWidth = newBtnBounds.right - newBtnBounds.left
    assertTrue(
      "New pill should be narrower than saves box (new=$newBtnWidth, box=$savesBoxWidth)",
      newBtnWidth < savesBoxWidth,
    )
    assertTrue(
      "New pill should float inside saves box (new=$newBtnBounds, box=$savesBoxBounds)",
      newBtnBounds.top >= savesBoxBounds.top && newBtnBounds.bottom <= savesBoxBounds.bottom,
    )

    // 4. Settings Card + search pill + top-level categories
    composeTestRule.onNodeWithTag("settings_box").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_search_pill").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_group_app").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_group_overlay").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_group_free_canvas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("sync_settings_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("reset_settings_button").performScrollTo().assertIsDisplayed()
    // Gesture guide card removed in v2.2.0
    composeTestRule.onNodeWithTag("overlay_gesture_guide_header").assertDoesNotExist()
  }

  @Test
  fun `overlay screen preview adapts to landscape orientation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val baseConfig = context.resources.configuration
    val landscapeConfig =
      Configuration(baseConfig).apply {
        orientation = Configuration.ORIENTATION_LANDSCAPE
        screenWidthDp = 800
        screenHeightDp = 420
      }

    composeTestRule.setContent {
      CompositionLocalProvider(LocalConfiguration provides landscapeConfig) {
        ScreenCanvasTheme {
          ScreenCanvasScreen(
            uiState = DrawingUiState(overlayDirection = OverlayDirection.VERTICAL),
            hasOverlayPermission = true,
            onRequestOverlayPermission = {},
            onToggleOverlay = {},
            onSelectDirection = {},
            onToggleHorizontalLtr = {},
            onSelectSize = {},
            onSelectTransparency = {},
            onBrushSizeChange = {},
            onHighlightSizeChange = {},
            onHighlightOpacityChange = {},
            onUpdatePaletteColor = { _, _ -> },
            onResetPaletteColor = {},
            onUpdateHighlightPaletteColor = { _, _ -> },
            onResetHighlightPaletteColor = {},
            freeCanvasRepository = freeRepo,
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    val previewLandscape =
      composeTestRule.onNodeWithTag("overlay_screen_preview").performScrollTo().getUnclippedBoundsInRoot()
    assertTrue(
      "Landscape overlay preview should be wider than tall ($previewLandscape)",
      (previewLandscape.right - previewLandscape.left) > (previewLandscape.bottom - previewLandscape.top),
    )
  }

  @Test
  fun `settings search filters matches with breadcrumb, clears cleanly, and excludes Water Canvas`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(easterEggDiscovered = true, easterEggEnabled = true),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          freeCanvasRepository = freeRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Enhanced")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_search_results").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_result_card_app_enable_blur").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_result_breadcrumb_app_enable_blur").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_result_title_app_enable_blur").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_result_card_app_enhanced_blur").assertDoesNotExist()

    // Clear button restores regular settings groups
    composeTestRule.onNodeWithTag("settings_search_clear_button").performScrollTo()
    composeTestRule.onNodeWithTag("settings_search_clear_button").performSemanticsAction(
      androidx.compose.ui.semantics.SemanticsActions.OnClick
    )
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(450L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_app").performScrollTo().assertIsDisplayed()

    // Water Canvas settings must never appear in search results
    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Difficulty")
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(350L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_search_empty").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("settings_search_clear_button").performScrollTo()
    composeTestRule.onNodeWithTag("settings_search_clear_button").performSemanticsAction(
      androidx.compose.ui.semantics.SemanticsActions.OnClick
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Background Music")
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(350L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_search_empty").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `sync settings confirms merge into General Settings, syncs bidirectionally, keeps gestures separate, and splits without confirm`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    SettingsSyncCoordinator.bind(drawingRepo, freeRepo)

    // Give overlay and free canvas distinct shared values & distinct gestures
    drawingRepo.setAppBrushThickness(12f)
    freeRepo.setAppBrushThickness(28f)
    drawingRepo.setGestureBindings(
      drawingRepo.state.value.gestureBindings.toMutableMap().apply {
        put(GestureTrigger.THREE_FINGER_TAP, GestureAction.UNDO)
      }
    )
    freeRepo.setGestureBindings(
      freeRepo.state.value.gestureBindings.toMutableMap().apply {
        put(GestureTrigger.THREE_FINGER_TAP, GestureAction.REDO)
      }
    )

    var syncEnabled by mutableStateOf(false)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = drawingRepo.state.value.copy(syncSettingsEnabled = syncEnabled),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = drawingRepo::setOverlayDirection,
          onToggleHorizontalLtr = drawingRepo::setHorizontalLeftToRight,
          onSelectSize = drawingRepo::setOverlaySize,
          onSelectTransparency = drawingRepo::setOverlayTransparency,
          onBrushSizeChange = drawingRepo::setAppBrushThickness,
          onHighlightSizeChange = drawingRepo::setAppHighlightThickness,
          onHighlightOpacityChange = drawingRepo::setAppHighlightOpacity,
          onUpdatePaletteColor = drawingRepo::setPaletteColor,
          onResetPaletteColor = drawingRepo::resetPaletteColor,
          onUpdateHighlightPaletteColor = drawingRepo::setHighlightPaletteColor,
          onResetHighlightPaletteColor = drawingRepo::resetHighlightPaletteColor,
          onSetSyncSettingsEnabled = { enabled ->
            if (enabled) {
              SettingsSyncCoordinator.enableSyncOverridingOverlay(drawingRepo, freeRepo)
            } else {
              SettingsSyncCoordinator.disableSync(drawingRepo)
            }
            syncEnabled = enabled
          },
          freeCanvasRepository = freeRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Enabling Sync Settings opens confirmation dialog first
    composeTestRule.onNodeWithTag("sync_settings_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sync_settings_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sync_settings_confirm_yes_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue(syncEnabled)
    assertTrue(drawingRepo.state.value.syncSettingsEnabled)
    assertEquals(28f, drawingRepo.state.value.savedBrushThicknessPx, 0.01f)

    // Bidirectional live sync for shared brush size
    drawingRepo.setAppBrushThickness(19f)
    assertEquals(19f, freeRepo.state.value.savedBrushThicknessPx, 0.01f)
    freeRepo.setAppBrushThickness(34f)
    assertEquals(34f, drawingRepo.state.value.savedBrushThicknessPx, 0.01f)

    // Gestures must remain strictly separate
    assertEquals(
      GestureAction.UNDO,
      drawingRepo.state.value.gestureBindings[GestureTrigger.THREE_FINGER_TAP],
    )
    assertEquals(
      GestureAction.REDO,
      freeRepo.state.value.gestureBindings[GestureTrigger.THREE_FINGER_TAP],
    )

    // General Settings replaces separate Overlay shared groups
    composeTestRule.onNodeWithTag("settings_group_general").performScrollTo().assertIsDisplayed()

    // Turning OFF Sync Settings splits immediately without a confirmation dialog
    composeTestRule.onNodeWithTag("sync_settings_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sync_settings_confirm_dialog").assertDoesNotExist()
    assertFalse(syncEnabled)
    assertFalse(drawingRepo.state.value.syncSettingsEnabled)
    composeTestRule.onNodeWithTag("settings_group_overlay").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `enable blur and enhanced blur drawer work and migrate legacy KEY_DISABLE_BLUR`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    runBlocking {
      context.drawingDataStore.edit { prefs ->
        prefs.clear()
        prefs[booleanPreferencesKey("disable_blur")] = true
      }
    }
    try {
      val migratedRepo = DrawingRepository.createForTesting(context)
      runBlocking { migratedRepo.awaitInitialLoad() }
      assertTrue(
        "Legacy disable_blur=true must migrate cleanly to disableBlur=true",
        migratedRepo.state.value.disableBlur,
      )
      assertFalse(
        "Enhanced Blur must default to OFF",
        migratedRepo.state.value.enhancedBlurEnabled,
      )
    } finally {
      runBlocking { context.drawingDataStore.edit { it.clear() } }
    }

    var disableBlur by mutableStateOf(false)
    var enhancedBlur by mutableStateOf(false)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState =
            DrawingUiState(
              disableBlur = disableBlur,
              enhancedBlurEnabled = enhancedBlur,
            ),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          onToggleDisableBlur = { disableBlur = it },
          onToggleEnhancedBlur = { enhancedBlur = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("enable_blur_switch").performScrollTo().assertIsOn()
    composeTestRule.onNodeWithTag("enhanced_blur_container").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("enhanced_blur_switch").assertIsOff()

    composeTestRule.onNodeWithTag("enhanced_blur_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(enhancedBlur)

    // Turning OFF Enable Blur collapses Enhanced Blur drawer
    composeTestRule.onNodeWithTag("enable_blur_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(disableBlur)
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("enhanced_blur_card").assertDoesNotExist()
  }

  @Test
  fun `save info modal places Page above Export, deletes bookmark with confirm, and auto-closes on bookmark jump`() {
    var deletedBookmarkId: Long? = null
    var jumpedPage: Int? = null
    var dismissCount = 0
    val bookmarks = listOf(FreeCanvasBookmark(id = 42L, pageNumber = 3, name = "Chapter 3"))
    val slot = FreeCanvasSaveSlot(id = 1L, name = "Notes", strokes = emptyList(), updatedAtMs = 1L)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val visibleState = remember { MutableTransitionState(true) }
        FreeCanvasSaveInfoModal(
          visible = true,
          visibleState = visibleState,
          uiState = FreeCanvasUiState(saveSlots = listOf(slot), activeSaveSlotId = 1L),
          slot = slot,
          isPdfViewMode = false,
          pdfStoragePath = null,
          currentPage = 1,
          totalPages = 5,
          bookmarks = bookmarks,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = { dismissCount++ },
          onRenameSave = {},
          onExportAsImage = {},
          onExportAsPdf = {},
          onExportAsFile = {},
          onJumpToPage = { jumpedPage = it },
          onToggleBookmark = {},
          onRenameBookmark = { _, _ -> },
          onDeleteBookmark = { deletedBookmarkId = it },
          onDeleteSave = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Page group appears directly above Export group (compare unclipped root bounds without re-scrolling between reads)
    val pageBounds =
      composeTestRule.onNodeWithTag("save_info_page_number_input").getUnclippedBoundsInRoot()
    val exportBounds =
      composeTestRule.onNodeWithTag("save_info_export_image_button").getUnclippedBoundsInRoot()
    assertTrue(
      "Page section must appear above Export section (page=$pageBounds, export=$exportBounds)",
      pageBounds.bottom <= exportBounds.top,
    )

    // Delete bookmark button opens confirm dialog and invokes callback
    composeTestRule.onNodeWithTag("save_info_delete_bookmark_42").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_info_delete_bookmark_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_info_delete_bookmark_no_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedBookmarkId)

    composeTestRule.onNodeWithTag("save_info_delete_bookmark_42").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_delete_yes_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(42L, deletedBookmarkId)

    // Tapping bookmark row jumps to page AND auto-closes Save Info modal
    composeTestRule.onNodeWithTag("save_info_bookmark_item_42").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(3, jumpedPage)
    assertEquals(1, dismissCount)
  }

  @Test
  fun `shape corrector preserves elongated rectangles, keeps nearly straight lines straight, aligns shapes to 8 axes, detects arrows, and rejects noisy scribbles`() {
    // 1. Elongated hand-drawn rectangle must stay RECTANGLE (not ELLIPSE)
    val rectPts = mutableListOf<Offset>()
    rectPts += segPts(Offset(80f, 200f), Offset(520f, 205f), 14)
    rectPts += segPts(Offset(520f, 205f), Offset(516f, 290f), 8).drop(1)
    rectPts += segPts(Offset(516f, 290f), Offset(84f, 286f), 14).drop(1)
    rectPts += segPts(Offset(84f, 286f), Offset(80f, 200f), 8).drop(1)
    val rectRes = ShapeCorrector.refine(rectPts)
    assertNotNull(rectRes)
    assertEquals(
      "Elongated rectangle must refine to RECTANGLE, not ${rectRes?.kind}",
      RefinedShapeKind.RECTANGLE,
      rectRes!!.kind,
    )

    // 2. Slightly bowed nearly-straight line stays LINE (not CONIC_CURVE)
    val slightlyBowed =
      (0..20).map { i ->
        val t = i / 20f
        val x = 100f + 400f * t
        val y = 300f + sin(t * PI).toFloat() * 12f
        Offset(x, y)
      }
    val lineRes = ShapeCorrector.refine(slightlyBowed)
    assertNotNull(lineRes)
    assertEquals(
      "Slightly bowed stroke must stay LINE, not ${lineRes?.kind}",
      RefinedShapeKind.LINE,
      lineRes!!.kind,
    )

    // 3. Tilted rectangle aligns to horizontal/vertical 8-axis grid when alignToEightAxis=true
    val pivot = Offset(300f, 300f)
    val tiltedRect = mutableListOf<Offset>()
    val c1 = rotatePt(Offset(180f, 230f), pivot, 7f)
    val c2 = rotatePt(Offset(420f, 230f), pivot, 7f)
    val c3 = rotatePt(Offset(420f, 370f), pivot, 7f)
    val c4 = rotatePt(Offset(180f, 370f), pivot, 7f)
    tiltedRect += segPts(c1, c2, 10)
    tiltedRect += segPts(c2, c3, 8).drop(1)
    tiltedRect += segPts(c3, c4, 10).drop(1)
    tiltedRect += segPts(c4, c1, 8).drop(1)
    val alignedRect = ShapeCorrector.refine(tiltedRect, alignToEightAxis = true)!!
    assertEquals(RefinedShapeKind.RECTANGLE, alignedRect.kind)
    val topEdge = alignedRect.points[1] - alignedRect.points[0]
    assertTrue(
      "Aligned rectangle top edge should snap flat/vertical (dx=${topEdge.x}, dy=${topEdge.y})",
      abs(topEdge.y) < 1f || abs(topEdge.x) < 1f,
    )

    // 4. Single-stroke arrow produces 5-point shaft+chevron geometry
    val arrowPts = mutableListOf<Offset>()
    arrowPts += segPts(Offset(100f, 400f), Offset(400f, 400f), 14)
    arrowPts += segPts(Offset(400f, 400f), Offset(350f, 360f), 8).drop(1)
    arrowPts += segPts(Offset(350f, 360f), Offset(400f, 400f), 8).drop(1)
    arrowPts += segPts(Offset(400f, 400f), Offset(350f, 440f), 8).drop(1)
    val arrowRes = ShapeCorrector.refine(arrowPts)
    assertNotNull(arrowRes)
    assertEquals(RefinedShapeKind.ARROW, arrowRes!!.kind)
    assertEquals(5, arrowRes.points.size)

    // 5. Noisy random scribble is rejected instead of smoothed into a bogus curve
    val scribble =
      listOf(
        Offset(50f, 50f),
        Offset(110f, 95f),
        Offset(80f, 160f),
        Offset(190f, 120f),
        Offset(150f, 210f),
        Offset(240f, 140f),
        Offset(210f, 260f),
        Offset(310f, 190f),
      )
    val scribbleRes = ShapeCorrector.refine(scribble)
    assertEquals(null, scribbleRes)
  }

  @Test
  fun `curved highlighter stroke path builds cleanly with non-empty valid bounds`() {
    val curvePts =
      (0..24).map { i ->
        val t = i / 24f
        Offset(80f + t * 400f, 240f + sin(t * PI * 2.0).toFloat() * 90f)
      }
    val stroke =
      DrawingStroke(
        id = 77L,
        points = curvePts,
        color = Color(0x80FFEE00),
        strokeWidthPx = 42f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    val path = buildHighlighterStrokePath(stroke, strokeWidthPx = stroke.strokeWidthPx)
    val bounds = path.getBounds()
    assertFalse("Highlighter curve path must not be empty", path.isEmpty)
    assertTrue("Highlighter bounds width should span curve ($bounds)", bounds.width > 350f)
    assertTrue("Highlighter bounds height should span curve ($bounds)", bounds.height > 150f)
  }
}
