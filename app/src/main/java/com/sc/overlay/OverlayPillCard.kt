package com.sc.overlay

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sc.R
import com.sc.drawing.DrawingTool
import com.sc.drawing.DrawingUiState
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlayTransparency
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val SCROLLBAR_IDLE_HIDE_MS = 2200L

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun RawScreenDragHandle(
  isHorizontal: Boolean,
  transparency: OverlayTransparency,
  spec: OverlaySizeSpec,
  onDragStart: () -> Unit,
  onDragByRaw: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  onDoubleTap: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val handleBg =
    if (transparency == OverlayTransparency.TRANSPARENT) {
      MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
    } else {
      Color.Transparent
    }
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .then(
          if (isHorizontal) Modifier.size(width = spec.handleMinor, height = spec.handleMajor)
          else Modifier.size(width = spec.handleMajor, height = spec.handleMinor)
        )
        .clip(RoundedCornerShape(percent = 50))
        .background(handleBg)
        .testTag("overlay_drag_handle"),
  ) {
    AndroidView(
      factory = { ctx ->
        FrameLayout(ctx).apply {
          contentDescription = ctx.getString(R.string.cd_drag_handle)
          val vc = ViewConfiguration.get(ctx)
          val touchSlop = vc.scaledTouchSlop.toFloat()
          val doubleTapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()
          var lastRawX = 0f
          var lastRawY = 0f
          var downRawX = 0f
          var downRawY = 0f
          var downTimeMs = 0L
          var movedFar = false
          var lastTapUpTimeMs = -1L
          var lastTapUpX = 0f
          var lastTapUpY = 0f
          setOnTouchListener { v, event ->
            when (event.actionMasked) {
              MotionEvent.ACTION_DOWN -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                lastRawX = event.rawX
                lastRawY = event.rawY
                downRawX = event.rawX
                downRawY = event.rawY
                downTimeMs = event.eventTime
                movedFar = false
                onDragStart()
                true
              }
              MotionEvent.ACTION_MOVE -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                val dx = event.rawX - lastRawX
                val dy = event.rawY - lastRawY
                if (kotlin.math.hypot(event.rawX - downRawX, event.rawY - downRawY) > touchSlop) {
                  movedFar = true
                }
                lastRawX = event.rawX
                lastRawY = event.rawY
                onDragByRaw(dx, dy)
                true
              }
              MotionEvent.ACTION_UP -> {
                v.parent?.requestDisallowInterceptTouchEvent(false)
                onDragEnd()
                val pressDur = event.eventTime - downTimeMs
                if (!movedFar && pressDur <= 320L) {
                  val sinceLast = event.eventTime - lastTapUpTimeMs
                  val dist = kotlin.math.hypot(event.rawX - lastTapUpX, event.rawY - lastTapUpY)
                  if (lastTapUpTimeMs >= 0L && sinceLast in 1L..doubleTapTimeout && dist <= touchSlop * 2.5f) {
                    lastTapUpTimeMs = -1L
                    onDoubleTap()
                  } else {
                    lastTapUpTimeMs = event.eventTime
                    lastTapUpX = event.rawX
                    lastTapUpY = event.rawY
                  }
                } else if (movedFar) {
                  lastTapUpTimeMs = -1L
                }
                true
              }
              MotionEvent.ACTION_CANCEL -> {
                v.parent?.requestDisallowInterceptTouchEvent(false)
                onDragEnd()
                lastTapUpTimeMs = -1L
                true
              }
              else -> false
            }
          }
        }
      },
      modifier = Modifier.fillMaxSize(),
    )
    Icon(
      imageVector = Icons.Rounded.DragHandle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.size(spec.handleIconSize)
          .graphicsLayer { rotationZ = if (isHorizontal) 90f else 0f },
    )
  }
}

@Composable
private fun Modifier.overlayScrollIndicator(
  scrollState: ScrollState,
  isHorizontal: Boolean,
  thumbColor: Color,
): Modifier {
  val canScroll = scrollState.maxValue > 2
  var showIndicator by remember { mutableStateOf(false) }

  LaunchedEffect(scrollState.isScrollInProgress, canScroll) {
    if (!canScroll) {
      showIndicator = false
    } else if (scrollState.isScrollInProgress) {
      showIndicator = true
    } else if (showIndicator) {
      delay(SCROLLBAR_IDLE_HIDE_MS)
      showIndicator = false
    }
  }

  val indicatorAlphaState =
    animateFloatAsState(
      targetValue = if (showIndicator && canScroll) 0.68f else 0f,
      animationSpec =
        tween(
          durationMillis = if (showIndicator) 110 else 360,
          easing = FastOutSlowInEasing,
        ),
      label = "overlayScrollbarAlpha",
    )

  return drawWithContent {
    drawContent()
    val indicatorAlpha = indicatorAlphaState.value
    if (indicatorAlpha > 0.01f && scrollState.maxValue > 2 && scrollState.viewportSize > 0) {
      val thickness = 2.5.dp.toPx()
      val edgeInset = 1.dp.toPx()
      val cornerPad = 4.dp.toPx()
      val minThumbLen = 18.dp.toPx()
      val viewport = scrollState.viewportSize.toFloat()
      val totalContent = viewport + scrollState.maxValue.toFloat()
      val visibleFraction = (viewport / totalContent).coerceIn(0.15f, 1f)
      val scrollFraction =
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)

      if (isHorizontal) {
        val trackLen = (size.width - cornerPad * 2f).coerceAtLeast(thickness * 2f)
        val thumbLen = (trackLen * visibleFraction).coerceAtLeast(minThumbLen).coerceAtMost(trackLen)
        val thumbX = cornerPad + (trackLen - thumbLen) * scrollFraction
        drawRoundRect(
          color = thumbColor.copy(alpha = indicatorAlpha),
          topLeft = Offset(thumbX, size.height - edgeInset - thickness),
          size = Size(thumbLen, thickness),
          cornerRadius = CornerRadius(thickness / 2f, thickness / 2f),
        )
      } else {
        val trackLen = (size.height - cornerPad * 2f).coerceAtLeast(thickness * 2f)
        val thumbLen = (trackLen * visibleFraction).coerceAtLeast(minThumbLen).coerceAtMost(trackLen)
        val thumbY = cornerPad + (trackLen - thumbLen) * scrollFraction
        drawRoundRect(
          color = thumbColor.copy(alpha = indicatorAlpha),
          topLeft = Offset(size.width - edgeInset - thickness, thumbY),
          size = Size(thickness, thumbLen),
          cornerRadius = CornerRadius(thickness / 2f, thickness / 2f),
        )
      }
    }
  }
}

@Composable
internal fun OverlayPillCard(
  uiState: DrawingUiState,
  isCollapsed: Boolean,
  isBubbleCollapsed: Boolean = false,
  isDragging: Boolean,
  maxAllowedWidth: Dp,
  maxAllowedHeight: Dp,
  onBrushTopYChanged: (Int) -> Unit,
  onHighlightTopYChanged: (Int) -> Unit,
  onEraserTopYChanged: (Int) -> Unit,
  onSelectTool: (DrawingTool) -> Unit,
  onLongPressBrush: () -> Unit,
  onLongPressHighlight: () -> Unit,
  onLongPressEraser: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleTouchMode: () -> Unit,
  onToggleCollapse: () -> Unit,
  onDoubleTapToBubble: () -> Unit = {},
  onExpandFromBubble: () -> Unit = {},
  onDragStart: () -> Unit,
  onDragByRaw: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  onCloseOverlay: () -> Unit,
  onDesiredContentSizeChanged: (IntSize) -> Unit = {},
  onOverlayInteraction: () -> Unit = {},
  bubbleContentAlignment: Alignment = Alignment.TopStart,
) {
  val dragScale by
    animateFloatAsState(
      targetValue = if (isDragging) 0.90f else 1f,
      animationSpec = tween(130, easing = FastOutSlowInEasing),
      label = "pillDragScale",
    )

  val isHorizontal = uiState.overlayDirection == OverlayDirection.HORIZONTAL
  val ltr = uiState.horizontalLeftToRight
  val spec = overlaySizeSpec(uiState.overlaySize)
  val transparency = uiState.overlayTransparency

  val containerColor by
    animateColorAsState(
      targetValue =
        when (transparency) {
          OverlayTransparency.OPAQUE ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
          OverlayTransparency.SEMI_TRANSPARENT ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
          OverlayTransparency.TRANSPARENT -> Color.Transparent
        },
      animationSpec = tween(OVERLAY_ANIM_MS, easing = FastOutSlowInEasing),
      label = "pillContainerColor",
    )
  val containerBorder =
    when (transparency) {
      OverlayTransparency.OPAQUE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      OverlayTransparency.SEMI_TRANSPARENT ->
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
      OverlayTransparency.TRANSPARENT -> null
    }
  val containerShadow = 0.dp
  val dividerColor =
    when (transparency) {
      OverlayTransparency.OPAQUE -> MaterialTheme.colorScheme.outlineVariant
      OverlayTransparency.SEMI_TRANSPARENT ->
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
      OverlayTransparency.TRANSPARENT -> Color.Transparent
    }

  val density = LocalDensity.current
  val padMajorPx = with(density) { spec.padMajor.roundToPx() }
  val padMinorPx = with(density) { spec.padMinor.roundToPx() }
  val spacingPx = with(density) { spec.spacing.roundToPx() }
  val maxAllowedWidthPx = with(density) { maxAllowedWidth.roundToPx().coerceAtLeast(1) }
  val maxAllowedHeightPx = with(density) { maxAllowedHeight.roundToPx().coerceAtLeast(1) }

  val bubbleDiameter = overlayBubbleDiameterFor(spec)
  val bubbleDiameterPx = with(density) { bubbleDiameter.roundToPx() }
  val activeToolKind =
    resolveOverlayActiveToolKind(
      selectedTool = uiState.selectedTool,
      isTouchMode = uiState.isScreenInteractable,
      isTextToolActive = false,
    )
  val bubbleIconTint =
    when (activeToolKind) {
      OverlayActiveToolKind.BRUSH -> uiState.selectedColor
      OverlayActiveToolKind.HIGHLIGHTER -> uiState.selectedHighlightColor
      OverlayActiveToolKind.ERASER -> MaterialTheme.colorScheme.tertiary
      OverlayActiveToolKind.TEXT -> MaterialTheme.colorScheme.primary
      OverlayActiveToolKind.TOUCH -> MaterialTheme.colorScheme.secondary
    }

  val bubbleMorphTransition =
    updateTransition(targetState = isBubbleCollapsed, label = "overlayBubbleMorph")
  LaunchedEffect(
    isBubbleCollapsed,
    bubbleDiameterPx,
    bubbleMorphTransition.currentState,
    bubbleMorphTransition.targetState,
  ) {
    if (
      isBubbleCollapsed &&
        bubbleMorphTransition.currentState &&
        bubbleMorphTransition.targetState
    ) {
      onDesiredContentSizeChanged(IntSize(bubbleDiameterPx, bubbleDiameterPx))
    }
  }

  val latestOnDragStart by rememberUpdatedState(onDragStart)
  val latestOnDragByRaw by rememberUpdatedState(onDragByRaw)
  val latestOnDragEnd by rememberUpdatedState(onDragEnd)
  val latestOnExpandFromBubble by rememberUpdatedState(onExpandFromBubble)
  val latestOnDesiredContentSizeChanged by rememberUpdatedState(onDesiredContentSizeChanged)

  val doubleTapGuard = remember { OverlayDoubleTapGuard() }
  CompositionLocalProvider(LocalOverlayDoubleTapGuard provides doubleTapGuard) {
  bubbleMorphTransition.AnimatedContent(
    contentAlignment = bubbleContentAlignment,
    transitionSpec = {
      (fadeIn(tween(240, delayMillis = 30, easing = FastOutSlowInEasing)) +
        scaleIn(
          initialScale = 0.78f,
          animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
        )) togetherWith
        (fadeOut(tween(170, easing = FastOutSlowInEasing)) +
          scaleOut(
            targetScale = 0.78f,
            animationSpec = tween(170, easing = FastOutSlowInEasing),
          )) using
        SizeTransform(clip = true) { _, _ ->
          spring(dampingRatio = 0.90f, stiffness = 340f)
        }
    },
  ) { collapsedToBubble ->
    if (collapsedToBubble) {
      Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = containerShadow,
        border = containerBorder,
        modifier =
          Modifier.size(bubbleDiameter)
            .scale(dragScale)
            .testTag("overlay_collapsed_bubble"),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          AndroidView(
            factory = { ctx ->
              FrameLayout(ctx).apply {
                contentDescription = ctx.getString(R.string.cd_expand_overlay_bubble)
                val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
                var lastRawX = 0f
                var lastRawY = 0f
                var downRawX = 0f
                var downRawY = 0f
                var movedFar = false
                setOnTouchListener { v, event ->
                  when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                      v.parent?.requestDisallowInterceptTouchEvent(true)
                      lastRawX = event.rawX
                      lastRawY = event.rawY
                      downRawX = event.rawX
                      downRawY = event.rawY
                      movedFar = false
                      true
                    }
                    MotionEvent.ACTION_MOVE -> {
                      v.parent?.requestDisallowInterceptTouchEvent(true)
                      val dx = event.rawX - lastRawX
                      val dy = event.rawY - lastRawY
                      if (!movedFar && kotlin.math.hypot(event.rawX - downRawX, event.rawY - downRawY) > touchSlop) {
                        movedFar = true
                        latestOnDragStart()
                        latestOnDragByRaw(event.rawX - downRawX, event.rawY - downRawY)
                      } else if (movedFar) {
                        latestOnDragByRaw(dx, dy)
                      }
                      lastRawX = event.rawX
                      lastRawY = event.rawY
                      true
                    }
                    MotionEvent.ACTION_UP -> {
                      v.parent?.requestDisallowInterceptTouchEvent(false)
                      if (movedFar) {
                        latestOnDragEnd()
                      } else {
                        latestOnExpandFromBubble()
                      }
                      movedFar = false
                      true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                      v.parent?.requestDisallowInterceptTouchEvent(false)
                      if (movedFar) {
                        latestOnDragEnd()
                      }
                      movedFar = false
                      true
                    }
                    else -> false
                  }
                }
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
          OverlayBubbleIcon(
            toolKind = activeToolKind,
            tint = bubbleIconTint,
            iconSize = (spec.toolIconSize + 4.dp),
            isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
          )
        }
      }
      return@AnimatedContent
    }

  Surface(
    shape = RoundedCornerShape(spec.cornerRadius),
    color = containerColor,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = containerShadow,
    border = containerBorder,
    modifier =
      Modifier.scale(dragScale)
        .widthIn(max = maxAllowedWidth)
        .heightIn(max = maxAllowedHeight)
        .observeOverlayInteraction(onInteraction = onOverlayInteraction)
        .detectOverlayDoubleTap(
          enabled = uiState.doubleClickToCollapseEnabled,
          onDoubleTap = onDoubleTapToBubble,
        )
        .pillSwipeToCollapse(
          isHorizontal = isHorizontal,
          horizontalLeftToRight = ltr,
          isCollapsed = isCollapsed,
          isDragging = isDragging,
          onToggleCollapse = onToggleCollapse,
        )
        .layout { measurable, constraints ->
          val childConstraints =
            Constraints(
              minWidth = 0,
              maxWidth = maxAllowedWidthPx,
              minHeight = 0,
              maxHeight = maxAllowedHeightPx,
            )
          val placeable = measurable.measure(childConstraints)
          val layoutW = placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
          val layoutH = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
          layout(layoutW, layoutH) { placeable.placeRelative(0, 0) }
        }
        .testTag(if (isHorizontal) "overlay_horizontal_pill" else "overlay_vertical_pill"),
  ) {
    var startFixedSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }
    var scrollableToolsSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }
    var endFixedSize by remember(isHorizontal, ltr, uiState.overlaySize, transparency) {
      mutableStateOf(IntSize.Zero)
    }

    fun reportTotalDesiredSize(
      start: IntSize = startFixedSize,
      middle: IntSize = scrollableToolsSize,
      end: IntSize = endFixedSize,
    ) {
      if (start.width <= 0 || middle.width <= 0 || end.width <= 0) return
      if (start.height <= 0 || middle.height <= 0 || end.height <= 0) return
      val desired =
        if (!isHorizontal) {
          IntSize(
            width = padMinorPx * 2 + maxOf(start.width, middle.width, end.width),
            height =
              padMajorPx * 2 + start.height + spacingPx + middle.height + spacingPx + end.height,
          )
        } else {
          IntSize(
            width =
              padMajorPx * 2 + start.width + spacingPx + middle.width + spacingPx + end.width,
            height = padMinorPx * 2 + maxOf(start.height, middle.height, end.height),
          )
        }
      latestOnDesiredContentSizeChanged(desired)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    if (!isHorizontal) {
      val verticalScrollState = rememberScrollState()
      Column(
        modifier = Modifier.padding(horizontal = spec.padMinor, vertical = spec.padMajor),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spec.spacing),
      ) {
        RawScreenDragHandle(
          isHorizontal = false,
          transparency = transparency,
          spec = spec,
          onDragStart = onDragStart,
          onDragByRaw = onDragByRaw,
          onDragEnd = onDragEnd,
          onDoubleTap = onDoubleTapToBubble,
          modifier =
            Modifier.onSizeChanged {
              startFixedSize = it
              reportTotalDesiredSize(start = it)
            },
        )

        Box(
          modifier =
            Modifier.weight(1f, fill = false)
              .overlayScrollIndicator(
                scrollState = verticalScrollState,
                isHorizontal = false,
                thumbColor = MaterialTheme.colorScheme.onSurface,
              )
        ) {
          Column(
            modifier =
              Modifier.verticalScroll(verticalScrollState, enabled = !isDragging)
                .onSizeChanged {
                  scrollableToolsSize = it
                  reportTotalDesiredSize(middle = it)
                }
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spec.spacing),
          ) {
            PillBrushButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.BRUSH) },
              onLongClick = onLongPressBrush,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onBrushTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillHighlightButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
              onLongClick = onLongPressHighlight,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onHighlightTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillEraserButton(
              uiState = uiState,
              spec = spec,
              onClick = { onSelectTool(DrawingTool.ERASER) },
              onLongClick = onLongPressEraser,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  onEraserTopYChanged(coords.positionInWindow().y.roundToInt())
                },
            )
            PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)

            AnimatedVisibility(
              visible = !isCollapsed,
              enter =
                fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                  expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                  ),
              exit =
                fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                  shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                  ),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spec.spacing),
                modifier = Modifier.testTag("overlay_group_history"),
              ) {
                if (transparency != OverlayTransparency.TRANSPARENT) {
                  HorizontalDivider(
                    color = dividerColor,
                    thickness = 1.dp,
                    modifier = Modifier.width(spec.dividerLength).padding(vertical = 1.dp),
                  )
                }
                PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
              }
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(spec.spacing),
          modifier =
            Modifier.onSizeChanged {
              endFixedSize = it
              reportTotalDesiredSize(end = it)
            },
        ) {
          if (transparency != OverlayTransparency.TRANSPARENT) {
            HorizontalDivider(
              color = dividerColor,
              thickness = 1.dp,
              modifier = Modifier.width(spec.dividerLength).padding(vertical = 1.dp),
            )
          }

          CollapseCloseGroup(
            isHorizontal = false,
            reverseOrder = false,
            isCollapsed = isCollapsed,
            baseRotation = 0f,
            transparency = transparency,
            spec = spec,
            onToggleCollapse = onToggleCollapse,
            onCloseOverlay = onCloseOverlay,
          )
        }
      }
    } else {
      val horizontalScrollState = rememberScrollState()
      var wasCollapsed by remember { mutableStateOf(isCollapsed) }

      LaunchedEffect(isCollapsed, ltr) {
        if (wasCollapsed && !isCollapsed) {
          delay(310)
          if (horizontalScrollState.maxValue > 2) {
            horizontalScrollState.animateScrollTo(if (ltr) horizontalScrollState.maxValue else 0)
          }
        }
        wasCollapsed = isCollapsed
      }

      Row(
        modifier = Modifier.padding(horizontal = spec.padMajor, vertical = spec.padMinor),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spec.spacing),
      ) {
        if (ltr) {
          RawScreenDragHandle(
            isHorizontal = true,
            transparency = transparency,
            spec = spec,
            onDragStart = onDragStart,
            onDragByRaw = onDragByRaw,
            onDragEnd = onDragEnd,
            onDoubleTap = onDoubleTapToBubble,
            modifier =
              Modifier.onSizeChanged {
                startFixedSize = it
                reportTotalDesiredSize(start = it)
              },
          )

          Box(
            modifier =
              Modifier.weight(1f, fill = false)
                .overlayScrollIndicator(
                  scrollState = horizontalScrollState,
                  isHorizontal = true,
                  thumbColor = MaterialTheme.colorScheme.onSurface,
                )
          ) {
            Row(
              modifier =
                Modifier.horizontalScroll(horizontalScrollState, enabled = !isDragging)
                  .onSizeChanged {
                    scrollableToolsSize = it
                    reportTotalDesiredSize(middle = it)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            ) {
              PillBrushButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.BRUSH) },
                onLongClick = onLongPressBrush,
              )
              PillHighlightButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                onLongClick = onLongPressHighlight,
              )
              PillEraserButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                onLongClick = onLongPressEraser,
              )
              PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)

              AnimatedVisibility(
                visible = !isCollapsed,
                enter =
                  fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                    expandHorizontally(
                      expandFrom = Alignment.Start,
                      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                    ),
                exit =
                  fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                    shrinkHorizontally(
                      shrinkTowards = Alignment.Start,
                      animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(spec.spacing),
                  modifier = Modifier.testTag("overlay_group_history"),
                ) {
                  if (transparency != OverlayTransparency.TRANSPARENT) {
                    VerticalDivider(
                      color = dividerColor,
                      thickness = 1.dp,
                      modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
                    )
                  }
                  PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                  PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            modifier =
              Modifier.onSizeChanged {
                endFixedSize = it
                reportTotalDesiredSize(end = it)
              },
          ) {
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
            CollapseCloseGroup(
              isHorizontal = true,
              reverseOrder = false,
              isCollapsed = isCollapsed,
              baseRotation = -90f,
              transparency = transparency,
              spec = spec,
              onToggleCollapse = onToggleCollapse,
              onCloseOverlay = onCloseOverlay,
            )
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            modifier =
              Modifier.onSizeChanged {
                startFixedSize = it
                reportTotalDesiredSize(start = it)
              },
          ) {
            CollapseCloseGroup(
              isHorizontal = true,
              reverseOrder = true,
              isCollapsed = isCollapsed,
              baseRotation = 90f,
              transparency = transparency,
              spec = spec,
              onToggleCollapse = onToggleCollapse,
              onCloseOverlay = onCloseOverlay,
            )
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
          }

          Box(
            modifier =
              Modifier.weight(1f, fill = false)
                .overlayScrollIndicator(
                  scrollState = horizontalScrollState,
                  isHorizontal = true,
                  thumbColor = MaterialTheme.colorScheme.onSurface,
                )
          ) {
            Row(
              modifier =
                Modifier.horizontalScroll(horizontalScrollState, enabled = !isDragging)
                  .onSizeChanged {
                    scrollableToolsSize = it
                    reportTotalDesiredSize(middle = it)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(spec.spacing),
            ) {
              AnimatedVisibility(
                visible = !isCollapsed,
                enter =
                  fadeIn(tween(240, delayMillis = 30, easing = OVERLAY_COLLAPSE_EASING)) +
                    expandHorizontally(
                      expandFrom = Alignment.End,
                      animationSpec = tween(280, easing = OVERLAY_COLLAPSE_EASING),
                    ),
                exit =
                  fadeOut(tween(180, easing = OVERLAY_COLLAPSE_EASING)) +
                    shrinkHorizontally(
                      shrinkTowards = Alignment.End,
                      animationSpec = tween(250, easing = OVERLAY_COLLAPSE_EASING),
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(spec.spacing),
                  modifier = Modifier.testTag("overlay_group_history"),
                ) {
                  PillUndoButton(enabled = uiState.canUndo, spec = spec, onClick = onUndo)
                  PillRedoButton(enabled = uiState.canRedo, spec = spec, onClick = onRedo)
                  if (transparency != OverlayTransparency.TRANSPARENT) {
                    VerticalDivider(
                      color = dividerColor,
                      thickness = 1.dp,
                      modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
                    )
                  }
                }
              }

              PillTouchButton(uiState = uiState, spec = spec, onClick = onToggleTouchMode)
              PillEraserButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                onLongClick = onLongPressEraser,
              )
              PillHighlightButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                onLongClick = onLongPressHighlight,
              )
              PillBrushButton(
                uiState = uiState,
                spec = spec,
                onClick = { onSelectTool(DrawingTool.BRUSH) },
                onLongClick = onLongPressBrush,
              )
            }
          }

          RawScreenDragHandle(
            isHorizontal = true,
            transparency = transparency,
            spec = spec,
            onDragStart = onDragStart,
            onDragByRaw = onDragByRaw,
            onDragEnd = onDragEnd,
            onDoubleTap = onDoubleTapToBubble,
            modifier =
              Modifier.onSizeChanged {
                endFixedSize = it
                reportTotalDesiredSize(end = it)
              },
          )
        }
      }
    }
    }
  }
  }
  }
}
