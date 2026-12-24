package com.sc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import com.sc.freecanvas.FREE_CANVAS_DEFAULT_ZOOM
import com.sc.freecanvas.FREE_CANVAS_WORLD_HEIGHT
import com.sc.freecanvas.FREE_CANVAS_WORLD_WIDTH
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasTextItem
import com.sc.freecanvas.FreeCanvasTextLayer
import com.sc.ui.theme.ScreenCanvasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV233RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `default free canvas zoom is zoomed in past 1x and centers the world across resets`() {
    val repo = FreeCanvasRepository.createForTesting()
    val viewport = IntSize(1080, 2400)
    repo.updateViewportSize(viewport)

    assertEquals(FREE_CANVAS_DEFAULT_ZOOM, repo.state.value.zoom, 0.0001f)
    assertTrue(repo.state.value.renderScale > 1f)
    val centerWorld = repo.state.value.viewToCanvas(Offset(viewport.width / 2f, viewport.height / 2f))
    assertEquals(FREE_CANVAS_WORLD_WIDTH / 2f, centerWorld.x, 1f)
    assertEquals(FREE_CANVAS_WORLD_HEIGHT / 2f, centerWorld.y, 1f)

    repo.applyTwoFingerTransform(
      panDelta = Offset(120f, -180f),
      zoomFactor = 2f,
      focalViewPoint = Offset(540f, 1200f),
    )
    assertTrue(repo.state.value.zoom > FREE_CANVAS_DEFAULT_ZOOM)

    repo.resetToEmptyCanvas()
    assertEquals(FREE_CANVAS_DEFAULT_ZOOM, repo.state.value.zoom, 0.0001f)
    val resetCenter = repo.state.value.viewToCanvas(Offset(viewport.width / 2f, viewport.height / 2f))
    assertEquals(FREE_CANVAS_WORLD_WIDTH / 2f, resetCenter.x, 1f)
    assertEquals(FREE_CANVAS_WORLD_HEIGHT / 2f, resetCenter.y, 1f)

    repo.createNewEmptyCanvasSlot()
    assertEquals(FREE_CANVAS_DEFAULT_ZOOM, repo.state.value.zoom, 0.0001f)
  }

  @Test
  fun `free canvas textbox editor uses default ime action and allows multiline enter input`() {
    var latestText = ""
    val item =
      FreeCanvasTextItem(
        id = 10L,
        text = "",
        centerX = 160f,
        centerY = 240f,
        checkboxEveryLine = true,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasTextLayer(
          textItems = listOf(item),
          selectedTextId = item.id,
          editingTextId = item.id,
          focusRequestToken = 1L,
          canvasBackgroundColor = androidx.compose.ui.graphics.Color.White,
          panOffset = Offset.Zero,
          zoom = 1f,
          onUpdateEditingText = { _, text -> latestText = text },
          onToggleCheckboxLine = { _, _ -> },
          onCommitEditingText = {},
        )
      }
    }

    val editor = composeTestRule.onNodeWithTag("free_canvas_active_text_editor")
    editor.assertIsDisplayed()
    val imeAction = editor.fetchSemanticsNode().config.getOrElse(SemanticsProperties.ImeAction) {
      ImeAction.Default
    }
    assertEquals(ImeAction.Default, imeAction)

    editor.performTextInput("First line\nSecond line")
    composeTestRule.waitForIdle()
    assertEquals("First line\nSecond line", latestText)
  }
}
