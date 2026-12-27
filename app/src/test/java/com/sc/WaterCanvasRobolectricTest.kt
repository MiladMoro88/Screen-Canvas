package com.sc

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.theme.ScreenCanvasTheme
import com.sc.watercanvas.DEFAULT_WATER_SOUND_VOLUME_PERCENT
import com.sc.watercanvas.Vec2
import com.sc.watercanvas.WATER_PARTICLE_COUNT
import com.sc.watercanvas.WATER_WORLD_HEIGHT
import com.sc.watercanvas.WaterAudioCue
import com.sc.watercanvas.WaterCanvasAudio
import com.sc.watercanvas.WaterCanvasDifficulty
import com.sc.watercanvas.WaterCanvasHost
import com.sc.watercanvas.WaterCanvasLevelGenerator
import com.sc.watercanvas.WaterCanvasPhysics
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import com.sc.watercanvas.WaterGamePhase
import com.sc.watercanvas.WaterParticle
import com.sc.watercanvas.WaterStroke
import com.sc.watercanvas.computeWaterSnapshotDefaultReservesPx
import com.sc.watercanvas.computeWaterWorldTransform
import com.sc.watercanvas.renderWaterCanvasSnapshotBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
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

  private fun segmentDistance(a1: Vec2, b1: Vec2, a2: Vec2, b2: Vec2): Float {
    fun distPtSeg(p: Vec2, a: Vec2, b: Vec2): Float {
      val ab = b - a
      val l2 = ab.lengthSq()
      if (l2 < 1e-4f) return (p - a).length()
      val t = ((p - a).dot(ab) / l2).coerceIn(0f, 1f)
      return (p - (a + ab * t)).length()
    }
    return minOf(
      distPtSeg(a1, a2, b2),
      distPtSeg(b1, a2, b2),
      distPtSeg(a2, a1, b1),
      distPtSeg(b2, a1, b1),
    )
  }

  @Test
  fun `procedural level generation scales algorithmic ink cleanly and avoids overlapping obstacles across levels`() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    assertEquals("Water Canvas", context.getString(R.string.water_canvas_title))

    for (lvl in 1..20) {
      val easy = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.EASY)
      val medium = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.MEDIUM)
      val hard = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.HARD)
      val extreme = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.EXTREME)
      val impossible = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.IMPOSSIBLE)

      assertEquals(62, WATER_PARTICLE_COUNT)
      assertEquals(WATER_PARTICLE_COUNT, medium.initialParticles.size)
      assertTrue(
        "Level $lvl trapezoid cup top width must exceed bottom width",
        medium.glass.topWidth > medium.glass.bottomWidth,
      )
      assertEquals(2200f, easy.inkLimit, 2f)
      assertEquals(1100f, medium.inkLimit, 2f)
      assertEquals(550f, hard.inkLimit, 2f)
      assertEquals(550f, extreme.inkLimit, 2f)
      assertEquals(550f, impossible.inkLimit, 2f)
      assertTrue(
        "Level $lvl Easy catch box must be wider than Hard",
        easy.targetBox.width > hard.targetBox.width,
      )
      val easyTotal = easy.obstacles.size + easy.curvedObstacles.size
      val mediumTotal = medium.obstacles.size + medium.curvedObstacles.size
      val hardTotal = hard.obstacles.size + hard.curvedObstacles.size
      val extremeTotal = extreme.obstacles.size + extreme.curvedObstacles.size
      val impossibleTotal = impossible.obstacles.size + impossible.curvedObstacles.size
      if (lvl == 1) {
        assertEquals(1, mediumTotal)
        assertEquals(1, medium.circles.size)
      } else {
        assertTrue("Level $lvl Easy obstacle count <30 should stay 0..3", easyTotal in 0..3)
        assertTrue("Level $lvl Medium obstacle count <30 should stay 0..3", mediumTotal in 0..3)
        assertTrue("Level $lvl Hard obstacle count <30 should stay 0..3", hardTotal in 0..3)
        assertTrue("Level $lvl Extreme obstacle count <30 should stay 0..3", extremeTotal in 0..3)
        assertTrue("Level $lvl Impossible obstacle count <30 should stay 0..3", impossibleTotal in 0..3)
        assertTrue(
          "Level $lvl circles should be 1..3 unless full empty roll",
          medium.circles.size in 1..3 || (mediumTotal == 0 && medium.circles.isEmpty()),
        )
      }

      // Ensure no two obstacles in a generated level sit right on top of each other
      val allSegs = medium.obstacles + medium.curvedObstacles.flatMap { it.segments() }
      for (i in 0 until medium.obstacles.size) {
        for (j in i + 1 until medium.obstacles.size) {
          val o1 = medium.obstacles[i]
          val o2 = medium.obstacles[j]
          val d = segmentDistance(o1.a, o1.b, o2.a, o2.b)
          assertTrue("Level $lvl obstacles $i and $j overlapped (dist=$d)", d >= 10f)
        }
      }
      assertTrue(allSegs.size >= medium.obstacles.size)
    }

    fun totalObstacles(lvl: Int, diff: WaterCanvasDifficulty): Int =
      WaterCanvasLevelGenerator.generateLevel(lvl, diff).let { it.obstacles.size + it.curvedObstacles.size }

    // Verify new pre10 obstacle cap progression & L46+ moving catch boxes across level brackets
    val max10 = (2..10).maxOf { totalObstacles(it, WaterCanvasDifficulty.EASY) }
    val max25 = (11..25).maxOf { totalObstacles(it, WaterCanvasDifficulty.MEDIUM) }
    val max35 = (26..35).maxOf { totalObstacles(it, WaterCanvasDifficulty.HARD) }
    val max45 = (36..45).maxOf { totalObstacles(it, WaterCanvasDifficulty.EXTREME) }
    val max55 = (46..55).maxOf { totalObstacles(it, WaterCanvasDifficulty.MEDIUM) }
    val max56Plus = (56..85).maxOf { totalObstacles(it, WaterCanvasDifficulty.IMPOSSIBLE) }
    assertTrue("Levels 2..10 stay <= 3 obstacles (max=$max10)", max10 in 1..3)
    assertTrue("Levels 11..25 stay <= 3 obstacles (max=$max25)", max25 in 1..3)
    assertTrue("Levels 26..35 allow up to 4 obstacles (max=$max35)", max35 in 1..4)
    assertTrue("Levels 36..45 allow up to 5 obstacles (max=$max45)", max45 in 1..5)
    assertTrue("Levels 46..55 allow up to 6 obstacles (max=$max55)", max55 in 1..6)
    assertTrue("Levels 56+ allow up to 10 obstacles (max=$max56Plus)", max56Plus in 1..10)

    assertEquals(0.70f, WaterCanvasDifficulty.EASY.winThreshold, 0.001f)
    assertEquals(0.80f, WaterCanvasDifficulty.MEDIUM.winThreshold, 0.001f)
    assertEquals(0.80f, WaterCanvasDifficulty.HARD.winThreshold, 0.001f)
    assertEquals(0.85f, WaterCanvasDifficulty.EXTREME.winThreshold, 0.001f)
    assertEquals(0.90f, WaterCanvasDifficulty.IMPOSSIBLE.winThreshold, 0.001f)
    assertEquals(WaterCanvasDifficulty.MEDIUM, WaterCanvasDifficulty.fromId("normal"))
    assertTrue(WaterCanvasDifficulty.EASY.glassDisappearsOnProceed)
    assertTrue(WaterCanvasDifficulty.MEDIUM.glassDisappearsOnProceed)
    assertTrue(WaterCanvasDifficulty.HARD.glassDisappearsOnProceed)
    assertFalse(WaterCanvasDifficulty.EXTREME.glassDisappearsOnProceed)
    assertFalse(WaterCanvasDifficulty.IMPOSSIBLE.glassDisappearsOnProceed)
    assertFalse(WaterCanvasDifficulty.EXTREME.excludeGlassParticles)
    assertTrue(WaterCanvasDifficulty.IMPOSSIBLE.excludeGlassParticles)
  }

  @Test
  fun `physics tips glass, pours fluid into box to win, triggers loss when spilled, and rewards lower ink`() {
    val repo = WaterCanvasRepository.createForTesting()
    val state = repo.state.value
    val glass = state.level.glass
    val box = state.level.targetBox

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

    val lowInkScore =
      WaterCanvasPhysics.computeScoreEarned(
        levelNumber = 1,
        difficulty = WaterCanvasDifficulty.MEDIUM,
        inkUsed = 120f,
        inkLimit = 800f,
        capturedFraction = 0.90f,
      )
    val highInkScore =
      WaterCanvasPhysics.computeScoreEarned(
        levelNumber = 1,
        difficulty = WaterCanvasDifficulty.MEDIUM,
        inkUsed = 720f,
        inkLimit = 800f,
        capturedFraction = 0.90f,
      )
    assertTrue("Lower ink must yield higher score ($lowInkScore vs $highInkScore)", lowInkScore > highInkScore)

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
  fun `WaterCanvasHost enforces intro popup, Water Canvas title with space, disabled proceed until stroke, ink limit, undo redo, and 3-group settings`() {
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

    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_intro_ok_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.introSeen)
    composeTestRule.onNodeWithTag("water_canvas_intro_dialog").assertDoesNotExist()

    composeTestRule.onNodeWithTag("water_canvas_top_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar_icon").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar_title").assertIsDisplayed()
      .assertTextEquals("Water Canvas")
    composeTestRule.onNodeWithTag("water_canvas_level_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_score_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_ink_bar").assertIsDisplayed()

    val undoBounds = composeTestRule.onNodeWithTag("water_canvas_undo_button").getUnclippedBoundsInRoot()
    val redoBounds = composeTestRule.onNodeWithTag("water_canvas_redo_button").getUnclippedBoundsInRoot()
    val resetBounds = composeTestRule.onNodeWithTag("water_canvas_reset_button").getUnclippedBoundsInRoot()
    val proceedBounds = composeTestRule.onNodeWithTag("water_canvas_proceed_button").getUnclippedBoundsInRoot()
    assertTrue("Undo must sit left of Redo", undoBounds.right <= redoBounds.left)
    assertTrue("Redo must sit left of Reset", redoBounds.right <= resetBounds.left)
    assertTrue("Reset must sit left of Proceed", resetBounds.right <= proceedBounds.left)

    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_undo_button").assertIsNotEnabled()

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

    composeTestRule.onNodeWithTag("water_canvas_undo_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.strokes.isEmpty())
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("water_canvas_redo_button").assertIsEnabled()

    composeTestRule.onNodeWithTag("water_canvas_redo_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, repo.state.value.strokes.size)
    composeTestRule.onNodeWithTag("water_canvas_proceed_button").assertIsEnabled()

    composeTestRule.onNodeWithTag("water_canvas_reset_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(repo.state.value.strokes.isEmpty())
    assertEquals(repo.state.value.level.inkLimit, repo.state.value.remainingInk, 0.01f)
    assertEquals(WaterGamePhase.DRAWING, repo.state.value.phase)
    composeTestRule.onNodeWithTag("water_canvas_reset_button").assertIsNotEnabled()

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

    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_settings_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_canvas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_brush_color_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_brush_size_slider").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_game_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_difficulty_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_selected_badge").performScrollTo().assertIsDisplayed()
    val badgeBounds = composeTestRule.onNodeWithTag("water_difficulty_selected_badge").getUnclippedBoundsInRoot()
    val learnMoreBounds = composeTestRule.onNodeWithTag("water_difficulty_learn_more_button").getUnclippedBoundsInRoot()
    assertTrue("Difficulty badge must sit left of Learn More button", badgeBounds.right <= learnMoreBounds.left)
    assertEquals(WaterCanvasDifficulty.MEDIUM, repo.state.value.difficulty)

    composeTestRule.onNodeWithTag("water_difficulty_slider").performScrollTo().performTouchInput {
      click(center)
    }
    composeTestRule.waitForIdle()
    assertEquals(WaterCanvasDifficulty.HARD, repo.state.value.difficulty)

    composeTestRule.onNodeWithTag("water_difficulty_learn_more_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_difficulty_info_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_info_ok_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_difficulty_info_dialog").assertDoesNotExist()

    composeTestRule.onNodeWithTag("water_canvas_settings_close_button").performClick()
    composeTestRule.waitForIdle()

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

    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.EASY, 43))
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.EASY, 44))
    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.MEDIUM, 44))
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.MEDIUM, 50))
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.HARD, 50))
    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.EXTREME, 50))
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.EXTREME, 53))
    assertEquals(WaterGamePhase.LOST, simulateCapture(WaterCanvasDifficulty.IMPOSSIBLE, 53))
    assertEquals(WaterGamePhase.WON, simulateCapture(WaterCanvasDifficulty.IMPOSSIBLE, 56))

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

    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_canvas_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(FreeCanvasPageDecoration.SMALL_GRID, waterRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("page_decoration_type_dashed").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecorationType.DASHED, waterRepo.state.value.pageDecorationType)
    assertEquals(FreeCanvasPageDecorationType.SOLID, freeRepo.state.value.pageDecorationType)

    composeTestRule.onNodeWithTag("page_decoration_blank").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(FreeCanvasPageDecoration.BLANK, waterRepo.state.value.pageDecoration)
    composeTestRule.onNodeWithTag("page_decoration_type_selector").assertDoesNotExist()

    composeTestRule.onNodeWithTag("page_decoration_small_grid").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("page_decoration_type_selector").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_close_button").performClick()
    composeTestRule.waitForIdle()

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

  @Test
  fun `pre3 level generator honors 20-20-60 angle distribution and randomizes seed on install and Easter egg reset`() {
    val rng = kotlin.random.Random(12345L)
    var exactHoriz = 0
    var tiltedHoriz = 0
    var exactVert = 0
    var tiltedVert = 0
    var angled = 0
    val samples = 4000
    repeat(samples) {
      val deg = WaterCanvasLevelGenerator.sampleObstacleAngleDegrees(rng)
      val ad = abs(deg)
      when {
        ad == 0f -> exactHoriz++
        ad in 4f..12.01f -> tiltedHoriz++
        ad == 90f -> exactVert++
        ad in 77.99f..86.01f || ad in 93.99f..102.01f -> tiltedVert++
        else -> angled++
      }
    }
    val horizRatio = (exactHoriz + tiltedHoriz).toFloat() / samples
    val vertRatio = (exactVert + tiltedVert).toFloat() / samples
    val angledRatio = angled.toFloat() / samples
    assertTrue("Horizontal share ~20% (got $horizRatio)", horizRatio in 0.16f..0.24f)
    assertTrue("Vertical share ~20% (got $vertRatio)", vertRatio in 0.16f..0.24f)
    assertTrue("Angled share ~60% (got $angledRatio)", angledRatio in 0.55f..0.65f)
    val tiltedHorizShare = tiltedHoriz.toFloat() / (exactHoriz + tiltedHoriz).coerceAtLeast(1)
    val tiltedVertShare = tiltedVert.toFloat() / (exactVert + tiltedVert).coerceAtLeast(1)
    assertTrue("40% tilted within horizontal (got $tiltedHorizShare)", tiltedHorizShare in 0.32f..0.48f)
    assertTrue("40% tilted within vertical (got $tiltedVertShare)", tiltedVertShare in 0.32f..0.48f)

    // Solvability corridor holds across levels 2..15 on multiple random seeds
    for (seed in listOf(101L, 9999L, -424242L)) {
      for (lvl in 2..15) {
        val level = WaterCanvasLevelGenerator.generateLevel(lvl, WaterCanvasDifficulty.HARD, seed)
        assertTrue(
          "Level $lvl (seed=$seed) must have solvable downward corridor",
          WaterCanvasLevelGenerator.hasSolvableDownwardCorridor(
            level.glass,
            level.targetBox,
            level.obstacles,
          ),
        )
      }
    }

    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val repo = WaterCanvasRepository.getInstance(context)
    kotlinx.coroutines.runBlocking { repo.awaitInitialLoad() }
    val initialSeed = repo.state.value.levelSeed
    repo.forgetAndResetProgress()
    val resetSeed = repo.state.value.levelSeed
    assertTrue("Easter egg reset must generate a fresh random seed", resetSeed != initialSeed)
    assertEquals(1, repo.state.value.levelNumber)
  }

  @Test
  fun `pre7 in-glass water counts through Extreme, excluded only on Impossible, blocks drawing on glass or obstacles, and tracks audio cues`() {
    val repo = WaterCanvasRepository.createForTesting()
    val base = repo.state.value
    val box = base.level.targetBox

    // 1. Place the glass cup directly inside the catch box with particles still inside the cup:
    // Medium/Extreme count in-glass water, while Impossible strictly excludes water inside the glass.
    val trappedGlass =
      base.glass.copy(cx = box.centerX, cy = box.bottomY - 82f, vx = 0f, vy = 0f, angleRad = 0f)
    val insideCupParticles = WaterCanvasLevelGenerator.buildParticlesInsideGlass(trappedGlass, WATER_PARTICLE_COUNT)
    val extremeTrapped = base.copy(difficulty = WaterCanvasDifficulty.EXTREME, glass = trappedGlass, particles = insideCupParticles)
    assertEquals(
      "On Easy/Medium/Hard/Extreme, water in the cup inside catch box counts toward capture",
      WATER_PARTICLE_COUNT,
      extremeTrapped.capturedParticleCount,
    )
    val impossibleTrapped = base.copy(difficulty = WaterCanvasDifficulty.IMPOSSIBLE, glass = trappedGlass, particles = insideCupParticles)
    assertEquals(
      "On Impossible, water still inside the glass must NOT count as captured in target box",
      0,
      impossibleTrapped.capturedParticleCount,
    )

    // Stepping simulation on Impossible while glass rests inside target box with water inside it must NOT win
    var simTrapped =
      impossibleTrapped.copy(
        phase = WaterGamePhase.SIMULATING,
        strokes = listOf(WaterStroke(1L, listOf(Vec2(10f, 10f), Vec2(40f, 40f)), base.activeBrushColor)),
      )
    repeat(30) {
      if (simTrapped.phase != WaterGamePhase.SIMULATING) return@repeat
      val step = WaterCanvasPhysics.stepSimulation(simTrapped, 1f / 60f)
      simTrapped =
        simTrapped.copy(
          glass = step.glass,
          particles = step.particles,
          simulationElapsedSec = step.nextElapsedSec,
          settledSimFrames = step.nextSettledFrames,
          impossibleLossFrames = step.nextImpossibleLossFrames,
          phase = step.nextPhase,
        )
    }
    assertTrue("Trapped water inside glass on Impossible must not produce WON", simTrapped.phase != WaterGamePhase.WON)

    // 2. Starting a stroke on the glass or on a level obstacle is blocked
    repo.startStroke(Vec2(base.level.glass.cx, base.level.glass.cy))
    assertEquals(null, repo.state.value.activeStroke)

    val obs = base.level.obstacles.first()
    val obsMid = Vec2((obs.a.x + obs.b.x) * 0.5f, (obs.a.y + obs.b.y) * 0.5f)
    repo.startStroke(obsMid)
    assertEquals(null, repo.state.value.activeStroke)

    // Dragging seamlessly across an obstacle splits cleanly, resumes on the far side, and stays 1 undoable drag
    val outsidePt = Vec2(obsMid.x, obsMid.y - 95f)
    repo.startStroke(outsidePt)
    assertTrue(repo.state.value.activeStroke != null)
    repo.appendWorldPoint(Vec2(obsMid.x, obsMid.y + 95f))
    val preSeg = repo.state.value.strokes.lastOrNull()
    assertTrue("Pre-obstacle segment should commit cleanly before obstacle", preSeg != null && preSeg.points.last().y < obsMid.y)
    val resumedTip = repo.state.value.activeStroke?.points?.firstOrNull()
    assertTrue(
      "Stroke should resume on far side of obstacle midpoint (tipY=${resumedTip?.y}, obsMidY=${obsMid.y})",
      resumedTip != null && resumedTip.y > obsMid.y,
    )
    repo.finishStroke()
    assertTrue(repo.state.value.strokes.size >= 2)
    repo.undo()
    assertTrue("Single undo must remove entire cross-obstacle stroke", repo.state.value.strokes.isEmpty())
    assertEquals(0f, repo.state.value.committedInkUsed, 0.01f)

    // 3. Impossible water loss triggers LOST immediately on the very first step
    val impossibleParticles =
      List(WATER_PARTICLE_COUNT) { idx ->
        if (idx < 5) WaterParticle(box.centerX, box.bottomY - 25f)
        else WaterParticle(920f, 1750f, isLost = true)
      }
    val stepImpossible =
      WaterCanvasPhysics.stepSimulation(
        base.copy(particles = impossibleParticles, phase = WaterGamePhase.SIMULATING),
        1f / 60f,
      )
    assertEquals(WaterGamePhase.LOST, stepImpossible.nextPhase)

    // 4. Resting glass on a flat shelf must NOT prematurely trigger failure
    val cupBottomY = base.level.glass.cy + base.level.glass.halfH
    val flatCatcher =
      WaterStroke(
        id = 77L,
        points = listOf(Vec2(base.level.glass.cx - 160f, cupBottomY + 24f), Vec2(base.level.glass.cx + 160f, cupBottomY + 24f)),
        color = base.activeBrushColor,
      )
    var frozenGlassState =
      base.copy(
        strokes = listOf(flatCatcher),
        phase = WaterGamePhase.SIMULATING,
      )
    repeat(90) {
      if (frozenGlassState.phase != WaterGamePhase.SIMULATING) return@repeat
      val step = WaterCanvasPhysics.stepSimulation(frozenGlassState, 1f / 60f)
      frozenGlassState =
        frozenGlassState.copy(
          glass = step.glass,
          particles = step.particles,
          simulationElapsedSec = step.nextElapsedSec,
          settledSimFrames = step.nextSettledFrames,
          impossibleLossFrames = step.nextImpossibleLossFrames,
          phase = step.nextPhase,
        )
    }
    assertEquals(
      "Stopped glass must not trigger aggressive loss",
      WaterGamePhase.SIMULATING,
      frozenGlassState.phase,
    )

    // 5. Audio synthesis & host cue triggers
    assertTrue(WaterCanvasAudio.buildCueSamples(WaterAudioCue.PLAY_POPUP).isNotEmpty())
    assertTrue(WaterCanvasAudio.buildCueSamples(WaterAudioCue.WIN_POPUP).isNotEmpty())
    assertTrue(WaterCanvasAudio.buildCueSamples(WaterAudioCue.LOSS_POPUP).isNotEmpty())
    WaterCanvasAudio.setAmbientMusicActive(true)
    assertTrue(WaterCanvasAudio.isMusicDesiredActiveForTest)
    WaterCanvasAudio.setAmbientMusicActive(false)
    assertFalse(WaterCanvasAudio.isMusicDesiredActiveForTest)
  }

  @Test
  fun `pre5 and pre6 keep stopped glass simulating, fade music cleanly, persist Sound settings, and compose 3-minute song`() {
    // 1. Verify 8s slow fade-in, 2s exit fade-out & predictive back 0..1 attenuation
    assertEquals(8.0f, WaterCanvasAudio.MUSIC_FADE_IN_SEC, 0.01f)
    assertEquals(2.0f, WaterCanvasAudio.MUSIC_FADE_OUT_SEC, 0.01f)
    assertEquals(180.0f, WaterCanvasAudio.AMBIENT_SONG_DURATION_SEC, 0.01f)
    val timeline = WaterCanvasAudio.buildAmbientTimelineEvents()
    assertTrue("3-minute composition must span all 6 sections", timeline.map { it.sectionIndex }.distinct().size == 6)
    assertTrue("Timeline should contain varied timbres", timeline.map { it.timbre }.distinct().size >= 3)
    assertTrue("Timeline events should extend into final 30s movement", timeline.maxOf { it.startSec } >= 160f)
    assertTrue("Ambient music must stay in warm mid-register <= 587.5Hz", timeline.maxOf { it.freqHz } <= 587.5f)

    WaterCanvasAudio.setVolumes(musicVolume = 0.5f, sfxVolume = 0.5f)
    WaterCanvasAudio.setAmbientMusicActive(true)
    assertEquals(0.5f, WaterCanvasAudio.effectiveMusicGainFractionForTest(), 0.01f)
    WaterCanvasAudio.setPredictiveBackProgress(0.5f)
    assertEquals(0.25f, WaterCanvasAudio.effectiveMusicGainFractionForTest(), 0.01f)
    WaterCanvasAudio.setPredictiveBackProgress(1.0f)
    assertEquals(0.0f, WaterCanvasAudio.effectiveMusicGainFractionForTest(), 0.001f)
    WaterCanvasAudio.setPredictiveBackProgress(0.0f)
    assertEquals(0.5f, WaterCanvasAudio.effectiveMusicGainFractionForTest(), 0.01f)
    WaterCanvasAudio.setAmbientMusicActive(false)

    // 2. Verify louder Win/Loss cues at default 50% volume & full scale at 100%
    val winDefaultPeak = WaterCanvasAudio.buildCueSamples(WaterAudioCue.WIN_POPUP).maxOf { abs(it.toInt()) }
    val lossDefaultPeak = WaterCanvasAudio.buildCueSamples(WaterAudioCue.LOSS_POPUP).maxOf { abs(it.toInt()) }
    assertTrue("Win cue at 50% must be audible and boosted (peak=$winDefaultPeak)", winDefaultPeak > 11_000)
    assertTrue("Loss cue at 50% must be audible and boosted (peak=$lossDefaultPeak)", lossDefaultPeak > 11_000)
    assertEquals(0, WaterCanvasAudio.buildCueSamples(WaterAudioCue.WIN_POPUP, sfxVolume = 0f).maxOf { abs(it.toInt()) })

    // 3. Repository volume & mute logic (including mute remembering non-zero level & zero-slider unmuting to 50%)
    val repo = WaterCanvasRepository.createForTesting()
    assertEquals(DEFAULT_WATER_SOUND_VOLUME_PERCENT, repo.state.value.backgroundMusicVolumePercent)
    assertEquals(DEFAULT_WATER_SOUND_VOLUME_PERCENT, repo.state.value.soundEffectsVolumePercent)
    assertFalse(repo.state.value.isBackgroundMusicMuted)
    assertFalse(repo.state.value.isSoundEffectsMuted)

    repo.setBackgroundMusicVolumePercent(78)
    assertEquals(78, repo.state.value.backgroundMusicVolumePercent)
    repo.toggleBackgroundMusicMute()
    assertEquals(0, repo.state.value.backgroundMusicVolumePercent)
    assertTrue(repo.state.value.isBackgroundMusicMuted)
    repo.toggleBackgroundMusicMute()
    assertEquals(78, repo.state.value.backgroundMusicVolumePercent)
    assertFalse(repo.state.value.isBackgroundMusicMuted)

    // Dragging slider to 0 switches icon/status to muted, and unmuting returns to 50% default
    repo.setBackgroundMusicVolumePercent(0)
    assertTrue(repo.state.value.isBackgroundMusicMuted)
    repo.toggleBackgroundMusicMute()
    assertEquals(50, repo.state.value.backgroundMusicVolumePercent)
    assertFalse(repo.state.value.isBackgroundMusicMuted)

    repo.setSoundEffectsVolumePercent(84)
    repo.toggleSoundEffectsMute()
    assertEquals(0, repo.state.value.soundEffectsVolumePercent)
    assertTrue(repo.state.value.isSoundEffectsMuted)
    repo.toggleSoundEffectsMute()
    assertEquals(84, repo.state.value.soundEffectsVolumePercent)
    repo.setSoundEffectsVolumePercent(0)
    assertTrue(repo.state.value.isSoundEffectsMuted)
    repo.toggleSoundEffectsMute()
    assertEquals(50, repo.state.value.soundEffectsVolumePercent)

    // Reset Sound controls back to defaults for UI verification
    repo.setBackgroundMusicVolumePercent(50)
    repo.setSoundEffectsVolumePercent(50)
    repo.markIntroSeen()

    // 4. WaterCanvasSettingsModal displays Sound group below Game with working inline mute buttons & sliders
    composeTestRule.setContent {
      ScreenCanvasTheme {
        WaterCanvasHost(
          visible = true,
          disableBlur = true,
          repository = repo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_canvas_settings_group_game").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_settings_group_sound_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    val gameBounds = composeTestRule.onNodeWithTag("water_canvas_settings_group_game").getUnclippedBoundsInRoot()
    val soundBounds = composeTestRule.onNodeWithTag("water_canvas_settings_group_sound").getUnclippedBoundsInRoot()
    assertTrue("Sound category must appear below Game (gameTop=${gameBounds.top}, soundTop=${soundBounds.top})", soundBounds.top > gameBounds.top)

    composeTestRule.onNodeWithTag("water_sound_bg_music_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_sound_bg_music_percent").performScrollTo().assertTextEquals("50%")
    composeTestRule.onNodeWithTag("water_sound_bg_music_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unmuted"))
    composeTestRule.onNodeWithTag("water_sound_sfx_percent").performScrollTo().assertTextEquals("50%")
    composeTestRule.onNodeWithTag("water_sound_sfx_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unmuted"))

    // Mute Background Music at custom 80% -> goes to 0% & Muted -> Unmute returns to 80%
    composeTestRule.runOnUiThread { repo.setBackgroundMusicVolumePercent(80) }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_sound_bg_music_percent").performScrollTo().assertTextEquals("80%")
    composeTestRule.onNodeWithTag("water_sound_bg_music_mute_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_sound_bg_music_percent").performScrollTo().assertTextEquals("0%")
    composeTestRule.onNodeWithTag("water_sound_bg_music_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Muted"))
    composeTestRule.onNodeWithTag("water_sound_bg_music_mute_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_sound_bg_music_percent").performScrollTo().assertTextEquals("80%")
    composeTestRule.onNodeWithTag("water_sound_bg_music_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unmuted"))

    // Setting Sound Effects slider to 0% -> button updates to Muted -> clicking Unmute restores 50%
    composeTestRule.onNodeWithTag("water_sound_sfx_slider").performScrollTo().performTouchInput {
      down(center)
      moveTo(Offset(left - 40f, centerY), delayMillis = 40L)
      up()
    }
    composeTestRule.waitForIdle()
    assertEquals(0, repo.state.value.soundEffectsVolumePercent)
    composeTestRule.onNodeWithTag("water_sound_sfx_percent").performScrollTo().assertTextEquals("0%")
    composeTestRule.onNodeWithTag("water_sound_sfx_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Muted"))
    composeTestRule.onNodeWithTag("water_sound_sfx_mute_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(50, repo.state.value.soundEffectsVolumePercent)
    composeTestRule.onNodeWithTag("water_sound_sfx_percent").performScrollTo().assertTextEquals("50%")
    composeTestRule.onNodeWithTag("water_sound_sfx_mute_button").performScrollTo()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unmuted"))
  }

  @Test
  fun `pre8 opening difficulty Learn More and color picker with live blur enabled renders without nested blur crash`() {
    val repo = WaterCanvasRepository.createForTesting()
    repo.markIntroSeen()

    composeTestRule.setContent {
      ScreenCanvasTheme {
        WaterCanvasHost(
          visible = true,
          disableBlur = false,
          repository = repo,
          onRequestClose = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_canvas_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_canvas_settings_popup").assertIsDisplayed()

    composeTestRule.onNodeWithTag("water_canvas_settings_group_game_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_difficulty_learn_more_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("water_difficulty_info_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_difficulty_info_ok_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_difficulty_info_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("water_canvas_settings_popup").assertIsDisplayed()

    // Also verify Brush custom color picker modal stacked over Settings works cleanly with blur enabled
    composeTestRule.onNodeWithTag("water_canvas_settings_group_brush_header").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("water_brush_custom_color_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("color_picker_dialog").assertIsDisplayed()
  }

  @Test
  fun `pre8 BackdropCaptureState re-entrancy guard prevents recursive layer recording crash`() {
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val backdrop = rememberBackdropCaptureState()
        Box(
          modifier =
            Modifier.size(200.dp)
              .captureBackdrop(state = backdrop, active = true),
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = true,
                  shape = RoundedCornerShape(16.dp),
                ),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `pre10 scales catch box height by width, adds curves and moving boxes L46+, supports seamless multi-segment obstacle strokes, and computes flowing water SFX`() {
    // 1. Dynamic catch-box height maintains proportional water capacity so dashed threshold sits below rim
    val narrowHeight = com.sc.watercanvas.computeTargetCatchBoxHeight(132f)
    val wideHeight = com.sc.watercanvas.computeTargetCatchBoxHeight(220f)
    assertTrue("Narrower box ($narrowHeight) must be taller than wider box ($wideHeight)", narrowHeight > wideHeight)

    val impossibleBox = WaterCanvasLevelGenerator.generateLevel(1, WaterCanvasDifficulty.IMPOSSIBLE).targetBox
    val easyBox = WaterCanvasLevelGenerator.generateLevel(1, WaterCanvasDifficulty.EASY).targetBox
    assertTrue(impossibleBox.height > easyBox.height)

    // 2. Procedural levels include curved obstacles, circles, rare 0-obstacle roll, and L46+ oscillating target boxes
    val sampleLevels = (2..65).map { WaterCanvasLevelGenerator.generateLevel(it, WaterCanvasDifficulty.MEDIUM, levelSeed = 4242L) }
    assertTrue("Generated levels should include CurvedObstacle shapes", sampleLevels.any { it.curvedObstacles.isNotEmpty() })
    assertTrue(
      "Generated levels should include 1..3 CircleObstacle shapes unless full empty roll",
      sampleLevels.all {
        it.circles.size in 1..3 ||
          (it.obstacles.isEmpty() && it.curvedObstacles.isEmpty() && it.circles.isEmpty())
      },
    )
    val l46Level = WaterCanvasLevelGenerator.generateLevel(48, WaterCanvasDifficulty.HARD, levelSeed = 4242L)
    assertTrue("Level 46+ on Hard must enable horizontally oscillating catch box", l46Level.targetBox.isMoving)
    assertTrue(l46Level.targetBox.sweptMinX >= l46Level.targetBox.width * 0.5f)
    assertTrue(l46Level.targetBox.sweptMaxX <= com.sc.watercanvas.WATER_WORLD_WIDTH - l46Level.targetBox.width * 0.5f)

    // Verify physics moves oscillating box over time without escaping swept bounds
    var simBoxState =
      WaterCanvasRepository.createForTesting().state.value.copy(
        level = l46Level,
        targetBox = l46Level.targetBox,
        glass = l46Level.glass,
        particles = l46Level.initialParticles,
        phase = WaterGamePhase.SIMULATING,
      )
    val startBoxX = simBoxState.targetBox.centerX
    repeat(20) {
      val step = WaterCanvasPhysics.stepSimulation(simBoxState, 1f / 60f)
      simBoxState =
        simBoxState.copy(
          glass = step.glass,
          targetBox = step.targetBox,
          particles = step.particles,
          simulationElapsedSec = step.nextElapsedSec,
          phase = step.nextPhase,
        )
    }
    assertTrue(
      "L46+ moving box must translate horizontally during simulation (start=$startBoxX, now=${simBoxState.targetBox.centerX})",
      abs(simBoxState.targetBox.centerX - startBoxX) > 1f,
    )

    // 3. Cross-circle continuous drag splits & restores via single undo/redo
    val repo = WaterCanvasRepository.createForTesting()
    val circle = repo.state.value.level.circles.first()
    repo.startStroke(Vec2(circle.center.x, circle.center.y - circle.radius - 60f))
    repo.appendWorldPoint(Vec2(circle.center.x, circle.center.y + circle.radius + 60f))
    repo.finishStroke()
    assertTrue("Cross-circle stroke splits into entry + exit segments", repo.state.value.strokes.size >= 2)
    repo.undo()
    assertTrue("Single undo removes all segments from cross-circle drag", repo.state.value.strokes.isEmpty())
    repo.redo()
    assertTrue("Single redo restores all segments from cross-circle drag", repo.state.value.strokes.size >= 2)

    // 4. Flowing water sound intensity drives WaterCanvasAudio test state during simulation
    val flowingStep =
      WaterCanvasPhysics.stepSimulation(
        simBoxState.copy(
          particles = List(WATER_PARTICLE_COUNT) { idx ->
            WaterParticle(
              x = 400f + (idx % 8) * 18f,
              y = 500f + (idx / 8) * 18f,
              vx = 40f,
              vy = 220f,
            )
          },
          phase = WaterGamePhase.SIMULATING,
        ),
        1f / 60f,
      )
    assertTrue("Rapidly moving water droplets must emit positive flowing sound intensity", flowingStep.flowingSoundIntensity > 0f)
    WaterCanvasAudio.setFlowingWaterIntensity(flowingStep.flowingSoundIntensity)
    assertEquals(flowingStep.flowingSoundIntensity.coerceIn(0f, 1f), WaterCanvasAudio.lastFlowingWaterIntensityForTest, 0.001f)
    WaterCanvasAudio.setFlowingWaterIntensity(0f)
  }

  @Test
  fun `pre11 FlowingWaterSynthState generates natural stream and bubble PCM while renderWaterCanvasSnapshotBitmap produces static menu backdrop`() {
    // 1. FlowingWaterSynthState produces realistic non-silent, varied stream + bubble waveforms
    val synth = WaterCanvasAudio.FlowingWaterSynthState(sampleRate = 44_100)
    val silentBuf = ShortArray(2048)
    synth.renderChunk(silentBuf, count = silentBuf.size, rawTarget = 0f, effectiveVol = 1f)
    assertTrue("Zero flowing intensity must remain silent", silentBuf.all { it.toInt() == 0 })

    val gentleBuf = ShortArray(8192)
    synth.renderChunk(gentleBuf, count = gentleBuf.size, rawTarget = 0.45f, effectiveVol = 0.85f)
    val rushingBuf = ShortArray(8192)
    synth.renderChunk(rushingBuf, count = rushingBuf.size, rawTarget = 0.95f, effectiveVol = 0.85f)
    val gentlePeak = gentleBuf.maxOf { abs(it.toInt()) }
    val rushingPeak = rushingBuf.maxOf { abs(it.toInt()) }
    assertTrue("Gentle water stream must produce audible signal (peak=$gentlePeak)", gentlePeak > 40)
    assertTrue("Rushing water stream ($rushingPeak) must exceed gentle stream ($gentlePeak)", rushingPeak > gentlePeak)

    // 2. renderWaterCanvasSnapshotBitmap renders 1 static frame offscreen without mounting live simulation
    val repo = WaterCanvasRepository.createForTesting()
    val snap =
      renderWaterCanvasSnapshotBitmap(
        widthPx = 412,
        heightPx = 915,
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        uiState = repo.state.value,
        primaryObstacleColor = Color(0xFF4F46E5),
        onSurfaceColor = Color(0xFF1E293B),
        surfaceContainerHighColor = Color(0xFFE2E8F0),
        surfaceContainerHighestColor = Color(0xFFCBD5E1),
        errorColor = Color(0xFFDC2626),
        tertiaryColor = Color(0xFF0D9488),
        outlineVariantColor = Color(0xFF94A3B8),
      )!!
    assertTrue("Snapshot width must be positive", snap.width in 64..412)
    assertTrue("Snapshot height must be positive", snap.height in 64..915)

    // 3. 1:1 liveBackdropBlur renders cleanly without crash
    composeTestRule.setContent {
      ScreenCanvasTheme {
        val backdrop = rememberBackdropCaptureState()
        Box(
          modifier =
            Modifier.size(200.dp)
              .captureBackdrop(state = backdrop, active = true),
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = true,
                  shape = RoundedCornerShape(16.dp),
                ),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
  }

  @Test
  @Config(qualifiers = "w800dp-h480dp-land")
  fun `rc1 Water Canvas landscape mode shows Quit overlay, keeps left close rail, pauses sim, and snapshot respects exact reserves`() {
    val repo = WaterCanvasRepository.createForTesting()
    repo.markIntroSeen()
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

    composeTestRule.onNodeWithTag("water_canvas_landscape_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_top_bar").assertIsDisplayed()
    val railBounds = composeTestRule.onNodeWithTag("water_canvas_top_bar").getUnclippedBoundsInRoot()
    assertTrue("Landscape Water top bar must render as left-docked rail (width=${railBounds.right - railBounds.left})", railBounds.right - railBounds.left < 140.dp)
    composeTestRule.onNodeWithTag("water_canvas_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("water_canvas_landscape_quit_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, closeCount)

    // Snapshot with measured top/bottom reserve overrides aligns cleanly with live computeWaterWorldTransform
    val snap =
      renderWaterCanvasSnapshotBitmap(
        widthPx = 412,
        heightPx = 915,
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        uiState = repo.state.value,
        primaryObstacleColor = Color(0xFF4F46E5),
        onSurfaceColor = Color(0xFF1E293B),
        surfaceContainerHighColor = Color(0xFFE2E8F0),
        surfaceContainerHighestColor = Color(0xFFCBD5E1),
        errorColor = Color(0xFFDC2626),
        tertiaryColor = Color(0xFF0D9488),
        outlineVariantColor = Color(0xFF94A3B8),
        topReserveOverridePx = 112f,
        bottomReserveOverridePx = 148f,
      )
    assertTrue("Snapshot with explicit reserves must succeed", snap != null && snap.width == 412 && snap.height == 915)
  }

  @Test
  fun `rc2 Water Canvas back gesture cancels active or recent edge stroke and refunds 100 percent ink`() {
    val repo = WaterCanvasRepository.createForTesting()
    val initialRemaining = repo.state.value.remainingInk

    // 1. Active edge drag canceled mid-gesture -> full ink refunded
    repo.startStroke(Vec2(12f, 400f))
    repo.markActiveStrokeStartedFromEdge()
    repo.appendWorldPoint(Vec2(40f, 460f))
    repo.appendWorldPoint(Vec2(75f, 520f))
    assertTrue("Stroke must consume ink while dragging", repo.state.value.remainingInk < initialRemaining)
    repo.cancelActiveOrRecentEdgeStroke(nowMs = 1_000L)
    assertEquals(initialRemaining, repo.state.value.remainingInk, 0.01f)
    assertTrue(repo.state.value.strokes.isEmpty())

    // 2. Just-committed edge stroke canceled within 850ms window -> removed and 100% ink refunded
    repo.startStroke(Vec2(980f, 400f))
    repo.markActiveStrokeStartedFromEdge()
    repo.appendWorldPoint(Vec2(920f, 480f))
    repo.appendWorldPoint(Vec2(850f, 550f))
    repo.finishStroke(nowMs = 2_000L)
    assertEquals(1, repo.state.value.strokes.size)
    assertTrue(repo.state.value.remainingInk < initialRemaining)
    repo.cancelActiveOrRecentEdgeStroke(nowMs = 2_400L)
    assertEquals(initialRemaining, repo.state.value.remainingInk, 0.01f)
    assertTrue(repo.state.value.strokes.isEmpty())
    assertTrue(repo.state.value.undoHistory.isEmpty())

    // 3. Non-edge normal stroke is never removed by back cancellation
    repo.startStroke(Vec2(400f, 400f))
    repo.appendWorldPoint(Vec2(480f, 460f))
    repo.appendWorldPoint(Vec2(560f, 520f))
    repo.finishStroke(nowMs = 3_000L)
    assertEquals(1, repo.state.value.strokes.size)
    val inkAfterNormal = repo.state.value.remainingInk
    repo.cancelActiveOrRecentEdgeStroke(nowMs = 3_200L)
    assertEquals(1, repo.state.value.strokes.size)
    assertEquals(inkAfterNormal, repo.state.value.remainingInk, 0.01f)
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `rc3 WaterCanvasRepository defers IO load until ensureLoaded and static snapshot renders full chrome instead of blank circles`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val lazyRepo = WaterCanvasRepository.createForTesting(context)
    assertFalse(
      "Context-backed WaterCanvasRepository must defer DataStore/level init on construction",
      lazyRepo.isInitialLoadStartedForTesting(),
    )
    lazyRepo.ensureLoaded()
    assertTrue(
      "ensureLoaded must initiate WaterCanvasRepository initialization",
      lazyRepo.isInitialLoadStartedForTesting(),
    )
    kotlinx.coroutines.runBlocking { lazyRepo.awaitInitialLoad() }

    val bgArgb = Color.White.toArgb()
    val primaryColor = Color(0xFF3949AB)
    val surfaceHighColor = Color(0xFFE8EAF6)
    val surfaceHighestColor = Color(0xFFD5DAE8)
    val snap =
      renderWaterCanvasSnapshotBitmap(
        widthPx = 800,
        heightPx = 1600,
        density = Density(2f),
        layoutDirection = LayoutDirection.Ltr,
        uiState =
          WaterCanvasUiState(
            canvasBackgroundColor = Color.White,
            isDarkTheme = false,
            strokes =
              listOf(
                WaterStroke(
                  id = 1L,
                  points = listOf(Vec2(120f, 300f), Vec2(320f, 300f)),
                  color = Color.Blue,
                )
              ),
            undoHistory = listOf(emptyList()),
          ),
        primaryObstacleColor = primaryColor,
        onSurfaceColor = Color(0xFF1A1C1E),
        surfaceContainerHighColor = surfaceHighColor,
        surfaceContainerHighestColor = surfaceHighestColor,
        errorColor = Color(0xFFBA1A1A),
        tertiaryColor = Color(0xFF006A60),
        outlineVariantColor = Color(0xFF74777F),
        primaryContainerColor = Color(0xFFDDE1FF),
        onPrimaryContainerColor = Color(0xFF00105C),
        onPrimaryColor = Color.White,
        secondaryColor = Color(0xFF5B5D72),
        onSecondaryColor = Color.White,
        secondaryContainerColor = Color(0xFFE0E0F9),
        onSecondaryContainerColor = Color(0xFF181A2C),
        onSurfaceVariantColor = Color(0xFF44474F),
      )!!
    val bmp = snap.asAndroidBitmap()
    val w = bmp.width
    val h = bmp.height
    assertEquals("Snapshot must render 1:1 native width up to 2560px", 800, w)
    assertEquals("Snapshot must render 1:1 native height up to 2560px", 1600, h)

    // 1. Top bar band is rendered across the top (POPUP_BLUR_ACTIVE_ALPHA = 70% surfaceContainerHighColor over white bg)
    val expectedTopRed = ((0xE8 * 0.70f) + (0xFF * 0.30f)).toInt()
    var topBarMatches = 0
    for (x in (w / 4)..(w * 3 / 4) step 8) {
      val px = bmp.getPixel(x, 20)
      if (px != bgArgb && abs(android.graphics.Color.red(px) - expectedTopRed) <= 4) {
        topBarMatches++
      }
    }
    assertTrue("Snapshot must draw authentic top bar surface across header (matches=$topBarMatches)", topBarMatches >= 10)

    // 2. Bottom floating capsule renders a wide primary-colored Proceed pill on the right half
    //    and non-blank circular icon controls on the left half.
    val capsuleCenterY = h - 84 // (12 + 30)dp * 2.0f native density
    var proceedPrimaryColumns = 0
    for (x in (w / 2) until w - 40) {
      val px = bmp.getPixel(x, capsuleCenterY)
      if (px == primaryColor.toArgb() || px == Color.White.toArgb()) {
        if (bmp.getPixel(x, capsuleCenterY - 12) == primaryColor.toArgb() ||
          bmp.getPixel(x, capsuleCenterY + 12) == primaryColor.toArgb()
        ) {
          proceedPrimaryColumns++
        }
      }
    }
    assertTrue(
      "Snapshot bottom controls must include wide primary Proceed pill (widthCols=$proceedPrimaryColumns)",
      proceedPrimaryColumns >= 80,
    )

    // Verify left action circle buttons contain rendered foreground glyph pixels (not empty uniform circles)
    var leftDarkGlyphPixels = 0
    for (y in (capsuleCenterY - 22)..(capsuleCenterY + 22) step 2) {
      for (x in 120..(w / 2) step 2) {
        val c = bmp.getPixel(x, y)
        val r = android.graphics.Color.red(c)
        if (r < 0xB0) {
          leftDarkGlyphPixels++
        }
      }
    }
    assertTrue(
      "Snapshot Undo/Redo/Reset circle buttons must draw Material vector glyphs rather than blank circles (glyphPx=$leftDarkGlyphPixels)",
      leftDarkGlyphPixels >= 15,
    )
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `rc4 renderWaterCanvasSnapshotBitmap renders exact blur-off solid chrome and topbar Material vector button glyphs`() {
    val primaryColor = Color(0xFF3949AB)
    val secondaryColor = Color(0xFF5B5D72)
    val secondaryContainerColor = Color(0xFFE0E0F9)
    val surfaceHighColor = Color(0xFFE8EAF6)
    val snap =
      renderWaterCanvasSnapshotBitmap(
        widthPx = 800,
        heightPx = 1600,
        density = Density(2f),
        layoutDirection = LayoutDirection.Ltr,
        uiState = WaterCanvasUiState(canvasBackgroundColor = Color.White, isDarkTheme = false),
        primaryObstacleColor = primaryColor,
        onSurfaceColor = Color(0xFF1A1C1E),
        surfaceContainerHighColor = surfaceHighColor,
        surfaceContainerHighestColor = Color(0xFFD5DAE8),
        errorColor = Color(0xFFBA1A1A),
        tertiaryColor = Color(0xFF006A60),
        outlineVariantColor = Color(0xFF74777F),
        primaryContainerColor = Color(0xFFDDE1FF),
        onPrimaryContainerColor = Color(0xFF00105C),
        onPrimaryColor = Color.White,
        secondaryColor = secondaryColor,
        onSecondaryColor = Color.White,
        secondaryContainerColor = secondaryContainerColor,
        onSecondaryContainerColor = Color(0xFF181A2C),
        onSurfaceVariantColor = Color(0xFF44474F),
        disableBlur = true,
      )!!
    val bmp = snap.asAndroidBitmap()
    assertEquals(800, bmp.width)
    assertEquals(1600, bmp.height)

    // With disableBlur = true, top bar renders at 100% surfaceHighColor
    assertEquals(surfaceHighColor.toArgb(), bmp.getPixel(400, 20))

    // Right-side 48dp circular buttons (Settings & ArrowUpward) sit at y = 68px (34dp * 2)
    // and contain both their container circles and their Material vector icon glyphs.
    val topRowCy = 68
    var settingsContainerCols = 0
    var settingsGlyphPixels = 0
    var closeContainerCols = 0
    var closeGlyphPixels = 0
    for (x in 520 until bmp.width) {
      val px = bmp.getPixel(x, topRowCy)
      if (px == secondaryContainerColor.toArgb()) settingsContainerCols++
      if (px == Color(0xFF181A2C).toArgb()) settingsGlyphPixels++
      if (px == secondaryColor.toArgb()) closeContainerCols++
      if (px == Color.White.toArgb()) closeGlyphPixels++
    }
    assertTrue("Topbar Settings button must span full 48dp circle (cols=$settingsContainerCols)", settingsContainerCols >= 30)
    assertTrue("Topbar Settings button must render solid Material Settings vector (glyphPx=$settingsGlyphPixels)", settingsGlyphPixels >= 4)
    assertTrue("Topbar Close button must span full 48dp circle (cols=$closeContainerCols)", closeContainerCols >= 30)
    assertTrue("Topbar Close button must render Material ArrowUpward vector (glyphPx=$closeGlyphPixels)", closeGlyphPixels >= 2)
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `v2_0_0 Water Canvas default first-entry snapshot reserves and rendered world match live WaterCanvasHost`() {
    val repo = WaterCanvasRepository.createForTesting()
    repo.markIntroSeen()
    var measuredTop = -1f
    var measuredBottom = -1f
    var statusBarTopPx = 0f
    var navBarBottomPx = 0f
    var densityRef: Density? = null
    var layoutDirRef: LayoutDirection? = null
    var textMeasurerRef: androidx.compose.ui.text.TextMeasurer? = null
    var typographyRef: androidx.compose.material3.Typography? = null
    var primaryColorRef = Color.Unspecified
    var onSurfaceColorRef = Color.Unspecified
    var surfaceHighRef = Color.Unspecified
    var surfaceHighestRef = Color.Unspecified
    var errorColorRef = Color.Unspecified
    var tertiaryColorRef = Color.Unspecified
    var outlineVariantRef = Color.Unspecified
    var primaryContainerRef = Color.Unspecified
    var onPrimaryContainerRef = Color.Unspecified
    var onPrimaryRef = Color.Unspecified
    var secondaryRef = Color.Unspecified
    var onSecondaryRef = Color.Unspecified
    var secondaryContainerRef = Color.Unspecified
    var onSecondaryContainerRef = Color.Unspecified
    var onSurfaceVariantRef = Color.Unspecified

    composeTestRule.setContent {
      ScreenCanvasTheme {
        densityRef = LocalDensity.current
        layoutDirRef = LocalLayoutDirection.current
        textMeasurerRef = rememberTextMeasurer()
        typographyRef = MaterialTheme.typography
        primaryColorRef = MaterialTheme.colorScheme.primary
        onSurfaceColorRef = MaterialTheme.colorScheme.onSurface
        surfaceHighRef = MaterialTheme.colorScheme.surfaceContainerHigh
        surfaceHighestRef = MaterialTheme.colorScheme.surfaceContainerHighest
        errorColorRef = MaterialTheme.colorScheme.error
        tertiaryColorRef = MaterialTheme.colorScheme.tertiary
        outlineVariantRef = MaterialTheme.colorScheme.outlineVariant
        primaryContainerRef = MaterialTheme.colorScheme.primaryContainer
        onPrimaryContainerRef = MaterialTheme.colorScheme.onPrimaryContainer
        onPrimaryRef = MaterialTheme.colorScheme.onPrimary
        secondaryRef = MaterialTheme.colorScheme.secondary
        onSecondaryRef = MaterialTheme.colorScheme.onSecondary
        secondaryContainerRef = MaterialTheme.colorScheme.secondaryContainer
        onSecondaryContainerRef = MaterialTheme.colorScheme.onSecondaryContainer
        onSurfaceVariantRef = MaterialTheme.colorScheme.onSurfaceVariant
        val d = densityRef!!
        statusBarTopPx = WindowInsets.statusBars.getTop(d).toFloat()
        navBarBottomPx = WindowInsets.navigationBars.getBottom(d).toFloat()
        Box(modifier = Modifier.size(412.dp, 915.dp)) {
          WaterCanvasHost(
            visible = true,
            disableBlur = true,
            repository = repo,
            onRequestClose = {},
            onReservesMeasured = { topRes, botRes ->
              measuredTop = topRes
              measuredBottom = botRes
            },
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    val d = densityRef!!
    val layoutDir = layoutDirRef!!
    val viewW = with(d) { 412.dp.toPx() }
    val viewH = with(d) { 915.dp.toPx() }
    val uiState = repo.state.value
    val defaultReserves =
      computeWaterSnapshotDefaultReservesPx(
        viewWidthPx = viewW,
        viewHeightPx = viewH,
        density = d,
        layoutDirection = layoutDir,
        titleText = "Water Canvas",
        levelText = "Level ${uiState.levelNumber}",
        scoreText = "Score: ${uiState.score}",
        proceedText = "Proceed",
        statusBarTopPx = statusBarTopPx,
        navBarBottomPx = navBarBottomPx,
        textMeasurer = textMeasurerRef,
        typography = typographyRef!!,
      )
    assertEquals(
      "First-entry snapshot top reserve must match live WaterCanvasHost",
      measuredTop,
      defaultReserves.topReservePx,
      1.5f,
    )
    assertEquals(
      "First-entry snapshot bottom reserve must match live WaterCanvasHost",
      measuredBottom,
      defaultReserves.bottomReservePx,
      1.5f,
    )

    val horizPadPx = with(d) { 10.dp.toPx() }
    val defaultTransform =
      computeWaterWorldTransform(
        viewWidth = viewW,
        viewHeight = viewH,
        topReservePx = defaultReserves.topReservePx,
        bottomReservePx = defaultReserves.bottomReservePx,
        horizontalPadPx = horizPadPx,
      )
    val liveTransform =
      computeWaterWorldTransform(
        viewWidth = viewW,
        viewHeight = viewH,
        topReservePx = measuredTop,
        bottomReservePx = measuredBottom,
        horizontalPadPx = horizPadPx,
      )
    assertEquals("First-entry offsetY must match live game", liveTransform.offsetY, defaultTransform.offsetY, 1.0f)
    assertEquals("First-entry scale must match live game", liveTransform.scale, defaultTransform.scale, 0.005f)

    val snap =
      renderWaterCanvasSnapshotBitmap(
        widthPx = viewW.roundToInt(),
        heightPx = viewH.roundToInt(),
        density = d,
        layoutDirection = layoutDir,
        uiState = uiState,
        primaryObstacleColor = primaryColorRef,
        onSurfaceColor = onSurfaceColorRef,
        surfaceContainerHighColor = surfaceHighRef,
        surfaceContainerHighestColor = surfaceHighestRef,
        errorColor = errorColorRef,
        tertiaryColor = tertiaryColorRef,
        outlineVariantColor = outlineVariantRef,
        primaryContainerColor = primaryContainerRef,
        onPrimaryContainerColor = onPrimaryContainerRef,
        onPrimaryColor = onPrimaryRef,
        secondaryColor = secondaryRef,
        onSecondaryColor = onSecondaryRef,
        secondaryContainerColor = secondaryContainerRef,
        onSecondaryContainerColor = onSecondaryContainerRef,
        onSurfaceVariantColor = onSurfaceVariantRef,
        statusBarTopPx = statusBarTopPx,
        navBarBottomPx = navBarBottomPx,
        topReserveOverridePx = null,
        bottomReserveOverridePx = null,
        disableBlur = true,
        textMeasurer = textMeasurerRef,
        typography = typographyRef!!,
      )!!
    val bmp = snap.asAndroidBitmap()
    val boxCenterX = liveTransform.toView(Vec2(uiState.targetBox.centerX, uiState.targetBox.bottomY)).x.roundToInt()
    val expectedBoxBottomY = liveTransform.toView(Vec2(uiState.targetBox.centerX, uiState.targetBox.bottomY)).y.roundToInt()
    val bgArgb = uiState.canvasBackgroundColor.toArgb()
    var closestWallY = -1
    var bestDiff = Int.MAX_VALUE
    for (y in (expectedBoxBottomY - 12)..(expectedBoxBottomY + 12)) {
      if (y in 0 until bmp.height && bmp.getPixel(boxCenterX, y) != bgArgb) {
        val diff = abs(y - expectedBoxBottomY)
        if (diff < bestDiff) {
          bestDiff = diff
          closestWallY = y
        }
      }
    }
    assertTrue(
      "Snapshot catch box bottom wall ($closestWallY) must align with live position ($expectedBoxBottomY)",
      closestWallY >= 0 && bestDiff <= 3,
    )
  }

  @Test
  fun `v201 Water Canvas 1-in-20 roll produces both empty and circles-only variants and difficulty switch keeps obstacles`() {
    // 1. Over 600 seeded levels >= 2, ~5% (1 in 20) roll zero straight/curved obstacles, split between empty and circles-only
    val generated =
      (1L..600L).map { seed ->
        WaterCanvasLevelGenerator.generateLevel(
          levelNumber = 5,
          difficulty = WaterCanvasDifficulty.MEDIUM,
          levelSeed = seed * 31L,
        )
      }
    val allEmptyCount =
      generated.count { it.obstacles.isEmpty() && it.curvedObstacles.isEmpty() && it.circles.isEmpty() }
    val circlesOnlyCount =
      generated.count { it.obstacles.isEmpty() && it.curvedObstacles.isEmpty() && it.circles.isNotEmpty() }
    assertTrue("Expected rare 0-obstacle 0-circle levels (~1/40) across 600 seeds (got $allEmptyCount)", allEmptyCount in 3..40)
    assertTrue("Expected rare 0-obstacle circles-only levels (~1/40) across 600 seeds (got $circlesOnlyCount)", circlesOnlyCount in 3..40)

    // 2. Switching difficulty in WaterCanvasRepository preserves current level's obstacles, curvedObstacles, and circles
    val repo = WaterCanvasRepository.createForTesting()
    val initialLevel = repo.state.value.level
    val originalDiff = repo.state.value.difficulty
    val nextDiff =
      if (originalDiff == WaterCanvasDifficulty.IMPOSSIBLE) WaterCanvasDifficulty.EASY
      else WaterCanvasDifficulty.IMPOSSIBLE

    repo.setDifficulty(nextDiff)
    val updated = repo.state.value
    assertEquals(nextDiff, updated.difficulty)
    assertEquals("Obstacles must remain identical on difficulty switch", initialLevel.obstacles, updated.level.obstacles)
    assertEquals("Curved obstacles must remain identical on difficulty switch", initialLevel.curvedObstacles, updated.level.curvedObstacles)
    assertEquals("Circle obstacles must remain identical on difficulty switch", initialLevel.circles, updated.level.circles)
    assertTrue("Catch box width must still rescale for the new difficulty", initialLevel.targetBox.width != updated.targetBox.width)
  }
}
