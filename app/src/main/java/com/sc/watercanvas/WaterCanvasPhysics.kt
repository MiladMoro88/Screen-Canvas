package com.sc.watercanvas

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object WaterCanvasPhysics {

  private const val GRAVITY = 1040f
  private const val SUBSTEPS = 5
  private const val GLASS_MASS = 4.2f
  private const val GLASS_RESTITUTION = 0.22f
  private const val GLASS_FRICTION = 0.12f
  private const val PARTICLE_RESTITUTION = 0.16f
  private const val PARTICLE_FRICTION = 0.008f
  private const val PARTICLE_INTERACT_DIST = WATER_PARTICLE_RADIUS * 2.15f
  private const val MAX_SIMULATION_TIME_SEC = 14.0f

  data class PhysicsStepResult(
    val glass: GlassBody,
    val targetBox: TargetCatchBox,
    val particles: List<WaterParticle>,
    val nextElapsedSec: Float,
    val nextSettledFrames: Int,
    val nextImpossibleLossFrames: Int,
    val nextPhase: WaterGamePhase,
    val flowingSoundIntensity: Float = 0f,
  )

  fun stepSimulation(state: WaterCanvasUiState, frameDtSec: Float): PhysicsStepResult {
    if (state.phase != WaterGamePhase.SIMULATING) {
      return PhysicsStepResult(
        glass = state.glass,
        targetBox = state.targetBox,
        particles = state.particles,
        nextElapsedSec = state.simulationElapsedSec,
        nextSettledFrames = state.settledSimFrames,
        nextImpossibleLossFrames = state.impossibleLossFrames,
        nextPhase = state.phase,
        flowingSoundIntensity = 0f,
      )
    }

    val safeDt = frameDtSec.coerceIn(0.002f, 0.035f)
    val subDt = safeDt / SUBSTEPS

    // Collect fixed collision segments: straight obstacles + sampled curves + user strokes
    val fixedSegments = ArrayList<SegmentObstacle>(72)
    fixedSegments.addAll(state.level.obstacles)
    for (curve in state.level.curvedObstacles) {
      fixedSegments.addAll(curve.segments())
    }
    for (stroke in state.strokes) {
      val pts = stroke.points
      val halfW = stroke.strokeWidthWorld * 0.5f
      for (i in 0 until pts.lastIndex) {
        if (pts[i].distanceTo(pts[i + 1]) > 0.5f) {
          fixedSegments.add(SegmentObstacle(pts[i], pts[i + 1], halfW))
        }
      }
    }
    val circles = state.level.circles

    // Glass cup inertia
    val inertia =
      GLASS_MASS * (state.glass.width * state.glass.width + state.glass.height * state.glass.height) / 5.5f

    var gCx = state.glass.cx
    var gCy = state.glass.cy
    var gVx = state.glass.vx
    var gVy = state.glass.vy
    var gAngle = state.glass.angleRad
    var gOmega = state.glass.omega
    val gTopW = state.glass.topWidth
    val gBottomW = state.glass.bottomWidth
    val gH = state.glass.height

    var activeBox = state.targetBox
    var boxPhase = activeBox.oscillationPhaseRad
    val boxAmp = activeBox.oscillationAmplitude
    val boxSpeed = activeBox.oscillationSpeedRadPerSec
    val boxBaseX = activeBox.baseCenterX

    val count = state.particles.size
    val px = FloatArray(count)
    val py = FloatArray(count)
    val pvx = FloatArray(count)
    val pvy = FloatArray(count)
    val pLost = BooleanArray(count)
    for (i in 0 until count) {
      val p = state.particles[i]
      px[i] = p.x
      py[i] = p.y
      pvx[i] = p.vx
      pvy[i] = p.vy
      pLost[i] = p.isLost
    }

    val cupSegments = ArrayList<Pair<Vec2, Vec2>>(3)
    val glassRemoved = state.glassRemovedFromPhysics

    for (step in 0 until SUBSTEPS) {
      val boxVx: Float
      if (activeBox.isMoving) {
        boxPhase += boxSpeed * subDt
        val nextBoxX =
          (boxBaseX + kotlin.math.sin(boxPhase) * boxAmp).coerceIn(
            activeBox.width * 0.5f + 24f,
            WATER_WORLD_WIDTH - activeBox.width * 0.5f - 24f,
          )
        boxVx = kotlin.math.cos(boxPhase) * boxAmp * boxSpeed
        activeBox = activeBox.copy(centerX = nextBoxX, oscillationPhaseRad = boxPhase)
      } else {
        boxVx = 0f
      }
      val boxWallSegments = activeBox.wallSegments()

      // 1. Integrate glass body under gravity & subtle damping unless disappeared on Proceed
      if (!glassRemoved) {
        val glassActiveInArena = gCy <= WATER_WORLD_HEIGHT + 240f
        if (glassActiveInArena) {
          gVy += GRAVITY * subDt
          gVx *= 0.9992f
          gVy *= 0.9996f
          gOmega *= 0.994f
          gCx += gVx * subDt
          gCy += gVy * subDt
          gAngle += gOmega * subDt
        } else {
          gVx = 0f
          gVy = 0f
          gOmega = 0f
        }

        // Keep glass horizontally inside arena bounds
        val minArenaX = 18f
        val maxArenaX = WATER_WORLD_WIDTH - 18f

        val currentGlass = GlassBody(gCx, gCy, gVx, gVy, gAngle, gOmega, gTopW, gBottomW, gH)
        cupSegments.clear()
        cupSegments.addAll(currentGlass.worldWallSegments())

        // Arena side wall collisions for glass
        for ((segA, segB) in cupSegments) {
          for (corner in arrayOf(segA, segB)) {
            if (corner.x < minArenaX) {
              val pen = minArenaX - corner.x
              gCx += pen
              val ry = corner.y - gCy
              val vX = gVx - gOmega * ry
              if (vX < 0f) {
                val effInv = (1f / GLASS_MASS) + (ry * ry) / inertia
                val jn = -(1f + GLASS_RESTITUTION) * vX / effInv
                gVx += jn / GLASS_MASS
                gOmega += (-ry * jn) / inertia
              }
            } else if (corner.x > maxArenaX) {
              val pen = corner.x - maxArenaX
              gCx -= pen
              val ry = corner.y - gCy
              val vX = gVx - gOmega * ry
              if (vX > 0f) {
                val effInv = (1f / GLASS_MASS) + (ry * ry) / inertia
                val jn = -(1f + GLASS_RESTITUTION) * (-vX) / effInv
                gVx -= jn / GLASS_MASS
                gOmega += (ry * jn) / inertia
              }
            }
          }
        }

        fun resolveGlassAgainstSegment(seg: SegmentObstacle, segVx: Float) {
          val updatedGlass = GlassBody(gCx, gCy, gVx, gVy, gAngle, gOmega, gTopW, gBottomW, gH)
          val wallSegs = updatedGlass.worldWallSegments()
          val combinedR = WATER_GLASS_WALL_HALF_T + seg.halfWidth
          val combinedRSq = combinedR * combinedR
          for ((wA, wB) in wallSegs) {
            val (cGlass, cStatic, dSq) = closestPointsBetweenSegments(wA, wB, seg.a, seg.b)
            if (dSq < combinedRSq) {
              val d = sqrt(dSq.coerceAtLeast(1e-8f))
              val n =
                if (d > 1e-4f) {
                  Vec2((cGlass.x - cStatic.x) / d, (cGlass.y - cStatic.y) / d)
                } else {
                  val segDir = (seg.b - seg.a).normalized()
                  Vec2(-segDir.y, segDir.x)
                }
              val pen = combinedR - d
              gCx += n.x * pen * 0.78f
              gCy += n.y * pen * 0.78f

              val r = Vec2(cGlass.x - gCx, cGlass.y - gCy)
              val vContact = Vec2(gVx - gOmega * r.y - segVx, gVy + gOmega * r.x)
              val vn = vContact.dot(n)
              if (vn < 0f) {
                val rCrossN = r.cross(n)
                val effInv = (1f / GLASS_MASS) + (rCrossN * rCrossN) / inertia
                val jn = -(1f + GLASS_RESTITUTION) * vn / effInv.coerceAtLeast(1e-5f)
                val jVec = n * jn
                gVx += jVec.x / GLASS_MASS
                gVy += jVec.y / GLASS_MASS
                gOmega += r.cross(jVec) / inertia

                val tangent = Vec2(-n.y, n.x)
                val vt = vContact.dot(tangent)
                val rCrossT = r.cross(tangent)
                val effInvT = (1f / GLASS_MASS) + (rCrossT * rCrossT) / inertia
                val jtRaw = -vt / effInvT.coerceAtLeast(1e-5f)
                val maxJt = jn * GLASS_FRICTION
                val jt = jtRaw.coerceIn(-maxJt, maxJt)
                val jtVec = tangent * jt
                gVx += jtVec.x / GLASS_MASS
                gVy += jtVec.y / GLASS_MASS
                gOmega += r.cross(jtVec) / inertia
              }
            }
          }
        }

        // Glass vs fixed segments (user strokes + primary obstacles + curved obstacles)
        for (seg in fixedSegments) {
          resolveGlassAgainstSegment(seg, 0f)
        }
        // Glass vs potentially moving target box walls
        for (boxWall in boxWallSegments) {
          resolveGlassAgainstSegment(boxWall, boxVx)
        }

        // Glass vs circular obstacles
        for (circle in circles) {
          val updatedGlass = GlassBody(gCx, gCy, gVx, gVy, gAngle, gOmega, gTopW, gBottomW, gH)
          val wallSegs = updatedGlass.worldWallSegments()
          val combinedR = WATER_GLASS_WALL_HALF_T + circle.radius
          val combinedRSq = combinedR * combinedR
          for ((wA, wB) in wallSegs) {
            val ab = wB - wA
            val abLenSq = ab.lengthSq()
            val t =
              if (abLenSq > 1e-6f) ((circle.center - wA).dot(ab) / abLenSq).coerceIn(0f, 1f)
              else 0f
            val cGlass = Vec2(wA.x + ab.x * t, wA.y + ab.y * t)
            val dx = cGlass.x - circle.center.x
            val dy = cGlass.y - circle.center.y
            val dSq = dx * dx + dy * dy
            if (dSq < combinedRSq) {
              val d = sqrt(dSq.coerceAtLeast(1e-8f))
              val n = if (d > 1e-4f) Vec2(dx / d, dy / d) else Vec2(0f, -1f)
              val pen = combinedR - d
              gCx += n.x * pen * 0.78f
              gCy += n.y * pen * 0.78f

              val r = Vec2(cGlass.x - gCx, cGlass.y - gCy)
              val vContact = Vec2(gVx - gOmega * r.y, gVy + gOmega * r.x)
              val vn = vContact.dot(n)
              if (vn < 0f) {
                val rCrossN = r.cross(n)
                val effInv = (1f / GLASS_MASS) + (rCrossN * rCrossN) / inertia
                val jn = -(1f + GLASS_RESTITUTION) * vn / effInv.coerceAtLeast(1e-5f)
                val jVec = n * jn
                gVx += jVec.x / GLASS_MASS
                gVy += jVec.y / GLASS_MASS
                gOmega += r.cross(jVec) / inertia

                val tangent = Vec2(-n.y, n.x)
                val vt = vContact.dot(tangent)
                val rCrossT = r.cross(tangent)
                val effInvT = (1f / GLASS_MASS) + (rCrossT * rCrossT) / inertia
                val jtRaw = -vt / effInvT.coerceAtLeast(1e-5f)
                val maxJt = jn * GLASS_FRICTION
                val jt = jtRaw.coerceIn(-maxJt, maxJt)
                val jtVec = tangent * jt
                gVx += jtVec.x / GLASS_MASS
                gVy += jtVec.y / GLASS_MASS
                gOmega += r.cross(jtVec) / inertia
              }
            }
          }
        }

        // Clamp glass velocities to prevent numerical explosion
        gVx = gVx.coerceIn(-1600f, 1600f)
        gVy = gVy.coerceIn(-1600f, 1800f)
        gOmega = gOmega.coerceIn(-9f, 9f)
      }

      // 2. Integrate water particles
      for (i in 0 until count) {
        if (pLost[i]) continue
        pvy[i] += GRAVITY * subDt
        pvx[i] *= 0.9992f
        pvy[i] *= 0.9995f
        px[i] += pvx[i] * subDt
        py[i] += pvy[i] * subDt

        if (py[i] > WATER_WORLD_HEIGHT + 130f) {
          pLost[i] = true
          continue
        }
        if (px[i] < WATER_PARTICLE_RADIUS + 4f) {
          px[i] = WATER_PARTICLE_RADIUS + 4f
          if (pvx[i] < 0f) pvx[i] = -pvx[i] * 0.25f
        } else if (px[i] > WATER_WORLD_WIDTH - WATER_PARTICLE_RADIUS - 4f) {
          px[i] = WATER_WORLD_WIDTH - WATER_PARTICLE_RADIUS - 4f
          if (pvx[i] > 0f) pvx[i] = -pvx[i] * 0.25f
        }
      }

      // 3. Particle-particle fluid repulsion + viscosity (fluid cohesion & spreading)
      val minDist = PARTICLE_INTERACT_DIST
      val minDistSq = minDist * minDist
      for (i in 0 until count) {
        if (pLost[i]) continue
        for (j in i + 1 until count) {
          if (pLost[j]) continue
          val dx = px[j] - px[i]
          if (abs(dx) >= minDist) continue
          val dy = py[j] - py[i]
          if (abs(dy) >= minDist) continue
          val dSq = dx * dx + dy * dy
          if (dSq < minDistSq) {
            val d = sqrt(dSq.coerceAtLeast(1e-5f))
            val nx = if (d > 1e-3f) dx / d else 0.707f
            val ny = if (d > 1e-3f) dy / d else -0.707f
            val overlap = (minDist - d)
            val push = overlap * 0.38f
            px[i] -= nx * push
            py[i] -= ny * push
            px[j] += nx * push
            py[j] += ny * push

            val rvx = pvx[j] - pvx[i]
            val rvy = pvy[j] - pvy[i]
            val vn = rvx * nx + rvy * ny
            if (vn < 0f) {
              val imp = vn * 0.42f
              pvx[i] += nx * imp
              pvy[i] += ny * imp
              pvx[j] -= nx * imp
              pvy[j] -= ny * imp
            }
            val visc = 0.022f
            pvx[i] += rvx * visc
            pvy[i] += rvy * visc
            pvx[j] -= rvx * visc
            pvy[j] -= rvy * visc
          }
        }
      }

      // 4. Particle vs Moving Glass Cup walls
      if (!glassRemoved) {
        val postGlass = GlassBody(gCx, gCy, gVx, gVy, gAngle, gOmega, gTopW, gBottomW, gH)
        val activeCupWalls = postGlass.worldWallSegments()
        val cupContactR = WATER_PARTICLE_RADIUS + WATER_GLASS_WALL_HALF_T
        val cupContactRSq = cupContactR * cupContactR
        for (i in 0 until count) {
          if (pLost[i]) continue
          val p = Vec2(px[i], py[i])
          for ((wA, wB) in activeCupWalls) {
            val segVec = wB - wA
            val segLenSq = segVec.lengthSq()
            val t =
              if (segLenSq > 1e-6f) ((p - wA).dot(segVec) / segLenSq).coerceIn(0f, 1f)
              else 0f
            val closest = Vec2(wA.x + segVec.x * t, wA.y + segVec.y * t)
            val dx = px[i] - closest.x
            val dy = py[i] - closest.y
            val dSq = dx * dx + dy * dy
            if (dSq < cupContactRSq) {
              val d = sqrt(dSq.coerceAtLeast(1e-6f))
              val nx = if (d > 1e-3f) dx / d else 0f
              val ny = if (d > 1e-3f) dy / d else -1f
              val pen = cupContactR - d
              px[i] += nx * pen
              py[i] += ny * pen

              val rx = closest.x - gCx
              val ry = closest.y - gCy
              val wallVx = gVx - gOmega * ry
              val wallVy = gVy + gOmega * rx
              val relVx = pvx[i] - wallVx
              val relVy = pvy[i] - wallVy
              val vn = relVx * nx + relVy * ny
              if (vn < 0f) {
                val jn = -(1f + 0.14f) * vn
                pvx[i] += nx * jn
                pvy[i] += ny * jn
                val tx = -ny
                val ty = nx
                val vt = relVx * tx + relVy * ty
                pvx[i] -= tx * vt * 0.008f
                pvy[i] -= ty * vt * 0.008f
              }
            }
          }
        }
      }

      // 5. Particle vs Fixed Segments, Moving Catch Box Walls, and Circular Obstacles
      fun collideParticleWithSegment(i: Int, seg: SegmentObstacle, segVx: Float) {
        val hitR = WATER_PARTICLE_RADIUS + seg.halfWidth
        val hitRSq = hitR * hitR
        val abX = seg.b.x - seg.a.x
        val abY = seg.b.y - seg.a.y
        val abLenSq = abX * abX + abY * abY
        val t =
          if (abLenSq > 1e-6f) {
            (((px[i] - seg.a.x) * abX + (py[i] - seg.a.y) * abY) / abLenSq).coerceIn(0f, 1f)
          } else {
            0f
          }
        val cx = seg.a.x + abX * t
        val cy = seg.a.y + abY * t
        val dx = px[i] - cx
        val dy = py[i] - cy
        val dSq = dx * dx + dy * dy
        if (dSq < hitRSq) {
          val d = sqrt(dSq.coerceAtLeast(1e-6f))
          val nx = if (d > 1e-3f) dx / d else 0f
          val ny = if (d > 1e-3f) dy / d else -1f
          val pen = hitR - d
          px[i] += nx * pen
          py[i] += ny * pen

          val relVx = pvx[i] - segVx
          val relVy = pvy[i]
          val vn = relVx * nx + relVy * ny
          if (vn < 0f) {
            val jn = -(1f + PARTICLE_RESTITUTION) * vn
            pvx[i] += nx * jn
            pvy[i] += ny * jn
            val tx = -ny
            val ty = nx
            val vt = relVx * tx + relVy * ty
            pvx[i] -= tx * vt * PARTICLE_FRICTION
            pvy[i] -= ty * vt * PARTICLE_FRICTION
          }
        }
      }

      for (i in 0 until count) {
        if (pLost[i]) continue
        for (seg in fixedSegments) {
          collideParticleWithSegment(i, seg, 0f)
        }
        for (wall in boxWallSegments) {
          collideParticleWithSegment(i, wall, boxVx)
        }
        for (circle in circles) {
          val hitR = WATER_PARTICLE_RADIUS + circle.radius
          val hitRSq = hitR * hitR
          val dx = px[i] - circle.center.x
          val dy = py[i] - circle.center.y
          val dSq = dx * dx + dy * dy
          if (dSq < hitRSq) {
            val d = sqrt(dSq.coerceAtLeast(1e-6f))
            val nx = if (d > 1e-3f) dx / d else 0f
            val ny = if (d > 1e-3f) dy / d else -1f
            val pen = hitR - d
            px[i] += nx * pen
            py[i] += ny * pen
            val vn = pvx[i] * nx + pvy[i] * ny
            if (vn < 0f) {
              val jn = -(1f + PARTICLE_RESTITUTION) * vn
              pvx[i] += nx * jn
              pvy[i] += ny * jn
              val tx = -ny
              val ty = nx
              val vt = pvx[i] * tx + pvy[i] * ty
              pvx[i] -= tx * vt * PARTICLE_FRICTION
              pvy[i] -= ty * vt * PARTICLE_FRICTION
            }
          }
        }
        pvx[i] = pvx[i].coerceIn(-1500f, 1500f)
        pvy[i] = pvy[i].coerceIn(-1500f, 1800f)
      }
    }

    val updatedGlass = GlassBody(gCx, gCy, gVx, gVy, gAngle, gOmega, gTopW, gBottomW, gH)
    val updatedParticles = ArrayList<WaterParticle>(count)
    var inBoxCount = 0
    var lostCount = 0
    var outOfGlassActiveCount = 0
    var flowingMotionSum = 0f
    var maxInBoxSpeedSq = 0f
    var sumInBoxSpeedSq = 0f
    var maxSpeedSq = 0f

    for (i in 0 until count) {
      val wp = WaterParticle(px[i], py[i], pvx[i], pvy[i], pLost[i])
      updatedParticles.add(wp)
      if (wp.isLost) {
        lostCount++
      } else {
        val spdSq = wp.vx * wp.vx + wp.vy * wp.vy
        if (spdSq > maxSpeedSq) maxSpeedSq = spdSq
        val spd = sqrt(spdSq)
        if (spd > 65f) {
          flowingMotionSum += ((spd - 65f) / 420f).coerceIn(0f, 1f)
        }
        val insideGlass = !glassRemoved && updatedGlass.containsWorldPoint(wp.x, wp.y)
        if (!insideGlass) {
          outOfGlassActiveCount++
        }
        if (
          isParticleCaptured(
            wp = wp,
            glass = updatedGlass,
            targetBox = activeBox,
            difficulty = state.difficulty,
            glassRemovedFromPhysics = glassRemoved,
          )
        ) {
          inBoxCount++
          sumInBoxSpeedSq += spdSq
          if (spdSq > maxInBoxSpeedSq) maxInBoxSpeedSq = spdSq
        }
      }
    }

    val elapsed = state.simulationElapsedSec + safeDt
    val glassOffWorld = glassRemoved || gCy > WATER_WORLD_HEIGHT + 240f
    val glassDispX = updatedGlass.cx - state.glass.cx
    val glassDispY = updatedGlass.cy - state.glass.cy
    val glassDispSq = glassDispX * glassDispX + glassDispY * glassDispY
    val glassDeltaAngle = abs(updatedGlass.angleRad - state.glass.angleRad)
    val glassSpeedSq = gVx * gVx + gVy * gVy + gOmega * gOmega * 600f
    val isGlassStillByDisplacement = glassDispSq < 0.45f && glassDeltaAngle < 0.014f
    val isGlassCalm = glassOffWorld || glassSpeedSq < 4500f || isGlassStillByDisplacement
    val winThreshold = state.difficulty.winThreshold
    val capturedFraction = if (count == 0) 0f else inBoxCount.toFloat() / count.toFloat()
    val avgInBoxSpeedSq = if (inBoxCount > 0) sumInBoxSpeedSq / inBoxCount.toFloat() else Float.MAX_VALUE
    val isCalmNow =
      if (capturedFraction >= winThreshold) {
        avgInBoxSpeedSq < 4800f && maxInBoxSpeedSq < 20000f && isGlassCalm
      } else {
        maxSpeedSq < 900f && isGlassCalm
      }

    val nextSettledFrames = if (isCalmNow) state.settledSimFrames + 1 else 0
    val requiredParticlesToWin = ceil(count * winThreshold).toInt()
    val maxPossibleParticles = count - lostCount
    val isImpossible = maxPossibleParticles < requiredParticlesToWin
    val nextImpossibleFrames = if (isImpossible) state.impossibleLossFrames + 1 else 0
    val pouredWaterSettledOutside =
      outOfGlassActiveCount >= requiredParticlesToWin &&
        nextSettledFrames >= 45 &&
        capturedFraction < winThreshold &&
        elapsed >= 2.0f

    val nextPhase =
      when {
        // Win once >= difficulty threshold captured in box and fluid inside box has calmed (or held past 4.5s)
        capturedFraction >= winThreshold && (nextSettledFrames >= 12 || elapsed >= 4.5f) ->
          WaterGamePhase.WON
        // Immediate fail when remaining water cannot possibly reach target threshold
        isImpossible ->
          WaterGamePhase.LOST
        // Fail only after poured water outside the glass settles without reaching threshold
        pouredWaterSettledOutside ->
          WaterGamePhase.LOST
        // Hard simulation timeout
        elapsed >= MAX_SIMULATION_TIME_SEC ->
          if (capturedFraction >= winThreshold) WaterGamePhase.WON else WaterGamePhase.LOST
        else -> WaterGamePhase.SIMULATING
      }

    val flowingSound =
      if (nextPhase == WaterGamePhase.SIMULATING && count > 0) {
        (flowingMotionSum / (count * 0.35f)).coerceIn(0f, 1f)
      } else {
        0f
      }

    return PhysicsStepResult(
      glass = updatedGlass,
      targetBox = activeBox,
      particles = updatedParticles,
      nextElapsedSec = elapsed,
      nextSettledFrames = nextSettledFrames,
      nextImpossibleLossFrames = nextImpossibleFrames,
      nextPhase = nextPhase,
      flowingSoundIntensity = flowingSound,
    )
  }

  fun computeScoreEarned(
    levelNumber: Int,
    difficulty: WaterCanvasDifficulty,
    inkUsed: Float,
    inkLimit: Float,
    capturedFraction: Float,
  ): Int {
    val base = (120f + (levelNumber - 1) * 30f) * difficulty.scoreMultiplier
    val safeLimit = inkLimit.coerceAtLeast(1f)
    val unusedFraction = (1f - (inkUsed / safeLimit)).coerceIn(0f, 1f)
    val efficiencyFactor = 0.65f + 0.90f * unusedFraction
    val maxOver = (1f - difficulty.winThreshold).coerceAtLeast(0.01f)
    val accuracyBonus = ((capturedFraction - difficulty.winThreshold).coerceIn(0f, maxOver)) * 120f
    return max(15, (base * efficiencyFactor + accuracyBonus).roundToInt())
  }
}
