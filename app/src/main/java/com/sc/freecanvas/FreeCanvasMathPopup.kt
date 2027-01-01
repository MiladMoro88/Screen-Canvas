package com.sc.freecanvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.R
import com.sc.drawing.OverlayTransparency
import com.sc.overlay.hudToastContainerAlpha
import com.sc.overlay.hudToastShadowElevation
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.liveBackdropBlur
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val MATH_RESULT_POPUP_AUTO_DISMISS_MS = 5_000L
internal const val MATH_RESULT_POPUP_MAX_WIDTH_DP = 380
internal const val MATH_RESULT_POPUP_SIDE_PADDING_DP = 16
internal const val MATH_RESULT_POPUP_EXIT_ANIM_MS = 200

internal data class MathSuggestionState(
  val id: Long,
  val evaluation: MathEvaluationResult,
  val brushResult: Math2DAnalysisResult? = null,
)

/**
 * Floating pill-shaped popup shown after detecting a mathematical expression ending with `=`
 * (or an equation in a variable). Tap to insert the result; tap `×`, swipe away, or ignore
 * for 5 seconds to dismiss.
 */
@Composable
internal fun FreeCanvasMathResultPopup(
  suggestion: MathSuggestionState?,
  onAccept: (MathSuggestionState) -> Unit,
  onDismiss: () -> Unit,
  overlayTransparency: OverlayTransparency = OverlayTransparency.TRANSPARENT,
  backdrop: BackdropCaptureState? = null,
  disableBlur: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val dismissThresholdPx = with(density) { 64.dp.toPx() }
  val progress = remember(suggestion?.id) { Animatable(1f) }
  var dragOffsetX by remember(suggestion?.id) { mutableFloatStateOf(0f) }
  var dragOffsetY by remember(suggestion?.id) { mutableFloatStateOf(0f) }
  val blurEnabled = !disableBlur && backdrop != null
  // Background opacity always matches the configured toast opacity.
  val containerAlpha = hudToastContainerAlpha(overlayTransparency)
  val pillShape = CircleShape

  // Material You linear gradient matching the main menu welcome card gradient:
  // dimmed accent (primary/primaryContainer) transitioning toward secondary/tertiary accent.
  val baseColor = MaterialTheme.colorScheme.surfaceContainer
  val primaryAccent = MaterialTheme.colorScheme.primaryContainer
  val tertiaryAccent = MaterialTheme.colorScheme.tertiaryContainer
  val primaryColor = MaterialTheme.colorScheme.primary
  val isDark = baseColor.luminance() < 0.5f

  val startStop =
    remember(baseColor, primaryAccent, primaryColor, isDark, containerAlpha) {
      lerp(primaryAccent, primaryColor, if (isDark) 0.24f else 0.16f).copy(alpha = containerAlpha)
    }
  val middleStop =
    remember(baseColor, tertiaryAccent, isDark, containerAlpha) {
      lerp(baseColor, tertiaryAccent, if (isDark) 0.42f else 0.48f).copy(alpha = containerAlpha)
    }
  val endStop =
    remember(baseColor, primaryAccent, isDark, containerAlpha) {
      lerp(baseColor, primaryAccent, if (isDark) 0.18f else 0.22f).copy(alpha = containerAlpha)
    }

  LaunchedEffect(suggestion?.id) {
    if (suggestion != null) {
      dragOffsetX = 0f
      dragOffsetY = 0f
      progress.snapTo(1f)
      progress.animateTo(
        targetValue = 0f,
        animationSpec =
          tween(
            durationMillis = MATH_RESULT_POPUP_AUTO_DISMISS_MS.toInt(),
            easing = LinearEasing,
          ),
      )
      onDismiss()
    }
  }

  AnimatedVisibility(
    visible = suggestion != null,
    enter =
      fadeIn(tween(180)) +
        slideInVertically(
          initialOffsetY = { -it / 2 },
          animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f),
        ),
    exit =
      fadeOut(tween(MATH_RESULT_POPUP_EXIT_ANIM_MS)) +
        slideOutVertically(
          targetOffsetY = { -it / 2 },
          animationSpec = tween(MATH_RESULT_POPUP_EXIT_ANIM_MS),
        ),
    modifier = modifier,
  ) {
    val active = suggestion ?: return@AnimatedVisibility
    val dragFade =
      (1f - ((abs(dragOffsetX) + abs(dragOffsetY)) / (dismissThresholdPx * 2.2f))).coerceIn(0.25f, 1f)
    Surface(
      shape = pillShape,
      color = Color.Transparent,
      border =
        BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = (if (blurEnabled) 0.6f else 0.45f) * containerAlpha
          ),
        ),
      shadowElevation = if (blurEnabled) 2.dp else hudToastShadowElevation(overlayTransparency),
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(min = 220.dp, max = MATH_RESULT_POPUP_MAX_WIDTH_DP.dp)
          .heightIn(min = 48.dp)
          .graphicsLayer {
            translationX = dragOffsetX
            translationY = dragOffsetY
            alpha = dragFade
          }
          .pointerInput(active.id) {
            detectDragGestures(
              onDrag = { change, dragAmount ->
                change.consume()
                dragOffsetX += dragAmount.x
                dragOffsetY += dragAmount.y
              },
              onDragEnd = {
                if (abs(dragOffsetX) >= dismissThresholdPx || abs(dragOffsetY) >= dismissThresholdPx) {
                  onDismiss()
                } else {
                  scope.launch {
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                  }
                }
              },
              onDragCancel = {
                dragOffsetX = 0f
                dragOffsetY = 0f
              },
            )
          }
          .clip(pillShape)
          .clickable { onAccept(active) }
          .testTag("math_result_popup"),
    ) {
      Box(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = pillShape,
            alwaysLive = true,
          )
            .background(
              Brush.linearGradient(
                colorStops =
                  arrayOf(
                    0.0f to startStop,
                    0.50f to middleStop,
                    1.0f to endStop,
                  ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
              )
            )
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = containerAlpha)),
            ) {
              Icon(
                imageVector = Icons.Rounded.Functions,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.math_result_popup_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              FreeCanvasMathLatexText(
                latex = active.evaluation.latexExpression,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(top = 1.dp, bottom = 1.dp)
                    .semantics { contentDescription = active.evaluation.displayExpression }
                    .testTag("math_result_popup_expression"),
              )
            }
            IconButton(
              onClick = { onDismiss() },
              modifier = Modifier.testTag("math_result_popup_close"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_dialog),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Box(
            modifier =
              Modifier.fillMaxWidth(progress.value.coerceIn(0f, 1f))
                .height(3.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
          )
        }
      }
    }
  }
}
