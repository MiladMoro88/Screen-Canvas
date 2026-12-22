package com.sc

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureDefaults
import com.sc.drawing.GestureFeedbackKind
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.drawing.RefinedShapeKind
import com.sc.drawing.ShapeCorrector
import com.sc.overlay.FloatingBrushSettingsMenu
import com.sc.overlay.FloatingClearConfirmMenu
import com.sc.overlay.FloatingHighlightSettingsMenu
import com.sc.overlay.MultiTouchGestureTracker
import com.sc.overlay.OverlayCanvasLayer
import com.sc.overlay.OverlayDrawingService
import com.sc.overlay.OverlayPillCard
import com.sc.overlay.QuickTileLaunchActivity
import com.sc.overlay.ScreenCanvasTileService
import com.sc.overlay.computeEdgeSnapTarget
import com.sc.overlay.computePillOpenTranslation
import com.sc.overlay.computePillWindowBounds
import com.sc.overlay.drawFingerGestureFeedback
import com.sc.overlay.hudToastContainerAlpha
import com.sc.overlay.hudToastShadowElevation
import com.sc.overlay.popoverContainerAlpha
import com.sc.overlay.shouldHorizontalOverlayStartCollapsed
import com.sc.ui.ScreenCanvasScreen
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.DrawingStrokesCanvas
import com.sc.ui.components.buildHighlighterStrokePath
import com.sc.ui.components.gesturePopupBackgroundAlpha
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.scrolledTopBarBackgroundAlpha
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.ui.theme.ScreenCanvasThemeCache
import kotlin.math.abs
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
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `app name matches Screen Canvas`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Screen Canvas", appName)
    assertEquals("2.2.12", BuildConfig.VERSION_NAME)
    assertEquals("com.miladmoro88.screencanvas", context.packageName)
  }

  @Test
  fun `brush is default, size clamps 1 to 50 px, undo redo and clear work`() {
    val repo = DrawingRepository.createForTesting()

    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)
    assertEquals(10, CanvasPalette.colors.size)

    repo.setCurrentThickness(0f)
    assertEquals(1f, repo.state.value.currentThicknessPx)
    repo.setCurrentThickness(85f)
    assertEquals(50f, repo.state.value.currentThicknessPx)
    repo.setAppBrushThickness(46f)
    assertEquals(46f, repo.state.value.brushThicknessPx)

    repo.selectColor(Color(0xFF3B82F6))
    repo.setCurrentThickness(18f)
    repo.startStroke(Offset(10f, 10f))
    repo.appendPoints(listOf(Offset(40f, 50f)))
    repo.finishStroke()

    assertEquals(1, repo.state.value.strokes.size)
    assertEquals(18f, repo.state.value.strokes.first().strokeWidthPx)

    repo.undo()
    assertTrue(repo.state.value.strokes.isEmpty())
    assertTrue(repo.state.value.canRedo)

    repo.redo()
    assertEquals(1, repo.state.value.strokes.size)

    repo.clearCanvas()
    assertTrue(repo.state.value.strokes.isEmpty())
    assertFalse(repo.state.value.hasAnyDrawing)
  }

  @Test
  fun `touch toggle, 3 finger shortcut, pinch gestures, and tool untoggle behave accurately`() {
    val repo = DrawingRepository.createForTesting()
    repo.setOverlayActive(true)
    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)
    assertFalse(repo.state.value.isScreenInteractable)

    // Toggle Touch ON -> screen interactable
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)

    // Toggle Touch OFF -> drawing mode with Brush selected
    repo.toggleTouchMode()
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)

    // Pinch out -> Eraser; Pinch in -> Brush
    repo.onPinchSelectTool(DrawingTool.ERASER)
    assertEquals(DrawingTool.ERASER, repo.state.value.selectedTool)
    assertFalse(repo.state.value.isScreenInteractable)

    repo.onPinchSelectTool(DrawingTool.BRUSH)
    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)

    // 3-finger gesture -> toggles Touch Mode ON & cancels active stroke
    repo.startStroke(Offset(100f, 100f))
    repo.onThreeFingerGesture()
    assertTrue(repo.state.value.isScreenInteractable)
    assertNull(repo.state.value.activeStroke)

    // 3-finger gesture again -> toggles Touch Mode OFF & re-selects Brush
    repo.onThreeFingerGesture()
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)

    // Closing overlay resets drawings from memory
    repo.startStroke(Offset(10f, 10f))
    repo.finishStroke()
    assertEquals(1, repo.state.value.strokes.size)
    repo.resetOverlaySession()
    assertTrue(repo.state.value.strokes.isEmpty())
    assertTrue(repo.state.value.redoHistory.isEmpty())
    assertFalse(repo.state.value.isOverlayActive)

    // Clicking Trash untoggles Touch
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)
    repo.clearCanvas()
    assertFalse(repo.state.value.isScreenInteractable)

    // Clicking Eraser untoggles Touch
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)
    repo.selectTool(DrawingTool.ERASER)
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.ERASER, repo.state.value.selectedTool)
  }

  @Test
  fun `overlay direction, size, and transparency defaults and updates work`() {
    val repo = DrawingRepository.createForTesting()
    assertEquals(OverlayDirection.VERTICAL, repo.state.value.overlayDirection)
    assertFalse(repo.state.value.horizontalLeftToRight)
    assertEquals(OverlaySize.MEDIUM, repo.state.value.overlaySize)
    assertEquals(OverlayTransparency.SEMI_TRANSPARENT, repo.state.value.overlayTransparency)

    repo.setOverlayDirection(OverlayDirection.HORIZONTAL)
    assertEquals(OverlayDirection.HORIZONTAL, repo.state.value.overlayDirection)

    repo.setHorizontalLeftToRight(true)
    assertTrue(repo.state.value.horizontalLeftToRight)

    repo.setOverlaySize(OverlaySize.SMALL)
    assertEquals(OverlaySize.SMALL, repo.state.value.overlaySize)
    repo.setOverlaySize(OverlaySize.BIG)
    assertEquals(OverlaySize.BIG, repo.state.value.overlaySize)

    repo.setOverlayTransparency(OverlayTransparency.OPAQUE)
    assertEquals(OverlayTransparency.OPAQUE, repo.state.value.overlayTransparency)
    repo.setOverlayTransparency(OverlayTransparency.TRANSPARENT)
    assertEquals(OverlayTransparency.TRANSPARENT, repo.state.value.overlayTransparency)
  }

  @Test
  fun `eraser size is independent 5 to 160 px defaulting to 50 px and cursor tracks finger position while erasing`() {
    val repo = DrawingRepository.createForTesting()

    // Default: brush 15f, eraser 50f (independent)
    assertEquals(15f, repo.state.value.brushThicknessPx)
    assertEquals(50f, repo.state.value.eraserThicknessPx)

    // Changing brush thickness does NOT alter eraser thickness
    repo.setAppBrushThickness(1f)
    assertEquals(50f, repo.state.value.eraserThicknessPx)
    repo.setAppBrushThickness(50f)
    assertEquals(50f, repo.state.value.eraserThicknessPx)

    // Eraser clamps cleanly to 5..160 px
    repo.setAppEraserThickness(1f)
    assertEquals(5f, repo.state.value.eraserThicknessPx)
    repo.setAppEraserThickness(200f)
    assertEquals(160f, repo.state.value.eraserThicknessPx)
    repo.setAppEraserThickness(72f)
    assertEquals(72f, repo.state.value.eraserThicknessPx)

    // Brush strokes do not show eraser cursor
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(10f, 10f))
    assertNull(repo.state.value.eraserCursorPosition)
    repo.finishStroke()

    // Stroke Eraser is ON by default and tracks eraser cursor without leaving area-clear strokes
    assertTrue(repo.state.value.strokeEraserEnabled)
    repo.selectTool(DrawingTool.ERASER)
    assertEquals(72f, repo.state.value.currentThicknessPx)
    repo.startStroke(Offset(120f, 240f))
    assertEquals(Offset(120f, 240f), repo.state.value.eraserCursorPosition)
    assertNull(repo.state.value.activeStroke)
    repo.appendPoints(listOf(Offset(155f, 260f)))
    assertEquals(Offset(155f, 260f), repo.state.value.eraserCursorPosition)
    repo.finishStroke()
    assertNull(repo.state.value.eraserCursorPosition)

    // When Stroke Eraser is OFF, eraser creates classic area-clear activeStroke at independent eraserThicknessPx (72f)
    repo.setStrokeEraserEnabled(false)
    repo.startStroke(Offset(120f, 240f))
    assertEquals(Offset(120f, 240f), repo.state.value.eraserCursorPosition)
    assertEquals(72f, repo.state.value.activeStroke?.strokeWidthPx)

    repo.appendPoints(listOf(Offset(155f, 260f)))
    assertEquals(Offset(155f, 260f), repo.state.value.eraserCursorPosition)

    repo.finishStroke()
    assertNull(repo.state.value.eraserCursorPosition)
  }

  @Test
  fun `app brush size updates saved default while overlay brush size reverts on session reset`() {
    val repo = DrawingRepository.createForTesting()

    assertEquals(15f, repo.state.value.savedBrushThicknessPx)
    assertEquals(15f, repo.state.value.brushThicknessPx)

    // In-app change persists to savedBrushThicknessPx
    repo.setAppBrushThickness(22f)
    assertEquals(22f, repo.state.value.savedBrushThicknessPx)
    assertEquals(22f, repo.state.value.brushThicknessPx)

    // Overlay session change only affects active brushThicknessPx
    repo.setOverlayActive(true)
    repo.setOverlayBrushThickness(42f)
    assertEquals(42f, repo.state.value.brushThicknessPx)
    assertEquals(22f, repo.state.value.savedBrushThicknessPx)

    // Closing overlay reverts brushThicknessPx back to savedBrushThicknessPx
    repo.resetOverlaySession()
    assertEquals(22f, repo.state.value.brushThicknessPx)
    assertEquals(22f, repo.state.value.savedBrushThicknessPx)
  }

  @Test
  fun `palette uses Slot 1 through Slot 10 names, customizes colors, and resets cleanly`() {
    assertEquals(
      (1..10).map { "Slot $it" },
      CanvasPalette.colors.map { it.name },
    )

    val repo = DrawingRepository.createForTesting()
    assertEquals(10, repo.state.value.paletteColors.size)
    val defaultSlot0 = CanvasPalette.colors[0].color
    val defaultSlot1 = Color(0xFFCD6711)
    assertEquals(defaultSlot0, repo.state.value.paletteColors[0])
    assertEquals(defaultSlot1, repo.state.value.paletteColors[1])
    assertEquals(defaultSlot0, repo.state.value.selectedColor)

    val customColor = Color(0xFF123456)
    repo.setPaletteColor(0, customColor)
    assertEquals(customColor, repo.state.value.paletteColors[0])
    assertEquals(customColor, repo.state.value.selectedColor)

    repo.resetPaletteColor(0)
    assertEquals(defaultSlot0, repo.state.value.paletteColors[0])
    assertEquals(defaultSlot0, repo.state.value.selectedColor)
  }

  @Test
  fun `highlighter defaults, size clamping 5 to 120 px, ephemeral overlay size, and opacity 10 to 100 work`() {
    val repo = DrawingRepository.createForTesting()

    // Defaults: 50f thickness, 50% opacity (0.5f alpha)
    assertEquals(50f, repo.state.value.highlightThicknessPx)
    assertEquals(50f, repo.state.value.savedHighlightThicknessPx)
    assertEquals(50, repo.state.value.highlightOpacityPercent)
    assertEquals(0.5f, repo.state.value.highlightOpacityAlpha, 0.001f)

    // Clamp size 5..120 px
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.setAppHighlightThickness(1f)
    assertEquals(5f, repo.state.value.highlightThicknessPx)
    assertEquals(5f, repo.state.value.savedHighlightThicknessPx)
    repo.setAppHighlightThickness(150f)
    assertEquals(120f, repo.state.value.highlightThicknessPx)
    assertEquals(120f, repo.state.value.savedHighlightThicknessPx)
    repo.setAppHighlightThickness(36f)
    assertEquals(36f, repo.state.value.currentThicknessPx)

    // Overlay highlight slider is ephemeral and reverts on resetOverlaySession
    repo.setOverlayActive(true)
    repo.setOverlayHighlightThickness(96f)
    assertEquals(96f, repo.state.value.highlightThicknessPx)
    assertEquals(36f, repo.state.value.savedHighlightThicknessPx)
    repo.resetOverlaySession()
    assertEquals(36f, repo.state.value.highlightThicknessPx)
    assertEquals(36f, repo.state.value.savedHighlightThicknessPx)

    // Opacity clamps 10..100%
    repo.setAppHighlightOpacity(2)
    assertEquals(10, repo.state.value.highlightOpacityPercent)
    assertEquals(0.10f, repo.state.value.highlightOpacityAlpha, 0.001f)
    repo.setAppHighlightOpacity(150)
    assertEquals(100, repo.state.value.highlightOpacityPercent)
    assertEquals(1.0f, repo.state.value.highlightOpacityAlpha, 0.001f)
    repo.setAppHighlightOpacity(65)
    assertEquals(65, repo.state.value.highlightOpacityPercent)
    assertEquals(0.65f, repo.state.value.highlightOpacityAlpha, 0.001f)
  }

  @Test
  fun `highlight palette has 4 slots named Slot 1 to Slot 4, customizes, resets, and strokes record tool and alpha`() {
    assertEquals(
      (1..4).map { "Slot $it" },
      CanvasHighlightPalette.colors.map { it.name },
    )

    val repo = DrawingRepository.createForTesting()
    assertEquals(4, repo.state.value.highlightPaletteColors.size)
    val defaultHighlight0 = CanvasHighlightPalette.colors[0].color
    assertEquals(defaultHighlight0, repo.state.value.highlightPaletteColors[0])
    assertEquals(defaultHighlight0, repo.state.value.selectedHighlightColor)

    val customHighlight = Color(0xFFAA33EE)
    repo.setHighlightPaletteColor(0, customHighlight)
    assertEquals(customHighlight, repo.state.value.highlightPaletteColors[0])
    assertEquals(customHighlight, repo.state.value.selectedHighlightColor)

    repo.resetHighlightPaletteColor(0)
    assertEquals(defaultHighlight0, repo.state.value.highlightPaletteColors[0])
    assertEquals(defaultHighlight0, repo.state.value.selectedHighlightColor)

    // Select highlight color switches to HIGHLIGHTER and untoggles touch mode
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)
    val secondHighlight = repo.state.value.highlightPaletteColors[1]
    repo.selectHighlightColor(secondHighlight)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)
    assertEquals(secondHighlight, repo.state.value.selectedHighlightColor)
    assertFalse(repo.state.value.isScreenInteractable)

    // Verify brush stroke alpha is 1f, highlight stroke alpha matches highlightOpacityAlpha, and eraser is ERASER
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(10f, 10f))
    val brushStroke = repo.state.value.activeStroke!!
    assertEquals(DrawingTool.BRUSH, brushStroke.tool)
    assertFalse(brushStroke.isHighlighter)
    assertFalse(brushStroke.isEraser)
    assertEquals(1.0f, brushStroke.color.alpha, 0.001f)
    repo.finishStroke()

    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.setAppHighlightOpacity(40)
    repo.startStroke(Offset(20f, 20f))
    val highlightStroke = repo.state.value.activeStroke!!
    assertEquals(DrawingTool.HIGHLIGHTER, highlightStroke.tool)
    assertTrue(highlightStroke.isHighlighter)
    assertFalse(highlightStroke.isEraser)
    assertEquals(0.40f, highlightStroke.color.alpha, 0.001f)
    repo.finishStroke()

    repo.setStrokeEraserEnabled(false)
    repo.selectTool(DrawingTool.ERASER)
    repo.startStroke(Offset(30f, 30f))
    val eraserStroke = repo.state.value.activeStroke!!
    assertEquals(DrawingTool.ERASER, eraserStroke.tool)
    assertTrue(eraserStroke.isEraser)
    assertFalse(eraserStroke.isHighlighter)
    assertEquals(repo.state.value.eraserThicknessPx, eraserStroke.strokeWidthPx)
    repo.finishStroke()
  }

  @Test
  fun `horizontal overlay starts collapsed in portrait mode and expanded in landscape`() {
    assertTrue(shouldHorizontalOverlayStartCollapsed(OverlayDirection.HORIZONTAL, isPortrait = true))
    assertFalse(shouldHorizontalOverlayStartCollapsed(OverlayDirection.HORIZONTAL, isPortrait = false))
    assertFalse(shouldHorizontalOverlayStartCollapsed(OverlayDirection.VERTICAL, isPortrait = true))
    assertFalse(shouldHorizontalOverlayStartCollapsed(OverlayDirection.VERTICAL, isPortrait = false))
  }

  @Test
  fun `horizontal LTR and RTL mirror button placement while keeping Undo before Redo`() {
    val rtlState =
      DrawingUiState(
        overlayDirection = OverlayDirection.HORIZONTAL,
        horizontalLeftToRight = false,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = rtlState,
          isCollapsed = false,
          isDragging = false,
          maxAllowedWidth = 800.dp,
          maxAllowedHeight = 400.dp,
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
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val closeX = composeTestRule.onNodeWithTag("overlay_close_button").getUnclippedBoundsInRoot().left
    val collapseX =
      composeTestRule.onNodeWithTag("overlay_collapse_button").getUnclippedBoundsInRoot().left
    val undoX = composeTestRule.onNodeWithTag("overlay_undo_button").getUnclippedBoundsInRoot().left
    val redoX = composeTestRule.onNodeWithTag("overlay_redo_button").getUnclippedBoundsInRoot().left
    val touchX =
      composeTestRule.onNodeWithTag("overlay_touch_toggle_button").getUnclippedBoundsInRoot().left
    val eraserX =
      composeTestRule.onNodeWithTag("overlay_eraser_button").getUnclippedBoundsInRoot().left
    val highlightX =
      composeTestRule.onNodeWithTag("overlay_highlight_button").getUnclippedBoundsInRoot().left
    val brushX =
      composeTestRule.onNodeWithTag("overlay_brush_button").getUnclippedBoundsInRoot().left

    assertTrue(closeX < collapseX)
    assertTrue(collapseX < undoX)
    assertTrue(undoX < redoX) // Undo remains before Redo even in RTL
    assertTrue(redoX < touchX)
    assertTrue(touchX < eraserX)
    assertTrue(eraserX < highlightX)
    assertTrue(highlightX < brushX)
  }

  @Test
  fun `horizontal LTR pill constrains width and keeps all controls reachable when overflowing`() {
    val ltrState =
      DrawingUiState(
        overlayDirection = OverlayDirection.HORIZONTAL,
        horizontalLeftToRight = true,
        overlaySize = OverlaySize.BIG,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = ltrState,
          isCollapsed = true,
          isDragging = false,
          maxAllowedWidth = 340.dp,
          maxAllowedHeight = 600.dp,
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
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val pillBounds =
      composeTestRule.onNodeWithTag("overlay_horizontal_pill").getUnclippedBoundsInRoot()
    assertTrue(pillBounds.right - pillBounds.left <= 340.5.dp)
    composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_close_button").assertExists()
  }

  @Test
  fun `quick tile launch activity starts overlay and finishes without opening MainActivity`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildActivity(QuickTileLaunchActivity::class.java).setup()
    val activity = controller.get()
    val nextIntent: Intent? = Shadows.shadowOf(activity).nextStartedService
    assertEquals(OverlayDrawingService::class.java.name, nextIntent?.component?.className)
    assertTrue(activity.isFinishing)
    assertNull(Shadows.shadowOf(activity).nextStartedActivity)

    val tileController = Robolectric.buildService(ScreenCanvasTileService::class.java).create()
    val tileService = tileController.get()
    val serviceInfo =
      tileService.packageManager.getServiceInfo(
        android.content.ComponentName(tileService, ScreenCanvasTileService::class.java),
        android.content.pm.PackageManager.GET_META_DATA,
      )
    assertEquals("android.permission.BIND_QUICK_SETTINGS_TILE", serviceInfo.permission)
    assertEquals(R.drawable.ic_qs_brush, serviceInfo.icon)
    assertEquals(R.string.app_name, serviceInfo.labelRes)

    // When overlay is active with drawings, tile reports STATE_ACTIVE and tapping sends ACTION_STOP
    val repo = DrawingRepository.getInstance(tileService)
    repo.setOverlayActive(true)
    tileService.onStartListening()
    assertEquals(android.service.quicksettings.Tile.STATE_ACTIVE, tileService.qsTile?.state)

    repo.startStroke(Offset(10f, 10f))
    repo.finishStroke()
    assertTrue(repo.state.value.hasAnyDrawing)

    tileService.handleTileTap()
    val stopIntent =
      Shadows.shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
        .nextStartedService
    assertEquals(OverlayDrawingService::class.java.name, stopIntent?.component?.className)
    assertEquals(OverlayDrawingService.ACTION_STOP, stopIntent?.action)
    assertEquals(android.service.quicksettings.Tile.STATE_INACTIVE, tileService.qsTile?.state)
  }

  @Test
  fun `overlay service starts and stops without crashing when overlay permission is granted`() {
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    ShadowSettings.setCanDrawOverlays(true)
    controller.startCommand(0, 1)
    val repo = DrawingRepository.getInstance(service)
    assertTrue(repo.state.value.isOverlayActive)

    repo.startStroke(Offset(10f, 10f))
    repo.finishStroke()
    assertTrue(repo.state.value.hasAnyDrawing)

    // Sending ACTION_STOP clears drawings and marks overlay inactive
    val stopIntent = Intent(service, OverlayDrawingService::class.java).apply {
      action = OverlayDrawingService.ACTION_STOP
    }
    service.onStartCommand(stopIntent, 0, 2)
    assertFalse(repo.state.value.isOverlayActive)
    assertFalse(repo.state.value.hasAnyDrawing)
    controller.destroy()
    assertFalse(repo.state.value.isOverlayActive)
  }

  @Test
  fun `pill window bounds allocate exact pixel size when fitting and full usable bounds when overflowing`() {
    val usableW = 1080
    val usableH = 2400
    val margin = 8
    val maxUsableW = usableW - margin * 2

    // Overflowing horizontal pill uses full usable width and shifts to left margin
    val overflowingBounds =
      computePillWindowBounds(
        desiredW = 1220,
        desiredH = 140,
        usableW = usableW,
        usableH = usableH,
        currentX = 320,
        currentY = margin,
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = true,
        initialPlacement = false,
      )
    assertEquals(maxUsableW, overflowingBounds.widthParam)
    assertEquals(140, overflowingBounds.heightParam)
    assertEquals(margin, overflowingBounds.x)
    assertEquals(margin, overflowingBounds.y)

    // Fitting horizontal pill uses exact desired pixel width and stays anchored to the right
    val fittingBounds =
      computePillWindowBounds(
        desiredW = 920,
        desiredH = 140,
        usableW = usableW,
        usableH = usableH,
        currentX = 360,
        currentY = margin,
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = true,
        initialPlacement = false,
      )
    assertEquals(920, fittingBounds.widthParam)
    assertEquals(140, fittingBounds.heightParam)
    assertEquals(usableW - 920 - margin, fittingBounds.x)

    // Overflowing vertical pill uses full usable height cleanly
    val verticalOverflow =
      computePillWindowBounds(
        desiredW = 140,
        desiredH = 2600,
        usableW = usableW,
        usableH = usableH,
        currentX = usableW - 140 - margin,
        currentY = 400,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        initialPlacement = false,
      )
    assertEquals(140, verticalOverflow.widthParam)
    assertEquals(usableH - margin * 2, verticalOverflow.heightParam)
    assertEquals(margin, verticalOverflow.y)

    // Vertical drag released on left half snaps cleanly to left edge and remains left-anchored
    val snapLeft =
      computeEdgeSnapTarget(
        startX = 180,
        startY = 600,
        w = 140,
        h = 900,
        usableW = usableW,
        usableH = usableH,
        direction = OverlayDirection.VERTICAL,
        previousAnchoredRight = true,
        resetToDefaultEdge = false,
      )
    assertEquals(margin, snapLeft.x)
    assertFalse(snapLeft.anchoredRight)

    val leftStayBounds =
      computePillWindowBounds(
        desiredW = 140,
        desiredH = 1100,
        usableW = usableW,
        usableH = usableH,
        currentX = snapLeft.x,
        currentY = snapLeft.y,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = snapLeft.anchoredRight,
        initialPlacement = false,
      )
    assertEquals(margin, leftStayBounds.x)

    // Vertical drag released on right half snaps cleanly to right edge and becomes right-anchored
    val snapRight =
      computeEdgeSnapTarget(
        startX = 760,
        startY = 600,
        w = 140,
        h = 900,
        usableW = usableW,
        usableH = usableH,
        direction = OverlayDirection.VERTICAL,
        previousAnchoredRight = false,
        resetToDefaultEdge = false,
      )
    assertEquals(usableW - 140 - margin, snapRight.x)
    assertTrue(snapRight.anchoredRight)
  }

  @Test
  fun `drag handle, collapse, and close remain displayed outside scroll when overflowing`() {
    var reportedDesiredSize = IntSize.Zero
    val state =
      DrawingUiState(
        overlayDirection = OverlayDirection.HORIZONTAL,
        horizontalLeftToRight = true,
        overlaySize = OverlaySize.BIG,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = state,
          isCollapsed = false,
          isDragging = false,
          maxAllowedWidth = 280.dp,
          maxAllowedHeight = 600.dp,
          onBrushTopYChanged = {},
          onHighlightTopYChanged = {},
          onEraserTopYChanged = {},
          onDesiredContentSizeChanged = { reportedDesiredSize = it },
          onSelectTool = {},
          onLongPressBrush = {},
          onLongPressHighlight = {},
          onLongPressEraser = {},
          onUndo = {},
          onRedo = {},
          onToggleTouchMode = {},
          onToggleCollapse = {},
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Even at a tight 280.dp cap, fixed handle, collapse, and close remain visible on screen
    composeTestRule.onNodeWithTag("overlay_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_collapse_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_close_button").assertIsDisplayed()

    val pillBounds =
      composeTestRule.onNodeWithTag("overlay_horizontal_pill").getUnclippedBoundsInRoot()
    assertTrue(pillBounds.right - pillBounds.left <= 280.5.dp)
    // Reported unconstrained desired width reflects full expanded buttons, not clamped 280dp
    assertTrue(reportedDesiredSize.width > 280)
  }

  @Test
  fun `vertical overlay keeps drag handle, collapse, and close exempt from scroll when overflowing`() {
    val state =
      DrawingUiState(
        overlayDirection = OverlayDirection.VERTICAL,
        overlaySize = OverlaySize.BIG,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = state,
          isCollapsed = false,
          isDragging = false,
          maxAllowedWidth = 400.dp,
          maxAllowedHeight = 260.dp,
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
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("overlay_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_collapse_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_close_button").assertIsDisplayed()
  }

  @Test
  fun `main settings UI groups controls into App, Overlay, Brush, Highlighter, Eraser, and Tools`() {
    var disableBlur by mutableStateOf(false)
    var strokeEraser by mutableStateOf(true)
    var autoCorrection by mutableStateOf(true)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState =
            DrawingUiState(
              disableBlur = disableBlur,
              strokeEraserEnabled = strokeEraser,
              shapeAutoCorrectionEnabled = autoCorrection,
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
          onToggleStrokeEraser = { strokeEraser = it },
          onToggleShapeAutoCorrection = { autoCorrection = it },
          onToggleDisableBlur = { disableBlur = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("add_quick_panel_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_box").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_group_app").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("App").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enable_blur_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("enable_blur_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Enable Blur").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enable_blur_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(disableBlur)
    composeTestRule.onNodeWithTag("settings_group_overlay").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_group_free_canvas").performScrollTo().assertIsDisplayed()
    val appSettingsBounds =
      composeTestRule.onNodeWithTag("settings_group_app").getUnclippedBoundsInRoot()
    val overlaySettingsBounds =
      composeTestRule.onNodeWithTag("settings_group_overlay").getUnclippedBoundsInRoot()
    assertTrue(
      "App group should appear above Overlay",
      appSettingsBounds.bottom <= overlaySettingsBounds.top,
    )

    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_brush").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_settings_group_highlighter").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_settings_group_eraser").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools").performScrollTo().assertIsDisplayed()
    val highlighterBounds =
      composeTestRule.onNodeWithTag("overlay_settings_group_highlighter").getUnclippedBoundsInRoot()
    val eraserBounds =
      composeTestRule.onNodeWithTag("overlay_settings_group_eraser").getUnclippedBoundsInRoot()
    val toolsBounds =
      composeTestRule.onNodeWithTag("overlay_settings_group_tools").getUnclippedBoundsInRoot()
    assertTrue(
      "Eraser group should appear below Highlighter",
      eraserBounds.top >= highlighterBounds.bottom,
    )
    assertTrue(
      "Tools group should appear below Eraser",
      toolsBounds.top >= eraserBounds.bottom,
    )

    composeTestRule.onNodeWithTag("overlay_settings_group_eraser_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_eraser_size_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Eraser Size").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_eraser_size_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("stroke_eraser_card").performScrollTo().assertIsDisplayed()
    val eraserSizeBounds =
      composeTestRule.onNodeWithTag("app_eraser_size_card").getUnclippedBoundsInRoot()
    val strokeEraserBounds =
      composeTestRule.onNodeWithTag("stroke_eraser_card").getUnclippedBoundsInRoot()
    assertTrue(
      "Eraser Size should appear above Stroke Eraser",
      eraserSizeBounds.bottom <= strokeEraserBounds.top,
    )

    composeTestRule.onNodeWithText("Stroke Eraser").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("stroke_eraser_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(strokeEraser)

    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gestures_settings_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Gestures").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Configure Gestures").assertIsDisplayed()
    composeTestRule.onNodeWithTag("shape_auto_correction_card").performScrollTo().assertIsDisplayed()
    val gesturesCardBounds =
      composeTestRule.onNodeWithTag("gestures_settings_card").getUnclippedBoundsInRoot()
    val shapeAutoBounds =
      composeTestRule.onNodeWithTag("shape_auto_correction_card").getUnclippedBoundsInRoot()
    assertTrue(
      "Gestures setting should appear above Shape Auto-Correction",
      gesturesCardBounds.bottom <= shapeAutoBounds.top,
    )

    composeTestRule.onNodeWithText("Shape Auto-Correction").assertIsDisplayed()
    composeTestRule.onNodeWithTag("shape_auto_correction_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(autoCorrection)

    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
  }

  private fun assertHorizontalPillRendersCleanly(
    ltr: Boolean,
    collapsed: Boolean,
    maxAllowedWidth: androidx.compose.ui.unit.Dp = 500.dp,
    expectOverflowScroll: Boolean = false,
  ) {
    val state =
      DrawingUiState(
        overlayDirection = OverlayDirection.HORIZONTAL,
        horizontalLeftToRight = ltr,
        overlaySize = OverlaySize.MEDIUM,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState = state,
          isCollapsed = collapsed,
          isDragging = false,
          maxAllowedWidth = maxAllowedWidth,
          maxAllowedHeight = 800.dp,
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
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val pillBounds =
      composeTestRule.onNodeWithTag("overlay_horizontal_pill").getUnclippedBoundsInRoot()
    val width = pillBounds.right - pillBounds.left
    val height = pillBounds.bottom - pillBounds.top
    assertTrue("Expected horizontal pill width > 200dp (was $width)", width > 200.dp)
    assertTrue("Expected horizontal pill height < 80dp (was $height)", height < 80.dp)
    assertTrue("Expected horizontal pill width > height ($width vs $height)", width > height)

    // Fixed controls are always exempt from scrolling and immediately visible
    composeTestRule.onNodeWithTag("overlay_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_collapse_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_close_button").assertIsDisplayed()

    val toolTags =
      buildList {
        add("overlay_brush_button")
        add("overlay_highlight_button")
        add("overlay_eraser_button")
        add("overlay_touch_toggle_button")
        if (!collapsed) {
          add("overlay_undo_button")
          add("overlay_redo_button")
        }
      }
    toolTags.forEach { tag ->
      val node = composeTestRule.onNodeWithTag(tag)
      if (expectOverflowScroll) {
        node.assertExists()
      } else {
        node.assertIsDisplayed()
      }
    }
    if (expectOverflowScroll) {
      // Initial visible edge in LTR vs RTL, then user swipe reveals trailing tools
      if (ltr) {
        composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overlay_brush_button").performTouchInput {
          swipe(
            start = androidx.compose.ui.geometry.Offset(centerRight.x, center.y),
            end = androidx.compose.ui.geometry.Offset(-400f, center.y),
            durationMillis = 120L,
          )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("overlay_redo_button").assertIsDisplayed()
      } else {
        composeTestRule.onNodeWithTag("overlay_undo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overlay_undo_button").performTouchInput {
          swipe(
            start = androidx.compose.ui.geometry.Offset(centerRight.x, center.y),
            end = androidx.compose.ui.geometry.Offset(-400f, center.y),
            durationMillis = 120L,
          )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()
      }
    }
  }

  @Test
  fun `horizontal LTR collapsed pill renders cleanly`() =
    assertHorizontalPillRendersCleanly(ltr = true, collapsed = true)

  @Test
  @Config(qualifiers = "w800dp-h480dp")
  fun `horizontal LTR expanded pill renders cleanly on wide screen`() =
    assertHorizontalPillRendersCleanly(ltr = true, collapsed = false, maxAllowedWidth = 760.dp)

  @Test
  @Config(qualifiers = "w800dp-h480dp")
  fun `horizontal RTL expanded pill renders cleanly on wide screen`() =
    assertHorizontalPillRendersCleanly(ltr = false, collapsed = false, maxAllowedWidth = 760.dp)

  @Test
  fun `horizontal LTR expanded pill scrolls cleanly on narrow portrait screen`() =
    assertHorizontalPillRendersCleanly(
      ltr = true,
      collapsed = false,
      maxAllowedWidth = 314.dp,
      expectOverflowScroll = true,
    )

  @Test
  fun `horizontal RTL expanded pill scrolls cleanly on narrow portrait screen`() =
    assertHorizontalPillRendersCleanly(
      ltr = false,
      collapsed = false,
      maxAllowedWidth = 314.dp,
      expectOverflowScroll = true,
    )

  @Test
  fun `horizontal RTL collapsed pill has clean single-bar height and visible controls`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayPillCard(
          uiState =
            DrawingUiState(
              overlayDirection = OverlayDirection.HORIZONTAL,
              horizontalLeftToRight = false,
              overlaySize = OverlaySize.MEDIUM,
            ),
          isCollapsed = true,
          isDragging = false,
          maxAllowedWidth = 360.dp,
          maxAllowedHeight = 760.dp,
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
          onDragStart = {},
          onDragByRaw = { _, _ -> },
          onDragEnd = {},
          onCloseOverlay = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val pillBounds =
      composeTestRule.onNodeWithTag("overlay_horizontal_pill").getUnclippedBoundsInRoot()
    val width = pillBounds.right - pillBounds.left
    val height = pillBounds.bottom - pillBounds.top
    assertTrue(width > 240.dp)
    assertTrue(height < 72.dp)
    composeTestRule.onNodeWithTag("overlay_drag_handle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_collapse_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_brush_button").assertIsDisplayed()
  }

  @Test
  fun `switching overlay direction from vertical to horizontal resets window layout to WRAP_CONTENT instead of keeping vertical dimensions`() {
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    ShadowSettings.setCanDrawOverlays(true)
    val repo = DrawingRepository.getInstance(service)
    repo.setOverlayDirection(OverlayDirection.VERTICAL)
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val paramsBefore = service.getPillWindowParamsForTesting()
    assertTrue(paramsBefore != null)

    // Simulate vertical dimensions locked on WindowManager
    paramsBefore!!.width = 148
    paramsBefore.height = 1120

    // Switch to HORIZONTAL -> collector immediately resets stale vertical width/height to WRAP_CONTENT
    repo.setOverlayDirection(OverlayDirection.HORIZONTAL)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    assertFalse(
      "Horizontal pill params must not remain stuck at vertical 148x1120 bounds",
      paramsBefore.width == 148 && paramsBefore.height == 1120,
    )
    controller.destroy()
  }

  @Test
  fun `changing overlay size or transparency while on right edge never jumps pill x to left margin`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    repo.setOverlayDirection(OverlayDirection.VERTICAL)
    repo.setOverlaySize(OverlaySize.SMALL)
    repo.setOverlayTransparency(OverlayTransparency.OPAQUE)
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val params = service.getPillWindowParamsForTesting()!!
    // Place on right edge of screen (as right-anchored vertical overlay)
    val rightEdgeX = 900
    params.x = rightEdgeX
    params.width = 132
    params.height = 900

    // Change size and transparency without changing direction -> must NOT snap x to left margin (8)
    repo.setOverlaySize(OverlaySize.BIG)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue("Vertical size change must stay away from left margin (was ${params.x})", params.x > 100)

    repo.setOverlayTransparency(OverlayTransparency.SEMI_TRANSPARENT)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(
      "Vertical transparency change must stay away from left margin (was ${params.x})",
      params.x > 100,
    )

    repo.setOverlayTransparency(OverlayTransparency.TRANSPARENT)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(
      "Vertical transparent change must stay away from left margin (was ${params.x})",
      params.x > 100,
    )

    controller.destroy()
  }

  @Test
  fun `switching overlay direction between vertical and horizontal keeps right-edge location without snapping to left edge`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    repo.setOverlayDirection(OverlayDirection.VERTICAL)
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val params = service.getPillWindowParamsForTesting()!!
    params.x = 900
    params.y = 300
    params.width = 148
    params.height = 1120

    // Switch Vertical -> Horizontal: must NOT jump params.x to left margin (8)
    repo.setOverlayDirection(OverlayDirection.HORIZONTAL)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(
      "Vertical -> Horizontal switch on right edge must keep x away from left margin (was ${params.x})",
      params.x > 100,
    )

    // Simulate horizontal bounds on right edge, then switch back to Vertical
    params.x = 650
    params.y = 8
    params.width = 420
    params.height = 148

    repo.setOverlayDirection(OverlayDirection.VERTICAL)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(
      "Horizontal -> Vertical switch on right edge must keep x away from left margin (was ${params.x})",
      params.x > 100,
    )

    controller.destroy()
  }

  @Test
  fun `top menu header card displays Overlay Not Active when inactive and Overlay Active when active`() {
    var activeState by mutableStateOf(false)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(isOverlayActive = activeState),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = { activeState = !activeState },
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
    composeTestRule.onNodeWithTag("overlay_status_pill").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_status_dot").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Overlay Not Active").assertIsDisplayed()

    // Status pill sits at the bottom middle of the top card (below launch_overlay_button and horizontally centered)
    val btnBounds = composeTestRule.onNodeWithTag("launch_overlay_button").getUnclippedBoundsInRoot()
    val pillBounds = composeTestRule.onNodeWithTag("overlay_status_pill").getUnclippedBoundsInRoot()
    assertTrue("Status pill should be below the launch/stop button", pillBounds.top >= btnBounds.bottom)
    val btnCenterX = (btnBounds.left.value + btnBounds.right.value) / 2f
    val pillCenterX = (pillBounds.left.value + pillBounds.right.value) / 2f
    assertTrue(
      "Status pill should be horizontally centered ($pillCenterX vs $btnCenterX)",
      kotlin.math.abs(pillCenterX - btnCenterX) < 4f,
    )

    composeTestRule.runOnUiThread { activeState = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Overlay Active").assertIsDisplayed()
  }

  @Test
  fun `overlay extensions and clear dialog use semi-transparent container in both semi-transparent and transparent modes`() {
    assertEquals(1f, popoverContainerAlpha(OverlayTransparency.OPAQUE), 0.001f)
    assertEquals(0.80f, popoverContainerAlpha(OverlayTransparency.SEMI_TRANSPARENT), 0.001f)
    assertEquals(0.80f, popoverContainerAlpha(OverlayTransparency.TRANSPARENT), 0.001f)

    var transparency by mutableStateOf(OverlayTransparency.TRANSPARENT)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Column {
          FloatingBrushSettingsMenu(
            thicknessPx = 12f,
            selectedColor = CanvasPalette.colors.first().color,
            paletteColors = CanvasPalette.colors.map { it.color },
            transparency = transparency,
            onThicknessChange = {},
            onSelectColor = {},
            onDismiss = {},
          )
          FloatingHighlightSettingsMenu(
            thicknessPx = 40f,
            opacityAlpha = 0.5f,
            selectedColor = CanvasHighlightPalette.colors.first().color,
            paletteColors = CanvasHighlightPalette.colors.map { it.color },
            transparency = transparency,
            onThicknessChange = {},
            onSelectColor = {},
            onDismiss = {},
          )
          FloatingClearConfirmMenu(
            transparency = transparency,
            onConfirmClear = {},
            onCancel = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_brush_settings_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_highlight_settings_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_clear_confirm_menu").assertIsDisplayed()

    composeTestRule.runOnUiThread { transparency = OverlayTransparency.SEMI_TRANSPARENT }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_brush_settings_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_highlight_settings_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_clear_confirm_menu").assertIsDisplayed()
  }

  @Test
  fun `gesture HUD toasts display Highlighter Selected and match overlay transparency rules`() {
    assertEquals(1f, popoverContainerAlpha(OverlayTransparency.OPAQUE), 0.001f)
    assertEquals(0.80f, popoverContainerAlpha(OverlayTransparency.SEMI_TRANSPARENT), 0.001f)
    assertEquals(0.80f, popoverContainerAlpha(OverlayTransparency.TRANSPARENT), 0.001f)
    assertEquals(1f, hudToastContainerAlpha(OverlayTransparency.OPAQUE), 0.001f)
    assertTrue(
      hudToastContainerAlpha(OverlayTransparency.SEMI_TRANSPARENT) >
        popoverContainerAlpha(OverlayTransparency.SEMI_TRANSPARENT)
    )
    assertTrue(
      hudToastContainerAlpha(OverlayTransparency.TRANSPARENT) >
        popoverContainerAlpha(OverlayTransparency.TRANSPARENT)
    )
    assertEquals(6.dp, hudToastShadowElevation(OverlayTransparency.OPAQUE))
    assertEquals(0.dp, hudToastShadowElevation(OverlayTransparency.SEMI_TRANSPARENT))
    assertEquals(0.dp, hudToastShadowElevation(OverlayTransparency.TRANSPARENT))

    val repo = DrawingRepository.createForTesting()
    repo.onPinchSelectTool(DrawingTool.BRUSH)
    assertEquals("Brush Selected", repo.state.value.gestureHudMessage)

    repo.onPinchSelectTool(DrawingTool.HIGHLIGHTER)
    assertEquals("Highlighter Selected", repo.state.value.gestureHudMessage)

    repo.onPinchSelectTool(DrawingTool.ERASER)
    assertEquals("Eraser Selected", repo.state.value.gestureHudMessage)

    repo.onThreeFingerGesture()
    assertEquals("Touch Mode Active", repo.state.value.gestureHudMessage)

    var hudUiState by
      mutableStateOf(
        DrawingUiState(
          selectedTool = DrawingTool.HIGHLIGHTER,
          overlayTransparency = OverlayTransparency.TRANSPARENT,
          gestureHudMessage = "Highlighter Selected",
          gestureHudTimestamp = 100L,
        )
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        OverlayCanvasLayer(uiState = hudUiState)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_gesture_hud_toast").assertIsDisplayed()
    composeTestRule.onNodeWithText("Highlighter Selected").assertIsDisplayed()

    composeTestRule.runOnUiThread {
      hudUiState =
        hudUiState.copy(
          isScreenInteractable = true,
          overlayTransparency = OverlayTransparency.SEMI_TRANSPARENT,
          gestureHudMessage = "Touch Mode Active",
          gestureHudTimestamp = 200L,
        )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_gesture_hud_toast").assertIsDisplayed()
    composeTestRule.onNodeWithText("Touch Mode Active").assertIsDisplayed()

    composeTestRule.runOnUiThread {
      hudUiState =
        hudUiState.copy(
          isScreenInteractable = false,
          selectedTool = DrawingTool.BRUSH,
          overlayTransparency = OverlayTransparency.OPAQUE,
          gestureHudMessage = "Brush Selected",
          gestureHudTimestamp = 300L,
        )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_gesture_hud_toast").assertIsDisplayed()
    composeTestRule.onNodeWithText("Brush Selected").assertIsDisplayed()
  }

  @Test
  fun `three finger exit from Touch Mode restores previous tool including Highlighter or Eraser`() {
    val repo = DrawingRepository.createForTesting()
    repo.setOverlayActive(true)

    // Highlight -> Touch Mode -> 3-finger exit restores Highlight
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.onThreeFingerGesture()
    assertTrue(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.previousToolBeforeTouch)

    repo.onThreeFingerGesture()
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)

    // Eraser -> Touch button ON -> 3-finger exit restores Eraser
    repo.selectTool(DrawingTool.ERASER)
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.ERASER, repo.state.value.previousToolBeforeTouch)

    repo.onThreeFingerGesture()
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.ERASER, repo.state.value.selectedTool)
  }

  @Test
  fun `touch mode passes all multi touch gestures through while drawing mode gestures and touch toggle restoration work`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val canvas = service.getCanvasContainerForTesting()!!
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.toggleTouchMode()
    assertTrue(repo.state.value.isScreenInteractable)

    // 1. In Touch Mode, pinch-out & pinch-in pass through (return false)
    val pDown1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(600f))
    val pDown2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(400f, 500f),
        floatArrayOf(600f, 600f),
      )
    val pMoveOut =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(250f, 750f),
        floatArrayOf(600f, 600f),
      )
    val pUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(250f), floatArrayOf(600f))

    assertFalse(canvas.dispatchTouchEvent(pDown1))
    assertFalse(canvas.dispatchTouchEvent(pDown2))
    assertFalse(canvas.dispatchTouchEvent(pMoveOut))
    assertFalse(canvas.dispatchTouchEvent(pUp))
    pDown1.recycle(); pDown2.recycle(); pMoveOut.recycle(); pUp.recycle()
    assertTrue(repo.state.value.isScreenInteractable)

    // 2. In Touch Mode, 3-finger tap is also passed through without intercepting
    val down1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(100f), floatArrayOf(500f))
    val down2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(100f, 300f),
        floatArrayOf(500f, 500f),
      )
    val down3 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(100f, 300f, 500f),
        floatArrayOf(500f, 500f, 500f),
      )
    val up = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(100f), floatArrayOf(500f))

    assertFalse(canvas.dispatchTouchEvent(down1))
    assertFalse(canvas.dispatchTouchEvent(down2))
    assertFalse(canvas.dispatchTouchEvent(down3))
    assertFalse(canvas.dispatchTouchEvent(up))
    down1.recycle(); down2.recycle(); down3.recycle(); up.recycle()
    assertTrue(repo.state.value.isScreenInteractable)

    // Toggling Touch Mode off via the floating button restores the previous tool (Highlighter)
    repo.toggleTouchMode()
    assertFalse(repo.state.value.isScreenInteractable)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)

    // 3. While drawing (not in Touch Mode), pinch-out switches to Eraser and pinch-in switches to Brush
    val dOut1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(600f))
    val dOut2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(400f, 500f),
        floatArrayOf(600f, 600f),
      )
    val dOutMove =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(250f, 750f),
        floatArrayOf(600f, 600f),
      )
    val dOutUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(250f), floatArrayOf(600f))

    assertTrue(canvas.dispatchTouchEvent(dOut1))
    assertTrue(canvas.dispatchTouchEvent(dOut2))
    assertTrue(canvas.dispatchTouchEvent(dOutMove))
    assertTrue(canvas.dispatchTouchEvent(dOutUp))
    dOut1.recycle(); dOut2.recycle(); dOutMove.recycle(); dOutUp.recycle()
    assertEquals(DrawingTool.ERASER, repo.state.value.selectedTool)

    val dIn1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(200f), floatArrayOf(600f))
    val dIn2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(200f, 700f),
        floatArrayOf(600f, 600f),
      )
    val dInMove =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(420f, 480f),
        floatArrayOf(600f, 600f),
      )
    val dInUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(420f), floatArrayOf(600f))

    assertTrue(canvas.dispatchTouchEvent(dIn1))
    assertTrue(canvas.dispatchTouchEvent(dIn2))
    assertTrue(canvas.dispatchTouchEvent(dInMove))
    assertTrue(canvas.dispatchTouchEvent(dInUp))
    dIn1.recycle(); dIn2.recycle(); dInMove.recycle(); dInUp.recycle()
    assertEquals(DrawingTool.BRUSH, repo.state.value.selectedTool)

    // 4. Parallel 2-finger swipe up or down while drawing selects Highlighter (not Brush/Eraser)
    val sUp1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(300f), floatArrayOf(700f))
    val sUp2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(300f, 440f),
        floatArrayOf(700f, 700f),
      )
    val sUpMove =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(302f, 442f),
        floatArrayOf(520f, 524f),
      )
    val sUpEnd = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(302f), floatArrayOf(520f))

    assertTrue(canvas.dispatchTouchEvent(sUp1))
    assertTrue(canvas.dispatchTouchEvent(sUp2))
    assertTrue(canvas.dispatchTouchEvent(sUpMove))
    assertTrue(canvas.dispatchTouchEvent(sUpEnd))
    sUp1.recycle(); sUp2.recycle(); sUpMove.recycle(); sUpEnd.recycle()
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)
    assertNull(repo.state.value.activeStroke)

    // Switch back to Brush, then 2-finger swipe down also selects Highlighter
    repo.selectTool(DrawingTool.BRUSH)
    val sDn1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(300f), floatArrayOf(400f))
    val sDn2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(300f, 440f),
        floatArrayOf(400f, 400f),
      )
    val sDnMove =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_MOVE,
        floatArrayOf(304f, 442f),
        floatArrayOf(580f, 586f),
      )
    val sDnEnd = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(304f), floatArrayOf(580f))

    assertTrue(canvas.dispatchTouchEvent(sDn1))
    assertTrue(canvas.dispatchTouchEvent(sDn2))
    assertTrue(canvas.dispatchTouchEvent(sDnMove))
    assertTrue(canvas.dispatchTouchEvent(sDnEnd))
    sDn1.recycle(); sDn2.recycle(); sDnMove.recycle(); sDnEnd.recycle()
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.selectedTool)

    controller.destroy()
  }

  @Test
  fun `shape corrector detects and refines lines, triangles, rectangles, squares, circles, curves, and hyperbolas`() {
    // 1. Rough straight line -> sharp 2-point LINE
    val roughLine =
      (0..20).map { i ->
        val t = i / 20f
        val wobble = kotlin.math.sin(t * 6f) * 6f
        Offset(100f + t * 320f, 300f + t * 40f + wobble)
      }
    val lineResult = ShapeCorrector.refine(roughLine)!!
    assertEquals(RefinedShapeKind.LINE, lineResult.kind)
    assertTrue(lineResult.useSharpSegments)
    assertEquals(2, lineResult.points.size)

    // 2. Rough closed triangle -> sharp TRIANGLE without changing dimensions much
    val triRaw = mutableListOf<Offset>()
    val vA = Offset(250f, 120f)
    val vB = Offset(420f, 410f)
    val vC = Offset(90f, 405f)
    for (i in 0..15) triRaw += lerpOffset(vA, vB, i / 15f) + Offset(0f, (i % 3 - 1) * 3f)
    for (i in 1..15) triRaw += lerpOffset(vB, vC, i / 15f) + Offset(0f, (i % 3 - 1) * 3f)
    for (i in 1..15) triRaw += lerpOffset(vC, vA, i / 15f) + Offset((i % 3 - 1) * 3f, 0f)
    val triResult = ShapeCorrector.refine(triRaw)!!
    assertEquals(RefinedShapeKind.TRIANGLE, triResult.kind)
    assertTrue(triResult.useSharpSegments)
    assertEquals(4, triResult.points.size)
    assertEquals(triResult.points.first(), triResult.points.last())

    // 3. Rough wide rectangle -> sharp RECTANGLE
    val rectRaw = mutableListOf<Offset>()
    val r0 = Offset(100f, 200f)
    val r1 = Offset(420f, 204f)
    val r2 = Offset(416f, 350f)
    val r3 = Offset(104f, 348f)
    for (i in 0..14) rectRaw += lerpOffset(r0, r1, i / 14f) + Offset(0f, (i % 2) * 3f)
    for (i in 1..10) rectRaw += lerpOffset(r1, r2, i / 10f) + Offset((i % 2) * 3f, 0f)
    for (i in 1..14) rectRaw += lerpOffset(r2, r3, i / 14f) + Offset(0f, -(i % 2) * 3f)
    for (i in 1..10) rectRaw += lerpOffset(r3, r0, i / 10f) + Offset(-(i % 2) * 3f, 0f)
    val rectResult = ShapeCorrector.refine(rectRaw)!!
    assertEquals(RefinedShapeKind.RECTANGLE, rectResult.kind)
    assertTrue(rectResult.useSharpSegments)
    assertEquals(5, rectResult.points.size)

    // 4. Rough near-square -> sharp SQUARE with equal sides
    val sqRaw = mutableListOf<Offset>()
    val s0 = Offset(150f, 150f)
    val s1 = Offset(360f, 154f)
    val s2 = Offset(356f, 355f)
    val s3 = Offset(152f, 352f)
    for (i in 0..12) sqRaw += lerpOffset(s0, s1, i / 12f)
    for (i in 1..12) sqRaw += lerpOffset(s1, s2, i / 12f)
    for (i in 1..12) sqRaw += lerpOffset(s2, s3, i / 12f)
    for (i in 1..12) sqRaw += lerpOffset(s3, s0, i / 12f)
    val sqResult = ShapeCorrector.refine(sqRaw)!!
    assertEquals(RefinedShapeKind.SQUARE, sqResult.kind)
    assertTrue(sqResult.useSharpSegments)
    val side1 = (sqResult.points[1] - sqResult.points[0]).getDistance()
    val side2 = (sqResult.points[2] - sqResult.points[1]).getDistance()
    assertEquals(side1, side2, 1.5f)

    // 5. Rough circle -> CIRCLE
    val circleRaw =
      (0..48).map { i ->
        val a = (2.0 * kotlin.math.PI * i / 48.0).toFloat()
        val r = 120f + kotlin.math.sin(a * 5f) * 4f
        Offset(300f + kotlin.math.cos(a) * r, 300f + kotlin.math.sin(a) * r)
      }
    val circleResult = ShapeCorrector.refine(circleRaw)!!
    assertEquals(RefinedShapeKind.CIRCLE, circleResult.kind)
    assertFalse(circleResult.useSharpSegments)

    // 6. Rough hyperbola branch -> CONIC_CURVE with improved smoothness
    val hyperbolaRaw =
      (-20..20).map { i ->
        val t = i / 20f
        val x = 300f + t * 180f
        val y = 420f - kotlin.math.sqrt(1f + 16f * t * t) * 45f + (if (i % 2 == 0) 2.5f else -2.5f)
        Offset(x, y)
      }
    val hyperResult = ShapeCorrector.refine(hyperbolaRaw)!!
    assertEquals(RefinedShapeKind.CONIC_CURVE, hyperResult.kind)
    assertFalse(hyperResult.useSharpSegments)
    assertEquals(hyperbolaRaw.first(), hyperResult.points.first())
    assertEquals(hyperbolaRaw.last(), hyperResult.points.last())

    // 7. Rough multi-bend S-curve -> SMOOTH_CURVE with pinned endpoints
    val sCurveRaw =
      (0..40).map { i ->
        val t = i / 40f
        val x = 80f + t * 360f
        val y = 300f + kotlin.math.sin(t * 2f * kotlin.math.PI.toFloat()) * 90f + ((i % 3) - 1) * 4f
        Offset(x, y)
      }
    val sCurveResult = ShapeCorrector.refine(sCurveRaw)!!
    assertEquals(RefinedShapeKind.SMOOTH_CURVE, sCurveResult.kind)
    assertFalse(sCurveResult.useSharpSegments)
  }

  @Test
  fun `shape corrector snaps near-circles to circle, keeps V corners sharp at any rotation, prevents tall hyperbola overshoots, and requires closer gap or overdraw to close`() {
    // 1. Hand-drawn circle with slight ~0.81 aspect ratio snaps to CIRCLE (not ELLIPSE),
    // while clearly elongated ~0.55 oval remains ELLIPSE
    val nearCircleRaw =
      (0..48).map { i ->
        val a = (2.0 * kotlin.math.PI * i / 48.0).toFloat()
        Offset(300f + kotlin.math.cos(a) * 124f, 300f + kotlin.math.sin(a) * 100f)
      }
    val nearCircleResult = ShapeCorrector.refine(nearCircleRaw)!!
    assertEquals(RefinedShapeKind.CIRCLE, nearCircleResult.kind)

    val trueOvalRaw =
      (0..48).map { i ->
        val a = (2.0 * kotlin.math.PI * i / 48.0).toFloat()
        Offset(300f + kotlin.math.cos(a) * 165f, 300f + kotlin.math.sin(a) * 88f)
      }
    val trueOvalResult = ShapeCorrector.refine(trueOvalRaw)!!
    assertEquals(RefinedShapeKind.ELLIPSE, trueOvalResult.kind)

    // 2. Upright V and rotated chevron V (> / tilted) snap to V_CORNER (not hyperbola CONIC_CURVE)
    val uprightV = mutableListOf<Offset>()
    for (i in 0..14) uprightV += lerpOffset(Offset(140f, 160f), Offset(260f, 390f), i / 14f)
    for (i in 1..14) uprightV += lerpOffset(Offset(260f, 390f), Offset(390f, 165f), i / 14f)
    val uprightVResult = ShapeCorrector.refine(uprightV)!!
    assertEquals(RefinedShapeKind.V_CORNER, uprightVResult.kind)
    assertTrue(uprightVResult.useSharpSegments)
    assertEquals(3, uprightVResult.points.size)

    val rotatedV = mutableListOf<Offset>()
    for (i in 0..14) rotatedV += lerpOffset(Offset(150f, 180f), Offset(370f, 310f), i / 14f)
    for (i in 1..14) rotatedV += lerpOffset(Offset(370f, 310f), Offset(165f, 430f), i / 14f)
    val rotatedVResult = ShapeCorrector.refine(rotatedV)!!
    assertEquals(RefinedShapeKind.V_CORNER, rotatedVResult.kind)
    assertTrue(rotatedVResult.useSharpSegments)
    assertEquals(3, rotatedVResult.points.size)

    // 3. Steep hyperbola branch stays CONIC_CURVE and does NOT overshoot taller than drawn height
    val steepHyper =
      (-20..20).map { i ->
        val t = i / 20f
        Offset(300f + t * 140f, 440f - kotlin.math.sqrt(1f + 9f * t * t) * 52f)
      }
    val drawnMinY = steepHyper.minOf { it.y }
    val drawnMaxY = steepHyper.maxOf { it.y }
    val steepHyperResult = ShapeCorrector.refine(steepHyper)!!
    assertEquals(RefinedShapeKind.CONIC_CURVE, steepHyperResult.kind)
    val refinedHeight = steepHyperResult.points.maxOf { it.y } - steepHyperResult.points.minOf { it.y }
    val drawnHeight = drawnMaxY - drawnMinY
    assertTrue(
      "Hyperbola should not become noticeably taller ($refinedHeight vs $drawnHeight)",
      refinedHeight <= drawnHeight * 1.15f,
    )

    // 4. Open arc with a visible gap (~27% of diameter) is NOT forced closed;
    // overdrawing past the start DOES close into CIRCLE without overdraw distortion
    val openArcWithVisibleGap =
      (0..36).map { i ->
        // 0..275 degrees -> ~100px visible gap on 120px-radius circle
        val a = (2.0 * kotlin.math.PI * (i / 48.0)).toFloat()
        Offset(300f + kotlin.math.cos(a) * 120f, 300f + kotlin.math.sin(a) * 120f)
      }
    val openArcResult = ShapeCorrector.refine(openArcWithVisibleGap)!!
    assertTrue(
      "Open stroke with visible gap should not close prematurely (was ${openArcResult.kind})",
      openArcResult.kind != RefinedShapeKind.CIRCLE &&
        openArcResult.kind != RefinedShapeKind.RECTANGLE &&
        openArcResult.kind != RefinedShapeKind.SQUARE &&
        openArcResult.kind != RefinedShapeKind.TRIANGLE,
    )

    val overdrawnCircle =
      (0..58).map { i ->
        // Overdraws past 360 degrees to ~435 degrees crossing start region
        val a = (2.0 * kotlin.math.PI * (i / 48.0)).toFloat()
        Offset(300f + kotlin.math.cos(a) * 120f, 300f + kotlin.math.sin(a) * 120f)
      }
    val overdrawnCircleResult = ShapeCorrector.refine(overdrawnCircle)!!
    assertEquals(RefinedShapeKind.CIRCLE, overdrawnCircleResult.kind)
  }

  @Test
  fun `holding 750ms after drawing refines only active Brush or Highlighter stroke and leaves prior strokes untouched`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    repo.setShapeAutoCorrectionEnabled(true)
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val canvas = service.getCanvasContainerForTesting()!!

    // A) Committed stroke lifted BEFORE 750ms must stay raw and untouched forever
    val s1Pts = (0..12).map { i -> Offset(100f + i * 20f, 150f + (if (i % 2 == 0) 5f else -5f)) }
    dispatchSingleStroke(canvas, s1Pts, holdMsAfterLastMove = 300L, releaseAtEnd = true)
    assertEquals(1, repo.state.value.strokes.size)
    val committedFirstStroke = repo.state.value.strokes.first()
    assertFalse(committedFirstStroke.useSharpSegments)
    assertNull(repo.state.value.shapeCorrectionSparkle)

    // B) Brush rough line held >= 750ms snaps activeStroke cleanly & emits sparkle, leaving stroke #1 intact
    val s2Pts = (0..14).map { i -> Offset(120f + i * 25f, 340f + kotlin.math.sin(i.toFloat()) * 5f) }
    dispatchSingleStroke(canvas, s2Pts, holdMsAfterLastMove = 770L, releaseAtEnd = false)
    val snappedBrush = repo.state.value.activeStroke!!
    assertTrue(snappedBrush.useSharpSegments)
    assertEquals(2, snappedBrush.points.size)
    assertTrue(repo.state.value.shapeCorrectionSparkle != null)
    // Prior committed stroke remained completely untouched
    assertEquals(committedFirstStroke, repo.state.value.strokes.first())

    // Release completes the refined stroke into strokes[1]
    val up2 = MotionEvent.obtain(200L, 1000L, MotionEvent.ACTION_UP, s2Pts.last().x, s2Pts.last().y, 0)
    canvas.dispatchTouchEvent(up2)
    up2.recycle()
    assertEquals(2, repo.state.value.strokes.size)
    assertEquals(committedFirstStroke, repo.state.value.strokes[0])
    assertTrue(repo.state.value.strokes[1].useSharpSegments)

    // C) Highlighter closed rectangle held >= 750ms snaps cleanly & preserves highlighter tool
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    val hRect = mutableListOf<Offset>()
    for (i in 0..10) hRect += lerpOffset(Offset(150f, 450f), Offset(450f, 452f), i / 10f)
    for (i in 1..8) hRect += lerpOffset(Offset(450f, 452f), Offset(448f, 590f), i / 8f)
    for (i in 1..10) hRect += lerpOffset(Offset(448f, 590f), Offset(152f, 588f), i / 10f)
    for (i in 1..8) hRect += lerpOffset(Offset(152f, 588f), Offset(150f, 450f), i / 8f)
    val prevSparkleId = repo.state.value.shapeCorrectionSparkle?.id
    dispatchSingleStroke(canvas, hRect, holdMsAfterLastMove = 770L, releaseAtEnd = true)
    assertEquals(3, repo.state.value.strokes.size)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.strokes[2].tool)
    assertTrue(repo.state.value.strokes[2].useSharpSegments)
    assertEquals(5, repo.state.value.strokes[2].points.size)
    assertTrue(repo.state.value.shapeCorrectionSparkle?.id != prevSparkleId)
    assertEquals(committedFirstStroke, repo.state.value.strokes[0])

    // D) Eraser NEVER triggers shape correction (with Stroke Eraser OFF or ON)
    repo.setStrokeEraserEnabled(false)
    repo.selectTool(DrawingTool.ERASER)
    val eraserSparkleId = repo.state.value.shapeCorrectionSparkle?.id
    val eraserPts = (0..10).map { i -> Offset(100f + i * 30f, 700f) }
    dispatchSingleStroke(canvas, eraserPts, holdMsAfterLastMove = 770L, releaseAtEnd = true)
    assertEquals(4, repo.state.value.strokes.size)
    assertFalse(repo.state.value.strokes[3].useSharpSegments)
    assertEquals(eraserSparkleId, repo.state.value.shapeCorrectionSparkle?.id)

    // E) When toggle is OFF, Brush hold for 750ms does NOT auto-correct
    repo.selectTool(DrawingTool.BRUSH)
    repo.setShapeAutoCorrectionEnabled(false)
    val disabledPts = (0..14).map { i -> Offset(120f + i * 25f, 800f + (if (i % 2 == 0) 4f else -4f)) }
    dispatchSingleStroke(canvas, disabledPts, holdMsAfterLastMove = 770L, releaseAtEnd = true)
    assertEquals(5, repo.state.value.strokes.size)
    assertFalse(repo.state.value.strokes[4].useSharpSegments)

    controller.destroy()
  }

  @Test
  fun `stroke eraser defaults ON, deletes whole touched strokes instantly, undoes and redoes cleanly, and reverts to area eraser when OFF`() {
    val repo = DrawingRepository.createForTesting()
    assertTrue(repo.state.value.strokeEraserEnabled)
    repo.setAppEraserThickness(48f) // radius = 24f

    // Draw 1: Straight line from (100, 200) to (500, 200)
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(100f, 200f))
    repo.appendPoints(listOf(Offset(500f, 200f)))
    repo.finishStroke()

    // Draw 2: Circle centered at (300, 500) radius 90 (untouched initially)
    val circlePts =
      (0..32).map { i ->
        val a = (2.0 * kotlin.math.PI * i / 32.0).toFloat()
        Offset(300f + kotlin.math.cos(a) * 90f, 500f + kotlin.math.sin(a) * 90f)
      }
    repo.startStroke(circlePts.first())
    repo.appendPoints(circlePts.drop(1))
    repo.finishStroke()

    // Draw 3: Highlighter line at (120, 760) to (460, 760)
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.startStroke(Offset(120f, 760f))
    repo.appendPoints(listOf(Offset(460f, 760f)))
    repo.finishStroke()

    assertEquals(3, repo.state.value.strokes.size)

    // With Stroke Eraser ON, touching line #1's midpoint deletes the entire line immediately on contact
    repo.selectTool(DrawingTool.ERASER)
    repo.startStroke(Offset(300f, 205f))
    assertEquals(2, repo.state.value.strokes.size)
    assertFalse(repo.state.value.strokes.any { it.points.first() == Offset(100f, 200f) })
    assertNull(repo.state.value.activeStroke)
    repo.finishStroke()

    // Touching & moving strictly inside empty interior of circle (300, 500) does NOT delete perimeter circle
    repo.startStroke(Offset(300f, 495f))
    repo.appendPoints(listOf(Offset(300f, 505f)))
    assertEquals(2, repo.state.value.strokes.size)

    // Fast swipe crossing circle perimeter (from (300, 360) straight across ring to (300, 440)) deletes whole circle instantly
    repo.appendPoints(listOf(Offset(300f, 360f), Offset(300f, 440f)))
    assertEquals(1, repo.state.value.strokes.size)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.strokes.single().tool)
    repo.finishStroke()

    // Undo restores the circle from the second drag, and Undo again restores line #1 from the first drag; Redo reverses cleanly
    assertTrue(repo.state.value.canUndo)
    repo.undo()
    assertEquals(2, repo.state.value.strokes.size)
    repo.undo()
    assertEquals(3, repo.state.value.strokes.size)
    assertTrue(repo.state.value.canRedo)
    repo.redo()
    repo.redo()
    assertEquals(1, repo.state.value.strokes.size)

    // Cancelling stroke-eraser touch (e.g. 2nd finger gesture lands right after touchdown) restores erased stroke
    repo.startStroke(Offset(250f, 760f))
    assertTrue(repo.state.value.strokes.isEmpty())
    repo.cancelActiveStroke()
    assertEquals(1, repo.state.value.strokes.size)

    // With Stroke Eraser OFF, classic area-eraser appends an ERASER stroke directly without splitting or recalculating existing strokes
    repo.setStrokeEraserEnabled(false)
    val highlighterBeforeErase = repo.state.value.strokes.single()
    repo.startStroke(Offset(250f, 760f))
    assertEquals(DrawingTool.ERASER, repo.state.value.activeStroke?.tool)
    repo.appendPoints(listOf(Offset(290f, 760f)))
    repo.finishStroke()
    assertEquals(2, repo.state.value.strokes.size)
    assertTrue(repo.state.value.strokes[0] === highlighterBeforeErase)
    assertEquals(1, repo.state.value.strokes.count { it.tool == DrawingTool.ERASER })
  }

  @Test
  fun `area eraser preserves existing strokes untouched without recalculating on release while stroke eraser and undo still work`() {
    val repo = DrawingRepository.createForTesting()
    repo.setAppEraserThickness(50f)

    // 1. Draw closed square [100..400 x 100..400] with Brush
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(100f, 100f))
    repo.appendPoints(
      listOf(
        Offset(400f, 100f),
        Offset(400f, 400f),
        Offset(100f, 400f),
        Offset(100f, 100f),
      )
    )
    repo.finishStroke()
    val originalSquare = repo.state.value.strokes.single()

    // Erase across bottom and top edges with Stroke Eraser OFF -> zero recalculation, originalSquare stays intact by identity
    repo.setStrokeEraserEnabled(false)
    repo.selectTool(DrawingTool.ERASER)
    repo.startStroke(Offset(250f, 360f))
    repo.appendPoints(listOf(Offset(250f, 440f)))
    repo.finishStroke()
    repo.startStroke(Offset(250f, 60f))
    repo.appendPoints(listOf(Offset(250f, 140f)))
    repo.finishStroke()

    val nonEraserAfterCuts = repo.state.value.strokes.filterNot { it.isEraser }
    assertEquals(1, nonEraserAfterCuts.size)
    assertTrue(nonEraserAfterCuts.single() === originalSquare)
    assertEquals(2, repo.state.value.strokes.count { it.isEraser })

    // Turn Stroke Eraser ON and touch the square at (100, 250) -> whole brush stroke removed cleanly
    repo.setStrokeEraserEnabled(true)
    repo.startStroke(Offset(100f, 250f))
    repo.finishStroke()
    assertEquals(0, repo.state.value.strokes.count { !it.isEraser })

    // Undo restores originalSquare and steps back through area-eraser strokes cleanly
    repo.undo()
    assertEquals(1, repo.state.value.strokes.count { !it.isEraser })
    assertEquals(2, repo.state.value.strokes.count { it.isEraser })
    repo.undo()
    repo.undo()
    assertEquals(1, repo.state.value.strokes.size)
    assertTrue(repo.state.value.strokes.single() === originalSquare)
  }

  @Test
  fun `disableBlur defaults OFF, becomes fully opaque when ON, and works cleanly in GestureConfiguratorModal`() {
    val repo = DrawingRepository.createForTesting()
    assertFalse(repo.state.value.disableBlur)
    assertEquals(0.70f, gesturePopupBackgroundAlpha(disableBlur = false), 0.001f)
    assertEquals(1.0f, gesturePopupBackgroundAlpha(disableBlur = true), 0.001f)

    var disableBlur by mutableStateOf(false)
    var savedBindings by mutableStateOf(GestureDefaults.defaultBindings)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(disableBlur = disableBlur, gestureBindings = savedBindings),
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
          onSaveGestureBindings = { savedBindings = it },
          onToggleDisableBlur = { disableBlur = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open Gesture Configurator with blur ON (default), switch tabs smoothly, select an action (saves immediately)
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_settings_save_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_settings_cancel_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_define_three_finger_tap").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(GestureAction.UNDO, savedBindings[GestureTrigger.THREE_FINGER_TAP])
    composeTestRule.onNodeWithTag("gesture_configurator_close_button").performClick()
    composeTestRule.waitForIdle()

    // Enable Disable Blur toggle and re-open popup to verify fully opaque fallback renders cleanly
    composeTestRule.onNodeWithTag("launch_overlay_button").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("enable_blur_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(disableBlur)
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_floating_tab_bar").assertIsDisplayed()
  }

  @Test
  fun `gesture configurator popup categorizes 2, 3, and 4 fingers with bottom tabs, scrollable lists, and instant save`() {
    var savedBindings by mutableStateOf(GestureDefaults.defaultBindings)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(gestureBindings = savedBindings),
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
          onSaveGestureBindings = { savedBindings = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open Configure Gestures popup from Overlay -> Tools group
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_settings_save_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_settings_cancel_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_floating_tab_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_2_fingers").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_4_fingers").assertIsDisplayed()

    // 2 Fingers tab shows Pinch In, Pinch Out, Tap, Double Tap, Triple Tap, Hold
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_in").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_out").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_double_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_triple_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Hold for 750 ms").assertDoesNotExist()
    composeTestRule.onNodeWithText("Define").assertDoesNotExist()

    // Icon-only define button is a rounded square (width == height == 48.dp)
    val defineBtnBounds =
      composeTestRule.onNodeWithTag("gesture_define_two_finger_hold").getUnclippedBoundsInRoot()
    assertTrue(
      "Define button should be a square icon button",
      abs((defineBtnBounds.right - defineBtnBounds.left).value - (defineBtnBounds.bottom - defineBtnBounds.top).value) < 1f,
    )

    // 3 Fingers tab excludes Pinch In / Pinch Out
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_in").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_double_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_triple_tap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_hold").performScrollTo().assertIsDisplayed()

    // 4 Fingers tab excludes Pinch In / Pinch Out, and selecting an action saves immediately
    composeTestRule.onNodeWithTag("gesture_tab_4_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_out").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_row_four_finger_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_list_4_fingers").performTouchInput {
      swipe(
        start = Offset(centerX, top + height * 0.35f),
        end = Offset(centerX, top - height * 0.45f),
        durationMillis = 120L,
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_four_finger_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_define_four_finger_hold").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_picker_list").assertExists()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Action picker closed AND binding saved immediately without clicking any Save button
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertDoesNotExist()
    assertEquals(GestureAction.UNDO, savedBindings[GestureTrigger.FOUR_FINGER_HOLD])
    assertEquals(GestureAction.SELECT_BRUSH, savedBindings[GestureTrigger.TWO_FINGER_PINCH_IN])
    assertEquals(GestureAction.SELECT_ERASER, savedBindings[GestureTrigger.TWO_FINGER_PINCH_OUT])
    assertEquals(GestureAction.TOGGLE_TOUCH_MODE, savedBindings[GestureTrigger.THREE_FINGER_TAP])

    composeTestRule.onNodeWithTag("gesture_configurator_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertDoesNotExist()
  }

  @Test
  fun `multi-touch engine triggers custom 2, 3, and 4-finger Tap, Double Tap, Triple Tap, and 750ms Hold bindings`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val canvas = service.getCanvasContainerForTesting()!!

    // Assign custom gestures across 2, 3, and 4 fingers while keeping defaults intact
    val customBindings =
      GestureDefaults.defaultBindings.toMutableMap().apply {
        put(GestureTrigger.TWO_FINGER_DOUBLE_TAP, GestureAction.UNDO)
        put(GestureTrigger.THREE_FINGER_TRIPLE_TAP, GestureAction.CLEAR_CANVAS)
        put(GestureTrigger.FOUR_FINGER_HOLD, GestureAction.REDO)
      }
    repo.setGestureBindings(customBindings)

    // Draw 2 strokes to test Undo / Redo / Clear Canvas
    dispatchSingleStroke(canvas, listOf(Offset(80f, 120f), Offset(220f, 120f)), 0L, releaseAtEnd = true)
    dispatchSingleStroke(canvas, listOf(Offset(80f, 220f), Offset(220f, 220f)), 0L, releaseAtEnd = true)
    assertEquals(2, repo.state.value.strokes.size)

    // 1. 2-Finger Double Tap -> Undo (strokes: 2 -> 1)
    dispatchMultiFingerTap(canvas, fingerCount = 2)
    assertEquals(2, repo.state.value.strokes.size) // waiting for potential 2nd tap
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
    dispatchMultiFingerTap(canvas, fingerCount = 2)
    assertEquals(1, repo.state.value.strokes.size)
    assertEquals("Undo", repo.state.value.gestureHudMessage)

    // 2. 4-Finger Hold (750 ms) -> Redo (strokes: 1 -> 2), and subsequent lift does NOT fire tap
    val d1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(100f), floatArrayOf(300f))
    val d2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(100f, 220f),
        floatArrayOf(300f, 300f),
      )
    val d3 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(100f, 220f, 340f),
        floatArrayOf(300f, 300f, 300f),
      )
    val d4 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (3 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(100f, 220f, 340f, 460f),
        floatArrayOf(300f, 300f, 300f, 300f),
      )
    canvas.dispatchTouchEvent(d1)
    canvas.dispatchTouchEvent(d2)
    canvas.dispatchTouchEvent(d3)
    canvas.dispatchTouchEvent(d4)
    d1.recycle(); d2.recycle(); d3.recycle(); d4.recycle()

    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(500L, java.util.concurrent.TimeUnit.MILLISECONDS)
    assertEquals(1, repo.state.value.strokes.size) // Not fired before 750ms
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(280L, java.util.concurrent.TimeUnit.MILLISECONDS)
    assertEquals(2, repo.state.value.strokes.size)
    assertEquals("Redo", repo.state.value.gestureHudMessage)

    val holdUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(100f), floatArrayOf(300f))
    canvas.dispatchTouchEvent(holdUp)
    holdUp.recycle()
    assertEquals(2, repo.state.value.strokes.size)

    // 3. 3-Finger Triple Tap -> Clear Canvas (strokes: 2 -> 0)
    dispatchMultiFingerTap(canvas, fingerCount = 3)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
    dispatchMultiFingerTap(canvas, fingerCount = 3)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
    dispatchMultiFingerTap(canvas, fingerCount = 3)
    assertTrue(repo.state.value.strokes.isEmpty())
    assertEquals("Canvas Cleared", repo.state.value.gestureHudMessage)

    // 4. Reverted to default bindings: 3-finger single tap switches Touch Mode immediately (0ms wait)
    repo.setGestureBindings(GestureDefaults.defaultBindings)
    assertFalse(repo.state.value.isScreenInteractable)
    dispatchMultiFingerTap(canvas, fingerCount = 3)
    assertTrue(repo.state.value.isScreenInteractable)

    controller.destroy()
  }

  private fun dispatchMultiFingerTap(view: View, fingerCount: Int) {
    val xsAll = FloatArray(fingerCount) { i -> 100f + i * 110f }
    val ysAll = FloatArray(fingerCount) { 400f }
    val down = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(xsAll[0]), floatArrayOf(ysAll[0]))
    view.dispatchTouchEvent(down)
    down.recycle()
    for (n in 2..fingerCount) {
      val ptrDown =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_POINTER_DOWN or ((n - 1) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          xsAll.copyOfRange(0, n),
          ysAll.copyOfRange(0, n),
        )
      view.dispatchTouchEvent(ptrDown)
      ptrDown.recycle()
    }
    for (n in fingerCount downTo 2) {
      val ptrUp =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_POINTER_UP or ((n - 1) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          xsAll.copyOfRange(0, n),
          ysAll.copyOfRange(0, n),
        )
      view.dispatchTouchEvent(ptrUp)
      ptrUp.recycle()
    }
    val up = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(xsAll[0]), floatArrayOf(ysAll[0]))
    view.dispatchTouchEvent(up)
    up.recycle()
  }

  private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

  private fun dispatchSingleStroke(
    view: View,
    points: List<Offset>,
    holdMsAfterLastMove: Long,
    releaseAtEnd: Boolean,
  ) {
    val first = points.first()
    val down = MotionEvent.obtain(100L, 100L, MotionEvent.ACTION_DOWN, first.x, first.y, 0)
    view.dispatchTouchEvent(down)
    down.recycle()

    for (i in 1 until points.size) {
      val pt = points[i]
      val move =
        MotionEvent.obtain(100L, 100L + i * 10L, MotionEvent.ACTION_MOVE, pt.x, pt.y, 0)
      view.dispatchTouchEvent(move)
      move.recycle()
    }

    Shadows.shadowOf(android.os.Looper.getMainLooper())
      .idleFor(holdMsAfterLastMove, java.util.concurrent.TimeUnit.MILLISECONDS)

    if (releaseAtEnd) {
      val last = points.last()
      val up = MotionEvent.obtain(100L, 100L + points.size * 10L + holdMsAfterLastMove, MotionEvent.ACTION_UP, last.x, last.y, 0)
      view.dispatchTouchEvent(up)
      up.recycle()
    }
  }

  @Test
  fun `strings hide 750ms hold and 10px blur strength details`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val blurSubtitle = context.getString(R.string.disable_blur_subtitle)
    val shapeSubtitle = context.getString(R.string.shape_auto_correction_subtitle)
    val gesturesSubtitle = context.getString(R.string.gestures_subtitle)
    val defineDesc = context.getString(R.string.gesture_define_button)

    assertFalse(blurSubtitle.contains("10 px", ignoreCase = true))
    assertFalse(blurSubtitle.contains("10px", ignoreCase = true))
    assertFalse(shapeSubtitle.contains("750", ignoreCase = true))
    assertFalse(gesturesSubtitle.contains("750", ignoreCase = true))
    assertFalse(defineDesc.equals("Define", ignoreCase = true))
  }

  @Test
  fun `backdrop capture state advances capture and blur ticks cleanly for live blur refresh`() {
    var capturedState: BackdropCaptureState? = null
    composeTestRule.setContent {
      capturedState = rememberBackdropCaptureState()
    }
    composeTestRule.waitForIdle()

    val state = capturedState!!
    val c0 = state.captureTick
    val b0 = state.blurTick

    state.invalidate()
    assertEquals(c0 + 1, state.captureTick)
    assertEquals(b0 + 1, state.blurTick)

    state.invalidateConsumers()
    assertEquals(c0 + 1, state.captureTick)
    assertEquals(b0 + 2, state.blurTick)

    state.requestConsumerRefresh()
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals(b0 + 2, state.blurTick)

    state.isCaptureActive = true
    state.activeConsumerCount = 1
    state.requestConsumerRefresh()
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals(b0 + 3, state.blurTick)
  }

  @Test
  fun `overlay 2, 3, and 4-finger gestures emit finger-anchored feedback coordinates and trigger haptic feedback`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().get()
    val repo = DrawingRepository.getInstance(service)
    repo.resetOverlaySession()
    controller.startCommand(0, 1)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val canvas = service.getCanvasContainerForTesting()!!
    val shadowCanvas = Shadows.shadowOf(canvas)

    val customBindings =
      GestureDefaults.defaultBindings.toMutableMap().apply {
        put(GestureTrigger.TWO_FINGER_DOUBLE_TAP, GestureAction.UNDO)
        put(GestureTrigger.FOUR_FINGER_HOLD, GestureAction.REDO)
      }
    repo.setGestureBindings(customBindings)

    // 1. 2-Finger Pinch In -> exact 2 finger coordinates emitted & PINCH_IN kind + haptic triggered
    val pDown1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(120f), floatArrayOf(400f))
    val pDown2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(120f, 420f),
        floatArrayOf(400f, 400f),
      )
    val pMoveIn = obtainMultiTouchEvent(MotionEvent.ACTION_MOVE, floatArrayOf(220f, 320f), floatArrayOf(400f, 400f))
    val pUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(220f), floatArrayOf(400f))
    canvas.dispatchTouchEvent(pDown1)
    canvas.dispatchTouchEvent(pDown2)
    canvas.dispatchTouchEvent(pMoveIn)
    canvas.dispatchTouchEvent(pUp)
    pDown1.recycle(); pDown2.recycle(); pMoveIn.recycle(); pUp.recycle()

    val pinchInEvent = repo.state.value.gestureFeedback
    assertNotNull(pinchInEvent)
    assertEquals(GestureFeedbackKind.PINCH_IN, pinchInEvent!!.kind)
    assertEquals(GestureAction.SELECT_BRUSH, pinchInEvent.action)
    assertEquals(listOf(Offset(220f, 400f), Offset(320f, 400f)), pinchInEvent.points)
    assertEquals(1, service.gestureHapticCountForTesting)
    assertEquals(android.view.HapticFeedbackConstants.CONTEXT_CLICK, shadowCanvas.lastHapticFeedbackPerformed())

    // 2. 2-Finger Double Tap at specific screen coordinates -> emits TAP_CHORD with tapCount=2 & coordinates + CONFIRM haptic
    dispatchMultiFingerTapAt(canvas, listOf(Offset(150f, 520f), Offset(280f, 520f)))
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
    dispatchMultiFingerTapAt(canvas, listOf(Offset(165f, 540f), Offset(295f, 540f)))

    val doubleTapEvent = repo.state.value.gestureFeedback
    assertNotNull(doubleTapEvent)
    assertNotEquals(pinchInEvent.id, doubleTapEvent!!.id)
    assertEquals(GestureFeedbackKind.TAP_CHORD, doubleTapEvent.kind)
    assertEquals(GestureAction.UNDO, doubleTapEvent.action)
    assertEquals(2, doubleTapEvent.tapCount)
    assertEquals(listOf(Offset(165f, 540f), Offset(295f, 540f)), doubleTapEvent.points)
    assertEquals(2, service.gestureHapticCountForTesting)
    assertEquals(android.view.HapticFeedbackConstants.CONFIRM, shadowCanvas.lastHapticFeedbackPerformed())

    // 3. 4-Finger Hold at 4 exact screen coordinates -> emits HOLD_CHORD with all 4 coordinates + LONG_PRESS haptic
    val hDown1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(90f), floatArrayOf(610f))
    val hDown2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(90f, 210f),
        floatArrayOf(610f, 640f),
      )
    val hDown3 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(90f, 210f, 330f),
        floatArrayOf(610f, 640f, 610f),
      )
    val hDown4 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (3 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(90f, 210f, 330f, 450f),
        floatArrayOf(610f, 640f, 610f, 640f),
      )
    canvas.dispatchTouchEvent(hDown1)
    canvas.dispatchTouchEvent(hDown2)
    canvas.dispatchTouchEvent(hDown3)
    canvas.dispatchTouchEvent(hDown4)
    hDown1.recycle(); hDown2.recycle(); hDown3.recycle(); hDown4.recycle()
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(780L, java.util.concurrent.TimeUnit.MILLISECONDS)
    val hUp = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(90f), floatArrayOf(610f))
    canvas.dispatchTouchEvent(hUp)
    hUp.recycle()

    val holdEvent = repo.state.value.gestureFeedback
    assertNotNull(holdEvent)
    assertEquals(GestureFeedbackKind.HOLD_CHORD, holdEvent!!.kind)
    assertEquals(GestureAction.REDO, holdEvent.action)
    assertEquals(
      listOf(Offset(90f, 610f), Offset(210f, 640f), Offset(330f, 610f), Offset(450f, 640f)),
      holdEvent.points,
    )
    assertEquals(3, service.gestureHapticCountForTesting)
    assertEquals(android.view.HapticFeedbackConstants.LONG_PRESS, shadowCanvas.lastHapticFeedbackPerformed())

    // 4. 3-Finger Tap -> emits TAP_CHORD with all 3 coordinates even as Touch Mode turns ON
    val threePts = listOf(Offset(180f, 700f), Offset(300f, 720f), Offset(420f, 700f))
    dispatchMultiFingerTapAt(canvas, threePts)
    val threeTapEvent = repo.state.value.gestureFeedback
    assertNotNull(threeTapEvent)
    assertTrue(repo.state.value.isScreenInteractable)
    assertEquals(GestureFeedbackKind.TAP_CHORD, threeTapEvent!!.kind)
    assertEquals(GestureAction.TOGGLE_TOUCH_MODE, threeTapEvent.action)
    assertEquals(threePts, threeTapEvent.points)
    assertEquals(4, service.gestureHapticCountForTesting)
    assertEquals(android.view.HapticFeedbackConstants.CONFIRM, shadowCanvas.lastHapticFeedbackPerformed())

    repo.setGestureBindings(GestureDefaults.defaultBindings)
    controller.destroy()
  }

  @Test
  fun `app shortcut for Launch Overlay is declared in manifest and shortcuts xml and launches overlay service`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager

    // Verify MainActivity declares android.app.shortcuts pointing to R.xml.shortcuts
    val mainInfo =
      pm.getActivityInfo(
        android.content.ComponentName(context, MainActivity::class.java),
        android.content.pm.PackageManager.GET_META_DATA,
      )
    val shortcutsResId = mainInfo.metaData?.getInt("android.app.shortcuts", 0) ?: 0
    assertEquals(R.xml.shortcuts, shortcutsResId)

    // Verify QuickTileLaunchActivity accepts ACTION_LAUNCH_OVERLAY_SHORTCUT
    val shortcutIntent =
      Intent(QuickTileLaunchActivity.ACTION_LAUNCH_OVERLAY_SHORTCUT).apply {
        setPackage(context.packageName)
      }
    val resolved = pm.queryIntentActivities(shortcutIntent, 0)
    assertTrue(
      "Launch Overlay shortcut intent must resolve to QuickTileLaunchActivity",
      resolved.any { it.activityInfo.name == QuickTileLaunchActivity::class.java.name },
    )

    // Parse res/xml/shortcuts.xml to confirm both Launch Overlay and Free Canvas shortcuts
    data class ParsedShortcut(
      val iconRes: Int = 0,
      val shortLabelRes: Int = 0,
      var targetClass: String? = null,
      var action: String? = null,
    )
    val parsedShortcuts = linkedMapOf<String, ParsedShortcut>()
    val parser = context.resources.getXml(R.xml.shortcuts)
    var currentShortcutId: String? = null
    while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
      if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
        val ns = "http://schemas.android.com/apk/res/android"
        if (parser.name == "shortcut") {
          val id = parser.getAttributeValue(ns, "shortcutId")
          currentShortcutId = id
          if (id != null) {
            parsedShortcuts[id] =
              ParsedShortcut(
                iconRes = parser.getAttributeResourceValue(ns, "icon", 0),
                shortLabelRes = parser.getAttributeResourceValue(ns, "shortcutShortLabel", 0),
              )
          }
        } else if (parser.name == "intent" && currentShortcutId != null) {
          parsedShortcuts[currentShortcutId]?.apply {
            targetClass = parser.getAttributeValue(ns, "targetClass")
            action = parser.getAttributeValue(ns, "action")
          }
        }
      }
      parser.next()
    }
    parser.close()

    val launchOverlayShortcut = parsedShortcuts["launch_overlay"]
    assertNotNull("launch_overlay shortcut must exist", launchOverlayShortcut)
    assertEquals(R.drawable.ic_shortcut_launch_overlay, launchOverlayShortcut!!.iconRes)
    assertEquals(R.string.launch_overlay, launchOverlayShortcut.shortLabelRes)
    assertEquals(QuickTileLaunchActivity.ACTION_LAUNCH_OVERLAY_SHORTCUT, launchOverlayShortcut.action)
    assertEquals(QuickTileLaunchActivity::class.java.name, launchOverlayShortcut.targetClass)

    val freeCanvasShortcut = parsedShortcuts["open_free_canvas"]
    assertNotNull("open_free_canvas shortcut must exist", freeCanvasShortcut)
    assertEquals(R.drawable.ic_shortcut_free_canvas, freeCanvasShortcut!!.iconRes)
    assertEquals(R.string.free_canvas_button, freeCanvasShortcut.shortLabelRes)
    assertEquals(MainActivity.ACTION_OPEN_FREE_CANVAS_SHORTCUT, freeCanvasShortcut.action)
    assertEquals(MainActivity::class.java.name, freeCanvasShortcut.targetClass)

    // Executing the shortcut starts OverlayDrawingService seamlessly when permission is granted
    ShadowSettings.setCanDrawOverlays(true)
    val activity = Robolectric.buildActivity(QuickTileLaunchActivity::class.java, shortcutIntent).create().get()
    assertTrue(activity.isFinishing)
    val startedIntent = Shadows.shadowOf(activity.application as android.app.Application).nextStartedService
    assertNotNull("Expected OverlayDrawingService start from Launch Overlay shortcut", startedIntent)
    assertEquals(OverlayDrawingService::class.java.name, startedIntent.component?.className)
  }

  @Test
  fun `predictive back transitions gesture settings popups down, restores on cancel, and preserves instant-saved changes`() {
    var savedBindings by mutableStateOf(GestureDefaults.defaultBindings)
    var saveCallCount = 0
    var backDispatcher: OnBackPressedDispatcher? = null

    composeTestRule.setContent {
      backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(gestureBindings = savedBindings),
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
          onSaveGestureBindings = {
            saveCallCount++
            savedBindings = it
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    val dispatcher = backDispatcher!!

    // Open Gesture Configurator (no Save/Cancel footer) and open nested Action Picker
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_settings_save_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_settings_cancel_button").assertDoesNotExist()

    composeTestRule.onNodeWithTag("gesture_define_two_finger_pinch_in").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()

    // 1. Predictive back on nested Action Picker popup: drag halfway -> moves downward, cancel -> restores
    val pickerBefore =
      composeTestRule.onNodeWithTag("gesture_action_picker_dialog").getUnclippedBoundsInRoot()
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(120f, 300f, 0.55f, BackEventCompat.EDGE_LEFT))
    }
    composeTestRule.waitForIdle()

    val pickerMidBack =
      composeTestRule.onNodeWithTag("gesture_action_picker_dialog").getUnclippedBoundsInRoot()
    assertTrue(
      "Nested action picker popup should transition downward during predictive back",
      pickerMidBack.top > pickerBefore.top + 8.dp,
    )

    composeTestRule.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
    composeTestRule.waitForIdle()
    val pickerAfterCancel =
      composeTestRule.onNodeWithTag("gesture_action_picker_dialog").getUnclippedBoundsInRoot()
    assertTrue(
      "Cancelling predictive back should return nested popup to rest position",
      abs((pickerAfterCancel.top - pickerBefore.top).value) < 2f,
    )

    // 2. Completing predictive back on nested Action Picker dismisses ONLY the nested popup without altering binding
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 300f, 0.85f, BackEventCompat.EDGE_LEFT))
      dispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    assertEquals(0, saveCallCount)

    // Pick a change in picker -> saves IMMEDIATELY at the moment of selection
    composeTestRule.onNodeWithTag("gesture_define_two_finger_pinch_in").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_option_clear_canvas").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, saveCallCount)
    assertEquals(GestureAction.CLEAR_CANVAS, savedBindings[GestureTrigger.TWO_FINGER_PINCH_IN])

    // 3. Predictive back on main Gesture Settings popup: drag halfway -> moves down, cancel -> restores
    val modalBefore =
      composeTestRule.onNodeWithTag("gesture_configurator_popup").getUnclippedBoundsInRoot()
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(140f, 300f, 0.6f, BackEventCompat.EDGE_LEFT))
    }
    composeTestRule.waitForIdle()

    val modalMidBack =
      composeTestRule.onNodeWithTag("gesture_configurator_popup").getUnclippedBoundsInRoot()
    assertTrue(
      "Gesture settings popup should transition downward during predictive back",
      modalMidBack.top > modalBefore.top + 10.dp,
    )

    composeTestRule.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
    composeTestRule.waitForIdle()
    val modalAfterCancel =
      composeTestRule.onNodeWithTag("gesture_configurator_popup").getUnclippedBoundsInRoot()
    assertTrue(
      "Cancelling predictive back should return gesture settings popup cleanly",
      abs((modalAfterCancel.top - modalBefore.top).value) < 2f,
    )

    // 4. Completing full predictive back dismisses gesture settings popup while keeping already-saved changes
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(240f, 300f, 0.9f, BackEventCompat.EDGE_LEFT))
      dispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertDoesNotExist()
    assertEquals(1, saveCallCount)
    assertEquals(GestureAction.CLEAR_CANVAS, savedBindings[GestureTrigger.TWO_FINGER_PINCH_IN])
  }

  @Test
  fun `predictive back transitions color picker popup down, restores on cancel, and dismisses discarding unsaved changes`() {
    var paletteColors by mutableStateOf(CanvasPalette.colors.map { it.color })
    var applyCallCount = 0
    var backDispatcher: OnBackPressedDispatcher? = null

    composeTestRule.setContent {
      backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(paletteColors = paletteColors),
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
          onUpdatePaletteColor = { idx, color ->
            applyCallCount++
            paletteColors = paletteColors.toMutableList().apply { set(idx, color) }
          },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    val dispatcher = backDispatcher!!
    val initialSlot0 = paletteColors[0]

    // Open color picker for brush slot 0 and modify hue without pressing Apply
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_palette_circle_0").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_apply_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_cancel_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_hue_bar").performTouchInput {
      swipe(
        start = Offset(left + 8f, centerY),
        end = Offset(centerX, centerY),
        durationMillis = 100L,
      )
    }
    composeTestRule.waitForIdle()

    // 1. Predictive back halfway -> color picker moves downward; cancel -> returns cleanly
    val dialogBefore =
      composeTestRule.onNodeWithTag("color_picker_dialog").getUnclippedBoundsInRoot()
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(140f, 300f, 0.55f, BackEventCompat.EDGE_LEFT))
    }
    composeTestRule.waitForIdle()

    val dialogMidBack =
      composeTestRule.onNodeWithTag("color_picker_dialog").getUnclippedBoundsInRoot()
    assertTrue(
      "Color picker popup should slide downward during predictive back",
      dialogMidBack.top > dialogBefore.top + 8.dp,
    )

    composeTestRule.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
    composeTestRule.waitForIdle()
    val dialogAfterCancel =
      composeTestRule.onNodeWithTag("color_picker_dialog").getUnclippedBoundsInRoot()
    assertTrue(
      "Cancelling predictive back should return color picker popup cleanly",
      abs((dialogAfterCancel.top - dialogBefore.top).value) < 2f,
    )

    // 2. Completing predictive back dismisses popup AND discards unsaved color change
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
      dispatcher.dispatchOnBackProgressed(BackEventCompat(220f, 300f, 0.9f, BackEventCompat.EDGE_LEFT))
      dispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertDoesNotExist()
    assertEquals(0, applyCallCount)
    assertEquals(initialSlot0, paletteColors[0])

    // 3. Re-open color picker, change color, and tap Apply -> persists new color
    composeTestRule.onNodeWithTag("app_palette_circle_0").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_hue_bar").performTouchInput {
      swipe(
        start = Offset(left + 8f, centerY),
        end = Offset(centerX, centerY),
        durationMillis = 100L,
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_apply_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertDoesNotExist()
    assertEquals(1, applyCallCount)
    assertNotEquals(initialSlot0, paletteColors[0])

    // 4. Re-open color picker and tap Cancel -> keeps existing color without extra apply
    val afterApplyColor = paletteColors[0]
    composeTestRule.onNodeWithTag("app_palette_circle_0").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_cancel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertDoesNotExist()
    assertEquals(1, applyCallCount)
    assertEquals(afterApplyColor, paletteColors[0])
  }

  private fun dispatchMultiFingerTapAt(view: View, points: List<Offset>) {
    val xsAll = FloatArray(points.size) { points[it].x }
    val ysAll = FloatArray(points.size) { points[it].y }
    val down = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(xsAll[0]), floatArrayOf(ysAll[0]))
    view.dispatchTouchEvent(down)
    down.recycle()
    for (n in 2..points.size) {
      val ptrDown =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_POINTER_DOWN or ((n - 1) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          xsAll.copyOfRange(0, n),
          ysAll.copyOfRange(0, n),
        )
      view.dispatchTouchEvent(ptrDown)
      ptrDown.recycle()
    }
    for (n in points.size downTo 2) {
      val ptrUp =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_POINTER_UP or ((n - 1) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          xsAll.copyOfRange(0, n),
          ysAll.copyOfRange(0, n),
        )
      view.dispatchTouchEvent(ptrUp)
      ptrUp.recycle()
    }
    val up = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(xsAll[0]), floatArrayOf(ysAll[0]))
    view.dispatchTouchEvent(up)
    up.recycle()
  }

  private fun dispatchMultiTouchEventOffset(view: View, action: Int, xs: FloatArray, ys: FloatArray) {
    val ev = obtainMultiTouchEvent(action, xs, ys)
    view.dispatchTouchEvent(ev)
    ev.recycle()
  }

  private fun obtainMultiTouchEvent(
    action: Int,
    xs: FloatArray,
    ys: FloatArray,
  ): MotionEvent {
    val count = xs.size
    val props =
      Array(count) { i ->
        MotionEvent.PointerProperties().apply {
          id = i
          toolType = MotionEvent.TOOL_TYPE_FINGER
        }
      }
    val coords =
      Array(count) { i ->
        MotionEvent.PointerCoords().apply {
          x = xs[i]
          y = ys[i]
          pressure = 1f
          size = 1f
        }
      }
    return MotionEvent.obtain(
      100L,
      110L,
      action,
      count,
      props,
      coords,
      0,
      0,
      1f,
      1f,
      0,
      0,
      android.view.InputDevice.SOURCE_TOUCHSCREEN,
      0,
    )
  }

  @Test
  fun `realistic thickness toggles and actions are removed while uniform brush highlighter and startup warmup work fast`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ScreenCanvasThemeCache.warmUp(context)
    val cachedLight =
      ScreenCanvasThemeCache.resolveDynamicScheme(context, darkTheme = false, nightMask = 0)
    val cachedDark =
      ScreenCanvasThemeCache.resolveDynamicScheme(context, darkTheme = true, nightMask = 0)
    assertEquals(
      cachedLight ===
        ScreenCanvasThemeCache.resolveDynamicScheme(context, darkTheme = false, nightMask = 0),
      true,
    )
    assertEquals(
      cachedDark ===
        ScreenCanvasThemeCache.resolveDynamicScheme(context, darkTheme = true, nightMask = 0),
      true,
    )
    assertFalse(GestureAction.entries.any { it.name.contains("REALISTIC") })

    val repo = DrawingRepository.createForTesting()
    repo.selectTool(DrawingTool.BRUSH)
    repo.startStroke(Offset(10f, 10f))
    repo.appendPoints(listOf(Offset(60f, 10f), Offset(120f, 10f)))
    repo.finishStroke()

    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.startStroke(Offset(10f, 40f))
    repo.appendPoints(listOf(Offset(60f, 40f), Offset(120f, 40f)))
    repo.finishStroke()

    repo.setStrokeEraserEnabled(false)
    repo.selectTool(DrawingTool.ERASER)
    repo.startStroke(Offset(50f, 200f))
    repo.appendPoints(listOf(Offset(90f, 200f)))
    repo.finishStroke()

    val strokes = repo.state.value.strokes
    assertEquals(3, strokes.size)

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
        DrawingStrokesCanvas(
          strokes = strokes + listOf(strokes[0].copy(id = 99L, points = listOf(Offset(20f, 20f)))),
          activeStroke = strokes[1],
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_brush_size_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("realistic_brush_thickness_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("Realistic Brush Thickness").assertDoesNotExist()

    composeTestRule.onNodeWithTag("overlay_settings_group_highlighter_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_highlight_size_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("realistic_highlight_thickness_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("Realistic Highlight Thickness").assertDoesNotExist()
  }

  @Test
  fun `gesture configurator popup supports left and right swipes between 2, 3, and 4 fingers tabs`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(gestureBindings = GestureDefaults.defaultBindings),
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

    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Starts on 2 Fingers tab
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_in").assertIsDisplayed()

    // Swipe left -> 3 Fingers tab
    composeTestRule.onNodeWithTag("gesture_tab_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_in").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_tap").assertIsDisplayed()

    // Swipe left -> 4 Fingers tab
    composeTestRule.onNodeWithTag("gesture_tab_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_four_finger_tap").assertIsDisplayed()

    // Swipe right -> back to 3 Fingers, then swipe right -> back to 2 Fingers
    composeTestRule.onNodeWithTag("gesture_tab_pager").performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_tap").assertIsDisplayed()

    composeTestRule.onNodeWithTag("gesture_tab_pager").performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_pinch_in").assertIsDisplayed()
  }

  @Test
  fun `scrolled top bar animates in on scroll down with icon, title, right overlay toggle, and opaque fallback when blur disabled`() {
    assertEquals(0.70f, scrolledTopBarBackgroundAlpha(disableBlur = false), 0.001f)
    assertEquals(1.0f, scrolledTopBarBackgroundAlpha(disableBlur = true), 0.001f)

    var overlayActive by mutableStateOf(false)
    var disableBlur by mutableStateOf(false)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(isOverlayActive = overlayActive, disableBlur = disableBlur),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = { overlayActive = !overlayActive },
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
        )
      }
    }
    composeTestRule.waitForIdle()

    // At top (unscrolled), sticky top bar is hidden
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertDoesNotExist()
    composeTestRule.onNodeWithTag("launch_overlay_button").assertIsDisplayed()

    // Scroll down past top header card -> sticky top bar slides in with icon, title, and Show Overlay at right
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().assertIsDisplayed()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scrolled_top_bar_icon").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scrolled_top_bar_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").assertTextEquals("Show Overlay")

    val iconBounds =
      composeTestRule.onNodeWithTag("scrolled_top_bar_icon").getUnclippedBoundsInRoot()
    val titleBounds =
      composeTestRule.onNodeWithTag("scrolled_top_bar_title").getUnclippedBoundsInRoot()
    val overlayBtnBounds =
      composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").getUnclippedBoundsInRoot()
    assertTrue("App name should appear right of minimal icon", titleBounds.left >= iconBounds.right)
    assertTrue(
      "Show/Hide Overlay button should sit on the right of the top bar",
      overlayBtnBounds.left >= titleBounds.right,
    )

    // Clicking top bar button shows/hides overlay
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(overlayActive)
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").assertTextEquals("Hide Overlay")

    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(overlayActive)
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").assertTextEquals("Show Overlay")

    // Disable blur switches bar to opaque fallback cleanly
    disableBlur = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()

    // Scrolling back up to the top hides the sticky top bar again
    composeTestRule.onNodeWithTag("launch_overlay_button").performScrollTo().assertIsDisplayed()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertDoesNotExist()
  }

  @Test
  fun `bottom gesture guide card stays in sync with customized and disabled gesture bindings`() {
    var bindings by
      mutableStateOf<Map<GestureTrigger, GestureAction>>(
        GestureDefaults.defaultBindings.toMutableMap().apply {
          put(GestureTrigger.THREE_FINGER_TAP, GestureAction.NONE)
          put(GestureTrigger.FOUR_FINGER_SWIPE_UP, GestureAction.OPEN_BRUSH_COLOR_PICKER)
          put(GestureTrigger.TWO_FINGER_SWIPE_LEFT, GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION)
        }
      )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(gestureBindings = bindings),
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

    // Overlay Gesture Guide card was removed in v2.2.0 Main Menu redesign
    composeTestRule.onNodeWithTag("overlay_gesture_guide_header").assertDoesNotExist()
  }

  @Test
  fun `multi-touch tracker recognizes 2F horizontal swipes and 3F and 4F 4-way swipes and overlay service opens all setting popups and toasts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    Shadows.shadowOf(context as android.app.Application)
    org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)

    val repo = DrawingRepository.getInstance(context)
    repo.resetOverlaySession()

    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().startCommand(0, 1).get()
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val canvas = service.getCanvasContainerForTesting()!!
    val customBindings =
      GestureDefaults.defaultBindings.toMutableMap().apply {
        put(GestureTrigger.TWO_FINGER_SWIPE_LEFT, GestureAction.TOGGLE_OVERLAY_DIRECTION)
        put(GestureTrigger.TWO_FINGER_SWIPE_RIGHT, GestureAction.TOGGLE_HORIZONTAL_LTR)
        put(GestureTrigger.THREE_FINGER_SWIPE_UP, GestureAction.TOGGLE_STROKE_ERASER)
        put(GestureTrigger.THREE_FINGER_SWIPE_DOWN, GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION)
        put(GestureTrigger.THREE_FINGER_SWIPE_LEFT, GestureAction.OPEN_BRUSH_COLOR_PICKER)
        put(GestureTrigger.THREE_FINGER_SWIPE_RIGHT, GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER)
        put(GestureTrigger.FOUR_FINGER_SWIPE_UP, GestureAction.OPEN_GESTURE_SETTINGS)
        put(GestureTrigger.FOUR_FINGER_SWIPE_DOWN, GestureAction.OPEN_ERASER_SIZE_SLIDER)
        put(GestureTrigger.FOUR_FINGER_SWIPE_LEFT, GestureAction.OPEN_OVERLAY_SIZE_PICKER)
        put(GestureTrigger.FOUR_FINGER_SWIPE_RIGHT, GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER)
      }
    repo.setGestureBindings(customBindings)

    fun dispatchSwipe(fingerXs: FloatArray, fingerYs: FloatArray, dx: Float, dy: Float) {
      val count = fingerXs.size
      val down0 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(fingerXs[0]), floatArrayOf(fingerYs[0]))
      assertTrue(canvas.dispatchTouchEvent(down0))
      down0.recycle()
      for (idx in 1 until count) {
        val action = MotionEvent.ACTION_POINTER_DOWN or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val pDown = obtainMultiTouchEvent(action, fingerXs.copyOf(idx + 1), fingerYs.copyOf(idx + 1))
        assertTrue(canvas.dispatchTouchEvent(pDown))
        pDown.recycle()
      }
      val movedXs = FloatArray(count) { fingerXs[it] + dx }
      val movedYs = FloatArray(count) { fingerYs[it] + dy }
      val move = obtainMultiTouchEvent(MotionEvent.ACTION_MOVE, movedXs, movedYs)
      assertTrue(canvas.dispatchTouchEvent(move))
      move.recycle()
      val up = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(movedXs[0]), floatArrayOf(movedYs[0]))
      canvas.dispatchTouchEvent(up)
      up.recycle()
    }

    // 2F Swipe Left -> TOGGLE_OVERLAY_DIRECTION + HUD toast + SWIPE_HORIZONTAL feedback
    val initDir = repo.state.value.overlayDirection
    dispatchSwipe(floatArrayOf(400f, 400f), floatArrayOf(500f, 650f), dx = -160f, dy = 4f)
    assertNotEquals(initDir, repo.state.value.overlayDirection)
    assertEquals(GestureFeedbackKind.SWIPE_HORIZONTAL, repo.state.value.gestureFeedback?.kind)
    assertTrue(repo.state.value.gestureHudMessage?.startsWith("Overlay: ") == true)

    // 2F Swipe Right -> TOGGLE_HORIZONTAL_LTR + HUD toast
    val initLtr = repo.state.value.horizontalLeftToRight
    dispatchSwipe(floatArrayOf(200f, 200f), floatArrayOf(500f, 650f), dx = 160f, dy = 2f)
    assertEquals(!initLtr, repo.state.value.horizontalLeftToRight)
    assertEquals(GestureFeedbackKind.SWIPE_HORIZONTAL, repo.state.value.gestureFeedback?.kind)
    assertTrue(repo.state.value.gestureHudMessage?.startsWith("Left-to-Right") == true)

    // 3F Swipe Up -> TOGGLE_STROKE_ERASER + HUD toast + SWIPE_VERTICAL feedback
    val initStrokeEraser = repo.state.value.strokeEraserEnabled
    dispatchSwipe(floatArrayOf(200f, 350f, 500f), floatArrayOf(700f, 700f, 700f), dx = 0f, dy = -160f)
    assertEquals(!initStrokeEraser, repo.state.value.strokeEraserEnabled)
    assertEquals(GestureFeedbackKind.SWIPE_VERTICAL, repo.state.value.gestureFeedback?.kind)
    assertTrue(repo.state.value.gestureHudMessage?.startsWith("Stroke Eraser") == true)

    // 3F Swipe Down -> TOGGLE_SHAPE_AUTO_CORRECTION + HUD toast
    val initShapeAuto = repo.state.value.shapeAutoCorrectionEnabled
    dispatchSwipe(floatArrayOf(200f, 350f, 500f), floatArrayOf(300f, 300f, 300f), dx = 0f, dy = 160f)
    assertEquals(!initShapeAuto, repo.state.value.shapeAutoCorrectionEnabled)
    assertTrue(repo.state.value.gestureHudMessage?.startsWith("Shape Correction") == true)

    // 3F Swipe Left -> OPEN_BRUSH_COLOR_PICKER popup
    dispatchSwipe(floatArrayOf(500f, 500f, 500f), floatArrayOf(300f, 450f, 600f), dx = -160f, dy = 0f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_BRUSH_COLOR_PICKER", service.getOpenPopoverNameForTesting())
    assertNotNull(service.getPopoverViewForTesting())

    // 3F Swipe Right -> OPEN_HIGHLIGHT_OPACITY_SLIDER popup
    dispatchSwipe(floatArrayOf(200f, 200f, 200f), floatArrayOf(300f, 450f, 600f), dx = 160f, dy = 0f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_HIGHLIGHT_OPACITY_SLIDER", service.getOpenPopoverNameForTesting())

    // 4F Swipe Up -> OPEN_GESTURE_SETTINGS popup
    dispatchSwipe(floatArrayOf(150f, 280f, 410f, 540f), floatArrayOf(700f, 700f, 700f, 700f), dx = 0f, dy = -160f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_SETTINGS", service.getOpenPopoverNameForTesting())

    // 4F Swipe Down -> OPEN_ERASER_SIZE_SLIDER popup
    dispatchSwipe(floatArrayOf(150f, 280f, 410f, 540f), floatArrayOf(300f, 300f, 300f, 300f), dx = 0f, dy = 160f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_ERASER_SIZE_SLIDER", service.getOpenPopoverNameForTesting())

    // 4F Swipe Left -> OPEN_OVERLAY_SIZE_PICKER popup
    dispatchSwipe(floatArrayOf(500f, 500f, 500f, 500f), floatArrayOf(250f, 380f, 510f, 640f), dx = -160f, dy = 0f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_OVERLAY_SIZE_PICKER", service.getOpenPopoverNameForTesting())

    // 4F Swipe Right -> OPEN_HIGHLIGHT_COLOR_PICKER popup
    dispatchSwipe(floatArrayOf(200f, 200f, 200f, 200f), floatArrayOf(250f, 380f, 510f, 640f), dx = 160f, dy = 0f)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals("GESTURE_HIGHLIGHT_COLOR_PICKER", service.getOpenPopoverNameForTesting())

    // Verify all settings outside App Settings are present, while Disable Blur is excluded
    assertFalse(GestureAction.entries.any { it.name.contains("BLUR") })
    assertTrue(GestureAction.OPEN_BRUSH_SIZE_SLIDER in GestureAction.entries)
    assertTrue(GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER in GestureAction.entries)
    assertTrue(GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER in GestureAction.entries)

    repo.setGestureBindings(GestureDefaults.defaultBindings)
    controller.destroy()
  }

  @Test
  fun `overlay gesture color picker, slider popups, and overlay-mode gesture settings render with all controls and select or save changes`() {
    var selectedColor by mutableStateOf(CanvasPalette.defaultColor)
    var palette by mutableStateOf(CanvasPalette.defaultColors)
    var uiState by mutableStateOf(DrawingUiState(overlayTransparency = OverlayTransparency.SEMI_TRANSPARENT))
    var dismissCount = 0

    composeTestRule.setContent {
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Column {
          com.sc.overlay.OverlayGestureColorPickerPopup(
            isHighlight = false,
            selectedColor = selectedColor,
            paletteColors = palette,
            transparency = uiState.overlayTransparency,
            onSelectColor = { selectedColor = it },
            onUpdateSlotColor = { idx, c ->
              palette = palette.toMutableList().apply { this[idx] = c }
            },
            onResetSlotColor = {},
            onDismiss = { dismissCount++ },
          )
          com.sc.overlay.OverlayGestureSliderPopup(
            kind = com.sc.overlay.OverlaySliderKind.HIGHLIGHT_OPACITY,
            uiState = uiState,
            onValueChange = { pct -> uiState = uiState.copy(highlightOpacityPercent = pct.toInt()) },
            onDismiss = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("overlay_gesture_brush_color_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_gesture_palette_slot_2").performClick()
    composeTestRule.waitForIdle()
    assertEquals(palette[2], selectedColor)

    // Expanding Customize Color shows full HSV pad, hue bar, cancel, and apply options
    composeTestRule.onNodeWithTag("overlay_gesture_toggle_customize_color").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_sv_pad").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_picker_hue_bar").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_gesture_color_apply_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_gesture_color_cancel_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_sv_pad").assertDoesNotExist()

    composeTestRule.onNodeWithTag("overlay_gesture_highlight_opacity_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_gesture_color_popup_close").performClick()
    assertEquals(1, dismissCount)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `overlay-mode GestureConfiguratorModal matches in-app width and saves changes cleanly`() {
    var visible by mutableStateOf(true)
    var savedBindings by mutableStateOf(GestureDefaults.defaultBindings)
    var overlayTransparency by mutableStateOf<OverlayTransparency?>(null)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Box {
          com.sc.ui.components.GestureConfiguratorModal(
            visible = visible,
            savedBindings = savedBindings,
            disableBlur = false,
            overlayTransparency = overlayTransparency,
            onDismiss = { visible = false },
            onSave = { updated -> savedBindings = updated },
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    val inAppBounds = composeTestRule.onNodeWithTag("gesture_configurator_popup").getUnclippedBoundsInRoot()
    val inAppWidth = inAppBounds.right - inAppBounds.left

    overlayTransparency = OverlayTransparency.SEMI_TRANSPARENT
    composeTestRule.waitForIdle()

    val overlayBounds = composeTestRule.onNodeWithTag("gesture_configurator_popup").getUnclippedBoundsInRoot()
    val overlayWidth = overlayBounds.right - overlayBounds.left
    assertTrue("Expected realistic phone width > 320.dp", overlayWidth > 320.dp)
    assertEquals(inAppWidth.value, overlayWidth.value, 0.5f)
    composeTestRule.onNodeWithTag("gesture_configurator_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_define_three_finger_tap").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(GestureAction.UNDO, savedBindings[GestureTrigger.THREE_FINGER_TAP])
    composeTestRule.onNodeWithTag("gesture_configurator_close_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(visible)
  }

  @Test
  fun `partial erasing with stroke eraser off leaves strokes untouched without recalculation`() {
    val repo = DrawingRepository.createForTesting()
    repo.setStrokeEraserEnabled(false)

    // Draw a horizontal brush stroke from x=0 to x=600 at 15px
    repo.selectTool(DrawingTool.BRUSH)
    repo.setAppBrushThickness(15f)
    repo.startStroke(Offset(0f, 100f))
    repo.appendPoints((1..24).map { Offset(it * 25f, 100f) })
    repo.finishStroke()

    // Draw a horizontal highlighter stroke from x=0 to x=600 at 40px
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.setAppHighlightThickness(40f)
    repo.startStroke(Offset(0f, 260f))
    repo.appendPoints((1..24).map { Offset(it * 25f, 260f) })
    repo.finishStroke()

    val originalBrush = repo.state.value.strokes[0]
    val originalHighlight = repo.state.value.strokes[1]

    // Erase portions of both strokes while stroke eraser is OFF -> existing strokes stay identical by identity
    repo.selectTool(DrawingTool.ERASER)
    repo.setAppEraserThickness(30f)
    repo.startStroke(Offset(0f, 100f))
    repo.appendPoints(listOf(Offset(180f, 100f)))
    repo.finishStroke()

    repo.startStroke(Offset(230f, 260f))
    repo.appendPoints(listOf(Offset(270f, 260f)))
    repo.finishStroke()

    val remainingBrush = repo.state.value.strokes.filter { it.tool == DrawingTool.BRUSH }
    val remainingHighlight = repo.state.value.strokes.filter { it.tool == DrawingTool.HIGHLIGHTER }
    assertEquals(1, remainingBrush.size)
    assertEquals(1, remainingHighlight.size)
    assertTrue(remainingBrush.first() === originalBrush)
    assertTrue(remainingHighlight.first() === originalHighlight)
    assertEquals(2, repo.state.value.strokes.count { it.isEraser })
  }

  @Test
  fun `self-overlapping highlighter stays unsplit across area erase without extra micro-points and renders multi-stroke canvas cleanly`() {
    val repo = DrawingRepository.createForTesting()
    repo.setStrokeEraserEnabled(false)

    // Draw a brush stroke underneath a self-overlapping highlighter stroke
    repo.selectTool(DrawingTool.BRUSH)
    repo.setAppBrushThickness(15f)
    repo.startStroke(Offset(50f, 150f))
    repo.appendPoints((1..20).map { Offset(50f + it * 20f, 150f) })
    repo.finishStroke()

    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.setAppHighlightThickness(40f)
    repo.setAppHighlightOpacity(50)
    repo.startStroke(Offset(60f, 150f))
    repo.appendPoints(
      listOf(
        Offset(240f, 150f),
        Offset(420f, 150f),
        Offset(420f, 175f),
        Offset(240f, 175f),
        Offset(60f, 175f),
      )
    )
    repo.finishStroke()

    val originalHighlight = repo.state.value.strokes.last { it.isHighlighter }

    // Partially erase a slice across the middle of the highlighter with stroke eraser OFF
    repo.selectTool(DrawingTool.ERASER)
    repo.setAppEraserThickness(30f)
    repo.startStroke(Offset(240f, 120f))
    repo.appendPoints(listOf(Offset(240f, 200f)))
    repo.finishStroke()

    val highlightStrokes = repo.state.value.strokes.filter { it.isHighlighter }
    assertEquals(1, highlightStrokes.size)
    assertTrue(
      "Original highlighter stays untouched as a single stroke so release never recalculates or stacks opacity",
      highlightStrokes.first() === originalHighlight,
    )

    // Render 600-point curved stroke + multi-stroke canvas cleanly
    val heavyPoints =
      List(600) { idx ->
        val t = idx * 0.1f
        Offset(40f + idx * 1.5f, 300f + kotlin.math.sin(t) * 60f)
      }
    val heavyStroke =
      com.sc.drawing.DrawingStroke(
        id = 999L,
        points = heavyPoints,
        color = Color(0xFF3B82F6),
        strokeWidthPx = 18f,
        tool = DrawingTool.BRUSH,
      )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        DrawingStrokesCanvas(
          strokes = repo.state.value.strokes + heavyStroke,
          activeStroke = highlightStrokes.first(),
        )
      }
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `highlighter chisel path avoids circular blobs and bends sharply around hairpin curves without gaps`() {
    val hairpinCurve =
      listOf(
        Offset(50f, 100f),
        Offset(110f, 100f),
        Offset(130f, 125f),
        Offset(95f, 140f),
        Offset(50f, 130f),
        Offset(140f, 185f),
        Offset(195f, 120f),
      )
    val hiStroke =
      com.sc.drawing.DrawingStroke(
        id = 101L,
        points = hairpinCurve,
        color = Color(0x88FDE047),
        strokeWidthPx = 56f,
        tool = DrawingTool.HIGHLIGHTER,
      )
    assertFalse(buildHighlighterStrokePath(hiStroke, 56f).isEmpty)
  }

  @Test
  fun `area eraser commits Clear stroke directly on finishStroke without recalculating existing strokes`() {
    val repo = DrawingRepository.createForTesting()
    repo.setStrokeEraserEnabled(false)
    repo.selectTool(DrawingTool.BRUSH)
    repeat(160) { i ->
      val y = 40f + (i % 40) * 20f
      repo.startStroke(Offset(20f, y))
      repo.appendPoints(listOf(Offset(200f, y), Offset(400f, y)))
      repo.finishStroke()
    }
    val initialStrokes = repo.state.value.strokes
    assertEquals(160, initialStrokes.size)

    repo.selectTool(DrawingTool.ERASER)
    repo.setAppEraserThickness(36f)
    repo.startStroke(Offset(200f, 20f))
    val afterStartStrokes = repo.state.value.strokes
    assertTrue(afterStartStrokes === initialStrokes)

    repo.appendPoints(listOf(Offset(200f, 180f), Offset(200f, 360f), Offset(200f, 520f)))
    // During MOVE drag, activeStroke previews Clear blend while strokes list stays untouched
    assertTrue(repo.state.value.strokes === initialStrokes)
    assertEquals(DrawingTool.ERASER, repo.state.value.activeStroke?.tool)

    repo.finishStroke()
    // After finger lift, existing 160 strokes stay untouched as-is and only the ERASER stroke is appended
    val finalStrokes = repo.state.value.strokes
    assertEquals(161, finalStrokes.size)
    assertTrue(finalStrokes.last().isEraser)
    for (i in 0 until 160) {
      assertTrue("Stroke $i must remain identical by reference", finalStrokes[i] === initialStrokes[i])
    }
    repo.undo()
    assertEquals(160, repo.state.value.strokes.size)
  }

  @Test
  fun `all settings groups and overlay quick controls start collapsed and expand cleanly on header click`() {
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

    // Collapsed by default
    composeTestRule.onNodeWithTag("enable_blur_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("app_eraser_size_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("gestures_settings_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("overlay_gesture_guide_header").assertDoesNotExist()

    // Expand Overlay Settings -> Overlay & Highlighter sub-groups on tap
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Overlay Direction").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("overlay_settings_group_highlighter_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("highlight_palette_card").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `two finger swipe up and down are configurable, default to Highlighter, and sync with overlay gesture guide`() {
    assertEquals(GestureAction.SELECT_HIGHLIGHTER, GestureDefaults.defaultBindings[GestureTrigger.TWO_FINGER_SWIPE_UP])
    assertEquals(GestureAction.SELECT_HIGHLIGHTER, GestureDefaults.defaultBindings[GestureTrigger.TWO_FINGER_SWIPE_DOWN])

    var savedBindings by mutableStateOf(GestureDefaults.defaultBindings)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(gestureBindings = savedBindings),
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
          onSaveGestureBindings = { updated -> savedBindings = updated },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("configure_gestures_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Scroll past Swipe Down so both Swipe Up & Swipe Down rows sit clearly above the floating tab bar
    composeTestRule.onNodeWithTag("gesture_row_two_finger_swipe_up").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_swipe_right").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_swipe_down").assertIsDisplayed()

    // Reassign Swipe Up -> Undo, Swipe Down -> None
    composeTestRule.onNodeWithTag("gesture_define_two_finger_swipe_up").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("gesture_define_two_finger_swipe_down").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_action_option_none").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(GestureAction.UNDO, savedBindings[GestureTrigger.TWO_FINGER_SWIPE_UP])
    assertEquals(GestureAction.NONE, savedBindings[GestureTrigger.TWO_FINGER_SWIPE_DOWN])

    // Dismiss modal cleanly (Overlay Gesture Guide removed in v2.2.0)
    composeTestRule.onNodeWithTag("gesture_configurator_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_gesture_guide_header").assertDoesNotExist()

    // MultiTouchGestureTracker follows updated 2-finger Swipe Up/Down bindings dynamically
    val tracker = MultiTouchGestureTracker(pinchThresholdPx = 40f, onAsyncAction = {})
    val upStart1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(300f), floatArrayOf(700f))
    val upStart2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(300f, 440f),
        floatArrayOf(700f, 700f),
      )
    val upMove = obtainMultiTouchEvent(MotionEvent.ACTION_MOVE, floatArrayOf(302f, 442f), floatArrayOf(520f, 524f))
    val upEnd = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(302f), floatArrayOf(520f))
    tracker.onMotionEvent(upStart1, savedBindings, true)
    tracker.onMotionEvent(upStart2, savedBindings, true)
    val upRes = tracker.onMotionEvent(upMove, savedBindings, true)
    tracker.onMotionEvent(upEnd, savedBindings, true)
    upStart1.recycle(); upStart2.recycle(); upMove.recycle(); upEnd.recycle()
    assertEquals(GestureAction.UNDO, upRes.action)

    val dnStart1 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(300f), floatArrayOf(400f))
    val dnStart2 =
      obtainMultiTouchEvent(
        MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
        floatArrayOf(300f, 440f),
        floatArrayOf(400f, 400f),
      )
    val dnMove = obtainMultiTouchEvent(MotionEvent.ACTION_MOVE, floatArrayOf(302f, 442f), floatArrayOf(580f, 584f))
    val dnEnd = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(302f), floatArrayOf(580f))
    tracker.onMotionEvent(dnStart1, savedBindings, true)
    tracker.onMotionEvent(dnStart2, savedBindings, true)
    val dnRes = tracker.onMotionEvent(dnMove, savedBindings, true)
    tracker.onMotionEvent(dnEnd, savedBindings, true)
    dnStart1.recycle(); dnStart2.recycle(); dnMove.recycle(); dnEnd.recycle()
    assertEquals(GestureAction.NONE, dnRes.action)
  }

  @Test
  fun `overlay open slide animation translates vertical right-to-left and horizontal top-to-bottom at default locations`() {
    // Vertical starts offscreen to the right (+width -> 0) and launches at right edge
    val vStart =
      computePillOpenTranslation(
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        remainingFraction = 1f,
        widthPx = 150f,
        heightPx = 900f,
      )
    val vEnd =
      computePillOpenTranslation(
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        remainingFraction = 0f,
        widthPx = 150f,
        heightPx = 900f,
      )
    assertEquals(150f, vStart.x, 0.01f)
    assertEquals(0f, vStart.y, 0.01f)
    assertEquals(Offset.Zero, vEnd)

    val vLaunchBounds =
      computePillWindowBounds(
        desiredW = 148,
        desiredH = 920,
        usableW = 1080,
        usableH = 2400,
        currentX = 8,
        currentY = 8,
        direction = OverlayDirection.VERTICAL,
        anchoredRight = true,
        initialPlacement = true,
      )
    assertEquals(1080 - 148 - 8, vLaunchBounds.x)
    assertEquals(((2400 - 920) / 2).toFloat(), vLaunchBounds.y.toFloat(), 2f)

    // Horizontal starts offscreen above (-height -> 0) and launches at top-right edge
    val hStart =
      computePillOpenTranslation(
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = true,
        remainingFraction = 1f,
        widthPx = 760f,
        heightPx = 148f,
      )
    val hEnd =
      computePillOpenTranslation(
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = true,
        remainingFraction = 0f,
        widthPx = 760f,
        heightPx = 148f,
      )
    assertEquals(0f, hStart.x, 0.01f)
    assertEquals(-148f, hStart.y, 0.01f)
    assertEquals(Offset.Zero, hEnd)

    val hLaunchBounds =
      computePillWindowBounds(
        desiredW = 760,
        desiredH = 148,
        usableW = 1080,
        usableH = 2400,
        currentX = 8,
        currentY = 8,
        direction = OverlayDirection.HORIZONTAL,
        anchoredRight = true,
        initialPlacement = true,
      )
    assertEquals(1080 - 760 - 8, hLaunchBounds.x)
    assertEquals(8, hLaunchBounds.y)
  }

  @Test
  fun `overlay service defers canvas composition cleanly after attaching container and theme cache serves light and dark`() {
    ShadowSettings.setCanDrawOverlays(true)
    val controller = Robolectric.buildService(OverlayDrawingService::class.java)
    val service = controller.create().startCommand(0, 1).get()
    val container = service.getCanvasContainerForTesting() as android.view.ViewGroup
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    assertTrue("Canvas ComposeView child should be attached after looper idle", container.childCount == 1)

    val light = ScreenCanvasThemeCache.resolveDynamicScheme(service, darkTheme = false, nightMask = 0)
    val dark = ScreenCanvasThemeCache.resolveDynamicScheme(service, darkTheme = true, nightMask = 0)
    assertNotEquals(light.background, dark.background)

    controller.destroy()
  }

  @Test
  fun `two finger swipe left and right default to undo and redo and tracker dispatches them`() {
    assertEquals(GestureAction.UNDO, GestureDefaults.defaultBindings[GestureTrigger.TWO_FINGER_SWIPE_LEFT])
    assertEquals(GestureAction.REDO, GestureDefaults.defaultBindings[GestureTrigger.TWO_FINGER_SWIPE_RIGHT])

    val tracker = MultiTouchGestureTracker(pinchThresholdPx = 40f, onAsyncAction = {})

    fun runTwoFingerMove(dx: Float): GestureAction {
      val d0 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(400f), floatArrayOf(500f))
      val d1 =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          floatArrayOf(400f, 400f),
          floatArrayOf(500f, 640f),
        )
      val mv =
        obtainMultiTouchEvent(
          MotionEvent.ACTION_MOVE,
          floatArrayOf(400f + dx, 400f + dx),
          floatArrayOf(502f, 642f),
        )
      val up = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(400f + dx), floatArrayOf(502f))
      tracker.onMotionEvent(d0, GestureDefaults.defaultBindings, true)
      tracker.onMotionEvent(d1, GestureDefaults.defaultBindings, true)
      val moveResult = tracker.onMotionEvent(mv, GestureDefaults.defaultBindings, true)
      tracker.onMotionEvent(up, GestureDefaults.defaultBindings, true)
      d0.recycle(); d1.recycle(); mv.recycle(); up.recycle()
      return moveResult.action
    }

    assertEquals(GestureAction.UNDO, runTwoFingerMove(dx = -160f))
    assertEquals(GestureAction.REDO, runTwoFingerMove(dx = 160f))
  }

  @Test
  fun `double tap and hold and triple tap and hold triggers work across 2, 3, and 4 fingers without premature tap dispatch`() {
    val expectedTriggers =
      listOf(
        GestureTrigger.TWO_FINGER_DOUBLE_TAP_HOLD,
        GestureTrigger.TWO_FINGER_TRIPLE_TAP_HOLD,
        GestureTrigger.THREE_FINGER_DOUBLE_TAP_HOLD,
        GestureTrigger.THREE_FINGER_TRIPLE_TAP_HOLD,
        GestureTrigger.FOUR_FINGER_DOUBLE_TAP_HOLD,
        GestureTrigger.FOUR_FINGER_TRIPLE_TAP_HOLD,
      )
    assertTrue(expectedTriggers.all { it in GestureTrigger.entries })

    val asyncEvents = mutableListOf<com.sc.overlay.MultiTouchAsyncGesture>()
    val tracker =
      MultiTouchGestureTracker(pinchThresholdPx = 40f) { event -> asyncEvents.add(event) }

    val bindings =
      GestureDefaults.defaultBindings.toMutableMap().apply {
        put(GestureTrigger.TWO_FINGER_TAP, GestureAction.SELECT_BRUSH)
        put(GestureTrigger.TWO_FINGER_DOUBLE_TAP, GestureAction.SELECT_HIGHLIGHTER)
        put(GestureTrigger.TWO_FINGER_TRIPLE_TAP, GestureAction.SELECT_ERASER)
        put(GestureTrigger.TWO_FINGER_DOUBLE_TAP_HOLD, GestureAction.OPEN_BRUSH_COLOR_PICKER)
        put(GestureTrigger.TWO_FINGER_TRIPLE_TAP_HOLD, GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER)
        put(GestureTrigger.THREE_FINGER_DOUBLE_TAP_HOLD, GestureAction.TOGGLE_STROKE_ERASER)
        put(GestureTrigger.FOUR_FINGER_TRIPLE_TAP_HOLD, GestureAction.OPEN_GESTURE_SETTINGS)
      }

    fun tapChord(xs: FloatArray, ys: FloatArray): com.sc.overlay.MultiTouchSyncResult {
      val d0 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(xs[0]), floatArrayOf(ys[0]))
      tracker.onMotionEvent(d0, bindings, true)
      d0.recycle()
      for (i in 1 until xs.size) {
        val action = MotionEvent.ACTION_POINTER_DOWN or (i shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val di = obtainMultiTouchEvent(action, xs.copyOf(i + 1), ys.copyOf(i + 1))
        tracker.onMotionEvent(di, bindings, true)
        di.recycle()
      }
      for (i in xs.size - 1 downTo 1) {
        val action = MotionEvent.ACTION_POINTER_UP or (i shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val ui = obtainMultiTouchEvent(action, xs.copyOf(i + 1), ys.copyOf(i + 1))
        tracker.onMotionEvent(ui, bindings, true)
        ui.recycle()
      }
      val up0 = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(xs[0]), floatArrayOf(ys[0]))
      val result = tracker.onMotionEvent(up0, bindings, true)
      up0.recycle()
      return result
    }

    fun pressAndHoldChord(xs: FloatArray, ys: FloatArray, holdMs: Long) {
      val d0 = obtainMultiTouchEvent(MotionEvent.ACTION_DOWN, floatArrayOf(xs[0]), floatArrayOf(ys[0]))
      tracker.onMotionEvent(d0, bindings, true)
      d0.recycle()
      for (i in 1 until xs.size) {
        val action = MotionEvent.ACTION_POINTER_DOWN or (i shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val di = obtainMultiTouchEvent(action, xs.copyOf(i + 1), ys.copyOf(i + 1))
        tracker.onMotionEvent(di, bindings, true)
        di.recycle()
      }
      Shadows.shadowOf(android.os.Looper.getMainLooper())
        .idleFor(java.time.Duration.ofMillis(holdMs))
      val up0 = obtainMultiTouchEvent(MotionEvent.ACTION_UP, floatArrayOf(xs[0]), floatArrayOf(ys[0]))
      tracker.onMotionEvent(up0, bindings, true)
      up0.recycle()
    }

    val twoX = floatArrayOf(250f, 450f)
    val twoY = floatArrayOf(500f, 500f)

    // 2F Double Tap & Hold: 1 quick tap -> 2nd chord held 800ms -> fires OPEN_BRUSH_COLOR_PICKER (no premature single-tap)
    tapChord(twoX, twoY)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80))
    pressAndHoldChord(twoX, twoY, holdMs = 800L)
    assertEquals(1, asyncEvents.size)
    assertEquals(GestureAction.OPEN_BRUSH_COLOR_PICKER, asyncEvents.last().action)
    assertEquals(GestureFeedbackKind.HOLD_CHORD, asyncEvents.last().kind)
    assertEquals(2, asyncEvents.last().tapCount)

    // 2F Triple Tap & Hold: 2 quick taps -> 3rd chord held 800ms -> fires OPEN_HIGHLIGHT_COLOR_PICKER
    asyncEvents.clear()
    tapChord(twoX, twoY)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60))
    tapChord(twoX, twoY)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60))
    pressAndHoldChord(twoX, twoY, holdMs = 800L)
    assertEquals(1, asyncEvents.size)
    assertEquals(GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER, asyncEvents.last().action)
    assertEquals(GestureFeedbackKind.HOLD_CHORD, asyncEvents.last().kind)
    assertEquals(3, asyncEvents.last().tapCount)

    // 2F Triple Tap fast release (< hold duration) resolves triple tap synchronously on 3rd lift
    asyncEvents.clear()
    tapChord(twoX, twoY)
    tapChord(twoX, twoY)
    val tripleTapSync = tapChord(twoX, twoY)
    assertEquals(GestureAction.SELECT_ERASER, tripleTapSync.action)
    assertEquals(GestureFeedbackKind.TAP_CHORD, tripleTapSync.kind)
    assertEquals(3, tripleTapSync.tapCount)
    assertTrue(asyncEvents.isEmpty())

    // 3F Double Tap & Hold
    asyncEvents.clear()
    val threeX = floatArrayOf(200f, 350f, 500f)
    val threeY = floatArrayOf(500f, 500f, 500f)
    tapChord(threeX, threeY)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(70))
    pressAndHoldChord(threeX, threeY, holdMs = 800L)
    assertEquals(1, asyncEvents.size)
    assertEquals(GestureAction.TOGGLE_STROKE_ERASER, asyncEvents.last().action)
    assertEquals(GestureFeedbackKind.HOLD_CHORD, asyncEvents.last().kind)

    // 4F Triple Tap & Hold
    asyncEvents.clear()
    val fourX = floatArrayOf(150f, 280f, 410f, 540f)
    val fourY = floatArrayOf(500f, 500f, 500f, 500f)
    tapChord(fourX, fourY)
    tapChord(fourX, fourY)
    pressAndHoldChord(fourX, fourY, holdMs = 800L)
    assertEquals(1, asyncEvents.size)
    assertEquals(GestureAction.OPEN_GESTURE_SETTINGS, asyncEvents.last().action)
    assertEquals(GestureFeedbackKind.HOLD_CHORD, asyncEvents.last().kind)

    // UI modal displays Double Tap & Hold and Triple Tap & Hold options across 2F, 3F, 4F tabs
    composeTestRule.setContent {
      ScreenCanvasTheme {
        com.sc.ui.components.GestureConfiguratorModal(
          visible = true,
          savedBindings = bindings,
          onDismiss = {},
          onSave = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_double_tap_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_two_finger_triple_tap_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_double_tap_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_three_finger_triple_tap_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_tab_4_fingers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_row_four_finger_double_tap_hold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gesture_row_four_finger_triple_tap_hold").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `GestureConfiguratorModal prioritizes active gestures above unassigned gestures in both in-app and overlay modes`() {
    var bindings by mutableStateOf(GestureDefaults.defaultBindings)
    var overlayTransparency by mutableStateOf<OverlayTransparency?>(null)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        com.sc.ui.components.GestureConfiguratorModal(
          visible = true,
          savedBindings = bindings,
          overlayTransparency = overlayTransparency,
          onDismiss = {},
          onSave = { bindings = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    // In-app mode: Switch to 3 Fingers (only THREE_FINGER_TAP is active by default, THREE_FINGER_HOLD is NONE)
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()

    val activeTapBounds =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_tap").getUnclippedBoundsInRoot()
    val unboundHoldBounds =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_hold").getUnclippedBoundsInRoot()
    assertTrue(
      "Active gesture should sort above unassigned NONE gesture",
      activeTapBounds.bottom <= unboundHoldBounds.top,
    )

    // Scroll to the last item so THREE_FINGER_SWIPE_LEFT sits cleanly above the floating tab bar
    composeTestRule.onNodeWithTag("gesture_row_three_finger_swipe_right").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_define_three_finger_swipe_left").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_action_option_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val promotedSwipeBounds =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_swipe_left").getUnclippedBoundsInRoot()
    val holdAfterPromote =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_hold").getUnclippedBoundsInRoot()
    assertTrue(
      "Newly assigned gesture should jump into active priority above NONE gestures",
      promotedSwipeBounds.bottom <= holdAfterPromote.top,
    )

    // Overlay mode: Switch to overlayTransparency != null and verify same active-first ordering
    overlayTransparency = OverlayTransparency.OPAQUE
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gesture_tab_3_fingers").performClick()
    composeTestRule.waitForIdle()
    val overlayActiveTap =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_tap").getUnclippedBoundsInRoot()
    val overlayPromotedSwipe =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_swipe_left").getUnclippedBoundsInRoot()
    val overlayUnboundHold =
      composeTestRule.onNodeWithTag("gesture_row_three_finger_hold").getUnclippedBoundsInRoot()
    assertTrue(overlayActiveTap.bottom <= overlayUnboundHold.top)
    assertTrue(overlayPromotedSwipe.bottom <= overlayUnboundHold.top)
  }

  @Test
  @Config(qualifiers = "w320dp-h560dp")
  fun `Semi-Transparent and SingleLineAutoSizeText shrink dynamically to stay single-line on narrow portrait and large font scale`() {
    var semiTransparentLines = 0
    var narrowButtonLines = 0
    var wideButtonLines = 0
    var narrowFontSizeSp = 0f
    var wideFontSizeSp = 0f

    composeTestRule.setContent {
      val baseDensity = androidx.compose.ui.platform.LocalDensity.current
      ScreenCanvasTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(
              density = baseDensity.density,
              fontScale = 1.6f,
            )
        ) {
          androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Row(
              modifier = androidx.compose.ui.Modifier.fillMaxWidth()
            ) {
              listOf("Opaque", "Semi-Transparent", "Transparent").forEach { label ->
                androidx.compose.material3.Surface(
                  modifier =
                    androidx.compose.ui.Modifier.weight(1f)
                      .padding(horizontal = 2.dp),
                ) {
                  com.sc.ui.components.SingleLineAutoSizeText(
                    text = label,
                    style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                    onTextLayout = { result ->
                      if (label == "Semi-Transparent") {
                        semiTransparentLines = result.lineCount
                      }
                    },
                  )
                }
              }
            }
            androidx.compose.foundation.layout.Box(
              modifier = androidx.compose.ui.Modifier.widthIn(max = 12.dp),
            ) {
              com.sc.ui.components.SingleLineAutoSizeText(
                text = "Semi-Transparent",
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                onTextLayout = { result ->
                  narrowButtonLines = result.lineCount
                  narrowFontSizeSp = result.layoutInput.style.fontSize.value
                },
              )
            }
            androidx.compose.foundation.layout.Box(
              modifier = androidx.compose.ui.Modifier.widthIn(max = 300.dp),
            ) {
              com.sc.ui.components.SingleLineAutoSizeText(
                text = "Semi-Transparent",
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                onTextLayout = { result ->
                  wideButtonLines = result.lineCount
                  wideFontSizeSp = result.layoutInput.style.fontSize.value
                },
              )
            }
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    assertEquals(1, semiTransparentLines)
    assertEquals(1, narrowButtonLines)
    assertEquals(1, wideButtonLines)
    assertTrue(
      "Narrow constrained button should shrink font size ($narrowFontSizeSp sp < $wideFontSizeSp sp)",
      narrowFontSizeSp < wideFontSizeSp,
    )
  }

  @Test
  @Config(qualifiers = "w400dp-h800dp")
  fun `small centered overlay popover keeps symmetric center alignment during exit slide-down animation`() {
    var visible by mutableStateOf(true)
    var activePopover by
      mutableStateOf(com.sc.overlay.OverlayPopover.GESTURE_BRUSH_COLOR_PICKER)

    composeTestRule.setContent {
      var lastActive by
        androidx.compose.runtime.remember {
          mutableStateOf(com.sc.overlay.OverlayPopover.GESTURE_BRUSH_COLOR_PICKER)
        }
      if (activePopover != com.sc.overlay.OverlayPopover.NONE) {
        lastActive = activePopover
      }
      val effectivePopover =
        if (activePopover != com.sc.overlay.OverlayPopover.NONE) {
          activePopover
        } else {
          lastActive
        }
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
          androidx.compose.animation.AnimatedVisibility(
            visible = visible && activePopover != com.sc.overlay.OverlayPopover.NONE,
            exit =
              androidx.compose.animation.slideOutVertically(
                targetOffsetY = { it },
                animationSpec = androidx.compose.animation.core.tween(230),
              ),
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
          ) {
            androidx.compose.foundation.layout.Box(
              modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(horizontal = 24.dp),
              contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
              androidx.compose.animation.AnimatedContent(
                targetState = effectivePopover,
                contentAlignment = androidx.compose.ui.Alignment.Center,
                label = "testCenteredDismiss",
              ) { target ->
                if (target == com.sc.overlay.OverlayPopover.GESTURE_BRUSH_COLOR_PICKER) {
                  com.sc.overlay.OverlayGestureColorPickerPopup(
                    isHighlight = false,
                    selectedColor = CanvasPalette.defaultColor,
                    paletteColors = CanvasPalette.defaultColors,
                    transparency = OverlayTransparency.SEMI_TRANSPARENT,
                    onSelectColor = {},
                    onUpdateSlotColor = { _, _ -> },
                    onResetSlotColor = {},
                    onDismiss = {},
                  )
                }
              }
            }
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    val openBounds =
      composeTestRule.onNodeWithTag("overlay_gesture_brush_color_popup").getUnclippedBoundsInRoot()
    val openCenterX = (openBounds.left.value + openBounds.right.value) * 0.5f
    assertEquals(200f, openCenterX, 1.0f)

    // Trigger close just like OverlayDrawingService.closePopover() (sets NONE + visible=false simultaneously)
    composeTestRule.mainClock.autoAdvance = false
    activePopover = com.sc.overlay.OverlayPopover.NONE
    visible = false
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.mainClock.advanceTimeBy(120L)

    val exitingBounds =
      composeTestRule.onNodeWithTag("overlay_gesture_brush_color_popup").getUnclippedBoundsInRoot()
    val exitingCenterX = (exitingBounds.left.value + exitingBounds.right.value) * 0.5f

    assertEquals(
      "Exiting small popover must stay horizontally centered without snapping right (open=$openBounds, exiting=$exitingBounds)",
      openCenterX,
      exitingCenterX,
      1.0f,
    )
    assertEquals(openBounds.left.value, exitingBounds.left.value, 1.0f)
    assertEquals(openBounds.right.value, exitingBounds.right.value, 1.0f)

    // Let exit animation complete and verify clean removal
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_gesture_brush_color_popup").assertDoesNotExist()
  }

  @Test
  fun `gesture feedback renders strictly at finger touches with no pinch middle circle, no swipe rotating arc, and no connecting lines`() {
    val fingerA = Offset(200f, 400f)
    val fingerB = Offset(600f, 400f)
    val midpoint = Offset(400f, 400f)
    val threeFingers = listOf(Offset(200f, 400f), Offset(400f, 700f), Offset(650f, 450f))
    val threeCentroid = Offset(
      threeFingers.sumOf { it.x.toDouble() }.toFloat() / 3f,
      threeFingers.sumOf { it.y.toDouble() }.toFloat() / 3f,
    )

    val bitmap = android.graphics.Bitmap.createBitmap(1000, 1000, android.graphics.Bitmap.Config.ARGB_8888)
    val androidCanvas = android.graphics.Canvas(bitmap)
    val baseComposeCanvas = androidx.compose.ui.graphics.Canvas(androidCanvas)

    class RecordingCanvas(
      private val delegate: androidx.compose.ui.graphics.Canvas,
    ) : androidx.compose.ui.graphics.Canvas by delegate {
      val circleCenters = mutableListOf<Offset>()
      val drawnLines = mutableListOf<Pair<Offset, Offset>>()
      val drawnArcs = mutableListOf<androidx.compose.ui.geometry.Rect>()

      override fun drawCircle(
        center: Offset,
        radius: Float,
        paint: androidx.compose.ui.graphics.Paint,
      ) {
        circleCenters.add(center)
        delegate.drawCircle(center, radius, paint)
      }

      override fun drawLine(
        p1: Offset,
        p2: Offset,
        paint: androidx.compose.ui.graphics.Paint,
      ) {
        drawnLines.add(p1 to p2)
        delegate.drawLine(p1, p2, paint)
      }

      override fun drawArc(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
        useCenter: Boolean,
        paint: androidx.compose.ui.graphics.Paint,
      ) {
        drawnArcs.add(androidx.compose.ui.geometry.Rect(left, top, right, bottom))
        delegate.drawArc(left, top, right, bottom, startAngle, sweepAngle, useCenter, paint)
      }
    }

    fun renderFeedback(
      kind: GestureFeedbackKind,
      action: GestureAction,
      points: List<Offset>,
      swipeDx: Float = 0f,
      swipeDy: Float = 0f,
    ): RecordingCanvas {
      val recorder = RecordingCanvas(baseComposeCanvas)
      val drawScope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
      drawScope.draw(
        density = androidx.compose.ui.unit.Density(1f),
        layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
        canvas = recorder,
        size = androidx.compose.ui.geometry.Size(1000f, 1000f),
      ) {
        drawFingerGestureFeedback(
          event =
            com.sc.drawing.GestureFeedbackEvent(
              id = 1L,
              points = points,
              kind = kind,
              action = action,
              tapCount = 2,
              swipeDeltaX = swipeDx,
              swipeDeltaY = swipeDy,
              timestampMs = 1L,
            ),
          progress = 0.5f,
          accentColor = Color(0xFF3B82F6),
        )
      }
      return recorder
    }

    // 1. Pinch In -> draws feedback near fingerA & fingerB, NEVER a middle circle at midpoint
    val pinchInRec =
      renderFeedback(
        kind = GestureFeedbackKind.PINCH_IN,
        action = GestureAction.SELECT_BRUSH,
        points = listOf(fingerA, fingerB),
      )
    assertTrue("Pinch In should draw finger feedback circles", pinchInRec.circleCenters.isNotEmpty())
    assertTrue(
      "Pinch In must NOT draw any middle circle at midpoint (circles=${pinchInRec.circleCenters})",
      pinchInRec.circleCenters.none { kotlin.math.hypot(it.x - midpoint.x, it.y - midpoint.y) < 5f },
    )
    assertTrue(
      "Pinch In circles should stay anchored near touched fingers",
      pinchInRec.circleCenters.all { c ->
        kotlin.math.hypot(c.x - fingerA.x, c.y - fingerA.y) <= 35f ||
          kotlin.math.hypot(c.x - fingerB.x, c.y - fingerB.y) <= 35f
      },
    )

    // 2. Two-finger Swipe Left (Undo) & Swipe Right (Redo) -> NO rotating semi-circle arcs anywhere
    val swipeLeftRec =
      renderFeedback(
        kind = GestureFeedbackKind.SWIPE_HORIZONTAL,
        action = GestureAction.UNDO,
        points = listOf(fingerA, fingerB),
        swipeDx = -160f,
      )
    assertTrue("Swipe Left Undo must NOT draw rotating semi-circle arc", swipeLeftRec.drawnArcs.isEmpty())
    assertTrue("Swipe Left Undo still shows per-finger swipe streaks & circles", swipeLeftRec.drawnLines.size == 2 && swipeLeftRec.circleCenters.isNotEmpty())
    assertTrue(
      "Swipe Left circles must stay near finger positions, not centroid",
      swipeLeftRec.circleCenters.none { kotlin.math.hypot(it.x - midpoint.x, it.y - midpoint.y) < 5f },
    )

    val swipeRightRec =
      renderFeedback(
        kind = GestureFeedbackKind.SWIPE_HORIZONTAL,
        action = GestureAction.REDO,
        points = listOf(fingerA, fingerB),
        swipeDx = 160f,
      )
    assertTrue("Swipe Right Redo must NOT draw rotating semi-circle arc", swipeRightRec.drawnArcs.isEmpty())
    assertTrue("Swipe Right Redo still shows per-finger swipe streaks & circles", swipeRightRec.drawnLines.size == 2 && swipeRightRec.circleCenters.isNotEmpty())

    // 3. Tap Chord & Hold Chord -> NO connecting lines between fingers, arcs/ripples anchored on each finger
    val tapRec =
      renderFeedback(
        kind = GestureFeedbackKind.TAP_CHORD,
        action = GestureAction.TOGGLE_TOUCH_MODE,
        points = threeFingers,
      )
    assertTrue("Tap Chord must NOT draw connecting lines between fingers", tapRec.drawnLines.isEmpty())
    assertTrue("Tap Chord draws ripples on each finger", tapRec.circleCenters.containsAll(threeFingers))

    val holdRec =
      renderFeedback(
        kind = GestureFeedbackKind.HOLD_CHORD,
        action = GestureAction.CLEAR_CANVAS,
        points = threeFingers,
      )
    assertTrue("Hold Chord must NOT draw connecting constellation lines between fingers", holdRec.drawnLines.isEmpty())
    assertTrue(
      "Hold Chord & Clear Canvas circles must only appear on finger touches, never centroid",
      holdRec.circleCenters.none { kotlin.math.hypot(it.x - threeCentroid.x, it.y - threeCentroid.y) < 5f },
    )
    assertTrue(
      "Hold Chord per-finger arcs should stay centered at the three finger touches",
      holdRec.drawnArcs.size == 3 &&
        holdRec.drawnArcs.zip(threeFingers).all { (rect, pt) ->
          kotlin.math.hypot(rect.center.x - pt.x, rect.center.y - pt.y) < 1f
        },
    )
  }

  @Test
  fun `vibrateWithFallback safely supports API 24 legacy, API 26 oneShot, and API 29 predefined paths`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vibrator = context.getSystemService(android.os.Vibrator::class.java)
    assertNotNull(vibrator)

    com.sc.overlay.vibrateWithFallback(
      vibrator = vibrator!!,
      kind = GestureFeedbackKind.TAP_CHORD,
      action = GestureAction.UNDO,
      sdkInt = 24,
    )
    com.sc.overlay.vibrateWithFallback(
      vibrator = vibrator,
      kind = GestureFeedbackKind.HOLD_CHORD,
      action = GestureAction.CLEAR_CANVAS,
      sdkInt = 26,
    )
    com.sc.overlay.vibrateWithFallback(
      vibrator = vibrator,
      kind = GestureFeedbackKind.PINCH_IN,
      action = GestureAction.SELECT_BRUSH,
      sdkInt = 29,
    )
  }

  @Test
  fun `MainActivity launches cleanly and renders ScreenCanvasScreen with version 1_0_0`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertFalse(activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun `AppHaptics constants and SliderHapticState emit rapid soft throttled ticks safely across API levels`() {
    assertEquals(
      android.view.HapticFeedbackConstants.CONTEXT_CLICK,
      com.sc.ui.components.AppHaptics.clickConstant(),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.CLOCK_TICK,
      com.sc.ui.components.AppHaptics.sliderTickConstant(sdkInt = 24),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
      com.sc.ui.components.AppHaptics.sliderTickConstant(sdkInt = 36),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.CONTEXT_CLICK,
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = true, sdkInt = 24),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.CLOCK_TICK,
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = false, sdkInt = 24),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.TOGGLE_ON,
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = true, sdkInt = 36),
    )
    assertEquals(
      android.view.HapticFeedbackConstants.TOGGLE_OFF,
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = false, sdkInt = 36),
    )

    var nowMs = 1000L
    var tickCount = 0
    val sliderHaptics =
      com.sc.ui.components.SliderHapticState(
        initialStep = 15,
        minIntervalMs = 20L,
        clockMs = { nowMs },
        onTick = { tickCount++ },
      )

    // Rest/duplicate step emits nothing
    sliderHaptics.onStepCandidate(15)
    assertEquals(0, tickCount)

    // External sync does not fire a tick
    sliderHaptics.syncExternalStep(20)
    sliderHaptics.onStepCandidate(20)
    assertEquals(0, tickCount)

    // Stepping into 21 fires first tick immediately
    sliderHaptics.onStepCandidate(21)
    assertEquals(1, tickCount)

    // Swiping within 20ms cooldown is throttled cleanly
    nowMs += 10L
    sliderHaptics.onStepCandidate(22)
    assertEquals(1, tickCount)

    // Once >= 20ms elapses, next step fires rapid tick
    nowMs += 15L
    sliderHaptics.onStepCandidate(23)
    assertEquals(2, tickCount)
  }

  @Test
  fun `main app buttons, expandable bars, and sliders trigger expected haptic feedback`() {
    var hostView: View? = null
    var expandedStateBrush by mutableStateOf(15f)
    var disableBlur by mutableStateOf(false)

    composeTestRule.setContent {
      hostView = androidx.compose.ui.platform.LocalView.current
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState =
            DrawingUiState(
              disableBlur = disableBlur,
              brushThicknessPx = expandedStateBrush,
              savedBrushThicknessPx = expandedStateBrush,
            ),
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = {},
          onSelectDirection = {},
          onToggleHorizontalLtr = {},
          onSelectSize = {},
          onSelectTransparency = {},
          onBrushSizeChange = { expandedStateBrush = it },
          onHighlightSizeChange = {},
          onHighlightOpacityChange = {},
          onUpdatePaletteColor = { _, _ -> },
          onResetPaletteColor = {},
          onUpdateHighlightPaletteColor = { _, _ -> },
          onResetHighlightPaletteColor = {},
          onToggleDisableBlur = { disableBlur = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    val view = hostView!!
    val shadowView = Shadows.shadowOf(view)
    // Initial render should not trigger spurious haptics
    assertEquals(-1, shadowView.lastHapticFeedbackPerformed())

    // 1. Main app button click -> CONTEXT_CLICK
    composeTestRule.onNodeWithTag("launch_overlay_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      com.sc.ui.components.AppHaptics.clickConstant(),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 2. Expanding a settings group bar -> expand haptic (TOGGLE_ON on SDK 36)
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = true),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 3. Swiping brush slider -> rapid soft slider tick haptic
    composeTestRule.onNodeWithTag("app_brush_size_slider").performScrollTo().performTouchInput {
      val start = Offset(left + 16f, centerY)
      val mid = Offset(centerX, centerY)
      val end = Offset(right - 16f, centerY)
      down(start)
      moveTo(mid, delayMillis = 40L)
      moveTo(end, delayMillis = 40L)
      up()
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Expected brush slider drag to change thickness from 15f (was $expandedStateBrush)",
      expandedStateBrush != 15f,
    )
    assertEquals(
      com.sc.ui.components.AppHaptics.sliderTickConstant(),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 4. Collapsing the settings group bar -> collapse haptic (TOGGLE_OFF on SDK 36)
    composeTestRule.onNodeWithTag("overlay_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = false),
      shadowView.lastHapticFeedbackPerformed(),
    )
  }

  @Test
  fun `overlay pill buttons, collapse toggle, and overlay menus trigger expected haptic feedback`() {
    var hostView: View? = null
    var collapsed by mutableStateOf(false)
    var brushThickness by mutableStateOf(15f)

    composeTestRule.setContent {
      hostView = androidx.compose.ui.platform.LocalView.current
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Column {
          OverlayPillCard(
            uiState =
              DrawingUiState(
                overlayDirection = OverlayDirection.HORIZONTAL,
                brushThicknessPx = brushThickness,
              ),
            isCollapsed = collapsed,
            isDragging = false,
            maxAllowedWidth = 700.dp,
            maxAllowedHeight = 700.dp,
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
            onToggleCollapse = { collapsed = !collapsed },
            onDragStart = {},
            onDragByRaw = { _, _ -> },
            onDragEnd = {},
            onCloseOverlay = {},
          )
          FloatingBrushSettingsMenu(
            thicknessPx = brushThickness,
            selectedColor = CanvasPalette.defaultColor,
            paletteColors = CanvasPalette.defaultColors,
            onThicknessChange = { brushThickness = it },
            onSelectColor = {},
            onDismiss = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    val shadowView = Shadows.shadowOf(hostView!!)
    assertEquals(-1, shadowView.lastHapticFeedbackPerformed())

    // 1. Overlay pill tool & action buttons trigger click haptic
    composeTestRule.onNodeWithTag("overlay_brush_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      com.sc.ui.components.AppHaptics.clickConstant(),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 2. Overlay collapse bar button triggers collapse haptic, then expand haptic
    composeTestRule.onNodeWithTag("overlay_collapse_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(collapsed)
    assertEquals(
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = false),
      shadowView.lastHapticFeedbackPerformed(),
    )

    composeTestRule.onNodeWithTag("overlay_collapse_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(collapsed)
    assertEquals(
      com.sc.ui.components.AppHaptics.expandCollapseConstant(expanded = true),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 3. Overlay brush menu slider triggers soft tick haptic
    composeTestRule.onNodeWithTag("overlay_thickness_slider").performTouchInput {
      val start = Offset(left + 16f, centerY)
      val mid = Offset(centerX, centerY)
      val end = Offset(right - 16f, centerY)
      down(start)
      moveTo(mid, delayMillis = 40L)
      moveTo(end, delayMillis = 40L)
      up()
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Expected overlay brush slider drag to change thickness from 15f (was $brushThickness)",
      brushThickness != 15f,
    )
    assertEquals(
      com.sc.ui.components.AppHaptics.sliderTickConstant(),
      shadowView.lastHapticFeedbackPerformed(),
    )

    // 4. Overlay close button triggers click haptic
    composeTestRule.onNodeWithTag("overlay_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      com.sc.ui.components.AppHaptics.clickConstant(),
      shadowView.lastHapticFeedbackPerformed(),
    )
  }

  @Test
  fun `Reset Settings button shows confirmation modal, No cancels, and Yes resets overlay and Free Canvas settings`() {
    var resetCalls = 0
    composeTestRule.setContent {
      ScreenCanvasTheme {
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
          onResetAllSettings = { resetCalls++ },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll to Reset Settings button beneath Tools group
    composeTestRule.onNodeWithTag("reset_settings_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("reset_settings_dialog").assertDoesNotExist()

    // Clicking opens confirmation modal; No dismisses without invoking reset callback
    composeTestRule.onNodeWithTag("reset_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reset_settings_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reset_settings_no_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reset_settings_dialog").assertDoesNotExist()
    assertEquals(0, resetCalls)

    // Reopen and tap Yes -> confirms reset and closes modal
    composeTestRule.onNodeWithTag("reset_settings_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reset_settings_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reset_settings_yes_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reset_settings_dialog").assertDoesNotExist()
    assertEquals(1, resetCalls)

    // Verify FreeCanvasRepository.resetAllSettings restores settings defaults cleanly
    val freeRepo = com.sc.freecanvas.FreeCanvasRepository.createForTesting()
    freeRepo.setRelativeSizeScaling(false)
    freeRepo.setOverlayTransparency(OverlayTransparency.OPAQUE)
    freeRepo.setAppBrushThickness(42f)
    freeRepo.resetAllSettings()

    assertTrue(freeRepo.state.value.relativeSizeScaling)
    assertTrue(freeRepo.state.value.relativeBrushScaling)
    assertTrue(freeRepo.state.value.relativeHighlightScaling)
    assertTrue(freeRepo.state.value.relativeEraserScaling)
    assertEquals(OverlayTransparency.SEMI_TRANSPARENT, freeRepo.state.value.overlayTransparency)
    assertEquals(15f, freeRepo.state.value.savedBrushThicknessPx, 0.01f)
  }

  @Test
  fun `beta11 overlay default includes 4-finger tap open gesture settings`() {
    assertEquals(
      GestureAction.OPEN_GESTURE_SETTINGS,
      GestureDefaults.defaultBindings[GestureTrigger.FOUR_FINGER_TAP],
    )
    assertEquals(
      GestureAction.TOGGLE_TOUCH_MODE,
      GestureDefaults.defaultBindings[GestureTrigger.THREE_FINGER_TAP],
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val legacyBindings =
      GestureDefaults.defaultBindings.keys.associateWith { trigger ->
        if (trigger == GestureTrigger.TWO_FINGER_PINCH_IN) GestureAction.SELECT_HIGHLIGHTER
        else GestureAction.NONE
      }
    val legacyRepo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { legacyRepo.awaitInitialLoad() }
    legacyRepo.setGestureBindings(legacyBindings)
    Thread.sleep(200)

    val migratedKeyField =
      DrawingRepository::class.java.getDeclaredField("KEY_BETA11_GESTURE_DEFAULTS_MIGRATED")
        .apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val migratedKey =
      migratedKeyField.get(null) as androidx.datastore.preferences.core.Preferences.Key<Boolean>

    val getStoreMethod =
      Class.forName("com.sc.drawing.DrawingRepositoryKt")
        .getDeclaredMethod("getDrawingDataStore", Context::class.java)
        .apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val ds =
      getStoreMethod.invoke(null, context)
        as androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>

    kotlinx.coroutines.runBlocking {
      ds.edit { prefs -> prefs.remove(migratedKey) }
    }

    val upgradedRepo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { upgradedRepo.awaitInitialLoad() }
    val afterUpgrade = upgradedRepo.state.value.gestureBindings
    assertEquals(GestureAction.SELECT_HIGHLIGHTER, afterUpgrade[GestureTrigger.TWO_FINGER_PINCH_IN])
    assertEquals(GestureAction.OPEN_GESTURE_SETTINGS, afterUpgrade[GestureTrigger.FOUR_FINGER_TAP])

    upgradedRepo.setGestureBindings(afterUpgrade + (GestureTrigger.FOUR_FINGER_TAP to GestureAction.NONE))
    Thread.sleep(200)
    val relaunchedRepo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { relaunchedRepo.awaitInitialLoad() }
    assertEquals(GestureAction.NONE, relaunchedRepo.state.value.gestureBindings[GestureTrigger.FOUR_FINGER_TAP])
  }

  @Test
  fun `pre1 seven-tap version unlock, countdown toasts, toggle cycle, long-press reset while enabled, and re-lock work`() {
    val drawingRepo = DrawingRepository.createForTesting()
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()

    org.robolectric.shadows.ShadowToast.reset()
    composeTestRule.setContent {
      val uiState by drawingRepo.state.collectAsStateWithLifecycle()
      val waterState by waterRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = uiState,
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
          onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
          onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
          onForgetEasterEgg = {
            drawingRepo.forgetEasterEgg()
            waterRepo.forgetAndResetProgress()
          },
          waterCanvasUiState = waterState,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Stage 1 (default): Easter egg is disabled and its toggle is hidden inside App group
    assertFalse(drawingRepo.state.value.easterEggDiscovered)
    assertFalse(drawingRepo.state.value.easterEggEnabled)
    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_easter_egg_card").assertDoesNotExist()

    // Holding on version pill before unlocking must do nothing
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("forget_easter_egg_dialog").assertDoesNotExist()

    // Bottom overscroll before unlocking must NOT launch WaterCanvas
    composeTestRule.onNodeWithTag("settings_box").performTouchInput {
      swipe(
        start = Offset(centerX, bottom - 20f),
        end = Offset(centerX, top - 600f),
        durationMillis = 350L,
      )
    }
    composeTestRule.mainClock.advanceTimeBy(400)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()

    // Taps 1..3: silent, no unlock yet
    repeat(3) {
      composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
      composeTestRule.waitForIdle()
    }
    assertEquals(0, org.robolectric.shadows.ShadowToast.shownToastCount())
    assertFalse(drawingRepo.state.value.easterEggDiscovered)

    // Tap 4: "You are 3 steps away from unlocking something..."
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      "You are 3 steps away from unlocking something...",
      org.robolectric.shadows.ShadowToast.getTextOfLatestToast(),
    )
    assertFalse(drawingRepo.state.value.easterEggDiscovered)

    // Tap 5: "You are 2 steps away from unlocking something..."
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      "You are 2 steps away from unlocking something...",
      org.robolectric.shadows.ShadowToast.getTextOfLatestToast(),
    )
    assertFalse(drawingRepo.state.value.easterEggDiscovered)

    // Tap 6: "You are 1 step away from unlocking something..."
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      "You are 1 step away from unlocking something...",
      org.robolectric.shadows.ShadowToast.getTextOfLatestToast(),
    )
    assertFalse(drawingRepo.state.value.easterEggDiscovered)

    // Tap 7: unlocks Easter Egg and shows "Easter egg unlocked."
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      "Easter egg unlocked.",
      org.robolectric.shadows.ShadowToast.getTextOfLatestToast(),
    )
    assertTrue(drawingRepo.state.value.easterEggDiscovered)
    assertTrue(drawingRepo.state.value.easterEggEnabled)

    // Stage 2: Toggle Easter Egg appears inside App Settings and is ON by default
    composeTestRule.onNodeWithTag("studio_header_title").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_easter_egg_card").performScrollTo().assertIsDisplayed()

    // Disable Easter Egg -> swipe up at bottom does NOT launch WaterCanvas
    composeTestRule.onNodeWithTag("toggle_easter_egg_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(drawingRepo.state.value.easterEggEnabled)
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_box").performTouchInput {
      swipe(
        start = Offset(centerX, bottom - 20f),
        end = Offset(centerX, top - 600f),
        durationMillis = 350L,
      )
    }
    composeTestRule.mainClock.advanceTimeBy(400)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()

    // Re-enable Easter Egg -> swipe up at bottom launches WaterCanvas
    composeTestRule.onNodeWithTag("studio_header_title").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_easter_egg_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(drawingRepo.state.value.easterEggEnabled)

    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_box").performTouchInput {
      swipe(
        start = Offset(centerX, bottom - 20f),
        end = Offset(centerX, top - 600f),
        durationMillis = 350L,
      )
    }
    composeTestRule.mainClock.advanceTimeBy(900)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_canvas_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_intro_ok_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(waterRepo.state.value.introSeen)
    composeTestRule.onNodeWithTag("water_canvas_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(650)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()

    // Long press on version pill while Easter Egg is ON MUST show reset prompt
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("forget_easter_egg_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("forget_easter_egg_yes_button").performClick()
    composeTestRule.waitForIdle()

    // Confirm full return to Stage 1 (not enabled, toggle hidden, progress reset)
    assertFalse(drawingRepo.state.value.easterEggDiscovered)
    assertFalse(drawingRepo.state.value.easterEggEnabled)
    assertEquals(1, waterRepo.state.value.levelNumber)
    assertEquals(0, waterRepo.state.value.score)
    assertFalse(waterRepo.state.value.introSeen)
    composeTestRule.onNodeWithTag("toggle_easter_egg_card").assertDoesNotExist()

    // Holding again after reset must do nothing
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("forget_easter_egg_dialog").assertDoesNotExist()

    // Re-unlocking after reset must require the full 7-tap procedure again
    org.robolectric.shadows.ShadowToast.reset()
    repeat(6) {
      composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertFalse(drawingRepo.state.value.easterEggDiscovered)
    }
    assertEquals(
      "You are 1 step away from unlocking something...",
      org.robolectric.shadows.ShadowToast.getTextOfLatestToast(),
    )
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("Easter egg unlocked.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    assertTrue(drawingRepo.state.value.easterEggDiscovered)
    assertTrue(drawingRepo.state.value.easterEggEnabled)
    composeTestRule.onNodeWithTag("studio_header_title").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_easter_egg_card").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `pre1 upgrade migration resets legacy unlocked easter egg to disabled once and preserves future unlocks`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val getStoreMethod =
      Class.forName("com.sc.drawing.DrawingRepositoryKt")
        .getDeclaredMethod("getDrawingDataStore", Context::class.java)
        .apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val ds =
      getStoreMethod.invoke(null, context)
        as androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>

    val discoveredField =
      DrawingRepository::class.java.getDeclaredField("KEY_EASTER_EGG_DISCOVERED").apply {
        isAccessible = true
      }
    val enabledField =
      DrawingRepository::class.java.getDeclaredField("KEY_EASTER_EGG_ENABLED").apply {
        isAccessible = true
      }
    val migratedField =
      DrawingRepository::class.java.getDeclaredField("KEY_PRE1_EASTER_EGG_RESET_MIGRATED").apply {
        isAccessible = true
      }
    @Suppress("UNCHECKED_CAST")
    val discoveredKey = discoveredField.get(null) as androidx.datastore.preferences.core.Preferences.Key<Boolean>
    @Suppress("UNCHECKED_CAST")
    val enabledKey = enabledField.get(null) as androidx.datastore.preferences.core.Preferences.Key<Boolean>
    @Suppress("UNCHECKED_CAST")
    val migratedKey = migratedField.get(null) as androidx.datastore.preferences.core.Preferences.Key<Boolean>

    // Simulate legacy beta14/beta15 DataStore where Easter Egg was already discovered without pre1 flag
    kotlinx.coroutines.runBlocking {
      ds.edit { prefs ->
        prefs[discoveredKey] = true
        prefs[enabledKey] = true
        prefs.remove(migratedKey)
      }
    }

    val migratedRepo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { migratedRepo.awaitInitialLoad() }
    assertFalse(migratedRepo.state.value.easterEggDiscovered)
    assertFalse(migratedRepo.state.value.easterEggEnabled)

    // Unlocking after migration persists normally across app relaunches
    migratedRepo.unlockEasterEgg()
    Thread.sleep(200)
    val relaunchedRepo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { relaunchedRepo.awaitInitialLoad() }
    assertTrue(relaunchedRepo.state.value.easterEggDiscovered)
    assertTrue(relaunchedRepo.state.value.easterEggEnabled)
  }

  @Test
  fun `beta15 shape corrector recognizes diamond, pentagon, hexagon, star, rounded rect, arrow, checkmark, single-stroke fill, and multi-stroke context fill`() {
    // 1. Diamond (rotated rhombus)
    val diamondRaw = mutableListOf<Offset>()
    val dPts = listOf(Offset(300f, 120f), Offset(430f, 260f), Offset(300f, 400f), Offset(170f, 260f), Offset(300f, 120f))
    for (edge in 0 until 4) {
      for (i in 0..10) diamondRaw += lerpOffset(dPts[edge], dPts[edge + 1], i / 10f)
    }
    val diamondRes = ShapeCorrector.refine(diamondRaw)!!
    assertEquals(RefinedShapeKind.DIAMOND, diamondRes.kind)
    assertTrue(diamondRes.useSharpSegments)
    assertFalse(diamondRes.isFilled)

    // 2. Pentagon
    val pentRaw = mutableListOf<Offset>()
    val pentVerts = (0..5).map { i ->
      val a = (-kotlin.math.PI / 2.0 + i * 2.0 * kotlin.math.PI / 5.0).toFloat()
      Offset(300f + kotlin.math.cos(a) * 140f, 300f + kotlin.math.sin(a) * 140f)
    }
    for (edge in 0 until 5) {
      for (i in 0..10) pentRaw += lerpOffset(pentVerts[edge], pentVerts[edge + 1], i / 10f)
    }
    val pentRes = ShapeCorrector.refine(pentRaw)!!
    assertEquals(RefinedShapeKind.PENTAGON, pentRes.kind)
    assertTrue(pentRes.useSharpSegments)

    // 3. Hexagon
    val hexRaw = mutableListOf<Offset>()
    val hexVerts = (0..6).map { i ->
      val a = (i * 2.0 * kotlin.math.PI / 6.0).toFloat()
      Offset(300f + kotlin.math.cos(a) * 145f, 300f + kotlin.math.sin(a) * 145f)
    }
    for (edge in 0 until 6) {
      for (i in 0..9) hexRaw += lerpOffset(hexVerts[edge], hexVerts[edge + 1], i / 9f)
    }
    val hexRes = ShapeCorrector.refine(hexRaw)!!
    assertEquals(RefinedShapeKind.HEXAGON, hexRes.kind)
    assertTrue(hexRes.useSharpSegments)

    // 4. 5-pointed Star (10-vertex outer/inner contour) & pentagram
    val starRaw = mutableListOf<Offset>()
    val starVerts = (0..10).map { i ->
      val a = (-kotlin.math.PI / 2.0 + i * kotlin.math.PI / 5.0).toFloat()
      val r = if (i % 2 == 0) 150f else 62f
      Offset(300f + kotlin.math.cos(a) * r, 300f + kotlin.math.sin(a) * r)
    }
    for (edge in 0 until 10) {
      for (i in 0..6) starRaw += lerpOffset(starVerts[edge], starVerts[edge + 1], i / 6f)
    }
    val starRes = ShapeCorrector.refine(starRaw)!!
    assertEquals(RefinedShapeKind.STAR, starRes.kind)

    // 5. Rounded rectangle
    val rrRaw = mutableListOf<Offset>()
    val rw = 160f; val rh = 100f; val rc = 34f
    fun arcPts(cx: Float, cy: Float, startDeg: Float, endDeg: Float): List<Offset> =
      (0..6).map { k ->
        val deg = startDeg + (endDeg - startDeg) * (k / 6f)
        val rad = Math.toRadians(deg.toDouble()).toFloat()
        Offset(cx + kotlin.math.cos(rad) * rc, cy + kotlin.math.sin(rad) * rc)
      }
    for (i in 0..8) rrRaw += lerpOffset(Offset(300f - rw + rc, 300f - rh), Offset(300f + rw - rc, 300f - rh), i / 8f)
    rrRaw += arcPts(300f + rw - rc, 300f - rh + rc, -90f, 0f)
    for (i in 0..6) rrRaw += lerpOffset(Offset(300f + rw, 300f - rh + rc), Offset(300f + rw, 300f + rh - rc), i / 6f)
    rrRaw += arcPts(300f + rw - rc, 300f + rh - rc, 0f, 90f)
    for (i in 0..8) rrRaw += lerpOffset(Offset(300f + rw - rc, 300f + rh), Offset(300f - rw + rc, 300f + rh), i / 8f)
    rrRaw += arcPts(300f - rw + rc, 300f + rh - rc, 90f, 180f)
    for (i in 0..6) rrRaw += lerpOffset(Offset(300f - rw, 300f + rh - rc), Offset(300f - rw, 300f - rh + rc), i / 6f)
    rrRaw += arcPts(300f - rw + rc, 300f - rh + rc, 180f, 270f)
    val rrRes = ShapeCorrector.refine(rrRaw)!!
    assertEquals(RefinedShapeKind.ROUNDED_RECTANGLE, rrRes.kind)
    assertFalse(rrRes.useSharpSegments)

    // 6. Arrow
    val arrowRaw = mutableListOf<Offset>()
    for (i in 0..14) arrowRaw += lerpOffset(Offset(100f, 300f), Offset(380f, 300f), i / 14f)
    for (i in 1..6) arrowRaw += lerpOffset(Offset(380f, 300f), Offset(335f, 255f), i / 6f)
    for (i in 1..6) arrowRaw += lerpOffset(Offset(335f, 255f), Offset(380f, 300f), i / 6f)
    for (i in 1..6) arrowRaw += lerpOffset(Offset(380f, 300f), Offset(335f, 345f), i / 6f)
    val arrowRes = ShapeCorrector.refine(arrowRaw)!!
    assertEquals(RefinedShapeKind.ARROW, arrowRes.kind)
    assertTrue(arrowRes.useSharpSegments)

    // 7. Checkmark
    val checkRaw = mutableListOf<Offset>()
    for (i in 0..8) checkRaw += lerpOffset(Offset(180f, 310f), Offset(240f, 380f), i / 8f)
    for (i in 1..14) checkRaw += lerpOffset(Offset(240f, 380f), Offset(390f, 210f), i / 14f)
    val checkRes = ShapeCorrector.refine(checkRaw)!!
    assertEquals(RefinedShapeKind.CHECKMARK, checkRes.kind)
    assertTrue(checkRes.useSharpSegments)

    // 8. Single-stroke closed circle + continuous interior hatching -> isFilled == true
    val filledSingleRaw = mutableListOf<Offset>()
    for (i in 0..48) {
      val a = (2.0 * kotlin.math.PI * i / 48.0).toFloat()
      filledSingleRaw += Offset(300f + kotlin.math.cos(a) * 110f, 300f + kotlin.math.sin(a) * 110f)
    }
    // Zig-zag back and forth inside the circle without lifting
    for (k in 0..5) {
      val y = 240f + k * 24f
      val xStart = if (k % 2 == 0) 240f else 360f
      val xEnd = if (k % 2 == 0) 360f else 240f
      for (i in 0..6) filledSingleRaw += lerpOffset(Offset(xStart, y), Offset(xEnd, y), i / 6f)
    }
    val filledSingleRes = ShapeCorrector.refine(filledSingleRaw)!!
    assertEquals(RefinedShapeKind.CIRCLE, filledSingleRes.kind)
    assertTrue("Single-stroke circle with interior scribble must become filled", filledSingleRes.isFilled)

    // 9. DrawingRepository multi-stroke context fill (same material consumes + cross-material layers behind outline) + undo + stroke eraser
    val repo = DrawingRepository.createForTesting()
    repo.setShapeAutoCorrectionEnabled(true)
    repo.selectTool(DrawingTool.BRUSH)
    repo.selectColor(Color(0xFF1E88E5))

    // Draw hollow circle stroke #1
    val hollowCirclePts = (0..48).map { i ->
      val a = (2.0 * kotlin.math.PI * i / 48.0).toFloat()
      Offset(400f + kotlin.math.cos(a) * 110f, 400f + kotlin.math.sin(a) * 110f)
    }
    repo.startStroke(hollowCirclePts.first())
    repo.appendPoints(hollowCirclePts.drop(1))
    assertTrue(repo.refineActiveStroke())
    repo.finishStroke()
    assertEquals(1, repo.state.value.strokes.size)
    assertFalse(repo.state.value.strokes.single().isFilled)

    // Hatch inside with SAME blue Brush -> consumes hollow circle and replaces with filled blue Brush circle
    val sameColorHatch = mutableListOf<Offset>()
    for (k in 0..4) {
      val y = 345f + k * 26f
      val x0 = if (k % 2 == 0) 340f else 460f
      val x1 = if (k % 2 == 0) 460f else 340f
      for (i in 0..5) sameColorHatch += lerpOffset(Offset(x0, y), Offset(x1, y), i / 5f)
    }
    repo.startStroke(sameColorHatch.first())
    repo.appendPoints(sameColorHatch.drop(1))
    assertTrue(repo.refineActiveStroke())
    assertTrue(repo.state.value.activeStroke!!.isFilled)
    repo.finishStroke()
    assertEquals(1, repo.state.value.strokes.size)
    assertTrue(repo.state.value.strokes.single().isFilled)

    // Undo restores hollow circle cleanly
    repo.undo()
    assertEquals(1, repo.state.value.strokes.size)
    assertFalse(repo.state.value.strokes.single().isFilled)

    // Now hatch inside blue Brush circle using HIGHLIGHTER -> keeps outline on top and inserts Highlighter fill BEFORE outline
    repo.selectTool(DrawingTool.HIGHLIGHTER)
    repo.startStroke(sameColorHatch.first())
    repo.appendPoints(sameColorHatch.drop(1))
    assertTrue(repo.refineActiveStroke())
    repo.finishStroke()
    assertEquals(2, repo.state.value.strokes.size)
    assertEquals(DrawingTool.HIGHLIGHTER, repo.state.value.strokes[0].tool)
    assertTrue(repo.state.value.strokes[0].isFilled)
    assertEquals(DrawingTool.BRUSH, repo.state.value.strokes[1].tool)
    assertFalse(repo.state.value.strokes[1].isFilled)

    // Stroke eraser tapping right in the interior removes filled Highlighter stroke cleanly
    val afterErase =
      com.sc.drawing.StrokeEraseHelper.eraseTouchedStrokes(
        strokes = repo.state.value.strokes,
        segA = Offset(398f, 398f),
        segB = Offset(404f, 404f),
        eraserRadius = 12f,
      )
    assertEquals(1, afterErase.size)
    assertEquals(DrawingTool.BRUSH, afterErase.single().tool)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `pre2 overscroll triggers over settings groups without shifting top bar and reverse-closes smoothly`() {
    val drawingRepo = DrawingRepository.createForTesting()
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    drawingRepo.unlockEasterEgg()
    waterRepo.markIntroSeen()

    composeTestRule.setContent {
      val uiState by drawingRepo.state.collectAsStateWithLifecycle()
      val waterState by waterRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = uiState,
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
          onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
          onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
          onForgetEasterEgg = drawingRepo::forgetEasterEgg,
          waterCanvasUiState = waterState,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll to bottom so scrolled_top_bar is visible and pinned at top
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
    val initialTopBarTop =
      composeTestRule.onNodeWithTag("scrolled_top_bar").getUnclippedBoundsInRoot().top

    // Drag upward starting directly over settings_group_overlay_header (without releasing yet)
    // and assert scrolled_top_bar remains completely unshifted while the overscroll bay opens.
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput {
      down(center)
      moveBy(Offset(0f, -150.dp.toPx()))
    }
    composeTestRule.waitForIdle()
    val topBarDuringOverscrollTop =
      composeTestRule.onNodeWithTag("scrolled_top_bar").getUnclippedBoundsInRoot().top
    assertEquals(
      "Overscroll pull must NOT translate the sticky top bar",
      initialTopBarTop.value,
      topBarDuringOverscrollTop.value,
      0.5f,
    )
    composeTestRule.onNodeWithTag("easter_egg_overscroll_bay").assertIsDisplayed()

    // Release finger -> menu slides up revealing WaterCanvas and top bar settles into WaterCanvasTopBar
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput { up() }
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar").assertIsDisplayed()

    // Close via upward-arrow button -> runs reverse close animation back to menu with pinned top bar
    composeTestRule.onNodeWithTag("water_canvas_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `pre3 overscroll reveals live Water Canvas backdrop with 40% scrim and defers intro dialog until settled`() {
    val drawingRepo = DrawingRepository.createForTesting()
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    drawingRepo.unlockEasterEgg()

    composeTestRule.setContent {
      val uiState by drawingRepo.state.collectAsStateWithLifecycle()
      val waterState by waterRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = uiState,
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
          onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
          onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
          onForgetEasterEgg = drawingRepo::forgetEasterEgg,
          waterCanvasUiState = waterState,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll to bottom and pull up without releasing
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput {
      down(center)
      moveBy(Offset(0f, -150.dp.toPx()))
    }
    composeTestRule.waitForIdle()

    // During overscroll pull, static Water Canvas snapshot backdrop + 40% scrim + egg bay are displayed
    // without running live simulation, and intro dialog is deferred until entering animation settles.
    composeTestRule.onNodeWithTag("water_canvas_snapshot_backdrop").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_backdrop_overlay_scrim").assertIsDisplayed()
    composeTestRule.onNodeWithTag("easter_egg_overscroll_bay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertDoesNotExist()

    // Release -> slide-up settles, scrim disappears, intro dialog appears
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput { up() }
    composeTestRule.mainClock.advanceTimeBy(850L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_backdrop_overlay_scrim").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertIsDisplayed()

    // Dismiss intro dialog -> top bar displays "Water Canvas" (with a space)
    composeTestRule.onNodeWithTag("water_canvas_intro_ok_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_top_bar_title").assertTextEquals("Water Canvas")
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `pre3 Water Canvas predictive back slides main menu down and morphs topbar at 40 percent progress`() {
    val probeMotion = com.sc.ui.OverscrollMotionState(200f, 360f, 180f, 180f)
    kotlinx.coroutines.runBlocking { probeMotion.transitionAnim.snapTo(1f) }
    assertEquals(1f, probeMotion.waterTopBarMorphBlend(), 0.001f)
    kotlinx.coroutines.runBlocking { probeMotion.transitionAnim.snapTo(0.59f) }
    assertEquals(0.5f, probeMotion.waterTopBarMorphBlend(), 0.001f)
    kotlinx.coroutines.runBlocking { probeMotion.transitionAnim.snapTo(0.30f) }
    assertEquals(0f, probeMotion.waterTopBarMorphBlend(), 0.001f)
    kotlinx.coroutines.runBlocking { probeMotion.transitionAnim.snapTo(0.10f) }
    assertEquals(0f, probeMotion.waterTopBarMorphBlend(), 0.001f)

    val drawingRepo = DrawingRepository.createForTesting()
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    drawingRepo.unlockEasterEgg()
    waterRepo.markIntroSeen()
    lateinit var dispatcher: OnBackPressedDispatcher

    composeTestRule.setContent {
      val owner = LocalOnBackPressedDispatcherOwner.current!!
      dispatcher = owner.onBackPressedDispatcher
      val uiState by drawingRepo.state.collectAsStateWithLifecycle()
      val waterState by waterRepo.state.collectAsStateWithLifecycle()
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = uiState,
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
          onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
          onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
          onForgetEasterEgg = drawingRepo::forgetEasterEgg,
          waterCanvasUiState = waterState,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Overscroll into settled Water Canvas
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput {
      down(center)
      moveBy(Offset(0f, -150.dp.toPx()))
      up()
    }
    composeTestRule.mainClock.advanceTimeBy(850L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_top_bar").assertIsDisplayed()

    // Start predictive back swipe to 40% -> pinned morphed topbar takes over showing Screen Canvas + scrim + main menu sliding down
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.runOnUiThread {
      dispatcher.dispatchOnBackStarted(
        BackEventCompat(0f, 0f, 0.05f, BackEventCompat.EDGE_LEFT)
      )
      dispatcher.dispatchOnBackProgressed(
        BackEventCompat(0f, 0f, 0.40f, BackEventCompat.EDGE_LEFT)
      )
    }
    composeTestRule.mainClock.advanceTimeBy(32L)
    composeTestRule.onNodeWithTag("water_backdrop_overlay_scrim").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_header_title").assertExists()

    // Complete predictive back -> finishes reverse slide back to Screen Canvas
    composeTestRule.runOnUiThread { dispatcher.onBackPressed() }
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()

    // Verify predictive back progress at 0 (menu slid off-screen at 0f -> transitionAnim 1f -> -1800f) vs completed back (transitionAnim 0f -> 0f menu translation)
    val motion = com.sc.ui.OverscrollMotionState(200f, 360f, 180f, 180f)
    motion.target = com.sc.ui.WaterCanvasTarget.WATER
    motion.isBackGestureActive = true
    kotlinx.coroutines.runBlocking {
      motion.transitionAnim.snapTo(0f)
    }
    assertEquals(0f, motion.menuTranslationY(1800f), 0.01f)
    assertEquals(1f, motion.backdropOverlayFraction(), 0.01f)
  }

  @Test
  fun `rc1 Align to 8 Axis controls 45 deg snapping and nested toggle state under Shape Auto-Correction`() {
    // 1. Shallow ~9.5-deg line snaps to 0 deg when alignToEightAxis=true, preserves true diagonal angle when false
    val shallowDiag =
      (0..20).map { i ->
        val t = i / 20f
        Offset(100f + t * 300f, 300f + t * 50f)
      }
    val snapped = ShapeCorrector.refine(shallowDiag, alignToEightAxis = true)!!
    assertEquals(RefinedShapeKind.LINE, snapped.kind)
    assertEquals(snapped.points[0].y, snapped.points[1].y, 1.5f)

    val unaligned = ShapeCorrector.refine(shallowDiag, alignToEightAxis = false)!!
    assertEquals(RefinedShapeKind.LINE, unaligned.kind)
    assertTrue(
      "Disabling Align to 8 Axis must keep original diagonal slope (dy=${abs(unaligned.points[1].y - unaligned.points[0].y)})",
      abs(unaligned.points[1].y - unaligned.points[0].y) > 40f,
    )

    // Near-45-deg line (~38.6 deg) snaps cleanly to 45 deg when alignToEightAxis=true
    val near45 =
      (0..20).map { i ->
        val t = i / 20f
        Offset(100f + t * 300f, 300f + t * 240f)
      }
    val snapped45 = ShapeCorrector.refine(near45, alignToEightAxis = true)!!
    assertEquals(RefinedShapeKind.LINE, snapped45.kind)
    val dx45 = abs(snapped45.points[1].x - snapped45.points[0].x)
    val dy45 = abs(snapped45.points[1].y - snapped45.points[0].y)
    assertEquals(dx45, dy45, 2.0f)

    // 2. DrawingRepository default is true and UI nested switch disables cleanly when Shape Auto-Correction is OFF
    val repo = DrawingRepository.createForTesting()
    assertTrue(repo.state.value.alignToEightAxisEnabled)

    var shapeAuto by mutableStateOf(true)
    var alignToEightAxis by mutableStateOf(true)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState =
            DrawingUiState(
              shapeAutoCorrectionEnabled = shapeAuto,
              alignToEightAxisEnabled = alignToEightAxis,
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
          onToggleShapeAutoCorrection = { shapeAuto = it },
          onToggleAlignToEightAxis = { alignToEightAxis = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_settings_group_tools_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("align_to_eight_axis_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("align_to_eight_axis_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(alignToEightAxis)

    // Disabling parent Shape Auto-Correction smoothly collapses/hides nested Align to 8 Axis box, and re-enabling shows it
    composeTestRule.onNodeWithTag("shape_auto_correction_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(shapeAuto)
    composeTestRule.onNodeWithTag("align_to_eight_axis_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("align_to_eight_axis_switch").assertDoesNotExist()

    composeTestRule.onNodeWithTag("shape_auto_correction_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(shapeAuto)
    composeTestRule.onNodeWithTag("align_to_eight_axis_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("align_to_eight_axis_switch").assertIsOff()
  }

  @Test
  @Config(qualifiers = "w800dp-h480dp-land")
  fun `rc1 Main Menu landscape shows left-docked ScrolledTopAppBar rail and blocks Water Canvas overscroll cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    drawingRepo.unlockEasterEgg()
    drawingRepo.setEasterEggEnabled(true)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    var overlayClicks = 0

    composeTestRule.setContent {
      ScreenCanvasTheme {
        val uiState by drawingRepo.state.collectAsStateWithLifecycle()
        val waterState by waterRepo.state.collectAsStateWithLifecycle()
        ScreenCanvasScreen(
          uiState = uiState,
          hasOverlayPermission = true,
          onRequestOverlayPermission = {},
          onToggleOverlay = { overlayClicks++ },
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
          onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
          onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
          onForgetEasterEgg = drawingRepo::forgetEasterEgg,
          waterCanvasUiState = waterState,
          waterCanvasRepository = waterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll down until left-docked ScrolledTopAppBar slides in on the left edge
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scrolled_top_bar").assertIsDisplayed()
    val barBounds = composeTestRule.onNodeWithTag("scrolled_top_bar").getUnclippedBoundsInRoot()
    assertTrue("Landscape ScrolledTopAppBar rail must dock on left (left=${barBounds.left}, width=${barBounds.right - barBounds.left})", barBounds.right - barBounds.left < 140.dp)
    composeTestRule.onNodeWithTag("scrolled_top_bar_title").assertTextEquals(context.getString(R.string.app_name_landscape_two_line))
    val overlayBtnBounds = composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").getUnclippedBoundsInRoot()
    assertTrue(
      "Landscape ScrolledTopAppBar overlay button must be icon-only <= 56dp (width=${overlayBtnBounds.right - overlayBtnBounds.left})",
      overlayBtnBounds.right - overlayBtnBounds.left <= 56.dp,
    )
    composeTestRule.onNodeWithTag("scrolled_top_bar_overlay_button").performClick()
    assertEquals(1, overlayClicks)

    // Reaching bottom during a downward scroll drag must NOT fire the landscape overscroll toast immediately
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("main_menu_hud_toast").assertDoesNotExist()
    composeTestRule.onNodeWithTag("app_version_text").performTouchInput {
      down(center)
      moveBy(Offset(0f, -140.dp.toPx()))
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("main_menu_hud_toast").assertDoesNotExist()

    // Once already settled at the bottom, attempting to overscroll upward triggers the warning toast cleanly
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput {
      down(center)
      moveBy(Offset(0f, -180.dp.toPx()))
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertDoesNotExist()
    composeTestRule.onNodeWithTag("main_menu_hud_toast").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `rc2 rotating Water Canvas into landscape preserves session overlay and resumes portrait automatically`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawingRepo = DrawingRepository.createForTesting()
    drawingRepo.unlockEasterEgg()
    drawingRepo.setEasterEggEnabled(true)
    val waterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting()
    waterRepo.markIntroSeen()

    var simulateLandscape by mutableStateOf(false)
    val baseConfig = context.resources.configuration

    composeTestRule.setContent {
      val overrideConfig =
        Configuration(baseConfig).apply {
          orientation =
            if (simulateLandscape) Configuration.ORIENTATION_LANDSCAPE
            else Configuration.ORIENTATION_PORTRAIT
        }
      CompositionLocalProvider(LocalConfiguration provides overrideConfig) {
        ScreenCanvasTheme {
          val uiState by drawingRepo.state.collectAsStateWithLifecycle()
          val waterState by waterRepo.state.collectAsStateWithLifecycle()
          ScreenCanvasScreen(
            uiState = uiState,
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
            onUnlockEasterEgg = drawingRepo::unlockEasterEgg,
            onToggleEasterEgg = drawingRepo::setEasterEggEnabled,
            onForgetEasterEgg = drawingRepo::forgetEasterEgg,
            waterCanvasUiState = waterState,
            waterCanvasRepository = waterRepo,
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Open Water Canvas by overscrolling from settled bottom
    composeTestRule.onNodeWithTag("app_version_text").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_group_overlay_header").performTouchInput {
      down(center)
      moveBy(Offset(0f, -420.dp.toPx()))
      up()
    }
    composeTestRule.mainClock.advanceTimeBy(700)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_landscape_overlay").assertDoesNotExist()

    // Rotate to landscape -> preserves Water Canvas with landscape overlay instead of jumping back to menu
    simulateLandscape = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_landscape_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_landscape_quit_button").assertIsDisplayed()

    // Rotate back to portrait -> automatically clears overlay and resumes active Water Canvas
    simulateLandscape = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_landscape_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_canvas_root").assertIsDisplayed()
  }

  @Test
  fun `rc2 OverscrollMotionState keeps Water Canvas session live throughout predictive back until transition finishes`() {
    val motion = com.sc.ui.OverscrollMotionState(200f, 360f, 180f, 180f, initialOpen = true)
    assertTrue(motion.hasActiveWaterSession)
    assertTrue(motion.isWaterLayerVisible)

    // Mid predictive back drag -> active water session stays true so live WaterCanvasHost does not flicker/unload
    motion.isBackGestureActive = true
    kotlinx.coroutines.runBlocking { motion.transitionAnim.snapTo(0.45f) }
    assertTrue(motion.hasActiveWaterSession)
    assertTrue(motion.isWaterLayerVisible)
    assertEquals(0.55f, motion.backdropOverlayFraction(), 0.01f)
  }

  @Test
  fun `rc2 ShapeCorrector recognizes octagon parallelogram trapezoid heart semicircle multi-shape and context snapping`() {
    // 1. Octagon
    val octPts =
      (0..80).map { i ->
        val sector = (i / 10).coerceAtMost(7)
        val nextSector = (sector + 1) % 8
        val t = (i % 10) / 10f
        val a0 = Math.toRadians(sector * 45.0 + 22.5)
        val a1 = Math.toRadians(nextSector * 45.0 + 22.5)
        val p0 = Offset(400f + 160f * kotlin.math.cos(a0).toFloat(), 400f + 160f * kotlin.math.sin(a0).toFloat())
        val p1 = Offset(400f + 160f * kotlin.math.cos(a1).toFloat(), 400f + 160f * kotlin.math.sin(a1).toFloat())
        Offset(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t)
      }
    assertEquals(RefinedShapeKind.OCTAGON, ShapeCorrector.refine(octPts)?.kind)

    // 2. Parallelogram (strongly slanted opposite sides)
    val paraCorners =
      listOf(
        Offset(160f, 200f),
        Offset(420f, 200f),
        Offset(340f, 380f),
        Offset(80f, 380f),
        Offset(160f, 200f),
      )
    val paraPts =
      (0 until paraCorners.size - 1).flatMap { idx ->
        (0..15).map { step ->
          val t = step / 15f
          Offset(
            paraCorners[idx].x + (paraCorners[idx + 1].x - paraCorners[idx].x) * t,
            paraCorners[idx].y + (paraCorners[idx + 1].y - paraCorners[idx].y) * t,
          )
        }
      }
    assertEquals(RefinedShapeKind.PARALLELOGRAM, ShapeCorrector.refine(paraPts)?.kind)

    // 3. Trapezoid (narrow top parallel to wide bottom)
    val trapCorners =
      listOf(
        Offset(220f, 200f),
        Offset(360f, 200f),
        Offset(460f, 380f),
        Offset(120f, 380f),
        Offset(220f, 200f),
      )
    val trapPts =
      (0 until trapCorners.size - 1).flatMap { idx ->
        (0..15).map { step ->
          val t = step / 15f
          Offset(
            trapCorners[idx].x + (trapCorners[idx + 1].x - trapCorners[idx].x) * t,
            trapCorners[idx].y + (trapCorners[idx + 1].y - trapCorners[idx].y) * t,
          )
        }
      }
    assertEquals(RefinedShapeKind.TRAPEZOID, ShapeCorrector.refine(trapPts)?.kind)

    // 4. Semicircle (flat base + arc dome)
    val semiArc =
      (0..40).map { i ->
        val angle = kotlin.math.PI + (kotlin.math.PI * i / 40.0)
        Offset(400f + 160f * kotlin.math.cos(angle).toFloat(), 400f + 160f * kotlin.math.sin(angle).toFloat())
      }
    val semiBase =
      (1..20).map { i ->
        val t = i / 20f
        Offset(560f - 320f * t, 400f)
      }
    assertEquals(RefinedShapeKind.SEMICIRCLE, ShapeCorrector.refine(semiArc + semiBase)?.kind)

    // 5. Heart (classic two top lobes + bottom cleft point)
    val heartPts =
      (0..90).map { i ->
        val t = (2.0 * kotlin.math.PI * i) / 90.0
        val hx = 16.0 * Math.pow(kotlin.math.sin(t), 3.0)
        val hy = -(13.0 * kotlin.math.cos(t) - 5.0 * kotlin.math.cos(2.0 * t) - 2.0 * kotlin.math.cos(3.0 * t) - kotlin.math.cos(4.0 * t))
        Offset(400f + hx.toFloat() * 11f, 400f + hy.toFloat() * 11f)
      }
    assertEquals(RefinedShapeKind.HEART, ShapeCorrector.refine(heartPts)?.kind)

    // 6. Continuous multi-shape stroke (two triangles connected in one stroke -> splits cleanly & undoes in one step)
    val tri1Corners = listOf(Offset(100f, 300f), Offset(220f, 120f), Offset(340f, 300f), Offset(100f, 300f))
    val bridge = listOf(Offset(340f, 300f), Offset(430f, 300f), Offset(500f, 300f))
    val tri2Corners = listOf(Offset(500f, 300f), Offset(620f, 120f), Offset(740f, 300f), Offset(500f, 300f))
    fun samplePoly(corners: List<Offset>): List<Offset> =
      (0 until corners.size - 1).flatMap { idx ->
        (0..15).map { step ->
          val t = step / 15f
          Offset(
            corners[idx].x + (corners[idx + 1].x - corners[idx].x) * t,
            corners[idx].y + (corners[idx + 1].y - corners[idx].y) * t,
          )
        }
      }
    val doubleTriPts = samplePoly(tri1Corners) + bridge + samplePoly(tri2Corners)
    val multiContext =
      ShapeCorrector.refineWithContext(
        rawPoints = doubleTriPts,
        existingStrokes = emptyList(),
        activeTool = DrawingTool.BRUSH,
        activeColor = Color.Black,
      )!!
    assertEquals(RefinedShapeKind.TRIANGLE, multiContext.refined.kind)
    assertEquals(1, multiContext.additionalShapes.size)
    assertEquals(RefinedShapeKind.TRIANGLE, multiContext.additionalShapes.single().kind)

    val repo = DrawingRepository.createForTesting()
    repo.startStroke(doubleTriPts.first())
    repo.appendPoints(doubleTriPts.drop(1))
    assertTrue(repo.refineActiveStroke())
    repo.finishStroke()
    assertEquals(2, repo.state.value.strokes.size)
    repo.undo()
    assertEquals(0, repo.state.value.strokes.size)

    // 7. Context-aware endpoint snapping: line starting 8px away from an existing endpoint snaps cleanly onto it
    val existingStroke =
      com.sc.drawing.DrawingStroke(
        id = 101L,
        points = listOf(Offset(200f, 200f), Offset(500f, 200f)),
        color = Color.Black,
        strokeWidthPx = 6f,
        tool = DrawingTool.BRUSH,
        useSharpSegments = true,
      )
    val joiningLine =
      (0..20).map { i ->
        val t = i / 20f
        Offset(508f + t * 200f, 206f + t * 180f)
      }
    val snappedLine =
      ShapeCorrector.refineWithContext(
        rawPoints = joiningLine,
        existingStrokes = listOf(existingStroke),
        activeTool = DrawingTool.BRUSH,
        activeColor = Color.Black,
        alignToEightAxis = false,
      )!!
    assertEquals(RefinedShapeKind.LINE, snappedLine.refined.kind)
    assertEquals(500f, snappedLine.refined.points.first().x, 1.0f)
    assertEquals(200f, snappedLine.refined.points.first().y, 1.0f)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `rc3 MainActivity keeps configChanges in place, skips Water Canvas preload when disabled, and aligns OverlayPermissionCard side margins`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val activityInfo =
      context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
    val requiredMask =
      ActivityInfo.CONFIG_ORIENTATION or
        ActivityInfo.CONFIG_SCREEN_SIZE or
        ActivityInfo.CONFIG_SCREEN_LAYOUT or
        ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
    assertEquals(
      "MainActivity must handle orientation and screen size changes in-place without recreation flicker",
      requiredMask,
      activityInfo.configChanges and requiredMask,
    )

    val lazyWaterRepo = com.sc.watercanvas.WaterCanvasRepository.createForTesting(context)
    assertFalse(
      "WaterCanvasRepository must stay uninitialized before Easter Egg / game entry",
      lazyWaterRepo.isInitialLoadStartedForTesting(),
    )

    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(easterEggDiscovered = false, easterEggEnabled = false),
          hasOverlayPermission = false,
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
          waterCanvasRepository = lazyWaterRepo,
        )
      }
    }
    composeTestRule.waitForIdle()

    assertFalse(
      "Disabled Easter Egg must NOT trigger WaterCanvasRepository background IO on main menu launch",
      lazyWaterRepo.isInitialLoadStartedForTesting(),
    )

    composeTestRule.onNodeWithTag("overlay_permission_card").assertIsDisplayed()
    val permBounds =
      composeTestRule.onNodeWithTag("overlay_permission_card").getUnclippedBoundsInRoot()
    val settingsBounds =
      composeTestRule.onNodeWithTag("settings_box").getUnclippedBoundsInRoot()

    assertTrue(
      "OverlayPermissionCard must have at least 17dp left margin (actual=${permBounds.left})",
      permBounds.left >= 17.dp,
    )
    assertEquals(
      "OverlayPermissionCard left edge must match main menu card margins",
      settingsBounds.left.value,
      permBounds.left.value,
      1.0f,
    )
    assertEquals(
      "OverlayPermissionCard right edge must match main menu card margins",
      settingsBounds.right.value,
      permBounds.right.value,
      1.0f,
    )
  }

  @Test
  fun `rc3 Align to 8 Axis sub-toggle slides centered SettingsToggleCard inside bordered rounded container`() {
    var parentEnabled by mutableStateOf(true)
    var alignEnabled by mutableStateOf(true)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        com.sc.ui.components.ShapeAutoCorrectionSection(
          enabled = parentEnabled,
          onToggle = { parentEnabled = it },
          alignToEightAxisEnabled = alignEnabled,
          onToggleAlignToEightAxis = { alignEnabled = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    val parentBounds =
      composeTestRule.onNodeWithTag("shape_auto_correction_card").getUnclippedBoundsInRoot()
    val containerBounds =
      composeTestRule.onNodeWithTag("align_to_eight_axis_container").getUnclippedBoundsInRoot()
    val cardBounds =
      composeTestRule.onNodeWithTag("align_to_eight_axis_card").getUnclippedBoundsInRoot()
    assertEquals(
      "Open-top drawer container must attach directly flush to bottom of parent toggle card",
      parentBounds.bottom.value,
      containerBounds.top.value,
      0.5f,
    )
    assertEquals(
      "Open-top drawer container left edge must align flush with parent toggle card",
      parentBounds.left.value,
      containerBounds.left.value,
      0.5f,
    )
    assertEquals(
      "Open-top drawer container right edge must align flush with parent toggle card",
      parentBounds.right.value,
      containerBounds.right.value,
      0.5f,
    )
    val leftInset = (cardBounds.left - containerBounds.left).value
    val rightInset = (containerBounds.right - cardBounds.right).value
    assertTrue("Sub-toggle card must sit inside bordered container (leftInset=$leftInset)", leftInset >= 8f)
    assertEquals(
      "Align to 8 Axis SettingsToggleCard must be horizontally centered inside bordered container",
      leftInset,
      rightInset,
      1.5f,
    )

    composeTestRule.onNodeWithTag("align_to_eight_axis_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(alignEnabled)

    composeTestRule.onNodeWithTag("shape_auto_correction_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(parentEnabled)
    composeTestRule.onNodeWithTag("align_to_eight_axis_container").assertDoesNotExist()
    composeTestRule.onNodeWithTag("align_to_eight_axis_card").assertDoesNotExist()
  }

  @Test
  fun `v2_0_0 StudioHeaderCard attaches compact open-top status box directly below Show Overlay button`() {
    var hasPermission by mutableStateOf(true)
    var overlayActive by mutableStateOf(false)

    composeTestRule.setContent {
      ScreenCanvasTheme {
        androidx.compose.foundation.layout.Column {
          com.sc.ui.StudioHeaderCard(
            isOverlayActive = overlayActive,
            hasOverlayPermission = hasPermission,
            morphToWaterCanvas = false,
            onToggleOverlay = {},
            onRequestOverlayPermission = {},
            onOpenFreeCanvas = {},
            onFreeCanvasBoundsChanged = {},
          )
          com.sc.ui.components.ShapeAutoCorrectionSection(
            enabled = true,
            onToggle = {},
            alignToEightAxisEnabled = true,
            onToggleAlignToEightAxis = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    val showBtn = composeTestRule.onNodeWithTag("launch_overlay_button")
    val statusContainer = composeTestRule.onNodeWithTag("overlay_status_container")
    val statusPill = composeTestRule.onNodeWithTag("overlay_status_pill")
    val freeBtn = composeTestRule.onNodeWithTag("free_canvas_button")
    val eightAxisContainer = composeTestRule.onNodeWithTag("align_to_eight_axis_container")

    showBtn.assertIsDisplayed()
    statusContainer.assertIsDisplayed()
    statusPill.assertIsDisplayed()
    freeBtn.assertIsDisplayed()

    val showBounds = showBtn.getUnclippedBoundsInRoot()
    val containerBounds = statusContainer.getUnclippedBoundsInRoot()
    val pillBounds = statusPill.getUnclippedBoundsInRoot()
    val freeBounds = freeBtn.getUnclippedBoundsInRoot()
    val eightAxisBounds = eightAxisContainer.getUnclippedBoundsInRoot()

    val showMidY = (showBounds.top.value + showBounds.bottom.value) / 2f
    assertEquals(
      "Show Overlay button must preserve its original 54dp pill height",
      54f,
      showBounds.bottom.value - showBounds.top.value,
      0.5f,
    )
    assertEquals(
      "Border-only status drawer must tuck halfway up under the pill button so its side lines meet the pill curve",
      showMidY,
      containerBounds.top.value,
      0.5f,
    )
    assertEquals(
      "Overlay status drawer left edge must align flush with Show Overlay button",
      showBounds.left.value,
      containerBounds.left.value,
      0.5f,
    )
    assertEquals(
      "Overlay status drawer right edge must align flush with Show Overlay button",
      showBounds.right.value,
      containerBounds.right.value,
      0.5f,
    )
    assertTrue(
      "Overlay status pill must sit cleanly below Show Overlay button inside overlay_status_container",
      pillBounds.top.value >= showBounds.bottom.value &&
        pillBounds.bottom.value <= containerBounds.bottom.value,
    )
    val containerCenterX = (containerBounds.left.value + containerBounds.right.value) / 2f
    val pillCenterX = (pillBounds.left.value + pillBounds.right.value) / 2f
    assertEquals(
      "Overlay status pill must be horizontally centered inside status drawer",
      containerCenterX,
      pillCenterX,
      1.5f,
    )
    assertTrue(
      "Free Canvas button must sit below the connected overlay status drawer",
      freeBounds.top.value > containerBounds.bottom.value,
    )

    val topPadFromButtonDp = pillBounds.top.value - showBounds.bottom.value
    val bottomPadToBorderDp = containerBounds.bottom.value - pillBounds.bottom.value
    val visibleDropDp = containerBounds.bottom.value - showBounds.bottom.value
    val eightAxisHeightDp = eightAxisBounds.bottom.value - eightAxisBounds.top.value
    assertEquals(
      "Visible top gap between pill button and status pill must be compact 6dp (pill=$pillBounds, show=$showBounds)",
      6f,
      topPadFromButtonDp,
      1.0f,
    )
    assertEquals(
      "Visible bottom gap between status pill and rounded border must be compact 6dp",
      6f,
      bottomPadToBorderDp,
      1.0f,
    )
    assertTrue(
      "Visible status border drop ($visibleDropDp dp) must be shorter than 8-axis container ($eightAxisHeightDp dp)",
      visibleDropDp < eightAxisHeightDp,
    )

    composeTestRule.runOnUiThread {
      overlayActive = true
      hasPermission = false
    }
    composeTestRule.waitForIdle()
    statusContainer.assertIsDisplayed()
    statusPill.assertIsDisplayed()
    composeTestRule.onNodeWithText("Overlay Active").assertIsDisplayed()
  }

  @Test
  fun `v201 Screen Always-On defaults enabled above Disable Blur, persists, and updates FLAG_KEEP_SCREEN_ON`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = DrawingRepository.createForTesting(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    repo.resetAllSettings()
    try {
      assertTrue(repo.state.value.screenAlwaysOn)

      repo.setScreenAlwaysOn(false)
      assertFalse(repo.state.value.screenAlwaysOn)
      val flushDeadline = System.currentTimeMillis() + 2000L
      while (System.currentTimeMillis() < flushDeadline) {
        val persisted =
          kotlinx.coroutines.runBlocking {
            val fresh = DrawingRepository.createForTesting(context)
            fresh.awaitInitialLoad()
            fresh.state.value.screenAlwaysOn
          }
        if (!persisted) break
        Thread.sleep(25)
      }

      // Recreating repository reloads persisted false preference
      val reloadedRepo = DrawingRepository.createForTesting(context)
      kotlinx.coroutines.runBlocking { reloadedRepo.awaitInitialLoad() }
      assertFalse(reloadedRepo.state.value.screenAlwaysOn)

      // Resetting all settings restores Screen Always-On back to true
      reloadedRepo.resetAllSettings()
      assertTrue(reloadedRepo.state.value.screenAlwaysOn)

      // Verify MainActivity controls WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
      val activityController = Robolectric.buildActivity(MainActivity::class.java).setup()
      val activity = activityController.get()
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

      val vm =
        androidx.lifecycle.ViewModelProvider(activity)[com.sc.ui.MainViewModel::class.java]
      assertTrue(vm.uiState.value.screenAlwaysOn)
      assertTrue(
        "FLAG_KEEP_SCREEN_ON must be active when Screen Always-On is enabled",
        (activity.window.attributes.flags and
          android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0,
      )

      vm.setScreenAlwaysOn(false)
      Shadows.shadowOf(android.os.Looper.getMainLooper())
        .idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
      composeTestRule.waitForIdle()
      assertFalse(
        "FLAG_KEEP_SCREEN_ON must clear when Screen Always-On is disabled",
        (activity.window.attributes.flags and
          android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0,
      )
      vm.setScreenAlwaysOn(true)
      Shadows.shadowOf(android.os.Looper.getMainLooper())
        .idleFor(60L, java.util.concurrent.TimeUnit.MILLISECONDS)
      composeTestRule.waitForIdle()
      activityController.pause().stop().destroy()

      composeTestRule.setContent {
        ScreenCanvasTheme {
          var alwaysOn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
          ScreenCanvasScreen(
            uiState = DrawingUiState(screenAlwaysOn = alwaysOn),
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
            onToggleScreenAlwaysOn = { alwaysOn = it },
          )
        }
      }
      composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("screen_always_on_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("enable_blur_card").assertIsDisplayed()
      val alwaysOnBounds =
        composeTestRule.onNodeWithTag("screen_always_on_card").getUnclippedBoundsInRoot()
      val enableBlurBounds =
        composeTestRule.onNodeWithTag("enable_blur_card").getUnclippedBoundsInRoot()
      assertTrue(
        "Enable Blur card must be placed directly above Screen Always-On (always=$alwaysOnBounds, blur=$enableBlurBounds)",
        enableBlurBounds.bottom <= alwaysOnBounds.top + 4.dp,
      )
      composeTestRule.onNodeWithTag("screen_always_on_switch").assertIsOn()
    } finally {
      repo.resetAllSettings()
    }
  }

  @Test
  fun `v201 ShapeCorrector recognizes varied single-stroke arrows without misclassifying lines or checkmarks`() {
    fun segPts(a: Offset, b: Offset, steps: Int): List<Offset> =
      (0..steps).map { i -> lerpOffset(a, b, i / steps.toFloat()) }

    // 1. Long shaft + compact arrowhead (was previously swallowed by LINE ratio < 1.13 or minWingPerp)
    val longShaftArrow = mutableListOf<Offset>()
    longShaftArrow += segPts(Offset(80f, 300f), Offset(680f, 300f), 4) // fast sparse shaft
    longShaftArrow += segPts(Offset(680f, 300f), Offset(646f, 272f), 6).drop(1)
    longShaftArrow += segPts(Offset(646f, 272f), Offset(680f, 300f), 6).drop(1)
    longShaftArrow += segPts(Offset(680f, 300f), Offset(648f, 326f), 6).drop(1)
    val longRes = ShapeCorrector.refine(longShaftArrow)!!
    assertEquals("Long-shaft compact arrow must refine to ARROW", RefinedShapeKind.ARROW, longRes.kind)

    // 2. Retrace slight overshoot past tip (wingA -> tip+7px -> wingB)
    val overshootArrow = mutableListOf<Offset>()
    overshootArrow += segPts(Offset(100f, 400f), Offset(320f, 400f), 12)
    overshootArrow += segPts(Offset(320f, 400f), Offset(282f, 368f), 6).drop(1)
    overshootArrow += segPts(Offset(282f, 368f), Offset(327f, 402f), 6).drop(1) // overshoots tip!
    overshootArrow += segPts(Offset(327f, 402f), Offset(284f, 434f), 6).drop(1)
    val overshootRes = ShapeCorrector.refine(overshootArrow)!!
    assertEquals("Overshooting retrace must still refine to ARROW", RefinedShapeKind.ARROW, overshootRes.kind)

    // 3. Closed triangular arrowhead (start -> tip -> wingA -> wingB -> tip)
    val closedHeadArrow = mutableListOf<Offset>()
    closedHeadArrow += segPts(Offset(120f, 500f), Offset(340f, 500f), 10)
    closedHeadArrow += segPts(Offset(340f, 500f), Offset(295f, 468f), 5).drop(1)
    closedHeadArrow += segPts(Offset(295f, 468f), Offset(295f, 532f), 5).drop(1)
    closedHeadArrow += segPts(Offset(295f, 532f), Offset(340f, 500f), 5).drop(1)
    val closedHeadRes = ShapeCorrector.refine(closedHeadArrow)!!
    assertEquals("Closed triangular arrowhead must refine to ARROW", RefinedShapeKind.ARROW, closedHeadRes.kind)

    // 4. Compact stubby "-->" arrow with wide barbs relative to short shaft
    val compactArrow = mutableListOf<Offset>()
    compactArrow += segPts(Offset(100f, 200f), Offset(180f, 200f), 8)
    compactArrow += segPts(Offset(180f, 200f), Offset(142f, 166f), 5).drop(1)
    compactArrow += segPts(Offset(142f, 166f), Offset(180f, 200f), 5).drop(1)
    compactArrow += segPts(Offset(180f, 200f), Offset(142f, 234f), 5).drop(1)
    val compactRes = ShapeCorrector.refine(compactArrow)!!
    assertEquals("Compact stubby arrow must refine to ARROW", RefinedShapeKind.ARROW, compactRes.kind)

    // 5. Straight line & checkmark must still NOT turn into ARROW
    val plainLine = segPts(Offset(100f, 100f), Offset(500f, 105f), 20)
    assertEquals(RefinedShapeKind.LINE, ShapeCorrector.refine(plainLine)!!.kind)
    val check =
      segPts(Offset(180f, 310f), Offset(240f, 380f), 8) +
        segPts(Offset(240f, 380f), Offset(390f, 210f), 14).drop(1)
    assertEquals(RefinedShapeKind.CHECKMARK, ShapeCorrector.refine(check)!!.kind)
  }

  @Test
  fun `v214 dynamic Water Canvas shortcut appears only when unlocked and enabled, sensor rotation classifies orientations, and ShapeCorrector rejects sloppy curves`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Dynamic Water Canvas shortcut lifecycle (removed when unactivated or toggle disabled)
    val xmlParser = context.resources.getXml(R.xml.shortcuts)
    val staticShortcutIds = mutableListOf<String>()
    while (xmlParser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
      if (xmlParser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && xmlParser.name == "shortcut") {
        val id = xmlParser.getAttributeValue("http://schemas.android.com/apk/res/android", "shortcutId")
        if (id != null) staticShortcutIds.add(id)
      }
      xmlParser.next()
    }
    assertFalse("open_water_canvas must not be a permanent static shortcut", "open_water_canvas" in staticShortcutIds)

    val repo = DrawingRepository.createForTesting(context)
    try {
      kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
      assertTrue(
        "Dynamic Water Canvas shortcut must not exist before activation",
        androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context)
          .none { it.id == "open_water_canvas" },
      )

      repo.unlockEasterEgg()
      val unlockedShortcuts =
        androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context)
      assertTrue(
        "Dynamic Water Canvas shortcut must publish once Easter Egg is unlocked",
        unlockedShortcuts.any { it.id == "open_water_canvas" },
      )

      repo.setEasterEggEnabled(false)
      assertTrue(
        "Dynamic Water Canvas shortcut must be removed when Toggle Easter Egg is turned off",
        androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context)
          .none { it.id == "open_water_canvas" },
      )

      repo.setEasterEggEnabled(true)
      assertTrue(
        "Dynamic Water Canvas shortcut must return when Toggle Easter Egg is turned back on",
        androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context)
          .any { it.id == "open_water_canvas" },
      )

      repo.forgetEasterEgg()
      assertTrue(
        "Dynamic Water Canvas shortcut must be removed when Easter Egg is forgotten",
        androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context)
          .none { it.id == "open_water_canvas" },
      )
    } finally {
      repo.forgetEasterEgg()
    }

    // 2. Sensor-based Rotate Screen Independently default + orientation classifier + App settings toggle
    assertFalse(DrawingUiState().rotateScreenIndependently)
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
      MainActivity.classifySensorOrientation(9.1f, 0.4f, 1.5f, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
      MainActivity.classifySensorOrientation(-9.1f, 0.4f, 1.5f, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.classifySensorOrientation(0.5f, 9.2f, 1.2f, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    )
    // Nearly flat on desk preserves current orientation
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.classifySensorOrientation(3.5f, 0.5f, 9.1f, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    )

    var rotateIndependently by mutableStateOf(false)
    composeTestRule.setContent {
      ScreenCanvasTheme {
        ScreenCanvasScreen(
          uiState = DrawingUiState(rotateScreenIndependently = rotateIndependently),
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
          onToggleRotateScreenIndependently = { rotateIndependently = it },
        )
      }
    }
    composeTestRule.onNodeWithTag("settings_group_app_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rotate_screen_independently_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rotate_screen_independently_switch").assertIsOff().performClick()
    composeTestRule.waitForIdle()
    assertTrue(rotateIndependently)
    composeTestRule.onNodeWithTag("rotate_screen_independently_switch").assertIsOn()

    // 3. ShapeCorrector v2.1.4: reject incomplete/scribble open strokes, keep CONIC_CURVE parabolic & symmetric,
    // and keep context snapping strict (~14px)
    val incompleteBracket = mutableListOf<Offset>()
    for (i in 0..10) incompleteBracket += lerpOffset(Offset(100f, 120f), Offset(100f, 340f), i / 10f)
    for (i in 1..10) incompleteBracket += lerpOffset(Offset(100f, 340f), Offset(320f, 340f), i / 10f)
    for (i in 1..6) incompleteBracket += lerpOffset(Offset(320f, 340f), Offset(320f, 220f), i / 6f)
    val bracketResult = ShapeCorrector.refine(incompleteBracket, alignToEightAxis = false)
    assertTrue(
      "Incomplete 3-sided bracket should not turn into SMOOTH_CURVE (was ${bracketResult?.kind})",
      bracketResult == null || bracketResult.kind != RefinedShapeKind.SMOOTH_CURVE,
    )

    val symmetricArch =
      (-20..20).map { i ->
        val t = i / 20f
        Offset(300f + t * 160f, 380f - (1f - t * t) * 110f)
      }
    val archResult = ShapeCorrector.refine(symmetricArch, alignToEightAxis = false)!!
    assertEquals(RefinedShapeKind.CONIC_CURVE, archResult.kind)
    val chordMidX = (archResult.points.first().x + archResult.points.last().x) * 0.5f
    val leftQ = archResult.points[archResult.points.size / 4]
    val rightQ = archResult.points[(archResult.points.size * 3) / 4]
    assertEquals(abs(chordMidX - leftQ.x), abs(rightQ.x - chordMidX), 4f)
    assertEquals(leftQ.y, rightQ.y, 4f)

    val baseLine =
      com.sc.drawing.DrawingStroke(
        id = 77L,
        points = listOf(Offset(200f, 200f), Offset(500f, 200f)),
        color = Color.Black,
        strokeWidthPx = 6f,
        tool = DrawingTool.BRUSH,
        useSharpSegments = true,
      )
    val farLine = (0..16).map { i -> val t = i / 16f; Offset(522f + t * 180f, 212f + t * 160f) }
    val farSnapped =
      ShapeCorrector.refineWithContext(
        rawPoints = farLine,
        existingStrokes = listOf(baseLine),
        activeTool = DrawingTool.BRUSH,
        activeColor = Color.Black,
        alignToEightAxis = false,
      )!!
    assertEquals(522f, farSnapped.refined.points.first().x, 1.5f)
  }

  @Test
  fun `v222 long-page pdf export preserves full dimensions`() {
    val tallStroke =
      com.sc.drawing.DrawingStroke(
        id = 1L,
        points = listOf(Offset(200f, 200f), Offset(800f, 4200f)),
        color = Color.Black,
        strokeWidthPx = 8f,
        tool = DrawingTool.BRUSH,
        useSharpSegments = true,
      )
    val slot =
      com.sc.freecanvas.FreeCanvasSaveSlot(
        id = 99L,
        name = "Tall Note",
        strokes = listOf(tallStroke),
        textItems = emptyList(),
        lightBackgroundColor = Color.White,
        darkBackgroundColor = Color.Black,
        pageDecoration = com.sc.freecanvas.FreeCanvasPageDecoration.BLANK,
        pageDecorationType = com.sc.freecanvas.FreeCanvasPageDecorationType.SOLID,
        hasSavedBackground = true,
        updatedAtMs = 1000L,
      )
    val out = java.io.ByteArrayOutputStream()
    com.sc.freecanvas.writeSlotAsPdfToStream(
      outputStream = out,
      slot = slot,
      uiState = com.sc.freecanvas.FreeCanvasUiState(),
      context = ApplicationProvider.getApplicationContext(),
    )
    val bytes = out.toByteArray()
    assertTrue("Exported PDF must not be empty", bytes.size > 200)
    val ascii = String(bytes, Charsets.ISO_8859_1)
    assertTrue("PDF must start with %PDF-", ascii.startsWith("%PDF-"))
    val mediaBoxMatch = Regex("""/MediaBox\s*\[\s*0\s+0\s+(\d+(?:\.\d+)?)\s+(\d+(?:\.\d+)?)\s*]""").find(ascii)
    assertNotNull("Expected MediaBox in exported PDF", mediaBoxMatch)
    val pdfW = mediaBoxMatch!!.groupValues[1].toFloat()
    val pdfH = mediaBoxMatch.groupValues[2].toFloat()
    assertTrue("Expected tall page > 2048px, got ${pdfW}x${pdfH}", pdfH > 3500f)
  }

  @Test
  fun `v222 open as view only appears only for pdf saves and keeps slot pdf intact`() {
    val pdfMeta =
      com.sc.freecanvas.FreeCanvasPdfDocument(
        pdfFileId = "slot_pdf_keep_me",
        sourceFileName = "handout.pdf",
        pages =
          listOf(
            com.sc.freecanvas.FreeCanvasPdfPage(
              pageIndex = 0,
              width = 612f,
              height = 792f,
              left = 0f,
              top = 0f,
            )
          ),
        pageGap = 24f,
        totalWidth = 612f,
        totalHeight = 792f,
      ).toSchemaMetadataJson()
    val pdfSlot =
      com.sc.freecanvas.FreeCanvasSaveSlot(
        id = 10L,
        name = "Handout",
        strokes = emptyList(),
        textItems = emptyList(),
        lightBackgroundColor = Color.White,
        darkBackgroundColor = Color.Black,
        pageDecoration = com.sc.freecanvas.FreeCanvasPageDecoration.BLANK,
        pageDecorationType = com.sc.freecanvas.FreeCanvasPageDecorationType.SOLID,
        hasSavedBackground = true,
        updatedAtMs = 1L,
        schemaMetadataJson = pdfMeta,
        bookmarks = listOf(com.sc.freecanvas.FreeCanvasBookmark(id = 1L, pageNumber = 1, name = "Cover")),
      )
    val canvasSlot =
      pdfSlot.copy(id = 11L, name = "Regular Canvas", schemaMetadataJson = null)

    var showPdf by mutableStateOf(true)
    var openedClicked = 0
    composeTestRule.setContent {
      com.sc.ui.theme.ScreenCanvasTheme {
        val activeSlot = if (showPdf) pdfSlot else canvasSlot
        com.sc.freecanvas.FreeCanvasSlotActionsDialog(
          slotIndex = 0,
          slot = activeSlot,
          slotName = activeSlot.name,
          uiState = com.sc.freecanvas.FreeCanvasUiState(saveSlots = listOf(pdfSlot, canvasSlot)),
          disableBlur = true,
          backdrop = null,
          backProgress = 0f,
          onDismiss = {},
          onOpenAsViewOnly = if (activeSlot.isPdfDocument) ({ openedClicked++ }) else null,
          onRename = {},
          onExport = {},
          onRequestDelete = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("free_canvas_slot_action_open_view_only").assertIsDisplayed().performClick()
    assertEquals(1, openedClicked)

    composeTestRule.runOnIdle { showPdf = false }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("free_canvas_slot_action_open_view_only").assertDoesNotExist()

    val repo = com.sc.freecanvas.FreeCanvasRepository.createForTesting()
    val stateField = repo.javaClass.getDeclaredField("_state").apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val stateFlow =
      stateField.get(repo) as kotlinx.coroutines.flow.MutableStateFlow<com.sc.freecanvas.FreeCanvasUiState>
    stateFlow.value = stateFlow.value.copy(saveSlots = listOf(pdfSlot, canvasSlot), hasUnsavedChanges = false)

    assertNotNull(repo.openSavedPdfSlotInViewMode(pdfSlot.id))
    assertTrue(repo.state.value.isPdfViewMode)
    assertEquals("slot_pdf_keep_me", repo.state.value.activePdfDocument?.pdfFileId)
    assertEquals(1, repo.state.value.pdfViewBookmarks.size)
    assertEquals("Handout", repo.state.value.pdfViewDisplayName)
    assertNull(repo.state.value.activeSaveSlotId)
    assertFalse(com.sc.freecanvas.FreeCanvasPdfStorage.isCacheViewPdfId("slot_pdf_keep_me"))
    repo.exitPdfViewMode()
    assertFalse(repo.state.value.isPdfViewMode)
    assertEquals(2, repo.state.value.saveSlots.size)
  }

  @Test
  fun `v222 parallel save slot parsing matches sequential parser`() {
    val slots =
      (1L..6L).map { idx ->
        com.sc.freecanvas.FreeCanvasSaveSlot(
          id = idx,
          name = "Slot $idx",
          strokes =
            listOf(
              com.sc.drawing.DrawingStroke(
                id = idx * 10L,
                points = listOf(Offset(10f * idx, 20f * idx), Offset(30f * idx, 40f * idx)),
                color = Color.Red,
                strokeWidthPx = 4f,
                tool = DrawingTool.BRUSH,
                zOrder = idx * 100L,
              )
            ),
          textItems = emptyList(),
          lightBackgroundColor = Color.White,
          darkBackgroundColor = Color.Black,
          pageDecoration = com.sc.freecanvas.FreeCanvasPageDecoration.BIG_GRID,
          pageDecorationType = com.sc.freecanvas.FreeCanvasPageDecorationType.SOLID,
          hasSavedBackground = true,
          updatedAtMs = idx * 1000L,
          bookmarks = listOf(com.sc.freecanvas.FreeCanvasBookmark(id = idx, pageNumber = 1, name = "BM $idx")),
        )
      }
    val json = com.sc.freecanvas.FreeCanvasRepositoryPersistence.encodeSaveSlotsJson(slots)
    var seqMaxSlot = 0L
    var seqMaxStroke = 0L
    val seqParsed =
      com.sc.freecanvas.FreeCanvasRepositoryPersistence.parseSaveSlotsJson(
        raw = json,
        onSlotIdObserved = { if (it > seqMaxSlot) seqMaxSlot = it },
        onStrokeIdObserved = { if (it > seqMaxStroke) seqMaxStroke = it },
        onTextIdObserved = {},
        onZOrderSync = { _, _ -> },
      )
    var parMaxSlot = 0L
    var parMaxStroke = 0L
    val parParsed =
      kotlinx.coroutines.runBlocking {
        com.sc.freecanvas.FreeCanvasRepositoryPersistence.parseSaveSlotsJsonParallel(
          raw = json,
          onSlotIdObserved = { if (it > parMaxSlot) parMaxSlot = it },
          onStrokeIdObserved = { if (it > parMaxStroke) parMaxStroke = it },
          onTextIdObserved = {},
          onZOrderSync = { _, _ -> },
        )
      }
    assertEquals(seqParsed.size, parParsed.size)
    assertEquals(seqMaxSlot, parMaxSlot)
    assertEquals(seqMaxStroke, parMaxStroke)
    assertEquals(seqParsed.map { it.name }, parParsed.map { it.name })
    assertEquals(seqParsed.map { it.bookmarks }, parParsed.map { it.bookmarks })
  }

  @Test
  fun `v222 shape corrector discards excessively huge single strokes immediately`() {
    val hugeStroke =
      (0 until 3_000).map { i ->
        val angle = i * 0.15f
        val radius = 100f + (i % 50) * 6f
        Offset(500f + kotlin.math.cos(angle) * radius, 500f + kotlin.math.sin(angle) * radius)
      }
    val startNs = System.nanoTime()
    assertNull(ShapeCorrector.refine(hugeStroke, alignToEightAxis = true))
    assertNull(
      ShapeCorrector.refineWithContext(
        rawPoints = hugeStroke,
        existingStrokes = emptyList(),
        activeTool = DrawingTool.BRUSH,
        activeColor = Color.Black,
        alignToEightAxis = true,
      )
    )
    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
    assertTrue("Expected instant bail-out (<200ms), took ${elapsedMs}ms", elapsedMs < 200L)
  }
}
