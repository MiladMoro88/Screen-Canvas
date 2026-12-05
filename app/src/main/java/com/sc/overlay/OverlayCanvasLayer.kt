package com.sc.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackEvent
import com.sc.drawing.GestureFeedbackKind
import com.sc.ui.components.DrawingStrokesCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
internal fun OverlayCanvasLayer(uiState: DrawingUiState) {
  var showHudBanner by remember { mutableStateOf(false) }
  val sparkleAnim = remember { Animatable(1f) }
  val gestureFeedbackAnim = remember { Animatable(1f) }
  val strokesAlpha by
    animateFloatAsState(
      targetValue = if (uiState.isScreenInteractable) 0.35f else 1f,
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
      label = "touchModeStrokesAlpha",
    )

  LaunchedEffect(uiState.gestureHudTimestamp) {
    if (uiState.gestureHudTimestamp > 0L && uiState.gestureHudMessage != null) {
      showHudBanner = true
      delay(1200)
      showHudBanner = false
    }
  }

  LaunchedEffect(uiState.shapeCorrectionSparkle?.id) {
    if (uiState.shapeCorrectionSparkle != null) {
      sparkleAnim.snapTo(0f)
      sparkleAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
    } else {
      sparkleAnim.snapTo(1f)
    }
  }

  LaunchedEffect(uiState.gestureFeedback?.id) {
    if (uiState.gestureFeedback != null) {
      gestureFeedbackAnim.snapTo(0f)
      gestureFeedbackAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
    } else {
      gestureFeedbackAnim.snapTo(1f)
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    DrawingStrokesCanvas(
      strokes = uiState.strokes,
      activeStroke = uiState.activeStroke,
      strokesAlpha = strokesAlpha,
      eraserCursorPosition = uiState.eraserCursorPosition,
      eraserCursorDiameterPx = uiState.currentThicknessPx,
    )

    val activeSparkle = uiState.shapeCorrectionSparkle
    val progress = sparkleAnim.value
    if (activeSparkle != null && progress < 0.99f && !uiState.isScreenInteractable) {
      Canvas(modifier = Modifier.fillMaxSize().testTag("shape_correction_sparkle_canvas")) {
        val anchors = activeSparkle.points
        if (anchors.isNotEmpty()) {
          val maxRadiusPx = 9.dp.toPx()
          val driftPx = 8.dp.toPx()
          val haloStrokePx = 1.4.dp.toPx()
          anchors.forEachIndexed { index, center ->
            val stagger = (index.coerceAtMost(4) * 0.055f)
            val localT = ((progress - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            if (localT > 0f && localT < 1f) {
              val alpha = sin(localT * PI.toFloat()).coerceIn(0f, 1f)
              val starScale =
                if (localT < 0.32f) {
                  0.35f + (localT / 0.32f) * 0.80f
                } else {
                  1.15f - ((localT - 0.32f) / 0.68f) * 0.70f
                }
              val radius = maxRadiusPx * starScale
              val innerR = radius * 0.28f
              val rotationDeg = (index * 22f) + (localT * 36f)

              rotate(degrees = rotationDeg, pivot = center) {
                val starPath =
                  Path().apply {
                    for (k in 0 until 8) {
                      val r = if (k % 2 == 0) radius else innerR
                      val angle = (k * PI.toFloat() / 4f) - (PI.toFloat() / 2f)
                      val x = center.x + cos(angle) * r
                      val y = center.y + sin(angle) * r
                      if (k == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                  }
                drawPath(
                  path = starPath,
                  color = Color.White.copy(alpha = alpha * 0.95f),
                )
                drawPath(
                  path = starPath,
                  color = activeSparkle.accentColor.copy(alpha = alpha * 0.85f),
                  style = Stroke(width = haloStrokePx),
                )
              }

              val glintAngleA = (index * 1.1f) + 0.4f
              val glintAngleB = glintAngleA + PI.toFloat() * 0.85f
              val dist = localT * driftPx
              drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = 1.7.dp.toPx() * (1f - localT * 0.4f),
                center =
                  Offset(
                    x = center.x + cos(glintAngleA) * dist,
                    y = center.y + sin(glintAngleA) * dist,
                  ),
              )
              drawCircle(
                color = activeSparkle.accentColor.copy(alpha = alpha * 0.78f),
                radius = 1.4.dp.toPx() * (1f - localT * 0.4f),
                center =
                  Offset(
                    x = center.x + cos(glintAngleB) * (dist * 0.8f),
                    y = center.y + sin(glintAngleB) * (dist * 0.8f),
                  ),
              )
            }
          }
        }
      }
    }

    val activeFeedback = uiState.gestureFeedback
    val feedbackProgress = gestureFeedbackAnim.value
    if (activeFeedback != null && feedbackProgress < 0.99f && activeFeedback.points.isNotEmpty()) {
      val feedbackAccent =
        when (activeFeedback.action) {
          GestureAction.SELECT_BRUSH -> uiState.selectedColor.copy(alpha = 1f)
          GestureAction.SELECT_HIGHLIGHTER -> uiState.selectedHighlightColor.copy(alpha = 1f)
          GestureAction.SELECT_ERASER,
          GestureAction.TOGGLE_STROKE_ERASER -> MaterialTheme.colorScheme.tertiary
          GestureAction.TOGGLE_TOUCH_MODE -> MaterialTheme.colorScheme.secondary
          GestureAction.CLEAR_CANVAS,
          GestureAction.CLOSE_OVERLAY -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.primary
        }
      Canvas(modifier = Modifier.fillMaxSize().testTag("gesture_feedback_canvas")) {
        drawFingerGestureFeedback(
          event = activeFeedback,
          progress = feedbackProgress,
          accentColor = feedbackAccent,
        )
      }
    }

    AnimatedVisibility(
      visible = showHudBanner && uiState.gestureHudMessage != null,
      enter =
        fadeIn(tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing)) +
          scaleIn(
            initialScale = 0.9f,
            animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
          ) +
          slideInVertically(
            initialOffsetY = { -it / 2 },
            animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
          ),
      exit =
        fadeOut(tween(140, easing = FastOutSlowInEasing)) +
          scaleOut(
            targetScale = 0.9f,
            animationSpec = tween(140, easing = FastOutSlowInEasing),
          ) +
          slideOutVertically(
            targetOffsetY = { -it / 2 },
            animationSpec = tween(140, easing = FastOutSlowInEasing),
          ),
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
    ) {
      val hudAlpha = hudToastContainerAlpha(uiState.overlayTransparency)
      val hudContainerColor by
        animateColorAsState(
          targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = hudAlpha),
          animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
          label = "hudToastContainerColor",
        )
      val hudBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = hudAlpha)
      val hudShadowElevation = hudToastShadowElevation(uiState.overlayTransparency)

      Surface(
        shape = CircleShape,
        color = hudContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = hudShadowElevation,
        border = BorderStroke(1.dp, hudBorderColor),
        modifier = Modifier.testTag("overlay_gesture_hud_toast"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val hudMsg = uiState.gestureHudMessage.orEmpty()
          when {
            hudMsg == "Undo" ->
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg == "Redo" ->
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg == "Canvas Cleared" ->
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Overlay: ") ->
              Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Left-to-Right") ->
              Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Stroke Eraser") ->
              Icon(
                imageVector = Icons.Rounded.LayersClear,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Shape Correction") ->
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            hudMsg.startsWith("Overlay ") ->
              Icon(
                imageVector = Icons.Rounded.UnfoldLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            uiState.isScreenInteractable ->
              Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
            uiState.selectedTool == DrawingTool.BRUSH ->
              Icon(
                imageVector = Icons.Rounded.Brush,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            uiState.selectedTool == DrawingTool.HIGHLIGHTER ->
              Icon(
                painter = painterResource(id = R.drawable.ic_highlighter_tool),
                contentDescription = null,
                tint = uiState.selectedHighlightColor,
                modifier = Modifier.size(16.dp),
              )
            else ->
              Icon(
                painter = painterResource(id = R.drawable.ic_eraser_tool),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
              )
          }
          Text(
            text = uiState.gestureHudMessage.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

internal fun DrawScope.drawFingerGestureFeedback(
  event: GestureFeedbackEvent,
  progress: Float,
  accentColor: Color,
) {
  val pts = event.points
  if (pts.isEmpty()) return

  val t = progress.coerceIn(0f, 1f)
  val easedT = 1f - (1f - t) * (1f - t)
  val envelope = sin(t * PI.toFloat()).coerceIn(0f, 1f)
  val strokeThin = 2.dp.toPx()
  val strokeBold = 3.dp.toPx()

  var cx = 0f
  var cy = 0f
  for (pt in pts) {
    cx += pt.x
    cy += pt.y
  }
  val centroid = Offset(cx / pts.size, cy / pts.size)

  fun drawFingerAnchorDot(center: Offset, scale: Float, alpha: Float) {
    drawCircle(
      color = accentColor.copy(alpha = alpha * 0.42f),
      radius = 12.dp.toPx() * scale,
      center = center,
    )
    drawCircle(
      color = Color.White.copy(alpha = alpha * 0.92f),
      radius = 5.dp.toPx() * scale,
      center = center,
    )
  }

  fun drawChevron(tip: Offset, dirX: Float, dirY: Float, sizePx: Float, alpha: Float) {
    val len = hypot(dirX, dirY).coerceAtLeast(1e-3f)
    val ux = dirX / len
    val uy = dirY / len
    val px = -uy
    val py = ux
    val wing = sizePx * 0.72f
    val back = sizePx * 0.65f
    val path =
      Path().apply {
        moveTo(tip.x - ux * back + px * wing, tip.y - uy * back + py * wing)
        lineTo(tip.x, tip.y)
        lineTo(tip.x - ux * back - px * wing, tip.y - uy * back - py * wing)
      }
    drawPath(
      path = path,
      color = accentColor.copy(alpha = alpha),
      style = Stroke(width = strokeBold, cap = StrokeCap.Round),
    )
  }

  when (event.kind) {
    GestureFeedbackKind.PINCH_IN -> {
      pts.forEach { finger ->
        val vx = centroid.x - finger.x
        val vy = centroid.y - finger.y
        val vLen = hypot(vx, vy).coerceAtLeast(1f)
        val ux = vx / vLen
        val uy = vy / vLen
        val travel = minOf(vLen * 0.42f, 28.dp.toPx()) * easedT
        val orb = Offset(finger.x + ux * travel, finger.y + uy * travel)
        val shrinkRadius = (32.dp.toPx() * (1f - easedT * 0.68f)).coerceAtLeast(6.dp.toPx())

        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.85f),
          radius = shrinkRadius,
          center = orb,
          style = Stroke(width = strokeBold),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.70f),
          radius = shrinkRadius * 0.65f,
          center = orb,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(orb, scale = 1.05f - easedT * 0.3f, alpha = envelope)
        drawChevron(
          tip = Offset(orb.x + ux * 16.dp.toPx(), orb.y + uy * 16.dp.toPx()),
          dirX = ux,
          dirY = uy,
          sizePx = 9.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.PINCH_OUT -> {
      pts.forEach { finger ->
        val vx = finger.x - centroid.x
        val vy = finger.y - centroid.y
        val vLen = hypot(vx, vy).coerceAtLeast(1f)
        val ux = vx / vLen
        val uy = vy / vLen
        val push = 24.dp.toPx() * easedT
        val orb = Offset(finger.x + ux * push, finger.y + uy * push)
        val expandRadius = 10.dp.toPx() + 30.dp.toPx() * easedT

        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = expandRadius,
          center = orb,
          style = Stroke(width = strokeBold),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.75f),
          radius = expandRadius * 0.55f,
          center = finger,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(orb, scale = 0.85f + 0.3f * envelope, alpha = envelope)
        drawChevron(
          tip = Offset(orb.x + ux * 18.dp.toPx(), orb.y + uy * 18.dp.toPx()),
          dirX = ux,
          dirY = uy,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.SWIPE_VERTICAL -> {
      val dirY = if (event.swipeDeltaY <= 0f) -1f else 1f
      val streakLen = 44.dp.toPx()
      pts.forEach { finger ->
        val glide = dirY * 22.dp.toPx() * (easedT - 0.35f)
        val center = Offset(finger.x, finger.y + glide)
        drawLine(
          color = accentColor.copy(alpha = envelope * 0.60f),
          start = Offset(finger.x, center.y - dirY * streakLen * 0.55f),
          end = Offset(finger.x, center.y + dirY * streakLen * 0.35f),
          strokeWidth = 6.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = 12.dp.toPx() + 18.dp.toPx() * easedT,
          center = center,
          style = Stroke(width = strokeBold),
        )
        drawFingerAnchorDot(center, scale = 1f, alpha = envelope)
        drawChevron(
          tip = Offset(center.x, center.y + dirY * 20.dp.toPx()),
          dirX = 0f,
          dirY = dirY,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.SWIPE_HORIZONTAL -> {
      val dirX = if (event.swipeDeltaX <= 0f) -1f else 1f
      val streakLen = 44.dp.toPx()
      pts.forEach { finger ->
        val glide = dirX * 22.dp.toPx() * (easedT - 0.35f)
        val center = Offset(finger.x + glide, finger.y)
        drawLine(
          color = accentColor.copy(alpha = envelope * 0.60f),
          start = Offset(center.x - dirX * streakLen * 0.55f, finger.y),
          end = Offset(center.x + dirX * streakLen * 0.35f, finger.y),
          strokeWidth = 6.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.88f),
          radius = 12.dp.toPx() + 18.dp.toPx() * easedT,
          center = center,
          style = Stroke(width = strokeBold),
        )
        drawFingerAnchorDot(center, scale = 1f, alpha = envelope)
        drawChevron(
          tip = Offset(center.x + dirX * 20.dp.toPx(), center.y),
          dirX = dirX,
          dirY = 0f,
          sizePx = 10.dp.toPx(),
          alpha = envelope,
        )
      }
    }

    GestureFeedbackKind.HOLD_CHORD -> {
      pts.forEachIndexed { idx, finger ->
        val haloRadius = 16.dp.toPx() + 22.dp.toPx() * easedT
        val sweep = (220f + 140f * easedT).coerceAtMost(360f)
        val startDeg = -90f + idx * 45f + easedT * 90f
        drawArc(
          color = accentColor.copy(alpha = envelope * 0.92f),
          startAngle = startDeg,
          sweepAngle = sweep,
          useCenter = false,
          topLeft = Offset(finger.x - haloRadius, finger.y - haloRadius),
          size = Size(haloRadius * 2f, haloRadius * 2f),
          style = Stroke(width = strokeBold, cap = StrokeCap.Round),
        )
        drawCircle(
          color = Color.White.copy(alpha = envelope * 0.72f),
          radius = 10.dp.toPx() + 14.dp.toPx() * easedT,
          center = finger,
          style = Stroke(width = strokeThin),
        )
        drawFingerAnchorDot(finger, scale = 1.1f * (1f - t * 0.25f), alpha = envelope)
      }
    }

    GestureFeedbackKind.TAP_CHORD -> {
      val waveCount = event.tapCount.coerceIn(1, 3)
      pts.forEach { finger ->
        for (w in 0 until waveCount) {
          val stagger = w * 0.16f
          val waveT = ((t - stagger) / (1f - stagger)).coerceIn(0f, 1f)
          if (waveT > 0f && waveT < 1f) {
            val waveAlpha = sin(waveT * PI.toFloat()).coerceIn(0f, 1f)
            val radius = 8.dp.toPx() + 30.dp.toPx() * waveT
            drawCircle(
              color = accentColor.copy(alpha = waveAlpha * 0.88f),
              radius = radius,
              center = finger,
              style = Stroke(width = strokeBold * (1f - waveT * 0.35f)),
            )
            drawCircle(
              color = Color.White.copy(alpha = waveAlpha * 0.65f),
              radius = radius * 0.76f,
              center = finger,
              style = Stroke(width = strokeThin),
            )
          }
        }
        drawFingerAnchorDot(finger, scale = 1f - easedT * 0.3f, alpha = envelope)
      }
    }
  }

  when (event.action) {
    GestureAction.CLEAR_CANVAS,
    GestureAction.CLOSE_OVERLAY -> {
      val shockR = 12.dp.toPx() + 34.dp.toPx() * easedT
      pts.forEach { finger ->
        drawCircle(
          color = accentColor.copy(alpha = envelope * 0.55f),
          radius = shockR,
          center = finger,
          style = Stroke(width = strokeBold),
        )
      }
    }
    GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION -> {
      pts.forEachIndexed { idx, finger ->
        val starR = 12.dp.toPx() * envelope
        rotate(degrees = idx * 20f + easedT * 45f, pivot = finger) {
          val p =
            Path().apply {
              for (k in 0 until 8) {
                val r = if (k % 2 == 0) starR else starR * 0.3f
                val ang = (k * PI.toFloat() / 4f) - (PI.toFloat() / 2f)
                val x = finger.x + cos(ang) * r
                val y = finger.y + sin(ang) * r
                if (k == 0) moveTo(x, y) else lineTo(x, y)
              }
              close()
            }
          drawPath(path = p, color = Color.White.copy(alpha = envelope * 0.9f))
        }
      }
    }
    else -> Unit
  }
}
