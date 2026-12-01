package com.example.ui.components

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.launch

/**
 * Centralized API-safe haptic feedback constants and dispatchers used across both the main
 * settings screen and overlay windows.
 */
object AppHaptics {
  const val DEFAULT_SLIDER_MIN_INTERVAL_MS = 20L

  fun clickConstant(): Int = HapticFeedbackConstants.CONTEXT_CLICK

  fun sliderTickConstant(sdkInt: Int = Build.VERSION.SDK_INT): Int =
    if (
      sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    ) {
      HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
      HapticFeedbackConstants.CLOCK_TICK
    }

  fun expandCollapseConstant(expanded: Boolean, sdkInt: Int = Build.VERSION.SDK_INT): Int =
    if (
      sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    ) {
      if (expanded) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
    } else {
      if (expanded) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CLOCK_TICK
    }

  fun performClick(view: View) {
    view.performHapticFeedback(clickConstant())
  }

  fun performExpandCollapse(view: View, expanded: Boolean) {
    view.performHapticFeedback(expandCollapseConstant(expanded))
  }

  fun performSliderTick(view: View) {
    view.performHapticFeedback(sliderTickConstant())
  }
}

/**
 * Provides a responsive tactile press-and-click scale animation that triggers both while
 * a finger holds down on a control and as a quick bounce when tapped/clicked rapidly.
 */
class TactileMotionState(
  val scale: () -> Float,
  private val onTriggerBounce: (Boolean) -> Unit,
) {
  fun triggerClickBounce(performHaptic: Boolean = true) {
    onTriggerBounce(performHaptic)
  }
}

@Composable
fun rememberTactileMotion(
  interactionSource: MutableInteractionSource,
  pressedScale: Float = 0.94f,
): TactileMotionState {
  val view = LocalView.current
  val scaleAnim = remember { Animatable(1f) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(interactionSource, pressedScale) {
    interactionSource.interactions.collect { interaction ->
      when (interaction) {
        is PressInteraction.Press -> {
          scaleAnim.animateTo(
            targetValue = pressedScale,
            animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing),
          )
        }
        is PressInteraction.Release, is PressInteraction.Cancel -> {
          if (scaleAnim.value < 1f) {
            scaleAnim.animateTo(
              targetValue = 1.03f,
              animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
            )
            scaleAnim.animateTo(
              targetValue = 1f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
        }
      }
    }
  }

  val triggerBounce: (Boolean) -> Unit =
    remember(view, scaleAnim, scope, pressedScale) {
      { performHaptic ->
        if (performHaptic) {
          AppHaptics.performClick(view)
        }
        scope.launch {
          if (scaleAnim.value > 0.97f) {
            scaleAnim.animateTo(
              targetValue = pressedScale,
              animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing),
            )
          }
          scaleAnim.animateTo(
            targetValue = 1.035f,
            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
          )
          scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec =
              spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
              ),
          )
        }
      }
    }

  return remember(scaleAnim, triggerBounce) {
    TactileMotionState(
      scale = { scaleAnim.value },
      onTriggerBounce = triggerBounce,
    )
  }
}

fun Modifier.tactileScale(motion: TactileMotionState): Modifier =
  this.graphicsLayer {
    val s = motion.scale()
    scaleX = s
    scaleY = s
  }

@Stable
class SliderTouchMotion(
  val isActive: Boolean,
  val activeProgress: () -> Float,
  val trackScaleX: () -> Float,
  val trackScaleY: () -> Float,
  val badgeScale: () -> Float,
  val dotScale: () -> Float,
)

@Composable
fun rememberSliderTouchMotion(
  interactionSource: MutableInteractionSource,
): SliderTouchMotion {
  val isPressed by interactionSource.collectIsPressedAsState()
  val isDragged by interactionSource.collectIsDraggedAsState()
  val isActive = isPressed || isDragged

  val animProgress =
    animateFloatAsState(
      targetValue = if (isActive) 1f else 0f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "sliderTouchProgress",
    )

  return remember(isActive, animProgress) {
    SliderTouchMotion(
      isActive = isActive,
      activeProgress = { animProgress.value },
      trackScaleX = { 1f + 0.018f * animProgress.value },
      trackScaleY = { 1f + 0.12f * animProgress.value },
      badgeScale = { 1f + 0.1f * animProgress.value },
      dotScale = { 1f + 0.2f * animProgress.value },
    )
  }
}

/**
 * Dispatches rapid, soft haptic ticks when a slider crosses discrete steps, throttled by
 * [minIntervalMs] so fast swipes feel crisp without overwhelming the vibration motor.
 */
@Stable
class SliderHapticState(
  initialStep: Int,
  private val minIntervalMs: Long = AppHaptics.DEFAULT_SLIDER_MIN_INTERVAL_MS,
  private val clockMs: () -> Long = { SystemClock.uptimeMillis() },
  private val onTick: () -> Unit,
) {
  private var lastStep: Int = initialStep
  private var lastTickUptimeMs: Long = Long.MIN_VALUE

  fun syncExternalStep(step: Int) {
    lastStep = step
  }

  fun onStepCandidate(step: Int) {
    if (step == lastStep) return
    lastStep = step
    val now = clockMs()
    if (lastTickUptimeMs == Long.MIN_VALUE || now - lastTickUptimeMs >= minIntervalMs) {
      lastTickUptimeMs = now
      onTick()
    }
  }
}

@Composable
fun rememberSliderHaptics(
  currentStep: Int,
  isActive: Boolean = false,
  minIntervalMs: Long = AppHaptics.DEFAULT_SLIDER_MIN_INTERVAL_MS,
): SliderHapticState {
  val view = LocalView.current
  val state =
    remember(view, minIntervalMs) {
      SliderHapticState(
        initialStep = currentStep,
        minIntervalMs = minIntervalMs,
        onTick = { AppHaptics.performSliderTick(view) },
      )
    }
  LaunchedEffect(currentStep, isActive) {
    if (!isActive) {
      state.syncExternalStep(currentStep)
    }
  }
  return state
}
