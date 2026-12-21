package com.sc.ui.components

import android.graphics.Insets
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowInsetsAnimationControlListener
import android.view.WindowInsetsAnimationController
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/**
 * Returns true whenever the soft keyboard (IME) is currently visible or occupying screen height.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberIsImeVisible(): Boolean {
  val density = LocalDensity.current
  return WindowInsets.isImeVisible || WindowInsets.ime.getBottom(density) > 0
}

/**
 * Intercepts predictive back gestures while the soft keyboard (IME) is visible and smoothly
 * slides the real IME window down frame-by-frame via [WindowInsetsAnimationController], so
 * layouts reading [WindowInsets.ime] expand continuously to fill the freed viewport.
 */
@Composable
fun PredictiveBackImeDismissHandler(
  enabled: Boolean = true,
  onImeDismissed: () -> Unit = {},
) {
  val isImeVisible = rememberIsImeVisible()
  var isGestureActive by remember { mutableStateOf(false) }
  val active = enabled && (isImeVisible || isGestureActive)
  val hasBackDispatcher = LocalOnBackPressedDispatcherOwner.current != null
  val view = LocalView.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current

  if (hasBackDispatcher) {
    PredictiveBackHandler(enabled = active) { progress ->
      isGestureActive = true
      var controller: WindowInsetsAnimationController? = null
      var shownBottomPx = 0
      var hiddenBottomPx = 0
      var latestProgress = 0f
      var pendingFinish: Boolean? = null
      var controlUnavailable = false
      val cancellationSignal = CancellationSignal()

      fun applyFraction(p: Float) {
        val c = controller ?: return
        if (c.isFinished || c.isCancelled) return
        val clamped = p.coerceIn(0f, 1f)
        val lo = minOf(hiddenBottomPx, shownBottomPx)
        val hi = maxOf(hiddenBottomPx, shownBottomPx)
        val currentBottom =
          (shownBottomPx + (hiddenBottomPx - shownBottomPx) * clamped)
            .roundToInt()
            .coerceIn(lo, hi)
        runCatching {
          c.setInsetsAndAlpha(Insets.of(0, 0, 0, currentBottom), 1f, clamped)
        }
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val insetsController = view.windowInsetsController
        if (insetsController != null) {
          val listener =
            object : WindowInsetsAnimationControlListener {
              override fun onReady(
                ctrl: WindowInsetsAnimationController,
                types: Int,
              ) {
                val finishTarget = pendingFinish
                if (finishTarget != null) {
                  runCatching { ctrl.finish(finishTarget) }
                  return
                }
                val shown = ctrl.shownStateInsets.bottom
                val hidden = ctrl.hiddenStateInsets.bottom
                if (shown <= hidden) {
                  controlUnavailable = true
                  runCatching { ctrl.finish(shown > 0) }
                  return
                }
                controller = ctrl
                shownBottomPx = shown
                hiddenBottomPx = hidden
                applyFraction(latestProgress)
              }

              override fun onFinished(ctrl: WindowInsetsAnimationController) {
                controller = null
              }

              override fun onCancelled(ctrl: WindowInsetsAnimationController?) {
                controller = null
                controlUnavailable = true
              }
            }
          runCatching {
            insetsController.controlWindowInsetsAnimation(
              android.view.WindowInsets.Type.ime(),
              -1L,
              null,
              cancellationSignal,
              listener,
            )
          }.onFailure {
            controlUnavailable = true
          }
        } else {
          controlUnavailable = true
        }
      } else {
        controlUnavailable = true
      }

      try {
        progress.collect { backEvent ->
          latestProgress = backEvent.progress.coerceIn(0f, 1f)
          applyFraction(latestProgress)
        }
        val activeCtrl = controller
        if (activeCtrl != null && !activeCtrl.isFinished && !activeCtrl.isCancelled) {
          runCatching { activeCtrl.finish(false) }
        } else if (!controlUnavailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          pendingFinish = false
          keyboardController?.hide()
        } else {
          keyboardController?.hide()
        }
        focusManager.clearFocus(force = true)
        onImeDismissed()
      } catch (e: CancellationException) {
        val activeCtrl = controller
        if (activeCtrl != null && !activeCtrl.isFinished && !activeCtrl.isCancelled) {
          runCatching { activeCtrl.finish(true) }
        } else if (!controlUnavailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          pendingFinish = true
        } else {
          runCatching { cancellationSignal.cancel() }
        }
        throw e
      } finally {
        isGestureActive = false
      }
    }
  } else {
    BackHandler(enabled = active) {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
      onImeDismissed()
    }
  }
}
