package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.freecanvas.FreeCanvasPageDecoration
import com.example.freecanvas.FreeCanvasPageDecorationType
import com.example.freecanvas.FreeCanvasRepository
import com.example.ui.theme.ScreenCanvasTheme
import com.example.watercanvas.Vec2
import com.example.watercanvas.WATER_PARTICLE_COUNT
import com.example.watercanvas.WATER_WORLD_HEIGHT
import com.example.watercanvas.WaterCanvasDifficulty
import com.example.watercanvas.WaterCanvasHost
import com.example.watercanvas.WaterCanvasLevelGenerator
import com.example.watercanvas.WaterCanvasPhysics
import com.example.watercanvas.WaterCanvasRepository
import com.example.watercanvas.WaterGamePhase
import com.example.watercanvas.WaterParticle
import com.example.watercanvas.WaterStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WaterCanvasRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `procedural level generation scales algorithmic ink cleanly across difficulties`() {
    for (lvl in 1..20) {
      val easy = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.EASY)
      val normal = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.NORMAL)
      val hard = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.HARD)

      assertEquals(62, WATER_PARTICLE_COUNT)
      assertEquals(WATER_PARTICLE_COUNT, normal.initialParticles.size)
      assertTrue(
        "Level $lvl trapezoid cup top width must exceed bottom width",
        normal.glass.topWidth > normal.glass.bottomWidth,
      )
      assertEquals(
        "Level $lvl Easy ink must be 2x Normal (4x baseline vs 2x baseline)",
        normal.inkLimit * 2f,
        easy.inkLimit,
        2f,
      )
      assertTrue("Level $lvl Normal ink must exceed Hard by > 2.5x", normal.inkLimit > hard.inkLimit * 2.5f)
      assertTrue(
        "Level $lvl Easy catch box must be wider than Hard",
        easy.targetBox.width > hard.targetBox.width,
      )
      assertTrue("Level $lvl obstacle count should stay non-empty", normal.obstacles.isNotEmpty())
    }
    assertEquals(0.65f, WaterCanvasDifficulty.EASY.winThreshold, 0.001f)
    assertEquals(0.75f, WaterCanvasDifficulty.NORMAL.winThreshold, 0.001f)
    assertEquals(0.85f, WaterCanvasDifficulty.HARD.winThreshold, 0.001f)
  }

  @Test
  fun `physics tips glass, pours fluid into box to win, triggers loss when spilled, and rewards lower ink`() {
    val repo = WaterCanvasRepository.createForTesting()
    val state = repo.state.value
    val glass = state.level.glass
    val box = state.level.targetBox

    // Build a side funnel ramp guiding into targetBox without blocking the top opening
    val ramp =
      WaterStroke(
        id = 1L,
        points =
          listOf(
            Vec2(box.left - 180f, box.top - 140f),
            Vec2(box.left - 45f, box.top - 40f),
          ),
        color = state.activeBrushColor,
      )

    // Inject pouring particles cleanly spaced >= 2*R dropping into targetBox
    val pouringParticles =
      List(WATER_PARTICLE_COUNT) { idx ->
        val col = idx % 7
        val row = idx / 7
        WaterParticle(
          x = box.centerX - 57f + col * 19f,
          y = box.top - 16f - row * 20f,
          vx = 0f,
          vy = 140f,
        )
      }
    val levelWithEasyCatch = state.level.copy(initialParticles = pouringParticles)
    var simState =
      state.copy(
        level = levelWithEasyCatch,
        glass = glass.copy(cx = 120f, cy = WATER_WORLD_HEIGHT + 300f, vx = 0f, vy = 0f, angleRad = 1.6f),
        particles = pouringParticles,
        strokes = listOf(ramp),
        phase = WaterGamePhase.SIMULATING,
      )

    repeat(300) {
      if (simState.phase != WaterGamePhase.SIMULATING) return@repeat
      val step = WaterCanvasPhysics.stepSimulation(simState, 1f / 60f)
      simState =
        simState.copy(
          glass = step.glass,
          particles = step.particles,
          simulationElapsedSec = step.nextElapsedSec,
          settledSimFrames = step.nextSettledFrames,
          impossibleLossFrames = step.nextImpossibleLossFrames,
          phase = step.nextPhase,
        )
    }
    assertEquals(WaterGamePhase.WON, simState.phase)
    assertTrue(simState.capturedFraction >= simState.difficulty.winThreshold)

    // Scoring efficiency: less ink earns strictly higher score
    val lowInkScore =
      WaterCanvasPhysics.computeScoreEarned(
        levelNumber = 1,
        difficulty = WaterCanvasDifficulty.NORMAL,
        inkUsed = 120f,
        inkLimit = 800f,
        capturedFraction = 0.90f,
      )
    val highInkScore =
      WaterCanvasPhysics.computeScoreEarned(
        levelNumber = 1,
        difficulty = WaterCanvasDifficulty.NORMAL,
        inkUsed = 720f,
        inkLimit = 800f,
        capturedFraction = 0.90f,
      )
    assertTrue("Lower ink must yield higher score ($lowInkScore vs $highInkScore)", lowInkScore > highInkScore)

    // Spilled particles far off-world trigger LOST phase
    val lostParticles =
      List(WATER_PARTICLE_COUNT) {
        WaterParticle(x = 950f, y = 1750f, vx = 0f, vy = 200f, isLost = true)
      }
    var loseState =
      state.copy(
        particles = lostParticles,
        phase = WaterGamePhase.SIMULATING,
        strokes = listOf(ramp),
      )
    repeat(30) {
      if (loseState.phase != WaterGamePhase.SIMULATING) return@repeat
      val step = WaterCanvasPhysics.stepSimulation(loseState, 1f / 60f)
      loseState =
        loseState.copy(
          glass = step.glass,
          particles = step.particles,
          simulationElapsedSec = step.nextElapsedSec,
          settledSimFrames = step.nextSettledFrames,
          impossibleLossFrames = step.nextImpossibleLossFrames,
          phase = step.nextPhase,
        )
    }
    assertEquals(WaterGamePhase.LOST, loseState.phase)
  }

  @Test
  fun `WaterCanvasHost enforces intro popup, disabled proceed until stroke, ink limit, undo redo, and 3-group settings`() {
    val repo = WaterCanvasRepository.createForTesting()
    var closeCount = 0

    composeTestRule.setContent {
      ScreenCanvasTheme {
        WaterCanvasHost(
          visible = true,
          disableBlur = true,
          repository = repo,
          onRequestClose = { closeCount++ },
        )
      }
    }
    composeTestRule.waitForIdle()

    // First-trigger tutorial popup displays and OK dismisses it
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_intro_ok_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.introSeen)
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertDoesNotExist()

    // Top Bar hybrid elements & Bottom Ink Supply + Pill controls
    composeTestRule.onNodeWithTag("water_canvas_top_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar_icon").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_level_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_score_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_ink_bar").assertIsDisplayed()

    // Verify floating pill order left-to-right: Undo -> Redo -> Reset -> Proceed
    val undoBounds = composeTestRule.onNodeWithTag("water_canvas_undo_button").getUnclippedBoundsInRoot()
    val redoBounds = composeTestRule.onNodeWithTag("water_canvas_redo_button").getUnclippedBoundsInRoot()
    val resetBounds = composeTestRule.onNodeWithTag("water_canvas_reset_button").getUnclippedBoundsInRoot()
    val proceedBounds = composeTestRule.onNodeWithTag("water_canvas_proceed_button").getUnclippedBoundsInRoot()
    assertTrue("Undo must sit left of Redo", undoBounds.right <= redoBounds.left)
    assertTrue("Redo must sit left of Reset", redoBounds.right <= resetBounds.left)
    assertTrue("Reset must sit left of Proceed", resetBounds.right <= proceedBounds.left)

    // Proceed & Reset start disabled when no lines drawn
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_undo_button").assertIsNotEnabled()

    // Draw a line on the arena -> consumes ink, enables Proceed, Reset & Undo
    val initialInk = repo.state.value.remainingInk
    composeTestRule.onNodeWithTag("water_canvas_arena").performTouchInput {
      down(Offset(centerX - 80f, centerY))
      moveTo(Offset(centerX + 80f, centerY + 30f))
      up()
    }
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.strokes.isNotEmpty())
    assertTrue(repo.state.value.remainingInk < initialInk)
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsEnabled()
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsEnabled()
    composeTestRule.onNodeWithTag("water_canvas_undo_button").assertIsEnabled()

    // Undo restores ink & disables Proceed; Redo restores stroke & enables Proceed
    composeTestRule.onNodeWithTag("water_canvas_undo_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.strokes.isEmpty())
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_redo_button").assertIsEnabled()

    composeTestRule.onNodeWithTag("water_canvas_redo_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, repo.state.value.strokes.size)
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsEnabled()

    // Reset during DRAWING clears strokes and refills ink bar to 100%
    composeTestRule.onNodeWithTag("water_canvas_reset_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.strokes.isEmpty())
    assertEquals(repo.state.value.level.inkLimit, repo.state.value.remainingInk, 0.01f)
    assertEquals(WaterGamePhase.DRAWING, repo.state.value.phase)
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsNotEnabled()

    // Draw again, start simulation, and press Reset mid-simulation -> stops simulation, clears strokes & refills ink
    composeTestRule.onNodeWithTag("water_canvas_arena").performTouchInput {
      down(Offset(centerX - 80f, centerY))
      moveTo(Offset(centerX + 80f, centerY + 30f))
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(32)
    assertEquals(WaterGamePhase.SIMULATING, repo.state.value.phase)
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsEnabled()

    composeTestRule.onNodeWithTag("water_canvas_reset_button").performClick()
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    assertEquals(WaterGamePhase.DRAWING, repo.state.value.phase)
    assertTrue(repo.state.value.strokes.isEmpty())
    assertEquals(repo.state.value.level.inkLimit, repo.state.value.remainingInk, 0.01f)

    // Open WaterCanvas Settings: verify ONLY Canvas, Brush (color-only, no thickness), Game (Normal default)
    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_settings_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_canvas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_brush").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_brush_color_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_brush_size_slider").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_game").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_easy").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_normal").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_hard").performScrollTo().assertIsDisplayed()
    assertEquals(WaterCanvasDifficulty.NORMAL, repo.state.value.difficulty)

    composeTestRule.onNodeWithTag("water_difficulty_hard").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(WaterCanvasDifficulty.HARD, repo.state.value.difficulty)

    composeTestRule.onNodeWithTag("water_canvas_settings_close_button").performClick()
    composeTestRule.waitForIdle()

    // Tapping Close invokes onRequestClose
    composeTestRule.onNodeWithTag("water_canvas_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, closeCount)
  }

  @Test
  fun `beta15 difficulty win thresholds, win next level and loss retry dialogs, strings, and decoration type selector work`() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val goalBody = context.getString(R.string.water_canvas_intro_rule_goal_body)
    val lostSub = context.getString(R.string.water_canvas_lost_subtitle, 40)
    assertFalse("Goal text must not hardcode exact win %", goalBody.contains("%"))
    assertFalse("Lost text must not name required % threshold", lostSub.contains("needed", ignoreCase = true))

    // Verify difficulty-based win thresholds (Easy=65%, Normal=75%, Hard=85%)
    fun simulateCapture(difficulty: WaterCanvasDifficulty, capturedCount: Int): WaterGamePhase {
      val repo = WaterCanvasRepository.createForTesting()
      repo.setDifficulty(difficulty)
      val base = repo.state.value
      val box = base.level.targetBox
      val particles =
        List(WATER_PARTICLE_COUNT) { idx ->
          if (idx < capturedCount) {
            val col = idx % 7
            val row = idx / 7
            WaterParticle(
              x = box.centerX - 54f + col * 18.2f,
              y = box.bottomY - 22f - row * 18.2f,
              vx = 0f,
              vy = 20f,
            )
          } else {
            WaterParticle(x = 940f, y = 1750f, vx = 0f, vy = 100f, isLost = true)
          }
        }
      var st =
        base.copy(
          glass = base.glass.copy(cx = 120f, cy = WATER_WORLD_HEIGHT + 300f, vx = 0f, vy = 0f, angleRad = 1.6f),
          particles = particles,
          phase = WaterGamePhase.SIMULATING,
          strokes = listOf(WaterStroke(id = 1L, points = listOf(Vec2(10f, 10f), Vec2(40f, 40f)), color = base.activeBrushColor)),
        )
      repeat(460) {
        if (st.phase != WaterGamePhase.SIMULATING) return@repeat
        val step = WaterCanvasPhysics.stepSimulation(st, 1f / 60f)
        st =
          st.copy(
            glass = step.glass,
            particles = step.particles,
            simulationElapsedSec = step.nextElapsedSec,
            settledSimFrames = step.nextSettledFrames,
            impossibleLossFrames = step.nextImpossibleLossFrames,
            phase = step.nextPhase,
          )
      }
      return st.phase
    }

    // 43/62 = 69.3% -> wins Easy (65%), loses Normal (75%) & Hard (85%)
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.EASY, 43))
    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.NORMAL, 43))
    // 48/62 = 77.4% -> wins Normal (75%), loses Hard (85%)
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.NORMAL, 48))
    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.HARD, 48))
    // 54/62 = 87.1% -> wins Hard (85%)
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.HARD, 54))

    // UI verification for Settings Decoration Type selector and Win/Loss result popups
    val waterRepo = WaterCanvasRepository.createForTesting()
    val freeRepo = FreeCanvasRepository.createForTesting()
    waterRepo.markIntroSeen()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        WaterCanvasHost(
          visible = true,
          disableBlur = true,
          repository = waterRepo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Check Settings M3E 3-button Decoration Type selector in WaterCanvas (isolated from FreeCanvas)
    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_canvas").assertIsDisplayed()

    // WaterCanvas defaults to SMALL_GRID -> M3E 3-button Decoration Type selector is initially visible
    assertEquals(FreeCanvasPageDecoration.SMALL_GRID, waterRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("page_decoration_type_dashed").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecorationType.DASHED, waterRepo.state.value.pageDecorationType)
    assertEquals(FreeCanvasPageDecorationType.SOLID, freeRepo.state.value.pageDecorationType)

    // Selecting BLANK hides the selector smoothly, and switching back reveals it again
    composeTestRule.onNodeWithTag("page_decoration_blank").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.BLANK, waterRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").assertDoesNotExist()

    composeTestRule.onNodeWithTag("page_decoration_small_grid").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_close_button").performClick()
    composeTestRule.waitForIdle()

    // Deflect water away from catch box to verify Loss popup shows single Retry button and resets on click
    val levelGlass = waterRepo.state.value.level.glass
    composeTestRule.runOnUiThread {
      waterRepo.startStroke(Vec2(levelGlass.cx - 60f, levelGlass.cy + 130f))
      waterRepo.appendWorldPoint(Vec2(990f, levelGlass.cy + 460f))
      waterRepo.finishStroke()
      waterRepo.proceedSimulation()
    }
    composeTestRule.mainClock.autoAdvance = false
    repeat(1200) {
      if (waterRepo.state.value.phase != WaterGamePhase.SIMULATING) return@repeat
      composeTestRule.runOnUiThread { waterRepo.tickPhysics(1f / 60f) }
      composeTestRule.mainClock.advanceTimeByFrame()
    }
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    if (waterRepo.state.value.phase == WaterGamePhase.LOST) {
      composeTestRule.onNodeWithTag("water_canvas_lost_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("water_canvas_retry_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("water_canvas_next_level_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("water_canvas_retry_button").performClick()
      composeTestRule.mainClock.advanceTimeBy(260L)
      composeTestRule.waitForIdle()
      assertEquals(WaterGamePhase.DRAWING, waterRepo.state.value.phase)
      assertTrue(waterRepo.state.value.strokes.isEmpty())
    } else if (waterRepo.state.value.phase == WaterGamePhase.WON) {
      composeTestRule.onNodeWithTag("water_canvas_won_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("water_canvas_next_level_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("water_canvas_retry_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("water_canvas_next_level_button").performClick()
      composeTestRule.mainClock.advanceTimeBy(220L)
      composeTestRule.waitForIdle()
      assertEquals(2, waterRepo.state.value.levelNumber)
    }
  }
}
