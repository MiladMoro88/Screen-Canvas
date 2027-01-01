package com.sc.freecanvas

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingTool
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.overlay.ClickAnimStyle
import com.sc.overlay.FloatingBrushSettingsMenu
import com.sc.overlay.FloatingClearConfirmMenu
import com.sc.overlay.FloatingHighlightSettingsMenu
import com.sc.overlay.FloatingTextSettingsMenu
import com.sc.overlay.LocalOverlayDoubleTapGuard
import com.sc.overlay.OverlayActiveToolKind
import com.sc.overlay.OverlayBubbleIcon
import com.sc.overlay.OverlayDoubleTapGuard
import com.sc.overlay.OverlayGestureColorPickerPopup
import com.sc.overlay.OverlayGestureSizePickerPopup
import com.sc.overlay.OverlayGestureSliderPopup
import com.sc.overlay.OverlayGestureTransparencyPickerPopup
import com.sc.overlay.OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS
import com.sc.overlay.OverlayPopover
import com.sc.overlay.OverlaySessionPlacement
import com.sc.overlay.OverlaySessionPositionMemory
import com.sc.overlay.OverlaySizeSpec
import com.sc.overlay.OverlaySliderKind
import com.sc.overlay.PillCollapseButton
import com.sc.overlay.PillIconButton
import com.sc.overlay.PillRedoButton
import com.sc.overlay.PillUndoButton
import com.sc.overlay.computeEdgeSnapTarget
import com.sc.overlay.detectOverlayDoubleTap
import com.sc.overlay.observeOverlayInteraction
import com.sc.overlay.overlayBubbleDiameterFor
import com.sc.overlay.overlaySizeSpec
import com.sc.overlay.pillSwipeToCollapse
import com.sc.overlay.popoverContainerAlpha
import com.sc.overlay.resolveOverlayActiveToolKind
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.liveBackdropBlur
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val FREE_PILL_ANIM_MS = 180
private val FreeCollapseEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val FreePopoverEnterEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val FreePopoverExitEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@Composable
internal fun FreeCanvasToolOverlay(
  uiState: FreeCanvasUiState,
  chromeVisible: Boolean,
  backExitProgress: Float = 0f,
  disableBlur: Boolean,
  isCollapsed: Boolean,
  openPopover: OverlayPopover,
  backdrop: BackdropCaptureState?,
  topBarBottomPx: Int,
  topBarLeftPx: Int = 0,
  bottomObscuredPx: Int = 0,
  onDismissPopover: () -> Unit,
  onSelectTool: (DrawingTool) -> Unit,
  onClickTextTool: () -> Unit,
  onToggleTouchMode: () -> Unit = {},
  onLongPressBrush: () -> Unit,
  onLongPressHighlight: () -> Unit,
  onLongPressText: () -> Unit = {},
  onLongPressEraser: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleCollapse: () -> Unit,
  onClearCanvas: () -> Unit,
  onPillBoundsChanged: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
  onBrushThicknessChange: (Float) -> Unit,
  onSelectColor: (Color) -> Unit,
  onHighlightThicknessChange: (Float) -> Unit,
  onHighlightOpacityChange: (Int) -> Unit,
  onSelectHighlightColor: (Color) -> Unit,
  onTextFontSizeChange: (Float) -> Unit = {},
  onSelectTextColorIndex: (Int) -> Unit = {},
  onToggleTextCheckboxEveryLine: (Boolean) -> Unit = {},
  onEraserThicknessChange: (Float) -> Unit,
  onUpdateBrushPaletteColor: (Int, Color) -> Unit,
  onResetBrushPaletteColor: (Int) -> Unit,
  onUpdateHighlightPaletteColor: (Int, Color) -> Unit,
  onResetHighlightPaletteColor: (Int) -> Unit,
  onSelectSize: (OverlaySize) -> Unit,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = AbsoluteAlignment.TopLeft,
  ) {
    val density = LocalDensity.current
    val parentW = constraints.maxWidth.coerceAtLeast(1)
    val parentH = constraints.maxHeight.coerceAtLeast(1)
    val marginPx = with(density) { 10.dp.roundToPx() }
    val safeLeftPx = topBarLeftPx.coerceAtLeast(0)
    val minXPx = marginPx + safeLeftPx
    val safeTopPx = (topBarBottomPx + marginPx).coerceAtLeast(marginPx)
    val safeBottomPx = bottomObscuredPx.coerceAtLeast(0)
    val usableW = (parentW - safeLeftPx).coerceAtLeast(1)
    val usableH = (parentH - safeTopPx - safeBottomPx).coerceAtLeast(1)
    val maxPillW =
      (maxWidth - 20.dp - with(density) { safeLeftPx.toDp() }).coerceAtLeast(64.dp)
    val maxPillH =
      with(density) { (usableH - marginPx * 2).coerceAtLeast(100).toDp() }

    val spec = overlaySizeSpec(uiState.overlaySize)
    val isHorizontal = uiState.overlayDirection == OverlayDirection.HORIZONTAL
    val blurEnabled =
      !disableBlur && backdrop != null && uiState.overlayTransparency != OverlayTransparency.OPAQUE

    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var anchoredRight by remember { mutableStateOf(true) }
    var initializedPlacement by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var isBubbleCollapsed by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    val isLandscapeNow = parentW > parentH
    var lastPlacementKey by remember {
      mutableStateOf(Pair(isLandscapeNow, uiState.overlayDirection))
    }

    val pillOffsetX = remember { Animatable(0f) }
    val pillOffsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    var brushButtonOffsetInPillY by remember { mutableIntStateOf(0) }
    var highlightButtonOffsetInPillY by remember { mutableIntStateOf(0) }
    var textButtonOffsetInPillY by remember { mutableIntStateOf(0) }
    var eraserButtonOffsetInPillY by remember { mutableIntStateOf(0) }

    val fallbackW = with(density) { (if (isHorizontal) 320.dp else 56.dp).roundToPx() }
    val fallbackH = with(density) { (if (isHorizontal) 56.dp else 360.dp).roundToPx() }
    val measuredW = if (pillSize.width > 0) pillSize.width else fallbackW
    val measuredH = if (pillSize.height > 0) pillSize.height else fallbackH

    fun defaultPositionFor(direction: OverlayDirection, w: Int, h: Int): Offset {
      val maxX = (parentW - w - marginPx).coerceAtLeast(minXPx)
      val maxY = (parentH - safeBottomPx - h - marginPx).coerceAtLeast(safeTopPx)
      return if (direction == OverlayDirection.HORIZONTAL) {
        val x = (safeLeftPx + ((usableW - w) / 2)).coerceIn(minXPx, maxX)
        Offset(x.toFloat(), safeTopPx.toFloat())
      } else {
        val y = (safeTopPx + ((usableH - h) / 2)).coerceIn(safeTopPx, maxY)
        Offset(maxX.toFloat(), y.toFloat())
      }
    }

    fun resolveSessionOrDefaultPosition(
      landscape: Boolean,
      direction: OverlayDirection,
      w: Int,
      h: Int,
    ): Pair<Offset, Boolean> {
      val maxX = (parentW - w - marginPx).coerceAtLeast(minXPx)
      val maxY = (parentH - safeBottomPx - h - marginPx).coerceAtLeast(safeTopPx)
      val saved =
        if (isBubbleCollapsed) {
          OverlaySessionPositionMemory.freeCanvasSession.getBubble(landscape, direction)
        } else {
          OverlaySessionPositionMemory.freeCanvasSession.get(landscape, direction)
        }
      if (saved == null) {
        return defaultPositionFor(direction, w, h) to true
      }
      val rangeX = (maxX - minXPx).coerceAtLeast(0)
      val rangeY = (maxY - safeTopPx).coerceAtLeast(0)
      val x =
        if (direction == OverlayDirection.VERTICAL) {
          if (saved.anchoredRight) maxX else minXPx
        } else {
          (minXPx + (rangeX * saved.xFraction.coerceIn(0f, 1f))).roundToInt().coerceIn(minXPx, maxX)
        }
      val y =
        if (direction == OverlayDirection.HORIZONTAL) {
          if (saved.anchoredBottom) maxY else safeTopPx
        } else {
          (safeTopPx + (rangeY * saved.yFraction.coerceIn(0f, 1f)))
            .roundToInt()
            .coerceIn(safeTopPx, maxY)
        }
      return Offset(x.toFloat(), y.toFloat()) to saved.anchoredRight
    }

    LaunchedEffect(
      uiState.autoCollapseOverlayEnabled,
      isBubbleCollapsed,
      isDragging,
      openPopover,
      chromeVisible,
      interactionTick,
    ) {
      if (
        uiState.autoCollapseOverlayEnabled &&
          chromeVisible &&
          !isBubbleCollapsed &&
          !isDragging &&
          openPopover == OverlayPopover.NONE
      ) {
        delay(OVERLAY_AUTO_COLLAPSE_TIMEOUT_MS)
        isBubbleCollapsed = true
      }
    }

    LaunchedEffect(pillSize, isHorizontal, isLandscapeNow, parentW, parentH, safeTopPx, minXPx, safeBottomPx) {
      if (pillSize.width <= 0 || pillSize.height <= 0) return@LaunchedEffect
      val maxX = (parentW - pillSize.width - marginPx).coerceAtLeast(minXPx).toFloat()
      val maxY = (parentH - safeBottomPx - pillSize.height - marginPx).coerceAtLeast(safeTopPx).toFloat()
      val currentKey = Pair(isLandscapeNow, uiState.overlayDirection)
      if (!initializedPlacement || currentKey != lastPlacementKey) {
        val (targetPos, targetRight) =
          resolveSessionOrDefaultPosition(
            landscape = isLandscapeNow,
            direction = uiState.overlayDirection,
            w = pillSize.width,
            h = pillSize.height,
          )
        pillOffsetX.snapTo(targetPos.x)
        pillOffsetY.snapTo(targetPos.y)
        anchoredRight = targetRight
        lastPlacementKey = currentKey
        initializedPlacement = true
      } else if (!isDragging) {
        if (!isHorizontal) {
          pillOffsetX.snapTo(if (anchoredRight) maxX else minXPx.toFloat())
          val targetY = pillOffsetY.value.coerceIn(safeTopPx.toFloat(), maxY)
          if (safeBottomPx > 0 && pillOffsetY.value > maxY + 1f) {
            pillOffsetY.animateTo(targetY, tween(230, easing = FreeCollapseEasing))
          } else {
            pillOffsetY.snapTo(targetY)
          }
        } else {
          val centerY = pillOffsetY.value + pillSize.height / 2f
          val snappedY = if (centerY > (safeTopPx + parentH - safeBottomPx) / 2f) maxY else safeTopPx.toFloat()
          pillOffsetX.snapTo(pillOffsetX.value.coerceIn(minXPx.toFloat(), maxX))
          if (safeBottomPx > 0 && pillOffsetY.value > maxY + 1f) {
            pillOffsetY.animateTo(snappedY, tween(230, easing = FreeCollapseEasing))
          } else {
            pillOffsetY.snapTo(snappedY)
          }
        }
      }
    }

    LaunchedEffect(uiState.overlayDirection) {
      if (pillSize.width > 0 && pillSize.height > 0) {
        val w = if (isHorizontal) maxOf(pillSize.width, fallbackW) else minOf(pillSize.width, fallbackW)
        val h = if (isHorizontal) minOf(pillSize.height, fallbackH) else maxOf(pillSize.height, fallbackH)
        val (target, targetRight) =
          resolveSessionOrDefaultPosition(
            landscape = isLandscapeNow,
            direction = uiState.overlayDirection,
            w = w,
            h = h,
          )
        anchoredRight = targetRight
        lastPlacementKey = Pair(isLandscapeNow, uiState.overlayDirection)
        pillOffsetX.animateTo(target.x, tween(220, easing = FreeCollapseEasing))
        pillOffsetY.animateTo(target.y, tween(220, easing = FreeCollapseEasing))
      }
    }

    val slideProgress = remember { Animatable(0f) }
    LaunchedEffect(chromeVisible, initializedPlacement) {
      if (!initializedPlacement) return@LaunchedEffect
      if (chromeVisible) {
        if (slideProgress.value < 0.99f) {
          slideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FreeCollapseEasing),
          )
        }
      } else {
        slideProgress.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 180, easing = FreePopoverExitEasing),
        )
      }
    }

    val anchoredTarget =
      openPopover.takeIf {
        it == OverlayPopover.BRUSH_SETTINGS ||
          it == OverlayPopover.HIGHLIGHT_SETTINGS ||
          it == OverlayPopover.TEXT_SETTINGS ||
          it == OverlayPopover.CLEAR_CONFIRM
      }
    var displayedAnchoredPopover by remember { mutableStateOf(OverlayPopover.NONE) }
    if (anchoredTarget != null) {
      displayedAnchoredPopover = anchoredTarget
    }
    val anchoredVisibleState =
      remember { MutableTransitionState(false) }.apply {
        targetState = anchoredTarget != null
      }
    val anchoredShowing =
      (anchoredVisibleState.currentState || anchoredVisibleState.targetState) &&
        displayedAnchoredPopover != OverlayPopover.NONE

    val centeredTarget =
      openPopover.takeIf { it.isCenteredGesturePopup && it != OverlayPopover.GESTURE_SETTINGS }
    var displayedCenteredPopover by remember { mutableStateOf(OverlayPopover.NONE) }
    if (centeredTarget != null) {
      displayedCenteredPopover = centeredTarget
    }
    val centeredVisibleState =
      remember { MutableTransitionState(false) }.apply {
        targetState = centeredTarget != null
      }
    val centeredShowing =
      (centeredVisibleState.currentState || centeredVisibleState.targetState) &&
        displayedCenteredPopover != OverlayPopover.NONE

    // Keep live backdrop blur consumers in sync while dragging or opening/closing
    val pillAnimating =
      isDragging ||
        slideProgress.isRunning ||
        pillOffsetX.isRunning ||
        pillOffsetY.isRunning ||
        anchoredVisibleState.currentState != anchoredVisibleState.targetState ||
        centeredVisibleState.currentState != centeredVisibleState.targetState
    LaunchedEffect(blurEnabled, pillAnimating) {
      if (blurEnabled && pillAnimating) {
        while (true) {
          withFrameNanos { backdrop.invalidateConsumers() }
        }
      }
    }

    val fallbackInitial = defaultPositionFor(uiState.overlayDirection, measuredW, measuredH)
    val resolvedX = if (initializedPlacement) pillOffsetX.value else fallbackInitial.x
    val resolvedY = if (initializedPlacement) pillOffsetY.value else fallbackInitial.y

    val clampedBackExit = backExitProgress.coerceIn(0f, 1f)
    val remaining = maxOf((1f - slideProgress.value).coerceIn(0f, 1f), clampedBackExit)
    val slideOffsetX =
      if (!isHorizontal) {
        if (anchoredRight) {
          val travelRight =
            ((parentW - resolvedX) + marginPx).coerceAtLeast(measuredW + marginPx * 2f)
          travelRight * remaining
        } else {
          val travelLeft =
            (resolvedX + measuredW + marginPx).coerceAtLeast(measuredW + marginPx * 2f)
          -travelLeft * remaining
        }
      } else {
        0f
      }
    val slideOffsetY =
      if (isHorizontal) {
        val centerY = resolvedY + measuredH / 2f
        if (centerY <= (safeTopPx + parentH) / 2f) {
          val travelTop =
            (resolvedY + measuredH + marginPx).coerceAtLeast(measuredH + safeTopPx + marginPx.toFloat())
          -travelTop * remaining
        } else {
          val travelBottom =
            ((parentH - resolvedY) + marginPx).coerceAtLeast(measuredH + marginPx * 2f)
          travelBottom * remaining
        }
      } else {
        0f
      }

    // Floating toolbar pill (liveBackdropBlur when blur is active + Semi-Transparent)
    Box(
      modifier =
        Modifier.absoluteOffset {
          IntOffset(
            x = (resolvedX + slideOffsetX).roundToInt(),
            y = (resolvedY + slideOffsetY).roundToInt(),
          )
        }
          .graphicsLayer {
            val slideAlpha =
              if (!initializedPlacement) 0f
              else (slideProgress.value / 0.35f).coerceIn(0f, 1f)
            val backAlpha = (1f - ((clampedBackExit - 0.65f).coerceAtLeast(0f) / 0.35f)).coerceIn(0f, 1f)
            alpha = slideAlpha * backAlpha
          }
          .onSizeChanged { pillSize = it }
    ) {
      LaunchedEffect(isBubbleCollapsed, resolvedX, resolvedY, measuredW, measuredH, initializedPlacement) {
        if (!initializedPlacement || isBubbleCollapsed || measuredW <= 0 || measuredH <= 0) {
          onPillBoundsChanged(null)
        } else {
          onPillBoundsChanged(
            androidx.compose.ui.geometry.Rect(
              left = resolvedX,
              top = resolvedY,
              right = resolvedX + measuredW.toFloat(),
              bottom = resolvedY + measuredH.toFloat(),
            )
          )
        }
      }
      val bubbleDiameter = overlayBubbleDiameterFor(spec)
      val activeToolKind =
        resolveOverlayActiveToolKind(
          selectedTool = uiState.selectedTool,
          isTouchMode = uiState.isTouchMode,
          isTextToolActive = uiState.selectedTextId != null,
        )
      val bubbleIconTint =
        when (activeToolKind) {
          OverlayActiveToolKind.BRUSH -> uiState.selectedColor
          OverlayActiveToolKind.HIGHLIGHTER -> uiState.selectedHighlightColor
          OverlayActiveToolKind.ERASER -> MaterialTheme.colorScheme.tertiary
          OverlayActiveToolKind.TEXT ->
            uiState.textPaletteColors.getOrNull(uiState.selectedTextColorIndex)
              ?: FreeCanvasTextPalette.resolveContrastAutoColor(uiState.canvasBackgroundColor)
          OverlayActiveToolKind.TOUCH -> MaterialTheme.colorScheme.primary
        }
      val bubbleContainerColor by
        animateColorAsState(
          targetValue =
            when (uiState.overlayTransparency) {
              OverlayTransparency.OPAQUE -> MaterialTheme.colorScheme.surfaceContainerLow
              OverlayTransparency.SEMI_TRANSPARENT ->
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = POPUP_BLUR_ACTIVE_ALPHA)
              OverlayTransparency.TRANSPARENT -> Color.Transparent
            },
          animationSpec = tween(FREE_PILL_ANIM_MS, easing = FastOutSlowInEasing),
          label = "freeBubbleColor",
        )
      val bubbleBorder =
        when (uiState.overlayTransparency) {
          OverlayTransparency.OPAQUE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          OverlayTransparency.SEMI_TRANSPARENT ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
          OverlayTransparency.TRANSPARENT -> null
        }
      val bubbleScale by
        animateFloatAsState(
          targetValue = if (isDragging) 0.90f else 1f,
          animationSpec = tween(130, easing = FastOutSlowInEasing),
          label = "freeBubbleDragScale",
        )
      val onBubbleDragEnd: () -> Unit = {
        isDragging = false
        val relativeStartX = (pillOffsetX.value.roundToInt() - safeLeftPx).coerceAtLeast(0)
        val relativeStartY = (pillOffsetY.value.roundToInt() - safeTopPx).coerceAtLeast(0)
        val snap =
          computeEdgeSnapTarget(
            startX = relativeStartX,
            startY = relativeStartY,
            w = measuredW,
            h = measuredH,
            usableW = usableW,
            usableH = usableH,
            direction = uiState.overlayDirection,
            previousAnchoredRight = anchoredRight,
            resetToDefaultEdge = false,
          )
        anchoredRight = snap.anchoredRight
        val maxX = (parentW - measuredW - marginPx).coerceAtLeast(minXPx)
        val maxY = (parentH - measuredH - marginPx).coerceAtLeast(safeTopPx)
        val targetX = (snap.x + safeLeftPx).coerceIn(minXPx, maxX)
        val targetY = (snap.y + safeTopPx).coerceIn(safeTopPx, maxY)
        val rangeX = (maxX - minXPx).coerceAtLeast(1)
        val rangeY = (maxY - safeTopPx).coerceAtLeast(1)
        val bubblePlacement =
          OverlaySessionPlacement(
            xFraction = ((targetX - minXPx).toFloat() / rangeX).coerceIn(0f, 1f),
            yFraction = ((targetY - safeTopPx).toFloat() / rangeY).coerceIn(0f, 1f),
            anchoredRight = snap.anchoredRight,
            anchoredBottom =
              uiState.overlayDirection == OverlayDirection.HORIZONTAL &&
                targetY + measuredH / 2 > (safeTopPx + parentH) / 2,
          )
        OverlaySessionPositionMemory.freeCanvasSession.putBubble(
          isLandscape = isLandscapeNow,
          direction = uiState.overlayDirection,
          placement = bubblePlacement,
        )
        interactionTick++
        scope.launch {
          launch {
            pillOffsetX.animateTo(targetX.toFloat(), tween(260, easing = FreeCollapseEasing))
          }
          launch {
            pillOffsetY.animateTo(targetY.toFloat(), tween(260, easing = FreeCollapseEasing))
          }
        }
      }

      val doubleTapGuard = remember { OverlayDoubleTapGuard() }
      CompositionLocalProvider(LocalOverlayDoubleTapGuard provides doubleTapGuard) {
      AnimatedContent(
        targetState = isBubbleCollapsed,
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
        label = "freeCanvasBubbleMorph",
      ) { collapsedToBubble ->
        if (collapsedToBubble) {
          Surface(
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = if (uiState.overlayTransparency == OverlayTransparency.OPAQUE) 4.dp else 0.dp,
            border = bubbleBorder,
            modifier =
              Modifier.size(bubbleDiameter)
                .scale(bubbleScale)
                .pointerInput(Unit) {
                  detectTapGestures(
                    onTap = {
                      isBubbleCollapsed = false
                      interactionTick++
                    }
                  )
                }
                .pointerInput(parentW, parentH, minXPx, safeTopPx, measuredW, measuredH) {
                  detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      val maxX = (parentW - measuredW - marginPx).coerceAtLeast(minXPx).toFloat()
                      val maxY = (parentH - measuredH - marginPx).coerceAtLeast(safeTopPx).toFloat()
                      scope.launch {
                        pillOffsetX.snapTo((pillOffsetX.value + dragAmount.x).coerceIn(minXPx.toFloat(), maxX))
                        pillOffsetY.snapTo((pillOffsetY.value + dragAmount.y).coerceIn(safeTopPx.toFloat(), maxY))
                      }
                    },
                    onDragEnd = onBubbleDragEnd,
                    onDragCancel = onBubbleDragEnd,
                  )
                }
                .testTag("free_canvas_collapsed_bubble"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.fillMaxSize()
                  .liveBackdropBlur(
                    backdrop = backdrop,
                    enabled = blurEnabled && uiState.overlayTransparency == OverlayTransparency.SEMI_TRANSPARENT,
                    shape = CircleShape,
                    scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
                    alwaysLive = true,
                  )
                  .background(bubbleContainerColor),
            ) {
              OverlayBubbleIcon(
                toolKind = activeToolKind,
                tint = bubbleIconTint,
                iconSize = spec.toolIconSize + 4.dp,
                isDarkTheme = uiState.isDarkTheme,
              )
            }
          }
        } else {
          FreeCanvasPillSurface(
            uiState = uiState,
            spec = spec,
            isCollapsed = isCollapsed,
            isDragging = isDragging,
            maxAllowedWidth = maxPillW,
            maxAllowedHeight = maxPillH,
            backdrop = backdrop,
            blurEnabled = blurEnabled,
            onBrushTopYChanged = { brushButtonOffsetInPillY = it },
            onHighlightTopYChanged = { highlightButtonOffsetInPillY = it },
            onTextTopYChanged = { textButtonOffsetInPillY = it },
            onEraserTopYChanged = { eraserButtonOffsetInPillY = it },
            onSelectTool = onSelectTool,
            onClickTextTool = onClickTextTool,
            onToggleTouchMode = onToggleTouchMode,
            onLongPressBrush = onLongPressBrush,
            onLongPressHighlight = onLongPressHighlight,
            onLongPressText = onLongPressText,
            onLongPressEraser = onLongPressEraser,
            onUndo = onUndo,
            onRedo = onRedo,
            onToggleCollapse = onToggleCollapse,
            onDoubleTapToBubble = {
              onDismissPopover()
              isBubbleCollapsed = true
            },
            onDragStart = { isDragging = true },
            onDragBy = { dx, dy ->
              val maxX = (parentW - measuredW - marginPx).coerceAtLeast(minXPx).toFloat()
              val maxY = (parentH - measuredH - marginPx).coerceAtLeast(safeTopPx).toFloat()
              scope.launch {
                pillOffsetX.snapTo((pillOffsetX.value + dx).coerceIn(minXPx.toFloat(), maxX))
                pillOffsetY.snapTo((pillOffsetY.value + dy).coerceIn(safeTopPx.toFloat(), maxY))
              }
            },
            onDragEnd = onBubbleDragEnd,
            onOverlayInteraction = { interactionTick++ },
          )
        }
      }
      }
    }

    // Popover backdrop dim/outside-tap & menus (anchored for long-press tools, centered for gesture popups)
    val popoverActive = openPopover != OverlayPopover.NONE && openPopover != OverlayPopover.GESTURE_SETTINGS
    if (popoverActive) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(openPopover) {
              detectTapGestures { onDismissPopover() }
            }
      )
    }

    if (anchoredShowing) {
      val menuWidthPx =
        with(density) {
          (if (displayedAnchoredPopover == OverlayPopover.CLEAR_CONFIRM) 196.dp else 220.dp).roundToPx()
        }
      val gapPx = with(density) { 10.dp.roundToPx() }
      val anchorX =
        if (anchoredRight) {
          (pillOffsetX.value.roundToInt() - menuWidthPx - gapPx).coerceAtLeast(minXPx)
        } else {
          (pillOffsetX.value.roundToInt() + measuredW + gapPx).coerceAtMost(
            (parentW - menuWidthPx - marginPx).coerceAtLeast(minXPx)
          )
        }
      val localOffsetY =
        when (displayedAnchoredPopover) {
          OverlayPopover.BRUSH_SETTINGS -> brushButtonOffsetInPillY
          OverlayPopover.HIGHLIGHT_SETTINGS -> highlightButtonOffsetInPillY
          OverlayPopover.TEXT_SETTINGS -> textButtonOffsetInPillY
          OverlayPopover.CLEAR_CONFIRM -> eraserButtonOffsetInPillY
          else -> 0
        }
      val popoverBackProgress = remember { Animatable(0f) }
      LaunchedEffect(anchoredShowing, displayedAnchoredPopover) {
        if (!anchoredShowing) {
          popoverBackProgress.snapTo(0f)
        }
      }
      PredictiveBackHandler(enabled = openPopover != OverlayPopover.NONE) { progress ->
        try {
          progress.collect { backEvent ->
            popoverBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          }
          onDismissPopover()
        } catch (_: kotlin.coroutines.cancellation.CancellationException) {
          popoverBackProgress.animateTo(0f, spring())
        }
      }

      val anchorY =
        if (!isHorizontal) {
          (pillOffsetY.value.roundToInt() + localOffsetY).coerceIn(
            safeTopPx,
            (parentH - safeBottomPx - with(density) { 260.dp.roundToPx() }).coerceAtLeast(safeTopPx),
          )
        } else {
          val centerY = pillOffsetY.value.roundToInt() + measuredH / 2
          if (centerY < (safeTopPx + parentH - safeBottomPx) / 2) {
            (pillOffsetY.value.roundToInt() + measuredH + gapPx).coerceAtLeast(safeTopPx)
          } else {
            (pillOffsetY.value.roundToInt() - with(density) { 210.dp.roundToPx() } - gapPx).coerceAtLeast(safeTopPx)
          }
        }

      Box(
        modifier =
          Modifier.absoluteOffset { IntOffset(anchorX, anchorY) }
            .graphicsLayer {
              val p = popoverBackProgress.value.coerceIn(0f, 1f)
              translationY = p * with(density) { 88.dp.toPx() }
              alpha = (1f - p * 0.35f).coerceIn(0f, 1f)
            }
      ) {
        AnimatedVisibility(
          visibleState = anchoredVisibleState,
          enter =
            fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
              slideInVertically(
                initialOffsetY = { (it * 0.85f).roundToInt() },
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 400f,
                    visibilityThreshold = IntOffset.VisibilityThreshold,
                  ),
              ),
          exit =
            fadeOut(tween(200, easing = FreePopoverExitEasing)) +
              slideOutVertically(
                targetOffsetY = { (it * 1.45f).roundToInt() },
                animationSpec = tween(220, easing = FreePopoverExitEasing),
              ),
        ) {
          AnimatedContent(
            targetState = displayedAnchoredPopover,
            transitionSpec = {
              (fadeIn(tween(100, easing = FastOutSlowInEasing)) togetherWith
                  fadeOut(tween(75, easing = FastOutSlowInEasing)))
                .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "freeAnchoredPopoverSwitch",
          ) { target ->
            when (target) {
              OverlayPopover.BRUSH_SETTINGS ->
                FloatingBrushSettingsMenu(
                  thicknessPx = uiState.brushThicknessPx,
                  selectedColor = uiState.selectedColor,
                  paletteColors = uiState.paletteColors,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  enableEdgeFadeout = false,
                  onThicknessChange = onBrushThicknessChange,
                  onSelectColor = { color ->
                    onSelectColor(color)
                    onDismissPopover()
                  },
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.HIGHLIGHT_SETTINGS ->
                FloatingHighlightSettingsMenu(
                  thicknessPx = uiState.highlightThicknessPx,
                  opacityAlpha = uiState.highlightOpacityAlpha,
                  selectedColor = uiState.selectedHighlightColor,
                  paletteColors = uiState.highlightPaletteColors,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  enableEdgeFadeout = false,
                  onThicknessChange = onHighlightThicknessChange,
                  onSelectColor = { color ->
                    onSelectHighlightColor(color)
                    onDismissPopover()
                  },
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.TEXT_SETTINGS ->
                FloatingTextSettingsMenu(
                  fontSizeWorld = uiState.textFontSizeWorld,
                  selectedColorIndex = uiState.selectedTextColorIndex,
                  paletteColors = uiState.textPaletteColors,
                  checkboxEveryLine = uiState.newTextCheckboxEveryLine,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  enableEdgeFadeout = false,
                  onFontSizeChange = onTextFontSizeChange,
                  onSelectColorIndex = { colorIndex ->
                    onSelectTextColorIndex(colorIndex)
                    onDismissPopover()
                  },
                  onToggleCheckboxEveryLine = onToggleTextCheckboxEveryLine,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.CLEAR_CONFIRM ->
                FloatingClearConfirmMenu(
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  enableEdgeFadeout = false,
                  onConfirmClear = {
                    onClearCanvas()
                    onDismissPopover()
                  },
                  onCancel = onDismissPopover,
                )
              else -> Unit
            }
          }
        }
      }
    }

    if (centeredShowing) {
      val centeredBackProgress = remember { Animatable(0f) }
      LaunchedEffect(openPopover) {
        if (openPopover == OverlayPopover.NONE) {
          centeredBackProgress.snapTo(0f)
        }
      }
      PredictiveBackHandler(enabled = openPopover != OverlayPopover.NONE) { progress ->
        try {
          progress.collect { backEvent ->
            centeredBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          }
          onDismissPopover()
        } catch (_: kotlin.coroutines.cancellation.CancellationException) {
          centeredBackProgress.animateTo(0f, spring())
        }
      }
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(16.dp)
            .graphicsLayer {
              val p = centeredBackProgress.value.coerceIn(0f, 1f)
              translationY = p * with(density) { 88.dp.toPx() }
              alpha = (1f - p * 0.35f).coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.Center,
      ) {
        AnimatedVisibility(
          visibleState = centeredVisibleState,
          enter =
            fadeIn(tween(180, easing = FreePopoverEnterEasing)) +
              scaleIn(
                initialScale = 0.90f,
                animationSpec = tween(210, easing = FreePopoverEnterEasing),
              ),
          exit =
            fadeOut(tween(160, easing = FreePopoverExitEasing)) +
              scaleOut(
                targetScale = 0.90f,
                animationSpec = tween(180, easing = FreePopoverExitEasing),
              ),
        ) {
          AnimatedContent(
            targetState = displayedCenteredPopover,
            transitionSpec = {
              (fadeIn(tween(100, easing = FastOutSlowInEasing)) togetherWith
                  fadeOut(tween(75, easing = FastOutSlowInEasing)))
                .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "freeCenteredPopoverSwitch",
          ) { target ->
            when (target) {
              OverlayPopover.GESTURE_OVERLAY_SIZE_PICKER ->
                OverlayGestureSizePickerPopup(
                  selectedSize = uiState.overlaySize,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onSelectSize = onSelectSize,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_OVERLAY_TRANSPARENCY_PICKER ->
                OverlayGestureTransparencyPickerPopup(
                  selectedTransparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onSelectTransparency = onSelectTransparency,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_BRUSH_SIZE_SLIDER ->
                OverlayGestureSliderPopup(
                  kind = OverlaySliderKind.BRUSH_SIZE,
                  transparency = uiState.overlayTransparency,
                  brushThicknessPx = uiState.brushThicknessPx,
                  selectedColor = uiState.selectedColor,
                  highlightThicknessPx = uiState.highlightThicknessPx,
                  highlightOpacityPercent = uiState.highlightOpacityPercent,
                  selectedHighlightColor = uiState.selectedHighlightColor,
                  eraserThicknessPx = uiState.eraserThicknessPx,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onValueChange = onBrushThicknessChange,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_HIGHLIGHT_SIZE_SLIDER ->
                OverlayGestureSliderPopup(
                  kind = OverlaySliderKind.HIGHLIGHT_SIZE,
                  transparency = uiState.overlayTransparency,
                  brushThicknessPx = uiState.brushThicknessPx,
                  selectedColor = uiState.selectedColor,
                  highlightThicknessPx = uiState.highlightThicknessPx,
                  highlightOpacityPercent = uiState.highlightOpacityPercent,
                  selectedHighlightColor = uiState.selectedHighlightColor,
                  eraserThicknessPx = uiState.eraserThicknessPx,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onValueChange = onHighlightThicknessChange,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_HIGHLIGHT_OPACITY_SLIDER ->
                OverlayGestureSliderPopup(
                  kind = OverlaySliderKind.HIGHLIGHT_OPACITY,
                  transparency = uiState.overlayTransparency,
                  brushThicknessPx = uiState.brushThicknessPx,
                  selectedColor = uiState.selectedColor,
                  highlightThicknessPx = uiState.highlightThicknessPx,
                  highlightOpacityPercent = uiState.highlightOpacityPercent,
                  selectedHighlightColor = uiState.selectedHighlightColor,
                  eraserThicknessPx = uiState.eraserThicknessPx,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onValueChange = { value -> onHighlightOpacityChange(value.roundToInt()) },
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_ERASER_SIZE_SLIDER ->
                OverlayGestureSliderPopup(
                  kind = OverlaySliderKind.ERASER_SIZE,
                  transparency = uiState.overlayTransparency,
                  brushThicknessPx = uiState.brushThicknessPx,
                  selectedColor = uiState.selectedColor,
                  highlightThicknessPx = uiState.highlightThicknessPx,
                  highlightOpacityPercent = uiState.highlightOpacityPercent,
                  selectedHighlightColor = uiState.selectedHighlightColor,
                  eraserThicknessPx = uiState.eraserThicknessPx,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onValueChange = onEraserThicknessChange,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_BRUSH_COLOR_PICKER ->
                OverlayGestureColorPickerPopup(
                  isHighlight = false,
                  selectedColor = uiState.selectedColor,
                  paletteColors = uiState.paletteColors,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onSelectColor = onSelectColor,
                  onUpdateSlotColor = onUpdateBrushPaletteColor,
                  onResetSlotColor = onResetBrushPaletteColor,
                  onDismiss = onDismissPopover,
                )
              OverlayPopover.GESTURE_HIGHLIGHT_COLOR_PICKER ->
                OverlayGestureColorPickerPopup(
                  isHighlight = true,
                  selectedColor = uiState.selectedHighlightColor,
                  paletteColors = uiState.highlightPaletteColors,
                  transparency = uiState.overlayTransparency,
                  backdrop = backdrop,
                  blurEnabled = blurEnabled,
                  onSelectColor = onSelectHighlightColor,
                  onUpdateSlotColor = onUpdateHighlightPaletteColor,
                  onResetSlotColor = onResetHighlightPaletteColor,
                  onDismiss = onDismissPopover,
                )
              else -> Unit
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FreeCanvasPillSurface(
  uiState: FreeCanvasUiState,
  spec: OverlaySizeSpec,
  isCollapsed: Boolean,
  isDragging: Boolean,
  maxAllowedWidth: Dp,
  maxAllowedHeight: Dp,
  backdrop: BackdropCaptureState?,
  blurEnabled: Boolean,
  onBrushTopYChanged: (Int) -> Unit,
  onHighlightTopYChanged: (Int) -> Unit,
  onTextTopYChanged: (Int) -> Unit,
  onEraserTopYChanged: (Int) -> Unit,
  onSelectTool: (DrawingTool) -> Unit,
  onClickTextTool: () -> Unit,
  onToggleTouchMode: () -> Unit,
  onLongPressBrush: () -> Unit,
  onLongPressHighlight: () -> Unit,
  onLongPressText: () -> Unit,
  onLongPressEraser: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleCollapse: () -> Unit,
  onDoubleTapToBubble: () -> Unit = {},
  onDragStart: () -> Unit,
  onDragBy: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  onOverlayInteraction: () -> Unit = {},
) {
  val dragScale by
    animateFloatAsState(
      targetValue = if (isDragging) 0.90f else 1f,
      animationSpec = tween(130, easing = FastOutSlowInEasing),
      label = "freePillDragScale",
    )
  val isHorizontal = uiState.overlayDirection == OverlayDirection.HORIZONTAL
  val ltr = uiState.horizontalLeftToRight
  val transparency = uiState.overlayTransparency
  val containerShape = RoundedCornerShape(spec.cornerRadius)

  val containerColor by
    animateColorAsState(
      targetValue =
        when (transparency) {
          OverlayTransparency.OPAQUE ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
          OverlayTransparency.SEMI_TRANSPARENT ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(
              alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.72f
            )
          OverlayTransparency.TRANSPARENT -> Color.Transparent
        },
      animationSpec = tween(FREE_PILL_ANIM_MS, easing = FastOutSlowInEasing),
      label = "freePillContainerColor",
    )
  val containerBorder =
    when (transparency) {
      OverlayTransparency.OPAQUE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      OverlayTransparency.SEMI_TRANSPARENT ->
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
      OverlayTransparency.TRANSPARENT -> null
    }
  val dividerColor =
    when (transparency) {
      OverlayTransparency.OPAQUE -> MaterialTheme.colorScheme.outlineVariant
      OverlayTransparency.SEMI_TRANSPARENT ->
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
      OverlayTransparency.TRANSPARENT -> Color.Transparent
    }

  Surface(
    shape = containerShape,
    color = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shadowElevation = if (transparency == OverlayTransparency.OPAQUE) 4.dp else 0.dp,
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
        .testTag(if (isHorizontal) "free_canvas_horizontal_pill" else "free_canvas_vertical_pill"),
  ) {
    Box(
      modifier =
        Modifier.liveBackdropBlur(
          backdrop = backdrop,
          enabled = blurEnabled && transparency == OverlayTransparency.SEMI_TRANSPARENT,
          shape = containerShape,
          scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
          alwaysLive = true,
        )
          .background(containerColor)
    ) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      if (!isHorizontal) {
        val scrollState = rememberScrollState()
        Column(
          modifier =
            Modifier.padding(horizontal = spec.padMinor, vertical = spec.padMajor)
              .verticalScroll(scrollState, enabled = !isDragging),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(spec.spacing),
        ) {
          FreeDragHandle(
            isHorizontal = false,
            transparency = transparency,
            spec = spec,
            onDragStart = onDragStart,
            onDragBy = onDragBy,
            onDragEnd = onDragEnd,
          )
          FreePillToolButtons(
            uiState = uiState,
            spec = spec,
            isHorizontal = false,
            onBrushTopYChanged = onBrushTopYChanged,
            onHighlightTopYChanged = onHighlightTopYChanged,
            onTextTopYChanged = onTextTopYChanged,
            onEraserTopYChanged = onEraserTopYChanged,
            onSelectTool = onSelectTool,
            onClickTextTool = onClickTextTool,
            onToggleTouchMode = onToggleTouchMode,
            onLongPressBrush = onLongPressBrush,
            onLongPressHighlight = onLongPressHighlight,
            onLongPressText = onLongPressText,
            onLongPressEraser = onLongPressEraser,
          )
          AnimatedVisibility(
            visible = !isCollapsed,
            enter =
              fadeIn(tween(240, delayMillis = 30, easing = FreeCollapseEasing)) +
                expandVertically(
                  expandFrom = Alignment.Top,
                  animationSpec = tween(280, easing = FreeCollapseEasing),
                ),
            exit =
              fadeOut(tween(180, easing = FreeCollapseEasing)) +
                shrinkVertically(
                  shrinkTowards = Alignment.Top,
                  animationSpec = tween(250, easing = FreeCollapseEasing),
                ),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(spec.spacing),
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
          if (transparency != OverlayTransparency.TRANSPARENT) {
            HorizontalDivider(
              color = dividerColor,
              thickness = 1.dp,
              modifier = Modifier.width(spec.dividerLength).padding(vertical = 1.dp),
            )
          }
          FreeCollapseWrap(
            transparency = transparency,
            backdrop = backdrop,
            blurEnabled = blurEnabled,
          ) {
            PillCollapseButton(
              isCollapsed = isCollapsed,
              baseRotation = 0f,
              spec = spec,
              onClick = onToggleCollapse,
            )
          }
        }
      } else {
        val scrollState = rememberScrollState()
        Row(
          modifier =
            Modifier.padding(horizontal = spec.padMajor, vertical = spec.padMinor)
              .horizontalScroll(scrollState, enabled = !isDragging),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(spec.spacing),
        ) {
          if (ltr) {
            FreeDragHandle(
              isHorizontal = true,
              transparency = transparency,
              spec = spec,
              onDragStart = onDragStart,
              onDragBy = onDragBy,
              onDragEnd = onDragEnd,
            )
            FreePillToolButtons(
              uiState = uiState,
              spec = spec,
              isHorizontal = true,
              onBrushTopYChanged = onBrushTopYChanged,
              onHighlightTopYChanged = onHighlightTopYChanged,
              onTextTopYChanged = onTextTopYChanged,
              onEraserTopYChanged = onEraserTopYChanged,
              onSelectTool = onSelectTool,
              onClickTextTool = onClickTextTool,
              onToggleTouchMode = onToggleTouchMode,
              onLongPressBrush = onLongPressBrush,
              onLongPressHighlight = onLongPressHighlight,
              onLongPressText = onLongPressText,
              onLongPressEraser = onLongPressEraser,
            )
            AnimatedVisibility(
              visible = !isCollapsed,
              enter =
                fadeIn(tween(240, delayMillis = 30, easing = FreeCollapseEasing)) +
                  expandHorizontally(
                    expandFrom = Alignment.Start,
                    animationSpec = tween(280, easing = FreeCollapseEasing),
                  ),
              exit =
                fadeOut(tween(180, easing = FreeCollapseEasing)) +
                  shrinkHorizontally(
                    shrinkTowards = Alignment.Start,
                    animationSpec = tween(250, easing = FreeCollapseEasing),
                  ),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spec.spacing),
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
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
            FreeCollapseWrap(
              transparency = transparency,
              backdrop = backdrop,
              blurEnabled = blurEnabled,
            ) {
              PillCollapseButton(
                isCollapsed = isCollapsed,
                baseRotation = -90f,
                spec = spec,
                onClick = onToggleCollapse,
              )
            }
          } else {
            FreeCollapseWrap(
              transparency = transparency,
              backdrop = backdrop,
              blurEnabled = blurEnabled,
            ) {
              PillCollapseButton(
                isCollapsed = isCollapsed,
                baseRotation = 90f,
                spec = spec,
                onClick = onToggleCollapse,
              )
            }
            if (transparency != OverlayTransparency.TRANSPARENT) {
              VerticalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.height(spec.dividerLength).padding(horizontal = 1.dp),
              )
            }
            AnimatedVisibility(
              visible = !isCollapsed,
              enter =
                fadeIn(tween(240, delayMillis = 30, easing = FreeCollapseEasing)) +
                  expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec = tween(280, easing = FreeCollapseEasing),
                  ),
              exit =
                fadeOut(tween(180, easing = FreeCollapseEasing)) +
                  shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = tween(250, easing = FreeCollapseEasing),
                  ),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spec.spacing),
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
            FreePillToolButtons(
              uiState = uiState,
              spec = spec,
              isHorizontal = true,
              reverseHorizontalOrder = true,
              onBrushTopYChanged = onBrushTopYChanged,
              onHighlightTopYChanged = onHighlightTopYChanged,
              onTextTopYChanged = onTextTopYChanged,
              onEraserTopYChanged = onEraserTopYChanged,
              onSelectTool = onSelectTool,
              onClickTextTool = onClickTextTool,
              onToggleTouchMode = onToggleTouchMode,
              onLongPressBrush = onLongPressBrush,
              onLongPressHighlight = onLongPressHighlight,
              onLongPressText = onLongPressText,
              onLongPressEraser = onLongPressEraser,
            )
            FreeDragHandle(
              isHorizontal = true,
              transparency = transparency,
              spec = spec,
              onDragStart = onDragStart,
              onDragBy = onDragBy,
              onDragEnd = onDragEnd,
            )
          }
        }
      }
      }
    }
  }
}

@Composable
private fun FreeCollapseWrap(
  transparency: OverlayTransparency,
  backdrop: BackdropCaptureState?,
  blurEnabled: Boolean,
  content: @Composable () -> Unit,
) {
  if (transparency != OverlayTransparency.OPAQUE) {
    val capsuleAlpha =
      if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else popoverContainerAlpha(transparency)
    val capsuleShape = RoundedCornerShape(percent = 50)
    Surface(
      shape = capsuleShape,
      color = Color.Transparent,
      border =
        BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = capsuleAlpha),
        ),
    ) {
      Box(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = capsuleShape,
            alwaysLive = true,
          )
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = capsuleAlpha))
            .padding(3.dp)
      ) {
        content()
      }
    }
  } else {
    content()
  }
}

@Composable
private fun FreeDragHandle(
  isHorizontal: Boolean,
  transparency: OverlayTransparency,
  spec: OverlaySizeSpec,
  onDragStart: () -> Unit,
  onDragBy: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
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
      Modifier.then(
          if (isHorizontal) Modifier.size(width = spec.handleMinor, height = spec.handleMajor)
          else Modifier.size(width = spec.handleMajor, height = spec.handleMinor)
        )
        .clip(RoundedCornerShape(percent = 50))
        .background(handleBg)
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { onDragStart() },
            onDragEnd = { onDragEnd() },
            onDragCancel = { onDragEnd() },
            onDrag = { change, dragAmount ->
              change.consume()
              onDragBy(dragAmount.x, dragAmount.y)
            },
          )
        }
        .testTag("free_canvas_drag_handle"),
  ) {
    Icon(
      imageVector = Icons.Rounded.DragHandle,
      contentDescription = stringResource(R.string.cd_drag_handle),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.size(spec.handleIconSize)
          .graphicsLayer { rotationZ = if (isHorizontal) 90f else 0f },
    )
  }
}

@Composable
private fun FreePillToolButtons(
  uiState: FreeCanvasUiState,
  spec: OverlaySizeSpec,
  isHorizontal: Boolean,
  reverseHorizontalOrder: Boolean = false,
  onBrushTopYChanged: (Int) -> Unit,
  onHighlightTopYChanged: (Int) -> Unit,
  onTextTopYChanged: (Int) -> Unit,
  onEraserTopYChanged: (Int) -> Unit,
  onSelectTool: (DrawingTool) -> Unit,
  onClickTextTool: () -> Unit,
  onToggleTouchMode: () -> Unit,
  onLongPressBrush: () -> Unit,
  onLongPressHighlight: () -> Unit,
  onLongPressText: () -> Unit,
  onLongPressEraser: () -> Unit,
) {
  val brushButton: @Composable () -> Unit = {
    PillIconButton(
      selected = uiState.selectedTool == DrawingTool.BRUSH && !uiState.isTouchMode,
      accentColor = uiState.selectedColor,
      spec = spec,
      clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
      contentDescription = stringResource(R.string.tool_brush),
      testTag = "overlay_brush_button",
      onClick = { onSelectTool(DrawingTool.BRUSH) },
      onLongClick = onLongPressBrush,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          onBrushTopYChanged(coords.positionInParent().y.roundToInt())
        },
    ) { tint ->
      Icon(
        imageVector = Icons.Rounded.Brush,
        contentDescription = stringResource(R.string.tool_brush),
        tint = tint,
        modifier = Modifier.size(spec.toolIconSize),
      )
    }
  }
  val highlightButton: @Composable () -> Unit = {
    PillIconButton(
      selected = uiState.selectedTool == DrawingTool.HIGHLIGHTER && !uiState.isTouchMode,
      accentColor = uiState.selectedHighlightColor,
      spec = spec,
      clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
      contentDescription = stringResource(R.string.tool_highlighter),
      testTag = "overlay_highlight_button",
      onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
      onLongClick = onLongPressHighlight,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          onHighlightTopYChanged(coords.positionInParent().y.roundToInt())
        },
    ) { tint ->
      Icon(
        painter = painterResource(id = R.drawable.ic_highlighter_tool),
        contentDescription = stringResource(R.string.tool_highlighter),
        tint = tint,
        modifier = Modifier.size(spec.toolIconSize),
      )
    }
  }
  val textButton: @Composable () -> Unit = {
    PillIconButton(
      selected = false,
      accentColor = MaterialTheme.colorScheme.primary,
      spec = spec,
      clickAnimStyle = ClickAnimStyle.POP_TEXT,
      contentDescription = stringResource(R.string.tool_text),
      testTag = "overlay_text_button",
      onClick = onClickTextTool,
      onLongClick = onLongPressText,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          onTextTopYChanged(coords.positionInParent().y.roundToInt())
        },
    ) { tint ->
      Icon(
        imageVector = Icons.Rounded.Title,
        contentDescription = stringResource(R.string.tool_text),
        tint = tint,
        modifier = Modifier.size(spec.toolIconSize),
      )
    }
  }
  val touchModeButton: @Composable () -> Unit = {
    PillIconButton(
      selected = uiState.isTouchMode,
      accentColor = MaterialTheme.colorScheme.secondary,
      spec = spec,
      clickAnimStyle = ClickAnimStyle.PULSE_POP,
      contentDescription = stringResource(R.string.tool_touch),
      testTag = "free_canvas_touch_mode_button",
      onClick = onToggleTouchMode,
    ) { tint ->
      Icon(
        imageVector = Icons.Rounded.TouchApp,
        contentDescription = stringResource(R.string.tool_touch),
        tint = tint,
        modifier = Modifier.size(spec.toolIconSize),
      )
    }
  }
  val eraserButton: @Composable () -> Unit = {
    PillIconButton(
      selected = uiState.selectedTool == DrawingTool.ERASER && !uiState.isTouchMode,
      accentColor = MaterialTheme.colorScheme.tertiary,
      spec = spec,
      clickAnimStyle = ClickAnimStyle.TILT_WIGGLE,
      contentDescription = stringResource(R.string.tool_eraser),
      testTag = "overlay_eraser_button",
      onClick = { onSelectTool(DrawingTool.ERASER) },
      onLongClick = onLongPressEraser,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          onEraserTopYChanged(coords.positionInParent().y.roundToInt())
        },
    ) { tint ->
      Icon(
        painter = painterResource(id = R.drawable.ic_eraser_tool),
        contentDescription = stringResource(R.string.tool_eraser),
        tint = tint,
        modifier = Modifier.size(spec.toolIconSize),
      )
    }
  }

  if (isHorizontal && reverseHorizontalOrder) {
    touchModeButton()
    eraserButton()
    textButton()
    highlightButton()
    brushButton()
  } else {
    brushButton()
    highlightButton()
    textButton()
    eraserButton()
    touchModeButton()
  }
}
