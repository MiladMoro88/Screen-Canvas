package com.sc.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlayTransparency
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun CollapseCloseGroup(
  isHorizontal: Boolean,
  reverseOrder: Boolean,
  isCollapsed: Boolean,
  baseRotation: Float,
  transparency: OverlayTransparency,
  spec: OverlaySizeSpec,
  onToggleCollapse: () -> Unit,
  onCloseOverlay: () -> Unit,
) {
  val wrapWithHalfTransparentPill = transparency != OverlayTransparency.OPAQUE
  val content: @Composable () -> Unit = {
    if (isHorizontal) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (wrapWithHalfTransparentPill) 2.dp else spec.spacing),
        modifier = if (wrapWithHalfTransparentPill) Modifier.padding(3.dp) else Modifier,
      ) {
        if (reverseOrder) {
          PillCloseButton(spec = spec, onClick = onCloseOverlay)
          PillCollapseButton(
            isCollapsed = isCollapsed,
            baseRotation = baseRotation,
            spec = spec,
            onClick = onToggleCollapse,
          )
        } else {
          PillCollapseButton(
            isCollapsed = isCollapsed,
            baseRotation = baseRotation,
            spec = spec,
            onClick = onToggleCollapse,
          )
          PillCloseButton(spec = spec, onClick = onCloseOverlay)
        }
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (wrapWithHalfTransparentPill) 2.dp else spec.spacing),
        modifier = if (wrapWithHalfTransparentPill) Modifier.padding(3.dp) else Modifier,
      ) {
        PillCollapseButton(
          isCollapsed = isCollapsed,
          baseRotation = baseRotation,
          spec = spec,
          onClick = onToggleCollapse,
        )
        PillCloseButton(spec = spec, onClick = onCloseOverlay)
      }
    }
  }

  if (wrapWithHalfTransparentPill) {
    val capsuleAlpha = popoverContainerAlpha(transparency)
    Surface(
      shape = RoundedCornerShape(percent = 50),
      color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = capsuleAlpha),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = capsuleAlpha)),
      modifier = Modifier.testTag("overlay_collapse_close_pill"),
    ) {
      content()
    }
  } else {
    content()
  }
}

@Composable
internal fun PillBrushButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val brushSelected = uiState.selectedTool == DrawingTool.BRUSH && !uiState.isScreenInteractable
  PillIconButton(
    selected = brushSelected,
    accentColor = uiState.selectedColor,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_brush),
    testTag = "overlay_brush_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      imageVector = Icons.Rounded.Brush,
      contentDescription = stringResource(R.string.tool_brush),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
internal fun PillHighlightButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val highlightSelected =
    uiState.selectedTool == DrawingTool.HIGHLIGHTER && !uiState.isScreenInteractable
  PillIconButton(
    selected = highlightSelected,
    accentColor = uiState.selectedHighlightColor,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_highlighter),
    testTag = "overlay_highlight_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      painter = painterResource(id = R.drawable.ic_highlighter_tool),
      contentDescription = stringResource(R.string.tool_highlighter),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
internal fun PillEraserButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val eraserSelected = uiState.selectedTool == DrawingTool.ERASER && !uiState.isScreenInteractable
  PillIconButton(
    selected = eraserSelected,
    accentColor = MaterialTheme.colorScheme.tertiary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
    contentDescription = stringResource(R.string.tool_eraser),
    testTag = "overlay_eraser_button",
    onClick = onClick,
    onLongClick = onLongClick,
    modifier = modifier,
  ) { tint ->
    Icon(
      painter = painterResource(id = R.drawable.ic_eraser_tool),
      contentDescription = stringResource(R.string.tool_eraser),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
internal fun PillTouchButton(
  uiState: DrawingUiState,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = uiState.isScreenInteractable,
    accentColor = MaterialTheme.colorScheme.secondary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.PULSE_POP,
    contentDescription = stringResource(R.string.tool_touch),
    testTag = "overlay_touch_toggle_button",
    onClick = onClick,
  ) { tint ->
    Icon(
      imageVector = Icons.Rounded.TouchApp,
      contentDescription = stringResource(R.string.tool_touch),
      tint = tint,
      modifier = Modifier.size(spec.toolIconSize),
    )
  }
}

@Composable
internal fun PillUndoButton(
  enabled: Boolean,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = false,
    enabled = enabled,
    accentColor = MaterialTheme.colorScheme.primary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.KICK_CCW,
    contentDescription = stringResource(R.string.action_undo),
    testTag = "overlay_undo_button",
    onClick = onClick,
    modifier = Modifier.excludeFromOverlayDoubleTap(),
  ) { tint ->
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.Undo,
      contentDescription = stringResource(R.string.action_undo),
      tint = tint,
      modifier = Modifier.size(spec.historyIconSize),
    )
  }
}

@Composable
internal fun PillRedoButton(
  enabled: Boolean,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  PillIconButton(
    selected = false,
    enabled = enabled,
    accentColor = MaterialTheme.colorScheme.primary,
    spec = spec,
    clickAnimStyle = ClickAnimStyle.KICK_CW,
    contentDescription = stringResource(R.string.action_redo),
    testTag = "overlay_redo_button",
    onClick = onClick,
    modifier = Modifier.excludeFromOverlayDoubleTap(),
  ) { tint ->
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.Redo,
      contentDescription = stringResource(R.string.action_redo),
      tint = tint,
      modifier = Modifier.size(spec.historyIconSize),
    )
  }
}

@Composable
internal fun PillCollapseButton(
  isCollapsed: Boolean,
  baseRotation: Float,
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  val chevronRotation by
    animateFloatAsState(
      targetValue = baseRotation + (if (isCollapsed) 180f else 0f),
      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
      label = "collapseChevronRotation",
    )
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.88f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(spec.compactBtnSize)
        .tactileScale(tactile)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          role = Role.Button,
        ) {
          tactile.triggerClickBounce(performHaptic = false)
          AppHaptics.performExpandCollapse(view, expanded = isCollapsed)
          onClick()
        }
        .testTag("overlay_collapse_button"),
  ) {
    Icon(
      imageVector = Icons.Rounded.KeyboardArrowUp,
      contentDescription =
        if (isCollapsed) stringResource(R.string.cd_expand_palette)
        else stringResource(R.string.cd_collapse_palette),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.size(spec.chevronIconSize).graphicsLayer { rotationZ = chevronRotation },
    )
  }
}

@Composable
private fun PillCloseButton(
  spec: OverlaySizeSpec,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.88f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(spec.compactBtnSize)
        .tactileScale(tactile)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          role = Role.Button,
        ) {
          tactile.triggerClickBounce()
          onClick()
        }
        .testTag("overlay_close_button"),
  ) {
    Icon(
      imageVector = Icons.Rounded.Close,
      contentDescription = stringResource(R.string.cd_close_overlay),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(spec.closeIconSize),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PillIconButton(
  selected: Boolean,
  enabled: Boolean = true,
  accentColor: Color,
  spec: OverlaySizeSpec,
  clickAnimStyle: ClickAnimStyle,
  contentDescription: String,
  testTag: String,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  iconContent: @Composable (Color) -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val animScope = rememberCoroutineScope()
  val iconRotation = remember { Animatable(0f) }
  val iconScale = remember { Animatable(1f) }
  var clickAnimJob by remember { mutableStateOf<Job?>(null) }

  fun launchClickIconAnim() {
    clickAnimJob?.cancel()
    clickAnimJob =
      animScope.launch {
        when (clickAnimStyle) {
          ClickAnimStyle.TILT_WIGGLE -> {
            iconScale.snapTo(1.1f)
            launch { iconScale.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
            iconRotation.animateTo(-16f, tween(50, easing = FastOutSlowInEasing))
            iconRotation.animateTo(12f, tween(55, easing = FastOutSlowInEasing))
            iconRotation.animateTo(-6f, tween(50, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(45, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.KICK_CCW -> {
            iconScale.snapTo(0.92f)
            launch {
              iconScale.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
              iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            }
            iconRotation.animateTo(-32f, tween(90, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.KICK_CW -> {
            iconScale.snapTo(0.92f)
            launch {
              iconScale.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
              iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            }
            iconRotation.animateTo(32f, tween(90, easing = FastOutSlowInEasing))
            iconRotation.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.PULSE_POP -> {
            iconScale.animateTo(1.22f, tween(70, easing = FastOutSlowInEasing))
            iconScale.animateTo(0.93f, tween(65, easing = FastOutSlowInEasing))
            iconScale.animateTo(1f, tween(65, easing = FastOutSlowInEasing))
          }
          ClickAnimStyle.POP_TEXT -> {
            launch {
              iconRotation.animateTo(-8f, tween(65, easing = FastOutSlowInEasing))
              iconRotation.animateTo(6f, tween(70, easing = FastOutSlowInEasing))
              iconRotation.animateTo(0f, tween(65, easing = FastOutSlowInEasing))
            }
            iconScale.animateTo(1.24f, tween(80, easing = FastOutSlowInEasing))
            iconScale.animateTo(0.95f, tween(60, easing = FastOutSlowInEasing))
            iconScale.animateTo(1f, tween(60, easing = FastOutSlowInEasing))
          }
        }
      }
  }

  val idleBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
  val idleTint = MaterialTheme.colorScheme.onSurface
  val activeTint =
    remember(accentColor) {
      if (accentColor.luminance() > 0.55f) Color(0xFF14111D) else Color.White
    }
  val selectProgressState =
    animateFloatAsState(
      targetValue = if (selected) 1f else 0f,
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
      label = "pillBtnSelect",
    )
  val tintColor = if (selected) activeTint else idleTint

  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.91f)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(spec.buttonSize)
        .graphicsLayer {
          val s = 1f + 0.05f * selectProgressState.value
          scaleX = s
          scaleY = s
        }
        .tactileScale(tactile)
        .alpha(if (enabled) 1f else 0.35f)
        .clip(CircleShape)
        .drawBehind {
          drawCircle(color = lerp(idleBg, accentColor, selectProgressState.value))
        }
        .combinedClickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          enabled = enabled,
          role = Role.Button,
          onClick = {
            tactile.triggerClickBounce()
            launchClickIconAnim()
            onClick()
          },
          onLongClick =
            if (onLongClick != null) {
              {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                tactile.triggerClickBounce(performHaptic = false)
                launchClickIconAnim()
                onLongClick()
              }
            } else {
              null
            },
        )
        .semantics { this.contentDescription = contentDescription }
        .testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier.graphicsLayer {
          rotationZ = iconRotation.value
          scaleX = iconScale.value
          scaleY = iconScale.value
        }
    ) {
      iconContent(tintColor)
    }
  }
}

@Composable
internal fun Modifier.pillSwipeToCollapse(
  isHorizontal: Boolean,
  horizontalLeftToRight: Boolean,
  isCollapsed: Boolean,
  isDragging: Boolean,
  onToggleCollapse: () -> Unit,
): Modifier {
  val density = LocalDensity.current
  val thresholdPx = with(density) { 30.dp.toPx() }
  val latestIsCollapsed by rememberUpdatedState(isCollapsed)
  val latestIsDragging by rememberUpdatedState(isDragging)
  val latestOnToggle by rememberUpdatedState(onToggleCollapse)

  val nestedAccum = remember { floatArrayOf(0f) }
  val nestedTriggered = remember { booleanArrayOf(false) }

  fun matchesCollapseOrExpand(delta: Float): Boolean {
    return if (!isHorizontal) {
      (!latestIsCollapsed && delta <= -thresholdPx) ||
        (latestIsCollapsed && delta >= thresholdPx)
    } else if (horizontalLeftToRight) {
      (!latestIsCollapsed && delta <= -thresholdPx) ||
        (latestIsCollapsed && delta >= thresholdPx)
    } else {
      (!latestIsCollapsed && delta >= thresholdPx) ||
        (latestIsCollapsed && delta <= -thresholdPx)
    }
  }

  val nestedConnection =
    remember(isHorizontal, horizontalLeftToRight) {
      object : NestedScrollConnection {
        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (source != NestedScrollSource.UserInput || latestIsDragging || nestedTriggered[0]) {
            return Offset.Zero
          }
          val axisAvail = if (isHorizontal) available.x else available.y
          if (abs(axisAvail) > 0.5f) {
            nestedAccum[0] += axisAvail
            if (matchesCollapseOrExpand(nestedAccum[0])) {
              nestedTriggered[0] = true
              latestOnToggle()
              return if (isHorizontal) Offset(available.x, 0f) else Offset(0f, available.y)
            }
          }
          return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          nestedAccum[0] = 0f
          nestedTriggered[0] = false
          return Velocity.Zero
        }

        override suspend fun onPostFling(
          consumed: Velocity,
          available: Velocity,
        ): Velocity {
          nestedAccum[0] = 0f
          nestedTriggered[0] = false
          return Velocity.Zero
        }
      }
    }

  return this.nestedScroll(nestedConnection)
    .pointerInput(isHorizontal, horizontalLeftToRight) {
      val touchSlop = viewConfiguration.touchSlop
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        nestedAccum[0] = 0f
        nestedTriggered[0] = false
        var totalDx = 0f
        var totalDy = 0f
        var prevPos = down.position
        var active = true
        while (active) {
          val event = awaitPointerEvent(PointerEventPass.Main)
          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed || change.isConsumed || latestIsDragging) {
            active = false
            break
          }
          val step = change.position - prevPos
          prevPos = change.position
          totalDx += step.x
          totalDy += step.y
          val primary = if (isHorizontal) totalDx else totalDy
          val cross = if (isHorizontal) totalDy else totalDx
          if (abs(primary) > touchSlop && abs(primary) >= abs(cross) * 1.15f) {
            if (matchesCollapseOrExpand(primary)) {
              change.consume()
              latestOnToggle()
              active = false
            }
          }
        }
      }
    }
}
