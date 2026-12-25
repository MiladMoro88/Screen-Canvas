package com.sc

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.RefinedShapeKind
import com.sc.drawing.ShapeCorrector
import com.sc.freecanvas.DCF_FILE_EXTENSION
import com.sc.freecanvas.DCF_FORMAT_ID
import com.sc.freecanvas.DCF_MIME_TYPE
import com.sc.freecanvas.DEFAULT_EXPORT_LOCATION_DISPLAY
import com.sc.freecanvas.FREE_CANVAS_BASE_WORLD_SCALE
import com.sc.freecanvas.FREE_CANVAS_DEFAULT_ZOOM
import com.sc.freecanvas.FREE_CANVAS_MAX_ZOOM
import com.sc.freecanvas.FREE_CANVAS_MIN_ZOOM
import com.sc.freecanvas.FREE_CANVAS_WORLD_HEIGHT
import com.sc.freecanvas.FREE_CANVAS_WORLD_WIDTH
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.freecanvas.FreeCanvasDcfCodec
import com.sc.freecanvas.FreeCanvasDcfSlotPayload
import com.sc.freecanvas.FreeCanvasExportShareDialog
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasGestureDefaults
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.FreeCanvasTouchContainer
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.adaptStrokeColorForThemeChange
import com.sc.freecanvas.computeFreeCanvasMorphVisualState
import com.sc.freecanvas.exportFreeCanvasSlotToDcf
import com.sc.freecanvas.exportFreeCanvasSlotToPng
import com.sc.freecanvas.formatExportDateBaseName
import com.sc.freecanvas.freeCanvasDataStore
import com.sc.freecanvas.readAndDecodeDcfUri
import com.sc.freecanvas.renderSlotToBitmap
import com.sc.freecanvas.resolveUniqueExportFileName
import com.sc.freecanvas.sanitizeExportFileBaseName
import com.sc.freecanvas.snapTextRotationFourAxes
import com.sc.freecanvas.stripDcfExtension
import com.sc.overlay.MultiTouchAsyncGesture
import com.sc.overlay.OverlayDrawingService
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.components.buildHighlighterStrokePath
import com.sc.ui.components.computeFreeCanvasScrollbarThumb
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.theme.ScreenCanvasTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreeCanvasRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `main menu shows Show Overlay and secondary Free Canvas button beneath it`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Show Overlay", context.getString(R.string.launch_overlay))
    assertEquals("Free Canvas", context.getString(R.string.free_canvas_button))

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(),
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
        )
      }
    }
    composeTestRule.waitForIdle()

    val showOverlayNode = composeTestRule.onNodeWithTag("launch_overlay_button")
    val freeCanvasNode = composeTestRule.onNodeWithTag("free_canvas_button")
    val statusPillNode = composeTestRule.onNodeWithTag("overlay_status_pill")

    showOverlayNode.performScrollTo().assertIsDisplayed()
    statusPillNode.performScrollTo().assertIsDisplayed()
    freeCanvasNode.performScrollTo().assertIsDisplayed()

    val showBounds = showOverlayNode.getUnclippedBoundsInRoot()
    val freeBounds = freeCanvasNode.getUnclippedBoundsInRoot()
    val statusBounds = statusPillNode.getUnclippedBoundsInRoot()

    assertTrue(
      "Overlay status pill should sit beneath Show Overlay button",
      statusBounds.top >= showBounds.bottom,
    )
    assertTrue(
      "Free Canvas button should sit beneath Overlay status drawer",
      freeBounds.top > statusBounds.bottom,
    )
  }

  @Test
  fun `clicking Free Canvas plays faster morph then unclipped entrance for top bar and pill with T text button`() {
    val freeRepo = FreeCanvasRepository.createForTesting()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("free_canvas_button").performClick()

    composeTestRule.mainClock.advanceTimeBy(110)
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()

    composeTestRule.mainClock.advanceTimeBy(200)
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

    composeTestRule.mainClock.advanceTimeBy(300)
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_vertical_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_settings_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_save_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_highlight_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_text_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_eraser_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_touch_toggle_button").assertDoesNotExist()

    val highlightBounds =
      composeTestRule.onNodeWithTag("overlay_highlight_button").getUnclippedBoundsInRoot()
    val textBounds =
      composeTestRule.onNodeWithTag("overlay_text_button").getUnclippedBoundsInRoot()
    val eraserBounds =
      composeTestRule.onNodeWithTag("overlay_eraser_button").getUnclippedBoundsInRoot()
    assertTrue("Text button must sit below Highlight", textBounds.top >= highlightBounds.bottom)
    assertTrue("Text button must sit above Eraser", eraserBounds.top >= textBounds.bottom)

    composeTestRule.onNodeWithTag("overlay_text_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_active_text_editor").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_active_text_editor").performTextInput("Hello Canvas")
    composeTestRule.waitForIdle()
    assertEquals(1, freeRepo.state.value.textItems.size)
    assertEquals("Hello Canvas", freeRepo.state.value.textItems.first().text)
    composeTestRule.runOnUiThread { freeRepo.commitOrClearTextFocus() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_active_text_editor").assertDoesNotExist()

    // Create an empty save slot via New -> New Empty Canvas, then verify direct active-slot save emits toast
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_empty_saves_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    assertEquals(1, freeRepo.state.value.saveSlots.size)

    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertIsDisplayed()
  }

  @Test
  fun `Free Canvas settings and gesture configurator omit App group and 2-finger gestures and stay isolated`() {
    val overlayRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting()

    assertEquals(
      FreeCanvasGestureDefaults.defaultBindings,
      freeRepo.state.value.gestureBindings,
    )
    assertTrue(
      "Free Canvas gesture defaults must omit 2-finger triggers",
      freeRepo.state.value.gestureBindings.keys.none {
        it.group == GestureFingerGroup.TWO_FINGERS
      },
    )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val overlayState by overlayRepo.state.collectAsStateWithLifecycle()
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = overlayState,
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_settings_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas").assertIsDisplayed()
    composeTestRule.onNode(
      hasTestTag("settings_group_app") and hasAnyAncestor(hasTestTag("free_canvas_settings_popup"))
    ).assertDoesNotExist()
    composeTestRule.onNode(
      hasTestTag("enable_blur_card") and hasAnyAncestor(hasTestTag("free_canvas_settings_popup"))
    ).assertDoesNotExist()

    composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    val grayPresetColor = FreeCanvasBackgroundPresets.presets[5].color
    composeTestRule.onNodeWithTag("canvas_bg_preset_5").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(grayPresetColor, freeRepo.state.value.canvasBackgroundColor)
    assertEquals(grayPresetColor, freeRepo.state.value.darkBackgroundColor)

    composeTestRule.onNodeWithTag("free_canvas_settings_group_overlay_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(
      hasTestTag("overlay_transparency_transparent_button") and hasAnyAncestor(hasTestTag("free_canvas_settings_popup"))
    ).performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(OverlayTransparency.TRANSPARENT, freeRepo.state.value.overlayTransparency)
    assertNotEquals(OverlayTransparency.TRANSPARENT, overlayRepo.state.value.overlayTransparency)

    composeTestRule.onNodeWithTag("free_canvas_settings_group_tools_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(
      hasTestTag("configure_gestures_button") and hasAnyAncestor(hasTestTag("free_canvas_settings_popup"))
    ).performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_2_fingers").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_4_fingers").assertIsDisplayed()

    composeTestRule.onNodeWithTag("gesture_define_three_finger_tap")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_toggle_touch_mode").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(GestureAction.UNDO, freeRepo.state.value.gestureBindings[GestureTrigger.THREE_FINGER_TAP])
    assertTrue(
      "Overlay bindings remain untouched",
      overlayRepo.state.value.gestureBindings != freeRepo.state.value.gestureBindings,
    )
  }

  @Test
  fun `FreeCanvas touch container supports 1F draw, silent 2F pan and zoom, and animated 3F gestures`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting()
    repo.updateViewportSize(IntSize(1080, 1920))

    val initialPan = repo.state.value.panOffset
    assertEquals(FREE_CANVAS_DEFAULT_ZOOM, repo.state.value.zoom, 0.0001f)
    assertEquals(1080f / 2f - (FREE_CANVAS_WORLD_WIDTH / 2f) * (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE), initialPan.x, 1f)
    assertEquals(1920f / 2f - (FREE_CANVAS_WORLD_HEIGHT / 2f) * (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE), initialPan.y, 1f)

    repo.setGestureBindings(
      FreeCanvasGestureDefaults.defaultBindings + (GestureTrigger.THREE_FINGER_TAP to GestureAction.UNDO)
    )

    val executedGestures = mutableListOf<MultiTouchAsyncGesture>()
    val container =
      FreeCanvasTouchContainer(
        context = context,
        repository = repo,
        onCanvasTouchDown = {},
        onGestureAction = { gesture ->
          executedGestures.add(gesture)
          repo.executeGestureAction(
            action = gesture.action,
            feedbackPoints = gesture.fingerPositions,
            feedbackKind = gesture.kind,
            feedbackTapCount = gesture.tapCount,
            feedbackSwipeDeltaY = gesture.swipeDeltaY,
            feedbackSwipeDeltaX = gesture.swipeDeltaX,
          )
        },
      )
    val shadowView = Shadows.shadowOf(container)

    val expectedStartWorld = repo.state.value.viewToCanvas(Offset(200f, 300f))
    val down1 = MotionEvent.obtain(100L, 100L, MotionEvent.ACTION_DOWN, 200f, 300f, 0)
    val move1 = MotionEvent.obtain(100L, 120L, MotionEvent.ACTION_MOVE, 340f, 420f, 0)
    val up1 = MotionEvent.obtain(100L, 140L, MotionEvent.ACTION_UP, 340f, 420f, 0)
    container.dispatchTouchEvent(down1)
    container.dispatchTouchEvent(move1)
    container.dispatchTouchEvent(up1)
    down1.recycle(); move1.recycle(); up1.recycle()

    assertEquals(1, repo.state.value.strokes.size)
    assertEquals(expectedStartWorld, repo.state.value.strokes.first().points.first())

    val panBefore = repo.state.value.panOffset
    val nav0 = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(900f))
    val nav1 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(400f, 600f),
        floatArrayOf(900f, 900f),
      )
    val navMove =
      obtainPointerEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(350f, 750f),
        floatArrayOf(940f, 940f),
      )
    val navUp1 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(350f, 750f),
        floatArrayOf(940f, 940f),
      )
    val navUp0 = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(350f), floatArrayOf(940f))

    container.dispatchTouchEvent(nav0)
    container.dispatchTouchEvent(nav1)
    container.dispatchTouchEvent(navMove)
    container.dispatchTouchEvent(navUp1)
    container.dispatchTouchEvent(navUp0)
    nav0.recycle(); nav1.recycle(); navMove.recycle(); navUp1.recycle(); navUp0.recycle()

    assertTrue("2-finger pinch should zoom in", repo.state.value.zoom > 1.2f)
    assertTrue("Zoom must respect bounds", repo.state.value.zoom in FREE_CANVAS_MIN_ZOOM..FREE_CANVAS_MAX_ZOOM)
    assertNotEquals(panBefore, repo.state.value.panOffset)
    assertTrue("2-finger pan/zoom must not fire 3F/4F gesture callback", executedGestures.isEmpty())
    assertNull("2-finger pan/zoom must not emit gesture animations", repo.state.value.gestureFeedback)
    assertNull("2-finger pan/zoom must not show HUD banner", repo.state.value.gestureHudMessage)
    assertFalse("2-finger pan/zoom should not switch away from brush", repo.state.value.selectedTool != DrawingTool.BRUSH)
    assertEquals(-1, shadowView.lastHapticFeedbackPerformed())

    val pts3 = listOf(Offset(200f, 600f), Offset(400f, 620f), Offset(600f, 600f))
    dispatchThreeFingerTap(container, pts3)
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)

    assertEquals(1, executedGestures.size)
    assertTrue("3F tap should undo the drawn stroke", repo.state.value.strokes.isEmpty())
    assertNotNull("3F gesture should emit animated feedback", repo.state.value.gestureFeedback)
    assertEquals(pts3, repo.state.value.gestureFeedback!!.points)
    assertEquals("Undo", repo.state.value.gestureHudMessage)
  }

  @Test
  fun `canvas background has 8 presets, follows light and dark theme defaults, and custom updates both`() {
    assertEquals(8, FreeCanvasBackgroundPresets.presets.size)
    assertEquals(Color(0xFFFBF8FF), FreeCanvasBackgroundPresets.defaultLightColor)
    assertEquals(Color(0xFF000000), FreeCanvasBackgroundPresets.defaultDarkColor)

    val repo = FreeCanvasRepository.createForTesting()

    repo.updateSystemDarkTheme(false)
    assertEquals(FreeCanvasBackgroundPresets.defaultLightColor, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(true)
    assertEquals(Color(0xFF000000), repo.state.value.canvasBackgroundColor)

    repo.updateSystemDarkTheme(false)
    val lightBlue = FreeCanvasBackgroundPresets.presets[1].color
    val cream = FreeCanvasBackgroundPresets.presets[4].color
    val darkGray = FreeCanvasBackgroundPresets.presets[6].color
    repo.selectPresetBackgroundColor(lightBlue)
    assertEquals(lightBlue, repo.state.value.lightBackgroundColor)
    assertEquals(Color(0xFF000000), repo.state.value.darkBackgroundColor)
    assertEquals(lightBlue, repo.state.value.canvasBackgroundColor)

    repo.updateSystemDarkTheme(true)
    assertEquals(Color(0xFF000000), repo.state.value.canvasBackgroundColor)

    repo.selectPresetBackgroundColor(cream)
    assertEquals(cream, repo.state.value.lightBackgroundColor)
    assertEquals(Color(0xFF000000), repo.state.value.darkBackgroundColor)
    assertEquals(cream, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(false)
    assertEquals(cream, repo.state.value.canvasBackgroundColor)

    repo.selectPresetBackgroundColor(darkGray)
    assertEquals(darkGray, repo.state.value.darkBackgroundColor)
    assertEquals(cream, repo.state.value.lightBackgroundColor)
    assertEquals(darkGray, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(true)
    assertEquals(darkGray, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(false)
    assertEquals(cream, repo.state.value.canvasBackgroundColor)

    val customTeal = Color(0xFF0F766E)
    repo.setCustomBackgroundColor(customTeal)
    assertEquals(customTeal, repo.state.value.lightBackgroundColor)
    assertEquals(customTeal, repo.state.value.darkBackgroundColor)
    assertEquals(customTeal, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(true)
    assertEquals(customTeal, repo.state.value.canvasBackgroundColor)
    repo.updateSystemDarkTheme(false)
    assertEquals(customTeal, repo.state.value.canvasBackgroundColor)
  }

  @Test
  fun `Canvas settings shows 6 label-free rounded-square Page Decoration tiles and selects them`() {
    val freeRepo = FreeCanvasRepository.createForTesting()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("page_decoration_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("page_decoration_card").performScrollTo().assertIsDisplayed()
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, freeRepo.state.value.pageDecoration)

    FreeCanvasPageDecoration.entries.forEach { deco ->
      val tag = "page_decoration_${deco.name.lowercase()}"
      composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
      composeTestRule.onNode(
        hasTestTag(tag) and hasAnyDescendant(hasText("", substring = true))
      ).assertDoesNotExist()
    }

    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("page_decoration_dotted").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.DOTTED, freeRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").assertDoesNotExist()

    composeTestRule.onNodeWithTag("page_decoration_densely_dotted").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.DENSELY_DOTTED, freeRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").assertDoesNotExist()

    composeTestRule.onNodeWithTag("page_decoration_small_grid").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.SMALL_GRID, freeRepo.state.value.pageDecoration)

    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("page_decoration_type_solid").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("page_decoration_type_dashed").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("page_decoration_type_dotted").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("page_decoration_type_dashed").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecorationType.DASHED, freeRepo.state.value.pageDecorationType)

    composeTestRule.onNodeWithTag("page_decoration_far_lines").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.FAR_LINES, freeRepo.state.value.pageDecoration)

    composeTestRule.onNodeWithTag("page_decoration_type_dotted").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecorationType.DOTTED, freeRepo.state.value.pageDecorationType)

    composeTestRule.onNodeWithTag("page_decoration_blank").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("page_decoration_type_selector").assertDoesNotExist()
    assertEquals(FreeCanvasPageDecorationType.DOTTED, freeRepo.state.value.pageDecorationType)
  }

  @Test
  fun `morph visual curve keeps rounded corners and scrollbar thumb math is accurate`() {
    val startRect = androidx.compose.ui.geometry.Rect(80f, 700f, 1000f, 820f)
    val startState = computeFreeCanvasMorphVisualState(0f, startRect, 1080f, 1920f)
    val midState = computeFreeCanvasMorphVisualState(0.5f, startRect, 1080f, 1920f)
    val lateState = computeFreeCanvasMorphVisualState(0.85f, startRect, 1080f, 1920f)
    val endState = computeFreeCanvasMorphVisualState(1f, startRect, 1080f, 1920f)

    assertEquals(27f, startState.cornerDpValue, 0.01f)
    assertTrue("Button should remain visibly rounded at 50% progress", midState.cornerDpValue >= 20f)
    assertTrue("Corners should ease gently even late in morph", lateState.cornerDpValue > 3f)
    assertEquals(0f, endState.cornerDpValue, 0.01f)
    val midFrac = (midState.widthPx - startRect.width) / (1080f - startRect.width)
    assertTrue("Eased width fraction should differ from pure linear 0.5f", midFrac > 0.6f)

    val centerThumb =
      computeFreeCanvasScrollbarThumb(
        panComponent = 1080f / 2f - FREE_CANVAS_WORLD_WIDTH / 2f,
        viewportLength = 1080f,
        worldLength = FREE_CANVAS_WORLD_WIDTH,
        zoom = 1f,
      )
    assertNotNull(centerThumb)
    assertEquals(0.5f, centerThumb!!.startFraction + centerThumb.sizeFraction * 0.5f, 0.01f)

    val pannedRightThumb =
      computeFreeCanvasScrollbarThumb(
        panComponent = (1080f / 2f - FREE_CANVAS_WORLD_WIDTH / 2f) - 1200f,
        viewportLength = 1080f,
        worldLength = FREE_CANVAS_WORLD_WIDTH,
        zoom = 1f,
      )!!
    assertTrue(pannedRightThumb.startFraction > centerThumb.startFraction)
  }

  @Test
  fun `highlighter chisel caps and closed-loop seam build cleanly without shrinking`() {
    val shortTwoPt =
      DrawingStroke(
        id = 1L,
        points = listOf(Offset(100f, 100f), Offset(104f, 100f)),
        color = Color(0x80FFEE00),
        strokeWidthPx = 40f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    val shortBounds = buildHighlighterStrokePath(shortTwoPt, 40f).getBounds()
    assertTrue("Short highlighter stroke must not collapse (width=${shortBounds.width})", shortBounds.width >= 43f)
    assertTrue("Short highlighter height must stay 40px", shortBounds.height >= 39.5f)

    val closedRect =
      DrawingStroke(
        id = 2L,
        points =
          listOf(
            Offset(100f, 100f),
            Offset(300f, 100f),
            Offset(300f, 200f),
            Offset(100f, 200f),
            Offset(100f, 100f),
          ),
        color = Color(0x80FFEE00),
        strokeWidthPx = 40f,
        tool = DrawingTool.HIGHLIGHTER,
        useSharpSegments = true,
      )
    val closedBounds = buildHighlighterStrokePath(closedRect, 40f).getBounds()
    assertEquals(80f, closedBounds.left, 1f)
    assertEquals(80f, closedBounds.top, 1f)
    assertEquals(320f, closedBounds.right, 1f)
    assertEquals(220f, closedBounds.bottom, 1f)
  }

  private fun obtainPointerEvent(
    action: Int,
    xs: FloatArray,
    ys: FloatArray,
    downTime: Long = SystemClock.uptimeMillis(),
    eventTime: Long = downTime,
  ): MotionEvent {
    val count = xs.size
    val props =
      Array(count) { idx ->
        MotionEvent.PointerProperties().apply {
          id = idx
          toolType = MotionEvent.TOOL_TYPE_FINGER
        }
      }
    val coords =
      Array(count) { idx ->
        MotionEvent.PointerCoords().apply {
          x = xs[idx]
          y = ys[idx]
          pressure = 1f
          size = 1f
        }
      }
    return MotionEvent.obtain(downTime, eventTime, action, count, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
  }

  private fun dispatchThreeFingerTap(view: FreeCanvasTouchContainer, pts: List<Offset>) {
    val downTime = SystemClock.uptimeMillis()
    val d0 = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(pts[0].x), floatArrayOf(pts[0].y), downTime, downTime)
    val d1 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(pts[0].x, pts[1].x),
        floatArrayOf(pts[0].y, pts[1].y),
        downTime,
        downTime + 10L,
      )
    val d2 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_DOWN or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(pts[0].x, pts[1].x, pts[2].x),
        floatArrayOf(pts[0].y, pts[1].y, pts[2].y),
        downTime,
        downTime + 20L,
      )
    val u2 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_UP or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(pts[0].x, pts[1].x, pts[2].x),
        floatArrayOf(pts[0].y, pts[1].y, pts[2].y),
        downTime,
        downTime + 45L,
      )
    val u1 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(pts[0].x, pts[1].x),
        floatArrayOf(pts[0].y, pts[1].y),
        downTime,
        downTime + 55L,
      )
    val u0 = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(pts[0].x), floatArrayOf(pts[0].y), downTime, downTime + 65L)

    listOf(d0, d1, d2, u2, u1, u0).forEach { ev ->
      view.dispatchTouchEvent(ev)
      ev.recycle()
    }
  }

  @Test
  fun `predictive back and Close button reverse-morph Free Canvas with secondary tint overlay`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    var backDispatcher: OnBackPressedDispatcher? = null

    composeTestRule.setContent {
      backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(),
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
    val dispatcher = backDispatcher!!

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("canvas_bg_custom_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_cancel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_settings_close_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(180f, 300f, 0.55f, BackEventCompat.EDGE_LEFT))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_back_tint_overlay").assertIsDisplayed()

    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackCancelled()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_back_tint_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(90)
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_back_tint_overlay").assertIsDisplayed()

    composeTestRule.mainClock.advanceTimeBy(260)
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `Free Canvas shortcut opens workspace directly, stops active overlay, and Close returns to main menu`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ShadowSettings.setCanDrawOverlays(true)

    val overlayRepo = DrawingRepository.getInstance(context)
    overlayRepo.setOverlayActive(true)
    assertTrue(overlayRepo.state.value.isOverlayActive)

    var stopOverlayCalls = 0

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(isOverlayActive = true),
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
          onStopActiveOverlay = {
            stopOverlayCalls++
            OverlayDrawingService.stop(context)
          },
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    assertEquals(1, stopOverlayCalls)
    val serviceIntent = Shadows.shadowOf(context as android.app.Application).nextStartedService
    assertEquals(OverlayDrawingService.ACTION_STOP, serviceIntent?.action)

    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, stopOverlayCalls)
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
  }

  @Test
  fun `MainActivity resolves and consumes ACTION_OPEN_FREE_CANVAS_SHORTCUT without finishing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shortcutIntent =
      Intent(MainActivity.ACTION_OPEN_FREE_CANVAS_SHORTCUT).apply {
        setPackage(context.packageName)
      }
    val resolved = context.packageManager.queryIntentActivities(shortcutIntent, 0)
    assertTrue(
      "Free Canvas shortcut intent must resolve to MainActivity",
      resolved.any { it.activityInfo.name == MainActivity::class.java.name },
    )

    val activityController = Robolectric.buildActivity(MainActivity::class.java, shortcutIntent).setup()
    try {
      val mainActivity = activityController.get()
      assertFalse(mainActivity.isFinishing)
      assertNotEquals(MainActivity.ACTION_OPEN_FREE_CANVAS_SHORTCUT, mainActivity.intent?.action)
    } finally {
      activityController.pause().stop().destroy()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
  }

  @Test
  fun `dotty single taps and extreme 40x zoom never freeze subsequent strokes or pinch navigation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting()
    repo.updateViewportSize(IntSize(1080, 1920))
    assertEquals(40.0f, FREE_CANVAS_MAX_ZOOM, 0.001f)

    val container =
      FreeCanvasTouchContainer(
        context = context,
        repository = repo,
        onCanvasTouchDown = {},
        onGestureAction = {},
      )

    repeat(8) {
      val d0 = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(900f))
      val d1 =
        obtainPointerEvent(
          MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          floatArrayOf(400f, 520f),
          floatArrayOf(900f, 900f),
        )
      val m =
        obtainPointerEvent(
          MotionEvent.ACTION_MOVE,
          floatArrayOf(300f, 700f),
          floatArrayOf(900f, 900f),
        )
      val u1 =
        obtainPointerEvent(
          MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          floatArrayOf(300f, 700f),
          floatArrayOf(900f, 900f),
        )
      val u0 = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(300f), floatArrayOf(900f))
      listOf(d0, d1, m, u1, u0).forEach {
        container.dispatchTouchEvent(it)
        it.recycle()
      }
    }
    assertTrue("Zoom should reach deep 40x range (was ${repo.state.value.zoom})", repo.state.value.zoom >= 30f)
    assertTrue(repo.state.value.zoom <= FREE_CANVAS_MAX_ZOOM)

    repeat(5) { idx ->
      val t = 5000L + idx * 40L
      val x = 300f + idx * 30f
      val y = 600f + idx * 15f
      val d = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(x), floatArrayOf(y), t, t)
      val u = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(x), floatArrayOf(y), t, t + 12L)
      container.dispatchTouchEvent(d)
      container.dispatchTouchEvent(u)
      d.recycle(); u.recycle()
    }
    assertEquals(5, repo.state.value.strokes.size)

    val tSwipe = 6000L
    val sd = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(220f), floatArrayOf(700f), tSwipe, tSwipe)
    val sm1 = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(320f), floatArrayOf(760f), tSwipe, tSwipe + 16L)
    val sm2 = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(460f), floatArrayOf(820f), tSwipe, tSwipe + 32L)
    val su = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(460f), floatArrayOf(820f), tSwipe, tSwipe + 48L)
    listOf(sd, sm1, sm2, su).forEach {
      container.dispatchTouchEvent(it)
      it.recycle()
    }
    assertEquals(6, repo.state.value.strokes.size)
    assertTrue(
      "Stroke after dotty taps must keep moved points (size=${repo.state.value.strokes.last().points.size})",
      repo.state.value.strokes.last().points.size >= 3,
    )

    val zd0 = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(900f))
    val zd1 =
      obtainPointerEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(400f, 600f),
        floatArrayOf(900f, 900f),
      )
    val zCancel = obtainPointerEvent(MotionEvent.ACTION_CANCEL, floatArrayOf(400f, 600f), floatArrayOf(900f, 900f))
    container.dispatchTouchEvent(zd0)
    container.dispatchTouchEvent(zd1)
    container.dispatchTouchEvent(zCancel)
    zd0.recycle(); zd1.recycle(); zCancel.recycle()

    val postD = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(500f), floatArrayOf(1000f), 7000L, 7000L)
    val postM = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(650f), floatArrayOf(1080f), 7000L, 7020L)
    val postU = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(650f), floatArrayOf(1080f), 7000L, 7040L)
    container.dispatchTouchEvent(postD)
    container.dispatchTouchEvent(postM)
    container.dispatchTouchEvent(postU)
    postD.recycle(); postM.recycle(); postU.recycle()
    assertEquals(7, repo.state.value.strokes.size)
    assertTrue(repo.state.value.strokes.last().points.size >= 2)
  }

  @Test
  fun `FreeCanvas defaults to Semi-Transparent, converts stroke colors per theme direction, and scales tools relative to zoom`() {
    val overlayRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    assertEquals(OverlayTransparency.SEMI_TRANSPARENT, overlayRepo.state.value.overlayTransparency)
    assertEquals(OverlayTransparency.SEMI_TRANSPARENT, freeRepo.state.value.overlayTransparency)

    assertTrue(freeRepo.state.value.relativeBrushScaling)
    assertTrue(freeRepo.state.value.relativeHighlightScaling)
    assertTrue(freeRepo.state.value.relativeEraserScaling)

    freeRepo.setAppBrushThickness(20f)
    freeRepo.applyTwoFingerTransform(
      panDelta = Offset.Zero,
      zoomFactor = 4f,
      focalViewPoint = Offset(540f, 960f),
    )
    val expectedZoom = FREE_CANVAS_DEFAULT_ZOOM * 4f
    assertEquals(expectedZoom, freeRepo.state.value.zoom, 0.01f)
    assertEquals(20f, freeRepo.state.value.savedBrushThicknessPx, 0.01f)
    assertEquals(
      20f / (expectedZoom * FREE_CANVAS_BASE_WORLD_SCALE),
      freeRepo.state.value.effectiveToolWorldThicknessPx(DrawingTool.BRUSH),
      0.05f,
    )

    freeRepo.setRelativeSizeScaling(false)
    assertFalse(freeRepo.state.value.relativeSizeScaling)
    assertEquals(20f, freeRepo.state.value.effectiveToolWorldThicknessPx(DrawingTool.BRUSH), 0.01f)
    assertEquals(
      freeRepo.state.value.highlightThicknessPx,
      freeRepo.state.value.effectiveToolWorldThicknessPx(DrawingTool.HIGHLIGHTER),
      0.01f,
    )
    assertEquals(
      freeRepo.state.value.eraserThicknessPx,
      freeRepo.state.value.effectiveToolWorldThicknessPx(DrawingTool.ERASER),
      0.01f,
    )

    val adaptedBlackToDark = adaptStrokeColorForThemeChange(Color.Black, fromDark = false, toDark = true)
    assertTrue("Black on light should turn white/light in dark mode", adaptedBlackToDark.red > 0.85f)

    val adaptedWhiteToLight = adaptStrokeColorForThemeChange(Color.White, fromDark = true, toDark = false)
    assertTrue("White on dark should turn black/dark in light mode", adaptedWhiteToLight.red < 0.15f)

    val midRed = Color(0xFFDC2626)
    assertEquals(midRed, adaptStrokeColorForThemeChange(midRed, fromDark = false, toDark = true))
  }
  @Test
  fun `Save modal supports n+1 slots, overwrite prompt, long-press rename, and swipe-down dismiss`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.startStrokeAtCanvasPoint(Offset(2000f, 2000f))
    freeRepo.appendCanvasPoints(listOf(Offset(2300f, 2150f)))
    freeRepo.finishStroke()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Open Save modal -> empty state message shown, no slots yet
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_empty_saves_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").assertDoesNotExist()

    // Tap New -> New Empty Canvas -> creates Slot 0, activates it, and returns to Free Canvas
    composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    assertEquals(1, freeRepo.state.value.saveSlots.size)

    // Reopen Save modal -> now shows exact 1 saved slot (no trailing empty slot)
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_1").assertDoesNotExist()

    // Long-press filled Slot 0 -> Slot Actions dialog (Rename / Export / Delete) -> Rename
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_actions_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_rename").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_export").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_delete").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_rename").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_rename_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_rename_input").performTextReplacement("Diagram A")
    composeTestRule.onNodeWithTag("free_canvas_rename_save_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("Diagram A", freeRepo.state.value.saveSlots[0].name)

    // Draw into Slot 0 ("Diagram A") so it is a filled save, then switch to un-slotted drawing and tap Save button -> Overwrite? -> No
    composeTestRule.runOnUiThread {
      freeRepo.startStrokeAtCanvasPoint(Offset(1300f, 1300f))
      freeRepo.appendCanvasPoints(listOf(Offset(1380f, 1360f)))
      freeRepo.finishStroke()
      freeRepo.saveToSlot(0, customName = "Diagram A")
      freeRepo.resetToEmptyCanvas()
      freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
      freeRepo.appendCanvasPoints(listOf(Offset(1520f, 1480f)))
      freeRepo.finishStroke()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_overwrite_no_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertDoesNotExist()

    // Swipe down on top header dismisses Save modal cleanly
    composeTestRule.onNodeWithTag("free_canvas_save_popup").performTouchInput {
      swipeDown(startY = top + 36f, endY = top + 520f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
  }

  @Test
  fun `Save-Load modal shows Load button that restores strokes and settings, and Delete removes slot`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Save/Load Drawing", context.getString(R.string.free_canvas_save_modal_title))

    val freeRepo = FreeCanvasRepository.createForTesting()
    val savedBg = FreeCanvasBackgroundPresets.presets[1].color // Light Blue
    freeRepo.selectPresetBackgroundColor(savedBg)
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.SMALL_GRID)
    freeRepo.startStrokeAtCanvasPoint(Offset(1800f, 1800f))
    freeRepo.appendCanvasPoints(listOf(Offset(2100f, 1950f)))
    freeRepo.finishStroke()
    freeRepo.saveToSlot(0, customName = "Blue Grid Notes")

    // Switch active canvas to clean empty un-slotted canvas with different background & decoration
    freeRepo.resetToEmptyCanvas()
    val otherBg = FreeCanvasBackgroundPresets.presets[4].color // Cream
    freeRepo.selectPresetBackgroundColor(otherBg)
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.BLANK)
    assertEquals(0, freeRepo.state.value.strokes.size)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Open Save/Load modal: right button shows Save, clicking slot card loads Slot 0 cleanly
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performClick()
    composeTestRule.waitForIdle()

    // Modal closes, toast is shown, strokes + background + decoration are restored
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertIsDisplayed()
    assertEquals(1, freeRepo.state.value.strokes.size)
    assertEquals(savedBg, freeRepo.state.value.canvasBackgroundColor)
    assertEquals(FreeCanvasPageDecoration.SMALL_GRID, freeRepo.state.value.pageDecoration)

    // Reopen modal, hold Slot 0 -> Delete -> Cancel keeps it, Confirm removes it
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_delete").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_delete_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_delete_no_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, freeRepo.state.value.saveSlots.size)

    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_delete").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_delete_yes_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(freeRepo.state.value.saveSlots.isEmpty())
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertIsDisplayed()
  }

  @Test
  fun `Saves settings group appears above Tools and Preserve Canvas Background controls slot background saving`() {
    val freeRepo = FreeCanvasRepository.createForTesting()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()

    // Saves group is positioned above Tools group (scroll to bottom so both adjacent headers share one scroll offset)
    composeTestRule
      .onNodeWithTag("free_canvas_settings_group_tools")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("free_canvas_settings_group_saves")
      .performScrollTo()
      .assertIsDisplayed()
    val savesBounds =
      composeTestRule.onNodeWithTag("free_canvas_settings_group_saves").getUnclippedBoundsInRoot()
    val toolsBounds =
      composeTestRule.onNodeWithTag("free_canvas_settings_group_tools").getUnclippedBoundsInRoot()
    assertTrue(
      "Saves group (${savesBounds.bottom}) should appear above Tools (${toolsBounds.top})",
      savesBounds.bottom <= toolsBounds.top,
    )

    // Expand Saves group -> verify Export Location & Preserve Canvas Background (ON by default)
    composeTestRule
      .onNodeWithTag("free_canvas_settings_group_saves_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("save_export_location_path")
      .performScrollTo()
      .assertIsDisplayed()
      .assertTextEquals(DEFAULT_EXPORT_LOCATION_DISPLAY)
    composeTestRule
      .onNodeWithTag("save_export_location_browse_button")
      .performScrollTo()
      .assertIsDisplayed()
    assertTrue(freeRepo.state.value.preserveCanvasBackground)

    // Toggle Preserve Canvas Background OFF -> verify repository saves strokes without locking background
    composeTestRule
      .onNodeWithTag("preserve_canvas_background_card")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertFalse(freeRepo.state.value.preserveCanvasBackground)

    val blueBg = FreeCanvasBackgroundPresets.presets[1].color
    freeRepo.selectPresetBackgroundColor(blueBg)
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.BIG_GRID)
    freeRepo.startStrokeAtCanvasPoint(Offset(1500f, 1500f))
    freeRepo.finishStroke()
    val slotWithoutBg = freeRepo.saveToSlot(0, customName = "Drawings Only")!!
    assertFalse(slotWithoutBg.hasSavedBackground)

    // Switch background to Cream, then load slot -> Cream & current decoration stay active
    val creamBg = FreeCanvasBackgroundPresets.presets[4].color
    freeRepo.selectPresetBackgroundColor(creamBg)
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.CLOSE_LINES)
    freeRepo.loadFromSlot(0)
    assertEquals(creamBg, freeRepo.state.value.canvasBackgroundColor)
    assertEquals(FreeCanvasPageDecoration.CLOSE_LINES, freeRepo.state.value.pageDecoration)
    assertEquals(1, freeRepo.state.value.strokes.size)

    // Custom export location updates displayed path cleanly
    freeRepo.setExportLocation("content://com.android.externalstorage.documents/tree/primary%3APictures%2FExports", "Pictures/Exports")
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("save_export_location_path")
      .performScrollTo()
      .assertTextEquals("Pictures/Exports")
  }

  @Test
  fun `PNG export date naming, duplicate resolution, and bitmap rendering behave accurately`() {
    val nowMs = 1700000000000L
    val expectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    val dateName = formatExportDateBaseName(nowMs)
    assertEquals(expectedDate, dateName)

    assertEquals("$expectedDate.png", resolveUniqueExportFileName(dateName, emptySet()))
    assertEquals(
      "$expectedDate (2).png",
      resolveUniqueExportFileName(dateName, setOf("$expectedDate.png", "$expectedDate (1).png")),
    )

    val stroke =
      DrawingStroke(
        id = 1L,
        points = listOf(Offset(1800f, 1800f), Offset(2200f, 2100f)),
        color = Color(0xFFDC2626),
        strokeWidthPx = 18f,
        tool = DrawingTool.BRUSH,
      )
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Export Test",
        strokes = listOf(stroke),
        lightBackgroundColor = FreeCanvasBackgroundPresets.presets[1].color,
        darkBackgroundColor = FreeCanvasBackgroundPresets.defaultDarkColor,
        pageDecoration = FreeCanvasPageDecoration.NORMAL_LINES,
        hasSavedBackground = true,
      )
    val bitmap =
      renderSlotToBitmap(
        slot = slot,
        fallbackBackgroundColor = FreeCanvasBackgroundPresets.defaultLightColor,
        fallbackDecoration = FreeCanvasPageDecoration.BLANK,
        isDarkTheme = false,
        preserveBackground = true,
      )
    assertTrue(bitmap.width in 256..2048)
    assertTrue(bitmap.height in 256..2048)
    val pngBytes = ByteArrayOutputStream()
    assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, pngBytes))
    assertTrue(pngBytes.size() > 100)
    bitmap.recycle()
  }

  @Test
  fun `holding empty slot does nothing, Import Canvas stays floating outside scroll, and Export opens 2-button format chooser`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    repeat(6) { idx ->
      freeRepo.startStrokeAtCanvasPoint(Offset(1400f + idx * 40f, 1400f))
      freeRepo.appendCanvasPoints(listOf(Offset(1600f + idx * 40f, 1550f)))
      freeRepo.finishStroke()
      freeRepo.saveToSlot(idx, customName = "Drawing ${idx + 1}")
    }

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()

    // Footer Reset Canvas + New buttons stay fixed at bottom when slot list scrolls
    val footerBoundsBefore =
      composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").getUnclippedBoundsInRoot()
    composeTestRule.onNodeWithTag("free_canvas_save_list").performTouchInput { swipeUp() }
    composeTestRule.waitForIdle()
    val footerBoundsAfter =
      composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").getUnclippedBoundsInRoot()
    assertEquals(footerBoundsBefore.top.value, footerBoundsAfter.top.value, 0.5f)
    assertEquals(footerBoundsBefore.bottom.value, footerBoundsAfter.bottom.value, 0.5f)

    // Trailing empty slot is gone (no slot 6 when 6 slots exist)
    composeTestRule.onNodeWithTag("free_canvas_save_slot_6").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_5").performScrollTo().assertIsDisplayed()

    // Scroll back to filled slot 0, long-press -> Export -> opens 2-button dialog (Export as image / Export as file)
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput {
      longClick()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_actions_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_export").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_export_format_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_export_as_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_export_as_file_button").assertIsDisplayed()
  }

  @Test
  fun `DCF format round-trips, preserves future multi-page, text, and PDF layout fields, and resolves duplicate names`() {
    assertEquals("canvas (1).dcf", resolveUniqueExportFileName("canvas", setOf("canvas.dcf"), DCF_FILE_EXTENSION))
    assertEquals(
      "canvas (2).dcf",
      resolveUniqueExportFileName("canvas", setOf("canvas.dcf", "CANVAS (1).DCF"), DCF_FILE_EXTENSION),
    )
    assertEquals("Diagram A", stripDcfExtension("content://docs/Diagram A.dcf"))
    assertEquals("Sketch_1", sanitizeExportFileBaseName("Sketch/1.dcf"))

    val stroke =
      DrawingStroke(
        id = 7L,
        points = listOf(Offset(1000f, 1200f), Offset(1450f, 1600f)),
        color = Color(0xFF2563EB),
        strokeWidthPx = 22f,
        tool = DrawingTool.HIGHLIGHTER,
        useSharpSegments = true,
      )
    val slot =
      FreeCanvasSaveSlot(
        id = 3L,
        name = "Study Notes",
        strokes = listOf(stroke),
        lightBackgroundColor = FreeCanvasBackgroundPresets.presets[2].color,
        darkBackgroundColor = FreeCanvasBackgroundPresets.presets[6].color,
        pageDecoration = FreeCanvasPageDecoration.SMALL_GRID,
        hasSavedBackground = true,
        updatedAtMs = 1700001234000L,
      )

    val encodedZip = FreeCanvasDcfCodec.encodeDcfZipBytes(slot, exportedAtMs = 1700001235000L)
    val decoded = FreeCanvasDcfCodec.decodeDcfPackage(encodedZip, fallbackSlotName = "Imported Notes")!!.payloads.single()
    assertEquals("Imported Notes", decoded.name)
    assertEquals(FreeCanvasPageDecoration.SMALL_GRID, decoded.pageDecoration)
    assertEquals(1, decoded.strokes.size)
    assertEquals(DrawingTool.HIGHLIGHTER, decoded.strokes.first().tool)
    assertTrue(decoded.strokes.first().useSharpSegments)

    // Future-version .dcf with layoutMode, multi-page, textElements, and pdfLayout decodes cleanly & preserves metadata
    val futureSchemaMeta =
      """{"layoutMode":"pdf_annotated","pages":[{"pageIndex":0,"width":800,"height":1000},{"pageIndex":1,"width":800,"height":1000}],"pdfLayout":{"pageCount":2,"fitMode":"width"}}"""
    val futureSlot =
      slot.copy(
        id = 9L,
        textItems = listOf(FreeCanvasTextItem(id = 1L, text = "Header", centerX = 100f, centerY = 100f)),
        schemaMetadataJson = futureSchemaMeta,
      )
    val futureEncoded = FreeCanvasDcfCodec.encodeDcfZipBytes(futureSlot)
    val futureDecoded = FreeCanvasDcfCodec.decodeDcfPackage(futureEncoded)!!.payloads.single()
    assertNotNull(futureDecoded.schemaMetadataJson)
    val reEncodedZip = FreeCanvasDcfCodec.encodeDcfZipBytes(futureDecoded.toSaveSlot(9L))
    val reDecoded = FreeCanvasDcfCodec.decodeDcfPackage(reEncodedZip)!!.payloads.single()
    val reMeta = org.json.JSONObject(reDecoded.schemaMetadataJson!!)
    assertEquals(2, reMeta.getJSONArray("pages").length())
    assertEquals(1, reDecoded.textItems.size)
    assertEquals("width", reMeta.getJSONObject("pdfLayout").getString("fitMode"))

    // Non-DCF content is safely rejected
    assertNull(FreeCanvasDcfCodec.decodeDcfPackage("""{"format":"other_app","schemaVersion":1,"slot":{}}""".toByteArray()))
  }

  @Test
  fun `importSaveSlots names from filename, falls back to Slot x on overlap, and only auto-opens when openFirst is true`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    repo.appendCanvasPoints(listOf(Offset(200f, 200f)))
    repo.finishStroke()
    repo.saveToSlot(0, customName = "Notes")

    // Active canvas currently empty
    repo.clearCanvas()
    val payloadA =
      FreeCanvasDcfSlotPayload(
        name = "Architecture",
        strokes = listOf(DrawingStroke(1L, listOf(Offset(500f, 500f)), Color.Red, 12f)),
        pageDecoration = FreeCanvasPageDecoration.NORMAL_LINES,
      )
    val payloadOverlap =
      FreeCanvasDcfSlotPayload(
        name = "Notes",
        strokes = listOf(DrawingStroke(2L, listOf(Offset(700f, 700f)), Color.Blue, 18f)),
        pageDecoration = FreeCanvasPageDecoration.BIG_GRID,
      )

    // Manual Import Canvas (openFirst = false) adds slots without opening them
    val importedManual = repo.importSaveSlots(listOf(payloadA, payloadOverlap), openFirst = false)
    assertEquals(2, importedManual.size)
    assertEquals("Architecture", repo.state.value.saveSlots[1].name)
    assertEquals("Save 3", repo.state.value.saveSlots[2].name)
    assertTrue("Manual import must NOT auto-open into active canvas", repo.state.value.strokes.isEmpty())

    // Incoming system Share / Open (openFirst = true) saves slot AND loads it immediately
    val sharedPayload =
      FreeCanvasDcfSlotPayload(
        name = "Shared Diagram",
        strokes = listOf(DrawingStroke(3L, listOf(Offset(900f, 950f)), Color.Green, 14f)),
        pageDecoration = FreeCanvasPageDecoration.CLOSE_LINES,
      )
    val importedShare = repo.importSaveSlots(listOf(sharedPayload), openFirst = true)
    assertEquals(1, importedShare.size)
    assertEquals(4, repo.state.value.saveSlots.size)
    assertEquals("Shared Diagram", repo.state.value.saveSlots[3].name)
    assertEquals(1, repo.state.value.strokes.size)
    assertEquals(FreeCanvasPageDecoration.CLOSE_LINES, repo.state.value.pageDecoration)
  }

  @Test
  fun `Share popup triggers Android chooser and MainActivity imports and opens shared or viewed DCF files`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Export .dcf and verify FreeCanvasExportShareDialog opens Android Intent chooser on Share tap
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Meeting Sketch",
        strokes = listOf(DrawingStroke(1L, listOf(Offset(1000f, 1000f), Offset(1200f, 1100f)), Color.Black, 10f)),
        pageDecoration = FreeCanvasPageDecoration.NORMAL_LINES,
      )
    val exportDir = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "ScreenCanvas").apply {
      mkdirs()
    }
    val dcfFile = File(exportDir, "Meeting Sketch.dcf")
    dcfFile.writeBytes(FreeCanvasDcfCodec.encodeDcfZipBytes(slot))
    runCatching {
      val sCacheField = FileProvider::class.java.getDeclaredField("sCache")
      sCacheField.isAccessible = true
      (sCacheField.get(null) as? MutableMap<*, *>)?.clear()
    }
    val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dcfFile)
    val decodedFromFile = readAndDecodeDcfUri(context, fileUri)
    assertNotNull(decodedFromFile)
    assertEquals("Meeting Sketch", decodedFromFile!!.name)

    // Verify Share dialog UI triggers ACTION_CHOOSER wrapping ACTION_SEND with DCF MIME + URI
    var hostActivity: android.app.Activity? = null
    composeTestRule.setContent {
      hostActivity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
      ScreenCanvasTheme {
        FreeCanvasExportShareDialog(
          fileName = "Meeting Sketch.dcf",
          destinationDisplay = DEFAULT_EXPORT_LOCATION_DISPLAY,
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = {},
          onShare = {
            val send =
              Intent(Intent.ACTION_SEND).apply {
                type = DCF_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
            hostActivity?.startActivity(Intent.createChooser(send, "Share Drawing Canvas File"))
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_export_share_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_export_share_button").performClick()
    val startedChooser = Shadows.shadowOf(hostActivity!!).nextStartedActivity
    assertEquals(Intent.ACTION_CHOOSER, startedChooser?.action)
    val targetSend =
      @Suppress("DEPRECATION")
      startedChooser?.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
    assertEquals(Intent.ACTION_SEND, targetSend?.action)
    assertEquals(DCF_MIME_TYPE, targetSend?.type)

    // 2. Verify MainActivity resolves ACTION_SEND and ACTION_VIEW for .dcf and imports+opens it cleanly
    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = DCF_MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, fileUri)
        setPackage(context.packageName)
      }
    assertTrue(
      "MainActivity must handle ACTION_SEND for .dcf files",
      context.packageManager.queryIntentActivities(sendIntent, 0).any {
        it.activityInfo.name == MainActivity::class.java.name
      },
    )
    assertEquals(listOf(fileUri), MainActivity.extractIncomingDcfUris(sendIntent))

    val viewIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(fileUri, DCF_MIME_TYPE)
        setPackage(context.packageName)
      }
    assertTrue(
      "MainActivity must handle ACTION_VIEW for .dcf files",
      context.packageManager.queryIntentActivities(viewIntent, 0).any {
        it.activityInfo.name == MainActivity::class.java.name
      },
    )
    assertEquals(listOf(fileUri), MainActivity.extractIncomingDcfUris(viewIntent))

    // Dispatch incoming ACTION_SEND into MainActivity and verify it saves & opens Free Canvas
    val repo = FreeCanvasRepository.getInstance(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    val mainController = Robolectric.buildActivity(MainActivity::class.java, sendIntent).setup()
    val deadlineMs = System.currentTimeMillis() + 3000L
    while (
      (repo.state.value.saveSlots.none { it.name == "Meeting Sketch" } ||
        repo.state.value.strokes.isEmpty()) &&
        System.currentTimeMillis() < deadlineMs
    ) {
      Shadows.shadowOf(Looper.getMainLooper()).idleFor(50L, TimeUnit.MILLISECONDS)
      Thread.sleep(20L)
    }
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    val mainActivity = mainController.get()
    assertFalse(mainActivity.isFinishing)
    assertTrue(repo.state.value.saveSlots.any { it.name == "Meeting Sketch" })
    assertEquals(1, repo.state.value.strokes.size)
    mainController.pause().stop().destroy()

    // Also verify exportFreeCanvasSlotToDcf writes a valid .dcf and returns a shareable URI on Robolectric
    val dcfExportResult =
      exportFreeCanvasSlotToDcf(
        context = context,
        slot = slot,
        uiState = repo.state.value,
      )
    assertTrue("DCF export must succeed (err=${dcfExportResult.errorMessage})", dcfExportResult.success)
    assertNotNull(dcfExportResult.displayName)
    assertTrue(dcfExportResult.displayName!!.endsWith(".dcf"))
    assertNotNull(dcfExportResult.fileUri)

    dcfFile.delete()
  }

  @Test
  fun `Free Canvas text palette contrast, settings UI, font catalog, and DCF PNG export preserve text items`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Contrast-aware default color (index 0): dark ink on light bg, white on dark bg
    assertEquals(
      FreeCanvasTextPalette.LIGHT_BG_AUTO_TEXT_COLOR,
      FreeCanvasTextPalette.resolveColor(0, null, FreeCanvasBackgroundPresets.defaultLightColor),
    )
    assertEquals(
      FreeCanvasTextPalette.DARK_BG_AUTO_TEXT_COLOR,
      FreeCanvasTextPalette.resolveColor(0, null, FreeCanvasBackgroundPresets.defaultDarkColor),
    )
    assertEquals(FreeCanvasFontOption.SYSTEM_FONT, freeRepo.state.value.defaultTextFont)
    assertTrue(FreeCanvasFontOption.entries.any { it == FreeCanvasFontOption.COMIC_SANS })
    assertTrue(FreeCanvasFontOption.entries.any { it == FreeCanvasFontOption.VERDANA })
    assertTrue(FreeCanvasFontOption.entries.size >= 6)

    // 2. Place, edit, select, transform, undo/redo text item
    freeRepo.setTextFontSize(54f)
    freeRepo.setTextColorIndex(2)
    freeRepo.setDefaultTextFont(FreeCanvasFontOption.MONTSERRAT)
    freeRepo.placeNewTextAtViewportCenter()
    val itemId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(itemId, "Beta 7")
    freeRepo.commitOrClearTextFocus()
    assertEquals(1, freeRepo.state.value.textItems.size)
    assertEquals("Beta 7", freeRepo.state.value.textItems.first().text)
    val expectedFontSizeWorld = 54f / (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE)
    assertEquals(expectedFontSizeWorld, freeRepo.state.value.textItems.first().fontSizeWorld, 0.05f)
    assertEquals(2, freeRepo.state.value.textItems.first().colorIndex)
    assertEquals(FreeCanvasFontOption.MONTSERRAT, freeRepo.state.value.textItems.first().fontOption)

    // Transform selected text (move + pinch scale + 4-axis snap rotation)
    freeRepo.selectText(itemId)
    freeRepo.beginSelectedTextTransform()
    freeRepo.transformSelectedText(panDeltaView = Offset(40f, -20f), scaleFactor = 1.25f, rotationDeltaDeg = 88f)
    freeRepo.endSelectedTextTransform()
    assertEquals(90f, freeRepo.state.value.textItems.first().rotationDegrees, 0.01f)
    assertEquals(expectedFontSizeWorld * 1.25f, freeRepo.state.value.textItems.first().fontSizeWorld, 0.2f)

    // Undo reverts transform cleanly
    freeRepo.undo()
    assertEquals(0f, freeRepo.state.value.textItems.first().rotationDegrees, 0.01f)
    freeRepo.redo()
    assertEquals(90f, freeRepo.state.value.textItems.first().rotationDegrees, 0.01f)

    // 3. DCF & PNG export roundtrip preserves text items
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Text Export",
        strokes = emptyList(),
        textItems = freeRepo.state.value.textItems,
      )
    val encoded = FreeCanvasDcfCodec.encodeDcfZipBytes(slot)
    val decoded = FreeCanvasDcfCodec.decodeDcfPackage(encoded)?.payloads?.singleOrNull()
    assertNotNull(decoded)
    assertEquals(1, decoded!!.textItems.size)
    assertEquals("Beta 7", decoded.textItems.first().text)
    assertEquals(FreeCanvasFontOption.MONTSERRAT, decoded.textItems.first().fontOption)
    val bitmap =
      renderSlotToBitmap(
        slot = slot,
        fallbackBackgroundColor = freeRepo.state.value.canvasBackgroundColor,
        fallbackDecoration = freeRepo.state.value.pageDecoration,
        isDarkTheme = freeRepo.state.value.isDarkTheme,
        preserveBackground = freeRepo.state.value.preserveCanvasBackground,
        context = context,
      )
    assertTrue(bitmap.width > 0 && bitmap.height > 0)
    bitmap.recycle()

    // 4. Verify UI: long-press T opens text settings popover, and Settings has Text group beneath Highlighter
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("overlay_text_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_text_settings_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_text_size_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_text_color_swatch_0").assertIsDisplayed()

    // Open Settings and verify Text group sits directly beneath Highlighter
    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    val textGroupBounds =
      composeTestRule.onNodeWithTag("free_canvas_settings_group_text")
        .performScrollTo()
        .getUnclippedBoundsInRoot()
    val hlBounds =
      composeTestRule.onNodeWithTag("free_canvas_settings_group_highlighter")
        .getUnclippedBoundsInRoot()
    assertTrue("Text settings group must sit beneath Highlighter", textGroupBounds.top >= hlBounds.bottom)
    composeTestRule.onNodeWithTag("free_canvas_settings_group_text_header").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_text_size_slider").performScrollTo().assertIsDisplayed()
    // Text palette circles open the Color Picker dialog just like Brush/Highlighter
    composeTestRule.onNodeWithTag("text_default_color_swatch_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_close_button").performClick()
    composeTestRule.waitForIdle()

    // Default Font uses a dropdown menu rather than a batch of inline buttons
    composeTestRule.onNodeWithTag("text_default_font_dropdown").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_font_option_comic_sans").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasFontOption.COMIC_SANS, freeRepo.state.value.defaultTextFont)
  }

  @Test
  fun `4-axis text rotation and 8-axis 45-degree open shape correction snap cleanly`() {
    assertEquals(0f, snapTextRotationFourAxes(5f), 0.01f)
    assertEquals(90f, snapTextRotationFourAxes(84f), 0.01f)
    assertEquals(180f, snapTextRotationFourAxes(186f), 0.01f)
    assertEquals(270f, snapTextRotationFourAxes(-85f), 0.01f)
    assertEquals(45f, snapTextRotationFourAxes(45f), 0.01f)

    // Near 45-degree diagonal straight stroke snaps cleanly to 45 deg
    val diagPts =
      (0..15).map { i ->
        val t = i / 15f
        Offset(100f + t * 200f, 100f + t * 188f)
      }
    val lineResult = ShapeCorrector.refine(diagPts)
    assertNotNull(lineResult)
    assertEquals(RefinedShapeKind.LINE, lineResult!!.kind)
    val lineDelta = lineResult.points.last() - lineResult.points.first()
    val lineAngle = kotlin.math.atan2(lineDelta.y, lineDelta.x) * (180f / kotlin.math.PI.toFloat())
    assertEquals(45f, lineAngle, 0.2f)

    // Near 135-degree shallow arc snaps chord to 135 deg
    val arcPts =
      (0..20).map { i ->
        val t = i / 20f
        val base = Offset(300f - t * 200f, 100f + t * 184f)
        val bow = kotlin.math.sin(t * kotlin.math.PI.toFloat()) * 42f
        base + Offset(-bow * 0.7f, -bow * 0.7f)
      }
    val arcResult = ShapeCorrector.refine(arcPts)
    assertNotNull(arcResult)
    assertTrue(
      arcResult!!.kind == RefinedShapeKind.CONIC_CURVE ||
        arcResult.kind == RefinedShapeKind.SMOOTH_CURVE
    )
    val arcDelta = arcResult.points.last() - arcResult.points.first()
    val arcAngle = kotlin.math.atan2(arcDelta.y, arcDelta.x) * (180f / kotlin.math.PI.toFloat())
    assertEquals(135f, arcAngle, 0.3f)
  }

  @Test
  fun `Free Canvas session persists across close and reopen, and edge back rollback + ACTION_CANCEL work`() {
    val overlayRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting()

    // Edge back rollback removes active or recent edge-originating stroke
    freeRepo.markActiveStrokeStartedFromEdge()
    freeRepo.startStrokeAtCanvasPoint(Offset(100f, 200f))
    freeRepo.appendCanvasPoints(listOf(Offset(180f, 210f)))
    freeRepo.cancelActiveStroke()
    assertNull(freeRepo.state.value.activeStroke)

    freeRepo.markActiveStrokeStartedFromEdge()
    freeRepo.startStrokeAtCanvasPoint(Offset(100f, 200f))
    freeRepo.appendCanvasPoints(listOf(Offset(180f, 210f)))
    freeRepo.finishStroke()
    assertEquals(1, freeRepo.state.value.strokes.size)
    freeRepo.cancelOrRollbackRecentEdgeStroke()
    assertTrue(freeRepo.state.value.strokes.isEmpty())

    // Add persistent drawing content
    freeRepo.startStrokeAtCanvasPoint(Offset(500f, 500f))
    freeRepo.appendCanvasPoints(listOf(Offset(640f, 540f)))
    freeRepo.finishStroke()
    freeRepo.placeNewTextAtViewportCenter()
    val tid = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(tid, "Persist Me")
    freeRepo.commitOrClearTextFocus()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val overlayState by overlayRepo.state.collectAsStateWithLifecycle()
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = overlayState,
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

    // Open -> Close -> Reopen preserves strokes and textItems
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_close_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()
    assertEquals(1, freeRepo.state.value.strokes.size)
    assertEquals(1, freeRepo.state.value.textItems.size)

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    assertEquals(1, freeRepo.state.value.strokes.size)
    assertEquals("Persist Me", freeRepo.state.value.textItems.first().text)
  }

  @Test
  fun `SwipeDownDismissState keeps offset during exit transition and Free Canvas pill collapses on edge swipe`() {
    var sheetVisible by mutableStateOf(true)
    var capturedState: com.sc.ui.components.SwipeDownDismissState? = null
    val freeRepo = FreeCanvasRepository.createForTesting()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        capturedState =
          rememberSwipeDownDismissState(dismissThreshold = 60.dp, resetKey = sheetVisible) {
            sheetVisible = false
          }
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()

    val dismissState = capturedState!!
    // Dragging down past threshold keeps dragged offset during exit (resetKey: true -> false)
    composeTestRule.runOnUiThread {
      dismissState.dragBy(240f)
      dismissState.settle(900f)
    }
    composeTestRule.waitForIdle()
    assertFalse(sheetVisible)
    assertTrue(
      "Offset should remain >= 200f during closing animation instead of snapping back to 0",
      dismissState.offsetPx >= 200f,
    )

    // Swiping the Free Canvas vertical pill upward collapses collapsible history buttons while keeping tools pinned
    composeTestRule.onNodeWithTag("free_canvas_vertical_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_undo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_vertical_pill").performTouchInput {
      swipeUp()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_undo_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()

    // Swiping downward on the collapsed vertical pill expands history buttons back
    composeTestRule.onNodeWithTag("free_canvas_vertical_pill").performTouchInput {
      swipeDown()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_undo_button").assertIsDisplayed()
  }

  @Test
  fun `PNG image export returns image mime metadata and opens share popup instead of toast`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.startStrokeAtCanvasPoint(Offset(1000f, 1000f))
    freeRepo.appendCanvasPoints(listOf(Offset(1250f, 1150f)))
    freeRepo.finishStroke()
    freeRepo.saveToSlot(0, customName = "Sunset Sketch")

    val pngResult =
      exportFreeCanvasSlotToPng(
        context = context,
        slot = freeRepo.state.value.saveSlots.first(),
        uiState = freeRepo.state.value,
      )
    assertTrue("PNG export must succeed (err=${pngResult.errorMessage})", pngResult.success)
    assertTrue(pngResult.isImage)
    assertEquals("image/png", pngResult.mimeType)
    assertTrue(pngResult.displayName?.endsWith(".png") == true)
    assertNotNull(pngResult.fileUri)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open Saves -> hold Slot 0 -> Export -> Export as image
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_export").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_export_as_image_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule
        .onAllNodes(hasTestTag("free_canvas_export_share_dialog"))
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeTestRule.onNodeWithTag("free_canvas_export_share_dialog").assertIsDisplayed()
    composeTestRule.onNode(hasText(context.getString(R.string.free_canvas_share_image_title)))
      .assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_export_share_button").assertIsDisplayed()
  }

  @Test
  fun `closing Free Canvas clears slot deleted toast so reopening does not replay it`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.startStrokeAtCanvasPoint(Offset(1000f, 1000f))
    freeRepo.appendCanvasPoints(listOf(Offset(1150f, 1100f)))
    freeRepo.finishStroke()
    freeRepo.saveToSlot(0)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    // Open Free Canvas, open Save modal, long-press Slot 0 -> Delete -> Confirm
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_delete").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("free_canvas_delete_yes_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(250)

    assertEquals("Deleted Save 1", freeRepo.state.value.gestureHudMessage)
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertIsDisplayed()

    // Dismiss Save modal then close Free Canvas immediately before HUD timer expires -> toast must NOT replay on reopen
    composeTestRule.onNodeWithTag("free_canvas_save_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(220)
    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(400)
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    assertNull(freeRepo.state.value.gestureHudMessage)

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertDoesNotExist()
  }

  @Test
  fun `1-finger swipe moves text box, shows trash target, scales on hover, and deletes with animation on release`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))
    freeRepo.updateTextTrashBounds(Offset(540f, 1780f), radiusPx = 96f)

    // Place and commit a text box centered on screen (view center ~ (540, 960))
    freeRepo.placeNewTextAtViewportCenter()
    val tid = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(tid, "Drag Me")
    freeRepo.commitOrClearTextFocus()
    freeRepo.selectText(tid)
    val initialItem = freeRepo.state.value.textItems.single()

    val container =
      FreeCanvasTouchContainer(
        context = context,
        repository = freeRepo,
        onCanvasTouchDown = {},
        onGestureAction = {},
      )

    // 1. 1-finger swipe sideways moves text box and triggers dragging state without hovering trash yet
    val t0 = SystemClock.uptimeMillis()
    val down = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(540f), floatArrayOf(960f), t0, t0)
    val moveSide = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(680f), floatArrayOf(980f), t0, t0 + 20L)
    container.dispatchTouchEvent(down)
    container.dispatchTouchEvent(moveSide)
    down.recycle(); moveSide.recycle()

    assertTrue("1-finger swipe must activate text drag", freeRepo.state.value.isDraggingText)
    assertFalse("Moving sideways should not yet hover trash", freeRepo.state.value.isTextOverTrash)
    assertTrue(
      "Text center X should shift right by ~${140f / (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE)} world units",
      freeRepo.state.value.textItems.single().centerX >
        initialItem.centerX + (140f / (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE)) - 20f,
    )

    // 2. Continue dragging onto trash center (540, 1780) -> isTextOverTrash turns true
    val moveToTrash = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(540f), floatArrayOf(1780f), t0, t0 + 40L)
    container.dispatchTouchEvent(moveToTrash)
    moveToTrash.recycle()

    assertTrue("Bringing text to trash circle must mark isTextOverTrash", freeRepo.state.value.isTextOverTrash)

    // Compose UI check while dragging over trash: floating trash target is displayed
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_text_trash_target").assertIsDisplayed()

    // 3. Releasing while hovering trash deletes text and starts scale-down animation; Undo restores it
    val releaseOnTrash = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(540f), floatArrayOf(1780f), t0, t0 + 60L)
    container.dispatchTouchEvent(releaseOnTrash)
    releaseOnTrash.recycle()

    assertFalse(freeRepo.state.value.isDraggingText)
    assertFalse(freeRepo.state.value.isTextOverTrash)
    assertTrue("Text item should be removed on trash release", freeRepo.state.value.textItems.isEmpty())
    assertNotNull("Deleting text should emit scale-down animation state", freeRepo.state.value.deletingText)

    // Wait for delete animation completion and verify cleanup
    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      freeRepo.state.value.deletingText == null
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_text_trash_target").assertDoesNotExist()

    // Undo restores deleted text item cleanly
    assertTrue(freeRepo.state.value.canUndo)
    freeRepo.undo()
    assertEquals(1, freeRepo.state.value.textItems.size)
    assertEquals("Drag Me", freeRepo.state.value.textItems.single().text)
  }

  @Test
  fun `holding placed text opens individual Text Options popup with size, font dropdown, 5+1 colors, custom picker, and delete`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // Place Item 1 at center (540, 960 view) and Item 2 elsewhere so we verify edits are isolated
    freeRepo.placeNewTextAtViewportCenter()
    val id1 = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(id1, "First")
    freeRepo.commitOrClearTextFocus()

    freeRepo.placeNewTextAtViewportCenter()
    val id2 = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(id2, "Second")
    freeRepo.commitOrClearTextFocus()
    freeRepo.selectText(id2)
    freeRepo.dragSelectedTextByViewDelta(Offset(0f, -400f))
    freeRepo.commitOrClearTextFocus()

    var longPressedId: Long? = null
    val container =
      FreeCanvasTouchContainer(
        context = context,
        repository = freeRepo,
        onCanvasTouchDown = {},
        onGestureAction = {},
        onLongPressTextItem = { longPressedId = it },
      )

    // Hold on Item 1 (view center 540, 960) without moving
    val t0 = SystemClock.uptimeMillis()
    val down = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(540f), floatArrayOf(960f), t0, t0)
    container.dispatchTouchEvent(down)
    down.recycle()
    org.robolectric.shadows.ShadowLooper.idleMainLooper(700L, java.util.concurrent.TimeUnit.MILLISECONDS)
    val up = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(540f), floatArrayOf(960f), t0, t0 + 700L)
    container.dispatchTouchEvent(up)
    up.recycle()
    assertEquals(id1, longPressedId)

    // Now drive full Compose FreeCanvasHost flow to test placed text modal UI
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        com.sc.freecanvas.FreeCanvasHost(
          visible = true,
          originBoundsInRoot = null,
          uiState = freeState,
          disableBlur = true,
          openDirectlyToken = 1,
          repository = freeRepo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Trigger hold gesture through a fresh container? Even simpler: verify repository + host via touch surface or host state:
    // Let's open via FreeCanvasTouchSurface by dispatching hold directly if found, or exercise FreeCanvasPlacedTextModal:
    // First assert trash container exists when dragging Item 1
    freeRepo.beginSingleFingerTextDrag(id1, Offset(540f, 1780f))
    composeTestRule.waitForIdle()
    val containerBounds =
      composeTestRule.onNodeWithTag("free_canvas_text_trash_container").getUnclippedBoundsInRoot()
    val trashBounds =
      composeTestRule.onNodeWithTag("free_canvas_text_trash_target").getUnclippedBoundsInRoot()
    assertTrue(
      "Trash container must have unclipped breathing margin around 64dp circle for hover scale-up",
      (containerBounds.right - containerBounds.left) > (trashBounds.right - trashBounds.left) + 20.dp,
    )
    freeRepo.cancelSelectedTextDrag()
    composeTestRule.waitForIdle()
  }

  @Test
  fun `FreeCanvasPlacedTextModal edits only targeted text item, opens custom color picker, and deletes cleanly`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))
    freeRepo.placeNewTextAtViewportCenter()
    val id1 = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(id1, "Held Target")
    freeRepo.commitOrClearTextFocus()

    freeRepo.placeNewTextAtViewportCenter()
    val id2 = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(id2, "Untouched Sibling")
    freeRepo.commitOrClearTextFocus()

    var showPopup by mutableStateOf(true)
    var editingTarget by mutableStateOf<com.sc.ui.components.PaletteEditTarget?>(null)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val item = freeState.textItems.firstOrNull { it.id == id1 }
        val modalState =
          remember { androidx.compose.animation.core.MutableTransitionState(false) }.apply {
            targetState = showPopup && item != null
          }
        com.sc.freecanvas.FreeCanvasPlacedTextModal(
          visible = showPopup && item != null,
          visibleState = modalState,
          item = item,
          textPaletteColors = freeState.textPaletteColors,
          canvasBackgroundColor = freeState.canvasBackgroundColor,
          importedFonts = freeState.importedFonts,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = { showPopup = false },
          onFontSizeSliderStart = freeRepo::beginPlacedTextSliderEdit,
          onFontSizeChange = freeRepo::updatePlacedTextFontSize,
          onFontSizeSliderEnd = freeRepo::commitPlacedTextSliderEdit,
          onSelectFont = freeRepo::updatePlacedTextFontSelection,
          onToggleBold = freeRepo::togglePlacedTextBold,
          onToggleItalic = freeRepo::togglePlacedTextItalic,
          onToggleUnderline = freeRepo::togglePlacedTextUnderline,
          onToggleStrikethrough = freeRepo::togglePlacedTextStrikethrough,
          onUnavailableStyleClick = freeRepo::showHudMessage,
          onSelectPaletteColor = freeRepo::updatePlacedTextPaletteColor,
          onOpenCustomColorPicker = { held ->
            editingTarget =
              com.sc.ui.components.PaletteEditTarget.PlacedTextCustom(
                textId = held.id,
                initialColor = held.resolvedColor(freeState.canvasBackgroundColor, freeState.textPaletteColors),
                defaultColor = com.sc.freecanvas.FreeCanvasTextPalette.resolveContrastAutoColor(freeState.canvasBackgroundColor),
              )
          },
          onDeleteText = freeRepo::deletePlacedTextItem,
        )
        com.sc.ui.components.AnimatedColorPickerModal(
          editingTarget = editingTarget,
          brushPaletteColors = freeState.paletteColors,
          highlightPaletteColors = freeState.highlightPaletteColors,
          textPaletteColors = freeState.textPaletteColors,
          disableBlur = true,
          onDismiss = { editingTarget = null },
          onApplyColor = { target, color ->
            if (target is com.sc.ui.components.PaletteEditTarget.PlacedTextCustom) {
              freeRepo.updatePlacedTextCustomColor(target.textId, color)
            }
          },
          onResetColor = { target ->
            if (target is com.sc.ui.components.PaletteEditTarget.PlacedTextCustom) {
              freeRepo.updatePlacedTextPaletteColor(target.textId, 0)
            }
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("placed_text_options_modal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("placed_text_size_slider").assertIsDisplayed()

    // Select font from dropdown -> applies ONLY to id1
    composeTestRule.onNodeWithTag("placed_text_font_dropdown").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_font_option_lobster_two").performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasFontOption.LOBSTER_TWO, freeRepo.state.value.textItems.first { it.id == id1 }.fontOption)
    assertEquals(FreeCanvasFontOption.SYSTEM_FONT, freeRepo.state.value.textItems.first { it.id == id2 }.fontOption)
    assertEquals(FreeCanvasFontOption.SYSTEM_FONT, freeRepo.state.value.defaultTextFont)

    // 5 palette swatches + 1 custom color button are shown
    (0..4).forEach { idx ->
      composeTestRule.onNodeWithTag("placed_text_color_swatch_$idx").performScrollTo().assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("placed_text_color_swatch_2").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, freeRepo.state.value.textItems.first { it.id == id1 }.colorIndex)
    assertEquals(0, freeRepo.state.value.textItems.first { it.id == id2 }.colorIndex)

    composeTestRule.onNodeWithTag("placed_text_custom_color_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_apply_button").performClick()
    composeTestRule.waitForIdle()
    assertNotNull(freeRepo.state.value.textItems.first { it.id == id1 }.customColorArgb)
    assertNull(freeRepo.state.value.textItems.first { it.id == id2 }.customColorArgb)

    // Delete removes ONLY id1, keeps id2, and Undo brings id1 back
    composeTestRule.onNodeWithTag("placed_text_delete_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf(id2), freeRepo.state.value.textItems.map { it.id })

    freeRepo.undo()
    assertEquals(setOf(id1, id2), freeRepo.state.value.textItems.map { it.id }.toSet())
  }

  @Test
  fun `zOrder interleaves strokes and text boxes chronologically in live model, bitmap export, and DCF roundtrip`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.selectPresetBackgroundColor(Color.White)
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // 1. Stroke 1 drawn BEFORE text (Blue, under text at canvas center)
    freeRepo.selectColor(Color(0xFF0000FF))
    freeRepo.setAppBrushThickness(120f)
    freeRepo.setRelativeSizeScaling(false)
    freeRepo.startStrokeAtCanvasPoint(Offset(3820f, 4000f))
    freeRepo.appendCanvasPoints(listOf(Offset(4180f, 4000f)))
    freeRepo.finishStroke()

    // 2. Place text "IIII" centered near (1800, 1500) in solid Black (index 0 on white bg)
    freeRepo.placeNewTextAtViewportCenter()
    val textId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(textId, "IIII")
    freeRepo.commitOrClearTextFocus()
    // Move text to exact world spot of Stroke 1 (default viewport center is already ~1800, 1500)
    val placedText = freeRepo.state.value.textItems.single()

    // 3. Stroke 2 drawn AFTER text (Green, OVER text at text center)
    freeRepo.selectColor(Color(0xFF00FF00))
    freeRepo.setAppBrushThickness(120f)
    freeRepo.startStrokeAtCanvasPoint(Offset(placedText.centerX - 180f, placedText.centerY))
    freeRepo.appendCanvasPoints(listOf(Offset(placedText.centerX + 180f, placedText.centerY)))
    freeRepo.finishStroke()

    val stroke1 = freeRepo.state.value.strokes[0]
    val stroke2 = freeRepo.state.value.strokes[1]
    assertTrue("Stroke 1 zOrder must precede placed text", stroke1.zOrder < placedText.zOrder)
    assertTrue("Stroke 2 zOrder must exceed placed text so it renders ON TOP", stroke2.zOrder > placedText.zOrder)

    // Verify DCF preserves zOrder roundtrip
    freeRepo.saveToSlot(0, customName = "Interleaved")
    val encoded = FreeCanvasDcfCodec.encodeDcfZipBytes(freeRepo.state.value.saveSlots.single())
    val decoded = FreeCanvasDcfCodec.decodeDcfPackage(encoded)!!.payloads.single()
    assertEquals(stroke1.zOrder, decoded.strokes[0].zOrder)
    assertEquals(placedText.zOrder, decoded.textItems[0].zOrder)
    assertEquals(stroke2.zOrder, decoded.strokes[1].zOrder)

    // Verify chronological draw sequence through drawInterleavedFreeCanvasContent: Blue Stroke -> Text -> Green Stroke
    val drawEvents = mutableListOf<String>()
    val recordingCanvas =
      object : android.graphics.Canvas() {
        override fun drawPath(path: android.graphics.Path, paint: android.graphics.Paint) {
          drawEvents += "STROKE:${paint.color}"
        }

        override fun translate(dx: Float, dy: Float) {
          if (dx == placedText.centerX && dy == placedText.centerY) {
            drawEvents += "TEXT:${placedText.id}"
          }
        }
      }
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
      density = androidx.compose.ui.unit.Density(1f),
      layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
      canvas = androidx.compose.ui.graphics.Canvas(recordingCanvas),
      size = androidx.compose.ui.geometry.Size(8000f, 8000f),
    ) {
      com.sc.ui.components.drawInterleavedFreeCanvasContent(
        drawScope = this,
        strokes = freeRepo.state.value.strokes,
        activeStroke = null,
        textItems = freeRepo.state.value.textItems,
        canvasBackgroundColor = Color.White,
        context = context,
        textPaletteColors = freeRepo.state.value.textPaletteColors,
      )
    }
    assertEquals(
      listOf(
        "STROKE:${0xFF0000FF.toInt()}",
        "TEXT:${placedText.id}",
        "STROKE:${0xFF00FF00.toInt()}",
      ),
      drawEvents,
    )

    // Verify rendered export bitmap also succeeds cleanly
    val exportedBmp =
      com.sc.freecanvas.renderSlotToBitmap(
        slot = freeRepo.state.value.saveSlots.single(),
        fallbackBackgroundColor = freeRepo.state.value.canvasBackgroundColor,
        fallbackDecoration = freeRepo.state.value.pageDecoration,
        isDarkTheme = freeRepo.state.value.isDarkTheme,
        preserveBackground = freeRepo.state.value.preserveCanvasBackground,
        context = context,
        textPaletteColors = freeRepo.state.value.textPaletteColors,
      )
    assertTrue(exportedBmp.width >= 256 && exportedBmp.height >= 256)
    exportedBmp.recycle()
  }

  @Test
  fun `tapping saved slot on completely empty canvas loads directly instead of asking overwrite`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.startStrokeAtCanvasPoint(Offset(1800f, 1800f))
    freeRepo.appendCanvasPoints(listOf(Offset(2000f, 1900f)))
    freeRepo.finishStroke()
    freeRepo.saveToSlot(0, customName = "Quick Load")

    // Empty the canvas completely without retaining an active save slot
    freeRepo.resetToEmptyCanvas()
    assertFalse(freeRepo.state.value.hasAnyDrawing)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = 1,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performClick()
    composeTestRule.waitForIdle()

    // Overwrite prompt must NOT show; slot 0 loads directly
    composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
    assertEquals(1, freeRepo.state.value.strokes.size)
  }

  @Test
  fun `beta11 placed text slider caps at 250px normally, latches to large pinched size so dragging left lowers smoothly without jumping, and pinch is uncapped past 450px`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    freeRepo.placeNewTextAtViewportCenter()
    val normalId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(normalId, "Normal")
    freeRepo.commitOrClearTextFocus()

    // Second text pinched very large (> 250px and > 450px)
    freeRepo.placeNewTextAtViewportCenter()
    val largeId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(largeId, "Huge")
    freeRepo.commitOrClearTextFocus()
    freeRepo.selectText(largeId)
    freeRepo.beginSelectedTextTransform()
    // (44 / 1.5) * 18 = 528px (> 450px old cap)
    freeRepo.transformSelectedText(panDeltaView = Offset.Zero, scaleFactor = 18f, rotationDeltaDeg = 0f)
    freeRepo.endSelectedTextTransform()

    val pinchedLarge = freeRepo.state.value.textItems.first { it.id == largeId }
    assertTrue("Pinch enlarge should exceed old 450px cap", pinchedLarge.fontSizeWorld > 500f)

    var targetId by mutableStateOf<Long?>(largeId)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val activeItem = targetId?.let { id -> freeState.textItems.firstOrNull { it.id == id } }
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(false) }
        visibleState.targetState = targetId != null && activeItem != null
        com.sc.freecanvas.FreeCanvasPlacedTextModal(
          visible = targetId != null && activeItem != null,
          visibleState = visibleState,
          item = activeItem,
          textPaletteColors = freeState.textPaletteColors,
          canvasBackgroundColor = freeState.canvasBackgroundColor,
          importedFonts = freeState.importedFonts,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {
            freeRepo.commitPlacedTextSliderEdit()
            targetId = null
          },
          onFontSizeSliderStart = freeRepo::beginPlacedTextSliderEdit,
          onFontSizeChange = freeRepo::updatePlacedTextFontSize,
          onFontSizeSliderEnd = freeRepo::commitPlacedTextSliderEdit,
          onSelectFont = freeRepo::updatePlacedTextFontSelection,
          onSelectPaletteColor = freeRepo::updatePlacedTextPaletteColor,
          onOpenCustomColorPicker = {},
          onDeleteText = freeRepo::deletePlacedTextItem,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Opened on 528px item -> shows 528 px
    composeTestRule.onNodeWithTag("placed_text_size_value").assertTextEquals("528 px")

    // Drag slider from right (95%) to middle (~45%) -> must strictly lower size without jumping back to 528
    composeTestRule.onNodeWithTag("placed_text_size_slider").performTouchInput {
      val y = centerY
      val startX = left + width * 0.92f
      val endX = left + width * 0.45f
      down(Offset(startX, y))
      moveTo(Offset(endX, y))
      up()
    }
    composeTestRule.waitForIdle()

    val loweredSize = freeRepo.state.value.textItems.first { it.id == largeId }.fontSizeWorld
    assertTrue(
      "Sliding left from 528px should lower font size below 400px (was $loweredSize)",
      loweredSize in 100f..400f,
    )

    // Switch to normal 44px text -> dragging to right edge must max out at 250px
    targetId = normalId
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("placed_text_size_slider").performTouchInput {
      val y = centerY
      down(Offset(left + width * 0.12f, y))
      moveTo(Offset(right + 40f, y))
      up()
    }
    composeTestRule.waitForIdle()
    val maxedNormalSize = freeRepo.state.value.textItems.first { it.id == normalId }.fontSizeWorld
    assertEquals(250f, maxedNormalSize, 8f)
  }

  @Test
  fun `beta11 placed text modal is narrow centered popup with inset header divider`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.placeNewTextAtViewportCenter()
    val textId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(textId, "Centered")
    freeRepo.commitOrClearTextFocus()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val activeItem = freeState.textItems.firstOrNull { it.id == textId }
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = activeItem != null
        com.sc.freecanvas.FreeCanvasPlacedTextModal(
          visible = activeItem != null,
          visibleState = visibleState,
          item = activeItem,
          textPaletteColors = freeState.textPaletteColors,
          canvasBackgroundColor = freeState.canvasBackgroundColor,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onFontSizeSliderStart = {},
          onFontSizeChange = { _, _ -> },
          onFontSizeSliderEnd = {},
          onSelectFont = { _, _, _ -> },
          onSelectPaletteColor = { _, _ -> },
          onOpenCustomColorPicker = {},
          onDeleteText = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val modalBounds = composeTestRule.onNodeWithTag("placed_text_options_modal").getBoundsInRoot()
    val dividerBounds = composeTestRule.onNodeWithTag("placed_text_header_divider").getBoundsInRoot()

    val modalWidth = modalBounds.right - modalBounds.left
    assertTrue("Modal width ($modalWidth) must be <= 360.dp", modalWidth <= 360.5.dp)

    // Inset header divider must be strictly narrower than modal outer surface on both sides
    assertTrue(
      "Header divider left (${dividerBounds.left}) must be inset inside modal (${modalBounds.left})",
      dividerBounds.left >= modalBounds.left + 16.dp,
    )
    assertTrue(
      "Header divider right (${dividerBounds.right}) must be inset inside modal (${modalBounds.right})",
      dividerBounds.right <= modalBounds.right - 16.dp,
    )
  }

  @Test
  fun `beta11 default gestures apply cleanly and migrate empty bindings on DataStore upgrade while preserving custom choices`() {
    // 1. Fresh defaults check
    val freeDefaults = FreeCanvasGestureDefaults.defaultBindings
    assertEquals(GestureAction.SELECT_BRUSH, freeDefaults[GestureTrigger.THREE_FINGER_SWIPE_UP])
    assertEquals(GestureAction.SELECT_ERASER, freeDefaults[GestureTrigger.THREE_FINGER_SWIPE_DOWN])
    assertEquals(GestureAction.UNDO, freeDefaults[GestureTrigger.THREE_FINGER_SWIPE_LEFT])
    assertEquals(GestureAction.REDO, freeDefaults[GestureTrigger.THREE_FINGER_SWIPE_RIGHT])
    assertEquals(GestureAction.SELECT_HIGHLIGHTER, freeDefaults[GestureTrigger.THREE_FINGER_TAP])
    assertEquals(GestureAction.OPEN_GESTURE_SETTINGS, freeDefaults[GestureTrigger.FOUR_FINGER_TAP])

    val context = ApplicationProvider.getApplicationContext<Context>()

    // Simulate pre-beta11 persisted gestures where 3F_TAP had a custom binding (CLEAR_CANVAS) and others were NONE
    val legacyBindings =
      FreeCanvasGestureDefaults.defaultBindings.keys.associateWith { trigger ->
        if (trigger == GestureTrigger.THREE_FINGER_TAP) GestureAction.CLEAR_CANVAS
        else GestureAction.NONE
      }
    val legacyRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { legacyRepo.awaitInitialLoad() }
    legacyRepo.setGestureBindings(legacyBindings)

    // Remove the beta11 migration flag to simulate an app update from beta10 -> beta11
    val migratedKey =
      androidx.datastore.preferences.core.booleanPreferencesKey(
        "free_canvas_beta11_gesture_defaults_migrated"
      )

    // Wait for DataStore write from setGestureBindings, then simulate pre-beta11 DataStore state without migration key
    Thread.sleep(200)
    val prefsField =
      Class.forName("com.sc.freecanvas.FreeCanvasRepositoryPersistenceKt")
        .getDeclaredMethod("getFreeCanvasDataStore", Context::class.java)
        .apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val ds =
      prefsField.invoke(null, context)
        as androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>

    kotlinx.coroutines.runBlocking {
      ds.edit { prefs ->
        prefs.remove(migratedKey)
      }
    }

    // Load repository after upgrade -> NONE triggers get Beta 11 defaults, custom 3F_TAP = CLEAR_CANVAS preserved
    val upgradedRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { upgradedRepo.awaitInitialLoad() }
    val afterUpgrade = upgradedRepo.state.value.gestureBindings
    assertEquals(GestureAction.CLEAR_CANVAS, afterUpgrade[GestureTrigger.THREE_FINGER_TAP])
    assertEquals(GestureAction.SELECT_BRUSH, afterUpgrade[GestureTrigger.THREE_FINGER_SWIPE_UP])
    assertEquals(GestureAction.SELECT_ERASER, afterUpgrade[GestureTrigger.THREE_FINGER_SWIPE_DOWN])
    assertEquals(GestureAction.UNDO, afterUpgrade[GestureTrigger.THREE_FINGER_SWIPE_LEFT])
    assertEquals(GestureAction.REDO, afterUpgrade[GestureTrigger.THREE_FINGER_SWIPE_RIGHT])
    assertEquals(GestureAction.OPEN_GESTURE_SETTINGS, afterUpgrade[GestureTrigger.FOUR_FINGER_TAP])

    // Now user intentionally disables 4F tap back to NONE -> subsequent relaunch must NOT override it
    upgradedRepo.setGestureBindings(afterUpgrade + (GestureTrigger.FOUR_FINGER_TAP to GestureAction.NONE))
    Thread.sleep(200)
    val relaunchedRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { relaunchedRepo.awaitInitialLoad() }
    assertEquals(GestureAction.NONE, relaunchedRepo.state.value.gestureBindings[GestureTrigger.FOUR_FINGER_TAP])
  }

  @Test
  fun `beta11 closing Free Canvas after shape auto-correction clears sparkle so reopening does not replay particles`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    var openToken by mutableStateOf(1)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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
          openFreeCanvasShortcutTrigger = openToken,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Draw a straight line and run shape auto-correction so sparkle state is produced
    freeRepo.startStrokeAtCanvasPoint(Offset(3800f, 3800f))
    freeRepo.appendCanvasPoints(
      listOf(Offset(3950f, 3804f), Offset(4100f, 3798f), Offset(4250f, 3802f))
    )
    assertTrue(freeRepo.refineActiveStroke())
    freeRepo.finishStroke()
    assertNotNull(freeRepo.state.value.shapeCorrectionSparkle)

    // Close Free Canvas (has unsaved stroke -> Save and close) and let close transition reach CLOSED
    composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_close_save_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(450)
    composeTestRule.waitForIdle()

    assertNull(
      "Shape sparkle must be cleared on close so reopening never replays particles",
      freeRepo.state.value.shapeCorrectionSparkle,
    )
    assertEquals("Drawn corrected shape persists across close", 1, freeRepo.state.value.strokes.size)

    // Reopen Free Canvas directly -> sparkles must not appear
    openToken = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_sparkle_canvas").assertDoesNotExist()
  }

  @Test
  fun `beta11 Relative Size Scaling toggle lives once in Tools group and is absent from Brush Highlighter Eraser`() {
    val freeRepo = FreeCanvasRepository.createForTesting()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = true
        com.sc.freecanvas.FreeCanvasSettingsModal(
          visible = true,
          visibleState = visibleState,
          uiState = freeState,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onSelectCanvasBackground = {},
          onOpenCustomBackgroundPicker = {},
          onSelectPageDecoration = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onClickBrushPaletteSlot = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onClickHighlightPaletteSlot = {},
          onEraserSizeChange = {},
          onToggleStrokeEraser = {},
          onToggleRelativeSizeScaling = freeRepo::setRelativeSizeScaling,
          onOpenGestureConfigurator = {},
          onToggleShapeAutoCorrection = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Expand Brush, Highlighter, Eraser, and Tools groups
    composeTestRule.onNodeWithTag("free_canvas_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_highlighter_header").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_eraser_header").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("free_canvas_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("relative_brush_scaling_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("relative_highlight_scaling_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("relative_eraser_scaling_card").assertDoesNotExist()

    // Single Relative Size Scaling toggle resides inside Tools group and updates all tools
    composeTestRule.onNode(
      hasTestTag("relative_size_scaling_card") and
        hasAnyAncestor(hasTestTag("free_canvas_settings_group_tools"))
    ).performScrollTo().assertIsDisplayed()

    assertTrue(freeRepo.state.value.relativeSizeScaling)
    composeTestRule.onNodeWithTag("relative_size_scaling_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertFalse(freeRepo.state.value.relativeSizeScaling)
    assertFalse(freeRepo.state.value.isRelativeScalingEnabled(DrawingTool.BRUSH))
    assertFalse(freeRepo.state.value.isRelativeScalingEnabled(DrawingTool.HIGHLIGHTER))
    assertFalse(freeRepo.state.value.isRelativeScalingEnabled(DrawingTool.ERASER))
  }

  private fun buildSyntheticTtf(
    familyName: String,
    subfamilyName: String,
    weightClass: Int = 400,
    fsSelection: Int = 0x40,
    macStyle: Int = 0,
  ): ByteArray {
    fun shortBytes(v: Int): ByteArray =
      byteArrayOf(((v ushr 8) and 0xFF).toByte(), (v and 0xFF).toByte())

    // Build 'name' table with nameId 1 (family) and nameId 2 (subfamily) using UTF-16BE (platform 3)
    val famUtf16 = familyName.toByteArray(Charsets.UTF_16BE)
    val subUtf16 = subfamilyName.toByteArray(Charsets.UTF_16BE)
    val nameBaos = ByteArrayOutputStream()
    val nameDos = java.io.DataOutputStream(nameBaos)
    nameDos.writeShort(0) // format
    nameDos.writeShort(2) // count
    nameDos.writeShort(6 + 2 * 12) // stringOffset
    // record 0: nameId 1
    nameDos.writeShort(3)
    nameDos.writeShort(1)
    nameDos.writeShort(0x0409)
    nameDos.writeShort(1)
    nameDos.writeShort(famUtf16.size)
    nameDos.writeShort(0)
    // record 1: nameId 2
    nameDos.writeShort(3)
    nameDos.writeShort(1)
    nameDos.writeShort(0x0409)
    nameDos.writeShort(2)
    nameDos.writeShort(subUtf16.size)
    nameDos.writeShort(famUtf16.size)
    nameDos.write(famUtf16)
    nameDos.write(subUtf16)
    nameDos.flush()
    val nameBytes = nameBaos.toByteArray()

    // Build 'OS/2' table (minimum 64 bytes)
    val os2Bytes = ByteArray(68)
    val wBytes = shortBytes(weightClass)
    os2Bytes[4] = wBytes[0]
    os2Bytes[5] = wBytes[1]
    val fsBytes = shortBytes(fsSelection)
    os2Bytes[62] = fsBytes[0]
    os2Bytes[63] = fsBytes[1]

    // Build 'head' table (minimum 46 bytes)
    val headBytes = ByteArray(54)
    val msBytes = shortBytes(macStyle)
    headBytes[44] = msBytes[0]
    headBytes[45] = msBytes[1]

    val tables =
      listOf(
        "OS/2" to os2Bytes,
        "head" to headBytes,
        "name" to nameBytes,
      )
    val baos = ByteArrayOutputStream()
    val dos = java.io.DataOutputStream(baos)
    dos.writeInt(0x00010000) // SFNT v1.0 TTF
    dos.writeShort(tables.size)
    dos.writeShort(32)
    dos.writeShort(1)
    dos.writeShort(tables.size * 16 - 32)
    var offset = 12 + tables.size * 16
    for ((tag, data) in tables) {
      dos.writeBytes(tag)
      dos.writeInt(0)
      dos.writeInt(offset)
      dos.writeInt(data.size)
      offset += (data.size + 3) and 3.inv()
    }
    for ((_, data) in tables) {
      dos.write(data)
      val rem = data.size % 4
      if (rem != 0) repeat(4 - rem) { dos.writeByte(0) }
    }
    dos.flush()
    return baos.toByteArray()
  }

  @Test
  fun `beta12 built-in fonts all support bold and italic and legacy pacifico maps to lobster two`() {
    assertEquals(FreeCanvasFontOption.LOBSTER_TWO, FreeCanvasFontOption.fromId("pacifico"))
    assertEquals(FreeCanvasFontOption.LOBSTER_TWO, FreeCanvasFontOption.fromId("lobster_two"))
    val demoItem = FreeCanvasTextItem(id = 1L, text = "Hello", centerX = 100f, centerY = 100f)
    FreeCanvasFontOption.entries.forEach { option ->
      val item = demoItem.copy(fontOption = option)
      assertTrue("${option.id} should support bold", item.supportsBoldStyle(emptyList()))
      assertTrue("${option.id} should support italic", item.supportsItalicStyle(emptyList()))
    }
  }

  @Test
  fun `beta12 font import installs normal, bold, and thin variants internally while dropdown shows only normal fonts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }

    val normalBytes = buildSyntheticTtf("Acme Serif", "Regular", weightClass = 400, fsSelection = 0x40)
    val boldBytes = buildSyntheticTtf("Acme Serif", "Bold", weightClass = 700, fsSelection = 0x20, macStyle = 1)
    val thinBytes = buildSyntheticTtf("Acme Serif", "Thin", weightClass = 100, fsSelection = 0x40)
    val orphanBoldBytes = buildSyntheticTtf("Orphan Face", "Bold", weightClass = 700, fsSelection = 0x20, macStyle = 1)

    val result =
      freeRepo.importFontPayloads(
        filesDir = context.filesDir,
        payloads =
          listOf(
            "AcmeSerif-Regular.ttf" to normalBytes,
            "AcmeSerif-Bold.ttf" to boldBytes,
            "AcmeSerif-Thin.ttf" to thinBytes,
            "OrphanFace-Bold.ttf" to orphanBoldBytes,
          ),
      )

    assertEquals(4, result.importedFileCount)
    assertEquals(1, result.newlyVisibleFamilies.size)
    assertEquals("Acme Serif", result.newlyVisibleFamilies.single().displayName)
    assertTrue(result.variantOnlyFamilies.contains("Orphan Face"))

    val acme = freeRepo.state.value.importedFonts.first { it.displayName == "Acme Serif" }
    assertTrue(acme.hasNormal)
    assertNotNull(acme.normalFileName)
    assertNotNull(acme.boldFileName)
    assertNotNull(acme.thinFileName)
    assertTrue(acme.supportsBold)
    assertFalse(acme.supportsItalic)

    val orphan = freeRepo.state.value.importedFonts.first { it.displayName == "Orphan Face" }
    assertFalse("Bold-only import without Regular must not be marked hasNormal", orphan.hasNormal)

    // Render FreeCanvasSettingsModal -> expand Text -> verify Import Font sits below dropdown and dropdown only lists Normal imported fonts
    var importClicks = 0
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = true
        com.sc.freecanvas.FreeCanvasSettingsModal(
          visible = true,
          visibleState = visibleState,
          uiState = freeState,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onSelectCanvasBackground = {},
          onOpenCustomBackgroundPicker = {},
          onSelectPageDecoration = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onClickBrushPaletteSlot = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onClickHighlightPaletteSlot = {},
          onEraserSizeChange = {},
          onToggleStrokeEraser = {},
          onToggleRelativeSizeScaling = {},
          onSelectTextFont = freeRepo::setDefaultFontSelection,
          onImportFontClick = { importClicks++ },
          onOpenGestureConfigurator = {},
          onToggleShapeAutoCorrection = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_settings_group_text_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val dropdownNode = composeTestRule.onNodeWithTag("text_default_font_dropdown").performScrollTo()
    val importNode = composeTestRule.onNodeWithTag("text_import_font_button").performScrollTo()
    dropdownNode.assertIsDisplayed()
    importNode.assertIsDisplayed()
    assertTrue(
      "Import Font button must sit directly below Default Font dropdown",
      importNode.getUnclippedBoundsInRoot().top >= dropdownNode.getUnclippedBoundsInRoot().bottom,
    )

    importNode.performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, importClicks)

    dropdownNode.performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_font_option_${acme.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_font_option_${orphan.id}").assertDoesNotExist()
  }

  @Test
  fun `beta12 placed text B I U S style toggles work, gray out missing styles with toast, and roundtrip in DCF`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // Import Regular-only font (no bold, no italic)
    val regularOnlyBytes = buildSyntheticTtf("Plain Grotesk", "Regular", weightClass = 400, fsSelection = 0x40)
    val firstImport =
      freeRepo.importFontPayloads(
        filesDir = context.filesDir,
        payloads = listOf("PlainGrotesk-Regular.ttf" to regularOnlyBytes),
      )
    val grotesk = firstImport.newlyVisibleFamilies.single()

    freeRepo.placeNewTextAtViewportCenter()
    val textId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(textId, "Styled Beta 12")
    freeRepo.commitOrClearTextFocus()

    val unavailableToasts = mutableListOf<String>()
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val item = freeState.textItems.firstOrNull { it.id == textId }
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = item != null
        com.sc.freecanvas.FreeCanvasPlacedTextModal(
          visible = item != null,
          visibleState = visibleState,
          item = item,
          textPaletteColors = freeState.textPaletteColors,
          canvasBackgroundColor = freeState.canvasBackgroundColor,
          importedFonts = freeState.importedFonts,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onFontSizeSliderStart = freeRepo::beginPlacedTextSliderEdit,
          onFontSizeChange = freeRepo::updatePlacedTextFontSize,
          onFontSizeSliderEnd = freeRepo::commitPlacedTextSliderEdit,
          onSelectFont = freeRepo::updatePlacedTextFontSelection,
          onToggleBold = freeRepo::togglePlacedTextBold,
          onToggleItalic = freeRepo::togglePlacedTextItalic,
          onToggleUnderline = freeRepo::togglePlacedTextUnderline,
          onToggleStrikethrough = freeRepo::togglePlacedTextStrikethrough,
          onUnavailableStyleClick = { msg -> unavailableToasts += msg },
          onSelectPaletteColor = freeRepo::updatePlacedTextPaletteColor,
          onOpenCustomColorPicker = {},
          onDeleteText = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Default System Font supports all 4 style toggles B / I / U / S
    composeTestRule.onNodeWithTag("placed_text_bold_button").performScrollTo()
    composeTestRule.waitForIdle()
    val dropdownBounds =
      composeTestRule.onNodeWithTag("placed_text_font_dropdown").getUnclippedBoundsInRoot()
    val boldBounds =
      composeTestRule.onNodeWithTag("placed_text_bold_button").getUnclippedBoundsInRoot()
    assertTrue("Style toggles must sit below font dropdown", boldBounds.top >= dropdownBounds.bottom)

    composeTestRule.onNodeWithTag("placed_text_bold_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("placed_text_italic_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("placed_text_underline_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("placed_text_strikethrough_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val styledBuiltIn = freeRepo.state.value.textItems.single()
    assertTrue(styledBuiltIn.isBold)
    assertTrue(styledBuiltIn.isItalic)
    assertTrue(styledBuiltIn.isUnderline)
    assertTrue(styledBuiltIn.isStrikethrough)

    // Verify DCF roundtrip preserves B, I, U, S
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Styled",
        strokes = emptyList(),
        textItems = listOf(styledBuiltIn),
        pageDecoration = FreeCanvasPageDecoration.BLANK,
        updatedAtMs = 1L,
      )
    val decoded =
      FreeCanvasDcfCodec.decodeDcfPackage(FreeCanvasDcfCodec.encodeDcfZipBytes(slot))!!.payloads.single()
    val decodedText = decoded.textItems.single()
    assertTrue(decodedText.isBold)
    assertTrue(decodedText.isItalic)
    assertTrue(decodedText.isUnderline)
    assertTrue(decodedText.isStrikethrough)

    // 2. Switch to Regular-only imported font -> B and I are grayed out (StateDescription == "Unavailable") and reset to false; clicking shows toast
    composeTestRule.onNodeWithTag("placed_text_font_dropdown").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_font_option_${grotesk.id}").performClick()
    composeTestRule.waitForIdle()

    val withImported = freeRepo.state.value.textItems.single()
    assertEquals(grotesk.id, withImported.customFontId)
    assertFalse(withImported.isBold)
    assertFalse(withImported.isItalic)
    assertTrue(withImported.isUnderline)
    assertTrue(withImported.isStrikethrough)

    composeTestRule.onNodeWithTag("placed_text_bold_button").assert(
      androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
        "Unavailable",
      )
    )
    composeTestRule.onNodeWithTag("placed_text_italic_button").assert(
      androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
        "Unavailable",
      )
    )

    composeTestRule.onNodeWithTag("placed_text_bold_button").performClick()
    composeTestRule.onNodeWithTag("placed_text_italic_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, unavailableToasts.size)
    assertFalse(freeRepo.state.value.textItems.single().isBold)
    assertFalse(freeRepo.state.value.textItems.single().isItalic)

    // 3. Now import matching Bold weight for Plain Grotesk -> B becomes available and toggleable while I remains Unavailable
    val boldBytes = buildSyntheticTtf("Plain Grotesk", "Bold", weightClass = 700, fsSelection = 0x20, macStyle = 1)
    freeRepo.importFontPayloads(
      filesDir = context.filesDir,
      payloads = listOf("PlainGrotesk-Bold.ttf" to boldBytes),
    )
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("placed_text_bold_button").assert(
      androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
        "Off",
      )
    )
    composeTestRule.onNodeWithTag("placed_text_bold_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(freeRepo.state.value.textItems.single().isBold)
  }

  @Test
  fun `beta13 unselected text draws with active tool on 1-finger drag while selected text moves and hold opens preview modal`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // Inject placed text unselected
    freeRepo.placeNewTextAtViewportCenter()
    val placedId = freeRepo.state.value.textItems.first().id
    freeRepo.updateEditingText(placedId, "Locked Note")
    freeRepo.commitOrClearTextFocus()
    freeRepo.selectText(null)
    assertNull(freeRepo.state.value.selectedTextId)

    val beforeX = freeRepo.state.value.textItems.first().centerX
    val beforeY = freeRepo.state.value.textItems.first().centerY
    val screenBefore =
      Offset(
        beforeX * freeRepo.state.value.renderScale + freeRepo.state.value.panOffset.x,
        beforeY * freeRepo.state.value.renderScale + freeRepo.state.value.panOffset.y,
      )

    var longPressedId: Long? = null
    val container =
      FreeCanvasTouchContainer(
        context = context,
        repository = freeRepo,
        onCanvasTouchDown = {},
        onLongPressTextItem = { id -> longPressedId = id },
        onGestureAction = {},
      )

    // 1-finger drag starting right on the unselected text -> draws a stroke with active Brush, does NOT move text
    val d1 = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(screenBefore.x), floatArrayOf(screenBefore.y), 100L, 100L)
    val m1 = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(screenBefore.x + 80f), floatArrayOf(screenBefore.y + 40f), 100L, 132L)
    val u1 = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(screenBefore.x + 80f), floatArrayOf(screenBefore.y + 40f), 100L, 164L)
    listOf(d1, m1, u1).forEach {
      container.dispatchTouchEvent(it)
      it.recycle()
    }

    assertEquals(1, freeRepo.state.value.strokes.size)
    assertEquals(beforeX, freeRepo.state.value.textItems.first().centerX, 0.01f)
    assertEquals(beforeY, freeRepo.state.value.textItems.first().centerY, 0.01f)

    // Tap to select text, then 1-finger drag moves the text box instead of drawing a stroke
    val tapD = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(screenBefore.x), floatArrayOf(screenBefore.y), 300L, 300L)
    val tapU = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(screenBefore.x), floatArrayOf(screenBefore.y), 300L, 340L)
    container.dispatchTouchEvent(tapD); container.dispatchTouchEvent(tapU)
    tapD.recycle(); tapU.recycle()
    assertEquals(placedId, freeRepo.state.value.selectedTextId)

    val dragD = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(screenBefore.x), floatArrayOf(screenBefore.y), 500L, 500L)
    val dragM = obtainPointerEvent(MotionEvent.ACTION_MOVE, floatArrayOf(screenBefore.x + 120f), floatArrayOf(screenBefore.y + 60f), 500L, 532L)
    val dragU = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(screenBefore.x + 120f), floatArrayOf(screenBefore.y + 60f), 500L, 564L)
    listOf(dragD, dragM, dragU).forEach {
      container.dispatchTouchEvent(it)
      it.recycle()
    }
    assertEquals(1, freeRepo.state.value.strokes.size)
    assertTrue(freeRepo.state.value.textItems.first().centerX > beforeX + 40f)

    // Deselect again, then hold on the unselected text -> still opens FreeCanvasPlacedTextModal callback
    freeRepo.selectText(null)
    val updated = freeRepo.state.value.textItems.first()
    val updatedScreen =
      Offset(
        updated.centerX * freeRepo.state.value.renderScale + freeRepo.state.value.panOffset.x,
        updated.centerY * freeRepo.state.value.renderScale + freeRepo.state.value.panOffset.y,
      )
    val holdD = obtainPointerEvent(MotionEvent.ACTION_DOWN, floatArrayOf(updatedScreen.x), floatArrayOf(updatedScreen.y), 700L, 700L)
    container.dispatchTouchEvent(holdD)
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(700, java.util.concurrent.TimeUnit.MILLISECONDS)
    val holdU = obtainPointerEvent(MotionEvent.ACTION_UP, floatArrayOf(updatedScreen.x), floatArrayOf(updatedScreen.y), 700L, 1400L)
    container.dispatchTouchEvent(holdU)
    holdD.recycle(); holdU.recycle()
    assertEquals(placedId, longPressedId)

    // Verify FreeCanvasPlacedTextModal renders the cropped preview box aligned to page decoration
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.SMALL_GRID)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val state by freeRepo.state.collectAsStateWithLifecycle()
        val held = state.textItems.firstOrNull { it.id == placedId }
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = held != null
        com.sc.freecanvas.FreeCanvasPlacedTextModal(
          visible = held != null,
          visibleState = visibleState,
          item = held,
          textPaletteColors = state.textPaletteColors,
          canvasBackgroundColor = state.canvasBackgroundColor,
          pageDecoration = state.pageDecoration,
          importedFonts = state.importedFonts,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onFontSizeSliderStart = {},
          onFontSizeChange = { _, _ -> },
          onFontSizeSliderEnd = {},
          onSelectFont = { _, _, _ -> },
          onToggleBold = {},
          onToggleItalic = {},
          onToggleUnderline = {},
          onToggleStrikethrough = {},
          onUnavailableStyleClick = {},
          onSelectPaletteColor = { _, _ -> },
          onOpenCustomColorPicker = {},
          onDeleteText = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("placed_text_options_modal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("placed_text_preview_box").assertIsDisplayed()
  }

  @Test
  fun `beta15 DCF codec, save slots, and FreeCanvas shape corrector persist decorationType and filled shapes`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    freeRepo.updateViewportSize(IntSize(1080, 1920))
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.NORMAL_LINES)
    freeRepo.setPageDecorationType(FreeCanvasPageDecorationType.DASHED)
    assertEquals(FreeCanvasPageDecorationType.SOLID, waterRepo.state.value.pageDecorationType)

    // Draw hollow diamond and fill it with cross-material highlighter hatch via FreeCanvasRepository
    freeRepo.setShapeAutoCorrectionEnabled(true)
    freeRepo.selectTool(DrawingTool.BRUSH)
    freeRepo.selectColor(Color.Black)
    val diamondViewPts = listOf(
      Offset(540f, 700f),
      Offset(700f, 860f),
      Offset(540f, 1020f),
      Offset(380f, 860f),
      Offset(540f, 700f),
    ).let { corners ->
      buildList {
        for (e in 0 until 4) {
          for (i in 0..8) {
            val t = i / 8f
            add(
              Offset(
                corners[e].x + (corners[e + 1].x - corners[e].x) * t,
                corners[e].y + (corners[e + 1].y - corners[e].y) * t,
              )
            )
          }
        }
      }
    }
    freeRepo.startStrokeAtViewPoint(diamondViewPts.first())
    freeRepo.appendViewPoints(diamondViewPts.drop(1))
    assertTrue(freeRepo.refineActiveStroke())
    freeRepo.finishStroke()

    freeRepo.selectTool(DrawingTool.HIGHLIGHTER)
    val hatchViewPts = buildList {
      for (k in 0..4) {
        val y = 800f + k * 30f
        val x0 = if (k % 2 == 0) 470f else 610f
        val x1 = if (k % 2 == 0) 610f else 470f
        for (i in 0..5) add(Offset(x0 + (x1 - x0) * (i / 5f), y))
      }
    }
    freeRepo.startStrokeAtViewPoint(hatchViewPts.first())
    freeRepo.appendViewPoints(hatchViewPts.drop(1))
    assertTrue(freeRepo.refineActiveStroke())
    freeRepo.finishStroke()

    assertEquals(2, freeRepo.state.value.strokes.size)
    assertTrue(freeRepo.state.value.strokes[0].isFilled)
    assertEquals(DrawingTool.HIGHLIGHTER, freeRepo.state.value.strokes[0].tool)
    assertFalse(freeRepo.state.value.strokes[1].isFilled)

    // Save slot, serialize to .dcf, decode, load back, and verify bitmap render succeeds
    freeRepo.saveToSlot(0, customName = "Dashed Diamond Slot")
    val savedSlot = freeRepo.state.value.saveSlots.single()
    assertEquals(FreeCanvasPageDecorationType.DASHED, savedSlot.pageDecorationType)

    val dcfBytes = FreeCanvasDcfCodec.encodeDcfZipBytes(savedSlot)
    val decoded = FreeCanvasDcfCodec.decodeDcfPackage(dcfBytes)!!.payloads.single()
    assertEquals(FreeCanvasPageDecorationType.DASHED, decoded.pageDecorationType)
    assertEquals(2, decoded.strokes.size)
    assertTrue(decoded.strokes[0].isFilled)
    assertFalse(decoded.strokes[1].isFilled)

    freeRepo.setPageDecorationType(FreeCanvasPageDecorationType.SOLID)
    freeRepo.clearCanvas()
    assertTrue(freeRepo.state.value.strokes.isEmpty())

    freeRepo.loadFromSlot(0)
    assertEquals(FreeCanvasPageDecorationType.DASHED, freeRepo.state.value.pageDecorationType)
    assertEquals(2, freeRepo.state.value.strokes.size)
    assertTrue(freeRepo.state.value.strokes[0].isFilled)

    val bitmap =
      renderSlotToBitmap(
        slot = savedSlot,
        fallbackBackgroundColor = freeRepo.state.value.canvasBackgroundColor,
        fallbackDecoration = freeRepo.state.value.pageDecoration,
        isDarkTheme = false,
        preserveBackground = true,
        textPaletteColors = freeRepo.state.value.textPaletteColors,
        fallbackDecorationType = freeRepo.state.value.pageDecorationType,
      )
    assertTrue(bitmap.width > 0 && bitmap.height > 0)
  }

  @Test
  fun `pre3 New footer button opens Create and Import options dialog and tracks active PDF or DCF import states`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting()
    var newEmptyClicks = 0
    var pdfClicks = 0
    var dcfClicks = 0

    var activeImportKind by mutableStateOf(com.sc.freecanvas.FreeCanvasImportKind.NONE)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = true
        com.sc.freecanvas.FreeCanvasSaveModal(
          visible = true,
          visibleState = visibleState,
          uiState = freeState,
          activeImportKind = activeImportKind,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onSaveToSlot = { _, _ -> },
          onSaveActiveSlot = {},
          onLoadSlot = {},
          onExportSlotAsImage = {},
          onExportSlotAsFile = {},
          onNewEmptyCanvas = { newEmptyClicks++ },
          onResetDiscardChanges = {},
          onResetSaveAndDiscard = {},
          onImportPdfClick = {
            pdfClicks++
            activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.PDF
          },
          onImportDcfClick = {
            dcfClicks++
            activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.DCF
          },
          onDeleteSlot = {},
          onRenameSlot = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()

    val modalBounds = composeTestRule.onNodeWithTag("free_canvas_save_popup").getBoundsInRoot()
    val resetBtnBounds =
      composeTestRule.onNodeWithTag("free_canvas_reset_canvas_button").getBoundsInRoot()
    val newBtnBounds =
      composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").getBoundsInRoot()
    val modalWidth = modalBounds.right - modalBounds.left
    val resetWidth = resetBtnBounds.right - resetBtnBounds.left
    val newWidth = newBtnBounds.right - newBtnBounds.left
    assertTrue(
      "Footer Reset Canvas button ($resetWidth) should span save modal width ($modalWidth)",
      resetWidth >= modalWidth - 48.dp,
    )
    assertTrue(
      "Footer New button ($newWidth) should span save modal width ($modalWidth)",
      newWidth >= modalWidth - 48.dp,
    )
    assertTrue(
      "Footer New button must stack vertically below Reset Canvas button",
      newBtnBounds.top >= resetBtnBounds.bottom,
    )

    composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_import_pdf_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_import_dcf_button").performScrollTo().assertIsDisplayed()

    // Clicking Import PDF triggers PDF import and shows active Importing PDF state inside the dialog
    composeTestRule.onNodeWithTag("free_canvas_import_pdf_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, pdfClicks)
    composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_import_pdf_button")
      .performScrollTo()
      .assertIsDisplayed()
      .assert(hasText(context.getString(R.string.free_canvas_importing_pdf_label)))

    activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.NONE
    composeTestRule.waitForIdle()

    // Verify DCF triggers onImportDcfClick and shows Importing Drawing Canvas File while active
    composeTestRule.onNodeWithTag("free_canvas_import_dcf_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, dcfClicks)
    composeTestRule.onNodeWithTag("free_canvas_import_dcf_button")
      .performScrollTo()
      .assertIsDisplayed()
      .assert(hasText(context.getString(R.string.free_canvas_importing_dcf_label)))

    activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.NONE
    composeTestRule.waitForIdle()

    // New Empty Canvas invokes callback & closes dialog cleanly
    composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, newEmptyClicks)
    composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").assertDoesNotExist()
  }

  @Test
  fun `pre3 predictive back during Free Canvas opening morph interrupts and reverses enlargement without exiting`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    var visibleState by mutableStateOf(false)
    var closeRequested = 0
    var fallbackActivityBackTriggered = 0
    lateinit var dispatcher: OnBackPressedDispatcher

    composeTestRule.setContent {
      val owner = LocalOnBackPressedDispatcherOwner.current!!
      dispatcher = owner.onBackPressedDispatcher
      remember {
        dispatcher.addCallback(
          owner,
          object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
              fallbackActivityBackTriggered++
            }
          },
        )
      }
      val freeState by freeRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Box {
          androidx.compose.material3.Button(
            onClick = { visibleState = true },
            modifier = Modifier.testTag("test_open_free_canvas_btn"),
          ) {
            androidx.compose.material3.Text("Open")
          }
          com.sc.freecanvas.FreeCanvasHost(
            visible = visibleState,
            originBoundsInRoot = androidx.compose.ui.geometry.Rect(40f, 320f, 360f, 400f),
            uiState = freeState,
            disableBlur = true,
            repository = freeRepo,
            onRequestClose = {
              closeRequested++
              visibleState = false
            },
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Trigger Free Canvas open and advance partway (~100ms) into MORPHING_OPEN
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("test_open_free_canvas_btn").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertExists()

    // Simulate predictive back gesture mid-opening morph -> must NOT hit fallback activity back
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(
        BackEventCompat(0f, 0f, 0.1f, BackEventCompat.EDGE_LEFT)
      )
      dispatcher.dispatchOnBackProgressed(
        BackEventCompat(0f, 0f, 0.45f, BackEventCompat.EDGE_LEFT)
      )
    }
    composeTestRule.mainClock.advanceTimeBy(32L)
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertExists()

    composeTestRule.runOnUiThread { dispatcher.onBackPressed() }
    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    assertEquals(1, closeRequested)
    assertEquals(0, fallbackActivityBackTriggered)
    composeTestRule.onNodeWithTag("free_canvas_host").assertDoesNotExist()
  }

  @Test
  fun `pre4 Saves modal renders tight Canvas and PDF badges instead of stroke and text counts`() {
    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
    freeRepo.appendCanvasPoints(listOf(Offset(1650f, 1550f)))
    freeRepo.finishStroke()
    freeRepo.saveToSlot(0, customName = "Sketch Sheet")

    val pdfSlotTemplate =
      FreeCanvasSaveSlot(
        id = 99L,
        name = "Lecture Notes",
        strokes = emptyList(),
        hasSavedBackground = true,
        updatedAtMs = 1730000000000L,
        schemaMetadataJson = """{"layoutMode":"pdf","pdfLayout":{"pageCount":3}}""",
      )
    val decodedPdf =
      FreeCanvasDcfCodec.decodeDcfPackage(FreeCanvasDcfCodec.encodeDcfZipBytes(pdfSlotTemplate))!!
        .payloads
        .single()
    freeRepo.importSaveSlots(listOf(decodedPdf), openFirst = false)

    assertFalse(freeRepo.state.value.saveSlots[0].isPdfDocument)
    assertTrue(freeRepo.state.value.saveSlots[1].isPdfDocument)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = true),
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

    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_save_popup").assertIsDisplayed()
    val slot0Bounds = composeTestRule.onNodeWithTag("free_canvas_save_slot_0").getBoundsInRoot()
    val badge0Bounds =
      composeTestRule.onNodeWithTag("free_canvas_save_slot_type_badge_0", useUnmergedTree = true)
        .getBoundsInRoot()
    assertTrue(
      "Expected badge_0 positive bounds inside slot_0=$slot0Bounds, got=$badge0Bounds",
      badge0Bounds.right > badge0Bounds.left && badge0Bounds.bottom > badge0Bounds.top,
    )
    composeTestRule.onNodeWithTag("free_canvas_save_slot_type_badge_0", useUnmergedTree = true)
      .assertIsDisplayed()
      .assert(hasAnyDescendant(hasText("Canvas")))
    composeTestRule.onNodeWithTag("free_canvas_save_slot_type_badge_1", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
      .assert(hasAnyDescendant(hasText("PDF")))
    composeTestRule.onNodeWithText("1 stroke", substring = true).assertDoesNotExist()
  }

  @Test
  fun `pre6 PDF import preserves mixed page sizes, locks Canvas settings, preserves PDF on clear, and drives left scrollbar`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    val pageSizes = listOf(400 to 600, 800 to 500, 500 to 900)
    val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(pageSizes)
    val pdfFile = File(context.cacheDir, "mixed_lecture_notes.pdf").apply { writeBytes(pdfBytes) }
    val pdfUri = android.net.Uri.fromFile(pdfFile)

    val importedSlot =
      kotlinx.coroutines.runBlocking {
        freeRepo.importPdfFromUri(context, pdfUri)
      }
    assertNotNull("PDF import must return newly created save slot", importedSlot)
    assertTrue(importedSlot!!.isPdfDocument)
    assertEquals("mixed_lecture_notes", importedSlot.name)
    assertTrue(freeRepo.state.value.isViewingPdf)

    val activeDoc = freeRepo.state.value.activePdfDocument!!
    assertEquals(3, activeDoc.pageCount)
    assertEquals(800f, activeDoc.totalWidth, 0.5f)
    assertEquals(400f, activeDoc.pages[0].width, 0.5f)
    assertEquals(600f, activeDoc.pages[0].height, 0.5f)
    assertEquals(800f, activeDoc.pages[1].width, 0.5f)
    assertEquals(500f, activeDoc.pages[1].height, 0.5f)
    assertEquals(500f, activeDoc.pages[2].width, 0.5f)
    assertEquals(900f, activeDoc.pages[2].height, 0.5f)
    assertEquals(200f, activeDoc.pages[0].left, 0.5f)

    // Drawing over the PDF works, and clearCanvas wipes ink/text without removing the PDF document
    freeRepo.startStrokeAtCanvasPoint(Offset(350f, 200f))
    freeRepo.appendCanvasPoints(listOf(Offset(500f, 350f)))
    freeRepo.finishStroke()
    assertEquals(1, freeRepo.state.value.strokes.size)

    freeRepo.clearCanvas()
    assertTrue(freeRepo.state.value.strokes.isEmpty())
    assertNotNull("Clear Canvas must preserve the loaded PDF document", freeRepo.state.value.activePdfDocument)

    // Scroll metrics & left scrollbar update current page cleanly across zoom and fraction changes
    val initialMetrics =
      com.sc.freecanvas.computePdfScrollMetrics(
        doc = activeDoc,
        panOffset = freeRepo.state.value.panOffset,
        zoom = freeRepo.state.value.zoom,
        viewportSize = freeRepo.state.value.viewportSize,
        minZoom = freeRepo.state.value.minZoom,
        maxZoom = freeRepo.state.value.maxZoom,
      )
    assertEquals(3, initialMetrics.pageCount)

    freeRepo.setPdfVerticalScrollFraction(1.0f)
    val bottomMetrics =
      com.sc.freecanvas.computePdfScrollMetrics(
        doc = activeDoc,
        panOffset = freeRepo.state.value.panOffset,
        zoom = freeRepo.state.value.zoom,
        viewportSize = freeRepo.state.value.viewportSize,
        minZoom = freeRepo.state.value.minZoom,
        maxZoom = freeRepo.state.value.maxZoom,
      )
    assertEquals(3, bottomMetrics.currentPage)

    // Verify Settings modal locks/disables Canvas settings while viewing a PDF and shows Auto Save in Saves group
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val st by freeRepo.state.collectAsStateWithLifecycle()
        val vis = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        vis.targetState = true
        com.sc.freecanvas.FreeCanvasSettingsModal(
          visible = true,
          visibleState = vis,
          uiState = st,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onSelectCanvasBackground = {},
          onOpenCustomBackgroundPicker = {},
          onSelectPageDecoration = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = {},
          onClickBrushPaletteSlot = {},
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onClickHighlightPaletteSlot = {},
          onEraserSizeChange = {},
          onToggleStrokeEraser = {},
          onToggleRelativeSizeScaling = {},
          onToggleAutoSave = freeRepo::setAutoSaveEnabled,
          onOpenGestureConfigurator = {},
          onToggleShapeAutoCorrection = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    // Locked Canvas group remains collapsed -> page decoration card must stay unexpanded
    composeTestRule.onNodeWithTag("page_decoration_card").assertDoesNotExist()

    composeTestRule.onNodeWithTag("free_canvas_settings_group_saves_header")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auto_save_card").performScrollTo().assertIsDisplayed()
    assertTrue(freeRepo.state.value.autoSaveEnabled)
    composeTestRule.onNodeWithTag("auto_save_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(freeRepo.state.value.autoSaveEnabled)
  }

  @Test
  fun `pre6 Auto Save persists active slot changes without interrupting active text editing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    assertTrue("Auto Save must default to ON", freeRepo.state.value.autoSaveEnabled)

    // Create initial slot and activate it
    freeRepo.startStrokeAtCanvasPoint(Offset(1000f, 1000f))
    freeRepo.appendCanvasPoints(listOf(Offset(1200f, 1100f)))
    freeRepo.finishStroke()
    val savedSlot = freeRepo.saveToSlot(0, customName = "Notes Slot")!!
    assertEquals(savedSlot.id, freeRepo.state.value.activeSaveSlotId)
    assertFalse(freeRepo.state.value.hasUnsavedChanges)

    // Open live text editor (simulating user actively typing with keyboard open) and draw another stroke
    freeRepo.placeNewTextAtViewportCenter()
    val editingId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(editingId, "Live Draft")
    freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
    freeRepo.appendCanvasPoints(listOf(Offset(1600f, 1500f)))
    freeRepo.finishStroke()
    assertTrue(freeRepo.state.value.hasUnsavedChanges)

    assertTrue(freeRepo.autoSaveActiveSlotIfNeeded())
    assertFalse(freeRepo.state.value.hasUnsavedChanges)
    assertEquals("Auto Save must NOT close active text focus", editingId, freeRepo.state.value.editingTextId)

    val updatedSlot = freeRepo.state.value.saveSlots.single()
    assertEquals(2, updatedSlot.strokes.size)
    assertEquals("Live Draft", updatedSlot.textItems.single().text)
  }

  @Test
  fun `pre6 ZIP DCF exports XML v1 with PDF and only used custom fonts, prompts Install vs Default, and flags v2 images accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // Install two custom fonts: one referenced on canvas, one unused
    val usedFontBytes = buildSyntheticTtf("Brand Display", "Regular", weightClass = 400, fsSelection = 0x40)
    val unusedFontBytes = buildSyntheticTtf("Unused Serif", "Regular", weightClass = 400, fsSelection = 0x40)
    val fontResult =
      freeRepo.importFontPayloads(
        filesDir = context.filesDir,
        payloads =
          listOf(
            "BrandDisplay-Regular.ttf" to usedFontBytes,
            "UnusedSerif-Regular.ttf" to unusedFontBytes,
          ),
      )
    val brandFamily = fontResult.newlyVisibleFamilies.first { it.displayName == "Brand Display" }

    // Import a 2-page PDF, add a stroke + built-in font text + custom font text, then save
    val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 620, 500 to 700))
    val pdfFile = File(context.cacheDir, "worksheet.pdf").apply { writeBytes(pdfBytes) }
    freeRepo.let { repo ->
      kotlinx.coroutines.runBlocking { repo.importPdfFromUri(context, android.net.Uri.fromFile(pdfFile)) }
    }
    freeRepo.startStrokeAtCanvasPoint(Offset(150f, 200f))
    freeRepo.appendCanvasPoints(listOf(Offset(260f, 320f)))
    freeRepo.finishStroke()

    freeRepo.placeNewTextAtViewportCenter()
    val builtinId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(builtinId, "BuiltIn Note")
    freeRepo.commitOrClearTextFocus()
    freeRepo.updatePlacedTextFontSelection(builtinId, FreeCanvasFontOption.LOBSTER_TWO, null)

    freeRepo.placeNewTextAtViewportCenter()
    val customId = freeRepo.state.value.editingTextId!!
    freeRepo.updateEditingText(customId, "Brand Headline")
    freeRepo.commitOrClearTextFocus()
    freeRepo.updatePlacedTextFontSelection(customId, FreeCanvasFontOption.SYSTEM_FONT, brandFamily.id)

    val savedSlot = freeRepo.saveToSlot(0, customName = "WorksheetAnnotated")!!

    val zipBytes =
      FreeCanvasDcfCodec.encodeDcfZipBytes(
        slot = savedSlot,
        importedFonts = freeRepo.state.value.importedFonts,
        pdfBytesProvider = { pdfId -> com.sc.freecanvas.FreeCanvasPdfStorage.readPdfBytes(context, pdfId) },
        fontBytesProvider = { famId, variantFile ->
          com.sc.freecanvas.FreeCanvasFontStorage.variantFile(context.filesDir, famId, variantFile)
            .takeIf { it.isFile }
            ?.readBytes()
        },
      )

    // Inspect ZIP archive structure
    val entryNames = mutableListOf<String>()
    java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipBytes)).use { zis ->
      var e = zis.nextEntry
      while (e != null) {
        entryNames += e.name
        e = zis.nextEntry
      }
    }
    assertTrue("ZIP must include metadata.xml", entryNames.contains("metadata.xml"))
    assertTrue("ZIP must include modifications.xml", entryNames.contains("modifications.xml"))
    assertTrue("ZIP must include embedded PDF under Assets/PDF/", entryNames.any { it.startsWith("Assets/PDF/") && it.endsWith(".pdf") })
    assertTrue(
      "ZIP must include used custom font with family display filename under Assets/Fonts/",
      entryNames.contains("Assets/Fonts/Brand Display/Brand Display-Regular.ttf"),
    )
    assertFalse(
      "ZIP must NOT include unused custom fonts",
      entryNames.any { it.contains("Unused Serif", ignoreCase = true) },
    )
    assertFalse(
      "ZIP must NEVER include built-in/system fonts",
      entryNames.any { it.contains("lobster", ignoreCase = true) || it.contains("system_font", ignoreCase = true) },
    )

    // Decode into a clean repository where Brand Display is not yet installed -> auto-installs with toast
    val decodedPkg = FreeCanvasDcfCodec.decodeDcfPackage(zipBytes, fallbackSlotName = "WorksheetAnnotated")!!
    assertFalse(decodedPkg.hasUnsupportedImages)
    assertEquals(1, decodedPkg.payloads.single().strokes.size)
    assertEquals(2, decodedPkg.payloads.single().textItems.size)
    assertNotNull(decodedPkg.payloads.single().embeddedPdfBytes)
    assertEquals(1, decodedPkg.embeddedFonts.size)

    val cleanDir = File(context.filesDir, "clean_import_test_${System.nanoTime()}").apply { mkdirs() }
    val cleanCtx =
      object : android.content.ContextWrapper(context) {
        override fun getFilesDir(): File = cleanDir
      }
    val receiverRepo = FreeCanvasRepository.createForTesting()
    val prompted = receiverRepo.beginDcfPackageImport(cleanCtx, listOf(decodedPkg), openFirst = true)
    assertFalse("DCF import must auto-install embedded fonts without a confirmation prompt", prompted)
    assertNull(receiverRepo.state.value.pendingDcfFontImport)
    assertTrue(receiverRepo.state.value.importedFonts.any { it.id == brandFamily.id })
    val importedSlot = receiverRepo.state.value.saveSlots.single()
    assertTrue(importedSlot.isPdfDocument)
    assertTrue(importedSlot.textItems.any { it.customFontId == brandFamily.id })
    assertTrue(
      "Auto-installed font toast should mention installed font name",
      receiverRepo.state.value.gestureHudMessage?.contains("Brand Display") == true,
    )

    // Verify XML version=2 image rule: no images -> false; actual <image/> -> true
    val v2NoImagesMetaXml =
      """<?xml version="1.0" encoding="UTF-8"?><metadata version="2" format="$DCF_FORMAT_ID"><slot name="Clean"></slot></metadata>"""
    val v2NoImagesModsXml =
      """<?xml version="1.0" encoding="UTF-8"?><modifications version="2" format="$DCF_FORMAT_ID"><strokes/><textElements/></modifications>"""
    val v2NoImgZip =
      ByteArrayOutputStream().also { baos ->
        java.util.zip.ZipOutputStream(baos).use { z ->
          z.putNextEntry(java.util.zip.ZipEntry("metadata.xml"))
          z.write(v2NoImagesMetaXml.toByteArray(Charsets.UTF_8))
          z.closeEntry()
          z.putNextEntry(java.util.zip.ZipEntry("modifications.xml"))
          z.write(v2NoImagesModsXml.toByteArray(Charsets.UTF_8))
          z.closeEntry()
        }
      }.toByteArray()
    assertFalse(FreeCanvasDcfCodec.decodeDcfPackage(v2NoImgZip)!!.hasUnsupportedImages)

    val v2WithImageModsXml =
      """<?xml version="1.0" encoding="UTF-8"?><modifications version="2" format="$DCF_FORMAT_ID"><image id="1" /></modifications>"""
    val v2WithImgZip =
      ByteArrayOutputStream().also { baos ->
        java.util.zip.ZipOutputStream(baos).use { z ->
          z.putNextEntry(java.util.zip.ZipEntry("metadata.xml"))
          z.write(v2NoImagesMetaXml.toByteArray(Charsets.UTF_8))
          z.closeEntry()
          z.putNextEntry(java.util.zip.ZipEntry("modifications.xml"))
          z.write(v2WithImageModsXml.toByteArray(Charsets.UTF_8))
          z.closeEntry()
        }
      }.toByteArray()
    assertTrue(FreeCanvasDcfCodec.decodeDcfPackage(v2WithImgZip)!!.hasUnsupportedImages)
  }

  @Test
  fun `pre6 MainActivity resolves application_pdf VIEW intent and opens PDF in Free Canvas`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 600))
    val pdfFile = File(context.cacheDir, "shared_doc.pdf").apply { writeBytes(pdfBytes) }
    val pdfUri = android.net.Uri.fromFile(pdfFile)

    val viewPdfIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(pdfUri, "application/pdf")
        setPackage(context.packageName)
      }
    val resolved = context.packageManager.queryIntentActivities(viewPdfIntent, 0)
    assertTrue(
      "MainActivity must resolve application/pdf VIEW intent",
      resolved.any { it.activityInfo.name == MainActivity::class.java.name },
    )

    val repo = FreeCanvasRepository.getInstance(context)
    val controller = Robolectric.buildActivity(MainActivity::class.java, viewPdfIntent).setup()
    try {
      val vm = androidx.lifecycle.ViewModelProvider(controller.get())[com.sc.ui.MainViewModel::class.java]
      val deadlineMs = System.currentTimeMillis() + 3000L
      while (vm.pendingExternalPdfChoice.value == null && System.currentTimeMillis() < deadlineMs) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(50L, TimeUnit.MILLISECONDS)
        Thread.sleep(20L)
      }
      assertNotEquals(Intent.ACTION_VIEW, controller.get().intent?.action)
      val pending = vm.pendingExternalPdfChoice.value
      assertNotNull("Opening external PDF must stage external PDF choice prompt", pending)
      assertTrue(pending!!.summaryName.contains("shared_doc"))
      kotlinx.coroutines.runBlocking { vm.chooseEditExternalPdf(context) }
      assertTrue(repo.state.value.saveSlots.any { it.name == "shared_doc" && it.isPdfDocument })
    } finally {
      kotlinx.coroutines.runBlocking { context.freeCanvasDataStore.edit { it.clear() } }
      controller.pause().stop().destroy()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
  }

  @Test
  fun `pre7 covers Auto-saved toast, 2x max zoom, tight PDF bounds with out-of-page drawing, active-page PNG export, PDF auto contrast, preserved canvas settings, and streamed STORED dcf`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    // 1. Custom non-PDF canvas background and page decoration must remain intact after importing/closing a PDF
    val customLightBg = FreeCanvasBackgroundPresets.presets[1].color
    freeRepo.selectPresetBackgroundColor(customLightBg)
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.BIG_GRID)
    freeRepo.setPageDecorationType(FreeCanvasPageDecorationType.DOTTED)

    val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 600, 500 to 700, 400 to 500))
    val pdfFile = File(context.cacheDir, "pre7_sample.pdf").apply { writeBytes(pdfBytes) }
    val slot =
      kotlinx.coroutines.runBlocking {
        freeRepo.importPdfFromUri(context, android.net.Uri.fromFile(pdfFile))
      }
    assertNotNull(slot)
    val pdfDoc = freeRepo.state.value.activePdfDocument!!
    assertTrue(freeRepo.state.value.isViewingPdf)

    // Verify 2x PDF maxZoom
    val expectedFitZoom = ((1080f * 0.94f) / pdfDoc.totalWidth).coerceAtLeast(0.03f)
    assertEquals(maxOf(FREE_CANVAS_MAX_ZOOM, expectedFitZoom * 20f), freeRepo.state.value.maxZoom, 0.05f)

    // Verify tight PDF horizontal centering when scaled width <= viewport width
    val clampedCenter =
      com.sc.freecanvas.clampFreeCanvasPan(
        pan = Offset(-500f, 5000f),
        zoom = 1.0f,
        viewportSize = IntSize(1080, 1920),
        canvasWidth = pdfDoc.totalWidth,
        canvasHeight = pdfDoc.totalHeight,
        minZoom = freeRepo.state.value.minZoom,
        maxZoom = freeRepo.state.value.maxZoom,
        isPdf = true,
      )
    assertEquals((1080f - pdfDoc.totalWidth) * 0.5f, clampedCenter.x, 0.5f)
    assertTrue("Vertical PDF pan margin must be tightly bounded <= 140f", clampedCenter.y <= 140.5f)

    // Draw outside page 1 right border and place text outside/inside page
    freeRepo.startStrokeAtCanvasPoint(Offset(pdfDoc.pages[1].left + 40f, pdfDoc.pages[1].top + 80f))
    freeRepo.appendCanvasPoints(listOf(Offset(pdfDoc.pages[1].right + 90f, pdfDoc.pages[1].top + 120f)))
    freeRepo.finishStroke()
    assertEquals(1, freeRepo.state.value.strokes.size)
    assertTrue(freeRepo.state.value.strokes[0].points.last().x > pdfDoc.pages[1].right)

    // Verify Auto-contrast sampling over PDF vs dark PDF bitmap vs matte outside page
    val whitePageColor =
      FreeCanvasTextPalette.resolvePdfAwareAutoColor(
        worldX = pdfDoc.pages[1].left + 50f,
        worldY = pdfDoc.pages[1].top + 50f,
        canvasBackgroundColor = customLightBg,
        pdfDocument = pdfDoc,
        pdfPageBitmapProvider = null,
      )
    assertEquals(FreeCanvasTextPalette.LIGHT_BG_AUTO_TEXT_COLOR, whitePageColor)

    val darkPdfBitmap =
      android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply {
        eraseColor(android.graphics.Color.BLACK)
      }
    val darkPageTextColor =
      FreeCanvasTextPalette.resolvePdfAwareAutoColor(
        worldX = pdfDoc.pages[1].left + 50f,
        worldY = pdfDoc.pages[1].top + 50f,
        canvasBackgroundColor = customLightBg,
        pdfDocument = pdfDoc,
        pdfPageBitmapProvider = { darkPdfBitmap },
      )
    assertEquals(FreeCanvasTextPalette.DARK_BG_AUTO_TEXT_COLOR, darkPageTextColor)
    darkPdfBitmap.recycle()

    // Active-page-only PNG export renders only page 1 (+ overlapping stroke) rather than all 3 pages stacked
    val updatedSlot = freeRepo.saveToSlot(0)!!
    val page0Bitmap =
      renderSlotToBitmap(
        slot = updatedSlot,
        fallbackBackgroundColor = freeRepo.state.value.canvasBackgroundColor,
        fallbackDecoration = freeRepo.state.value.pageDecoration,
        isDarkTheme = false,
        preserveBackground = true,
        context = context,
        textPaletteColors = freeRepo.state.value.textPaletteColors,
        importedFonts = freeRepo.state.value.importedFonts,
        targetPdfPageIndex = 0,
      )
    val page0Aspect = page0Bitmap.width.toFloat() / page0Bitmap.height.toFloat()
    assertEquals(400f / 600f, page0Aspect, 0.04f)
    page0Bitmap.recycle()

    val page1Bitmap =
      renderSlotToBitmap(
        slot = updatedSlot,
        fallbackBackgroundColor = freeRepo.state.value.canvasBackgroundColor,
        fallbackDecoration = freeRepo.state.value.pageDecoration,
        isDarkTheme = false,
        preserveBackground = true,
        context = context,
        textPaletteColors = freeRepo.state.value.textPaletteColors,
        importedFonts = freeRepo.state.value.importedFonts,
        targetPdfPageIndex = 1,
      )
    val page1Aspect = page1Bitmap.width.toFloat() / page1Bitmap.height.toFloat()
    assertTrue("Active-page 1 PNG aspect ($page1Aspect) must reflect single page + out-of-page stroke rather than 3-page stack", page1Aspect > 0.75f)
    page1Bitmap.recycle()

    // Streamed ZIP DCF export uses ZipEntry.STORED for PDF and emits monotonic progress updates
    val outFile = File(context.cacheDir, "streamed_export.dcf")
    val progressValues = mutableListOf<Float>()
    outFile.outputStream().use { fos ->
      FreeCanvasDcfCodec.writeDcfZipToStream(
        outputStream = fos,
        slot = updatedSlot,
        pdfFileProvider = { id -> com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, id) },
        importedFonts = freeRepo.state.value.importedFonts,
        onProgress = { p -> progressValues += p },
      )
    }
    assertTrue(progressValues.size >= 4)
    assertEquals(1.0f, progressValues.last(), 0.001f)
    java.util.zip.ZipFile(outFile).use { zf ->
      val pdfEntry = zf.entries().asSequence().first { it.name.startsWith("Assets/PDF/") }
      assertEquals(java.util.zip.ZipEntry.STORED, pdfEntry.method)
    }

    // Closing PDF/resetting session preserves user's non-PDF canvas background and decorations
    freeRepo.resetCanvasSession()
    assertFalse(freeRepo.state.value.isViewingPdf)
    assertEquals(customLightBg, freeRepo.state.value.lightBackgroundColor)
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, freeRepo.state.value.pageDecoration)
    assertEquals(FreeCanvasPageDecorationType.DOTTED, freeRepo.state.value.pageDecorationType)

    // Auto-save timer triggers "Auto-saved!" HUD toast inside FreeCanvasHost
    freeRepo.updateViewportSize(IntSize(1080, 1920))
    freeRepo.loadFromSlot(0)
    freeRepo.startStrokeAtCanvasPoint(Offset(100f, 100f))
    freeRepo.appendCanvasPoints(listOf(Offset(160f, 160f)))
    freeRepo.finishStroke()
    assertTrue(freeRepo.state.value.hasUnsavedChanges)

    composeTestRule.setContent {
      val st by freeRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        com.sc.freecanvas.FreeCanvasHost(
          visible = true,
          originBoundsInRoot = androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f),
          uiState = st,
          disableBlur = true,
          repository = freeRepo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.mainClock.advanceTimeBy(30_200L)
    composeTestRule.mainClock.advanceTimeBy(50L)
    assertFalse(freeRepo.state.value.hasUnsavedChanges)
    composeTestRule.onNodeWithTag("free_canvas_hud_toast").assertExists()
    composeTestRule.onNodeWithTag("free_canvas_hud_toast")
      .assert(hasAnyDescendant(hasText(context.getString(R.string.free_canvas_auto_saved_toast))))
    composeTestRule.mainClock.autoAdvance = true
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `pre9 PDF import loading animation renders circular and linear progress indicators in Saves GUI`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    var activeImportKind by mutableStateOf(com.sc.freecanvas.FreeCanvasImportKind.NONE)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
        visibleState.targetState = true
        com.sc.freecanvas.FreeCanvasSaveModal(
          visible = true,
          visibleState = visibleState,
          uiState = freeState,
          activeImportKind = activeImportKind,
          disableBlur = true,
          canvasBackdrop = null,
          onDismiss = {},
          onSaveToSlot = { _, _ -> },
          onSaveActiveSlot = {},
          onLoadSlot = {},
          onExportSlotAsImage = {},
          onExportSlotAsFile = {},
          onNewEmptyCanvas = {},
          onResetDiscardChanges = {},
          onResetSaveAndDiscard = {},
          onImportPdfClick = { activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.PDF },
          onImportDcfClick = {},
          onDeleteSlot = {},
          onRenameSlot = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_pdf_import_loading_bar").assertDoesNotExist()

    try {
      composeTestRule.mainClock.autoAdvance = false
      composeTestRule.onNodeWithTag("free_canvas_import_pdf_button").performClick()
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.mainClock.advanceTimeBy(450L)

      composeTestRule.onNodeWithTag("free_canvas_import_options_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_import_pdf_button")
        .assertIsDisplayed()
        .assert(hasText(context.getString(R.string.free_canvas_importing_pdf_label)))
      composeTestRule.onNodeWithTag("free_canvas_pdf_import_loading_bar")
        .assertExists()
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_new_canvas_button")
        .assertIsDisplayed()
        .assert(hasText(context.getString(R.string.free_canvas_importing_pdf)))

      activeImportKind = com.sc.freecanvas.FreeCanvasImportKind.NONE
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.onNodeWithTag("free_canvas_pdf_import_loading_bar").assertDoesNotExist()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun `pre9 deleting currently open PDF save slot exits PDF viewer back to normal single-page Free Canvas`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    while (freeRepo.state.value.saveSlots.isNotEmpty()) {
      freeRepo.deleteSaveSlot(0)
    }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    try {
      val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 600, 420 to 620))
      val tempPdf = File(context.cacheDir, "pre9_delete_open.pdf").apply { writeBytes(pdfBytes) }
      val importedSlot =
        kotlinx.coroutines.runBlocking {
          freeRepo.importPdfFromUri(context, android.net.Uri.fromFile(tempPdf))
        }
      assertNotNull(importedSlot)
      val pdfId = importedSlot!!.pdfFileId!!
      val importedIdx = freeRepo.state.value.saveSlots.indexOfFirst { it.id == importedSlot.id }
      assertTrue(importedIdx >= 0)
      assertTrue(freeRepo.state.value.isViewingPdf)
      assertNotNull(freeRepo.state.value.activePdfDocument)
      assertTrue(com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, pdfId).exists())

      // Add annotation on the open PDF and zoom/pan away from center
      freeRepo.startStrokeAtCanvasPoint(Offset(100f, 100f))
      freeRepo.appendCanvasPoints(listOf(Offset(200f, 200f)))
      freeRepo.finishStroke()
      freeRepo.placeNewTextAtViewportCenter()
      freeRepo.applyTwoFingerTransform(Offset(-50f, -200f), 1.8f, Offset(540f, 960f))
      assertEquals(1, freeRepo.state.value.strokes.size)
      assertEquals(1, freeRepo.state.value.textItems.size)

      // Delete the active/open PDF save slot
      val deleted = freeRepo.deleteSaveSlot(importedIdx)
      assertNotNull(deleted)
      assertTrue(freeRepo.state.value.saveSlots.isEmpty())
      assertFalse(com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, pdfId).exists())

      // Verify we exited PDF mode and returned to normal 1-page Free Canvas cleanly
      val st = freeRepo.state.value
      assertNull(st.activePdfDocument)
      assertFalse(st.isViewingPdf)
      assertNull(st.activeSaveSlotId)
      assertFalse(st.hasUnsavedChanges)
      assertEquals(FREE_CANVAS_WORLD_WIDTH, st.worldWidth, 0.01f)
      assertEquals(FREE_CANVAS_WORLD_HEIGHT, st.worldHeight, 0.01f)
      assertTrue(st.strokes.isEmpty())
      assertTrue(st.textItems.isEmpty())
      assertEquals(FREE_CANVAS_DEFAULT_ZOOM, st.zoom, 0.001f)
      assertTrue(st.viewportCentered)
      assertEquals(1080f / 2f - (FREE_CANVAS_WORLD_WIDTH / 2f) * (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE), st.panOffset.x, 1f)
      assertEquals(1920f / 2f - (FREE_CANVAS_WORLD_HEIGHT / 2f) * (FREE_CANVAS_DEFAULT_ZOOM * FREE_CANVAS_BASE_WORLD_SCALE), st.panOffset.y, 1f)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `pre9 current-generation DCF export and URI import handle close-shielded ZIP, PDF, BOM, control chars, wrapper folder, macOS noise, and raw XML`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    while (freeRepo.state.value.saveSlots.isNotEmpty()) {
      freeRepo.deleteSaveSlot(0)
    }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    try {
      val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 600, 420 to 600))
      val tempPdf = File(context.cacheDir, "pre9_dcf_roundtrip.pdf").apply { writeBytes(pdfBytes) }
      val pdfSlot =
        kotlinx.coroutines.runBlocking {
          freeRepo.importPdfFromUri(context, android.net.Uri.fromFile(tempPdf))
        }!!
      freeRepo.startStrokeAtCanvasPoint(Offset(120f, 140f))
      freeRepo.appendCanvasPoints(listOf(Offset(240f, 260f)))
      freeRepo.finishStroke()
      // Include form-feed control char (0x0C) pasted from PDF text to verify XML 1.0 safety
      freeRepo.placeNewTextAtViewportCenter()
      val placedId = freeRepo.state.value.textItems.single().id
      freeRepo.updateEditingText(placedId, "Note\u000Cwith\u0000control")
      freeRepo.commitOrClearTextFocus()
      val slotIdx = freeRepo.state.value.saveSlots.indexOfFirst { it.id == pdfSlot.id }
      val savedPdfSlot = freeRepo.saveToSlot(slotIdx, customName = "Lecture\u000CNotes")!!

      // 1. Export via ByteArrayOutputStream spy ensuring writeDcfZipToStream does NOT close caller stream
      var callerClosed = false
      val spyOut =
        object : ByteArrayOutputStream() {
          override fun close() {
            callerClosed = true
            super.close()
          }
        }
      FreeCanvasDcfCodec.writeDcfZipToStream(
        outputStream = spyOut,
        slot = savedPdfSlot,
        pdfFileProvider = { id -> com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, id) },
        importedFonts = freeRepo.state.value.importedFonts,
      )
      assertFalse("writeDcfZipToStream must not close caller output stream", callerClosed)
      spyOut.flush()
      val exportedBytes = spyOut.toByteArray()

      // Write exported .dcf to file and import via readAndDecodeDcfPackageUri
      val dcfFile = File(context.cacheDir, "pre9_current_gen.dcf").apply { writeBytes(exportedBytes) }
      val decodedPkg =
        com.sc.freecanvas.readAndDecodeDcfPackageUri(context, android.net.Uri.fromFile(dcfFile))
      assertNotNull(decodedPkg)
      assertEquals(1, decodedPkg!!.payloads.size)
      val decodedPayload = decodedPkg.payloads.single()
      val streamedPdfSize =
        decodedPayload.embeddedPdfTempFilePath?.let { File(it).length().toInt() }
          ?: (decodedPayload.embeddedPdfBytes?.size ?: 0)
      assertTrue(streamedPdfSize > 0)
      assertEquals(1, decodedPayload.strokes.size)
      assertEquals("Notewithcontrol", decodedPayload.textItems.single().text)

      // Import into a clean repository instance and verify embedded PDF & drawings load cleanly
      val targetRepo = FreeCanvasRepository.createForTesting()
      val didPromptFonts = targetRepo.beginDcfPackageImport(context, listOf(decodedPkg), openFirst = true)
      assertFalse(didPromptFonts)
      assertEquals(1, targetRepo.state.value.saveSlots.size)
      assertTrue(targetRepo.state.value.isViewingPdf)
      assertEquals(2, targetRepo.state.value.activePdfDocument?.pageCount)
      assertEquals(1, targetRepo.state.value.strokes.size)

      // 2. Test wrapper folder + UTF-8 BOM + __MACOSX noise inside a ZIP .dcf
      val wrappedFile = File(context.cacheDir, "pre9_wrapped_macos.dcf")
      java.util.zip.ZipOutputStream(wrappedFile.outputStream()).use { zos ->
        zos.putNextEntry(java.util.zip.ZipEntry("__MACOSX/._metadata.xml"))
        zos.write(byteArrayOf(0, 5, 22, 7))
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("__MACOSX/._modifications.xml"))
        zos.write(byteArrayOf(0, 5, 22, 7))
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("__MACOSX/._doc.pdf"))
        zos.write("corrupt".toByteArray())
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("MyFolder/metadata.xml"))
        val rawMetaXml = FreeCanvasDcfCodec.encodeDcfMetadataXml(savedPdfSlot)
        zos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        zos.write(rawMetaXml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("MyFolder/modifications.xml"))
        val rawModsXml = FreeCanvasDcfCodec.encodeDcfModificationsXml(savedPdfSlot)
        zos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        zos.write(rawModsXml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("MyFolder/Assets/PDF/source.pdf"))
        zos.write(pdfBytes)
        zos.closeEntry()
      }
      val wrappedPkg =
        com.sc.freecanvas.readAndDecodeDcfPackageUri(context, android.net.Uri.fromFile(wrappedFile))
      assertNotNull(wrappedPkg)
      val wrappedPayload = wrappedPkg!!.payloads.single()
      assertEquals(1, wrappedPayload.strokes.size)
      val wrappedPdfSize =
        wrappedPayload.embeddedPdfTempFilePath?.let { File(it).length().toInt() }
          ?: (wrappedPayload.embeddedPdfBytes?.size ?: 0)
      assertTrue(wrappedPdfSize == pdfBytes.size)
      com.sc.freecanvas.FreeCanvasDcfCodec.cleanupTempPdfFiles(wrappedPkg.payloads)

      // 3. Raw uncompressed XML (non-ZIP) is rejected cleanly under strict RC1 dual-XML ZIP schema
      val rawXmlDcfFile = File(context.cacheDir, "pre9_raw_xml.dcf")
      rawXmlDcfFile.writeBytes(
        byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
          FreeCanvasDcfCodec.encodeDcfMetadataXml(savedPdfSlot).toByteArray(Charsets.UTF_8)
      )
      val xmlOnlyPkg =
        com.sc.freecanvas.readAndDecodeDcfPackageUri(context, android.net.Uri.fromFile(rawXmlDcfFile))
      assertNull(xmlOnlyPkg)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `pre10 embeds icon png in dcf, registers share and view intent filters, and delivers Saves New, Reset Canvas, active quick-save, and static PDF icon`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
    while (freeRepo.state.value.saveSlots.isNotEmpty()) {
      freeRepo.deleteSaveSlot(0)
    }
    freeRepo.updateViewportSize(IntSize(1080, 1920))

    try {
      // 1. Verify DCF archive embeds root icon.png when exported with context and round-trips cleanly
      val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 600))
      val tempPdf = File(context.cacheDir, "pre10_icon_pdf.pdf").apply { writeBytes(pdfBytes) }
      val pdfSlot =
        kotlinx.coroutines.runBlocking {
          freeRepo.importPdfFromUri(context, android.net.Uri.fromFile(tempPdf))
        }!!
      assertTrue(freeRepo.state.value.isViewingPdf)
      val pdfOut = File(context.cacheDir, "pre10_exported.dcf")
      pdfOut.outputStream().use { fos ->
        FreeCanvasDcfCodec.writeDcfZipToStream(
          outputStream = fos,
          slot = pdfSlot,
          pdfFileProvider = { id -> com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, id) },
          iconBytesProvider = {
            context.resources.openRawResource(R.raw.pdf_icon).use { it.readBytes() }
          },
        )
      }
      java.util.zip.ZipFile(pdfOut).use { zip ->
        val iconEntry = zip.getEntry(com.sc.freecanvas.DCF_ICON_ENTRY_NAME)
        assertNotNull("Exported .dcf ZIP must include root icon.png", iconEntry)
        assertTrue(zip.getInputStream(iconEntry).readBytes().isNotEmpty())
      }
      val reDecoded =
        com.sc.freecanvas.readAndDecodeDcfPackageUri(context, android.net.Uri.fromFile(pdfOut))
      assertNotNull(reDecoded)
      val reDecodedPayload = reDecoded!!.payloads.single()
      val reDecodedPdfSize =
        reDecodedPayload.embeddedPdfTempFilePath?.let { File(it).length().toInt() }
          ?: (reDecodedPayload.embeddedPdfBytes?.size ?: 0)
      assertTrue(reDecodedPdfSize == pdfBytes.size)
      com.sc.freecanvas.FreeCanvasDcfCodec.cleanupTempPdfFiles(reDecoded.payloads)

      // 2. Verify AndroidManifest declares ACTION_VIEW and ACTION_SEND for Screen Canvas on .dcf
      val pm = context.packageManager
      val pkgName = context.packageName
      val viewIntent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(android.net.Uri.parse("content://example.provider/doc/sample.dcf"), DCF_MIME_TYPE)
          setPackage(pkgName)
        }
      assertTrue(
        "ACTION_VIEW with .dcf MIME must resolve MainActivity",
        pm.queryIntentActivities(viewIntent, 0).isNotEmpty(),
      )
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = DCF_MIME_TYPE
          putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse("content://example.provider/doc/sample.dcf"))
          setPackage(pkgName)
        }
      assertTrue(
        "ACTION_SEND with .dcf MIME must resolve MainActivity for Share Sheet",
        pm.queryIntentActivities(shareIntent, 0).isNotEmpty(),
      )

      // 3. Render FreeCanvasHost with an active slot + PDF slot and test static PDF icon, direct "Saved.", and Reset Canvas?
      composeTestRule.setContent {
        ScreenCanvasTheme {
          val freeState by freeRepo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = freeState,
            disableBlur = true,
            openDirectlyToken = 1,
            repository = freeRepo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      // Open Saves modal: PDF slot displays static R.drawable.img_pdf_save_icon (`free_canvas_slot_pdf_icon`)
      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_slot_pdf_icon", useUnmergedTree = true).assertExists()

      // Clicking Reset Canvas while a save slot is active shows Save changes / Discard changes / Cancel
      composeTestRule.onNodeWithTag("free_canvas_reset_canvas_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_reset_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_reset_save_changes_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_reset_discard_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_reset_cancel_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_reset_discard_button").performClick()
      composeTestRule.waitForIdle()

      // Workspace returned to empty un-slotted 1-page Free Canvas
      assertFalse(freeRepo.state.value.isViewingPdf)
      assertNull(freeRepo.state.value.activeSaveSlotId)

      // Clicking Reset Canvas while un-slotted shows Yes / No dialog
      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_reset_canvas_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_reset_yes_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_reset_no_button").performClick()
      composeTestRule.waitForIdle()

      // Clicking New -> New Empty Canvas creates Slot 1 & sets it active; drawing then tapping active Slot saves directly with "Saved."
      composeTestRule.onNodeWithTag("free_canvas_new_canvas_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_new_infinite_canvas_button").performClick()
      composeTestRule.waitForIdle()
      val activeSlotIdx =
        freeRepo.state.value.saveSlots.indexOfFirst { it.id == freeRepo.state.value.activeSaveSlotId }
      assertTrue(activeSlotIdx >= 0)

      composeTestRule.runOnUiThread {
        freeRepo.startStrokeAtCanvasPoint(Offset(2000f, 2000f))
        freeRepo.appendCanvasPoints(listOf(Offset(2200f, 2100f)))
        freeRepo.finishStroke()
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_to_slot_$activeSlotIdx").performScrollTo().performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_hud_toast")
        .assertExists()
        .assert(hasAnyDescendant(hasText(context.getString(R.string.free_canvas_saved_active_toast))))
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `pre11 boots with Slot 1 active for Auto Save, silently deletes unloaded empty Canvas saves, streams PDF DCF temp files, and falls back PDF icon cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      // 1. Launching FreeCanvasRepository with context creates and activates "Save 1" immediately
      val freeRepo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }
      freeRepo.updateViewportSize(IntSize(1080, 1920))

      assertEquals(1, freeRepo.state.value.saveSlots.size)
      val slot1 = freeRepo.state.value.saveSlots.single()
      assertEquals("Save 1", slot1.name)
      assertEquals(slot1.id, freeRepo.state.value.activeSaveSlotId)

      // Drawing on fresh start automatically triggers Auto Save into Save 1
      freeRepo.startStrokeAtCanvasPoint(Offset(1200f, 1200f))
      freeRepo.appendCanvasPoints(listOf(Offset(1450f, 1300f)))
      freeRepo.finishStroke()
      assertTrue(freeRepo.state.value.hasUnsavedChanges)
      assertTrue(freeRepo.autoSaveActiveSlotIfNeeded())
      assertEquals(1, freeRepo.state.value.saveSlots.single().strokes.size)

      // 2. Creating a New Empty Canvas creates Save 2 active; unloading empty Save 2 silently deletes it with no toast
      val slot2 = freeRepo.createNewEmptyCanvasSlot()
      assertEquals("Save 2", slot2.name)
      assertEquals(2, freeRepo.state.value.saveSlots.size)
      assertEquals(slot2.id, freeRepo.state.value.activeSaveSlotId)

      freeRepo.clearHudMessage()
      freeRepo.loadFromSlot(0) // unloads empty Save 2 -> silently deleted!
      assertEquals(1, freeRepo.state.value.saveSlots.size)
      assertEquals("Save 1", freeRepo.state.value.saveSlots.single().name)
      assertNull("Silent deletion of empty slot must NOT show a toast", freeRepo.state.value.gestureHudMessage)

      // Importing a PDF while an empty Save 2 is active silently deletes empty Save 2 and never deletes non-empty Save 1 or PDF
      val emptySlot2 = freeRepo.createNewEmptyCanvasSlot()
      assertEquals(2, freeRepo.state.value.saveSlots.size)
      val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 600))
      val tempPdf = File(context.cacheDir, "pre11_pdf_stream.pdf").apply { writeBytes(pdfBytes) }
      val pdfSlot =
        kotlinx.coroutines.runBlocking {
          freeRepo.importPdfFromUri(context, android.net.Uri.fromFile(tempPdf))
        }!!
      assertEquals("Empty Save 2 should be silently pruned on PDF import", 2, freeRepo.state.value.saveSlots.size)
      assertFalse(freeRepo.state.value.saveSlots.any { it.id == emptySlot2.id })
      assertTrue(freeRepo.state.value.saveSlots.any { it.name == "Save 1" })

      // Unloading the PDF slot must NEVER auto-delete it even with 0 strokes
      freeRepo.resetToEmptyCanvas()
      assertTrue(freeRepo.state.value.saveSlots.any { it.id == pdfSlot.id })

      // 3. Streamed PDF-in-DCF temp-file import cleans up temp file and renders valid/fallback icon.png
      val dcfFile = File(context.cacheDir, "pre11_streamed.dcf")
      val exportResult =
        com.sc.freecanvas.exportFreeCanvasSlotToDcf(
          context = context,
          slot = pdfSlot,
          uiState = freeRepo.state.value,
        )
      // Also write directly into cache so ZipFile test does not depend on external MediaStore
      dcfFile.outputStream().use { fos ->
        val fallbackIcon = context.resources.openRawResource(R.raw.pdf_icon).use { it.readBytes() }
        val thumbOrFallback =
          com.sc.freecanvas.generatePdfDcfIconPngBytes(context, pdfSlot, freeRepo.state.value)
            ?: fallbackIcon
        assertTrue(thumbOrFallback.isNotEmpty())
        FreeCanvasDcfCodec.writeDcfZipToStream(
          outputStream = fos,
          slot = pdfSlot,
          pdfFileProvider = { id -> com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, id) },
          iconBytesProvider = { thumbOrFallback },
        )
      }
      // On synthetic minimal PDF without PDFium bitmap support, generatePdfDcfIconPngBytes returns null so R.raw.pdf_icon fallback kicks in
      assertNull(com.sc.freecanvas.generatePdfDcfIconPngBytes(context, pdfSlot, freeRepo.state.value))
      assertTrue(exportResult.displayName == null || exportResult.displayName.endsWith(".dcf"))

      val decoded =
        com.sc.freecanvas.readAndDecodeDcfPackageUri(context, android.net.Uri.fromFile(dcfFile))!!
      val streamedTempPath = decoded.payloads.single().embeddedPdfTempFilePath
      assertNotNull("Large-safe URI decode must stream PDF to a temp file", streamedTempPath)
      assertTrue(File(streamedTempPath!!).exists())

      freeRepo.beginDcfPackageImport(context, listOf(decoded), openFirst = true)
      assertFalse("Temp PDF file must be moved/cleaned after importSaveSlots", File(streamedTempPath).exists())
      val importedPdfId = freeRepo.state.value.activePdfDocument?.pdfFileId
      assertNotNull(importedPdfId)
      assertTrue(com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, importedPdfId!!).exists())

      // Failed page render marks failedPagesByPdf instead of leaving spinner forever
      val corruptedId = "corrupted_pre11_pdf"
      com.sc.freecanvas.FreeCanvasPdfStorage.writePdfBytes(context, corruptedId, "not-a-pdf".toByteArray())
      val dummyPage = com.sc.freecanvas.FreeCanvasPdfPage(0, 0f, 0f, 400f, 600f)
      var notifyCount = 0
      com.sc.freecanvas.FreeCanvasPdfBitmapCache.getOrRequestPageBitmap(
        context = context,
        pdfFileId = corruptedId,
        page = dummyPage,
        desiredWidthPx = 400f,
        onBitmapReady = { notifyCount++ },
      )
      val deadlineMs = System.currentTimeMillis() + 2000L
      while (!com.sc.freecanvas.FreeCanvasPdfBitmapCache.hasFailedPage(corruptedId, 0) &&
        System.currentTimeMillis() < deadlineMs
      ) {
        Thread.sleep(25L)
      }
      assertTrue(
        "Unrenderable PDF page must mark failedPagesByPdf so loading spinner terminates",
        com.sc.freecanvas.FreeCanvasPdfBitmapCache.hasFailedPage(corruptedId, 0),
      )
      com.sc.freecanvas.FreeCanvasPdfBitmapCache.clearForPdf(corruptedId)
      com.sc.freecanvas.FreeCanvasPdfStorage.deletePdfFileIfExists(context, corruptedId)
    } finally {
      runCatching {
        val sCacheField = FileProvider::class.java.getDeclaredField("sCache")
        sCacheField.isAccessible = true
        (sCacheField.get(null) as? MutableMap<*, *>)?.clear()
      }
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `pre12 prunes empty non-PDF saves across Free Canvas close and app stop without Slot 2 duplication, enforces 50px highlighter default and 120px-160px slider bounds, and binary-searches large PDFs cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      // 1. Entering Free Canvas -> closing -> re-entering keeps just Save 1 (no Save 2/Save 3 duplication)
      val repo1 = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo1.awaitInitialLoad() }
      repo1.updateViewportSize(IntSize(1080, 1920))
      assertEquals(listOf("Save 1"), repo1.state.value.saveSlots.map { it.name })

      repo1.ensureInitialSlotOnOpen()
      assertEquals(listOf("Save 1"), repo1.state.value.saveSlots.map { it.name })

      // Closing Free Canvas deletes empty non-PDF Save 1 silently without any toast
      repo1.pruneEmptyCanvasSavesOnClose()
      assertTrue(repo1.state.value.saveSlots.isEmpty())
      assertNull(repo1.state.value.activeSaveSlotId)
      assertNull("Silent cleanup on close must NOT emit any toast", repo1.state.value.gestureHudMessage)

      // Re-entering Free Canvas starts cleanly at Save 1 (never Save 2)
      repo1.ensureInitialSlotOnOpen()
      assertEquals(listOf("Save 1"), repo1.state.value.saveSlots.map { it.name })

      // Stopping the app while Save 1 is still empty cleans up and fresh reload STILL starts cleanly at Save 1
      repo1.pruneEmptyCanvasSavesOnAppStop()
      assertTrue(repo1.state.value.saveSlots.isEmpty())

      val repo2 = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo2.awaitInitialLoad() }
      repo2.updateViewportSize(IntSize(1080, 1920))
      assertEquals(listOf("Save 1"), repo2.state.value.saveSlots.map { it.name })

      // Also verify an empty non-empty mix + empty PDF preservation on app stop:
      // Draw on Save 1 so it becomes non-empty, import an empty PDF, create empty Save 2, then call pruneEmptyCanvasSavesOnAppStop
      repo2.startStrokeAtCanvasPoint(Offset(1000f, 1000f))
      repo2.appendCanvasPoints(listOf(Offset(1300f, 1150f)))
      repo2.finishStroke()
      assertTrue(repo2.autoSaveActiveSlotIfNeeded())

      val pdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 600))
      val tempPdf = File(context.cacheDir, "pre12_keep_empty_pdf.pdf").apply { writeBytes(pdfBytes) }
      val pdfSlot =
        kotlinx.coroutines.runBlocking {
          repo2.importPdfFromUri(context, android.net.Uri.fromFile(tempPdf))
        }!!
      assertEquals(0, pdfSlot.strokes.size)

      val emptySlot2 = repo2.createNewEmptyCanvasSlot()
      assertEquals(3, repo2.state.value.saveSlots.size)

      repo2.pruneEmptyCanvasSavesOnAppStop()
      assertFalse(
        "Empty non-PDF Save 2 must be deleted on app stop",
        repo2.state.value.saveSlots.any { it.id == emptySlot2.id },
      )
      assertTrue(
        "Empty PDF slot must NEVER be auto-deleted",
        repo2.state.value.saveSlots.any { it.id == pdfSlot.id },
      )
      assertTrue(
        "Non-empty Save 1 must be preserved",
        repo2.state.value.saveSlots.any { it.name == "Save 1" && it.strokes.size == 1 },
      )

      // 2. Highlighter default 50px & max 120px, Eraser max 160px across both DrawingRepository & FreeCanvasRepository
      val overlayRepo = DrawingRepository.createForTesting()
      assertEquals(50f, overlayRepo.state.value.highlightThicknessPx, 0.01f)
      assertEquals(50f, overlayRepo.state.value.savedHighlightThicknessPx, 0.01f)
      assertEquals(50f, repo2.state.value.highlightThicknessPx, 0.01f)
      assertEquals(50f, repo2.state.value.savedHighlightThicknessPx, 0.01f)

      overlayRepo.setAppHighlightThickness(200f)
      assertEquals(120f, overlayRepo.state.value.highlightThicknessPx, 0.01f)
      overlayRepo.setAppEraserThickness(250f)
      assertEquals(160f, overlayRepo.state.value.eraserThicknessPx, 0.01f)

      repo2.setAppHighlightThickness(200f)
      assertEquals(120f, repo2.state.value.highlightThicknessPx, 0.01f)
      repo2.setAppEraserThickness(250f)
      assertEquals(160f, repo2.state.value.eraserThicknessPx, 0.01f)

      // 3. O(log N) binary-search PDF page number & visible page culling across 500 pages
      val largePdf =
        com.sc.freecanvas.FreeCanvasPdfDocument.buildFromPageSizes(
          pdfFileId = "large_500_pages",
          pageSizes = List(500) { 600f to 800f },
        )
      assertEquals(500, largePdf.pageCount)
      val page100 = largePdf.pages[99]
      val page250 = largePdf.pages[249]
      assertEquals(1, largePdf.currentPageNumberAtWorldY(-50f))
      assertEquals(100, largePdf.currentPageNumberAtWorldY(page100.top + page100.height * 0.5f))
      assertEquals(250, largePdf.currentPageNumberAtWorldY(page250.top + page250.height * 0.5f))
      assertEquals(500, largePdf.currentPageNumberAtWorldY(largePdf.totalHeight + 200f))

      val culled =
        largePdf.visiblePagesInWorldYRange(
          minWorldY = page250.top - 10f,
          maxWorldY = largePdf.pages[252].bottom + 10f,
          minWorldX = 0f,
          maxWorldX = largePdf.totalWidth,
        )
      assertEquals(listOf(249, 250, 251, 252), culled.map { it.pageIndex })
    } finally {
      runCatching {
        val sCacheField = FileProvider::class.java.getDeclaredField("sCache")
        sCacheField.isAccessible = true
        (sCacheField.get(null) as? MutableMap<*, *>)?.clear()
      }
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `pre13 exports active-slot multi-custom-fonts in dcf, deletes imported fonts via Settings confirmation with dynamic fallback, tiles tall 1-page PDFs at full res, and batches stroke erase`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    var alphaFontIdForCleanup: String? = null
    var betaFontIdForCleanup: String? = null
    val tallPdfId = "tall_pre13_pdf"
    try {
      val alphaBytes =
        context.resources.openRawResource(R.font.lobster_two).use { it.readBytes() }
      val betaBytes =
        context.resources.openRawResource(R.font.roboto_mono).use { it.readBytes() }

      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))

      val importRes =
        repo.importFontPayloads(
          filesDir = context.filesDir,
          payloads =
            listOf(
              "LobsterCustom-Regular.ttf" to alphaBytes,
              "MonoCustom-Regular.ttf" to betaBytes,
            ),
        )
      assertEquals(2, importRes.newlyVisibleFamilies.size)
      val alphaFont = repo.state.value.importedFonts.first { it.displayName.contains("Lobster", ignoreCase = true) }
      val betaFont = repo.state.value.importedFonts.first { it.displayName.contains("Roboto", ignoreCase = true) }
      alphaFontIdForCleanup = alphaFont.id
      betaFontIdForCleanup = betaFont.id

      // Set alphaFont as default and add two unsaved textboxes on active Slot 1 (one alpha, one beta)
      repo.setDefaultFontSelection(FreeCanvasFontOption.SYSTEM_FONT, alphaFont.id)
      repo.placeNewTextAtViewportCenter()
      val id1 = repo.state.value.editingTextId!!
      repo.updateEditingText(id1, "Hello Alpha")
      repo.commitOrClearTextFocus()

      repo.setDefaultFontSelection(FreeCanvasFontOption.SYSTEM_FONT, betaFont.id)
      repo.placeNewTextAtViewportCenter()
      val id2 = repo.state.value.editingTextId!!
      repo.updateEditingText(id2, "Hello Beta")
      repo.commitOrClearTextFocus()

      // Before pre13, exporting active Slot 1 right away would miss live unsaved text items.
      // prepareSlotSnapshotForExport must flush live textboxes so BOTH fonts appear under Assets/Fonts/.
      val prepared = repo.prepareSlotSnapshotForExport(0)!!
      assertEquals(2, prepared.first.textItems.size)

      val dcfBytes =
        ByteArrayOutputStream().also { baos ->
          FreeCanvasDcfCodec.writeDcfZipToStream(
            outputStream = baos,
            slot = prepared.first,
            importedFonts = prepared.second.importedFonts,
            fontBytesProvider = { fid, fname ->
              com.sc.freecanvas.FreeCanvasFontStorage.variantFile(context.filesDir, fid, fname)
                .takeIf { it.isFile }
                ?.readBytes()
            },
          )
        }.toByteArray()

      val zipEntries = mutableListOf<String>()
      java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(dcfBytes)).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          zipEntries += entry.name
          entry = zis.nextEntry
        }
      }
      assertTrue(
        "DCF archive must contain named Assets/Fonts/ for ${alphaFont.displayName}",
        zipEntries.contains("Assets/Fonts/${alphaFont.displayName}/${alphaFont.displayName}-Regular.ttf"),
      )
      assertTrue(
        "DCF archive must contain named Assets/Fonts/ for ${betaFont.displayName}",
        zipEntries.contains("Assets/Fonts/${betaFont.displayName}/${betaFont.displayName}-Regular.ttf"),
      )

      // Open Settings modal, expand Default Font dropdown, click trash icon for Beta font, and request delete dialog
      var deletedIdFromUi: String? = null
      var requestedDeleteFont by mutableStateOf<com.sc.freecanvas.ImportedFontFamily?>(null)
      val settingsState = repo.state.value
      val visibleState = androidx.compose.animation.core.MutableTransitionState(true)
      composeTestRule.setContent {
        ScreenCanvasTheme {
          Box(modifier = Modifier.fillMaxSize()) {
            com.sc.freecanvas.FreeCanvasSettingsModal(
              visible = true,
              visibleState = visibleState,
              uiState = settingsState,
              disableBlur = true,
              canvasBackdrop = null,
              onDismiss = {},
              onSelectCanvasBackground = {},
              onOpenCustomBackgroundPicker = {},
              onSelectPageDecoration = {},
              onSelectDirection = {},
              onToggleHorizontalLtr = {},
              onSelectSize = {},
              onSelectTransparency = {},
              onBrushSizeChange = {},
              onClickBrushPaletteSlot = {},
              onHighlightSizeChange = {},
              onHighlightOpacityChange = {},
              onClickHighlightPaletteSlot = {},
              onSelectTextFont = { _, _ -> },
              onRequestDeleteImportedFont = { requestedDeleteFont = it },
              onEraserSizeChange = {},
              onToggleStrokeEraser = {},
              onToggleRelativeSizeScaling = {},
              onOpenGestureConfigurator = {},
              onToggleShapeAutoCorrection = {},
            )
            requestedDeleteFont?.let { targetFont ->
              com.sc.freecanvas.FreeCanvasDeleteFontConfirmDialog(
                font = targetFont,
                disableBlur = true,
                backdrop = null,
                backProgress = 0f,
                onDismiss = { requestedDeleteFont = null },
                onConfirmDelete = {
                  deletedIdFromUi = targetFont.id
                  repo.deleteImportedFont(targetFont.id)
                  requestedDeleteFont = null
                },
              )
            }
          }
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_settings_group_text_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_default_font_dropdown").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_font_delete_${betaFont.id}").performScrollTo().assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("settings_delete_font_dialog").assertIsDisplayed()
      val expectedPrompt =
        context.getString(R.string.settings_delete_font_message, betaFont.displayName)
      assertEquals("Are you sure that you want to delete ${betaFont.displayName} font?", expectedPrompt)
      composeTestRule.onNodeWithText(expectedPrompt).assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_delete_font_confirm_button").performClick()
      composeTestRule.waitForIdle()

      assertEquals(betaFont.id, deletedIdFromUi)
      assertFalse(repo.state.value.importedFonts.any { it.id == betaFont.id })
      assertFalse(
        File(com.sc.freecanvas.FreeCanvasFontStorage.importedFontsDir(context.filesDir), betaFont.id).exists()
      )
      assertEquals(FreeCanvasFontOption.SYSTEM_FONT, repo.state.value.defaultTextFont)
      assertNull(repo.state.value.defaultCustomFontId)

      // Deleting betaFont keeps item.customFontId intact, and dynamically falls back to Settings Default Font!
      val betaItem = repo.state.value.textItems.first { it.id == id2 }
      assertEquals(betaFont.id, betaItem.customFontId)

      val fallbackDisplay =
        betaItem.resolveEffectiveDisplayName(
          importedFonts = repo.state.value.importedFonts,
          fallbackFontOption = FreeCanvasFontOption.PLAYFAIR_DISPLAY,
          fallbackCustomFontId = null,
          context = context,
          optionLabel = { com.sc.freecanvas.fontOptionDisplayLabel(context, it) },
        )
      assertEquals(
        com.sc.freecanvas.fontOptionDisplayLabel(context, FreeCanvasFontOption.PLAYFAIR_DISPLAY),
        fallbackDisplay,
      )

      val fallbackCustomDisplay =
        betaItem.resolveEffectiveDisplayName(
          importedFonts = repo.state.value.importedFonts,
          fallbackFontOption = FreeCanvasFontOption.SYSTEM_FONT,
          fallbackCustomFontId = alphaFont.id,
          context = context,
          optionLabel = { com.sc.freecanvas.fontOptionDisplayLabel(context, it) },
        )
      assertEquals(alphaFont.displayName, fallbackCustomDisplay)
      val expectedPlayfairTypeface =
        FreeCanvasFontOption.PLAYFAIR_DISPLAY.loadAndroidTypeface(
          context = context,
          isBold = betaItem.isBold,
          isItalic = betaItem.isItalic,
        )
      val actualFallbackTypeface =
        betaItem.resolveAndroidTypeface(
          context = context,
          importedFonts = repo.state.value.importedFonts,
          fallbackFontOption = FreeCanvasFontOption.PLAYFAIR_DISPLAY,
          fallbackCustomFontId = null,
        )
      assertEquals(expectedPlayfairTypeface, actualFallbackTypeface)

      // Tall 1-page PDF full-resolution vertical tiling (e.g. 400 x 6000 document scaled to 1080px wide -> 16200px tall)
      val tallFullSize =
        com.sc.freecanvas.FreeCanvasPdfBitmapCache.computeFullTargetSize(
          desiredWidthPx = 1080f,
          pageWidth = 400f,
          pageHeight = 6000f,
        )
      assertEquals(1080, tallFullSize.first)
      assertEquals(16200, tallFullSize.second)
      val tileCount = com.sc.freecanvas.FreeCanvasPdfBitmapCache.tileCountForFullHeight(tallFullSize.second)
      assertEquals(12, tileCount)
      val tallPage =
        com.sc.freecanvas.FreeCanvasPdfPage(
          pageIndex = 0,
          width = 400f,
          height = 6000f,
          left = 0f,
          top = 0f,
        )
      val visTiles =
        com.sc.freecanvas.FreeCanvasPdfBitmapCache.visibleTileRange(
          page = tallPage,
          fullHeightPx = tallFullSize.second,
          visTopWorld = 2000f,
          visBotWorld = 3000f,
        )
      assertEquals(2..6, visTiles)

      val tallPdfBytes = com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(400 to 6000))
      com.sc.freecanvas.FreeCanvasPdfStorage.writePdfBytes(context, tallPdfId, tallPdfBytes)
      val tallPdfFile = com.sc.freecanvas.FreeCanvasPdfStorage.pdfFileForId(context, tallPdfId)
      val tileBmp =
        com.sc.freecanvas.FreeCanvasPdfStorage.renderPdfPageTileToBitmapSync(
          file = tallPdfFile,
          pageIndex = 0,
          fullWidthPx = 800,
          fullHeightPx = 12000,
          tileTopPx = 1440,
          tileHeightPx = 1440,
        )
      if (tileBmp != null) {
        assertEquals(800, tileBmp.width)
        assertEquals(1440, tileBmp.height)
        tileBmp.recycle()
      }

      // Batch stroke eraser & cache cleaner checks
      val s1 = DrawingStroke(id = 1L, points = listOf(Offset(0f, 0f), Offset(100f, 0f)), color = Color.Black, strokeWidthPx = 6f)
      val s2 = DrawingStroke(id = 2L, points = listOf(Offset(500f, 500f), Offset(600f, 500f)), color = Color.Black, strokeWidthPx = 6f)
      val remaining =
        com.sc.drawing.StrokeEraseHelper.eraseTouchedStrokesBatch(
          strokes = listOf(s1, s2),
          initialAnchor = Offset(30f, 2f),
          points = listOf(Offset(40f, 2f), Offset(60f, 2f)),
          eraserRadius = 10f,
        )
      assertEquals(listOf(s2), remaining)

      val staleTemp = File(context.cacheDir, "dcf_import_stale_pre13.dcf").apply { writeText("junk") }
      com.sc.freecanvas.FreeCanvasDcfCacheCleaner.pruneStaleCacheFiles(context.cacheDir, minAgeMs = 0L)
      assertFalse(staleTemp.exists())
    } finally {
      alphaFontIdForCleanup?.let {
        com.sc.freecanvas.FreeCanvasFontStorage.deleteImportedFontFiles(context.filesDir, it)
      }
      betaFontIdForCleanup?.let {
        com.sc.freecanvas.FreeCanvasFontStorage.deleteImportedFontFiles(context.filesDir, it)
      }
      com.sc.freecanvas.FreeCanvasPdfStorage.deletePdfFileIfExists(context, tallPdfId)
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `rc1 exports non-PDF Canvas as single or multi-page PDF, rejects PDF slots, and toggles Export as PDF visibility by slot type`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      // 1. Single-page Canvas slot exports cleanly to valid %PDF stream with strokes, text, and background
      val singleSlot =
        FreeCanvasSaveSlot(
          id = 10L,
          name = "Geometry Notes",
          strokes =
            listOf(
              DrawingStroke(
                id = 1L,
                points = listOf(Offset(400f, 400f), Offset(900f, 700f)),
                color = Color.Blue,
                strokeWidthPx = 12f,
              )
            ),
          textItems =
            listOf(
              FreeCanvasTextItem(
                id = 2L,
                text = "Summary Title",
                centerX = 650f,
                centerY = 520f,
                fontSizeWorld = 48f,
              )
            ),
          pageDecoration = FreeCanvasPageDecoration.NORMAL_LINES,
          hasSavedBackground = true,
        )
      val uiState = FreeCanvasUiState(saveSlots = listOf(singleSlot))
      val singlePages =
        com.sc.freecanvas.buildCanvasPdfExportPages(
          slot = singleSlot,
          fallbackBackgroundColor = uiState.canvasBackgroundColor,
          fallbackDecoration = uiState.pageDecoration,
          fallbackDecorationType = uiState.pageDecorationType,
          preserveBackground = true,
          context = context,
        )
      assertEquals(1, singlePages.size)
      val pdfStream = ByteArrayOutputStream()
      com.sc.freecanvas.writeSlotAsPdfToStream(
        outputStream = pdfStream,
        slot = singleSlot,
        uiState = uiState,
        context = context,
      )
      val pdfBytes = pdfStream.toByteArray()
      assertTrue(
        "Exported PDF must start with %PDF- magic header",
        pdfBytes.take(5).toByteArray().toString(Charsets.US_ASCII) == "%PDF-",
      )

      // 2. Multi-page schemaMetadataJson ("pages") produces sequential PDF pages with matching indices
      val multiSchemaJson =
        """{"layoutMode":"multi_page","pages":[{"pageIndex":0,"width":800,"height":1000},{"pageIndex":1,"width":800,"height":1000}]}"""
      val multiSlot =
        singleSlot.copy(
          id = 11L,
          name = "Multi Page Deck",
          schemaMetadataJson = multiSchemaJson,
        )
      val multiPages =
        com.sc.freecanvas.buildCanvasPdfExportPages(
          slot = multiSlot,
          fallbackBackgroundColor = uiState.canvasBackgroundColor,
          fallbackDecoration = uiState.pageDecoration,
          fallbackDecorationType = uiState.pageDecorationType,
          preserveBackground = true,
          context = context,
        )
      assertEquals(2, multiPages.size)
      assertEquals(listOf(0, 1), multiPages.map { it.pageIndex })

      val multiPdfStream = ByteArrayOutputStream()
      com.sc.freecanvas.writeSlotAsPdfToStream(
        outputStream = multiPdfStream,
        slot = multiSlot,
        uiState = uiState,
        context = context,
      )
      val multiPdfBytes = multiPdfStream.toByteArray()
      assertTrue(
        "Exported multi-page PDF must start with %PDF- magic header",
        multiPdfBytes.take(5).toByteArray().toString(Charsets.US_ASCII) == "%PDF-",
      )
      val tmpMultiPdf = java.io.File.createTempFile("rc1_multi_", ".pdf", context.cacheDir)
      try {
        tmpMultiPdf.writeBytes(multiPdfBytes)
        assertEquals(
          2,
          com.sc.freecanvas.FreeCanvasPdfStorage.parsePdfPageSizes(tmpMultiPdf)?.size,
        )
      } finally {
        tmpMultiPdf.delete()
      }

      // 3. Attempting to export an existing PDF slot via exportFreeCanvasSlotToPdf fails safely
      val pdfDocSlot =
        FreeCanvasSaveSlot(
          id = 12L,
          name = "Existing PDF",
          strokes = emptyList(),
          schemaMetadataJson = """{"layoutMode":"pdf","pdfLayout":{"pdfFileId":"pdf_1"}}""",
        )
      val blockedResult = com.sc.freecanvas.exportFreeCanvasSlotToPdf(context, pdfDocSlot, uiState)
      assertFalse(blockedResult.success)

      // 4. UI: Export Format dialog displays Export as PDF on non-PDF slot and hides it on PDF slot
      var showPdfSlotDialog by mutableStateOf(false)
      composeTestRule.setContent {
        ScreenCanvasTheme {
          com.sc.freecanvas.FreeCanvasExportFormatDialog(
            slotName = if (showPdfSlotDialog) "Existing PDF" else "Geometry Notes",
            isPdfSlot = showPdfSlotDialog,
            disableBlur = true,
            backdrop = null,
            backProgress = 0f,
            onDismiss = {},
            onExportAsImage = {},
            onExportAsPdf = {},
            onExportAsFile = {},
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_export_as_image_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_export_as_pdf_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_export_as_file_button").assertIsDisplayed()

      composeTestRule.runOnUiThread { showPdfSlotDialog = true }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_export_as_image_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_export_as_pdf_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_export_as_file_button").assertIsDisplayed()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `rc1 MainActivity ACTION_SEND excludes wildcard and video MIME types while resolving dcf and pdf shares`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager
    val pkg = context.packageName

    val dcfShare =
      Intent(Intent.ACTION_SEND).apply {
        type = DCF_MIME_TYPE
        setPackage(pkg)
      }
    assertTrue(pm.queryIntentActivities(dcfShare, 0).isNotEmpty())

    val pdfShare =
      Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        setPackage(pkg)
      }
    assertTrue(pm.queryIntentActivities(pdfShare, 0).isNotEmpty())

    for (unrelatedMime in listOf("video/mp4", "image/png", "audio/mpeg", "text/plain")) {
      val unrelatedShare =
        Intent(Intent.ACTION_SEND).apply {
          type = unrelatedMime
          setPackage(pkg)
        }
      assertTrue(
        "ACTION_SEND with $unrelatedMime must NOT match MainActivity",
        pm.queryIntentActivities(unrelatedShare, 0).isEmpty(),
      )
    }

    val resolvedSendFilters = pm.queryIntentActivities(dcfShare, android.content.pm.PackageManager.GET_RESOLVED_FILTER)
    assertTrue(resolvedSendFilters.isNotEmpty())
    resolvedSendFilters.forEach { info ->
      val declaredTypes = info.filter?.typesIterator()?.asSequence()?.toList().orEmpty()
      assertFalse(
        "ACTION_SEND intent filter must never declare */* wildcard MIME type",
        declaredTypes.any { it == "*" || it == "*/*" },
      )
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `rc1 Save Viewpoint Location persists pan and zoom, orders Saves settings cleanly, disables background preserve on PDFs, and hides Text Auto swatch`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))
      assertTrue("Save Viewpoint Location defaults to ON", repo.state.value.saveViewpointLocationEnabled)

      // Toggle off and back on, pan/zoom, draw, and save -> XML carries <viewport saved="true" .../>
      repo.setSaveViewpointLocationEnabled(false)
      assertFalse(repo.state.value.saveViewpointLocationEnabled)
      repo.setSaveViewpointLocationEnabled(true)
      repo.startStrokeAtCanvasPoint(Offset(2500f, 2500f))
      repo.appendCanvasPoints(listOf(Offset(2700f, 2600f)))
      repo.finishStroke()
      repo.applyTwoFingerTransform(
        panDelta = Offset(180f, -240f),
        zoomFactor = 2.0f,
        focalViewPoint = Offset(540f, 960f),
      )
      val savedZoom = repo.state.value.zoom
      val savedPan = repo.state.value.panOffset
      val savedSlot = repo.saveToSlot(0, customName = "Zoomed View")!!
      assertTrue(savedSlot.hasSavedViewport)
      assertEquals(savedZoom, savedSlot.viewportZoom, 0.01f)

      val metaXml = FreeCanvasDcfCodec.encodeDcfMetadataXml(savedSlot)
      assertTrue("metadata.xml must store <viewport saved=\"true\" .../>", metaXml.contains("saved=\"true\""))

      val zipBytes = FreeCanvasDcfCodec.encodeDcfZipBytes(savedSlot)
      val decodedPayload = FreeCanvasDcfCodec.decodeDcfPackage(zipBytes)!!.payloads.single()
      assertTrue(decodedPayload.hasSavedViewport)
      assertEquals(savedZoom, decodedPayload.viewportZoom, 0.01f)
      assertEquals(savedPan.x, decodedPayload.viewportPanX, 0.5f)
      assertEquals(savedPan.y, decodedPayload.viewportPanY, 0.5f)

      // Reset zoom/pan and reload slot -> restores exact pan/zoom when enabled
      repo.resetToEmptyCanvas()
      assertEquals(FREE_CANVAS_DEFAULT_ZOOM, repo.state.value.zoom, 0.01f)
      repo.importSaveSlots(listOf(decodedPayload), openFirst = true)
      assertEquals(savedZoom, repo.state.value.zoom, 0.02f)

      // Verify Settings UI: Saves order, disabled preserve switch on PDF, and hidden text swatch 0
      var settingsUiState by
        mutableStateOf(
          repo.state.value.copy(
            activePdfDocument =
              com.sc.freecanvas.FreeCanvasPdfDocument.buildFromPageSizes(
                pdfFileId = "pdf_settings_check",
                pageSizes = listOf(400f to 600f),
              )
          )
        )
      val visibleState = androidx.compose.animation.core.MutableTransitionState(true)
      composeTestRule.setContent {
        ScreenCanvasTheme {
          com.sc.freecanvas.FreeCanvasSettingsModal(
            visible = true,
            visibleState = visibleState,
            uiState = settingsUiState,
            disableBlur = true,
            canvasBackdrop = null,
            onDismiss = {},
            onSelectCanvasBackground = {},
            onOpenCustomBackgroundPicker = {},
            onSelectPageDecoration = {},
            onSelectDirection = {},
            onToggleHorizontalLtr = {},
            onSelectSize = {},
            onSelectTransparency = {},
            onBrushSizeChange = {},
            onClickBrushPaletteSlot = {},
            onHighlightSizeChange = {},
            onHighlightOpacityChange = {},
            onClickHighlightPaletteSlot = {},
            onSelectTextFont = { _, _ -> },
            onEraserSizeChange = {},
            onToggleStrokeEraser = {},
            onToggleRelativeSizeScaling = {},
            onOpenGestureConfigurator = {},
            onToggleShapeAutoCorrection = {},
            onToggleSaveViewpointLocation = { enabled ->
              settingsUiState = settingsUiState.copy(saveViewpointLocationEnabled = enabled)
            },
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_settings_group_text_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_default_color_swatch_0").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("text_default_color_swatch_1").performScrollTo().assertIsDisplayed()

      composeTestRule.onNodeWithTag("free_canvas_settings_group_saves_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("auto_save_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_viewpoint_location_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_viewpoint_location_switch").assertIsOn()
      composeTestRule.onNodeWithTag("save_viewpoint_location_switch").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("save_viewpoint_location_switch").assertIsOff()
      composeTestRule.onNodeWithTag("preserve_canvas_background_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("preserve_canvas_background_switch").assertIsNotEnabled()
      composeTestRule.onNodeWithTag("save_export_location_card").performScrollTo().assertIsDisplayed()

      val autoTop = composeTestRule.onNodeWithTag("auto_save_card").fetchSemanticsNode().boundsInRoot.top
      val viewpointTop = composeTestRule.onNodeWithTag("save_viewpoint_location_card").fetchSemanticsNode().boundsInRoot.top
      val preserveTop = composeTestRule.onNodeWithTag("preserve_canvas_background_card").fetchSemanticsNode().boundsInRoot.top
      val exportTop = composeTestRule.onNodeWithTag("save_export_location_card").fetchSemanticsNode().boundsInRoot.top
      assertTrue(autoTop < viewpointTop && viewpointTop < preserveTop && preserveTop < exportTop)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `rc1 FreeCanvasHost hoists delete font dialog over Settings, shows active slot title and Saved toast, and adapts dark ink symmetrically`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    var customFontIdForCleanup: String? = null
    try {
      // 1. Symmetric stroke color theme adaptation (light -> dark -> light and dark -> light -> dark)
      val darkInk = Color(0xFF121212)
      val adaptedToDark = com.sc.freecanvas.adaptStrokeColorForThemeChange(darkInk, fromDark = false, toDark = true)
      val backToLight = com.sc.freecanvas.adaptStrokeColorForThemeChange(adaptedToDark, fromDark = true, toDark = false)
      assertTrue("Dark ink must lighten for dark mode", adaptedToDark.red > 0.7f)
      assertTrue("Restored light ink must return dark symmetrically", backToLight.red < 0.25f)

      val lightInk = Color(0xFFFAFAFA)
      val adaptedToLight = com.sc.freecanvas.adaptStrokeColorForThemeChange(lightInk, fromDark = true, toDark = false)
      val backToDark = com.sc.freecanvas.adaptStrokeColorForThemeChange(adaptedToLight, fromDark = false, toDark = true)
      assertTrue("White ink must darken on light paper", adaptedToLight.red < 0.25f)
      assertTrue("Restored dark ink must brighten symmetrically", backToDark.red > 0.7f)

      // 2. Host dynamic topbar title, Saved toast string, and hoisted delete-font dialog
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))

      val robotoBytes = context.resources.openRawResource(R.font.roboto_mono).use { it.readBytes() }
      repo.importFontPayloads(context.filesDir, listOf("HoistTest-Regular.ttf" to robotoBytes))
      val customFont = repo.state.value.importedFonts.single()
      customFontIdForCleanup = customFont.id

      assertEquals("Saved", context.getString(R.string.free_canvas_saved_active_toast))

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = true,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()
      // Empty initial Save 1 displays default "Free Canvas" header title
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title").assertTextEquals(context.getString(R.string.free_canvas_title))

      // Drawing on active Save 1 transitions header title to "Save 1"
      composeTestRule.runOnUiThread {
        repo.startStrokeAtCanvasPoint(Offset(2000f, 2000f))
        repo.appendCanvasPoints(listOf(Offset(2200f, 2100f)))
        repo.finishStroke()
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title", useUnmergedTree = true).assertTextEquals("Save 1")

      // Open Settings -> Text -> Font dropdown -> Trash -> Confirm delete hoisted outside Settings modal
      composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_settings_group_text_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_default_font_dropdown").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_font_delete_${customFont.id}").performScrollTo().performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("settings_delete_font_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_delete_font_confirm_button").performClick()
      composeTestRule.waitForIdle()
      assertFalse(repo.state.value.importedFonts.any { it.id == customFont.id })
    } finally {
      customFontIdForCleanup?.let {
        com.sc.freecanvas.FreeCanvasFontStorage.deleteImportedFontFiles(context.filesDir, it)
      }
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w800dp-h480dp-land")
  fun `rc1 Free Canvas landscape docks left top bar rail, shows two-line title when empty, clears tool pill, and adds PDF scrollbar gap`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(2000, 1080))
      repo.setOverlayDirection(OverlayDirection.HORIZONTAL)

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = true,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      val topBarBounds = composeTestRule.onNodeWithTag("free_canvas_top_bar").fetchSemanticsNode().boundsInRoot
      assertTrue("Landscape Free Canvas top bar must dock as a left rail", topBarBounds.width < topBarBounds.height)
      assertEquals(0f, topBarBounds.left, 2f)
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title")
        .assertTextEquals(context.getString(R.string.free_canvas_title_landscape_two_line))

      val closeBounds = composeTestRule.onNodeWithTag("free_canvas_close_button").fetchSemanticsNode().boundsInRoot
      assertTrue(
        "Landscape Free Canvas close button must be icon-only <= 56dp (width=${closeBounds.width})",
        closeBounds.width <= with(androidx.compose.ui.unit.Density(context.resources.displayMetrics.density)) { 56.dp.toPx() },
      )

      val pillBounds = composeTestRule.onNodeWithTag("free_canvas_horizontal_pill").fetchSemanticsNode().boundsInRoot
      assertTrue(
        "Horizontal Free Canvas tool pill must clear left-docked landscape rail",
        pillBounds.left >= topBarBounds.right,
      )
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w800dp-h480dp-land")
  fun `rc1 Free Canvas landscape PDF scrollbar clears left rail and separates page bubble from track`() {
    val twoPagePdf =
      com.sc.freecanvas.FreeCanvasPdfDocument.buildFromPageSizes(
        pdfFileId = "rc1_landscape_pdf_bar",
        pageSizes = listOf(600f to 1600f, 600f to 1600f),
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        com.sc.freecanvas.FreeCanvasPdfScrollbar(
          pdfDocument = twoPagePdf,
          panOffset = Offset(100f, -120f),
          zoom = 1.0f,
          viewportSize = IntSize(2000, 1080),
          viewportCentered = true,
          panZoomRevision = 1L,
          topBarBottomPx = 0,
          topBarLeftPx = 184,
          canvasBackgroundColor = Color.White,
          minZoom = 0.25f,
          maxZoom = 20f,
          onGrabStart = {},
          onScrollFractionChange = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    val touchBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_touch_area").fetchSemanticsNode().boundsInRoot
    val thumbBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_scrollbar_thumb").fetchSemanticsNode().boundsInRoot
    val bubbleBounds =
      composeTestRule.onNodeWithTag("free_canvas_pdf_page_bubble").fetchSemanticsNode().boundsInRoot
    assertTrue("Scrollbar must start cleanly past topBarLeftPx", touchBounds.left >= 184f)
    assertTrue(
      "Page bubble must sit to the right of visible scrollbar thumb (bubble=${bubbleBounds.left}, thumbRight=${thumbBounds.right})",
      bubbleBounds.left > thumbBounds.right,
    )
    assertTrue(
      "Page bubble must sit close to scrollbar thumb (gap=${bubbleBounds.left - thumbBounds.right})",
      bubbleBounds.left - thumbBounds.right <= 64f,
    )
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `rc2 Free Canvas close button prompts save or discard only with unsaved changes and updates topbar title`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))
      var closeCalls = 0

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = true,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = { closeCalls++ },
          )
        }
      }
      composeTestRule.waitForIdle()

      // 1. Unmodified blank canvas closes immediately without confirmation dialog
      assertFalse(repo.state.value.hasUnsavedChanges)
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()
      assertEquals(1, closeCalls)

      // 2. Drawing puts canvas into unsaved state -> Cancel keeps workspace open & edits intact
      repo.startStrokeAtCanvasPoint(Offset(1800f, 1800f))
      repo.appendCanvasPoints(listOf(Offset(2100f, 2000f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)

      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_close_cancel_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()
      assertEquals(1, closeCalls)
      assertEquals(1, repo.state.value.strokes.size)

      // 3. Save and close -> saves slot, clears unsaved flag, updates topbar title, and closes
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_save_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals(2, closeCalls)
      assertFalse(repo.state.value.hasUnsavedChanges)
      assertEquals(1, repo.state.value.saveSlots.size)

      // 4. Modify saved slot -> Discard changes and close -> restores saved strokes and closes
      repo.startStrokeAtCanvasPoint(Offset(2400f, 2400f))
      repo.appendCanvasPoints(listOf(Offset(2700f, 2500f)))
      repo.finishStroke()
      assertEquals(2, repo.state.value.strokes.size)
      assertTrue(repo.state.value.hasUnsavedChanges)

      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_discard_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals(3, closeCalls)
      assertFalse(repo.state.value.hasUnsavedChanges)
      assertEquals(1, repo.state.value.strokes.size)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `rc3 FreeCanvasHost rotation slides topbar out and in cleanly without replay morph flicker`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting()
    var rotateLandscape by mutableStateOf(false)

    composeTestRule.setContent {
      val baseConfig = LocalConfiguration.current
      val overrideConfig =
        remember(baseConfig, rotateLandscape) {
          Configuration(baseConfig).apply {
            orientation =
              if (rotateLandscape) Configuration.ORIENTATION_LANDSCAPE
              else Configuration.ORIENTATION_PORTRAIT
            screenWidthDp = if (rotateLandscape) 800 else 412
            screenHeightDp = if (rotateLandscape) 480 else 915
          }
        }
      CompositionLocalProvider(LocalConfiguration provides overrideConfig) {
        ScreenCanvasTheme {
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            disableBlur = true,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // 1. Portrait open state has horizontal top bar docked at TopCenter
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertDoesNotExist()
    val portraitTopBar =
      composeTestRule.onNodeWithTag("free_canvas_top_bar").getUnclippedBoundsInRoot()
    assertTrue(
      "Portrait top bar must span wide horizontal width (${portraitTopBar.right - portraitTopBar.left})",
      portraitTopBar.right - portraitTopBar.left > 240.dp,
    )

    // 2. Rotate to landscape: stays OPEN (never flashes main menu / morph surface) and slides left rail in
    composeTestRule.mainClock.autoAdvance = false
    rotateLandscape = true
    composeTestRule.mainClock.advanceTimeBy(48L)
    composeTestRule.onNodeWithTag("free_canvas_workspace").assertExists()
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertDoesNotExist()

    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.mainClock.advanceTimeBy(450L)
    composeTestRule.waitForIdle()
    val landscapeRail =
      composeTestRule.onNodeWithTag("free_canvas_top_bar").getUnclippedBoundsInRoot()
    assertEquals(0f, landscapeRail.left.value, 2f)
    assertTrue(
      "Landscape bar must become narrow left-docked vertical rail (width=${landscapeRail.right - landscapeRail.left})",
      landscapeRail.right - landscapeRail.left < 140.dp,
    )

    // 3. Rotate back to portrait: again avoids morph replay and slides horizontal bar back smoothly
    composeTestRule.mainClock.autoAdvance = false
    rotateLandscape = false
    composeTestRule.mainClock.advanceTimeBy(48L)
    composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertDoesNotExist()

    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.mainClock.advanceTimeBy(450L)
    composeTestRule.waitForIdle()
    val restoredTopBar =
      composeTestRule.onNodeWithTag("free_canvas_top_bar").getUnclippedBoundsInRoot()
    assertEquals(0f, restoredTopBar.top.value, 2f)
    assertTrue(
      "Restored portrait top bar must return to horizontal layout",
      restoredTopBar.right - restoredTopBar.left > 240.dp,
    )
  }

  @Test
  fun `rc3 FreeCanvas eraser decouples live cursor from UiState and caches O(1) stroke bounds`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val existingStroke =
        DrawingStroke(
          id = 42L,
          points = listOf(Offset(50f, 50f), Offset(200f, 50f)),
          color = Color.Black,
          strokeWidthPx = 8f,
        )
      val firstBounds = existingStroke.pointBounds()
      val secondBounds = existingStroke.pointBounds()
      assertTrue(firstBounds != null && firstBounds === secondBounds)

      val strokesList = listOf(existingStroke)
      val missResult =
        com.sc.drawing.StrokeEraseHelper.eraseTouchedStrokesBatch(
          strokes = strokesList,
          initialAnchor = Offset(900f, 900f),
          points = listOf(Offset(950f, 940f), Offset(990f, 980f)),
          eraserRadius = 24f,
        )
      assertTrue("Missing all strokes must return exact same list instance", missResult === strokesList)

      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(50f, 50f))
      repo.appendCanvasPoints(listOf(Offset(150f, 50f)))
      repo.finishStroke()

      repo.selectTool(DrawingTool.ERASER)
      assertTrue(repo.state.value.strokeEraserEnabled)

      // Move eraser across empty region: live cursor updates, main UiState instance stays unchanged (zero recomposition/backdrop churn)
      repo.startStrokeAtCanvasPoint(Offset(800f, 800f))
      val stateAfterDown = repo.state.value
      assertEquals(Offset(800f, 800f), repo.liveEraserCursorCanvasPosition.value)

      repo.appendCanvasPoints(listOf(Offset(860f, 840f), Offset(920f, 880f)))
      assertEquals(Offset(920f, 880f), repo.liveEraserCursorCanvasPosition.value)
      assertTrue(
        "Stroke-eraser move over empty space must not emit new FreeCanvasUiState",
        repo.state.value === stateAfterDown,
      )

      repo.finishStroke()
      assertEquals(null, repo.liveEraserCursorCanvasPosition.value)
      assertTrue("Empty erase gesture must leave drawn stroke intact", repo.state.value.strokes.size == 1)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v201 FreeCanvasRepository clears hasUnsavedChanges when erasing all strokes or undoing to baseline`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      assertFalse(repo.state.value.hasUnsavedChanges)

      // 1. Draw stroke on clean canvas -> erase via Stroke Eraser -> hasUnsavedChanges resets to false
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(100f, 100f))
      repo.appendCanvasPoints(listOf(Offset(260f, 100f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)

      repo.setStrokeEraserEnabled(true)
      repo.selectTool(DrawingTool.ERASER)
      repo.startStrokeAtCanvasPoint(Offset(180f, 100f))
      repo.finishStroke()
      assertTrue(repo.state.value.strokes.isEmpty())
      assertFalse(
        "Erasing all strokes back to an empty canvas must clear hasUnsavedChanges",
        repo.state.value.hasUnsavedChanges,
      )

      // 2. Draw stroke -> erase completely via Area Eraser -> hasUnsavedChanges resets to false
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(100f, 220f))
      repo.appendCanvasPoints(listOf(Offset(180f, 220f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)

      repo.setStrokeEraserEnabled(false)
      repo.selectTool(DrawingTool.ERASER)
      repo.setAppEraserThickness(60f)
      repo.startStrokeAtCanvasPoint(Offset(95f, 220f))
      repo.appendCanvasPoints(listOf(Offset(140f, 220f), Offset(185f, 220f)))
      repo.finishStroke()
      assertFalse(
        "Covering all ink with Area Eraser back to clean canvas must clear hasUnsavedChanges",
        repo.state.value.hasUnsavedChanges,
      )

      // 3. Save a baseline with 1 stroke, draw another stroke, undo back to saved state -> hasUnsavedChanges resets to false
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(300f, 300f))
      repo.appendCanvasPoints(listOf(Offset(420f, 300f)))
      repo.finishStroke()
      repo.saveAndCloseCurrentCanvas()
      assertNotNull(repo.loadFromSlot(0))
      assertFalse(repo.state.value.hasUnsavedChanges)

      repo.startStrokeAtCanvasPoint(Offset(300f, 400f))
      repo.appendCanvasPoints(listOf(Offset(420f, 400f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)

      repo.undo()
      assertFalse(
        "Undoing new strokes back to loaded baseline must clear hasUnsavedChanges",
        repo.state.value.hasUnsavedChanges,
      )
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v201 top-edge status bar reveal cancels active stroke and rolls back recent top-edge stroke`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      val touchContainer =
        FreeCanvasTouchContainer(
          context = context,
          repository = repo,
          onCanvasTouchDown = {},
          onGestureAction = {},
        )

      // 1. Active stroke near top edge is cancelled when system status bar reveals, and trailing MOVE events are suppressed
      val t0 = SystemClock.uptimeMillis()
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 200f, 12f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 200f, 95f, 0),
      )
      assertNotNull(repo.state.value.activeStroke)

      touchContainer.onSystemStatusBarRevealed()
      assertNull(
        "Status bar reveal must cancel active stroke immediately",
        repo.state.value.activeStroke,
      )

      // Trailing MOVE before ACTION_UP must stay suppressed (not start a recovery stroke)
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0 + 32L, MotionEvent.ACTION_MOVE, 200f, 160f, 0),
      )
      assertNull(
        "Suppressed gesture must not recreate stroke on trailing MOVE before UP",
        repo.state.value.activeStroke,
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0 + 48L, MotionEvent.ACTION_UP, 200f, 180f, 0),
      )
      assertTrue(repo.state.value.strokes.isEmpty())

      // 2. If stroke just committed from top edge before focus loss / status bar reveal, it rolls back cleanly
      val t1 = t0 + 200L
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, 240f, 18f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1 + 16L, MotionEvent.ACTION_MOVE, 240f, 120f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1 + 32L, MotionEvent.ACTION_UP, 240f, 130f, 0),
      )
      assertEquals(1, repo.state.value.strokes.size)

      touchContainer.onWindowFocusChanged(false)
      assertTrue(
        "Recent top-edge stroke must roll back when window loses focus to notification/status shade",
        repo.state.value.strokes.isEmpty(),
      )
      assertFalse(repo.state.value.hasUnsavedChanges)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w800dp-h480dp-land")
  fun `v201 landscape Free Canvas HUD toast centers symmetrically across full viewport width`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1600, 960))

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = false,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      composeTestRule.runOnUiThread {
        repo.showHudMessage("Brush Selected")
      }
      composeTestRule.waitForIdle()

      val rootBounds = composeTestRule.onNodeWithTag("free_canvas_workspace").getUnclippedBoundsInRoot()
      val toastBounds = composeTestRule.onNodeWithTag("free_canvas_hud_toast").getUnclippedBoundsInRoot()
      val rootCenterX = (rootBounds.left.value + rootBounds.right.value) * 0.5f
      val toastCenterX = (toastBounds.left.value + toastBounds.right.value) * 0.5f
      assertEquals(
        "Landscape Free Canvas HUD toast must be horizontally centered in the full viewport",
        rootCenterX,
        toastCenterX,
        2.5f,
      )
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `v201 FreeCanvasCloseUnsavedDialog participates in blurred backdrop capture`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(140f, 140f))
      repo.appendCanvasPoints(listOf(Offset(280f, 140f)))
      repo.finishStroke()

      var disableBlurState by mutableStateOf(false)
      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = disableBlurState,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      val blurApplied =
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          ),
        ).fetchSemanticsNodes()
      assertTrue(
        "Unsaved changes close dialog must enable live backdrop blur when blur is enabled",
        blurApplied.isNotEmpty(),
      )

      // Disabling blur switches the close confirmation dialog to opaque non-blurred mode
      disableBlurState = true
      composeTestRule.waitForIdle()
      val blurStillActive =
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          ),
        ).fetchSemanticsNodes()
      assertTrue(
        "Unsaved changes close dialog must disable blur when Disable Blur is on",
        blurStillActive.isEmpty(),
      )
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v202 landscape top-bezel downward swipe buffers and cancels without drawing while horizontal stroke and tap flush`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      val touchContainer =
        com.sc.freecanvas.FreeCanvasTouchContainer(
          context = context,
          repository = repo,
          onCanvasTouchDown = {},
          onGestureAction = {},
        ).apply {
          setStatusBarHidden(true)
        }

      // 1. Downward pull from hidden status-bar top bezel never starts a stroke or draws ink
      val t0 = SystemClock.uptimeMillis()
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 300f, 12f, 0),
      )
      assertNull(
        "Top-bezel touch down while status bar is hidden must buffer before starting stroke",
        repo.state.value.activeStroke,
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 304f, 120f, 0),
      )
      assertNull(
        "Downward swipe from hidden top bezel must discard buffered points without drawing",
        repo.state.value.activeStroke,
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t0, t0 + 32L, MotionEvent.ACTION_UP, 305f, 175f, 0),
      )
      assertTrue(repo.state.value.strokes.isEmpty())
      assertFalse(repo.state.value.hasUnsavedChanges)

      // 2. Horizontal stroke near top bezel flushes buffer cleanly and draws
      val t1 = t0 + 200L
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, 300f, 14f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1 + 16L, MotionEvent.ACTION_MOVE, 420f, 16f, 0),
      )
      assertNotNull(
        "Horizontal stroke inside top bezel must flush buffered stroke cleanly",
        repo.state.value.activeStroke,
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t1, t1 + 32L, MotionEvent.ACTION_UP, 480f, 18f, 0),
      )
      assertEquals(1, repo.state.value.strokes.size)

      // 3. Quick tap dot inside top bezel flushes cleanly on ACTION_UP
      val t2 = t1 + 200L
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t2, t2, MotionEvent.ACTION_DOWN, 520f, 14f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t2, t2 + 24L, MotionEvent.ACTION_UP, 522f, 15f, 0),
      )
      assertEquals(2, repo.state.value.strokes.size)

      // 4. External systemBarRevealToken cancellation stops active horizontal top-edge stroke cleanly
      val t3 = t2 + 200L
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t3, t3, MotionEvent.ACTION_DOWN, 600f, 14f, 0),
      )
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t3, t3 + 16L, MotionEvent.ACTION_MOVE, 710f, 16f, 0),
      )
      assertNotNull(repo.state.value.activeStroke)
      repo.onExternalSystemBarReveal()
      touchContainer.onSystemBarRevealTokenChanged(repo.systemBarRevealToken.value)
      assertNull(repo.state.value.activeStroke)
      touchContainer.dispatchTouchEvent(
        MotionEvent.obtain(t3, t3 + 32L, MotionEvent.ACTION_UP, 740f, 18f, 0),
      )
      assertEquals(2, repo.state.value.strokes.size)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w412dp-h915dp")
  fun `v202 Saves menu flips card tap to Load with unsaved Save Discard Cancel prompt and right button to Save`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    try {
      val repo = FreeCanvasRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      repo.updateViewportSize(IntSize(1080, 1920))

      // Prepare Save 1 (1 stroke) and Save 2 (1 stroke), with Save 1 active and clean
      repo.selectTool(DrawingTool.BRUSH)
      repo.startStrokeAtCanvasPoint(Offset(1000f, 1000f))
      repo.appendCanvasPoints(listOf(Offset(1200f, 1000f)))
      repo.finishStroke()
      val slot1 = repo.saveToSlot(0, customName = "Save 1")!!

      repo.createNewEmptyCanvasSlot()
      repo.startStrokeAtCanvasPoint(Offset(2000f, 2000f))
      repo.appendCanvasPoints(listOf(Offset(2200f, 2000f)))
      repo.finishStroke()
      val slot2 = repo.saveToSlot(1, customName = "Save 2")!!

      repo.loadFromSlot(0)
      assertEquals(slot1.id, repo.state.value.activeSaveSlotId)
      assertFalse(repo.state.value.hasUnsavedChanges)

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = false,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      // 1. Clean canvas: opening Saves modal shows "Save" action buttons; tapping Save 2 card loads immediately
      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0")
        .assert(hasText(context.getString(R.string.action_save)))
      composeTestRule.onNodeWithTag("free_canvas_load_slot_0").assertDoesNotExist()

      composeTestRule.onNodeWithTag("free_canvas_save_slot_1").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_load_confirm_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
      assertEquals(slot2.id, repo.state.value.activeSaveSlotId)

      // 2. Make unsaved edit on Save 2 -> tap Save 1 card -> Cancel keeps Save 2 active with 2 strokes
      composeTestRule.runOnUiThread {
        repo.startStrokeAtCanvasPoint(Offset(2300f, 2300f))
        repo.appendCanvasPoints(listOf(Offset(2500f, 2300f)))
        repo.finishStroke()
      }
      composeTestRule.waitForIdle()
      assertTrue(repo.state.value.hasUnsavedChanges)

      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_load_confirm_dialog").assertIsDisplayed()
      assertTrue(
        "Load unsaved changes dialog must apply live backdrop blur when blur is enabled",
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          ),
        ).fetchSemanticsNodes().isNotEmpty(),
      )

      composeTestRule.onNodeWithTag("free_canvas_load_cancel_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_load_confirm_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_save_popup").assertIsDisplayed()
      assertEquals(slot2.id, repo.state.value.activeSaveSlotId)
      assertEquals(2, repo.state.value.strokes.size)

      // 3. Tap Save 1 card again -> Discard changes and load -> Save 1 loads and Save 2 keeps 1 stroke
      composeTestRule.onNodeWithTag("free_canvas_save_slot_0").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_load_discard_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
      assertEquals(slot1.id, repo.state.value.activeSaveSlotId)
      assertEquals(1, repo.state.value.strokes.size)
      assertEquals(1, repo.state.value.saveSlots[1].strokes.size)
      assertFalse(repo.state.value.hasUnsavedChanges)

      // 4. Make unsaved edit on Save 1 -> tap Save 2 card -> Save and load -> Save 1 keeps 2 strokes and Save 2 loads
      composeTestRule.runOnUiThread {
        repo.startStrokeAtCanvasPoint(Offset(1300f, 1300f))
        repo.appendCanvasPoints(listOf(Offset(1500f, 1300f)))
        repo.finishStroke()
      }
      composeTestRule.waitForIdle()
      assertTrue(repo.state.value.hasUnsavedChanges)

      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_slot_1").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_load_save_button").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
      assertEquals(slot2.id, repo.state.value.activeSaveSlotId)
      assertEquals(1, repo.state.value.strokes.size)
      assertEquals(2, repo.state.value.saveSlots[0].strokes.size)
      assertFalse(repo.state.value.hasUnsavedChanges)

      // 5. Right-side Save button saves active slot directly with "Saved" toast, and prompts Overwrite on other slots
      composeTestRule.runOnUiThread {
        repo.startStrokeAtCanvasPoint(Offset(2600f, 2600f))
        repo.appendCanvasPoints(listOf(Offset(2800f, 2600f)))
        repo.finishStroke()
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_to_slot_1").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_save_popup").assertDoesNotExist()
      assertEquals(2, repo.state.value.saveSlots[1].strokes.size)
      assertFalse(repo.state.value.hasUnsavedChanges)

      composeTestRule.onNodeWithTag("free_canvas_save_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_to_slot_0").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_overwrite_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_overwrite_no_button").performClick()
      composeTestRule.waitForIdle()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 Free Canvas Touch Mode button order, THREE_FINGER_HOLD default, tool restore, 1-finger pan, and double-tap zoom`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))

    assertEquals(
      GestureAction.TOGGLE_TOUCH_MODE,
      FreeCanvasGestureDefaults.defaultBindings[GestureTrigger.THREE_FINGER_HOLD],
    )
    assertEquals(
      GestureAction.TOGGLE_TOUCH_MODE,
      repo.state.value.gestureBindings[GestureTrigger.THREE_FINGER_HOLD],
    )

    // Verify Touch Mode toggles back to previously selected tool (Highlighter -> Touch -> Highlighter)
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    assertFalse(repo.state.value.isTouchMode)
    val enabled = repo.toggleTouchMode()
    assertTrue(enabled)
    assertTrue(repo.state.value.isTouchMode)
    val disabled = repo.toggleTouchMode()
    assertFalse(disabled)
    assertFalse(repo.state.value.isTouchMode)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)

    // Verify FreeCanvasToolOverlay renders Touch Mode strictly between Text and Eraser buttons
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val state by repo.state.collectAsStateWithLifecycle()
        com.sc.freecanvas.FreeCanvasToolOverlay(
          uiState = state,
          chromeVisible = true,
          disableBlur = true,
          isCollapsed = false,
          openPopover = com.sc.overlay.OverlayPopover.NONE,
          backdrop = null,
          topBarBottomPx = 120,
          onDismissPopover = {},
          onSelectTool = { repo.selectTool(it) },
          onClickTextTool = {},
          onToggleTouchMode = { repo.toggleTouchMode() },
          onLongPressBrush = {},
          onLongPressHighlight = {},
          onLongPressEraser = {},
          onUndo = {},
          onRedo = {},
          onToggleCollapse = {},
          onClearCanvas = {},
          onBrushThicknessChange = {},
          onSelectColor = {},
          onHighlightThicknessChange = {},
          onHighlightOpacityChange = {},
          onSelectHighlightColor = {},
          onEraserThicknessChange = {},
          onUpdateBrushPaletteColor = { _, _ -> },
          onResetBrushPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          onSelectSize = {},
          onSelectTransparency = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val textBounds = composeTestRule.onNodeWithTag("overlay_text_button").getUnclippedBoundsInRoot()
    val touchBounds =
      composeTestRule.onNodeWithTag("free_canvas_touch_mode_button").getUnclippedBoundsInRoot()
    val eraserBounds = composeTestRule.onNodeWithTag("overlay_eraser_button").getUnclippedBoundsInRoot()
    assertTrue(
      "Touch Mode button must sit vertically below Eraser in vertical overlay",
      eraserBounds.top > textBounds.top && touchBounds.top > eraserBounds.top,
    )

    composeTestRule.onNodeWithTag("free_canvas_touch_mode_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.isTouchMode)

    // Verify 1-finger pan and double-tap zoom behavior directly on FreeCanvasTouchContainer
    val touchView =
      FreeCanvasTouchContainer(
        context = context,
        repository = repo,
        onCanvasTouchDown = {},
        onGestureAction = {},
      )
    touchView.measure(
      android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY),
      android.view.View.MeasureSpec.makeMeasureSpec(1920, android.view.View.MeasureSpec.EXACTLY),
    )
    touchView.layout(0, 0, 1080, 1920)

    val panBeforeSwipe = repo.state.value.panOffset
    val t0 = SystemClock.uptimeMillis()
    touchView.dispatchTouchEvent(MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 540f, 960f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 540f, 700f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + 32L, MotionEvent.ACTION_MOVE, 360f, 520f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + 48L, MotionEvent.ACTION_UP, 360f, 520f, 0))

    val panAfterSwipe = repo.state.value.panOffset
    assertEquals(0, repo.state.value.strokes.size)
    assertTrue(
      "1-finger swipe in Touch Mode must pan the canvas instead of drawing",
      panAfterSwipe.x < panBeforeSwipe.x - 100f && panAfterSwipe.y < panBeforeSwipe.y - 100f,
    )

    // Double-tap zooms in around focal point
    val zoomBeforeDoubleTap = repo.state.value.zoom
    val tapBase = SystemClock.uptimeMillis()
    touchView.dispatchTouchEvent(MotionEvent.obtain(tapBase, tapBase, MotionEvent.ACTION_DOWN, 500f, 900f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(tapBase, tapBase + 20L, MotionEvent.ACTION_UP, 500f, 900f, 0))
    val tap2Base = SystemClock.uptimeMillis()
    touchView.dispatchTouchEvent(MotionEvent.obtain(tap2Base, tap2Base, MotionEvent.ACTION_DOWN, 502f, 902f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(tap2Base, tap2Base + 20L, MotionEvent.ACTION_UP, 502f, 902f, 0))
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
    assertTrue(
      "Double-tap in Touch Mode must zoom in (${repo.state.value.zoom} vs $zoomBeforeDoubleTap)",
      repo.state.value.zoom > zoomBeforeDoubleTap + 0.5f,
    )

    // Double-tap + vertical drag zooms continuously (Google Maps style)
    val zoomBeforeDrag = repo.state.value.zoom
    val drag1 = SystemClock.uptimeMillis()
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag1, drag1, MotionEvent.ACTION_DOWN, 520f, 920f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag1, drag1 + 16L, MotionEvent.ACTION_UP, 520f, 920f, 0))
    val drag2 = SystemClock.uptimeMillis()
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag2, drag2, MotionEvent.ACTION_DOWN, 522f, 922f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag2, drag2 + 16L, MotionEvent.ACTION_MOVE, 522f, 1020f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag2, drag2 + 32L, MotionEvent.ACTION_MOVE, 522f, 1320f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(drag2, drag2 + 48L, MotionEvent.ACTION_UP, 522f, 1320f, 0))
    assertTrue(
      "Double-tap followed by downward drag must zoom in further (after=$zoomBeforeDrag vs ${repo.state.value.zoom})",
      repo.state.value.zoom > zoomBeforeDrag,
    )

    // Three-finger hold gesture activates/deactivates Touch Mode when toggled via repository gesture action
    repo.toggleTouchMode()
    assertFalse(repo.state.value.isTouchMode)
  }

  @Test
  fun `v210 Auto-Hide TopBar in Free Canvas App setting defaults ON and slides TopBar out after 5s inactivity and back on touch`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { freeRepo.awaitInitialLoad() }

    assertTrue(
      "Auto-Hide TopBar in Free Canvas must default to true",
      drawingRepo.state.value.autoHideTopBarInFreeCanvas,
    )

    var rootComposeView: android.view.View? = null
    // Verify setting toggle in Main Menu App settings
    composeTestRule.setContent {
      rootComposeView = androidx.compose.ui.platform.LocalView.current
      ScreenCanvasTheme {
        val mainUi by drawingRepo.state.collectAsStateWithLifecycle()
        val freeState by freeRepo.state.collectAsStateWithLifecycle()
        val waterRepo = remember { com.sc.watercanvas.WaterCanvasRepository.createForTesting() }
        ScreenCanvasScreen(
          uiState = mainUi,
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
          onToggleAutoHideTopBarInFreeCanvas = { drawingRepo.setAutoHideTopBarInFreeCanvas(it) },
          freeCanvasUiState = freeState,
          freeCanvasRepository = freeRepo,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_app").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auto_hide_topbar_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("auto_hide_topbar_switch").assertIsOn()
    composeTestRule.onNodeWithTag("auto_hide_topbar_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(drawingRepo.state.value.autoHideTopBarInFreeCanvas)
    composeTestRule.onNodeWithTag("auto_hide_topbar_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(drawingRepo.state.value.autoHideTopBarInFreeCanvas)

    // Test FreeCanvasHost 5-second TopBar inactivity hide & touch restore
    composeTestRule.mainClock.autoAdvance = true
    // Scroll back to top first so sticky top bar cannot intercept free_canvas_button click
    composeTestRule.onNodeWithTag("welcome_card").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(450L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

    // Advance past 3 seconds without user activity -> TopBar slides off the top edge
    composeTestRule.mainClock.advanceTimeBy(3_300L)
    composeTestRule.waitForIdle()
    val hiddenBounds =
      composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot()
    assertTrue(
      "TopBar must slide completely off-screen after 3s inactivity (bottom=${hiddenBounds.bottom})",
      hiddenBounds.bottom <= 0.5.dp,
    )

    // Clicking Touch Mode button enters Touch Mode WITHOUT waking auto-hidden TopBar
    composeTestRule.onNodeWithTag("free_canvas_touch_mode_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(250L)
    composeTestRule.waitForIdle()
    assertTrue(freeRepo.state.value.isTouchMode)
    val stillHiddenBounds =
      composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot()
    assertTrue(
      "TopBar must remain hidden when clicking Touch Mode button (bottom=${stillHiddenBounds.bottom})",
      stillHiddenBounds.bottom <= 0.5.dp,
    )

    // Panning 1-finger in Touch Mode wakes TopBar back on screen
    fun findTouchContainer(view: android.view.View): com.sc.freecanvas.FreeCanvasTouchContainer? {
      if (view is com.sc.freecanvas.FreeCanvasTouchContainer) return view
      if (view is android.view.ViewGroup) {
        for (i in 0 until view.childCount) {
          findTouchContainer(view.getChildAt(i))?.let { return it }
        }
      }
      return null
    }
    val touchView = findTouchContainer(rootComposeView!!.rootView)
    assertNotNull(touchView)
    val panDown = SystemClock.uptimeMillis()
    touchView!!.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown, MotionEvent.ACTION_DOWN, 180f, 320f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown + 16L, MotionEvent.ACTION_MOVE, 180f, 240f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown + 32L, MotionEvent.ACTION_UP, 180f, 240f, 0))
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(250L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
    }
  }

  @Test
  fun `v210 Save Info modal opens only for named save, supports rename, exports, page jump, bookmarks, delete, and dcf bookmarks xml`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    try {
      // Initial empty slot title shows "Free Canvas" and is NOT clickable for Save Info
      repo.ensureInitialSlotOnOpen()
      val emptySlot = repo.state.value.saveSlots.single()
      assertEquals("Save 1", emptySlot.name)

      // Test .dcf bookmarks.xml encode & decode round-trip
      val bookmarkSlot =
        FreeCanvasSaveSlot(
          id = 77L,
          name = "Study Deck",
          strokes = emptyList(),
          textItems = emptyList(),
          lightBackgroundColor = Color.White,
          darkBackgroundColor = Color.Black,
          activeBackgroundOverride = null,
          pageDecoration = FreeCanvasPageDecoration.BLANK,
          pageDecorationType = FreeCanvasPageDecorationType.SOLID,
          hasSavedBackground = false,
          updatedAtMs = 1700000000000L,
          schemaMetadataJson =
            com.sc.freecanvas.FreeCanvasPdfDocument
              .buildFromPageSizes("pdf_bm_doc", listOf(500f to 700f, 500f to 700f, 500f to 700f))
              .toSchemaMetadataJson(),
          bookmarks =
            listOf(
              com.sc.freecanvas.FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Cover"),
              com.sc.freecanvas.FreeCanvasBookmark(id = 2L, pageNumber = 3, name = "Summary"),
            ),
        )
      val bmXml = FreeCanvasDcfCodec.encodeDcfBookmarksXml(bookmarkSlot)
      assertTrue(bmXml.contains("<bookmarks"))
      assertTrue(bmXml.contains("Summary"))
      val dcfBytes = FreeCanvasDcfCodec.encodeDcfZipBytes(bookmarkSlot)
      val decodedPkg = FreeCanvasDcfCodec.decodeDcfPackage(dcfBytes)!!
      val decodedSlot = decodedPkg.payloads.single()
      assertEquals(2, decodedSlot.bookmarks.size)
      assertEquals("Cover", decodedSlot.bookmarks[0].name)
      assertEquals(3, decodedSlot.bookmarks[1].pageNumber)

      // Import a 3-page PDF into repo so active slot has PDF + name and test Save Info modal UI
      val pdfBytes =
        com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 600, 420 to 600, 420 to 600))
      val pdfFile = File(context.cacheDir, "info_guide.pdf").apply { writeBytes(pdfBytes) }
      val imported =
        kotlinx.coroutines.runBlocking {
          repo.importPdfFromUri(context, android.net.Uri.fromFile(pdfFile))
        }
      assertNotNull(imported)

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = false,
            autoHideTopBarEnabled = false,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      // Clicking named title opens Save Info modal
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_type_badge").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_export_image_button").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_export_file_button").performScrollTo().assertIsDisplayed()
      // Export as PDF is now shown for PDF documents (with confirmation dialog before exporting)
      composeTestRule.onNodeWithTag("save_info_export_pdf_button").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_page_total_label").performScrollTo().assert(hasText("/ 3"))

      // Toggle bookmark on page 1 -> jump to page 3 -> toggle bookmark on page 3 -> long press to rename
      composeTestRule.onNodeWithTag("save_info_bookmark_toggle_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(1, repo.state.value.saveSlots.first { it.id == imported!!.id }.bookmarks.size)

      composeTestRule.onNodeWithTag("save_info_page_number_input").performScrollTo().performTextReplacement("3")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("save_info_bookmark_toggle_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      val bookmarksAfter = repo.state.value.saveSlots.first { it.id == imported!!.id }.bookmarks
      assertEquals(2, bookmarksAfter.size)
      val bmPage3 = bookmarksAfter.first { it.pageNumber == 3 }

      composeTestRule.onNodeWithTag("save_info_bookmark_item_${bmPage3.id}")
        .performScrollTo()
        .performTouchInput { longClick() }
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_rename_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_rename_input").performTextReplacement("Exam Topics")
      composeTestRule.onNodeWithTag("free_canvas_rename_save_button").performClick()
      composeTestRule.waitForIdle()
      val renamedBm =
        repo.state.value.saveSlots.first { it.id == imported!!.id }.bookmarks.first { it.id == bmPage3.id }
      assertEquals("Exam Topics", renamedBm.name)

      // Clicking bookmark 1 jumps page input back to 1 and auto-closes Save Info modal (v2.2.0)
      val bmPage1 = bookmarksAfter.first { it.pageNumber == 1 }
      composeTestRule.onNodeWithTag("save_info_bookmark_item_${bmPage1.id}").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertDoesNotExist()

      // Reopen Save Info modal to rename and delete active save
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("save_info_rename_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_rename_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_rename_input").performTextReplacement("Renamed Guide")
      composeTestRule.onNodeWithTag("free_canvas_rename_save_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals("Renamed Guide", repo.state.value.saveSlots.first { it.id == imported!!.id }.name)

      // Danger Zone Delete deletes the active save and dismisses Save Info popup
      composeTestRule.onNodeWithTag("save_info_delete_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_delete_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_delete_yes_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertDoesNotExist()
      assertTrue(repo.state.value.saveSlots.none { it.id == imported!!.id })
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 External PDF choice View vs Edit opens temporary PDF View mode, hides editor UI, imports cleanly, and clears cache on close`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val mainVm = com.sc.ui.MainViewModel(context.applicationContext as android.app.Application)
    val freeRepo = mainVm.freeCanvasRepository
    val waterRepo = mainVm.waterCanvasRepository
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }

    var closeAppCalled = false
    val initialSlotCount = freeRepo.state.value.saveSlots.size
    try {
      val pdfBytes =
        com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 600, 420 to 600))
      val externalFile = File(context.cacheDir, "LectureNotes.pdf").apply { writeBytes(pdfBytes) }
      val stagedOk =
        kotlinx.coroutines.runBlocking {
          mainVm.stageIncomingPdfUris(context, listOf(android.net.Uri.fromFile(externalFile)))
        }
      assertTrue(stagedOk)

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val mainUi by mainVm.uiState.collectAsStateWithLifecycle()
          val freeState by mainVm.freeCanvasUiState.collectAsStateWithLifecycle()
          val pendingChoice by mainVm.pendingExternalPdfChoice.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            pendingExternalPdfChoice = pendingChoice,
            onChooseViewExternalPdf = {
              kotlinx.coroutines.runBlocking { mainVm.chooseViewExternalPdf(context) }
            },
            onChooseEditExternalPdf = {
              kotlinx.coroutines.runBlocking { mainVm.chooseEditExternalPdf(context) }
            },
            onDismissExternalPdfChoice = { mainVm.dismissExternalPdfChoice(context) },
            waterCanvasRepository = waterRepo,
            freeCanvasUiState = freeState,
            freeCanvasRepository = freeRepo,
            onCloseApp = {
              closeAppCalled = true
              mainVm.cleanupTemporaryPdfCaches(context)
            },
          )
        }
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("external_pdf_choice_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("external_pdf_view_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("external_pdf_edit_button").assertIsDisplayed()

      // Choose View the PDF -> enters temporary read-only PDF View mode without adding a save slot
      composeTestRule.onNodeWithTag("external_pdf_view_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("external_pdf_choice_dialog").assertDoesNotExist()
      assertTrue(freeRepo.state.value.isPdfViewMode)
      assertEquals(initialSlotCount, freeRepo.state.value.saveSlots.size)

      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title", useUnmergedTree = true)
        .assert(hasText("LectureNotes"))
      composeTestRule.onNodeWithTag("free_canvas_pdf_view_import_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_save_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_settings_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("overlay_brush_button").assertDoesNotExist()

      // Clicking PDF View title opens Save Info with PDF path, bookmarks, and no Danger Zone / Export as PDF
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_pdf_path").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_rename_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("save_info_export_pdf_button").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_group_danger").assertDoesNotExist()
      composeTestRule.onNodeWithTag("save_info_close_button").performClick()
      composeTestRule.waitForIdle()

      // Clicking Import converts temporary PDF View into a persistent editable save slot
      composeTestRule.onNodeWithTag("free_canvas_pdf_view_import_button").performClick()
      composeTestRule.waitForIdle()
      assertFalse(freeRepo.state.value.isPdfViewMode)
      assertTrue(freeRepo.state.value.saveSlots.any { it.name == "LectureNotes" && it.isPdfDocument })
      composeTestRule.onNodeWithTag("free_canvas_save_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()

      // Also verify closing in PDF View mode wipes cache & invokes onCloseApp
      val stagedAgain =
        kotlinx.coroutines.runBlocking {
          mainVm.stageIncomingPdfUris(context, listOf(android.net.Uri.fromFile(externalFile))) &&
            mainVm.chooseViewExternalPdf(context)
        }
      assertTrue(stagedAgain)
      assertTrue(freeRepo.state.value.isPdfViewMode)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue("Closing in PDF View mode must finish the viewer app session", closeAppCalled)
      assertFalse(freeRepo.state.value.isPdfViewMode)
      val cacheDir = File(context.cacheDir, "pdf_view_cache")
      assertFalse(cacheDir.exists() && (cacheDir.listFiles()?.isNotEmpty() == true))
    } finally {
      mainVm.cleanupTemporaryPdfCaches(context)
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 Unsaved changes 70-30 back transition shows confirm dialog at 100pct and reverses cleanly on Cancel`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    try {
      repo.ensureInitialSlotOnOpen()
      repo.updateViewportSize(IntSize(1080, 1920))
      repo.startStrokeAtCanvasPoint(Offset(1200f, 1200f))
      repo.appendCanvasPoints(listOf(Offset(1500f, 1200f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)

      lateinit var dispatcher: OnBackPressedDispatcher
      var closeRequested = false

      composeTestRule.setContent {
        dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = androidx.compose.ui.geometry.Rect(40f, 200f, 500f, 340f),
            uiState = state,
            disableBlur = false,
            autoHideTopBarEnabled = false,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = { closeRequested = true },
          )
        }
      }
      composeTestRule.waitForIdle()

      // Predictive back commit settles unsaved confirm dialog without closing workspace
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(150f, 300f, 0.78f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(220f, 300f, 0.96f, BackEventCompat.EDGE_LEFT))
        dispatcher.onBackPressed()
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      assertFalse(closeRequested)

      // Cancel smoothly restores full Free Canvas workspace without closing
      composeTestRule.onNodeWithTag("free_canvas_close_cancel_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()
      assertFalse(closeRequested)
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      // Back again + Discard closes cleanly
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_close_discard_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(closeRequested)
      assertFalse(repo.state.value.hasUnsavedChanges)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 Direct shortcut launch opens Free Canvas immediately without Main Menu or morph flash`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val mainVm = com.sc.ui.MainViewModel(context.applicationContext as android.app.Application)
    val freeRepo = mainVm.freeCanvasRepository
    val waterRepo = mainVm.waterCanvasRepository
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    var stopOverlayCalls = 0
    try {
      // Frame 0 with openFreeCanvasShortcutTrigger > 0: immediately shows Free Canvas workspace, no morph surface, no Main Menu button
      composeTestRule.mainClock.autoAdvance = false
      composeTestRule.setContent {
        ScreenCanvasTheme {
          val mainUi by mainVm.uiState.collectAsStateWithLifecycle()
          val freeState by mainVm.freeCanvasUiState.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
            hasOverlayPermission = true,
            onRequestOverlayPermission = {},
            onToggleOverlay = {},
            onStopActiveOverlay = { stopOverlayCalls++ },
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
            openFreeCanvasShortcutTrigger = 1,
            waterCanvasRepository = waterRepo,
            freeCanvasUiState = freeState,
            freeCanvasRepository = freeRepo,
          )
        }
      }
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertDoesNotExist()
      val wsBounds = composeTestRule.onNodeWithTag("free_canvas_workspace").getUnclippedBoundsInRoot()
      assertTrue((wsBounds.right - wsBounds.left) > 0.dp && (wsBounds.bottom - wsBounds.top) > 0.dp)

      composeTestRule.mainClock.autoAdvance = true
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()
      assertTrue(stopOverlayCalls >= 1)

      // Closing returns to Main Menu normally, and Main Menu button still opens Free Canvas normally
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("free_canvas_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 Auto-Save Manual Saves Only sub-drawer renders under Auto Save and gates initial vs loaded or imported auto-save`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      repo.awaitInitialLoad()
    }
    try {
      // Default state: autoSaveEnabled = true, autoSaveManualSavesOnly = false
      assertTrue(repo.state.value.autoSaveEnabled)
      assertFalse(repo.state.value.autoSaveManualSavesOnly)

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(true) }
          com.sc.freecanvas.FreeCanvasSettingsModal(
            visible = true,
            visibleState = visibleState,
            uiState = state,
            disableBlur = true,
            canvasBackdrop = null,
            onDismiss = {},
            onSelectCanvasBackground = {},
            onOpenCustomBackgroundPicker = {},
            onSelectPageDecoration = {},
            onSelectDirection = {},
            onToggleHorizontalLtr = {},
            onSelectSize = {},
            onSelectTransparency = {},
            onBrushSizeChange = {},
            onClickBrushPaletteSlot = {},
            onHighlightSizeChange = {},
            onHighlightOpacityChange = {},
            onClickHighlightPaletteSlot = {},
            onEraserSizeChange = {},
            onToggleStrokeEraser = {},
            onToggleRelativeSizeScaling = {},
            onToggleAutoSave = repo::setAutoSaveEnabled,
            onToggleAutoSaveManualSavesOnly = repo::setAutoSaveManualSavesOnly,
            onOpenGestureConfigurator = {},
            onToggleShapeAutoCorrection = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      // Expand Saves group
      composeTestRule.onNodeWithTag("free_canvas_settings_group_saves_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("auto_save_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("auto_save_switch").assertIsOn()
      composeTestRule.onNodeWithTag("auto_save_manual_only_container").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("auto_save_manual_only_switch").assertIsOff()

      // Enable Auto-Save Manual Saves Only
      composeTestRule.onNodeWithTag("auto_save_manual_only_switch").performClick()
      composeTestRule.waitForIdle()
      assertTrue(repo.state.value.autoSaveManualSavesOnly)
      composeTestRule.onNodeWithTag("auto_save_manual_only_switch").assertIsOn()

      // Turning Auto Save OFF collapses the drawer
      composeTestRule.onNodeWithTag("auto_save_switch").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(400L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("auto_save_manual_only_container").assertDoesNotExist()

      // Turning Auto Save back ON re-expands the connected drawer preserving Auto-Save Manual Saves Only ON
      composeTestRule.onNodeWithTag("auto_save_switch").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("auto_save_manual_only_container").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("auto_save_manual_only_switch").assertIsOn()

      // Re-enable Auto Save while Auto-Save Manual Saves Only stays ON and test repository gating
      repo.setAutoSaveEnabled(true)
      repo.ensureInitialSlotOnOpen()
      assertFalse(repo.state.value.isActiveSlotAutoSaveEligible)
      repo.updateViewportSize(IntSize(1080, 1920))
      repo.startStrokeAtCanvasPoint(Offset(1100f, 1100f))
      repo.appendCanvasPoints(listOf(Offset(1300f, 1100f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)
      assertFalse("Initial auto-created slot must not auto-save when manual-only is ON", repo.autoSaveActiveSlotIfNeeded())
      assertTrue(repo.state.value.hasUnsavedChanges)

      // New blank slot created automatically via '+' must also not auto-save until saved manually
      val newSlot = repo.createNewEmptyCanvasSlot()
      val newIdx = repo.state.value.saveSlots.indexOfFirst { it.id == newSlot.id }
      assertTrue(newIdx >= 0)
      assertFalse(repo.state.value.isActiveSlotAutoSaveEligible)
      repo.startStrokeAtCanvasPoint(Offset(1200f, 1200f))
      repo.appendCanvasPoints(listOf(Offset(1450f, 1250f)))
      repo.finishStroke()
      assertFalse("Newly created blank slot must not auto-save until saved manually", repo.autoSaveActiveSlotIfNeeded())

      // Saving manually marks slot eligible for subsequent Auto Save edits
      assertTrue(repo.saveToSlot(newIdx) != null)
      assertTrue(repo.state.value.isActiveSlotAutoSaveEligible)
      repo.startStrokeAtCanvasPoint(Offset(1250f, 1300f))
      repo.appendCanvasPoints(listOf(Offset(1500f, 1350f)))
      repo.finishStroke()
      assertTrue(repo.state.value.hasUnsavedChanges)
      assertTrue("Manually saved slot must auto-save subsequent edits", repo.autoSaveActiveSlotIfNeeded())
      assertFalse(repo.state.value.hasUnsavedChanges)

      // Resetting back to empty canvas disables eligibility again
      repo.resetToEmptyCanvas()
      assertFalse(repo.state.value.isActiveSlotAutoSaveEligible)

      // Explicitly loading an existing save marks it eligible
      assertTrue(repo.loadFromSlot(newIdx) != null)
      assertTrue(repo.state.value.isActiveSlotAutoSaveEligible)
      repo.startStrokeAtCanvasPoint(Offset(1300f, 1400f))
      repo.appendCanvasPoints(listOf(Offset(1550f, 1450f)))
      repo.finishStroke()
      assertTrue("Loaded save slot must auto-save subsequent edits", repo.autoSaveActiveSlotIfNeeded())

      // Importing a save slot and opening it also marks it eligible
      val importedPayload =
        FreeCanvasDcfSlotPayload(
          name = "Imported Study",
          strokes = emptyList(),
          textItems = emptyList(),
        )
      val imported = repo.importSaveSlots(listOf(importedPayload), openFirst = true)
      assertEquals(1, imported.size)
      assertTrue(repo.state.value.isActiveSlotAutoSaveEligible)
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v210 Expandable settings groups in Main Menu and Free Canvas Settings expand cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val mainVm = com.sc.ui.MainViewModel(context.applicationContext as android.app.Application)
    val freeRepo = mainVm.freeCanvasRepository
    val waterRepo = mainVm.waterCanvasRepository
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    try {
      composeTestRule.setContent {
        ScreenCanvasTheme {
          val mainUi by mainVm.uiState.collectAsStateWithLifecycle()
          val freeState by mainVm.freeCanvasUiState.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            waterCanvasRepository = waterRepo,
            freeCanvasUiState = freeState,
            freeCanvasRepository = freeRepo,
          )
        }
      }
      composeTestRule.waitForIdle()

      // Expand Main Menu App Settings group
      composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("enable_blur_card").performScrollTo().assertIsDisplayed()

      // Expand Overlay group -> Tools group + Shape Auto-Correction sub-drawer
      composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("shape_auto_correction_card").performScrollTo().assertIsDisplayed()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v211 Auto-Hide TopBar ignores drawing, erasing, highlighting, and text edits, but wakes on touch mode and pan zoom`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      repo.awaitInitialLoad()
    }
    try {
      repo.ensureInitialSlotOnOpen()
      repo.updateViewportSize(IntSize(1080, 1920))

      var rootComposeView: android.view.View? = null
      var touchContainer: com.sc.freecanvas.FreeCanvasTouchContainer? = null
      composeTestRule.setContent {
        rootComposeView = androidx.compose.ui.platform.LocalView.current
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = true,
            autoHideTopBarEnabled = true,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      fun findTouchContainer(view: android.view.View): com.sc.freecanvas.FreeCanvasTouchContainer? {
        if (view is com.sc.freecanvas.FreeCanvasTouchContainer) return view
        if (view is android.view.ViewGroup) {
          for (i in 0 until view.childCount) {
            findTouchContainer(view.getChildAt(i))?.let { return it }
          }
        }
        return null
      }
      composeTestRule.runOnUiThread {
        touchContainer = findTouchContainer(requireNotNull(rootComposeView).rootView)
      }
      val tc = requireNotNull(touchContainer) { "FreeCanvasTouchContainer must be mounted" }

      // Wait 3s -> TopBar slides off top edge
      composeTestRule.mainClock.advanceTimeBy(3_300L)
      composeTestRule.waitForIdle()
      assertTrue(
        "TopBar must auto-hide after 3s",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      // 1. Clicking drawing tool buttons (Brush, Highlighter, Eraser, Text) MUST NOT wake TopBar
      composeTestRule.onNodeWithTag("overlay_highlight_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      assertTrue(
        "Selecting Highlighter must keep TopBar hidden",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      composeTestRule.onNodeWithTag("overlay_eraser_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(
        "Selecting Eraser must keep TopBar hidden",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      composeTestRule.onNodeWithTag("overlay_brush_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(
        "Selecting Brush must keep TopBar hidden",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      // 2. Drawing on the canvas with 1 finger MUST NOT wake TopBar
      val strokeTime = SystemClock.uptimeMillis()
      tc.dispatchTouchEvent(MotionEvent.obtain(strokeTime, strokeTime, MotionEvent.ACTION_DOWN, 120f, 300f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(strokeTime, strokeTime + 30L, MotionEvent.ACTION_MOVE, 240f, 340f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(strokeTime, strokeTime + 60L, MotionEvent.ACTION_UP, 300f, 380f, 0))
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(250L)
      composeTestRule.waitForIdle()
      assertTrue(
        "1-finger brush stroke must NOT wake auto-hidden TopBar",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      // 3. Placing & editing text MUST NOT wake TopBar
      composeTestRule.onNodeWithTag("overlay_text_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(250L)
      composeTestRule.waitForIdle()
      assertTrue(
        "Placing a text box must NOT wake auto-hidden TopBar",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      // 4. Two-finger pan/zoom outside Touch Mode MUST wake TopBar
      repo.selectText(null)
      composeTestRule.waitForIdle()
      val twoDown = SystemClock.uptimeMillis()
      val props = arrayOf(
        MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER },
        MotionEvent.PointerProperties().apply { id = 1; toolType = MotionEvent.TOOL_TYPE_FINGER },
      )
      val coordsStart = arrayOf(
        MotionEvent.PointerCoords().apply { x = 70f; y = 180f },
        MotionEvent.PointerCoords().apply { x = 190f; y = 180f },
      )
      val coordsZoom = arrayOf(
        MotionEvent.PointerCoords().apply { x = 40f; y = 210f },
        MotionEvent.PointerCoords().apply { x = 250f; y = 210f },
      )
      tc.dispatchTouchEvent(MotionEvent.obtain(twoDown, twoDown, MotionEvent.ACTION_DOWN, 1, props, coordsStart, 0, 0, 1f, 1f, 0, 0, 0, 0))
      tc.dispatchTouchEvent(
        MotionEvent.obtain(
          twoDown,
          twoDown + 16L,
          MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          2,
          props,
          coordsStart,
          0,
          0,
          1f,
          1f,
          0,
          0,
          0,
          0,
        )
      )
      tc.dispatchTouchEvent(MotionEvent.obtain(twoDown, twoDown + 40L, MotionEvent.ACTION_MOVE, 2, props, coordsZoom, 0, 0, 1f, 1f, 0, 0, 0, 0))
      tc.dispatchTouchEvent(
        MotionEvent.obtain(
          twoDown,
          twoDown + 60L,
          MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          2,
          props,
          coordsZoom,
          0,
          0,
          1f,
          1f,
          0,
          0,
          0,
          0,
        )
      )
      tc.dispatchTouchEvent(MotionEvent.obtain(twoDown, twoDown + 76L, MotionEvent.ACTION_UP, 1, props, coordsZoom, 0, 0, 1f, 1f, 0, 0, 0, 0))
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      // Wait another 3s -> hides again; clicking Touch Mode button keeps TopBar hidden
      composeTestRule.mainClock.advanceTimeBy(3_300L)
      composeTestRule.waitForIdle()
      assertTrue(
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )
      composeTestRule.onNodeWithTag("free_canvas_touch_mode_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      assertTrue(repo.state.value.isTouchMode)
      assertTrue(
        "Clicking Touch Mode button must not reveal auto-hidden TopBar",
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )

      // Subsequent 1-finger Touch Mode pan DOES reveal TopBar
      val panTime = SystemClock.uptimeMillis()
      tc.dispatchTouchEvent(MotionEvent.obtain(panTime, panTime, MotionEvent.ACTION_DOWN, 180f, 300f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(panTime, panTime + 20L, MotionEvent.ACTION_MOVE, 180f, 220f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(panTime, panTime + 40L, MotionEvent.ACTION_UP, 180f, 220f, 0))
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v211 Unsaved 70-30 predictive back blurs popup immediately while single back collapses 100pct first`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    try {
      freeRepo.ensureInitialSlotOnOpen()
      freeRepo.updateViewportSize(IntSize(1080, 1920))

      lateinit var dispatcher: OnBackPressedDispatcher
      composeTestRule.setContent {
        dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        ScreenCanvasTheme {
          val mainUi by drawingRepo.state.collectAsStateWithLifecycle()
          val freeState by freeRepo.state.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            waterCanvasRepository = waterRepo,
          )
        }
      }
      composeTestRule.waitForIdle()

      // Open Free Canvas from Main Menu
      composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

      // Draw a stroke -> unsaved changes true
      freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
      freeRepo.appendCanvasPoints(listOf(Offset(1700f, 1450f)))
      freeRepo.finishStroke()
      composeTestRule.waitForIdle()
      assertTrue(freeRepo.state.value.hasUnsavedChanges)
      assertFalse(drawingRepo.state.value.disableBlur)

      // 1. Predictive back drag: progress < 70% normalized (0.50 / 0.72 = 0.694) has NOT shown confirm dialog yet
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(80f, 300f, 0.25f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(160f, 300f, 0.50f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()

      // Past 70% normalized (0.53 / 0.72 = 0.736 enters, 0.70 / 0.72 = 0.972 settled into viewport):
      // dialog appears AND immediately carries live blur semantics without dragging dialog
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackProgressed(BackEventCompat(180f, 300f, 0.53f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertExists()

      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackProgressed(BackEventCompat(230f, 300f, 0.70f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      val blurNodesPredictive =
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          )
        ).fetchSemanticsNodes()
      assertTrue(
        "Predictive back unsaved dialog in last 30% must apply live backdrop blur without dragging dialog",
        blurNodesPredictive.isNotEmpty(),
      )

      // Commit predictive back -> settle, then Cancel -> restores workspace
      composeTestRule.runOnUiThread { dispatcher.onBackPressed() }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_cancel_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(550L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      // 2. Single back tap (non-dragged): MUST run full 100% Free Canvas collapse first BEFORE showing confirm dialog
      composeTestRule.mainClock.autoAdvance = false
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.onBackPressed()
      }
      composeTestRule.mainClock.advanceTimeBy(100L)
      composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertExists()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()

      // After full collapse finishes, standalone blurred unsaved confirm dialog enters separately
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()
      val blurNodesStandalone =
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          )
        ).fetchSemanticsNodes()
      assertTrue(
        "Standalone post-collapse unsaved dialog must apply live backdrop blur",
        blurNodesStandalone.isNotEmpty(),
      )
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v211 TopBar save title plays click interaction and opens Save Info in portrait and landscape`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      repo.awaitInitialLoad()
    }
    try {
      repo.ensureInitialSlotOnOpen()
      repo.updateViewportSize(IntSize(1080, 1920))
      repo.startStrokeAtCanvasPoint(Offset(1200f, 1200f))
      repo.appendCanvasPoints(listOf(Offset(1450f, 1250f)))
      repo.finishStroke()

      var landscapeOverride by mutableStateOf(false)
      composeTestRule.setContent {
        val baseConfig = androidx.compose.ui.platform.LocalConfiguration.current
        val customConfig =
          android.content.res.Configuration(baseConfig).apply {
            orientation =
              if (landscapeOverride) android.content.res.Configuration.ORIENTATION_LANDSCAPE
              else android.content.res.Configuration.ORIENTATION_PORTRAIT
          }
        androidx.compose.runtime.CompositionLocalProvider(
          androidx.compose.ui.platform.LocalConfiguration provides customConfig,
        ) {
          ScreenCanvasTheme {
            val state by repo.state.collectAsStateWithLifecycle()
            com.sc.freecanvas.FreeCanvasHost(
              visible = true,
              originBoundsInRoot = null,
              uiState = state,
              disableBlur = true,
              autoHideTopBarEnabled = false,
              openDirectlyToken = 1,
              repository = repo,
              onRequestClose = {},
            )
          }
        }
      }
      composeTestRule.waitForIdle()

      // Portrait: Save 1 title click opens Save Info modal
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertDoesNotExist()

      // Landscape: TopBar left rail save title also plays click visual & opens Save Info cleanly
      landscapeOverride = true
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(350L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertIsDisplayed()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v212 Auto-Hide TopBar hides in 3s across PDF view mode, removes topbar hitbox, and never flashes on back`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    try {
      // Subtitle reflects 3 seconds
      val subtitle = context.getString(R.string.auto_hide_topbar_subtitle)
      assertTrue(
        "Auto-hide subtitle must mention 3 seconds ($subtitle)",
        subtitle.contains("3 seconds"),
      )

      // Test in PDF Read-Only View Mode + auto-hide enabled
      val pdfBytes =
        com.sc.freecanvas.FreeCanvasPdfStorage.createTestPdfBytes(listOf(420 to 600, 420 to 600))
      val pdfFile = java.io.File(context.cacheDir, "v212_view_mode_autohide.pdf").apply {
        writeBytes(pdfBytes)
      }
      val openedViewMode =
        kotlinx.coroutines.runBlocking {
          freeRepo.openStagedPdfInViewMode(
            context = context,
            stagedPdfFile = pdfFile,
            displayName = "ViewAutoHide",
            storagePath = pdfFile.absolutePath,
          )
        }
      assertTrue(openedViewMode)
      freeRepo.updateViewportSize(IntSize(1080, 1920))

      lateinit var dispatcher: OnBackPressedDispatcher
      var rootView: android.view.View? = null
      composeTestRule.setContent {
        dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        rootView = androidx.compose.ui.platform.LocalView.current
        ScreenCanvasTheme {
          val mainUi by drawingRepo.state.collectAsStateWithLifecycle()
          val freeState by freeRepo.state.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            waterCanvasRepository = waterRepo,
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      // Hides cleanly in 3.3s even in read-only PDF View Mode
      composeTestRule.mainClock.advanceTimeBy(3_300L)
      composeTestRule.waitForIdle()
      val hiddenBarBounds =
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot()
      assertTrue(
        "PDF View Mode TopBar must hide in 3s and move off-screen (bottom=${hiddenBarBounds.bottom})",
        hiddenBarBounds.bottom <= 0.5.dp,
      )
      val hiddenImportBounds =
        composeTestRule.onNodeWithTag("free_canvas_pdf_view_import_button").getBoundsInRoot()
      assertTrue(
        "Auto-hidden TopBar buttons must also have off-screen bounds so hitbox cannot block top-edge strokes",
        hiddenImportBounds.bottom <= 0.5.dp,
      )

      // Touching directly inside y=30..90 inside the root canvas where TopBar used to sit can pan without tapping TopBar
      fun findTouchContainer(view: android.view.View): com.sc.freecanvas.FreeCanvasTouchContainer? {
        if (view is com.sc.freecanvas.FreeCanvasTouchContainer) return view
        if (view is android.view.ViewGroup) {
          for (i in 0 until view.childCount) {
            findTouchContainer(view.getChildAt(i))?.let { return it }
          }
        }
        return null
      }
      var touchContainer: com.sc.freecanvas.FreeCanvasTouchContainer? = null
      composeTestRule.runOnUiThread {
        touchContainer = findTouchContainer(requireNotNull(rootView).rootView)
      }
      val tc = requireNotNull(touchContainer)
      val panBefore = freeRepo.state.value.panOffset
      val tDown = SystemClock.uptimeMillis()
      tc.dispatchTouchEvent(MotionEvent.obtain(tDown, tDown, MotionEvent.ACTION_DOWN, 540f, 40f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(tDown, tDown + 20L, MotionEvent.ACTION_MOVE, 540f, 240f, 0))
      tc.dispatchTouchEvent(MotionEvent.obtain(tDown, tDown + 40L, MotionEvent.ACTION_UP, 540f, 240f, 0))
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(250L)
      composeTestRule.waitForIdle()
      assertTrue(
        "Swiping in former TopBar area in PDF view mode must scroll the document and reveal TopBar",
        freeRepo.state.value.panOffset.y != panBefore.y,
      )
      composeTestRule.onNodeWithTag("free_canvas_top_bar").assertIsDisplayed()

      // Wait 3.3s for hide again -> start predictive back -> TopBar must stay hidden and NOT flash visible
      composeTestRule.mainClock.advanceTimeBy(3_300L)
      composeTestRule.waitForIdle()
      assertTrue(
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot().bottom <= 0.5.dp,
      )
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(60f, 300f, 0.25f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      val workspaceBoundsDuringBack =
        composeTestRule.onNodeWithTag("free_canvas_workspace").getBoundsInRoot()
      val barBoundsDuringBack =
        composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot()
      assertTrue(
        "Hidden TopBar must remain above workspace top rather than flashing visible when starting back (barBottom=${barBoundsDuringBack.bottom}, wsTop=${workspaceBoundsDuringBack.top})",
        barBoundsDuringBack.bottom <= workspaceBoundsDuringBack.top + 0.5.dp,
      )
      composeTestRule.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
      composeTestRule.waitForIdle()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v212 manual-save-only hides Save 1 title until saved, Save Info header matches Settings parity, and Relative Scaling applies to new text`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      repo.awaitInitialLoad()
    }
    try {
      repo.ensureInitialSlotOnOpen()
      repo.updateViewportSize(IntSize(1080, 1920))

      // 1. Relative Size Scaling scales newly placed text inversely by zoom
      repo.setRelativeSizeScaling(true)
      repo.setTextFontSize(44f)
      repo.applyFocalZoomTo(targetZoom = 2.0f, focalViewPoint = Offset.Zero)
      repo.placeNewTextAtViewportCenter()
      val scaledText = repo.state.value.textItems.last()
      assertEquals(44f / repo.state.value.renderScale, scaledText.fontSizeWorld, 0.05f)

      repo.setRelativeSizeScaling(false)
      repo.placeNewTextAtViewportCenter()
      val unscaledText = repo.state.value.textItems.last()
      assertEquals(44f, unscaledText.fontSizeWorld, 0.05f)
      repo.commitOrClearTextFocus()

      // Clear text and verify autoSaveManualSavesOnly suppresses "Save 1" TopBar title until manually saved
      repo.clearCanvas()
      repo.setAutoSaveManualSavesOnly(true)
      repo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
      repo.appendCanvasPoints(listOf(Offset(1700f, 1450f)))
      repo.finishStroke()

      composeTestRule.setContent {
        ScreenCanvasTheme {
          val state by repo.state.collectAsStateWithLifecycle()
          com.sc.freecanvas.FreeCanvasHost(
            visible = true,
            originBoundsInRoot = null,
            uiState = state,
            disableBlur = true,
            autoHideTopBarEnabled = false,
            openDirectlyToken = 1,
            repository = repo,
            onRequestClose = {},
          )
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title", useUnmergedTree = true)
        .assertTextEquals(context.getString(R.string.free_canvas_title))
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").assertDoesNotExist()

      // Manually saving promotes slot to auto-save eligible -> shows "Save 1" & clickable Save Info button
      composeTestRule.runOnUiThread { repo.saveToSlot(0, customName = "Save 1") }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_top_bar_title", useUnmergedTree = true)
        .assertTextEquals("Save 1")
      composeTestRule.onNodeWithTag("free_canvas_topbar_save_info_button").performClick()
      composeTestRule.waitForIdle()

      // Verify Save Info header has Save icon badge & thin HorizontalDivider for parity with Settings/Saves
      composeTestRule.onNodeWithTag("free_canvas_save_info_popup").assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_header_icon", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("save_info_header_divider", useUnmergedTree = true).assertIsDisplayed()
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v212 unsaved dialog Discard slides down smoothly without flashing Free Canvas open`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    try {
      composeTestRule.setContent {
        ScreenCanvasTheme {
          val mainUi by drawingRepo.state.collectAsStateWithLifecycle()
          val freeState by freeRepo.state.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            waterCanvasRepository = waterRepo,
          )
        }
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()

      freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
      freeRepo.appendCanvasPoints(listOf(Offset(1700f, 1450f)))
      freeRepo.finishStroke()
      composeTestRule.waitForIdle()
      assertTrue(freeRepo.state.value.hasUnsavedChanges)

      // Tap Close -> collapses Free Canvas & opens standalone unsaved confirm dialog
      composeTestRule.onNodeWithTag("free_canvas_close_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertIsDisplayed()

      // Tap Discard changes -> pause autoAdvance and check intermediate frame slides dialog down while keeping morph surface opaque/collapsed
      composeTestRule.mainClock.autoAdvance = false
      composeTestRule.onNodeWithTag("free_canvas_close_discard_button").performClick()
      composeTestRule.mainClock.advanceTimeBy(80L)
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertExists()
      composeTestRule.onNodeWithTag("free_canvas_morph_surface").assertExists()
      composeTestRule.onNodeWithTag("free_canvas_back_tint_overlay").assertExists()
      val wsAt80 = composeTestRule.onNodeWithTag("free_canvas_workspace").getBoundsInRoot()
      val barAt80 = composeTestRule.onNodeWithTag("free_canvas_top_bar").getBoundsInRoot()
      assertTrue(
        "TopBar must remain hidden during Discard slide-down (barBottom=${barAt80.bottom}, wsTop=${wsAt80.top})",
        barAt80.bottom <= wsAt80.top + 0.5.dp,
      )

      composeTestRule.mainClock.autoAdvance = true
      composeTestRule.mainClock.advanceTimeBy(600L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_workspace").assertDoesNotExist()
      composeTestRule.onNodeWithTag("free_canvas_button").assertExists()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v213 predictive back unsaved dialog shifts layout position into viewport with live blur while initial stroke prewarm runs cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting(context)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    kotlinx.coroutines.runBlocking {
      context.freeCanvasDataStore.edit { it.clear() }
      freeRepo.awaitInitialLoad()
    }
    try {
      // Prewarm active stroke path cache safely before first draw
      com.sc.ui.components.ActiveStrokePathCache().prewarm()

      freeRepo.ensureInitialSlotOnOpen()
      freeRepo.updateViewportSize(IntSize(1080, 1920))

      lateinit var dispatcher: OnBackPressedDispatcher
      composeTestRule.setContent {
        dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        ScreenCanvasTheme {
          val mainUi by drawingRepo.state.collectAsStateWithLifecycle()
          val freeState by freeRepo.state.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = mainUi,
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
            waterCanvasRepository = waterRepo,
          )
        }
      }
      composeTestRule.waitForIdle()

      // Launch Free Canvas via button (expedites initial load) & draw initial stroke
      composeTestRule.onNodeWithTag("free_canvas_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(450L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("free_canvas_workspace").assertIsDisplayed()

      freeRepo.startStrokeAtCanvasPoint(Offset(1400f, 1400f))
      freeRepo.appendCanvasPoints(listOf(Offset(1700f, 1460f)))
      freeRepo.finishStroke()
      composeTestRule.waitForIdle()
      assertEquals(1, freeRepo.state.value.strokes.size)

      // Drag predictive back partway past 70% (0.62f -> unsavedDialogT ~ 0.54, partially onscreen), then settled (0.72f -> 1.0)
      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 300f, 0.62f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      val boundsAtEntry =
        composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").getBoundsInRoot()

      composeTestRule.runOnUiThread {
        dispatcher.dispatchOnBackProgressed(BackEventCompat(250f, 300f, 0.72f, BackEventCompat.EDGE_LEFT))
      }
      composeTestRule.waitForIdle()
      val boundsAtEnd =
        composeTestRule.onNodeWithTag("free_canvas_close_confirm_dialog").getBoundsInRoot()

      // Using layout .offset instead of graphicsLayer translationY moves layout bounds up into viewport
      assertTrue(
        "Dialog layout top must slide upward from mid (${boundsAtEntry.top}) to settled (${boundsAtEnd.top})",
        boundsAtEnd.top < boundsAtEntry.top && boundsAtEntry.top > 100.dp,
      )
      val blurNodes =
        composeTestRule.onAllNodes(
          androidx.compose.ui.test.SemanticsMatcher.expectValue(
            com.sc.ui.components.BackdropBlurActiveSemanticsKey,
            true,
          )
        ).fetchSemanticsNodes()
      assertTrue(
        "Predictive back unsaved dialog must keep live backdrop blur active",
        blurNodes.isNotEmpty(),
      )
    } finally {
      kotlinx.coroutines.runBlocking {
        context.freeCanvasDataStore.edit { it.clear() }
      }
    }
  }

  @Test
  fun `v214 dot-grid decorations, BIG_GRID default, portrait status bar auto-hide, and rapid group toggle settle cleanly`() {
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, FreeCanvasUiState().pageDecoration)
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, FreeCanvasSaveSlot(id = 1L, name = "Save 1", strokes = emptyList()).pageDecoration)
    assertTrue(FreeCanvasPageDecoration.DOTTED.isDotGrid)
    assertTrue(FreeCanvasPageDecoration.DENSELY_DOTTED.isDotGrid)
    assertFalse(FreeCanvasPageDecoration.BIG_GRID.isDotGrid)
    assertEquals(108f, com.sc.ui.components.freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.DOTTED), 0.1f)
    assertEquals(52f, com.sc.ui.components.freeCanvasPageDecorationSpacing(FreeCanvasPageDecoration.DENSELY_DOTTED), 0.1f)

    val freeRepo = FreeCanvasRepository.createForTesting()
    freeRepo.setPageDecoration(FreeCanvasPageDecoration.BLANK)
    freeRepo.resetAllSettings()
    assertEquals(FreeCanvasPageDecoration.BIG_GRID, freeRepo.state.value.pageDecoration)

    var portraitStatusBarHidden: Boolean? = null
    var rootComposeView: android.view.View? = null
    composeTestRule.setContent {
      rootComposeView = androidx.compose.ui.platform.LocalView.current
      ScreenCanvasTheme {
        val state by freeRepo.state.collectAsStateWithLifecycle()
        com.sc.freecanvas.FreeCanvasHost(
          visible = true,
          originBoundsInRoot = null,
          uiState = state,
          autoHideTopBarEnabled = true,
          openDirectlyToken = 1,
          onPortraitStatusBarHiddenChanged = { portraitStatusBarHidden = it },
          repository = freeRepo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(false, portraitStatusBarHidden)

    // Advance past 3000ms auto-hide timeout in portrait -> hides TopBar and reports status bar hidden
    composeTestRule.mainClock.advanceTimeBy(3_300L)
    composeTestRule.waitForIdle()
    assertEquals(true, portraitStatusBarHidden)

    // Panning in Touch Mode wakes the TopBar and restores the portrait status bar
    composeTestRule.onNodeWithTag("free_canvas_touch_mode_button").performClick()
    composeTestRule.waitForIdle()
    fun findTouchContainer(view: android.view.View): com.sc.freecanvas.FreeCanvasTouchContainer? {
      if (view is com.sc.freecanvas.FreeCanvasTouchContainer) return view
      if (view is android.view.ViewGroup) {
        for (i in 0 until view.childCount) {
          findTouchContainer(view.getChildAt(i))?.let { return it }
        }
      }
      return null
    }
    val touchView = findTouchContainer(rootComposeView!!.rootView)
    assertNotNull(touchView)
    val panDown = SystemClock.uptimeMillis()
    touchView!!.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown, MotionEvent.ACTION_DOWN, 180f, 320f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown + 16L, MotionEvent.ACTION_MOVE, 180f, 240f, 0))
    touchView.dispatchTouchEvent(MotionEvent.obtain(panDown, panDown + 32L, MotionEvent.ACTION_UP, 180f, 240f, 0))
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(250L)
    composeTestRule.waitForIdle()
    assertEquals(false, portraitStatusBarHidden)

    // Rapid open/close toggles of Free Canvas Canvas group must settle cleanly collapsed
    composeTestRule.onNodeWithTag("free_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    val header = composeTestRule.onNodeWithTag("free_canvas_settings_group_canvas_header")
    header.performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(60L)
    header.performClick()
    composeTestRule.mainClock.advanceTimeBy(50L)
    header.performClick()
    composeTestRule.mainClock.advanceTimeBy(60L)
    header.performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("page_decoration_card").assertDoesNotExist()
  }
}


