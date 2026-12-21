package com.sc.ui

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.StaticBlurInsetMode
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun ResetSettingsConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmReset: () -> Unit,
) {
  ConfirmActionModal(
    visible = visible,
    visibleState = visibleState,
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    title = stringResource(R.string.reset_settings_confirm_title),
    subtitle = null,
    yesIcon = Icons.Rounded.RestartAlt,
    dialogTag = "reset_settings_dialog",
    noButtonTag = "reset_settings_no_button",
    yesButtonTag = "reset_settings_yes_button",
    onDismiss = onDismiss,
    onConfirm = onConfirmReset,
  )
}

@Composable
internal fun ForgetEasterEggConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmForget: () -> Unit,
) {
  ConfirmActionModal(
    visible = visible,
    visibleState = visibleState,
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    title = stringResource(R.string.forget_easter_egg_title),
    subtitle = stringResource(R.string.forget_easter_egg_subtitle),
    yesIcon = Icons.Rounded.DeleteOutline,
    dialogTag = "forget_easter_egg_dialog",
    noButtonTag = "forget_easter_egg_no_button",
    yesButtonTag = "forget_easter_egg_yes_button",
    onDismiss = onDismiss,
    onConfirm = onConfirmForget,
  )
}

@Composable
internal fun SyncSettingsConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmSync: () -> Unit,
) {
  ConfirmActionModal(
    visible = visible,
    visibleState = visibleState,
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    title = stringResource(R.string.sync_settings_confirm_title),
    subtitle = stringResource(R.string.sync_settings_confirm_body),
    yesIcon = Icons.Rounded.Sync,
    noText = stringResource(R.string.action_cancel),
    yesText = stringResource(R.string.action_yes),
    destructiveConfirm = false,
    dialogTag = "sync_settings_confirm_dialog",
    noButtonTag = "sync_settings_confirm_cancel_button",
    yesButtonTag = "sync_settings_confirm_yes_button",
    onDismiss = onDismiss,
    onConfirm = onConfirmSync,
  )
}

@Composable
private fun ConfirmActionModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  title: String,
  subtitle: String?,
  yesIcon: ImageVector,
  noText: String = stringResource(R.string.action_no),
  yesText: String = stringResource(R.string.action_yes),
  destructiveConfirm: Boolean = true,
  dialogTag: String,
  noButtonTag: String,
  yesButtonTag: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val blurEnabled = !disableBlur && screenBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)

  LaunchedEffect(visible) {
    if (visible) backProgress.snapTo(0f)
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) backProgress.snapTo(0f)
  }

  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f)
    ) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) screenBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = StickyBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val confirmBg =
    if (destructiveConfirm) {
      if (isDarkSurface) Color(0xFF8C3B3E) else Color(0xFFB3261E)
    } else {
      MaterialTheme.colorScheme.primary
    }
  val confirmContent =
    if (destructiveConfirm) {
      if (isDarkSurface) Color(0xFFFFDAD9) else Color.White
    } else {
      MaterialTheme.colorScheme.onPrimary
    }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFrac)
      val scrimAlpha = (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            )
      )
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 380f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(190, easing = StickyBarAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val dialogShape = RoundedCornerShape(24.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )
      val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.75f
        )

      Box(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 320.dp)
              .fillMaxWidth()
              .graphicsLayer {
                val p = backProgress.value.coerceIn(0f, 1f)
                val dy = swipeState.offsetPx
                if (p > 0f || dy > 0.01f) {
                  translationY = (p * size.height * 0.45f) + dy
                }
                if (dy > 0.01f) {
                  val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                  alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                }
              }
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag(dialogTag),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                staticInsetMode = StaticBlurInsetMode.NONE,
                scrollOffsetProvider = {
                  (swipeState.offsetPx + backProgress.value * 1000f).roundToInt()
                },
                scrimOverlayAlpha =
                  run {
                    val swipeFrac =
                      (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
                    val dismissFrac = maxOf(backProgress.value, swipeFrac)
                    (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
                  },
              )
                .background(popupTint)
                .swipeDownDismissHandle(swipeState)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            PopupDragHandleBar(verticalPadding = 2.dp)
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            if (subtitle != null) {
              Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val noInteraction = remember { MutableInteractionSource() }
              val noTactile = rememberTactileMotion(noInteraction, pressedScale = 0.92f)
              OutlinedButton(
                onClick = {
                  noTactile.triggerClickBounce()
                  onDismiss()
                },
                interactionSource = noInteraction,
                shape = CircleShape,
                border = BorderStroke(1.dp, borderColor),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                  ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .tactileScale(noTactile)
                    .testTag(noButtonTag),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                SingleLineAutoSizeText(
                  text = noText,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }

              val yesInteraction = remember { MutableInteractionSource() }
              val yesTactile = rememberTactileMotion(yesInteraction, pressedScale = 0.92f)
              Button(
                onClick = {
                  yesTactile.triggerClickBounce()
                  onConfirm()
                },
                interactionSource = yesInteraction,
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = confirmBg,
                    contentColor = confirmContent,
                  ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .tactileScale(yesTactile)
                    .testTag(yesButtonTag),
              ) {
                Icon(
                  imageVector = yesIcon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                SingleLineAutoSizeText(
                  text = yesText,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }
            }
          }
        }
      }
    }
  }
}
