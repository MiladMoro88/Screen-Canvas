package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.Column
import com.sc.drawing.DrawingStroke
import com.sc.drawing.DrawingTool
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasType
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.InfiniteCanvasSubsectionHeader
import com.sc.freecanvas.InfiniteCanvasViewpointMarkerToggleSection
import com.sc.freecanvas.buildCanvasSchemaMetadataJson
import com.sc.freecanvas.computeQuickActionsAnchorX
import com.sc.freecanvas.computeViewpointMarkerWorldRect
import com.sc.freecanvas.projectWorldRectToScreen
import com.sc.freecanvas.trimPagedCanvasEdgeEmptyPages
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV243RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun strokeOnPage(id: Long, pageIndex: Int, layout: FreeCanvasPagedLayout): DrawingStroke {
    val baseY = pageIndex * layout.pageHeight
    return DrawingStroke(
      id = id,
      points = listOf(Offset(100f, baseY + 120f), Offset(300f, baseY + 260f)),
      color = Color.Black,
      strokeWidthPx = 4f,
      tool = DrawingTool.BRUSH,
    )
  }

  @Test
  fun `viewpointChangeMarkerEnabled defaults to false toggles and resets`() {
    val repo = FreeCanvasRepository.createForTesting()
    assertFalse(repo.state.value.viewpointChangeMarkerEnabled)

    repo.setViewpointChangeMarkerEnabled(true)
    assertTrue(repo.state.value.viewpointChangeMarkerEnabled)

    repo.resetAllSettings()
    assertFalse(repo.state.value.viewpointChangeMarkerEnabled)
  }

  @Test
  fun `appendPageAfter succeeds on empty paged canvas and protects appended pages from trim`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.createNewPagedCanvasSlot()
    assertEquals(1, repo.state.value.effectivePagedLayout?.safePageCount)

    val added1 = repo.appendPageAfter(0)
    assertEquals(1, added1)
    assertEquals(2, repo.state.value.effectivePagedLayout?.safePageCount)
    assertTrue(repo.state.value.effectivePagedLayout?.userAppendedPages?.contains(1) == true)

    val added2 = repo.appendPageAfter(1)
    assertEquals(2, added2)
    assertEquals(3, repo.state.value.effectivePagedLayout?.safePageCount)
    assertEquals(setOf(1, 2), repo.state.value.effectivePagedLayout?.userAppendedPages)

    // Subsequent auto-trim must preserve both user-appended pages.
    val trimmed = trimPagedCanvasEdgeEmptyPages(repo.state.value)
    assertEquals(3, trimmed.effectivePagedLayout?.safePageCount)
    assertEquals(setOf(1, 2), trimmed.effectivePagedLayout?.userAppendedPages)

    // Metadata round-trip preserves userAppendedPages across save/reload.
    val json =
      buildCanvasSchemaMetadataJson(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = repo.state.value.effectivePagedLayout,
      )
    val parsed = FreeCanvasPagedLayout.parseFromSchemaMetadataJson(json)
    assertNotNull(parsed)
    assertEquals(3, parsed?.safePageCount)
    assertEquals(setOf(1, 2), parsed?.userAppendedPages)
  }

  @Test
  fun `trimPagedCanvasEdgeEmptyPages trims unprotected leading empty pages and shifts userAppendedPages`() {
    val layout =
      FreeCanvasPagedLayout(
        preset = FreeCanvasPagePreset.A4,
        rotated = false,
        pageCount = 4,
        userAppendedPages = setOf(2, 3),
      )
    val state =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        viewportSize = IntSize(1080, 2400),
      )

    // Pages 0 and 1 are unprotected empty; pages 2 and 3 are user-appended.
    // Page 0 should trim (keeping 1 leading empty page at index 0), shifting 2,3 -> 1,2.
    val trimmed = trimPagedCanvasEdgeEmptyPages(state)
    assertEquals(3, trimmed.effectivePagedLayout?.safePageCount)
    assertEquals(setOf(1, 2), trimmed.effectivePagedLayout?.userAppendedPages)
  }

  @Test
  fun `trimPagedCanvasEdgeEmptyPages still collapses unprotected auto-added empty pages`() {
    val layout =
      FreeCanvasPagedLayout(
        preset = FreeCanvasPagePreset.A4,
        rotated = false,
        pageCount = 3,
        userAppendedPages = emptySet(),
      )
    val state =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        strokes = emptyList(),
        viewportSize = IntSize(1080, 2400),
      )
    val trimmed = trimPagedCanvasEdgeEmptyPages(state)
    assertEquals(1, trimmed.effectivePagedLayout?.safePageCount)
  }

  @Test
  fun `clearCanvas resets userAppendedPages and collapses back to one page`() {
    val repo = FreeCanvasRepository.createForTesting()
    repo.createNewPagedCanvasSlot()
    repo.appendPageAfter(0)
    assertEquals(2, repo.state.value.effectivePagedLayout?.safePageCount)
    repo.clearCanvas()
    assertEquals(1, repo.state.value.effectivePagedLayout?.safePageCount)
    assertTrue(repo.state.value.effectivePagedLayout?.userAppendedPages.isNullOrEmpty())
  }

  @Test
  fun `viewpoint marker world rect capture and projection math handles pan and zoom`() {
    val viewport = IntSize(1000, 2000)
    val initialPan = Offset(500f, 1000f)
    val initialScale = 1.5f
    val worldRect = computeViewpointMarkerWorldRect(initialPan, initialScale, viewport)
    assertNotNull(worldRect)
    requireNotNull(worldRect)

    // Before moving, projecting with initial pan/scale yields exact viewport [0,0,1000,2000].
    val sameScreen = projectWorldRectToScreen(worldRect, initialPan, initialScale)
    assertEquals(0f, sameScreen.left, 0.01f)
    assertEquals(0f, sameScreen.top, 0.01f)
    assertEquals(1000f, sameScreen.right, 0.01f)
    assertEquals(2000f, sameScreen.bottom, 0.01f)

    // After panning right by +200px and zooming out to 0.75f (half scale), marker shrinks to half size.
    val movedPan = Offset(700f, 1000f)
    val movedScale = 0.75f
    val movedScreen = projectWorldRectToScreen(worldRect, movedPan, movedScale)
    assertEquals(worldRect.width * movedScale, movedScreen.width, 0.01f)
    assertEquals(worldRect.height * movedScale, movedScreen.height, 0.01f)
    assertEquals(700f - 250f, movedScreen.left, 0.01f)

    // Invalid inputs return null safely.
    assertNull(computeViewpointMarkerWorldRect(Offset.Zero, 0f, viewport))
    assertNull(computeViewpointMarkerWorldRect(Offset.Zero, 1f, IntSize.Zero))
    assertNull(computeViewpointMarkerWorldRect(Offset(Float.NaN, 0f), 1f, viewport))
  }

  @Test
  fun `infinite canvas subsection header and viewpoint marker toggle render and toggle`() {
    var toggledValue: Boolean? = null
    composeTestRule.setContent {
      ScreenCanvasTheme {
        Column {
          InfiniteCanvasSubsectionHeader(testTag = "free_canvas_settings_canvas_infinite_header")
          InfiniteCanvasViewpointMarkerToggleSection(
            enabled = false,
            onToggle = { toggledValue = it },
          )
        }
      }
    }
    composeTestRule.onNodeWithTag("free_canvas_settings_canvas_infinite_header").assertIsDisplayed()
    composeTestRule.onNodeWithText("Infinite Canvas").assertIsDisplayed()
    composeTestRule.onNodeWithText("Viewpoint Change Marker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("infinite_canvas_viewpoint_marker_switch").assertIsOff()
    composeTestRule.onNodeWithTag("infinite_canvas_viewpoint_marker_card").performClick()
    assertEquals(true, toggledValue)
  }

  @Test
  fun `quick actions anchor stays strictly inside screen bounds in Persian RTL portrait and landscape`() {
    val containerWidth = 1080
    val menuWidth = 540
    val minEdge = 32
    val gap = 32

    // Persian RTL portrait: title sits on right side of top bar (x=640..1048).
    val rtlAnchorRect = Rect(left = 640f, top = 80f, right = 1048f, bottom = 200f)
    val rtlX =
      computeQuickActionsAnchorX(
        isLandscape = false,
        isRtl = true,
        anchorRectInRoot = rtlAnchorRect,
        fallbackTopBarWidthPx = 0,
        containerWidthPx = containerWidth,
        menuWidthPx = menuWidth,
        gapPx = gap,
        minEdgePx = minEdge,
      )
    assertTrue("RTL menu right edge must stay within screen bounds", rtlX + menuWidth <= containerWidth - minEdge)
    assertTrue("RTL menu left edge must stay within screen bounds", rtlX >= minEdge)
    assertEquals(1048 - menuWidth, rtlX)

    // Persian RTL portrait extreme right edge still clamps safely inside margin.
    val edgeRtlRect = Rect(left = 900f, top = 80f, right = 1080f, bottom = 200f)
    val clampedRtlX =
      computeQuickActionsAnchorX(
        isLandscape = false,
        isRtl = true,
        anchorRectInRoot = edgeRtlRect,
        fallbackTopBarWidthPx = 0,
        containerWidthPx = containerWidth,
        menuWidthPx = menuWidth,
        gapPx = gap,
        minEdgePx = minEdge,
      )
    assertEquals(containerWidth - menuWidth - minEdge, clampedRtlX)

    // English LTR portrait stays left-aligned to title.
    val ltrRect = Rect(left = 40f, top = 80f, right = 420f, bottom = 200f)
    val ltrX =
      computeQuickActionsAnchorX(
        isLandscape = false,
        isRtl = false,
        anchorRectInRoot = ltrRect,
        fallbackTopBarWidthPx = 0,
        containerWidthPx = containerWidth,
        menuWidthPx = menuWidth,
        gapPx = gap,
        minEdgePx = minEdge,
      )
    assertEquals(40, ltrX)

    // Landscape (always docked on left) opens to the right of sidebar.
    val landRect = Rect(left = 0f, top = 24f, right = 160f, bottom = 140f)
    val landX =
      computeQuickActionsAnchorX(
        isLandscape = true,
        isRtl = true,
        anchorRectInRoot = landRect,
        fallbackTopBarWidthPx = 160,
        containerWidthPx = 2400,
        menuWidthPx = menuWidth,
        gapPx = gap,
        minEdgePx = minEdge,
      )
    assertEquals(160 + gap, landX)
  }

  @Test
  fun `persian strings exist for all v243 keys`() {
    val context = RuntimeEnvironment.getApplication()
    val faConfig = android.content.res.Configuration(context.resources.configuration)
    faConfig.setLocale(java.util.Locale("fa"))
    val faResources = context.createConfigurationContext(faConfig).resources

    val keys =
      listOf(
        R.string.canvas_section_infinite,
        R.string.infinite_canvas_viewpoint_marker_title,
        R.string.infinite_canvas_viewpoint_marker_subtitle,
      )
    keys.forEach { resId ->
      val en = context.getString(resId)
      val fa = faResources.getString(resId)
      assertTrue("English string empty for $resId", en.isNotBlank())
      assertTrue("Persian string empty for $resId", fa.isNotBlank())
      assertTrue("Persian string should differ from English for $resId", en != fa)
    }
  }
}
