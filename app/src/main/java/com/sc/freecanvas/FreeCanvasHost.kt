package com.sc.freecanvas

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.sc.R
import com.sc.drawing.DrawingTool
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFeedbackKind
import com.sc.overlay.OverlayPopover
import com.sc.overlay.drawFingerGestureFeedback
import com.sc.ui.AdaptiveTextColorInfoDialog
import com.sc.overlay.hudToastContainerAlpha
import com.sc.overlay.hudToastShadowElevation
import com.sc.ui.MainMenuFreeCanvasSaveSlotContent
import com.sc.ui.components.AnimatedColorPickerModal
import com.sc.ui.components.AnimatedSaveLoadIcon
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.FreeCanvasScrollbars
import com.sc.ui.components.FreeCanvasStrokesCanvas
import com.sc.ui.components.GestureConfiguratorModal
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.PredictiveBackImeDismissHandler
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.bottomCurvedTopBarBorder
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.endCurvedSideBarBorder
import com.sc.ui.components.freeCanvasSurroundColor
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val FREE_CANVAS_MORPH_DURATION_MS = 260
private const val FREE_CANVAS_CLOSE_MORPH_DURATION_MS = 280
private const val FREE_CANVAS_OUTSIDE_CLOSE_DURATION_MS = 420
private const val FREE_CANVAS_OUTSIDE_COLLAPSE_END_FRAC = 0.62f
private const val FREE_CANVAS_PREDICTIVE_SHRINK_FRAC = 0.70f
private const val FREE_CANVAS_PREDICTIVE_DIALOG_FRAC = 0.30f
private const val FREE_CANVAS_UNSAVED_CANCEL_MORPH_MS = 420
private const val FREE_CANVAS_UNSAVED_RESTORE_MS = 360
private val FreeCanvasBoundsEasing = CubicBezierEasing(0.32f, 0f, 0.14f, 1f)
private val FreeCanvasColorEasing = CubicBezierEasing(0.28f, 0.10f, 0.22f, 1f)
private val FreeCanvasCornerFinalEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val TopBarDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private class MorphClipShape(
  private val leftPx: Float,
  private val topPx: Float,
  private val widthPx: Float,
  private val heightPx: Float,
  private val cornerRadiusPx: Float,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val safeW = widthPx.coerceAtLeast(1f)
    val safeH = heightPx.coerceAtLeast(1f)
    val r = cornerRadiusPx.coerceIn(0f, minOf(safeW, safeH) / 2f)
    return Outline.Rounded(
      RoundRect(
        left = leftPx,
        top = topPx,
        right = leftPx + safeW,
        bottom = topPx + safeH,
        cornerRadius = CornerRadius(r, r),
      )
    )
  }
}

internal data class FreeCanvasMorphVisualState(
  val leftPx: Float,
  val topPx: Float,
  val widthPx: Float,
  val heightPx: Float,
  val cornerDpValue: Float,
  val colorProgress: Float,
  val labelAlpha: Float,
)

internal fun computeFreeCanvasMorphVisualState(
  rawProgress: Float,
  startRect: Rect,
  fullWidthPx: Float,
  fullHeightPx: Float,
  startCornerDp: Float = 27f,
): FreeCanvasMorphVisualState {
  val rawT = rawProgress.coerceIn(0f, 1f)
  val boundsT = FreeCanvasBoundsEasing.transform(rawT)
  val colorT = FreeCanvasColorEasing.transform(rawT)
  val midCornerDp = minOf(startCornerDp, 20f)
  // Keep corners visibly rounded through most of growth, then ease smoothly to 0.dp at the end
  val cornerDpValue =
    if (rawT <= 0.72f) {
      val phase1 = (rawT / 0.72f).coerceIn(0f, 1f)
      startCornerDp + (midCornerDp - startCornerDp) * phase1
    } else {
      val phase2 = FreeCanvasCornerFinalEasing.transform(((rawT - 0.72f) / 0.28f).coerceIn(0f, 1f))
      (midCornerDp * (1f - phase2)).coerceAtLeast(0f)
    }
  val labelAlpha = (1f - rawT / 0.26f).coerceIn(0f, 1f)
  return FreeCanvasMorphVisualState(
    leftPx = startRect.left + (0f - startRect.left) * boundsT,
    topPx = startRect.top + (0f - startRect.top) * boundsT,
    widthPx = startRect.width + (fullWidthPx - startRect.width) * boundsT,
    heightPx = startRect.height + (fullHeightPx - startRect.height) * boundsT,
    cornerDpValue = cornerDpValue,
    colorProgress = colorT,
    labelAlpha = labelAlpha,
  )
}

internal enum class FreeCanvasLaunchPhase {
  CLOSED,
  MORPHING_OPEN,
  OPEN,
  MORPHING_CLOSED,
}

internal fun resolveFreeCanvasMorphTargetRect(
  rawBounds: Rect?,
  fullWidthPx: Float,
  fullHeightPx: Float,
  defaultHeightPx: Float,
  stickyTopBarActive: Boolean,
  stickyTopBarBottomPx: Float,
  isClosing: Boolean,
): Pair<Rect, Boolean> {
  if (rawBounds == null || rawBounds.width <= 1f || rawBounds.height <= 1f) {
    return Rect(
      left = fullWidthPx * 0.08f,
      top = fullHeightPx * 0.35f,
      right = fullWidthPx * 0.92f,
      bottom = fullHeightPx * 0.35f + defaultHeightPx,
    ) to false
  }
  val isBehindTopBar =
    stickyTopBarActive &&
      stickyTopBarBottomPx > 1f &&
      rawBounds.top < stickyTopBarBottomPx + 10f
  if (isClosing && isBehindTopBar) {
    val h = rawBounds.height.coerceAtLeast(1f)
    val tuckedTop = (stickyTopBarBottomPx + 10f - h).coerceAtLeast(-h)
    return Rect(
      left = rawBounds.left,
      top = tuckedTop,
      right = rawBounds.right,
      bottom = tuckedTop + h,
    ) to true
  }
  return rawBounds to false
}

internal enum class FreeCanvasCloseEdge {
  NONE,
  ABOVE_VIEWPORT,
  BELOW_VIEWPORT,
}

internal data class FreeCanvasOutsideClosePlan(
  val edge: FreeCanvasCloseEdge,
  val buttonAnchorRect: Rect,
  val buttonExitRect: Rect,
  val slidesToButtonPosition: Boolean = false,
)

internal data class FreeCanvasOutsideCloseVisualState(
  val morphVisual: FreeCanvasMorphVisualState,
  val tintAlpha: Float,
  val isButtonSlidePhase: Boolean,
  val slideOutProgress: Float,
)

internal fun resolveFreeCanvasOutsideClosePlan(
  rawBounds: Rect?,
  fullWidthPx: Float,
  fullHeightPx: Float,
  defaultHeightPx: Float,
  stickyTopBarActive: Boolean,
  stickyTopBarBottomPx: Float,
  viewportBottomInsetPx: Float,
  anchorMarginPx: Float,
  isClosing: Boolean,
): FreeCanvasOutsideClosePlan? {
  if (!isClosing) return null
  if (rawBounds == null || rawBounds.width <= 1f || rawBounds.height <= 1f) return null
  val visibleTopPx =
    if (stickyTopBarActive && stickyTopBarBottomPx > 1f) stickyTopBarBottomPx else 0f
  val isAbove = rawBounds.top < visibleTopPx
  val isBelow = rawBounds.bottom > fullHeightPx
  if (!isAbove && !isBelow) return null

  val w = rawBounds.width.coerceAtLeast(1f)
  val h = rawBounds.height.coerceAtLeast(defaultHeightPx.coerceAtLeast(1f))
  val left = rawBounds.left.coerceIn(0f, (fullWidthPx - w).coerceAtLeast(0f))
  val right = left + w

  return if (isAbove) {
    val anchorTop =
      (visibleTopPx + anchorMarginPx)
        .coerceAtMost((fullHeightPx - h - anchorMarginPx).coerceAtLeast(0f))
    // In portrait (stickyTopBarActive), if the button is merely occluded under the top bar
    // (still within the screen span), slide up to the exact button location.
    // In landscape (no sticky top bar above), always slide completely up off-screen.
    val isUnderTopBarOnScreen = stickyTopBarActive && rawBounds.bottom > 0f
    val exitTop =
      if (isUnderTopBarOnScreen) {
        rawBounds.top
      } else {
        (-h - anchorMarginPx).coerceAtMost(visibleTopPx - h - 4f)
      }
    FreeCanvasOutsideClosePlan(
      edge = FreeCanvasCloseEdge.ABOVE_VIEWPORT,
      buttonAnchorRect = Rect(left, anchorTop, right, anchorTop + h),
      buttonExitRect = Rect(left, exitTop, right, exitTop + h),
      slidesToButtonPosition = isUnderTopBarOnScreen,
    )
  } else {
    val anchorBottom = (fullHeightPx - viewportBottomInsetPx - anchorMarginPx).coerceAtLeast(h)
    val anchorTop = anchorBottom - h
    val isPartiallyBelowOnScreen = rawBounds.top < fullHeightPx
    val exitTop =
      if (isPartiallyBelowOnScreen) {
        rawBounds.top
      } else {
        fullHeightPx + anchorMarginPx
      }
    FreeCanvasOutsideClosePlan(
      edge = FreeCanvasCloseEdge.BELOW_VIEWPORT,
      buttonAnchorRect = Rect(left, anchorTop, right, anchorTop + h),
      buttonExitRect = Rect(left, exitTop, right, exitTop + h),
      slidesToButtonPosition = isPartiallyBelowOnScreen,
    )
  }
}

internal fun computeFreeCanvasOutsideCloseVisualState(
  rawVisualProgress: Float,
  plan: FreeCanvasOutsideClosePlan,
  fullWidthPx: Float,
  fullHeightPx: Float,
  startCornerDp: Float = 27f,
): FreeCanvasOutsideCloseVisualState {
  val closeT = (1f - rawVisualProgress.coerceIn(0f, 1f)).coerceIn(0f, 1f)
  val isSlidePhase = closeT >= FREE_CANVAS_OUTSIDE_COLLAPSE_END_FRAC
  return if (!isSlidePhase) {
    val collapseT = (closeT / FREE_CANVAS_OUTSIDE_COLLAPSE_END_FRAC).coerceIn(0f, 1f)
    val morphVisual =
      computeFreeCanvasMorphVisualState(
        rawProgress = 1f - collapseT,
        startRect = plan.buttonAnchorRect,
        fullWidthPx = fullWidthPx,
        fullHeightPx = fullHeightPx,
        startCornerDp = startCornerDp,
      )
    val tintAlpha =
      if (collapseT <= 0.25f) 0f
      else ((collapseT - 0.25f) / 0.75f).coerceIn(0f, 1f).pow(1.9f)
    FreeCanvasOutsideCloseVisualState(
      morphVisual = morphVisual,
      tintAlpha = tintAlpha,
      isButtonSlidePhase = false,
      slideOutProgress = 0f,
    )
  } else {
    val slideRaw =
      ((closeT - FREE_CANVAS_OUTSIDE_COLLAPSE_END_FRAC) /
          (1f - FREE_CANVAS_OUTSIDE_COLLAPSE_END_FRAC))
        .coerceIn(0f, 1f)
    val eased = FastOutSlowInEasing.transform(slideRaw)
    val a = plan.buttonAnchorRect
    val b = plan.buttonExitRect
    val slideLeft = a.left + (b.left - a.left) * eased
    val slideTop = a.top + (b.top - a.top) * eased
    FreeCanvasOutsideCloseVisualState(
      morphVisual =
        FreeCanvasMorphVisualState(
          leftPx = slideLeft,
          topPx = slideTop,
          widthPx = a.width,
          heightPx = a.height,
          cornerDpValue = startCornerDp,
          colorProgress = 0f,
          labelAlpha = 1f,
        ),
      tintAlpha = 1f,
      isButtonSlidePhase = true,
      slideOutProgress = eased,
    )
  }
}

internal fun computeFreeCanvasCloseTopBarSlideProgress(
  closeTOverall: Float,
  isShrinkActive: Boolean,
  stickyTopBarActive: Boolean,
  isOutsideCloseActive: Boolean,
): Float {
  if (!isShrinkActive || !stickyTopBarActive) return 0f
  val threshold = if (isOutsideCloseActive) 0.56f else 0.62f
  return ((closeTOverall.coerceIn(0f, 1f) - threshold) / (1f - threshold)).coerceIn(0f, 1f)
}

internal fun computeFreeCanvasHostZIndex(
  isShrinkActive: Boolean,
  stickyTopBarActive: Boolean,
  originBehindTopBar: Boolean,
  rawVisualProgress: Float,
  stickyTopBarBottomPx: Float,
): Float =
  if (
    isShrinkActive &&
      stickyTopBarActive &&
      originBehindTopBar &&
      stickyTopBarBottomPx > 1f &&
      rawVisualProgress <= 0.80f
  ) {
    2f
  } else {
    10f
  }

@Composable
internal fun FreeCanvasHost(
  visible: Boolean,
  originBoundsInRoot: Rect?,
  openOriginBoundsInRoot: Rect? = null,
  openOriginSaveSlot: FreeCanvasSaveSlot? = null,
  openOriginSaveSlotIndex: Int = 0,
  uiState: FreeCanvasUiState? = null,
  disableBlur: Boolean = false,
  autoHideTopBarEnabled: Boolean = true,
  openDirectlyToken: Int = 0,
  stickyTopBarActive: Boolean = false,
  stickyTopBarBottomPx: Float = 0f,
  isLandscape: Boolean = false,
  onHostZIndexChanged: (Float) -> Unit = {},
  onHostActiveChanged: (Boolean) -> Unit = {},
  onOutsideCloseChromeChanged: (
    suppressMainTopBar: Boolean,
    liveTopBarSlideBlur: Boolean,
    topBarSlideProgress: Float,
    isCloseDrivingTopBar: Boolean,
  ) -> Unit = { _, _, _, _ -> },
  onClosingButtonHiddenChanged: (Boolean) -> Unit = {},
  screenBackdrop: BackdropCaptureState? = null,
  onUnsavedBackdropNeededChanged: (Boolean) -> Unit = {},
  onPortraitStatusBarHiddenChanged: (Boolean) -> Unit = {},
  repository: FreeCanvasRepository,
  onRequestClose: () -> Unit,
  onCloseApp: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val hostView = LocalView.current
  val initialDirectOpen = visible && openDirectlyToken > 0
  var phase by remember {
    mutableStateOf(
      if (initialDirectOpen) FreeCanvasLaunchPhase.OPEN else FreeCanvasLaunchPhase.CLOSED
    )
  }
  var hasCompletedOpen by rememberSaveable { mutableStateOf(initialDirectOpen) }
  var lastHandledDirectToken by rememberSaveable {
    mutableIntStateOf(if (initialDirectOpen) openDirectlyToken else 0)
  }
  var pendingSnapDirectMorph by remember { mutableStateOf(false) }
  var workspaceHasInnerOverlay by remember { mutableStateOf(false) }
  var predictiveBackActive by remember { mutableStateOf(false) }
  var interruptedOpenProgress by remember { mutableFloatStateOf(1f) }
  val morphProgress = remember { Animatable(if (initialDirectOpen) 1f else 0f) }
  val backProgress = remember { Animatable(0f) }
  val unsavedBackProgress = remember { Animatable(0f) }
  var unsavedDialogSettled by remember { mutableStateOf(false) }
  var isFinalizingUnsavedClose by remember { mutableStateOf(false) }
  var standaloneUnsavedCollapseActive by remember { mutableStateOf(false) }
  var showStandaloneUnsavedDialog by remember { mutableStateOf(false) }
  val standaloneUnsavedVisibleState = remember { MutableTransitionState(false) }
  standaloneUnsavedVisibleState.targetState = showStandaloneUnsavedDialog
  val standaloneUnsavedDialogActive =
    standaloneUnsavedVisibleState.currentState || standaloneUnsavedVisibleState.targetState
  val standaloneUnsavedTransitioning =
    standaloneUnsavedVisibleState.currentState != standaloneUnsavedVisibleState.targetState
  val standaloneUnsavedBackProgress = remember { Animatable(0f) }
  val coroutineScope = rememberCoroutineScope()

  if (visible && openDirectlyToken > lastHandledDirectToken) {
    lastHandledDirectToken = openDirectlyToken
    predictiveBackActive = false
    unsavedDialogSettled = false
    isFinalizingUnsavedClose = false
    standaloneUnsavedCollapseActive = false
    showStandaloneUnsavedDialog = false
    phase = FreeCanvasLaunchPhase.OPEN
    hasCompletedOpen = true
    pendingSnapDirectMorph = true
  }

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestVisible by rememberUpdatedState(visible)
  var wasVisible by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    onDispose { onPortraitStatusBarHiddenChanged(false) }
  }

  LaunchedEffect(visible) {
    if (visible) {
      wasVisible = true
      repository.ensureInitialSlotOnOpen()
    } else if (wasVisible) {
      wasVisible = false
      unsavedDialogSettled = false
      isFinalizingUnsavedClose = false
      standaloneUnsavedCollapseActive = false
      showStandaloneUnsavedDialog = false
      unsavedBackProgress.snapTo(0f)
      standaloneUnsavedBackProgress.snapTo(0f)
      onUnsavedBackdropNeededChanged(false)
      onPortraitStatusBarHiddenChanged(false)
      repository.commitOrClearTextFocus()
      repository.cancelOrRollbackRecentEdgeStroke()
      repository.persistActiveSlotViewportIfChanged()
      repository.pruneEmptyCanvasSavesOnClose()
    }
  }

  DisposableEffect(lifecycleOwner, repository) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && latestVisible) {
        repository.ensureInitialSlotOnOpen()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(
    visible,
    openDirectlyToken,
    predictiveBackActive,
    pendingSnapDirectMorph,
    standaloneUnsavedCollapseActive,
    isFinalizingUnsavedClose,
  ) {
    if (visible) {
      if (predictiveBackActive || standaloneUnsavedCollapseActive || isFinalizingUnsavedClose) {
        return@LaunchedEffect
      }
      if (pendingSnapDirectMorph || openDirectlyToken > lastHandledDirectToken) {
        pendingSnapDirectMorph = false
        lastHandledDirectToken = openDirectlyToken
        backProgress.snapTo(0f)
        unsavedBackProgress.snapTo(0f)
        standaloneUnsavedBackProgress.snapTo(0f)
        unsavedDialogSettled = false
        showStandaloneUnsavedDialog = false
        morphProgress.snapTo(1f)
        phase = FreeCanvasLaunchPhase.OPEN
        hasCompletedOpen = true
      } else if (phase == FreeCanvasLaunchPhase.CLOSED && hasCompletedOpen) {
        backProgress.snapTo(0f)
        unsavedBackProgress.snapTo(0f)
        standaloneUnsavedBackProgress.snapTo(0f)
        unsavedDialogSettled = false
        showStandaloneUnsavedDialog = false
        morphProgress.snapTo(1f)
        phase = FreeCanvasLaunchPhase.OPEN
      } else if (
        phase == FreeCanvasLaunchPhase.CLOSED ||
          phase == FreeCanvasLaunchPhase.MORPHING_CLOSED ||
          (phase == FreeCanvasLaunchPhase.MORPHING_OPEN && morphProgress.value < 0.999f)
      ) {
        backProgress.snapTo(0f)
        unsavedBackProgress.snapTo(0f)
        standaloneUnsavedBackProgress.snapTo(0f)
        unsavedDialogSettled = false
        showStandaloneUnsavedDialog = false
        if (phase == FreeCanvasLaunchPhase.CLOSED) {
          morphProgress.snapTo(0f)
        }
        phase = FreeCanvasLaunchPhase.MORPHING_OPEN
        val remainingFrac = (1f - morphProgress.value).coerceIn(0f, 1f)
        val openMs = (FREE_CANVAS_MORPH_DURATION_MS * remainingFrac).roundToInt().coerceAtLeast(80)
        morphProgress.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = openMs, easing = LinearEasing),
        )
        phase = FreeCanvasLaunchPhase.OPEN
        hasCompletedOpen = true
      }
    } else if (
      phase == FreeCanvasLaunchPhase.OPEN ||
        phase == FreeCanvasLaunchPhase.MORPHING_OPEN ||
        standaloneUnsavedCollapseActive
    ) {
      val unsavedVisual =
        (1f - (unsavedBackProgress.value / FREE_CANVAS_PREDICTIVE_SHRINK_FRAC).coerceIn(0f, 1f))
          .coerceIn(0f, 1f)
      val startingVisual =
        when {
          unsavedDialogSettled || unsavedBackProgress.value > 0.001f -> unsavedVisual
          phase == FreeCanvasLaunchPhase.OPEN -> (1f - backProgress.value).coerceIn(0f, 1f)
          phase == FreeCanvasLaunchPhase.MORPHING_OPEN ->
            if (predictiveBackActive) {
              (interruptedOpenProgress * (1f - backProgress.value)).coerceIn(0f, 1f)
            } else {
              morphProgress.value.coerceIn(0f, 1f)
            }
          else -> morphProgress.value.coerceIn(0f, 1f)
        }
      val skipMorphClose =
        isFinalizingUnsavedClose ||
          (unsavedDialogSettled &&
            unsavedBackProgress.value >= FREE_CANVAS_PREDICTIVE_SHRINK_FRAC - 0.02f) ||
          (standaloneUnsavedCollapseActive && morphProgress.value <= 0.02f)
      predictiveBackActive = false
      unsavedDialogSettled = false
      isFinalizingUnsavedClose = false
      standaloneUnsavedCollapseActive = false
      showStandaloneUnsavedDialog = false
      unsavedBackProgress.snapTo(0f)
      standaloneUnsavedBackProgress.snapTo(0f)
      onUnsavedBackdropNeededChanged(false)
      backProgress.snapTo(0f)
      repository.clearTransientEffects()
      if (skipMorphClose) {
        morphProgress.snapTo(0f)
        repository.commitOrClearTextFocus()
        repository.cancelOrRollbackRecentEdgeStroke()
        hasCompletedOpen = false
        phase = FreeCanvasLaunchPhase.CLOSED
        onUnsavedBackdropNeededChanged(false)
        onOutsideCloseChromeChanged(false, false, 0f, false)
        onClosingButtonHiddenChanged(false)
        onHostZIndexChanged(10f)
        onHostActiveChanged(false)
      } else {
        morphProgress.snapTo(startingVisual)
        phase = FreeCanvasLaunchPhase.MORPHING_CLOSED
        val rootHeightPx = hostView.height.toFloat()
        val visibleTopPx =
          if (stickyTopBarActive && stickyTopBarBottomPx > 1f) stickyTopBarBottomPx else 0f
        val isOriginOutsideViewport =
          originBoundsInRoot != null &&
            originBoundsInRoot.width > 1f &&
            originBoundsInRoot.height > 1f &&
            (originBoundsInRoot.top < visibleTopPx ||
              (rootHeightPx > 1f && originBoundsInRoot.bottom > rootHeightPx))
        val baseDurationMs =
          if (isOriginOutsideViewport) {
            FREE_CANVAS_OUTSIDE_CLOSE_DURATION_MS
          } else {
            FREE_CANVAS_CLOSE_MORPH_DURATION_MS
          }
        val closeMs = (baseDurationMs * startingVisual).roundToInt().coerceAtLeast(60)
        morphProgress.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = closeMs, easing = LinearEasing),
        )
        repository.commitOrClearTextFocus()
        repository.cancelOrRollbackRecentEdgeStroke()
        repository.clearTransientEffects()
        hasCompletedOpen = false
        phase = FreeCanvasLaunchPhase.CLOSED
        onUnsavedBackdropNeededChanged(false)
        onOutsideCloseChromeChanged(false, false, 0f, false)
        onClosingButtonHiddenChanged(false)
        onHostZIndexChanged(10f)
        onHostActiveChanged(false)
      }
    }
  }

  LaunchedEffect(phase) {
    onHostActiveChanged(phase != FreeCanvasLaunchPhase.CLOSED)
  }
  DisposableEffect(Unit) {
    onDispose {
      onUnsavedBackdropNeededChanged(false)
      onOutsideCloseChromeChanged(false, false, 0f, false)
      onClosingButtonHiddenChanged(false)
      onHostZIndexChanged(10f)
      onHostActiveChanged(false)
    }
  }

  if (phase == FreeCanvasLaunchPhase.CLOSED) {
    SideEffect {
      onUnsavedBackdropNeededChanged(false)
      onOutsideCloseChromeChanged(false, false, 0f, false)
      onClosingButtonHiddenChanged(false)
      onHostZIndexChanged(10f)
      onHostActiveChanged(false)
    }
    return
  }

  if (uiState == null) {
    val systemDarkTheme = isSystemInDarkTheme()
    LaunchedEffect(systemDarkTheme, repository) {
      repository.updateSystemDarkTheme(systemDarkTheme)
    }
  }
  val resolvedUiState = uiState ?: repository.state.collectAsStateWithLifecycle().value

  val needsUnsavedConfirm =
    resolvedUiState.hasUnsavedChanges &&
      (resolvedUiState.hasAnyDrawing ||
        resolvedUiState.activeSaveSlotId != null ||
        resolvedUiState.isViewingPdf) &&
      !resolvedUiState.isPdfViewMode
  val latestNeedsUnsavedConfirm by rememberUpdatedState(needsUnsavedConfirm)
  val hostFallbackBackdrop =
    if (!disableBlur && screenBackdrop == null) rememberBackdropCaptureState() else null
  val resolvedUnsavedBackdrop = screenBackdrop ?: hostFallbackBackdrop

  val isExternalPdfViewOnly =
    resolvedUiState.isPdfViewMode && !resolvedUiState.pdfViewOpenedFromInAppSave

  val performDirectClose: () -> Unit = {
    val currentState = repository.state.value
    if (currentState.isPdfViewMode && !currentState.pdfViewOpenedFromInAppSave) {
      repository.exitPdfViewMode(context)
      onCloseApp()
      (context as? Activity)?.finish()
    } else if (currentState.isPdfViewMode) {
      repository.exitPdfViewMode(context)
      onRequestClose()
    } else {
      repository.persistActiveSlotViewportIfChanged()
      onRequestClose()
    }
  }

  val triggerStandaloneUnsavedCloseConfirm: () -> Unit = {
    if (
      !unsavedDialogSettled &&
        !isFinalizingUnsavedClose &&
        !standaloneUnsavedCollapseActive &&
        !showStandaloneUnsavedDialog
    ) {
      predictiveBackActive = false
      repository.cancelOrRollbackRecentEdgeStroke()
      repository.commitOrClearTextFocus()
      repository.clearTransientEffects()
      val startingVisual =
        if (phase == FreeCanvasLaunchPhase.OPEN) (1f - backProgress.value).coerceIn(0f, 1f)
        else morphProgress.value.coerceIn(0f, 1f)
      standaloneUnsavedCollapseActive = true
      showStandaloneUnsavedDialog = false
      coroutineScope.launch {
        backProgress.snapTo(0f)
        morphProgress.snapTo(startingVisual)
        phase = FreeCanvasLaunchPhase.MORPHING_CLOSED
        val closeMs =
          (FREE_CANVAS_CLOSE_MORPH_DURATION_MS * startingVisual).roundToInt().coerceAtLeast(80)
        morphProgress.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = closeMs, easing = LinearEasing),
        )
        standaloneUnsavedBackProgress.snapTo(0f)
        showStandaloneUnsavedDialog = true
      }
    }
  }

  val cancelUnsavedCloseConfirm: () -> Unit = {
    if (!isFinalizingUnsavedClose) {
      unsavedDialogSettled = false
      coroutineScope.launch {
        unsavedBackProgress.animateTo(
          targetValue = 0f,
          animationSpec =
            tween(durationMillis = FREE_CANVAS_UNSAVED_CANCEL_MORPH_MS, easing = FastOutSlowInEasing),
        )
        predictiveBackActive = false
      }
    }
  }

  val cancelStandaloneUnsavedCloseConfirm: () -> Unit = {
    if (!isFinalizingUnsavedClose && (standaloneUnsavedCollapseActive || showStandaloneUnsavedDialog)) {
      showStandaloneUnsavedDialog = false
      coroutineScope.launch {
        standaloneUnsavedBackProgress.snapTo(0f)
        delay(60L)
        if (latestVisible && !isFinalizingUnsavedClose) {
          phase = FreeCanvasLaunchPhase.MORPHING_OPEN
          val remainingFrac = (1f - morphProgress.value).coerceIn(0f, 1f)
          val restoreMs =
            (FREE_CANVAS_UNSAVED_RESTORE_MS * remainingFrac).roundToInt().coerceAtLeast(160)
          morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = restoreMs, easing = LinearEasing),
          )
          phase = FreeCanvasLaunchPhase.OPEN
          hasCompletedOpen = true
          standaloneUnsavedCollapseActive = false
        }
      }
    }
  }

  val finalizeUnsavedClose: (saveFirst: Boolean) -> Unit = { saveFirst ->
    if (!isFinalizingUnsavedClose) {
      isFinalizingUnsavedClose = true
      val fromStandalone = standaloneUnsavedCollapseActive || showStandaloneUnsavedDialog
      if (saveFirst) {
        repository.saveAndCloseCurrentCanvas()
      } else {
        repository.discardUnsavedChangesForClose()
      }
      coroutineScope.launch {
        if (fromStandalone) {
          showStandaloneUnsavedDialog = false
          withTimeoutOrNull(260L) {
            while (
              standaloneUnsavedVisibleState.currentState ||
                standaloneUnsavedVisibleState.targetState
            ) {
              withFrameNanos {}
            }
          }
        } else {
          val startBack = unsavedBackProgress.value
          if (startBack > FREE_CANVAS_PREDICTIVE_SHRINK_FRAC) {
            unsavedBackProgress.animateTo(
              targetValue = FREE_CANVAS_PREDICTIVE_SHRINK_FRAC,
              animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            )
          }
        }
        // Switch phase to MORPHING_CLOSED with morphProgress at 0f BEFORE resetting unsaved flags so full canvas never flashes open.
        morphProgress.snapTo(0f)
        backProgress.snapTo(0f)
        phase = FreeCanvasLaunchPhase.MORPHING_CLOSED
        unsavedDialogSettled = false
        standaloneUnsavedCollapseActive = false
        unsavedBackProgress.snapTo(0f)
        standaloneUnsavedBackProgress.snapTo(0f)
        onUnsavedBackdropNeededChanged(false)
        repository.commitOrClearTextFocus()
        repository.cancelOrRollbackRecentEdgeStroke()
        repository.clearTransientEffects()
        onRequestClose()
        withTimeoutOrNull(160L) {
          while (latestVisible) {
            withFrameNanos {}
          }
        }
        if (!latestVisible) {
          morphProgress.snapTo(0f)
          backProgress.snapTo(0f)
          unsavedBackProgress.snapTo(0f)
          hasCompletedOpen = false
          phase = FreeCanvasLaunchPhase.CLOSED
          onUnsavedBackdropNeededChanged(false)
          onOutsideCloseChromeChanged(false, false, 0f, false)
          onClosingButtonHiddenChanged(false)
          onHostZIndexChanged(10f)
          onHostActiveChanged(false)
        } else {
          unsavedBackProgress.snapTo(0f)
          backProgress.snapTo(0f)
          morphProgress.snapTo(1f)
          phase = FreeCanvasLaunchPhase.OPEN
        }
        isFinalizingUnsavedClose = false
      }
    }
  }

  val hostBackEnabled =
    visible &&
      (phase == FreeCanvasLaunchPhase.OPEN || phase == FreeCanvasLaunchPhase.MORPHING_OPEN) &&
      !workspaceHasInnerOverlay &&
      !unsavedDialogSettled &&
      !standaloneUnsavedCollapseActive &&
      !showStandaloneUnsavedDialog &&
      !isFinalizingUnsavedClose

  if (LocalOnBackPressedDispatcherOwner.current != null && !isExternalPdfViewOnly) {
    PredictiveBackHandler(enabled = hostBackEnabled) { progress ->
      var clearedEdgeOnStart = false
      var startedUnsavedFlow = false
      var sawDragEvents = false
      var dragEventCount = 0
      var invalidatedThresholdCapture = false
      try {
        progress.collect { backEvent ->
          dragEventCount++
          if (dragEventCount >= 2 || backEvent.progress > 0.02f) {
            sawDragEvents = true
          }
          if (!clearedEdgeOnStart) {
            clearedEdgeOnStart = true
            startedUnsavedFlow = latestNeedsUnsavedConfirm && phase == FreeCanvasLaunchPhase.OPEN
            interruptedOpenProgress =
              if (phase == FreeCanvasLaunchPhase.OPEN) 1f
              else morphProgress.value.coerceIn(0.05f, 1f)
            if (!startedUnsavedFlow || sawDragEvents) {
              predictiveBackActive = true
            }
            repository.cancelOrRollbackRecentEdgeStroke()
            repository.commitOrClearTextFocus()
          }
          // Offset progress so completing the system swipe reaches 100% cleanly
          val p = (backEvent.progress / 0.72f).coerceIn(0f, 1f)
          if (startedUnsavedFlow) {
            if (sawDragEvents) {
              predictiveBackActive = true
              unsavedBackProgress.snapTo(p)
              if (p >= FREE_CANVAS_PREDICTIVE_SHRINK_FRAC && !disableBlur) {
                if (!invalidatedThresholdCapture) {
                  invalidatedThresholdCapture = true
                  resolvedUnsavedBackdrop?.invalidate()
                } else {
                  resolvedUnsavedBackdrop?.invalidateConsumers()
                }
              }
            }
          } else {
            backProgress.snapTo(p)
          }
        }
        if (startedUnsavedFlow || (latestNeedsUnsavedConfirm && phase == FreeCanvasLaunchPhase.OPEN)) {
          if (sawDragEvents && unsavedBackProgress.value > 0.01f) {
            predictiveBackActive = false
            repository.cancelOrRollbackRecentEdgeStroke()
            repository.commitOrClearTextFocus()
            unsavedDialogSettled = true
            coroutineScope.launch {
              unsavedBackProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
              )
            }
          } else {
            predictiveBackActive = false
            unsavedBackProgress.snapTo(0f)
            triggerStandaloneUnsavedCloseConfirm()
          }
        } else {
          val finalVisual =
            if (phase == FreeCanvasLaunchPhase.OPEN) (1f - backProgress.value).coerceIn(0f, 1f)
            else (interruptedOpenProgress * (1f - backProgress.value)).coerceIn(0f, 1f)
          morphProgress.snapTo(finalVisual)
          predictiveBackActive = false
          repository.cancelOrRollbackRecentEdgeStroke()
          repository.commitOrClearTextFocus()
          performDirectClose()
        }
      } catch (e: CancellationException) {
        if (startedUnsavedFlow) {
          unsavedDialogSettled = false
          coroutineScope.launch {
            unsavedBackProgress.animateTo(
              targetValue = 0f,
              animationSpec =
                tween(
                  durationMillis = FREE_CANVAS_UNSAVED_CANCEL_MORPH_MS,
                  easing = FastOutSlowInEasing,
                ),
            )
            predictiveBackActive = false
          }
        } else {
          coroutineScope.launch {
            if (phase == FreeCanvasLaunchPhase.MORPHING_OPEN) {
              val resumedVisual = (interruptedOpenProgress * (1f - backProgress.value)).coerceIn(0f, 1f)
              morphProgress.snapTo(resumedVisual)
              backProgress.snapTo(0f)
              predictiveBackActive = false
            } else {
              backProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 160, easing = TopBarDecelerateEasing),
              )
              predictiveBackActive = false
            }
          }
        }
        throw e
      }
    }

    PredictiveBackHandler(
      enabled = visible && unsavedDialogSettled && !isFinalizingUnsavedClose
    ) { progress ->
      try {
        progress.collect { backEvent ->
          val p = (backEvent.progress / 0.72f).coerceIn(0f, 1f)
          unsavedBackProgress.snapTo(
            (1f - p * FREE_CANVAS_PREDICTIVE_DIALOG_FRAC)
              .coerceIn(FREE_CANVAS_PREDICTIVE_SHRINK_FRAC, 1f)
          )
          if (!disableBlur) {
            resolvedUnsavedBackdrop?.invalidateConsumers()
          }
        }
        cancelUnsavedCloseConfirm()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          if (unsavedDialogSettled && !isFinalizingUnsavedClose) {
            unsavedBackProgress.animateTo(
              targetValue = 1f,
              animationSpec = tween(durationMillis = 150, easing = TopBarDecelerateEasing),
            )
          }
        }
        throw e
      }
    }

    PredictiveBackHandler(
      enabled = visible && showStandaloneUnsavedDialog && !isFinalizingUnsavedClose
    ) { progress ->
      try {
        progress.collect { backEvent ->
          standaloneUnsavedBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            resolvedUnsavedBackdrop?.invalidateConsumers()
          }
        }
        cancelStandaloneUnsavedCloseConfirm()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          if (showStandaloneUnsavedDialog && !isFinalizingUnsavedClose) {
            standaloneUnsavedBackProgress.animateTo(
              targetValue = 0f,
              animationSpec = tween(durationMillis = 150, easing = TopBarDecelerateEasing),
            )
          }
        }
        throw e
      }
    }
  } else if (isExternalPdfViewOnly) {
    BackHandler(enabled = hostBackEnabled) {
      predictiveBackActive = false
      repository.cancelOrRollbackRecentEdgeStroke()
      repository.commitOrClearTextFocus()
      performDirectClose()
    }
  } else {
    BackHandler(enabled = hostBackEnabled) {
      predictiveBackActive = false
      repository.cancelOrRollbackRecentEdgeStroke()
      repository.commitOrClearTextFocus()
      if (latestNeedsUnsavedConfirm) {
        triggerStandaloneUnsavedCloseConfirm()
      } else {
        performDirectClose()
      }
    }
    BackHandler(enabled = visible && unsavedDialogSettled && !isFinalizingUnsavedClose) {
      cancelUnsavedCloseConfirm()
    }
    BackHandler(enabled = visible && showStandaloneUnsavedDialog && !isFinalizingUnsavedClose) {
      cancelStandaloneUnsavedCloseConfirm()
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("free_canvas_host")) {
    val density = LocalDensity.current
    val fullW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val fullH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
    val activeOriginBounds =
      if (phase == FreeCanvasLaunchPhase.MORPHING_OPEN) {
        openOriginBoundsInRoot ?: originBoundsInRoot
      } else {
        originBoundsInRoot
      }
    val isClosingOrShrinking =
      phase == FreeCanvasLaunchPhase.MORPHING_CLOSED ||
        standaloneUnsavedCollapseActive ||
        ((phase == FreeCanvasLaunchPhase.OPEN || phase == FreeCanvasLaunchPhase.MORPHING_OPEN) &&
          (predictiveBackActive || backProgress.value > 0.001f)) ||
        (!standaloneUnsavedCollapseActive && (unsavedDialogSettled || unsavedBackProgress.value > 0.001f))
    val (startRect, originBehindTopBar) =
      resolveFreeCanvasMorphTargetRect(
        rawBounds = activeOriginBounds,
        fullWidthPx = fullW,
        fullHeightPx = fullH,
        defaultHeightPx = with(density) { 54.dp.toPx() },
        stickyTopBarActive = stickyTopBarActive && !isLandscape,
        stickyTopBarBottomPx = stickyTopBarBottomPx,
        isClosing = isClosingOrShrinking,
      )

    val unsavedTimeline = unsavedBackProgress.value.coerceIn(0f, 1f)
    val unsavedPhaseActive =
      !standaloneUnsavedCollapseActive && (unsavedDialogSettled || unsavedTimeline > 0.001f)
    val unsavedDialogT =
      ((unsavedTimeline - FREE_CANVAS_PREDICTIVE_SHRINK_FRAC) / FREE_CANVAS_PREDICTIVE_DIALOG_FRAC)
        .coerceIn(0f, 1f)
    val unsavedDialogOverlayActive =
      (unsavedDialogSettled || unsavedTimeline > FREE_CANVAS_PREDICTIVE_SHRINK_FRAC) &&
        unsavedDialogT > 0.001f

    val isPredictiveBacking =
      (phase == FreeCanvasLaunchPhase.OPEN || phase == FreeCanvasLaunchPhase.MORPHING_OPEN) &&
        (predictiveBackActive || backProgress.value > 0.001f)
    val isClosingMorph = phase == FreeCanvasLaunchPhase.MORPHING_CLOSED
    val isShrinkActive =
      isClosingMorph ||
        standaloneUnsavedCollapseActive ||
        (phase == FreeCanvasLaunchPhase.OPEN && isPredictiveBacking) ||
        unsavedPhaseActive
    val rawVisualProgress =
      when {
        unsavedPhaseActive ->
          (1f - (unsavedTimeline / FREE_CANVAS_PREDICTIVE_SHRINK_FRAC).coerceIn(0f, 1f))
            .coerceIn(0f, 1f)
        phase == FreeCanvasLaunchPhase.OPEN -> (1f - backProgress.value).coerceIn(0f, 1f)
        phase == FreeCanvasLaunchPhase.MORPHING_OPEN ->
          if (predictiveBackActive) (interruptedOpenProgress * (1f - backProgress.value)).coerceIn(0f, 1f)
          else morphProgress.value.coerceIn(0f, 1f)
        else -> morphProgress.value.coerceIn(0f, 1f)
      }
    // Slide overlay pill & top bar out backwards during the first 20% of the shrink animation
    val overlayBackExitProgress =
      if (isShrinkActive) ((1f - rawVisualProgress) / 0.20f).coerceIn(0f, 1f) else 0f
    val navBottomInsetPx =
      with(density) { WindowInsets.navigationBars.getBottom(this).toFloat() }
    val outsideClosePlan =
      resolveFreeCanvasOutsideClosePlan(
        rawBounds = if (isClosingOrShrinking) originBoundsInRoot else null,
        fullWidthPx = fullW,
        fullHeightPx = fullH,
        defaultHeightPx = with(density) { 54.dp.toPx() },
        stickyTopBarActive = stickyTopBarActive && !isLandscape,
        stickyTopBarBottomPx = stickyTopBarBottomPx,
        viewportBottomInsetPx = navBottomInsetPx,
        anchorMarginPx = with(density) { 14.dp.toPx() },
        isClosing = isClosingOrShrinking,
      )
    val isOutsideCloseActive = outsideClosePlan != null && isShrinkActive
    val outsideVisual =
      if (isOutsideCloseActive) {
        computeFreeCanvasOutsideCloseVisualState(
          rawVisualProgress = rawVisualProgress,
          plan = outsideClosePlan,
          fullWidthPx = fullW,
          fullHeightPx = fullH,
          startCornerDp = 27f,
        )
      } else {
        null
      }
    val closeTOverall = (1f - rawVisualProgress).coerceIn(0f, 1f)
    val topBarSlideProgress =
      computeFreeCanvasCloseTopBarSlideProgress(
        closeTOverall = closeTOverall,
        isShrinkActive = isShrinkActive,
        stickyTopBarActive = stickyTopBarActive,
        isOutsideCloseActive = isOutsideCloseActive,
      )
    val isCloseDrivingTopBar = isShrinkActive && stickyTopBarActive
    val suppressMainTopBarForClose =
      isCloseDrivingTopBar && topBarSlideProgress <= 0.001f
    val liveTopBarSlideBlurActive =
      isCloseDrivingTopBar && topBarSlideProgress > 0.001f
    SideEffect {
      onOutsideCloseChromeChanged(
        suppressMainTopBarForClose,
        liveTopBarSlideBlurActive,
        topBarSlideProgress,
        isCloseDrivingTopBar,
      )
    }
    SideEffect {
      onClosingButtonHiddenChanged(isShrinkActive)
    }

    // Keep Free Canvas above the Main Menu top bar until the frame-paced top bar actually starts sliding in.
    val desiredHostZIndex =
      if (liveTopBarSlideBlurActive) {
        2f
      } else {
        10f
      }
    SideEffect { onHostZIndexChanged(desiredHostZIndex) }

    val unsavedBlurNeed =
      !disableBlur && (unsavedPhaseActive || standaloneUnsavedCollapseActive || standaloneUnsavedDialogActive)
    LaunchedEffect(unsavedBlurNeed) { onUnsavedBackdropNeededChanged(unsavedBlurNeed) }
    LaunchedEffect(
      unsavedBlurNeed,
      resolvedUnsavedBackdrop,
      unsavedBackProgress.isRunning,
      unsavedDialogOverlayActive,
      standaloneUnsavedDialogActive,
      standaloneUnsavedTransitioning,
      standaloneUnsavedBackProgress.isRunning,
    ) {
      if (unsavedBlurNeed && resolvedUnsavedBackdrop != null) {
        withFrameNanos { resolvedUnsavedBackdrop.invalidate() }
        if (
          unsavedBackProgress.isRunning ||
            standaloneUnsavedTransitioning ||
            standaloneUnsavedBackProgress.isRunning
        ) {
          while (true) {
            withFrameNanos { resolvedUnsavedBackdrop.invalidateConsumers() }
          }
        } else {
          withFrameNanos { resolvedUnsavedBackdrop.invalidate() }
          withFrameNanos { resolvedUnsavedBackdrop.invalidateConsumers() }
        }
      }
    }

    val isSaveSlotOpenMorph =
      phase == FreeCanvasLaunchPhase.MORPHING_OPEN && openOriginSaveSlot != null
    val morphVisual =
      outsideVisual?.morphVisual
        ?: computeFreeCanvasMorphVisualState(
          rawProgress = rawVisualProgress,
          startRect = startRect,
          fullWidthPx = fullW,
          fullHeightPx = fullH,
          startCornerDp = if (isSaveSlotOpenMorph) 18f else 27f,
        )
    val morphStartColor =
      if (isSaveSlotOpenMorph) MaterialTheme.colorScheme.surfaceContainer
      else MaterialTheme.colorScheme.primary
    val morphColor =
      lerp(
        morphStartColor,
        resolvedUiState.canvasBackgroundColor,
        morphVisual.colorProgress,
      )

    if (phase == FreeCanvasLaunchPhase.MORPHING_OPEN) {
      val backdropOverlayAlpha =
        (0.42f * FreeCanvasColorEasing.transform(rawVisualProgress.coerceIn(0f, 1f)))
          .coerceIn(0f, 0.42f)
      val saveSlotBorderAlpha =
        if (isSaveSlotOpenMorph) (0.48f * (1f - morphVisual.colorProgress)).coerceIn(0f, 0.48f)
        else 0f
      val appLayoutDir = LocalLayoutDirection.current
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = Modifier.fillMaxSize()) {
          // Subtle fading Free Canvas background veil behind the expanding card/button
          Box(
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer { alpha = backdropOverlayAlpha }
                .background(resolvedUiState.canvasBackgroundColor)
                .testTag("free_canvas_morph_background_overlay")
          )
          Surface(
            shape = RoundedCornerShape(morphVisual.cornerDpValue.dp),
            color = morphColor,
            border =
              if (saveSlotBorderAlpha > 0.01f) {
                BorderStroke(
                  1.dp,
                  MaterialTheme.colorScheme.outlineVariant.copy(alpha = saveSlotBorderAlpha),
                )
              } else {
                null
              },
            shadowElevation = 0.dp,
            modifier =
              Modifier.absoluteOffset {
                IntOffset(morphVisual.leftPx.roundToInt(), morphVisual.topPx.roundToInt())
              }
                .size(
                  width = with(density) { morphVisual.widthPx.toDp() },
                  height = with(density) { morphVisual.heightPx.toDp() },
                )
                .testTag("free_canvas_morph_surface"),
          ) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDir) {
              if (isSaveSlotOpenMorph) {
                Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize()) {
                  if (morphVisual.labelAlpha > 0.01f) {
                    MainMenuFreeCanvasSaveSlotContent(
                      index = openOriginSaveSlotIndex,
                      slot = openOriginSaveSlot,
                      freeCanvasState = resolvedUiState,
                      modifier =
                        Modifier.graphicsLayer { alpha = morphVisual.labelAlpha }
                          .testTag("free_canvas_morph_save_slot_content"),
                    )
                  }
                }
              } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  if (morphVisual.labelAlpha > 0.01f) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.graphicsLayer { alpha = morphVisual.labelAlpha },
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                      )
                      Text(
                        text = stringResource(R.string.free_canvas_button),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    } else {
      val clipShape =
        if (isShrinkActive) {
          MorphClipShape(
            leftPx = morphVisual.leftPx,
            topPx = morphVisual.topPx,
            widthPx = morphVisual.widthPx,
            heightPx = morphVisual.heightPx,
            cornerRadiusPx = morphVisual.cornerDpValue * density.density,
          )
        } else {
          null
        }
      val shrinkScale =
        if (!isShrinkActive) 1f
        else {
          val heightRatio = (morphVisual.heightPx / fullH).coerceIn(0f, 1f)
          (1f - (1f - heightRatio) * 0.38f).coerceIn(0.62f, 1f)
        }
      val targetCenterX = morphVisual.leftPx + morphVisual.widthPx / 2f
      val targetCenterY = morphVisual.topPx + morphVisual.heightPx / 2f
      val shrinkTranslateX = if (isShrinkActive) targetCenterX - fullW / 2f else 0f
      val shrinkTranslateY = if (isShrinkActive) targetCenterY - fullH / 2f else 0f

      val shrinkClipBgColor =
        if (resolvedUiState.activePdfDocument != null || resolvedUiState.isPdfViewMode) {
          freeCanvasSurroundColor(resolvedUiState.canvasBackgroundColor)
        } else {
          resolvedUiState.canvasBackgroundColor
        }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .then(
              if (hostFallbackBackdrop != null) {
                Modifier.captureBackdrop(
                  state = hostFallbackBackdrop,
                  active = unsavedBlurNeed,
                )
              } else {
                Modifier
              }
            )
      ) {
        val morphContainerShape = clipShape ?: RectangleShape
        Box(
          modifier =
            Modifier.fillMaxSize()
              .graphicsLayer {
                shape = morphContainerShape
                clip = isShrinkActive
              }
              .drawBehind {
                if (isShrinkActive) {
                  drawRect(color = shrinkClipBgColor)
                }
              }
              .then(
                if (isClosingMorph) Modifier.testTag("free_canvas_morph_surface") else Modifier
              )
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer {
                  if (isShrinkActive) {
                    scaleX = shrinkScale
                    scaleY = shrinkScale
                    translationX = shrinkTranslateX
                    translationY = shrinkTranslateY
                  }
                }
          ) {
            FreeCanvasWorkspace(
              uiState = resolvedUiState,
              disableBlur = disableBlur,
              autoHideTopBarEnabled = autoHideTopBarEnabled,
              reportViewportSize = !isShrinkActive,
              isInteractiveWorkspace = !isShrinkActive && !unsavedPhaseActive && !standaloneUnsavedCollapseActive && !isFinalizingUnsavedClose,
              overlayBackExitProgress = overlayBackExitProgress,
              repository = repository,
              onInnerOverlayStateChanged = { workspaceHasInnerOverlay = it },
              onPortraitStatusBarHiddenChanged = onPortraitStatusBarHiddenChanged,
              onRequestUnsavedCloseConfirm = triggerStandaloneUnsavedCloseConfirm,
              onClose = performDirectClose,
              onCloseApp = onCloseApp,
            )
          }

          if (isClosingMorph || unsavedPhaseActive || standaloneUnsavedCollapseActive) {
            Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {})
          }

          if (isShrinkActive) {
            val closeT = (1f - rawVisualProgress).coerceIn(0f, 1f)
            val tintAlpha =
              outsideVisual?.tintAlpha
                ?: if (closeT <= 0.30f) 0f
                else ((closeT - 0.30f) / 0.70f).coerceIn(0f, 1f).pow(2.2f)
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = tintAlpha.coerceIn(0f, 1f))
                  )
                  .testTag("free_canvas_back_tint_overlay")
            )
            if (morphVisual.labelAlpha > 0.01f) {
              val appLayoutDir = LocalLayoutDirection.current
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize()) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.absoluteOffset {
                        IntOffset(morphVisual.leftPx.roundToInt(), morphVisual.topPx.roundToInt())
                      }
                        .size(
                          width = with(density) { morphVisual.widthPx.toDp() },
                          height = with(density) { morphVisual.heightPx.toDp() },
                        ),
                  ) {
                    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDir) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer { alpha = morphVisual.labelAlpha },
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Brush,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(22.dp),
                        )
                        Text(
                          text = stringResource(R.string.free_canvas_button),
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onPrimary,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (unsavedDialogOverlayActive) {
        val activeSlotIdx =
          resolvedUiState.activeSaveSlotId
            ?.let { id -> resolvedUiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val activeSlot = activeSlotIdx?.let { resolvedUiState.saveSlots[it] }
        val activeSlotName =
          activeSlot?.name
            ?: stringResource(R.string.free_canvas_slot_default_name, (activeSlotIdx ?: 0) + 1)

        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = (0.42f * unsavedDialogT).coerceIn(0f, 0.42f)))
              .pointerInput(Unit) {
                detectTapGestures { cancelUnsavedCloseConfirm() }
              }
        )

        Box(
          modifier =
            Modifier.fillMaxSize()
              .offset { IntOffset(0, ((1f - unsavedDialogT) * fullH).roundToInt()) }
              .graphicsLayer {
                alpha = unsavedDialogT.coerceIn(0f, 1f)
              }
        ) {
          FreeCanvasCloseUnsavedDialog(
            hasActiveSaveSlot = resolvedUiState.activeSaveSlotId != null,
            activeSlotName = activeSlotName,
            disableBlur = disableBlur,
            backdrop = resolvedUnsavedBackdrop,
            backProgress = 0f,
            scrollOffsetProvider = { (unsavedDialogT * 1000f).roundToInt() },
            onDismiss = cancelUnsavedCloseConfirm,
            onSaveAndClose = { finalizeUnsavedClose(true) },
            onDiscardAndClose = { finalizeUnsavedClose(false) },
          )
        }
      }

      if (standaloneUnsavedDialogActive) {
        val activeSlotIdx =
          resolvedUiState.activeSaveSlotId
            ?.let { id -> resolvedUiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val activeSlot = activeSlotIdx?.let { resolvedUiState.saveSlots[it] }
        val activeSlotName =
          activeSlot?.name
            ?: stringResource(R.string.free_canvas_slot_default_name, (activeSlotIdx ?: 0) + 1)

        AnimatedVisibility(
          visibleState = standaloneUnsavedVisibleState,
          enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(150, easing = FastOutSlowInEasing)),
        ) {
          val backVal = standaloneUnsavedBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.42f * (1f - 0.72f * backVal)).coerceIn(0f, 0.42f))
                )
                .pointerInput(Unit) {
                  detectTapGestures { cancelStandaloneUnsavedCloseConfirm() }
                }
          )
        }

        AnimatedVisibility(
          visibleState = standaloneUnsavedVisibleState,
          enter =
            fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
              slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 380f,
                    visibilityThreshold = IntOffset.VisibilityThreshold,
                  ),
              ),
          exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
              slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(200, easing = FastOutSlowInEasing),
              ),
          modifier = Modifier.fillMaxSize(),
        ) {
          FreeCanvasCloseUnsavedDialog(
            hasActiveSaveSlot = resolvedUiState.activeSaveSlotId != null,
            activeSlotName = activeSlotName,
            disableBlur = disableBlur,
            backdrop = resolvedUnsavedBackdrop,
            backProgress = standaloneUnsavedBackProgress.value.coerceIn(0f, 1f),
            scrollOffsetProvider = {
              (standaloneUnsavedBackProgress.value * 1000f).roundToInt() +
                (if (standaloneUnsavedTransitioning) 1 else 0)
            },
            onDismiss = cancelStandaloneUnsavedCloseConfirm,
            onSaveAndClose = { finalizeUnsavedClose(true) },
            onDiscardAndClose = { finalizeUnsavedClose(false) },
          )
        }
      }
    }
  }
}

@Composable
private fun FreeCanvasWorkspace(
  uiState: FreeCanvasUiState,
  disableBlur: Boolean,
  autoHideTopBarEnabled: Boolean,
  reportViewportSize: Boolean,
  isInteractiveWorkspace: Boolean,
  overlayBackExitProgress: Float,
  repository: FreeCanvasRepository,
  onInnerOverlayStateChanged: (Boolean) -> Unit,
  onPortraitStatusBarHiddenChanged: (Boolean) -> Unit = {},
  onRequestUnsavedCloseConfirm: () -> Unit,
  onClose: () -> Unit,
  onCloseApp: () -> Unit,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val density = LocalDensity.current
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val coroutineScope = rememberCoroutineScope()
  val textSoonText = stringResource(R.string.free_canvas_text_coming_soon)
  val pdfSoonText = stringResource(R.string.free_canvas_import_pdf_coming_soon)
  val savedToastPrefix = stringResource(R.string.free_canvas_saved_toast, "")
  val loadedToastPrefix = stringResource(R.string.free_canvas_loaded_toast, "")
  val deletedToastPrefix = stringResource(R.string.free_canvas_deleted_toast, "")
  val exportedToastPrefix = stringResource(R.string.free_canvas_exported_toast, "")
  val importedSingleToastPrefix = stringResource(R.string.free_canvas_imported_single_toast, "")
  val jumpedPageToastPrefix =
    stringResource(R.string.free_canvas_save_info_jumped_page_toast, 0).substringBefore("0")
  val autoSavedToastText = stringResource(R.string.free_canvas_auto_saved_toast)
  val savedActiveToastText = stringResource(R.string.free_canvas_saved_active_toast)

  val exportFolderLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
      if (treeUri != null) {
        val flags =
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }
        val displayPath = deriveDisplayPathFromTreeUri(treeUri)
        repository.setExportLocation(treeUri.toString(), displayPath)
      }
    }

  var showSaveModal by rememberSaveable { mutableStateOf(false) }
  var showSaveInfoModal by rememberSaveable { mutableStateOf(false) }
  var showQuickActionsMenu by remember { mutableStateOf(false) }
  var pendingRemovePageIndex by remember { mutableStateOf<Int?>(null) }
  var lastPendingRemovePageIndex by remember { mutableStateOf<Int?>(null) }
  LaunchedEffect(pendingRemovePageIndex) {
    if (pendingRemovePageIndex != null) {
      lastPendingRemovePageIndex = pendingRemovePageIndex
    }
  }
  var titleAnchorRectInRoot by remember { mutableStateOf(Rect.Zero) }
  var activeImportKind by remember { mutableStateOf(FreeCanvasImportKind.NONE) }

  val importPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        coroutineScope.launch {
          activeImportKind = FreeCanvasImportKind.PDF
          try {
            val imported = repository.importPdfFromUri(context, uri)
            if (imported != null) {
              showSaveModal = false
              repository.showHudMessage(
                context.getString(R.string.free_canvas_imported_single_toast, imported.name)
              )
            } else {
              repository.showHudMessage(
                context.getString(R.string.free_canvas_import_pdf_failed_toast)
              )
            }
          } finally {
            activeImportKind = FreeCanvasImportKind.NONE
          }
        }
      }
    }

  val importDcfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        coroutineScope.launch {
          activeImportKind = FreeCanvasImportKind.DCF
          val pkg =
            try {
              withContext(Dispatchers.IO) {
                readAndDecodeDcfPackageUri(context, uri)
              }
            } finally {
              activeImportKind = FreeCanvasImportKind.NONE
            }
          if (pkg != null) {
            showSaveModal = false
            repository.beginDcfPackageImport(context, listOf(pkg), openFirst = true)
          } else {
            repository.showHudMessage(context.getString(R.string.free_canvas_import_failed_toast))
          }
        }
      }
    }

  val importFontsLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
      if (uris.isNotEmpty()) {
        coroutineScope.launch {
          val result = withContext(Dispatchers.IO) { repository.importFonts(uris) }
          val msg =
            when {
              result.newlyVisibleFamilies.size == 1 && result.variantOnlyFamilies.isEmpty() ->
                context.getString(
                  R.string.text_imported_font_single_toast,
                  result.newlyVisibleFamilies.first().displayName,
                )
              result.newlyVisibleFamilies.size > 1 ->
                context.getString(
                  R.string.text_imported_font_multi_toast,
                  result.newlyVisibleFamilies.size,
                )
              result.importedFileCount > 0 && result.variantOnlyFamilies.isNotEmpty() ->
                context.getString(
                  R.string.text_imported_font_variants_toast,
                  result.variantOnlyFamilies.first(),
                )
              result.importedFileCount == 1 -> {
                val updatedFam = result.families.lastOrNull()?.displayName ?: "Font"
                context.getString(R.string.text_imported_font_single_toast, updatedFam)
              }
              result.importedFileCount > 1 ->
                context.getString(R.string.text_imported_font_multi_toast, result.importedFileCount)
              else -> context.getString(R.string.text_import_font_failed_toast)
            }
          repository.showHudMessage(msg)
        }
      }
    }

  var isPillCollapsed by remember { mutableStateOf(false) }
  var openPopover by remember { mutableStateOf(OverlayPopover.NONE) }
  var showSettingsModal by remember { mutableStateOf(false) }
  var showGestureConfigurator by remember { mutableStateOf(false) }
  var showAdaptiveTextColorInfo by remember { mutableStateOf(false) }
  var editingPaletteTarget by remember { mutableStateOf<PaletteEditTarget?>(null) }
  var pendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  var lastPendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  var editingPlacedTextId by remember { mutableStateOf<Long?>(null) }
  var handwritingTextId by remember { mutableStateOf<Long?>(null) }
  var handwritingPadHeightPx by remember { mutableIntStateOf(0) }
  var pendingHandwriteTextId by remember { mutableStateOf<Long?>(null) }
  var pendingHandwriteShowToast by remember { mutableStateOf(false) }
  var downloadedHandwritingLanguages by remember {
    mutableStateOf<Set<HandwritingLanguage>>(emptySet())
  }
  var hasCheckedHandwritingModels by remember { mutableStateOf(false) }
  val isAppPersianAtLaunch =
    androidx.compose.ui.platform.LocalLayoutDirection.current ==
      androidx.compose.ui.unit.LayoutDirection.Rtl
  var selectedHandwritingLanguage by remember {
    mutableStateOf(
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = isAppPersianAtLaunch,
        downloadedLanguages = emptySet(),
        storedLanguage = HandwritingLanguagePreference.getStoredLanguage(context),
      )
    )
  }
  var handwritingModelCheckGeneration by remember { mutableStateOf(0) }
  var handwritingModelDownloadState by remember {
    mutableStateOf<HandwritingModelDownloadState>(HandwritingModelDownloadState.Idle)
  }
  var lastHandwritingModelDialogState by remember {
    mutableStateOf<HandwritingModelDownloadState>(HandwritingModelDownloadState.ConfirmRequired())
  }
  var handwritingModelDownloadJob by remember { mutableStateOf<Job?>(null) }
  if (handwritingModelDownloadState !is HandwritingModelDownloadState.Idle) {
    lastHandwritingModelDialogState = handwritingModelDownloadState
  }
  var mathSuggestion by remember { mutableStateOf<MathSuggestionState?>(null) }
  var mathSuggestionTextId by remember { mutableStateOf<Long?>(null) }
  var nextMathSuggestionId by remember { mutableStateOf(1L) }
  var pendingEnableMathAfterDownload by remember { mutableStateOf(false) }
  val sharedDownloadedHandwriting by HandwritingModelStatusStore.downloaded.collectAsStateWithLifecycle()
  LaunchedEffect(sharedDownloadedHandwriting) {
    downloadedHandwritingLanguages = sharedDownloadedHandwriting
    selectedHandwritingLanguage =
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = isAppPersianAtLaunch,
        downloadedLanguages = sharedDownloadedHandwriting,
        storedLanguage = HandwritingLanguagePreference.getStoredLanguage(context),
      )
  }
  val applyHandwritingModelStatuses: (Map<HandwritingLanguage, Boolean>) -> Unit = { statusMap ->
    HandwritingModelStatusStore.updateFromStatusMap(statusMap)
    val downloaded = statusMap.filterValues { it }.keys.toSet()
    downloadedHandwritingLanguages = downloaded
    hasCheckedHandwritingModels = true
    selectedHandwritingLanguage =
      HandwritingLanguagePreference.resolveActiveLanguage(
        isAppPersian = isAppPersianAtLaunch,
        downloadedLanguages = downloaded,
        storedLanguage = HandwritingLanguagePreference.getStoredLanguage(context),
      )
  }
  LaunchedEffect(editingPlacedTextId, showSettingsModal) {
    if (editingPlacedTextId != null || showSettingsModal) {
      HandwritingModelDownloadController.checkAllModelStatuses(context) { result ->
        result.onSuccess { statusMap -> applyHandwritingModelStatuses(statusMap) }
      }
    }
  }
  DisposableEffect(Unit) {
    onDispose { handwritingModelDownloadJob?.cancel() }
  }
  val dismissHandwritingModelDialog: () -> Unit = {
    handwritingModelCheckGeneration++
    handwritingModelDownloadJob?.cancel()
    handwritingModelDownloadJob = null
    handwritingModelDownloadState = HandwritingModelDownloadState.Idle
    pendingHandwriteTextId = null
    pendingHandwriteShowToast = false
    pendingEnableMathAfterDownload = false
  }
  val openHandwritingPadForText: (Long, Boolean) -> Unit = { textId, showToast ->
    repository.beginHandwritingOnText(textId)
    handwritingTextId = textId
    if (showToast) {
      repository.showHudMessage(context.getString(R.string.handwriting_pad_started_toast))
    }
  }
  val launchHandwritingForText: (Long, Boolean) -> Unit = { textId, showToast ->
    repository.commitPlacedTextSliderEdit()
    editingPlacedTextId = null
    openPopover = OverlayPopover.NONE
    if (hasCheckedHandwritingModels && downloadedHandwritingLanguages.isNotEmpty()) {
      handwritingModelDownloadState = HandwritingModelDownloadState.Idle
      pendingHandwriteTextId = null
      pendingHandwriteShowToast = false
      openHandwritingPadForText(textId, showToast)
    } else {
      val gen = ++handwritingModelCheckGeneration
      pendingHandwriteTextId = textId
      pendingHandwriteShowToast = showToast
      val checkingDelayJob =
        coroutineScope.launch {
          delay(260L)
          if (gen == handwritingModelCheckGeneration && handwritingModelDownloadState == HandwritingModelDownloadState.Idle) {
            handwritingModelDownloadState = HandwritingModelDownloadState.Checking
          }
        }
      HandwritingModelDownloadController.checkAllModelStatuses(context) { result ->
        checkingDelayJob.cancel()
        if (gen != handwritingModelCheckGeneration) return@checkAllModelStatuses
        result
          .onSuccess { statusMap ->
            applyHandwritingModelStatuses(statusMap)
            val downloaded = statusMap.filterValues { it }.keys
            if (downloaded.isNotEmpty()) {
              val showStartedToast = pendingHandwriteShowToast
              handwritingModelDownloadState = HandwritingModelDownloadState.Idle
              pendingHandwriteTextId = null
              pendingHandwriteShowToast = false
              openHandwritingPadForText(textId, showStartedToast)
            } else {
              val defaultLang =
                if (isAppPersianAtLaunch) HandwritingLanguage.PERSIAN
                else HandwritingLanguage.ENGLISH
              handwritingModelDownloadState =
                HandwritingModelDownloadState.ConfirmRequired(
                  availableLanguages = listOf(HandwritingLanguage.PERSIAN, HandwritingLanguage.ENGLISH),
                  selectedLanguages = setOf(defaultLang),
                )
            }
          }
          .onFailure { error ->
            handwritingModelDownloadState =
              HandwritingModelDownloadState.Failed(
                reason = error.localizedMessage,
                kind =
                  HandwritingModelDownloadController.classifyFailure(
                    error,
                    error.localizedMessage,
                  ),
                retryLanguages =
                  listOf(
                    if (isAppPersianAtLaunch) HandwritingLanguage.PERSIAN
                    else HandwritingLanguage.ENGLISH
                  ),
              )
          }
      }
    }
  }
  val startHandwritingModelDownload: () -> Unit = {
    val queue =
      when (val current = handwritingModelDownloadState) {
        is HandwritingModelDownloadState.ConfirmRequired -> current.selectedLanguages.toList()
        is HandwritingModelDownloadState.Failed -> current.retryLanguages
        else -> emptyList()
      }
    if (queue.isNotEmpty()) {
      handwritingModelDownloadJob?.cancel()
      handwritingModelDownloadJob =
        coroutineScope.launch {
          HandwritingModelDownloadController.downloadModels(context, queue) { next ->
            if (next is HandwritingModelDownloadState.Complete) {
              HandwritingModelStatusStore.markDownloaded(next.downloadedLanguages)
              val updatedDownloaded = downloadedHandwritingLanguages + next.downloadedLanguages
              downloadedHandwritingLanguages = updatedDownloaded
              hasCheckedHandwritingModels = true
              selectedHandwritingLanguage =
                HandwritingLanguagePreference.resolveActiveLanguage(
                  isAppPersian = isAppPersianAtLaunch,
                  downloadedLanguages = updatedDownloaded,
                  storedLanguage = HandwritingLanguagePreference.getStoredLanguage(context),
                )
              if (pendingEnableMathAfterDownload && HandwritingLanguage.ENGLISH in next.downloadedLanguages) {
                repository.setMathFunctionsDetection(true)
                pendingEnableMathAfterDownload = false
              }
            }
            handwritingModelDownloadState = next
          }
        }
    }
  }
  val toggleHandwritingDownloadLanguage: (HandwritingLanguage) -> Unit = { lang ->
    val current = handwritingModelDownloadState
    if (current is HandwritingModelDownloadState.ConfirmRequired) {
      val nextSelected =
        if (lang in current.selectedLanguages) current.selectedLanguages - lang
        else current.selectedLanguages + lang
      handwritingModelDownloadState =
        current.copy(
          selectedLanguages = nextSelected,
          sourceLabel =
            if (nextSelected.size == 1) nextSelected.first().sourceLabel
            else "Google ML Kit · en-US & fa",
          estimatedSizeBytes = nextSelected.sumOf { it.estimatedSizeBytes },
        )
    }
  }
  var pendingDeleteHandwritingLanguage by remember { mutableStateOf<HandwritingLanguage?>(null) }
  var lastDeleteHandwritingLanguage by remember { mutableStateOf(HandwritingLanguage.ENGLISH) }
  if (pendingDeleteHandwritingLanguage != null) {
    lastDeleteHandwritingLanguage = pendingDeleteHandwritingLanguage!!
  }
  var editingImageId by remember { mutableStateOf<Long?>(null) }
  val imageBitmapProvider =
    remember(context) {
      { fileId: String -> FreeCanvasImageStorage.decodeBitmapCached(context, fileId) }
    }
  val insertImagePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val imported =
            withContext(Dispatchers.IO) {
              FreeCanvasImageStorage.importImageFromUri(context, uri)
            }
          if (imported != null) {
            repository.addImageAtViewportCenter(
              imageFileId = imported.imageFileId,
              naturalWidthPx = imported.naturalWidthPx,
              naturalHeightPx = imported.naturalHeightPx,
            )
          } else {
            repository.showHudMessage(context.getString(R.string.image_import_failed_toast))
          }
        }
      }
    }
  var pendingShareResult by remember { mutableStateOf<FreeCanvasExportResult?>(null) }
  var lastShareResult by remember { mutableStateOf<FreeCanvasExportResult?>(null) }
  var pendingPdfExportConfirm by remember { mutableStateOf<Pair<FreeCanvasSaveSlot, FreeCanvasUiState>?>(null) }
  var lastPdfExportConfirm by remember { mutableStateOf<Pair<FreeCanvasSaveSlot, FreeCanvasUiState>?>(null) }
  var pendingOpenPdfViewOnlySlotId by remember { mutableStateOf<Long?>(null) }
  var lastOpenPdfViewOnlySlotId by remember { mutableStateOf<Long?>(null) }
  var renderedTopBarLandscape by remember { mutableStateOf(isLandscape) }
  var topBarSize by remember { mutableStateOf(IntSize.Zero) }
  var measuredOrientation by remember { mutableStateOf<Boolean?>(null) }
  val topBarMeasured =
    measuredOrientation == renderedTopBarLandscape &&
      topBarSize.width > 0 &&
      topBarSize.height > 0
  val topBarEnterProgress = remember { Animatable(0f) }
  val topBarVisibleFrac = topBarEnterProgress.value.coerceIn(0f, 1f)
  val effectiveTopBarVisibleFrac =
    (1f - maxOf(1f - topBarVisibleFrac, overlayBackExitProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)
  val activeTopBarBottomPx =
    if (!renderedTopBarLandscape && topBarMeasured) {
      (topBarSize.height * effectiveTopBarVisibleFrac).roundToInt()
    } else {
      0
    }
  val activeTopBarLeftPx =
    if (renderedTopBarLandscape && topBarMeasured) {
      (topBarSize.width * effectiveTopBarVisibleFrac).roundToInt()
    } else {
      0
    }
  val exportProgressFlow = remember { kotlinx.coroutines.flow.MutableStateFlow<Float?>(null) }
  val exportProgress by exportProgressFlow.collectAsState()

  val launchExportImage: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit = { slot, stateSnapshot ->
    launchFreeCanvasExport(
      kind = FreeCanvasExportKind.IMAGE,
      slot = slot,
      stateSnapshot = stateSnapshot,
      coroutineScope = coroutineScope,
      context = context,
      repository = repository,
      exportProgressFlow = exportProgressFlow,
      onExportSuccess = { result ->
        lastShareResult = result
        pendingShareResult = result
      },
    )
  }

  val launchExportPdf: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit = { slot, stateSnapshot ->
    launchFreeCanvasExport(
      kind = FreeCanvasExportKind.PDF,
      slot = slot,
      stateSnapshot = stateSnapshot,
      coroutineScope = coroutineScope,
      context = context,
      repository = repository,
      exportProgressFlow = exportProgressFlow,
      onExportSuccess = { result ->
        lastShareResult = result
        pendingShareResult = result
      },
    )
  }

  val launchExportFile: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit = { slot, stateSnapshot ->
    launchFreeCanvasExport(
      kind = FreeCanvasExportKind.DCF,
      slot = slot,
      stateSnapshot = stateSnapshot,
      coroutineScope = coroutineScope,
      context = context,
      repository = repository,
      exportProgressFlow = exportProgressFlow,
      onExportSuccess = { result ->
        lastShareResult = result
        pendingShareResult = result
      },
    )
  }

  val requestCloseWithCheck: () -> Unit = {
    openPopover = OverlayPopover.NONE
    repository.commitOrClearTextFocus()
    val latest = repository.state.value
    when {
      latest.isPdfViewMode && !latest.pdfViewOpenedFromInAppSave -> {
        repository.exitPdfViewMode(context)
        onCloseApp()
        (context as? Activity)?.finish()
      }
      latest.isPdfViewMode -> {
        repository.exitPdfViewMode(context)
        onClose()
      }
      latest.hasUnsavedChanges &&
        (latest.hasAnyDrawing || latest.activeSaveSlotId != null || latest.isViewingPdf) -> {
        onRequestUnsavedCloseConfirm()
      }
      else -> onClose()
    }
  }

  LaunchedEffect(pendingDeleteFont) {
    if (pendingDeleteFont != null) {
      lastPendingDeleteFont = pendingDeleteFont
    }
  }
  LaunchedEffect(showSettingsModal) {
    if (!showSettingsModal) {
      pendingDeleteFont = null
    }
  }
  LaunchedEffect(uiState.isPdfViewMode) {
    if (uiState.isPdfViewMode) {
      openPopover = OverlayPopover.NONE
      showSettingsModal = false
      showSaveModal = false
      showQuickActionsMenu = false
      editingPlacedTextId = null
      handwritingTextId = null
      dismissHandwritingModelDialog()
      pendingDeleteHandwritingLanguage = null
      editingImageId = null
    }
  }
  LaunchedEffect(renderedTopBarLandscape) {
    showQuickActionsMenu = false
  }
  FreeCanvasAnimatedPanEffect(
    pendingAnimatedPanToken = uiState.pendingAnimatedPanToken,
    repository = repository,
  )
  FreeCanvasImePanShiftEffect(
    editingTextId = uiState.editingTextId,
    repository = repository,
  )

  val activePlacedTextItem =
    editingPlacedTextId?.let { targetId -> uiState.textItems.firstOrNull { it.id == targetId } }
  LaunchedEffect(editingPlacedTextId, activePlacedTextItem) {
    if (editingPlacedTextId != null && activePlacedTextItem == null) {
      editingPlacedTextId = null
    }
  }
  val activeHandwritingTextItem =
    handwritingTextId?.let { targetId -> uiState.textItems.firstOrNull { it.id == targetId } }
  var lastHandwritingTextItem by remember { mutableStateOf<FreeCanvasTextItem?>(null) }
  if (activeHandwritingTextItem != null) {
    lastHandwritingTextItem = activeHandwritingTextItem
  }
  LaunchedEffect(handwritingTextId, activeHandwritingTextItem) {
    if (handwritingTextId != null && activeHandwritingTextItem == null) {
      handwritingTextId = null
    }
  }
  // Bug fix (v2.6.3): When the user taps a textbox to open the keyboard, close the handwriting pad.
  LaunchedEffect(uiState.editingTextId) {
    if (uiState.editingTextId != null && handwritingTextId != null) {
      handwritingTextId = null
    }
  }
  val activeImageItem =
    editingImageId?.let { targetId -> uiState.imageItems.firstOrNull { it.id == targetId } }
  LaunchedEffect(editingImageId, activeImageItem) {
    if (editingImageId != null && activeImageItem == null) {
      editingImageId = null
    }
  }

  val settingsVisibleState = remember { MutableTransitionState(false) }
  settingsVisibleState.targetState = showSettingsModal
  val saveVisibleState = remember { MutableTransitionState(false) }
  saveVisibleState.targetState = showSaveModal
  val saveInfoVisibleState = remember { MutableTransitionState(false) }
  saveInfoVisibleState.targetState = showSaveInfoModal
  val shareVisibleState = remember { MutableTransitionState(false) }
  shareVisibleState.targetState = pendingShareResult != null
  val gestureVisibleState = remember { MutableTransitionState(false) }
  gestureVisibleState.targetState = showGestureConfigurator
  val colorPickerVisibleState = remember { MutableTransitionState(false) }
  colorPickerVisibleState.targetState = editingPaletteTarget != null
  val deleteFontVisibleState = remember { MutableTransitionState(false) }
  deleteFontVisibleState.targetState = pendingDeleteFont != null && showSettingsModal
  val placedTextVisibleState = remember { MutableTransitionState(false) }
  placedTextVisibleState.targetState = editingPlacedTextId != null && activePlacedTextItem != null
  val handwritingVisibleState = remember { MutableTransitionState(false) }
  handwritingVisibleState.targetState = handwritingTextId != null && activeHandwritingTextItem != null
  val handwritingModelDialogVisibleState = remember { MutableTransitionState(false) }
  handwritingModelDialogVisibleState.targetState =
    handwritingModelDownloadState !is HandwritingModelDownloadState.Idle
  val deleteHandwritingModelVisibleState = remember { MutableTransitionState(false) }
  deleteHandwritingModelVisibleState.targetState = pendingDeleteHandwritingLanguage != null
  val imageSettingsVisibleState = remember { MutableTransitionState(false) }
  imageSettingsVisibleState.targetState = editingImageId != null && activeImageItem != null
  val openPdfViewOnlyUnsavedVisibleState = remember { MutableTransitionState(false) }
  openPdfViewOnlyUnsavedVisibleState.targetState = pendingOpenPdfViewOnlySlotId != null
  val pdfExportConfirmVisibleState = remember { MutableTransitionState(false) }
  pdfExportConfirmVisibleState.targetState = pendingPdfExportConfirm != null
  val adaptiveTextColorInfoVisibleState = remember { MutableTransitionState(false) }
  adaptiveTextColorInfoVisibleState.targetState = showAdaptiveTextColorInfo
  val quickActionsVisibleState = remember { MutableTransitionState(false) }
  quickActionsVisibleState.targetState = showQuickActionsMenu
  val removePageConfirmVisibleState = remember { MutableTransitionState(false) }
  removePageConfirmVisibleState.targetState = pendingRemovePageIndex != null

  val settingsModalActive =
    settingsVisibleState.currentState || settingsVisibleState.targetState
  val saveModalActive =
    saveVisibleState.currentState || saveVisibleState.targetState
  val saveInfoModalActive =
    saveInfoVisibleState.currentState || saveInfoVisibleState.targetState
  val quickActionsActive =
    quickActionsVisibleState.currentState || quickActionsVisibleState.targetState
  val removePageConfirmModalActive =
    removePageConfirmVisibleState.currentState || removePageConfirmVisibleState.targetState
  val shareModalActive =
    shareVisibleState.currentState || shareVisibleState.targetState
  val colorPickerActive =
    colorPickerVisibleState.currentState || colorPickerVisibleState.targetState
  val gestureModalActive =
    gestureVisibleState.currentState || gestureVisibleState.targetState
  val deleteFontActive =
    deleteFontVisibleState.currentState || deleteFontVisibleState.targetState
  val placedTextModalActive =
    placedTextVisibleState.currentState || placedTextVisibleState.targetState
  val handwritingPadActive =
    handwritingVisibleState.currentState || handwritingVisibleState.targetState
  val handwritingModelDialogActive =
    handwritingModelDialogVisibleState.currentState || handwritingModelDialogVisibleState.targetState
  val deleteHandwritingModelDialogActive =
    deleteHandwritingModelVisibleState.currentState || deleteHandwritingModelVisibleState.targetState
  val imageSettingsModalActive =
    imageSettingsVisibleState.currentState || imageSettingsVisibleState.targetState
  val openPdfViewOnlyUnsavedActive =
    openPdfViewOnlyUnsavedVisibleState.currentState ||
      openPdfViewOnlyUnsavedVisibleState.targetState
  val pdfExportConfirmModalActive =
    pdfExportConfirmVisibleState.currentState || pdfExportConfirmVisibleState.targetState
  val adaptiveTextColorInfoActive =
    adaptiveTextColorInfoVisibleState.currentState || adaptiveTextColorInfoVisibleState.targetState

  val hasInnerOverlay =
    showSettingsModal ||
      showSaveModal ||
      showSaveInfoModal ||
      showQuickActionsMenu ||
      pendingRemovePageIndex != null ||
      pendingShareResult != null ||
      pendingPdfExportConfirm != null ||
      showGestureConfigurator ||
      showAdaptiveTextColorInfo ||
      editingPaletteTarget != null ||
      pendingDeleteFont != null ||
      editingPlacedTextId != null ||
      handwritingTextId != null ||
      handwritingModelDialogActive ||
      deleteHandwritingModelDialogActive ||
      editingImageId != null ||
      pendingOpenPdfViewOnlySlotId != null ||
      openPopover != OverlayPopover.NONE
  LaunchedEffect(hasInnerOverlay) { onInnerOverlayStateChanged(hasInnerOverlay) }
  BackHandler(enabled = pendingRemovePageIndex != null) { pendingRemovePageIndex = null }
  BackHandler(enabled = showQuickActionsMenu) { showQuickActionsMenu = false }

  var activityPulseToken by remember { mutableIntStateOf(0) }
  var isTopBarAutoHidden by remember { mutableStateOf(false) }
  val markUserActivity: () -> Unit = {
    if (isTopBarAutoHidden) {
      isTopBarAutoHidden = false
    }
    activityPulseToken++
  }

  val topBarPausingOverlay =
    showSettingsModal ||
      showSaveModal ||
      showSaveInfoModal ||
      showQuickActionsMenu ||
      pendingRemovePageIndex != null ||
      pendingShareResult != null ||
      pendingPdfExportConfirm != null ||
      showGestureConfigurator ||
      showAdaptiveTextColorInfo ||
      editingPaletteTarget != null ||
      pendingDeleteFont != null

  LaunchedEffect(
    autoHideTopBarEnabled,
    activityPulseToken,
    topBarPausingOverlay,
    isInteractiveWorkspace,
    uiState.isPdfViewMode,
  ) {
    if (!autoHideTopBarEnabled || topBarPausingOverlay) {
      isTopBarAutoHidden = false
    } else if (isInteractiveWorkspace) {
      delay(3_000L)
      while (repository.state.value.activeStroke != null) {
        delay(120L)
      }
      isTopBarAutoHidden = true
    }
  }

  val hidePortraitStatusBar =
    !isLandscape &&
      isInteractiveWorkspace &&
      isTopBarAutoHidden &&
      overlayBackExitProgress <= 0.02f
  LaunchedEffect(hidePortraitStatusBar) {
    onPortraitStatusBarHiddenChanged(hidePortraitStatusBar)
  }
  DisposableEffect(Unit) {
    onDispose { onPortraitStatusBarHiddenChanged(false) }
  }

  LaunchedEffect(
    uiState.autoSaveEnabled,
    uiState.autoSaveManualSavesOnly,
    uiState.isActiveSlotAutoSaveEligible,
    uiState.activeSaveSlotId,
    uiState.hasUnsavedChanges,
    uiState.isPdfViewMode,
  ) {
    if (
      !uiState.isPdfViewMode &&
        uiState.autoSaveEnabled &&
        (!uiState.autoSaveManualSavesOnly || uiState.isActiveSlotAutoSaveEligible) &&
        uiState.activeSaveSlotId != null &&
        uiState.hasUnsavedChanges
    ) {
      delay(30_000L)
      if (repository.autoSaveActiveSlotIfNeeded()) {
        repository.showHudMessage(autoSavedToastText)
      }
    }
  }

  LaunchedEffect(
    uiState.saveViewpointLocationEnabled,
    uiState.activeSaveSlotId,
    uiState.panZoomRevision,
    uiState.isPdfViewMode,
  ) {
    if (
      !uiState.isPdfViewMode &&
        uiState.saveViewpointLocationEnabled &&
        uiState.activeSaveSlotId != null
    ) {
      delay(1_500L)
      repository.persistActiveSlotViewportIfChanged()
    }
  }

  BackHandler(
    enabled =
      editingPlacedTextId != null &&
        editingPaletteTarget == null &&
        !showGestureConfigurator &&
        !showAdaptiveTextColorInfo &&
        !handwritingModelDialogActive &&
        !deleteHandwritingModelDialogActive
  ) {
    repository.commitPlacedTextSliderEdit()
    editingPlacedTextId = null
  }
  BackHandler(
    enabled =
      editingImageId != null &&
        editingPlacedTextId == null &&
        editingPaletteTarget == null &&
        !showGestureConfigurator &&
        !showAdaptiveTextColorInfo &&
        !handwritingModelDialogActive &&
        !deleteHandwritingModelDialogActive
  ) {
    repository.endImageCropChange()
    editingImageId = null
  }

  val blurActive = !disableBlur
  val canvasBackdrop = if (blurActive) rememberBackdropCaptureState() else null
  val settingsBackdrop = if (blurActive) rememberBackdropCaptureState() else null
  val topModalBackdrop = if (blurActive) rememberBackdropCaptureState() else null

  val shareBackProgress = remember { Animatable(0f) }
  LaunchedEffect(shareModalActive) {
    if (!shareModalActive) {
      shareBackProgress.snapTo(0f)
    }
  }
  val deleteFontBackProgress = remember { Animatable(0f) }
  LaunchedEffect(deleteFontActive) {
    if (!deleteFontActive) {
      deleteFontBackProgress.snapTo(0f)
    }
  }
  val openPdfViewOnlyBackProgress = remember { Animatable(0f) }
  LaunchedEffect(openPdfViewOnlyUnsavedActive) {
    if (!openPdfViewOnlyUnsavedActive) {
      openPdfViewOnlyBackProgress.snapTo(0f)
    }
  }
  val pdfExportConfirmBackProgress = remember { Animatable(0f) }
  LaunchedEffect(pdfExportConfirmModalActive) {
    if (!pdfExportConfirmModalActive) {
      pdfExportConfirmBackProgress.snapTo(0f)
    }
  }
  val adaptiveTextColorInfoBackProgress = remember { Animatable(0f) }
  LaunchedEffect(adaptiveTextColorInfoActive) {
    if (!adaptiveTextColorInfoActive) {
      adaptiveTextColorInfoBackProgress.snapTo(0f)
    }
  }
  FreeCanvasWorkspaceChildModalBackHandlers(
    shareEnabled = pendingShareResult != null,
    shareBackProgress = shareBackProgress,
    onDismissShare = { pendingShareResult = null },
    pdfExportConfirmEnabled = pendingPdfExportConfirm != null,
    pdfExportConfirmBackProgress = pdfExportConfirmBackProgress,
    onDismissPdfExportConfirm = { pendingPdfExportConfirm = null },
    openPdfViewOnlyEnabled = pendingOpenPdfViewOnlySlotId != null,
    openPdfViewOnlyBackProgress = openPdfViewOnlyBackProgress,
    onDismissOpenPdfViewOnly = { pendingOpenPdfViewOnlySlotId = null },
    deleteFontEnabled = pendingDeleteFont != null && showSettingsModal,
    deleteFontBackProgress = deleteFontBackProgress,
    onDismissDeleteFont = { pendingDeleteFont = null },
    adaptiveTextColorInfoEnabled = showAdaptiveTextColorInfo,
    adaptiveTextColorInfoBackProgress = adaptiveTextColorInfoBackProgress,
    onDismissAdaptiveTextColorInfo = { showAdaptiveTextColorInfo = false },
    topModalBackdrop = topModalBackdrop,
    settingsBackdrop = settingsBackdrop,
  )

  LaunchedEffect(isLandscape) {
    if (renderedTopBarLandscape != isLandscape) {
      if (topBarMeasured && topBarEnterProgress.value > 0.01f) {
        topBarEnterProgress.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        )
      }
      measuredOrientation = null
      topBarSize = IntSize.Zero
      renderedTopBarLandscape = isLandscape
    }
  }
  val shouldShowTopBar = renderedTopBarLandscape == isLandscape && topBarMeasured && !isTopBarAutoHidden
  LaunchedEffect(shouldShowTopBar, renderedTopBarLandscape, isLandscape) {
    if (renderedTopBarLandscape != isLandscape) return@LaunchedEffect
    val target = if (shouldShowTopBar) 1f else 0f
    if (abs(topBarEnterProgress.value - target) > 0.01f) {
      topBarEnterProgress.animateTo(
        targetValue = target,
        animationSpec =
          tween(
            durationMillis = if (shouldShowTopBar) 190 else 170,
            easing = if (shouldShowTopBar) TopBarDecelerateEasing else FastOutSlowInEasing,
          ),
      )
    }
  }
  LaunchedEffect(blurActive, topBarEnterProgress.isRunning) {
    if (blurActive && topBarEnterProgress.isRunning && canvasBackdrop != null) {
      while (true) {
        withFrameNanos { canvasBackdrop.invalidateConsumers() }
      }
    }
  }

  val stackedOverlayTransitioning =
    (settingsVisibleState.currentState != settingsVisibleState.targetState) ||
      (saveVisibleState.currentState != saveVisibleState.targetState) ||
      (saveInfoVisibleState.currentState != saveInfoVisibleState.targetState) ||
      (shareVisibleState.currentState != shareVisibleState.targetState) ||
      shareBackProgress.isRunning ||
      (pdfExportConfirmVisibleState.currentState != pdfExportConfirmVisibleState.targetState) ||
      pdfExportConfirmBackProgress.isRunning ||
      (openPdfViewOnlyUnsavedVisibleState.currentState != openPdfViewOnlyUnsavedVisibleState.targetState) ||
      openPdfViewOnlyBackProgress.isRunning ||
      (colorPickerVisibleState.currentState != colorPickerVisibleState.targetState) ||
      (gestureVisibleState.currentState != gestureVisibleState.targetState) ||
      (adaptiveTextColorInfoVisibleState.currentState != adaptiveTextColorInfoVisibleState.targetState) ||
      (deleteFontVisibleState.currentState != deleteFontVisibleState.targetState) ||
      deleteFontBackProgress.isRunning ||
      (placedTextVisibleState.currentState != placedTextVisibleState.targetState) ||
      (handwritingVisibleState.currentState != handwritingVisibleState.targetState) ||
      (handwritingModelDialogVisibleState.currentState != handwritingModelDialogVisibleState.targetState) ||
      (deleteHandwritingModelVisibleState.currentState != deleteHandwritingModelVisibleState.targetState) ||
      (imageSettingsVisibleState.currentState != imageSettingsVisibleState.targetState) ||
      (removePageConfirmVisibleState.currentState != removePageConfirmVisibleState.targetState)
  LaunchedEffect(blurActive, stackedOverlayTransitioning) {
    if (blurActive && stackedOverlayTransitioning) {
      while (true) {
        withFrameNanos {
          settingsBackdrop?.invalidateConsumers()
          topModalBackdrop?.invalidateConsumers()
        }
      }
    }
  }

  LaunchedEffect(
    blurActive,
    saveModalActive,
    saveInfoModalActive,
    uiState.activePdfDocument?.pdfFileId,
    uiState.panZoomRevision,
  ) {
    if (blurActive && (saveModalActive || saveInfoModalActive)) {
      withFrameNanos {
        canvasBackdrop?.invalidateConsumers()
        settingsBackdrop?.invalidateConsumers()
        topModalBackdrop?.invalidateConsumers()
      }
    }
  }

  var showHudBanner by remember { mutableStateOf(false) }
  LaunchedEffect(uiState.gestureHudTimestamp) {
    val ts = uiState.gestureHudTimestamp
    if (ts > 0L && uiState.gestureHudMessage != null) {
      showHudBanner = true
      delay(1200)
      showHudBanner = false
      delay(180)
      repository.clearHudMessage(expectedTimestamp = ts)
    } else {
      showHudBanner = false
    }
  }

  val isDraggingAnyObject = uiState.isDraggingText || uiState.isDraggingImage
  val isAnyObjectOverTrash = uiState.isTextOverTrash || uiState.isImageOverTrash
  LaunchedEffect(isDraggingAnyObject, isAnyObjectOverTrash) {
    if (isDraggingAnyObject && isAnyObjectOverTrash) {
      view.performHapticFeedback(AppHaptics.clickConstant())
    }
  }

  LaunchedEffect(uiState.deletingText?.animId) {
    if (uiState.deletingText != null) {
      val feedback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.CONTEXT_CLICK
      view.performHapticFeedback(feedback)
    }
  }

  LaunchedEffect(uiState.viewportSize) {
    if (uiState.viewportSize.width > 0 && uiState.viewportSize.height > 0) {
      val radiusPx = with(density) { 32.dp.toPx() }
      val bottomPadPx = with(density) { 28.dp.toPx() }
      repository.updateDefaultTextTrashBounds(
        centerInWorkspaceView =
          Offset(
            x = uiState.viewportSize.width * 0.5f,
            y = (uiState.viewportSize.height - bottomPadPx - radiusPx).coerceAtLeast(radiusPx),
          ),
        radiusPx = radiusPx,
      )
    }
  }

  val sparkleAnim = remember { Animatable(1f) }
  LaunchedEffect(uiState.shapeCorrectionSparkle?.id) {
    val activeSparkle = uiState.shapeCorrectionSparkle
    if (activeSparkle != null) {
      sparkleAnim.snapTo(0f)
      sparkleAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
      repository.clearShapeCorrectionSparkle(expectedId = activeSparkle.id)
    } else {
      sparkleAnim.snapTo(1f)
    }
  }

  val gestureFeedbackAnim = remember { Animatable(1f) }
  LaunchedEffect(uiState.gestureFeedback?.id) {
    val activeFeedback = uiState.gestureFeedback
    if (activeFeedback != null) {
      gestureFeedbackAnim.snapTo(0f)
      gestureFeedbackAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
      repository.clearGestureFeedback(expectedId = activeFeedback.id)
    } else {
      gestureFeedbackAnim.snapTo(1f)
    }
  }

  var workspaceRootPosInRoot by remember { mutableStateOf(Offset.Zero) }
  var lastMeasuredWorkspaceSize by remember { mutableStateOf(IntSize.Zero) }
  var overlayPillBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

  LaunchedEffect(reportViewportSize, lastMeasuredWorkspaceSize) {
    if (reportViewportSize && lastMeasuredWorkspaceSize.width > 0 && lastMeasuredWorkspaceSize.height > 0) {
      repository.updateViewportSize(lastMeasuredWorkspaceSize)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .onGloballyPositioned { workspaceRootPosInRoot = it.positionInRoot() }
        .onSizeChanged { size: IntSize ->
          if (size.width > 0 && size.height > 0) {
            lastMeasuredWorkspaceSize = size
          }
          if (reportViewportSize) {
            repository.updateViewportSize(size)
          }
        }
        .testTag("free_canvas_workspace")
  ) {
    // Tier 2 capture (Canvas + Chrome + FreeCanvasSettingsModal) for modals stacked on top
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureBackdrop(
            state = topModalBackdrop,
            active =
              blurActive &&
                (colorPickerActive ||
                  gestureModalActive ||
                  adaptiveTextColorInfoActive ||
                  deleteFontActive ||
                  shareModalActive ||
                  pdfExportConfirmModalActive ||
                  removePageConfirmModalActive ||
                  handwritingModelDialogActive ||
                  deleteHandwritingModelDialogActive),
            scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
          )
    ) {
      // Tier 1 capture (Canvas + Scrollbars + ToolOverlay + TopBar + HUD Toast) for Settings, Save & Share Modals
      Box(
        modifier =
          Modifier.fillMaxSize()
            .captureBackdrop(
              state = settingsBackdrop,
              active =
                blurActive &&
                  (settingsModalActive ||
                    saveModalActive ||
                    saveInfoModalActive ||
                    shareModalActive ||
                    placedTextModalActive ||
                    imageSettingsModalActive ||
                    colorPickerActive ||
                    gestureModalActive ||
                    adaptiveTextColorInfoActive ||
                    deleteFontActive ||
                    openPdfViewOnlyUnsavedActive ||
                    pdfExportConfirmModalActive ||
                    removePageConfirmModalActive ||
                    quickActionsActive ||
                    handwritingPadActive ||
                    handwritingModelDialogActive ||
                    deleteHandwritingModelDialogActive),
              scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
            )
      ) {
        // Tier 0 captured canvas layer (pure Compose: Paper/PDF + Strokes + Sparkles + Gesture Animations)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .captureBackdrop(
                state = canvasBackdrop,
                active = blurActive,
                scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
              )
        ) {
          FreeCanvasStrokesCanvas(
            canvasBackgroundColor = uiState.canvasBackgroundColor,
            pageDecoration = uiState.pageDecoration,
            pageDecorationType = uiState.pageDecorationType,
            strokes = uiState.strokes,
            activeStroke = uiState.activeStroke,
            panOffset = uiState.panOffset,
            zoom = uiState.renderScale,
            textItems = uiState.textItems,
            imageItems = uiState.imageItems,
            imageBitmapProvider = imageBitmapProvider,
            editingTextId = uiState.editingTextId,
            textPaletteColors = uiState.textPaletteColors,
            importedFonts = uiState.importedFonts,
            defaultTextFont = uiState.defaultTextFont,
            defaultCustomFontId = uiState.defaultCustomFontId,
            eraserCursorViewportPosition = null,
            eraserCursorViewportDiameterPx = 0f,
            activePdfDocument = uiState.activePdfDocument,
            pagedLayout = uiState.effectivePagedLayout,
            seamlessPages = uiState.seamlessPages,
            lastAutoAddedPageIndex = uiState.lastAutoAddedPageIndex,
            lastAutoAddedPageToken = uiState.lastAutoAddedPageToken,
            lastTrimFadeLeading = uiState.lastTrimFadeLeading,
            lastTrimFadeTrailing = uiState.lastTrimFadeTrailing,
            lastTrimFadeToken = uiState.lastTrimFadeToken,
            minZoom = uiState.minZoom * uiState.worldBaseScale,
            checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
          )

          FreeCanvasImageSelectionOverlay(
            imageItems = uiState.imageItems,
            selectedImageId = uiState.selectedImageId,
            canvasBackgroundColor = uiState.canvasBackgroundColor,
            pagedLayout = uiState.effectivePagedLayout,
            seamlessPages = uiState.seamlessPages,
            panOffset = uiState.panOffset,
            zoom = uiState.renderScale,
          )

          FreeCanvasTextLayer(
            textItems = uiState.textItems,
            selectedTextId = uiState.selectedTextId,
            editingTextId = uiState.editingTextId,
            focusRequestToken = uiState.textFocusRequestToken,
            deletingText = uiState.deletingText,
            canvasBackgroundColor = uiState.canvasBackgroundColor,
            textPaletteColors = uiState.textPaletteColors,
            importedFonts = uiState.importedFonts,
            fallbackFontOption = uiState.defaultTextFont,
            fallbackCustomFontId = uiState.defaultCustomFontId,
            activePdfDocument = uiState.activePdfDocument,
            pagedLayout = uiState.effectivePagedLayout,
            seamlessPages = uiState.seamlessPages,
            pdfPageBitmapProvider = { pageIndex ->
              uiState.activePdfDocument?.let { doc ->
                FreeCanvasPdfBitmapCache.getCachedBitmapForPage(doc.pdfFileId, pageIndex)
              }
            },
            renderCommittedText = false,
            panOffset = uiState.panOffset,
            zoom = uiState.renderScale,
            checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
            onToggleCheckboxLine = repository::toggleTextItemCheckboxLine,
            onUpdateEditingText = { editId, updatedText ->
              val prevText =
                repository.state.value.textItems.firstOrNull { it.id == editId }?.text.orEmpty()
              repository.updateEditingText(editId, updatedText)
              handleKeyboardMathUpdate(
                mathEnabled = uiState.mathFunctionsDetectionEnabled,
                editId = editId,
                previousText = prevText,
                updatedText = updatedText,
                onMatched = { id, evaluated ->
                  mathSuggestionTextId = id
                  mathSuggestion = MathSuggestionState(id = nextMathSuggestionId++, evaluation = evaluated)
                },
              )
            },
            onCommitEditingText = repository::commitOrClearTextFocus,
            onDeletingTextFinished = repository::clearDeletingText,
          )

          FreeCanvasViewpointMarkerOverlay(
            enabled = uiState.viewpointChangeMarkerEnabled,
            isInfiniteCanvas = uiState.isInfiniteCanvas,
            panOffset = uiState.panOffset,
            renderScale = uiState.renderScale,
            viewportSize = uiState.viewportSize,
            panZoomRevision = uiState.panZoomRevision,
            viewportCentered = uiState.viewportCentered,
          )

          val activeSparkle = uiState.shapeCorrectionSparkle
          val sparkleProgress = sparkleAnim.value
          if (activeSparkle != null && sparkleProgress < 0.99f && activeSparkle.points.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().testTag("free_canvas_sparkle_canvas")) {
              val maxRadiusPx = 9.dp.toPx()
              val driftPx = 8.dp.toPx()
              val haloStrokePx = 1.4.dp.toPx()
              activeSparkle.points.forEachIndexed { index, center ->
                val stagger = index.coerceAtMost(4) * 0.055f
                val localT = ((sparkleProgress - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                if (localT > 0f && localT < 1f) {
                  val alpha = sin(localT * PI.toFloat()).coerceIn(0f, 1f)
                  val starScale =
                    if (localT < 0.32f) 0.35f + (localT / 0.32f) * 0.80f
                    else 1.15f - ((localT - 0.32f) / 0.68f) * 0.70f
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
                    drawPath(path = starPath, color = Color.White.copy(alpha = alpha * 0.95f))
                    drawPath(
                      path = starPath,
                      color = activeSparkle.accentColor.copy(alpha = alpha * 0.85f),
                      style = Stroke(width = haloStrokePx),
                    )
                  }
                  val glintAngle = (index * 1.1f) + 0.4f
                  val dist = localT * driftPx
                  drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.85f),
                    radius = 1.7.dp.toPx() * (1f - localT * 0.4f),
                    center = Offset(center.x + cos(glintAngle) * dist, center.y + sin(glintAngle) * dist),
                  )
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
                GestureAction.CLEAR_CANVAS,
                GestureAction.CLOSE_OVERLAY -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
              }
            Canvas(modifier = Modifier.fillMaxSize().testTag("free_canvas_gesture_feedback_canvas")) {
              drawFingerGestureFeedback(
                event = activeFeedback,
                progress = feedbackProgress,
                accentColor = feedbackAccent,
              )
            }
          }
        } // End canvasBackdrop Box

        // Keep AndroidView touch surface OUTSIDE canvasBackdrop capture so backdrop graphicsLayer never disrupts active pointer dispatch
        val systemBarRevealToken by repository.systemBarRevealToken.collectAsStateWithLifecycle()
        FreeCanvasTouchSurface(
          repository = repository,
          isStatusBarHidden = isLandscape || hidePortraitStatusBar,
          systemBarRevealToken = systemBarRevealToken,
          onCanvasTouchDown = {
            if (openPopover != OverlayPopover.NONE) {
              openPopover = OverlayPopover.NONE
            }
          },
          onUserActivity = markUserActivity,
          onLongPressTextItem = { textId ->
            if (!uiState.isPdfViewMode) {
              openPopover = OverlayPopover.NONE
              editingImageId = null
              handwritingTextId = null
              editingPlacedTextId = textId
            }
          },
          onDoubleTapTextItem = { textId ->
            if (!uiState.isPdfViewMode) {
              editingImageId = null
              launchHandwritingForText(textId, true)
            }
          },
          onLongPressImageItem = { imageId ->
            if (!uiState.isPdfViewMode) {
              openPopover = OverlayPopover.NONE
              editingPlacedTextId = null
              handwritingTextId = null
              editingImageId = imageId
            }
          },
          onGestureAction = { gesture ->
            val feedbackConst =
              when {
                gesture.kind == GestureFeedbackKind.HOLD_CHORD -> HapticFeedbackConstants.LONG_PRESS
                gesture.action == GestureAction.TOGGLE_OVERLAY_COLLAPSE ->
                  AppHaptics.expandCollapseConstant(expanded = isPillCollapsed)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                  (gesture.action == GestureAction.CLEAR_CANVAS ||
                    gesture.action == GestureAction.CLOSE_OVERLAY) ->
                  HapticFeedbackConstants.REJECT
                else -> HapticFeedbackConstants.CONTEXT_CLICK
              }
            view.performHapticFeedback(feedbackConst)
            repository.cancelActiveStroke()
            repository.executeGestureAction(
              action = gesture.action,
              feedbackPoints = gesture.fingerPositions,
              feedbackKind = gesture.kind,
              feedbackTapCount = gesture.tapCount,
              feedbackSwipeDeltaY = gesture.swipeDeltaY,
              feedbackSwipeDeltaX = gesture.swipeDeltaX,
              onToggleOverlayCollapse = {
                val next = !isPillCollapsed
                isPillCollapsed = next
                next
              },
              onCloseCanvas = requestCloseWithCheck,
              onOpenGesturePopup = { popupAction ->
                when (popupAction) {
                  GestureAction.OPEN_OVERLAY_SIZE_PICKER ->
                    openPopover = OverlayPopover.GESTURE_OVERLAY_SIZE_PICKER
                  GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER ->
                    openPopover = OverlayPopover.GESTURE_OVERLAY_TRANSPARENCY_PICKER
                  GestureAction.OPEN_BRUSH_SIZE_SLIDER ->
                    openPopover = OverlayPopover.GESTURE_BRUSH_SIZE_SLIDER
                  GestureAction.OPEN_BRUSH_COLOR_PICKER ->
                    openPopover = OverlayPopover.GESTURE_BRUSH_COLOR_PICKER
                  GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER ->
                    openPopover = OverlayPopover.GESTURE_HIGHLIGHT_SIZE_SLIDER
                  GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER ->
                    openPopover = OverlayPopover.GESTURE_HIGHLIGHT_OPACITY_SLIDER
                  GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER ->
                    openPopover = OverlayPopover.GESTURE_HIGHLIGHT_COLOR_PICKER
                  GestureAction.OPEN_ERASER_SIZE_SLIDER ->
                    openPopover = OverlayPopover.GESTURE_ERASER_SIZE_SLIDER
                  GestureAction.OPEN_GESTURE_SETTINGS -> {
                    openPopover = OverlayPopover.NONE
                    showGestureConfigurator = true
                  }
                  else -> Unit
                }
              },
            )
            if (gesture.action == GestureAction.TOGGLE_TOUCH_MODE && repository.state.value.isTouchMode) {
              markUserActivity()
            }
          },
          modifier = Modifier.fillMaxSize(),
        )

        if (!uiState.isPdfViewMode) {
          // Lightweight draw-only eraser cursor outside canvasBackdrop so cursor motion never triggers backdrop blur/recomposition
          FreeCanvasEraserCursorOverlay(
            eraserCursorCanvasFlow = repository.liveEraserCursorCanvasPosition,
            panOffset = uiState.panOffset,
            zoom = uiState.renderScale,
            eraserWorldThicknessPx = uiState.effectiveToolWorldThicknessPx(DrawingTool.ERASER),
          )
        }

        // Hide scrollbars completely on Infinite Canvas; show vertical scrollbar on PDF & Paged Canvas.
        if (!uiState.isInfiniteCanvas) {
          FreeCanvasScrollbars(
            panOffset = uiState.panOffset,
            zoom = uiState.renderScale,
            viewportSize = uiState.viewportSize,
            viewportCentered = uiState.viewportCentered,
            panZoomRevision = uiState.panZoomRevision,
            topBarBottomPx = activeTopBarBottomPx,
            topBarLeftPx = activeTopBarLeftPx,
            canvasBackgroundColor = uiState.canvasBackgroundColor,
            worldWidth = uiState.worldWidth,
            worldHeight = uiState.worldHeight,
            hideVerticalScrollbar = uiState.isViewingPdf || uiState.isPagedCanvas,
          )
        }

        val verticalScrollbarDoc =
          uiState.activePdfDocument
            ?: uiState.effectivePagedLayout?.toPdfDocumentEquivalent(uiState.seamlessPages)
        verticalScrollbarDoc?.let { doc ->
          FreeCanvasPdfScrollbar(
            pdfDocument = doc,
            panOffset = uiState.panOffset,
            zoom = uiState.zoom,
            viewportSize = uiState.viewportSize,
            viewportCentered = uiState.viewportCentered,
            panZoomRevision = uiState.panZoomRevision,
            topBarBottomPx = activeTopBarBottomPx,
            topBarLeftPx = activeTopBarLeftPx,
            canvasBackgroundColor = uiState.canvasBackgroundColor,
            minZoom = uiState.minZoom,
            maxZoom = uiState.maxZoom,
            onGrabStart = {
              markUserActivity()
              repository.cancelActiveStroke()
            },
            onScrollFractionChange = { frac ->
              markUserActivity()
              repository.setPdfVerticalScrollFraction(frac)
            },
          )
        }

        if (!uiState.isPdfViewMode) {
          // Floating tool overlay (live-blurred unless disableBlur is enabled)
          FreeCanvasToolOverlay(
            uiState = uiState,
            chromeVisible = true,
            backExitProgress = overlayBackExitProgress,
            disableBlur = disableBlur,
            isCollapsed = isPillCollapsed,
            openPopover = openPopover,
            backdrop = canvasBackdrop,
            topBarBottomPx = activeTopBarBottomPx,
            topBarLeftPx = activeTopBarLeftPx,
            bottomObscuredPx = handwritingPadHeightPx,
            onDismissPopover = { openPopover = OverlayPopover.NONE },
            onSelectTool = { tool ->
              openPopover = OverlayPopover.NONE
              repository.selectTool(tool)
            },
            onPillBoundsChanged = { overlayPillBounds = it },
            onClickTextTool = {
              openPopover = OverlayPopover.NONE
              repository.placeNewTextAtViewportCenter(safeViewCenter = null)
            },
            onToggleTouchMode = {
              openPopover = OverlayPopover.NONE
              repository.enableTouchMode()
            },
            onLongPressBrush = {
              repository.selectTool(DrawingTool.BRUSH)
              openPopover =
                if (openPopover == OverlayPopover.BRUSH_SETTINGS) OverlayPopover.NONE
                else OverlayPopover.BRUSH_SETTINGS
            },
            onLongPressHighlight = {
              repository.selectTool(DrawingTool.HIGHLIGHTER)
              openPopover =
                if (openPopover == OverlayPopover.HIGHLIGHT_SETTINGS) OverlayPopover.NONE
                else OverlayPopover.HIGHLIGHT_SETTINGS
            },
            onLongPressText = {
              openPopover =
                if (openPopover == OverlayPopover.TEXT_SETTINGS) OverlayPopover.NONE
                else OverlayPopover.TEXT_SETTINGS
            },
            onLongPressEraser = {
              repository.selectTool(DrawingTool.ERASER)
              openPopover =
                if (openPopover == OverlayPopover.CLEAR_CONFIRM) OverlayPopover.NONE
                else OverlayPopover.CLEAR_CONFIRM
            },
            onUndo = {
              openPopover = OverlayPopover.NONE
              repository.undo()
            },
            onRedo = {
              openPopover = OverlayPopover.NONE
              repository.redo()
            },
            onToggleCollapse = {
              openPopover = OverlayPopover.NONE
              isPillCollapsed = !isPillCollapsed
            },
            onClearCanvas = { repository.clearCanvas() },
            onBrushThicknessChange = { repository.setOverlayBrushThickness(it) },
            onSelectColor = { repository.selectColor(it) },
            onHighlightThicknessChange = { repository.setOverlayHighlightThickness(it) },
            onHighlightOpacityChange = { repository.setAppHighlightOpacity(it) },
            onSelectHighlightColor = { repository.selectHighlightColor(it) },
            onTextFontSizeChange = repository::setTextFontSize,
            onSelectTextColorIndex = repository::setTextColorIndex,
            onToggleTextCheckboxEveryLine = repository::setNewTextCheckboxEveryLine,
            onEraserThicknessChange = { repository.setAppEraserThickness(it) },
            onUpdateBrushPaletteColor = { idx, color -> repository.setPaletteColor(idx, color) },
            onResetBrushPaletteColor = { idx -> repository.resetPaletteColor(idx) },
            onUpdateHighlightPaletteColor = { idx, color ->
              repository.setHighlightPaletteColor(idx, color)
            },
            onResetHighlightPaletteColor = { idx -> repository.resetHighlightPaletteColor(idx) },
            onSelectSize = { repository.setOverlaySize(it) },
            onSelectTransparency = { repository.setOverlayTransparency(it) },
          )
        }

        val activeSlotIdx =
          uiState.activeSaveSlotId
            ?.let { id -> uiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val activeSlot = activeSlotIdx?.let { uiState.saveSlots[it] }
        val canShowActiveSlotName =
          activeSlot != null &&
            (uiState.hasAnyDrawing || uiState.isViewingPdf) &&
            (!uiState.autoSaveManualSavesOnly || uiState.isActiveSlotAutoSaveEligible)
        val activeSlotName = if (canShowActiveSlotName) activeSlot.name else null
        val pdfViewTitle = uiState.pdfViewDisplayName?.takeIf { uiState.isPdfViewMode && it.isNotBlank() }
        val hasSaveInfoTarget = true
        val topBarTitle =
          pdfViewTitle
            ?: activeSlotName
            ?: stringResource(
              if (renderedTopBarLandscape) R.string.free_canvas_title_landscape_two_line
              else R.string.free_canvas_title
            )
        val topBarInteractionEnabled = !isTopBarAutoHidden && overlayBackExitProgress <= 0.01f

        // Top bar slides in cleanly from top (portrait) or left (landscape) once measured and physically offsets off-screen when hidden
        Box(
          modifier =
            Modifier.align(
              if (renderedTopBarLandscape) AbsoluteAlignment.CenterLeft else Alignment.TopCenter
            )
              .absoluteOffset {
                val p = topBarEnterProgress.value
                val clampedBackExit = overlayBackExitProgress.coerceIn(0f, 1f)
                val exitFrac = maxOf(1f - p, clampedBackExit)
                if (!topBarMeasured) {
                  IntOffset.Zero
                } else if (renderedTopBarLandscape) {
                  IntOffset(x = (-topBarSize.width * exitFrac).roundToInt(), y = 0)
                } else {
                  IntOffset(x = 0, y = (-topBarSize.height * exitFrac).roundToInt())
                }
              }
              .then(
                if (topBarInteractionEnabled) {
                  Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                      while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        markUserActivity()
                      }
                    }
                  }
                } else {
                  Modifier
                }
              )
              .graphicsLayer {
                val p = topBarEnterProgress.value
                val clampedBackExit = overlayBackExitProgress.coerceIn(0f, 1f)
                val backAlpha =
                  (1f - ((clampedBackExit - 0.65f).coerceAtLeast(0f) / 0.35f)).coerceIn(0f, 1f)
                alpha = if (!topBarMeasured) 0f else ((p / 0.55f).coerceIn(0f, 1f)) * backAlpha
              }
        ) {
          FreeCanvasTopBar(
            disableBlur = disableBlur,
            backdrop = canvasBackdrop,
            isLandscape = renderedTopBarLandscape,
            titleText = topBarTitle,
            isPdfViewMode = uiState.isPdfViewMode,
            showPdfViewImportButton = !uiState.pdfViewOpenedFromInAppSave,
            isTitleClickable = true,
            isTitleLongClickable = hasSaveInfoTarget,
            interactionEnabled = topBarInteractionEnabled,
            onTitleClick = {
              openPopover = OverlayPopover.NONE
              repository.commitOrClearTextFocus()
              showQuickActionsMenu = !showQuickActionsMenu
            },
            onTitleLongClick = {
              showQuickActionsMenu = false
              if (hasSaveInfoTarget) {
                openPopover = OverlayPopover.NONE
                repository.commitOrClearTextFocus()
                showSaveInfoModal = true
              }
            },
            onTitleAnchorPositioned = { rect ->
              titleAnchorRectInRoot = rect
            },
            scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
            onSaveClick = {
              showQuickActionsMenu = false
              openPopover = OverlayPopover.NONE
              repository.commitOrClearTextFocus()
              showSaveModal = true
            },
            onSettingsClick = {
              showQuickActionsMenu = false
              openPopover = OverlayPopover.NONE
              showSettingsModal = true
            },
            onImportPdfViewClick = {
              showQuickActionsMenu = false
              openPopover = OverlayPopover.NONE
              val imported = repository.importCurrentPdfViewToEditableSlot(context)
              if (imported != null) {
                repository.showHudMessage(
                  context.getString(R.string.free_canvas_pdf_view_imported_toast, imported.name)
                )
              }
            },
            onCloseClick = {
              showQuickActionsMenu = false
              requestCloseWithCheck()
            },
            onSizeMeasured = { sz ->
              if (sz.width > 0 && sz.height > 0) {
                topBarSize = sz
                measuredOrientation = renderedTopBarLandscape
              }
            },
          )
        }

        // Floating hovering trash circle when dragging a text box or image
        AnimatedVisibility(
          visible = isDraggingAnyObject,
          enter =
            fadeIn(tween(160, easing = LinearOutSlowInEasing)) +
              scaleIn(
                initialScale = 0.72f,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                  ),
              ) +
              slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(180, easing = LinearOutSlowInEasing),
              ),
          exit =
            fadeOut(tween(140, easing = FastOutSlowInEasing)) +
              scaleOut(
                targetScale = 0.72f,
                animationSpec = tween(140, easing = FastOutSlowInEasing),
              ) +
              slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(140, easing = FastOutSlowInEasing),
              ),
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .navigationBarsPadding()
              .padding(bottom = 12.dp),
        ) {
          val trashHoverScale by
            animateFloatAsState(
              targetValue = if (isAnyObjectOverTrash) 1.18f else 1f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMediumLow,
                ),
              label = "freeCanvasTextTrashScale",
            )
          val trashBgTarget =
            if (isAnyObjectOverTrash) {
              MaterialTheme.colorScheme.errorContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            }
          val trashBg by
            animateColorAsState(
              targetValue =
                trashBgTarget.copy(
                  alpha = if (!disableBlur && canvasBackdrop != null) POPUP_BLUR_ACTIVE_ALPHA else 1f
                ),
              animationSpec = tween(140, easing = FastOutSlowInEasing),
              label = "freeCanvasTextTrashBg",
            )
          val trashBorderColor by
            animateColorAsState(
              targetValue =
                if (isAnyObjectOverTrash) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                },
              animationSpec = tween(140, easing = FastOutSlowInEasing),
              label = "freeCanvasTextTrashBorder",
            )
          val trashIconTint by
            animateColorAsState(
              targetValue =
                if (isAnyObjectOverTrash) {
                  MaterialTheme.colorScheme.onErrorContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              animationSpec = tween(140, easing = FastOutSlowInEasing),
              label = "freeCanvasTextTrashIcon",
            )
          val deleteDropDesc = stringResource(R.string.cd_delete_text_drop_zone)
          // Extra 16.dp breathing room inside AnimatedVisibility so hover scale-up never clips at layer bounds
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.testTag("free_canvas_text_trash_container").padding(16.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = Color.Transparent,
              shadowElevation = if (!disableBlur && canvasBackdrop != null) 0.dp else 8.dp,
              tonalElevation = if (!disableBlur && canvasBackdrop != null) 0.dp else 6.dp,
              border = BorderStroke(if (isAnyObjectOverTrash) 2.dp else 1.25.dp, trashBorderColor),
              modifier =
                Modifier.size(64.dp)
                  .onGloballyPositioned { coords ->
                    val rel = coords.positionInRoot() - workspaceRootPosInRoot
                    val cx = rel.x + coords.size.width * 0.5f
                    val cy = rel.y + coords.size.height * 0.5f
                    val radius = maxOf(coords.size.width, coords.size.height) * 0.5f
                    repository.updateTextTrashBounds(Offset(cx, cy), radius)
                  }
                  .graphicsLayer {
                    scaleX = trashHoverScale
                    scaleY = trashHoverScale
                  }
                  .semantics { contentDescription = deleteDropDesc }
                  .testTag("free_canvas_text_trash_target"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.fillMaxSize()
                    .liveBackdropBlur(
                      backdrop = canvasBackdrop,
                      enabled = !disableBlur && canvasBackdrop != null,
                      shape = CircleShape,
                      scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
                      alwaysLive = true,
                    )
                    .background(trashBg),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = null,
                  tint = trashIconTint,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }
      } // End settingsBackdrop Box

      // Quick Actions Dropdown Menu (blurs canvas + overlay + topbar; outside taps pass straight through)
      if (quickActionsActive) {
        val qaActiveSlotIdx =
          uiState.activeSaveSlotId
            ?.let { id -> uiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val qaActiveSlot = qaActiveSlotIdx?.let { uiState.saveSlots[it] }
        val qaBookmarks =
          when {
            uiState.isPdfViewMode -> uiState.pdfViewBookmarks
            qaActiveSlot != null -> qaActiveSlot.bookmarks
            else -> uiState.temporaryBookmarks
          }
        val qaIsInfiniteMode = !uiState.isPdfViewMode && uiState.isInfiniteCanvas
        val (qaCoordX, qaCoordY) =
          if (qaIsInfiniteMode) repository.currentInfiniteViewportCenterCoord(uiState) else 0 to 0
        val qaCurrentPage =
          if (qaIsInfiniteMode) {
            1
          } else {
            val pageMetrics =
              (uiState.activePdfDocument
                ?: uiState.effectivePagedLayout?.toPdfDocumentEquivalent(uiState.seamlessPages))
                ?.let { doc ->
                  computePdfScrollMetrics(
                    doc = doc,
                    panOffset = uiState.panOffset,
                    zoom = uiState.zoom,
                    viewportSize = uiState.viewportSize,
                    minZoom = uiState.minZoom,
                    maxZoom = uiState.maxZoom,
                  )
                }
            pageMetrics?.currentPage ?: 1
          }
        val qaIsCurrentBookmarked =
          if (qaIsInfiniteMode) {
            qaBookmarks.any {
              it.isCoordinate && it.coordX == qaCoordX && it.coordY == qaCoordY
            }
          } else {
            qaBookmarks.any { !it.isCoordinate && it.pageNumber == qaCurrentPage }
          }
        FreeCanvasQuickActionsMenu(
          visible = showQuickActionsMenu,
          visibleState = quickActionsVisibleState,
          isLandscape = renderedTopBarLandscape,
          anchorRectInRoot = titleAnchorRectInRoot,
          fallbackTopBarBottomPx = activeTopBarBottomPx,
          fallbackTopBarWidthPx = activeTopBarLeftPx,
          isInfiniteCanvas = uiState.isInfiniteCanvas,
          isPagedCanvas = uiState.isPagedCanvas,
          isPdfEditMode = uiState.isViewingPdf && !uiState.isPdfViewMode,
          canRemovePage =
            when {
              uiState.activePdfDocument != null -> (uiState.activePdfDocument?.pages?.size ?: 0) > 1
              uiState.effectivePagedLayout != null -> (uiState.effectivePagedLayout?.safePageCount ?: 1) > 1
              else -> false
            },
          isPdfViewMode = uiState.isPdfViewMode,
          pdfViewOpenedFromInAppSave = uiState.pdfViewOpenedFromInAppSave,
          disableBlur = disableBlur,
          backdrop = settingsBackdrop,
          scrollOffsetProvider = { uiState.panZoomRevision.toInt() },
          onDismiss = { showQuickActionsMenu = false },
          onSaveNow = {
            val saved =
              repository.saveActiveSlotDirect()
                ?: repository.saveToSlot(uiState.saveSlots.size, customName = null)
            if (saved != null) {
              repository.showHudMessage(
                context.getString(R.string.free_canvas_saved_toast, saved.name)
              )
            }
          },
          onImportToEdit = {
            showQuickActionsMenu = false
            openPopover = OverlayPopover.NONE
            val imported = repository.importCurrentPdfViewToEditableSlot(context)
            if (imported != null) {
              repository.showHudMessage(
                context.getString(R.string.free_canvas_pdf_view_imported_toast, imported.name)
              )
            }
          },
          onCenterViewpoint = {
            if (lastMeasuredWorkspaceSize.width > 0 && lastMeasuredWorkspaceSize.height > 0) {
              repository.updateViewportSize(lastMeasuredWorkspaceSize)
            }
            repository.centerViewpoint(animate = true)
          },
          onAppendPage = {
            val currentIdx = repository.currentVisiblePageIndex()
            if (repository.appendPageAfter(currentIdx) >= 0) {
              repository.showHudMessage(
                context.getString(R.string.quick_actions_page_appended_toast)
              )
            }
          },
          onRemovePage = {
            pendingRemovePageIndex = repository.currentVisiblePageIndex()
          },
          onInsertImage = {
            if (!uiState.isPdfViewMode) {
              insertImagePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
          },
          bookmarks = qaBookmarks,
          isCurrentBookmarked = qaIsCurrentBookmarked,
          onJumpToBookmark = { bookmark ->
            if (qaIsInfiniteMode || bookmark.isCoordinate) {
              if (repository.jumpToCoordinate(bookmark.coordX, bookmark.coordY, animate = true)) {
                repository.showHudMessage(
                  context.getString(
                    R.string.free_canvas_save_info_jumped_coord_toast,
                    bookmark.coordX,
                    bookmark.coordY,
                  )
                )
              }
            } else {
              if (repository.jumpToPage(bookmark.pageNumber, topBarBottomPx = activeTopBarBottomPx)) {
                repository.showHudMessage(
                  context.getString(
                    R.string.free_canvas_save_info_jumped_page_toast,
                    bookmark.pageNumber,
                  )
                )
              }
            }
          },
          onAddBookmark = {
            if (qaIsInfiniteMode) {
              val added = repository.toggleBookmarkForInfiniteCoord(qaCoordX, qaCoordY)
              repository.showHudMessage(
                context.getString(
                  if (added) R.string.free_canvas_save_info_bookmark_coord_added_toast
                  else R.string.free_canvas_save_info_bookmark_coord_removed_toast,
                  qaCoordX,
                  qaCoordY,
                )
              )
            } else {
              val added = repository.toggleBookmarkForActivePage(qaCurrentPage)
              repository.showHudMessage(
                context.getString(
                  if (added) R.string.free_canvas_save_info_bookmark_added_toast
                  else R.string.free_canvas_save_info_bookmark_removed_toast,
                  qaCurrentPage,
                )
              )
            }
          },
        )
      }

      FreeCanvasWorkspaceSettingsAndItemModals(
        settingsModalActive = settingsModalActive,
        showSettingsModal = showSettingsModal,
        settingsVisibleState = settingsVisibleState,
        placedTextModalActive = placedTextModalActive,
        editingPlacedTextId = editingPlacedTextId,
        activePlacedTextItem = activePlacedTextItem,
        placedTextVisibleState = placedTextVisibleState,
        imageSettingsModalActive = imageSettingsModalActive,
        editingImageId = editingImageId,
        activeImageItem = activeImageItem,
        imageSettingsVisibleState = imageSettingsVisibleState,
        imageBitmapProvider = imageBitmapProvider,
        uiState = uiState,
        disableBlur = disableBlur,
        settingsBackdrop = settingsBackdrop,
        isChildModalOpen =
          pendingDeleteFont != null ||
            showGestureConfigurator ||
            showAdaptiveTextColorInfo ||
            editingPaletteTarget != null ||
            handwritingModelDialogActive ||
            deleteHandwritingModelDialogActive,
        repository = repository,
        onDismissSettings = { showSettingsModal = false },
        onSetEditingPaletteTarget = { editingPaletteTarget = it },
        onShowAdaptiveTextColorInfo = { showAdaptiveTextColorInfo = true },
        onImportFontsClick = { importFontsLauncher.launch(arrayOf("*/*")) },
        onRequestDeleteImportedFont = { pendingDeleteFont = it },
        onBrowseExportLocation = {
          val initialUri = uiState.exportTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
          exportFolderLauncher.launch(initialUri)
        },
        onOpenGestureConfigurator = { showGestureConfigurator = true },
        onDismissPlacedText = {
          repository.commitPlacedTextSliderEdit()
          editingPlacedTextId = null
        },
        onStartHandwriteFromPlacedText = { textId ->
          launchHandwritingForText(textId, false)
        },
        onDismissImageSettings = {
          repository.endImageCropChange()
          editingImageId = null
        },
        onClearEditingImageId = { editingImageId = null },
        downloadedHandwritingLanguages = downloadedHandwritingLanguages,
        onRequestDownloadHandwritingModel = { lang ->
          pendingHandwriteTextId = null
          pendingHandwriteShowToast = false
          handwritingModelDownloadState =
            HandwritingModelDownloadState.ConfirmRequired(
              availableLanguages = listOf(lang),
              selectedLanguages = setOf(lang),
            )
        },
        onRequestDeleteHandwritingModel = { lang ->
          pendingDeleteHandwritingLanguage = lang
        },
        onToggleMathFunctionsDetection = { enabled ->
          handleFreeCanvasMathDetectionToggle(
            enabled = enabled,
            context = context,
            repository = repository,
            hasCheckedModels = hasCheckedHandwritingModels,
            downloadedLanguages = downloadedHandwritingLanguages,
            nextCheckGeneration = { ++handwritingModelCheckGeneration },
            currentCheckGeneration = { handwritingModelCheckGeneration },
            onApplyStatuses = applyHandwritingModelStatuses,
            onClearPendingHandwrite = {
              pendingHandwriteTextId = null
              pendingHandwriteShowToast = false
            },
            onSetPendingEnableMath = { pendingEnableMathAfterDownload = it },
            onSetDownloadState = { handwritingModelDownloadState = it },
          )
        },
      )

      FreeCanvasWorkspaceHandwritingPadHost(
        visibleState = handwritingVisibleState,
        visible = handwritingTextId != null && activeHandwritingTextItem != null,
        hwItemForPad = activeHandwritingTextItem ?: lastHandwritingTextItem,
        handwritingTextId = handwritingTextId,
        isLandscape = isLandscape,
        uiState = uiState,
        repository = repository,
        disableBlur = disableBlur,
        canvasBackdrop = canvasBackdrop,
        backEnabled =
          editingPlacedTextId == null &&
            editingImageId == null &&
            !showSettingsModal &&
            !showSaveModal &&
            !showSaveInfoModal &&
            !handwritingModelDialogActive &&
            !deleteHandwritingModelDialogActive,
        activeLanguage = selectedHandwritingLanguage,
        downloadedLanguages = downloadedHandwritingLanguages,
        onPadHeightChanged = { handwritingPadHeightPx = it },
        onSwitchLanguage = { next ->
          selectedHandwritingLanguage = next
          HandwritingLanguagePreference.setStoredLanguage(context, next)
        },
        onMathSuggestion = { id, evaluated ->
          mathSuggestionTextId = id
          mathSuggestion = MathSuggestionState(id = nextMathSuggestionId++, evaluation = evaluated)
        },
        onClearHandwritingTextId = { handwritingTextId = null },
        onRequestModelDownload = { targetId, lang ->
          handwritingTextId = null
          pendingHandwriteTextId = targetId
          handwritingModelDownloadState =
            HandwritingModelDownloadState.ConfirmRequired(
              availableLanguages = listOf(lang),
              selectedLanguages = setOf(lang),
            )
        },
      )

      FreeCanvasWorkspaceSaveModalHost(
        saveModalActive = saveModalActive,
        showSaveModal = showSaveModal,
        saveVisibleState = saveVisibleState,
        uiState = uiState,
        activeImportKind = activeImportKind,
        disableBlur = disableBlur,
        settingsBackdrop = settingsBackdrop,
        context = context,
        repository = repository,
        onDismissSaveModal = { showSaveModal = false },
        onLaunchExportImage = launchExportImage,
        onLaunchExportPdf = launchExportPdf,
        onLaunchExportFile = launchExportFile,
        onRequestPdfExportConfirm = { payload ->
          lastPdfExportConfirm = payload
          pendingPdfExportConfirm = payload
        },
        onImportPdfClick = {
          if (activeImportKind == FreeCanvasImportKind.NONE) {
            importPdfLauncher.launch(arrayOf("application/pdf"))
          }
        },
        onImportDcfClick = {
          if (activeImportKind == FreeCanvasImportKind.NONE) {
            importDcfLauncher.launch(arrayOf("*/*"))
          }
        },
        onOpenPdfSlotAsViewOnly = { targetSlotId ->
          showSaveModal = false
          if (uiState.hasUnsavedChanges) {
            lastOpenPdfViewOnlySlotId = targetSlotId
            pendingOpenPdfViewOnlySlotId = targetSlotId
          } else {
            repository.openSavedPdfSlotInViewMode(targetSlotId)
          }
        },
      )

      if (openPdfViewOnlyUnsavedActive) {
        val activeSlotIdx =
          uiState.activeSaveSlotId
            ?.let { id -> uiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val activeSlot = activeSlotIdx?.let { uiState.saveSlots[it] }
        val activeSlotName =
          activeSlot?.name
            ?: stringResource(R.string.free_canvas_slot_default_name, (activeSlotIdx ?: 0) + 1)
        AnimatedVisibility(
          visibleState = openPdfViewOnlyUnsavedVisibleState,
          enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(150, easing = FastOutSlowInEasing)),
        ) {
          val backVal = openPdfViewOnlyBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.42f * (1f - 0.72f * backVal)).coerceIn(0f, 0.42f))
                )
                .pointerInput(Unit) {
                  detectTapGestures { pendingOpenPdfViewOnlySlotId = null }
                }
          )
        }

        AnimatedVisibility(
          visibleState = openPdfViewOnlyUnsavedVisibleState,
          enter =
            fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
              slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 380f,
                    visibilityThreshold = IntOffset.VisibilityThreshold,
                  ),
              ),
          exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
              slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(200, easing = FastOutSlowInEasing),
              ),
          modifier = Modifier.fillMaxSize(),
        ) {
          FreeCanvasCloseUnsavedDialog(
            hasActiveSaveSlot = uiState.activeSaveSlotId != null,
            activeSlotName = activeSlotName,
            disableBlur = disableBlur,
            backdrop = settingsBackdrop,
            backProgress = openPdfViewOnlyBackProgress.value.coerceIn(0f, 1f),
            scrollOffsetProvider = {
              (openPdfViewOnlyBackProgress.value * 1000f).roundToInt()
            },
            onDismiss = { pendingOpenPdfViewOnlySlotId = null },
            onSaveAndClose = {
              val targetId = pendingOpenPdfViewOnlySlotId ?: lastOpenPdfViewOnlySlotId
              pendingOpenPdfViewOnlySlotId = null
              if (targetId != null) {
                val savedSlot = repository.saveCurrentCanvasAndOpenPdfSlotInViewMode(targetId)
                if (savedSlot != null) {
                  repository.showHudMessage(
                    context.getString(R.string.free_canvas_saved_active_toast)
                  )
                }
              }
            },
            onDiscardAndClose = {
              val targetId = pendingOpenPdfViewOnlySlotId ?: lastOpenPdfViewOnlySlotId
              pendingOpenPdfViewOnlySlotId = null
              if (targetId != null) {
                repository.openSavedPdfSlotInViewMode(targetId)
              }
            },
          )
        }
      }

      if (saveInfoModalActive) {
        val activeSlotIdx =
          uiState.activeSaveSlotId
            ?.let { id -> uiState.saveSlots.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
        val activeSlot = activeSlotIdx?.let { uiState.saveSlots[it] }
        val previewSlot =
          if (uiState.isPdfViewMode) {
            remember(
              uiState.pdfViewDisplayName,
              uiState.activePdfDocument?.pdfFileId,
              uiState.pdfViewBookmarks,
            ) {
              repository.preparePdfViewSnapshotForExport()?.first
            }
          } else {
            activeSlot
          }
        val pageMetrics =
          (uiState.activePdfDocument
            ?: uiState.effectivePagedLayout?.toPdfDocumentEquivalent(uiState.seamlessPages))
            ?.let { doc ->
              computePdfScrollMetrics(
                doc = doc,
                panOffset = uiState.panOffset,
                zoom = uiState.zoom,
                viewportSize = uiState.viewportSize,
                minZoom = uiState.minZoom,
                maxZoom = uiState.maxZoom,
              )
            }
        val infoCurrentPage = pageMetrics?.currentPage ?: 1
        val infoTotalPages = (pageMetrics?.pageCount ?: 1).coerceAtLeast(1)
        val canShowActiveSlotName =
          activeSlot != null &&
            (uiState.hasAnyDrawing || uiState.isViewingPdf) &&
            (!uiState.autoSaveManualSavesOnly || uiState.isActiveSlotAutoSaveEligible)
        val isTemporarySave = !uiState.isPdfViewMode && (activeSlot == null || !canShowActiveSlotName)
        val isInfiniteMode = !uiState.isPdfViewMode && uiState.isInfiniteCanvas
        val (infoCoordX, infoCoordY) =
          if (isInfiniteMode) repository.currentInfiniteViewportCenterCoord(uiState) else 0 to 0
        val infoBookmarks =
          when {
            uiState.isPdfViewMode -> uiState.pdfViewBookmarks
            activeSlot != null -> activeSlot.bookmarks
            else -> uiState.temporaryBookmarks
          }

        FreeCanvasSaveInfoModal(
          visible = showSaveInfoModal,
          visibleState = saveInfoVisibleState,
          uiState = uiState,
          slot = previewSlot,
          isPdfViewMode = uiState.isPdfViewMode,
          isTemporarySave = isTemporarySave,
          isInfiniteCanvas = isInfiniteMode,
          currentCoordX = infoCoordX,
          currentCoordY = infoCoordY,
          showPdfExport = if (previewSlot != null) !previewSlot.isInfiniteCanvas else !uiState.isInfiniteCanvas,
          pdfStoragePath = uiState.pdfViewStoragePath,
          currentPage = infoCurrentPage,
          totalPages = infoTotalPages,
          bookmarks = infoBookmarks,
          disableBlur = disableBlur,
          canvasBackdrop = settingsBackdrop,
          onDismiss = { showSaveInfoModal = false },
          onRenameSave = { editedName ->
            val targetSlot = activeSlot
            if (targetSlot != null) {
              repository.renameSaveSlotById(targetSlot.id, editedName)
            } else {
              repository.renameTemporarySave(editedName)
            }
          },
          onExportAsImage = {
            val prepared =
              if (uiState.isPdfViewMode) repository.preparePdfViewSnapshotForExport()
              else activeSlotIdx?.let { repository.prepareSlotSnapshotForExport(it) }
            showSaveInfoModal = false
            if (prepared != null) {
              launchExportImage(prepared.first, prepared.second)
            }
          },
          onExportAsPdf = {
            val prepared =
              if (uiState.isPdfViewMode) repository.preparePdfViewSnapshotForExport()
              else activeSlotIdx?.let { repository.prepareSlotSnapshotForExport(it) }
            showSaveInfoModal = false
            if (prepared != null) {
              if (prepared.first.isPdfDocument) {
                lastPdfExportConfirm = prepared
                pendingPdfExportConfirm = prepared
              } else {
                launchExportPdf(prepared.first, prepared.second)
              }
            }
          },
          onExportAsFile = {
            val prepared =
              if (uiState.isPdfViewMode) repository.preparePdfViewSnapshotForExport()
              else activeSlotIdx?.let { repository.prepareSlotSnapshotForExport(it) }
            showSaveInfoModal = false
            if (prepared != null) {
              launchExportFile(prepared.first, prepared.second)
            }
          },
          onJumpToPage = { page ->
            if (repository.jumpToPage(page, topBarBottomPx = activeTopBarBottomPx)) {
              repository.showHudMessage(
                context.getString(R.string.free_canvas_save_info_jumped_page_toast, page)
              )
            }
          },
          onJumpToCoord = { coordX, coordY ->
            if (repository.jumpToCoordinate(coordX, coordY, animate = true)) {
              repository.showHudMessage(
                context.getString(R.string.free_canvas_save_info_jumped_coord_toast, coordX, coordY)
              )
            }
          },
          onToggleBookmark = { page ->
            val added = repository.toggleBookmarkForActivePage(page)
            repository.showHudMessage(
              context.getString(
                if (added) R.string.free_canvas_save_info_bookmark_added_toast
                else R.string.free_canvas_save_info_bookmark_removed_toast,
                page,
              )
            )
          },
          onToggleCoordBookmark = { coordX, coordY ->
            val added = repository.toggleBookmarkForInfiniteCoord(coordX, coordY)
            repository.showHudMessage(
              context.getString(
                if (added) R.string.free_canvas_save_info_bookmark_coord_added_toast
                else R.string.free_canvas_save_info_bookmark_coord_removed_toast,
                coordX,
                coordY,
              )
            )
          },
          onRenameBookmark = repository::renameBookmark,
          onDeleteBookmark = { bookmarkId ->
            repository.deleteBookmark(bookmarkId)
          },
          onSaveNow =
            if (!uiState.isPdfViewMode) {
              {
                val saved =
                  repository.saveActiveSlotDirect()
                    ?: repository.saveToSlot(
                      uiState.saveSlots.size,
                      customName = uiState.temporarySaveName,
                    )
                if (saved != null) {
                  repository.showHudMessage(
                    context.getString(R.string.free_canvas_saved_toast, saved.name)
                  )
                }
              }
            } else {
              null
            },
          onImportToEdit =
            if (uiState.isPdfViewMode && !uiState.pdfViewOpenedFromInAppSave) {
              {
                showQuickActionsMenu = false
                openPopover = OverlayPopover.NONE
                val imported = repository.importCurrentPdfViewToEditableSlot(context)
                if (imported != null) {
                  repository.showHudMessage(
                    context.getString(R.string.free_canvas_pdf_view_imported_toast, imported.name)
                  )
                }
              }
            } else {
              null
            },
          onDeleteSave = {
            val idx = activeSlotIdx
            showSaveInfoModal = false
            if (idx != null && idx >= 0) {
              val deleted = repository.deleteSaveSlot(idx)
              val slotLabel =
                deleted?.name
                  ?: context.getString(R.string.free_canvas_slot_default_name, idx + 1)
              repository.showHudMessage(
                context.getString(R.string.free_canvas_deleted_toast, slotLabel)
              )
            } else {
              repository.resetToEmptyCanvas()
            }
          },
        )
      }

      AnimatedVisibility(
        visible = uiState.isExternalImportLoading || (activeImportKind != FreeCanvasImportKind.NONE && !saveModalActive),
        enter =
          fadeIn(tween(160, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.92f, animationSpec = tween(160, easing = FastOutSlowInEasing)),
        exit =
          fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.92f, animationSpec = tween(140, easing = FastOutSlowInEasing)),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.onSurface,
          shadowElevation = 8.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.testTag("free_canvas_external_import_loading"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.5.dp,
            )
            Text(
              text = stringResource(R.string.free_canvas_importing_pdf),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      val toastTopDp = if (isLandscape) 14.dp else 74.dp

      // Exporting progress pill toast
      FreeCanvasExportProgressToast(
        progress = exportProgress,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .then(if (isLandscape) Modifier else Modifier.statusBarsPadding())
            .padding(top = toastTopDp),
      )

      // HUD Toast rendered above workspace modals so Save/Load/Export/Delete/Import toasts are always visible
      FreeCanvasHudToastPill(
        visible = showHudBanner && uiState.gestureHudMessage != null,
        message = uiState.gestureHudMessage.orEmpty(),
        overlayTransparency = uiState.overlayTransparency,
        selectedColor = uiState.selectedColor,
        selectedHighlightColor = uiState.selectedHighlightColor,
        autoSavedToastText = autoSavedToastText,
        savedActiveToastText = savedActiveToastText,
        savedToastPrefix = savedToastPrefix,
        loadedToastPrefix = loadedToastPrefix,
        exportedToastPrefix = exportedToastPrefix,
        pdfSoonText = pdfSoonText,
        importedSingleToastPrefix = importedSingleToastPrefix,
        deletedToastPrefix = deletedToastPrefix,
        textSoonText = textSoonText,
        jumpedPageToastPrefix = jumpedPageToastPrefix,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .then(if (isLandscape) Modifier else Modifier.statusBarsPadding())
            .padding(top = toastTopDp),
      )
    } // End topModalBackdrop Box

    FreeCanvasWorkspaceSecondaryModals(
      colorPickerActive = colorPickerActive,
      editingPaletteTarget = editingPaletteTarget,
      colorPickerVisibleState = colorPickerVisibleState,
      uiState = uiState,
      disableBlur = disableBlur,
      topModalBackdrop = topModalBackdrop,
      repository = repository,
      onDismissColorPicker = { editingPaletteTarget = null },
      gestureModalActive = gestureModalActive,
      showGestureConfigurator = showGestureConfigurator,
      gestureVisibleState = gestureVisibleState,
      onDismissGesture = { showGestureConfigurator = false },
      adaptiveTextColorInfoActive = adaptiveTextColorInfoActive,
      adaptiveTextColorInfoVisibleState = adaptiveTextColorInfoVisibleState,
      adaptiveTextColorInfoBackProgress = adaptiveTextColorInfoBackProgress.value,
      onDismissAdaptiveTextColorInfo = { showAdaptiveTextColorInfo = false },
      deleteFontActive = deleteFontActive,
      targetDeleteFont = pendingDeleteFont ?: lastPendingDeleteFont,
      deleteFontVisibleState = deleteFontVisibleState,
      deleteFontBackProgress = deleteFontBackProgress.value,
      onDismissDeleteFont = { pendingDeleteFont = null },
    )

    FreeCanvasMathDetectionHost(
      repository = repository,
      mathDetectionEnabled = uiState.mathFunctionsDetectionEnabled,
      suggestion = mathSuggestion,
      onUpdateSuggestion = { next -> mathSuggestion = next },
      onAllocateSuggestionId = { nextMathSuggestionId++ },
      onClearSuggestionTextId = { mathSuggestionTextId = null },
      suggestionTextId = mathSuggestionTextId,
      onRequestEnglishModelDownload = {
        handwritingModelDownloadState =
          HandwritingModelDownloadState.ConfirmRequired(
            availableLanguages = listOf(HandwritingLanguage.ENGLISH),
            selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
          )
      },
      onApplyStatuses = applyHandwritingModelStatuses,
      overlayTransparency = uiState.overlayTransparency,
      backdrop = canvasBackdrop,
      disableBlur = disableBlur,
      modifier =
        Modifier.align(Alignment.TopCenter)
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(top = 76.dp, start = 16.dp, end = 16.dp),
    )

    FreeCanvasWorkspaceTopDialogs(
      removePageConfirmModalActive = removePageConfirmModalActive,
      pendingRemovePageIndex = pendingRemovePageIndex,
      lastPendingRemovePageIndex = lastPendingRemovePageIndex,
      removePageConfirmVisibleState = removePageConfirmVisibleState,
      isViewingPdf = uiState.isViewingPdf,
      shareModalActive = shareModalActive,
      pendingShareResult = pendingShareResult,
      lastShareResult = lastShareResult,
      shareVisibleState = shareVisibleState,
      shareBackProgressValue = shareBackProgress.value,
      pdfExportConfirmModalActive = pdfExportConfirmModalActive,
      pendingPdfExportConfirm = pendingPdfExportConfirm,
      lastPdfExportConfirm = lastPdfExportConfirm,
      pdfExportConfirmVisibleState = pdfExportConfirmVisibleState,
      pdfExportConfirmBackProgressValue = pdfExportConfirmBackProgress.value,
      handwritingModelDialogActive = handwritingModelDialogActive,
      handwritingModelDownloadState = handwritingModelDownloadState,
      lastHandwritingModelDialogState = lastHandwritingModelDialogState,
      handwritingModelDialogVisibleState = handwritingModelDialogVisibleState,
      pendingHandwriteTextId = pendingHandwriteTextId,
      pendingHandwriteShowToast = pendingHandwriteShowToast,
      hasCheckedHandwritingModels = hasCheckedHandwritingModels,
      downloadedHandwritingLanguages = downloadedHandwritingLanguages,
      isAppPersianAtLaunch = isAppPersianAtLaunch,
      deleteHandwritingModelDialogActive = deleteHandwritingModelDialogActive,
      pendingDeleteHandwritingLanguage = pendingDeleteHandwritingLanguage,
      lastDeleteHandwritingLanguage = lastDeleteHandwritingLanguage,
      deleteHandwritingModelVisibleState = deleteHandwritingModelVisibleState,
      disableBlur = disableBlur,
      topModalBackdrop = topModalBackdrop,
      repository = repository,
      onDismissRemovePage = { pendingRemovePageIndex = null },
      onDismissShare = { pendingShareResult = null },
      onDismissPdfExportConfirm = { pendingPdfExportConfirm = null },
      onLaunchExportPdf = launchExportPdf,
      onToggleHandwritingDownloadLanguage = toggleHandwritingDownloadLanguage,
      onStartHandwritingModelDownload = startHandwritingModelDownload,
      onLaunchHandwritingForText = launchHandwritingForText,
      onCompleteHandwritingDownload = {
        val targetId = pendingHandwriteTextId
        val showStartedToast = pendingHandwriteShowToast
        handwritingModelDownloadJob = null
        handwritingModelDownloadState = HandwritingModelDownloadState.Idle
        pendingHandwriteTextId = null
        pendingHandwriteShowToast = false
        if (targetId != null && repository.state.value.textItems.any { it.id == targetId }) {
          openHandwritingPadForText(targetId, showStartedToast)
        }
      },
      onDismissHandwritingModelDialog = dismissHandwritingModelDialog,
      onClearPendingDeleteHandwritingLanguage = { pendingDeleteHandwritingLanguage = null },
      onHandwritingLanguageDeleted = { langToDelete ->
        HandwritingModelStatusStore.markDeleted(langToDelete)
        handwritingTextId = null
        val remaining = downloadedHandwritingLanguages - langToDelete
        downloadedHandwritingLanguages = remaining
        selectedHandwritingLanguage =
          HandwritingLanguagePreference.resolveActiveLanguage(
            isAppPersian = isAppPersianAtLaunch,
            downloadedLanguages = remaining,
            storedLanguage = HandwritingLanguagePreference.getStoredLanguage(context),
          )
      },
    )

    // Unsaved Close Confirm dialog is now hosted at FreeCanvasHost level for 70%/30% back choreography
  }
}

private enum class FreeCanvasExportKind {
  IMAGE,
  PDF,
  DCF,
}

private fun launchFreeCanvasExport(
  kind: FreeCanvasExportKind,
  slot: FreeCanvasSaveSlot,
  stateSnapshot: FreeCanvasUiState,
  coroutineScope: kotlinx.coroutines.CoroutineScope,
  context: android.content.Context,
  repository: FreeCanvasRepository,
  exportProgressFlow: kotlinx.coroutines.flow.MutableStateFlow<Float?>,
  onExportSuccess: (FreeCanvasExportResult) -> Unit,
) {
  val activePdfPageIndex =
    if (
      kind == FreeCanvasExportKind.IMAGE &&
        slot.isPdfDocument &&
        (stateSnapshot.isPdfViewMode || stateSnapshot.activeSaveSlotId == slot.id) &&
        stateSnapshot.activePdfDocument != null
    ) {
      computePdfScrollMetrics(
        doc = stateSnapshot.activePdfDocument,
        panOffset = stateSnapshot.panOffset,
        zoom = stateSnapshot.zoom,
        viewportSize = stateSnapshot.viewportSize,
        minZoom = stateSnapshot.minZoom,
        maxZoom = stateSnapshot.maxZoom,
      ).currentPage - 1
    } else {
      0
    }
  val viewportCrop =
    if (
      kind == FreeCanvasExportKind.IMAGE &&
        slot.isInfiniteCanvas &&
        stateSnapshot.activeSaveSlotId == slot.id
    ) {
      computeViewportExportCrop(stateSnapshot)
    } else {
      null
    }
  coroutineScope.launch {
    exportProgressFlow.value = 0.02f
    val result =
      try {
        withContext(Dispatchers.IO) {
          when (kind) {
            FreeCanvasExportKind.IMAGE ->
              exportFreeCanvasSlotToPng(
                context = context,
                slot = slot,
                uiState = stateSnapshot,
                targetPdfPageIndex = activePdfPageIndex,
                currentViewport = viewportCrop,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
            FreeCanvasExportKind.PDF ->
              exportFreeCanvasSlotToPdf(
                context = context,
                slot = slot,
                uiState = stateSnapshot,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
            FreeCanvasExportKind.DCF ->
              exportFreeCanvasSlotToDcf(
                context = context,
                slot = slot,
                uiState = stateSnapshot,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
          }
        }
      } finally {
        exportProgressFlow.value = null
      }
    if (result.success && result.displayName != null) {
      onExportSuccess(result)
    } else {
      repository.showHudMessage(context.getString(R.string.free_canvas_export_failed_toast))
    }
  }
}

@Composable
private fun FreeCanvasImePanShiftEffect(
  editingTextId: Long?,
  repository: FreeCanvasRepository,
) {
  val density = LocalDensity.current
  val context = LocalContext.current
  val imeBottomPx = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density)
  LaunchedEffect(editingTextId, imeBottomPx) {
    val activeId = editingTextId ?: return@LaunchedEffect
    if (imeBottomPx <= 0) return@LaunchedEffect
    val state = repository.state.value
    if (state.viewportSize.height <= 0) return@LaunchedEffect
    val item = state.textItems.firstOrNull { it.id == activeId } ?: return@LaunchedEffect
    val box =
      measureTextItemWorldBox(
        item = item,
        context = context,
        importedFonts = state.importedFonts,
        fallbackFontOption = state.defaultTextFont,
        fallbackCustomFontId = state.defaultCustomFontId,
      )
    val halfBoxHeightWorld = (box.heightWorld + box.padYWorld * 2f) * 0.5f
    val itemBottomWorldY =
      state.effectivePagedLayout?.docYToVisualY(item.centerY + halfBoxHeightWorld, state.seamlessPages)
        ?: (item.centerY + halfBoxHeightWorld)
    val itemBottomViewY = itemBottomWorldY * state.renderScale + state.panOffset.y
    val marginPx = with(density) { 28.dp.toPx() }
    val safeBottomViewY = state.viewportSize.height.toFloat() - imeBottomPx.toFloat() - marginPx
    val overlapPx = itemBottomViewY - safeBottomViewY
    if (overlapPx > 2f) {
      val startPan = state.panOffset
      val targetPan = Offset(startPan.x, startPan.y - overlapPx)
      val progress = Animatable(0f)
      progress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
      ) {
        repository.setPanOffsetExact(
          Offset(
            x = startPan.x + (targetPan.x - startPan.x) * value,
            y = startPan.y + (targetPan.y - startPan.y) * value,
          )
        )
      }
    }
  }
}

private fun handleKeyboardMathUpdate(
  mathEnabled: Boolean,
  editId: Long?,
  previousText: String,
  updatedText: String,
  onMatched: (Long, MathEvaluationResult) -> Unit,
) {
  if (!mathEnabled || editId == null) return
  if (updatedText.length <= previousText.length) return
  if (!updatedText.contains('=')) return
  val prevLines = previousText.split('\n')
  val currLines = updatedText.split('\n')
  val targetLine =
    if (prevLines.size == currLines.size) {
      currLines.indices
        .firstOrNull { idx ->
          currLines[idx].count { it == '=' } > prevLines[idx].count { it == '=' }
        }
        ?.let { currLines[it] }
    } else {
      val prevEq = previousText.count { it == '=' }
      val currEq = updatedText.count { it == '=' }
      if (currEq <= prevEq) null else currLines.lastOrNull { it.contains('=') }
    }
      ?: return
  val isRtlLine = isLineFirstStrongRtl(targetLine)
  val lang = if (isRtlLine) HandwritingLanguage.PERSIAN else HandwritingLanguage.ENGLISH
  val evaluated =
    FreeCanvasMathEngine.evaluateFromHandwritingLine(targetLine, lang)
      ?: if (isRtlLine) FreeCanvasMathEngine.evaluateFromHandwritingLine(targetLine, HandwritingLanguage.ENGLISH) else null
  if (evaluated != null) {
    onMatched(editId, evaluated)
  }
}

@Composable
private fun FreeCanvasAnimatedPanEffect(
  pendingAnimatedPanToken: Long,
  repository: FreeCanvasRepository,
) {
  LaunchedEffect(pendingAnimatedPanToken) {
    val token = pendingAnimatedPanToken
    val latestInitial = repository.state.value
    val targetPan = latestInitial.pendingAnimatedPanTarget
    val targetZoom = latestInitial.pendingAnimatedZoomTarget
    if (targetPan != null && token > 0L && latestInitial.pendingAnimatedPanToken == token) {
      val startPan = latestInitial.panOffset
      val startZoom = latestInitial.zoom
      val distance = (targetPan - startPan).getDistance()
      val zoomDelta = if (targetZoom != null) kotlin.math.abs(targetZoom - startZoom) else 0f
      if (distance < 0.25f && zoomDelta < 0.0005f) {
        if (targetZoom != null) {
          repository.setZoomAndPanExact(targetZoom, targetPan)
        } else {
          repository.setPanOffsetExact(targetPan)
        }
        repository.consumeAnimatedPanTarget(token)
        return@LaunchedEffect
      }
      val durationMs = (360f + (distance / 2400f).coerceIn(0f, 1f) * 240f).roundToInt()
      val progress = Animatable(0f)
      try {
        progress.animateTo(
          targetValue = 1f,
          animationSpec =
            tween(
              durationMillis = durationMs,
              easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f),
            ),
        ) {
          val live = repository.state.value
          if (live.pendingAnimatedPanToken != token || live.pendingAnimatedPanTarget == null) {
            return@animateTo
          }
          val t = value
          val interpPan =
            Offset(
              x = startPan.x + (targetPan.x - startPan.x) * t,
              y = startPan.y + (targetPan.y - startPan.y) * t,
            )
          if (targetZoom != null) {
            val interpZoom = startZoom + (targetZoom - startZoom) * t
            repository.setZoomAndPanExact(interpZoom, interpPan)
          } else {
            repository.setPanOffsetExact(interpPan)
          }
        }
        val finalLive = repository.state.value
        if (finalLive.pendingAnimatedPanToken == token && finalLive.pendingAnimatedPanTarget != null) {
          val finalZoom = finalLive.pendingAnimatedZoomTarget
          if (finalZoom != null) {
            repository.setZoomAndPanExact(finalZoom, finalLive.pendingAnimatedPanTarget)
          } else {
            repository.setPanOffsetExact(finalLive.pendingAnimatedPanTarget)
          }
        }
      } finally {
        repository.consumeAnimatedPanTarget(token)
      }
    }
  }
}

private fun handleFreeCanvasMathDetectionToggle(
  enabled: Boolean,
  context: android.content.Context,
  repository: FreeCanvasRepository,
  hasCheckedModels: Boolean,
  downloadedLanguages: Set<HandwritingLanguage>,
  nextCheckGeneration: () -> Int,
  currentCheckGeneration: () -> Int,
  onApplyStatuses: (Map<HandwritingLanguage, Boolean>) -> Unit,
  onClearPendingHandwrite: () -> Unit,
  onSetPendingEnableMath: (Boolean) -> Unit,
  onSetDownloadState: (HandwritingModelDownloadState) -> Unit,
) {
  if (!enabled) {
    onSetPendingEnableMath(false)
    repository.setMathFunctionsDetection(false)
    return
  }
  if (hasCheckedModels) {
    if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true, downloadedLanguages)) {
      onClearPendingHandwrite()
      onSetPendingEnableMath(true)
      onSetDownloadState(
        HandwritingModelDownloadState.ConfirmRequired(
          availableLanguages = listOf(HandwritingLanguage.ENGLISH),
          selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
        )
      )
    } else {
      onSetPendingEnableMath(false)
      repository.setMathFunctionsDetection(true)
    }
    return
  }
  val gen = nextCheckGeneration()
  onClearPendingHandwrite()
  onSetPendingEnableMath(true)
  onSetDownloadState(HandwritingModelDownloadState.Checking)
  HandwritingModelDownloadController.checkAllModelStatuses(context) { result ->
    if (gen != currentCheckGeneration()) return@checkAllModelStatuses
    result
      .onSuccess { statusMap ->
        onApplyStatuses(statusMap)
        val downloaded = statusMap.filterValues { it }.keys.toSet()
        if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true, downloaded)) {
          onSetDownloadState(
            HandwritingModelDownloadState.ConfirmRequired(
              availableLanguages = listOf(HandwritingLanguage.ENGLISH),
              selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
            )
          )
        } else {
          onSetPendingEnableMath(false)
          onSetDownloadState(HandwritingModelDownloadState.Idle)
          repository.setMathFunctionsDetection(true)
        }
      }
      .onFailure { error ->
        onSetDownloadState(
          HandwritingModelDownloadState.Failed(
            reason = error.localizedMessage,
            kind = HandwritingModelDownloadController.classifyFailure(error, error.localizedMessage),
            retryLanguages = listOf(HandwritingLanguage.ENGLISH),
          )
        )
      }
  }
}

@Composable
private fun FreeCanvasHudToastPill(
  visible: Boolean,
  message: String,
  overlayTransparency: com.sc.drawing.OverlayTransparency,
  selectedColor: Color,
  selectedHighlightColor: Color,
  autoSavedToastText: String,
  savedActiveToastText: String,
  savedToastPrefix: String,
  loadedToastPrefix: String,
  exportedToastPrefix: String,
  pdfSoonText: String,
  importedSingleToastPrefix: String,
  deletedToastPrefix: String,
  textSoonText: String,
  jumpedPageToastPrefix: String,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn(tween(180, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.9f, animationSpec = tween(180, easing = FastOutSlowInEasing)) +
        slideInVertically(
          initialOffsetY = { -it / 2 },
          animationSpec = tween(180, easing = FastOutSlowInEasing),
        ),
    exit =
      fadeOut(tween(140, easing = FastOutSlowInEasing)) +
        scaleOut(targetScale = 0.9f, animationSpec = tween(140, easing = FastOutSlowInEasing)) +
        slideOutVertically(
          targetOffsetY = { -it / 2 },
          animationSpec = tween(140, easing = FastOutSlowInEasing),
        ),
    modifier = modifier,
  ) {
    val hudAlpha = hudToastContainerAlpha(overlayTransparency)
    val hudBg by
      animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = hudAlpha),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "freeCanvasHudBg",
      )
    Surface(
      shape = CircleShape,
      color = hudBg,
      contentColor = MaterialTheme.colorScheme.onSurface,
      shadowElevation = hudToastShadowElevation(overlayTransparency),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = hudAlpha)),
      modifier = Modifier.testTag("free_canvas_hud_toast"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val iconTint =
          when {
            message == "Brush Selected" || message == "Brush Active" -> selectedColor
            message == "Highlighter Selected" || message == "Highlighter Active" ->
              selectedHighlightColor
            message == "Eraser Selected" || message == "Eraser Active" ->
              MaterialTheme.colorScheme.tertiary
            message == "Canvas Cleared" || message.startsWith(deletedToastPrefix) ->
              MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
          }
        when {
          message == "Touch Mode Active" ->
            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == "Brush Selected" || message == "Brush Active" ->
            Icon(Icons.Rounded.Brush, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == "Highlighter Selected" || message == "Highlighter Active" ->
            Icon(
              painter = painterResource(id = R.drawable.ic_highlighter_tool),
              contentDescription = null,
              tint = iconTint,
              modifier = Modifier.size(16.dp),
            )
          message == "Eraser Selected" || message == "Eraser Active" ->
            Icon(
              painter = painterResource(id = R.drawable.ic_eraser_tool),
              contentDescription = null,
              tint = iconTint,
              modifier = Modifier.size(16.dp),
            )
          message == autoSavedToastText ||
            message == savedActiveToastText ||
            message.startsWith(savedToastPrefix) ->
            Icon(Icons.Rounded.Save, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith(loadedToastPrefix) ->
            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith(exportedToastPrefix) ->
            Icon(Icons.Rounded.Download, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == pdfSoonText ->
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith(importedSingleToastPrefix) ||
            message.startsWith("Imported ") ||
            message.startsWith("Installed variants ") ->
            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith(deletedToastPrefix) ->
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == textSoonText ||
            message.contains("not available for ") ->
            Icon(Icons.Rounded.Title, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == "Undo" ->
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == "Redo" ->
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message == "Canvas Cleared" ->
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith("Overlay: ") ->
            Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith("Left-to-Right") ->
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith("Stroke Eraser") ->
            Icon(Icons.Rounded.LayersClear, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith("Shape Correction") ->
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith("Overlay ") ->
            Icon(Icons.Rounded.UnfoldLess, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          message.startsWith(jumpedPageToastPrefix) || message.startsWith("Jumped to ") ->
            Icon(Icons.Rounded.FindInPage, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
          else ->
            Icon(Icons.Rounded.Brush, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        Text(
          text = message,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun FreeCanvasWorkspaceSecondaryModals(
  colorPickerActive: Boolean,
  editingPaletteTarget: PaletteEditTarget?,
  colorPickerVisibleState: MutableTransitionState<Boolean>,
  uiState: FreeCanvasUiState,
  disableBlur: Boolean,
  topModalBackdrop: BackdropCaptureState?,
  repository: FreeCanvasRepository,
  onDismissColorPicker: () -> Unit,
  gestureModalActive: Boolean,
  showGestureConfigurator: Boolean,
  gestureVisibleState: MutableTransitionState<Boolean>,
  onDismissGesture: () -> Unit,
  adaptiveTextColorInfoActive: Boolean,
  adaptiveTextColorInfoVisibleState: MutableTransitionState<Boolean>,
  adaptiveTextColorInfoBackProgress: Float,
  onDismissAdaptiveTextColorInfo: () -> Unit,
  deleteFontActive: Boolean,
  targetDeleteFont: ImportedFontFamily?,
  deleteFontVisibleState: MutableTransitionState<Boolean>,
  deleteFontBackProgress: Float,
  onDismissDeleteFont: () -> Unit,
) {
  if (colorPickerActive) {
    AnimatedColorPickerModal(
      editingTarget = editingPaletteTarget,
      visibleState = colorPickerVisibleState,
      brushPaletteColors = uiState.paletteColors,
      highlightPaletteColors = uiState.highlightPaletteColors,
      textPaletteColors = uiState.textPaletteColors,
      disableBlur = disableBlur,
      screenBackdrop = topModalBackdrop,
      onDismiss = onDismissColorPicker,
      onApplyColor = { target, color ->
        when (target) {
          is PaletteEditTarget.Brush -> repository.setPaletteColor(target.slotIndex, color)
          is PaletteEditTarget.Highlight ->
            repository.setHighlightPaletteColor(target.slotIndex, color)
          is PaletteEditTarget.CanvasBackground -> repository.setCustomBackgroundColor(color)
          is PaletteEditTarget.TextPalette ->
            repository.setTextPaletteColor(target.slotIndex, color)
          is PaletteEditTarget.PlacedTextCustom ->
            repository.updatePlacedTextCustomColor(target.textId, color)
          is PaletteEditTarget.WaterBrushCustom -> Unit
        }
      },
      onResetColor = { target ->
        when (target) {
          is PaletteEditTarget.Brush -> repository.resetPaletteColor(target.slotIndex)
          is PaletteEditTarget.Highlight ->
            repository.resetHighlightPaletteColor(target.slotIndex)
          is PaletteEditTarget.CanvasBackground -> repository.resetCanvasBackgroundColor()
          is PaletteEditTarget.TextPalette ->
            repository.resetTextPaletteColor(target.slotIndex)
          is PaletteEditTarget.PlacedTextCustom ->
            repository.updatePlacedTextPaletteColor(target.textId, 0)
          is PaletteEditTarget.WaterBrushCustom -> Unit
        }
      },
    )
  }

  if (gestureModalActive) {
    GestureConfiguratorModal(
      visible = showGestureConfigurator,
      visibleState = gestureVisibleState,
      savedBindings = uiState.gestureBindings,
      disableBlur = disableBlur,
      screenBackdrop = topModalBackdrop,
      availableFingerGroups = FreeCanvasGestureDefaults.supportedFingerGroups,
      availableActions = FreeCanvasGestureDefaults.supportedActions,
      subtitleText = stringResource(R.string.free_canvas_gestures_subtitle),
      onDismiss = onDismissGesture,
      onSave = repository::setGestureBindings,
    )
  }

  if (adaptiveTextColorInfoActive) {
    AnimatedVisibility(
      visibleState = adaptiveTextColorInfoVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val backVal = adaptiveTextColorInfoBackProgress.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Color.Black.copy(alpha = (0.40f * (1f - 0.72f * backVal)).coerceIn(0f, 0.40f))
            )
            .pointerInput(Unit) {
              detectTapGestures { onDismissAdaptiveTextColorInfo() }
            }
      )
    }
    AnimatedVisibility(
      visibleState = adaptiveTextColorInfoVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 400f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = FastOutSlowInEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      AdaptiveTextColorInfoDialog(
        resetKey = adaptiveTextColorInfoActive,
        disableBlur = disableBlur,
        backdrop = topModalBackdrop,
        backProgress = adaptiveTextColorInfoBackProgress.coerceIn(0f, 1f),
        onDismiss = onDismissAdaptiveTextColorInfo,
      )
    }
  }

  if (deleteFontActive && targetDeleteFont != null) {
    AnimatedVisibility(
      visibleState = deleteFontVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val backVal = deleteFontBackProgress.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Color.Black.copy(alpha = (0.42f * (1f - 0.72f * backVal)).coerceIn(0f, 0.42f))
            )
            .pointerInput(Unit) {
              detectTapGestures { onDismissDeleteFont() }
            }
      )
    }

    AnimatedVisibility(
      visibleState = deleteFontVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 400f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = FastOutSlowInEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasDeleteFontConfirmDialog(
        font = targetDeleteFont,
        disableBlur = disableBlur,
        backdrop = topModalBackdrop,
        backProgress = deleteFontBackProgress.coerceIn(0f, 1f),
        onDismiss = onDismissDeleteFont,
        onConfirmDelete = {
          repository.deleteImportedFont(targetDeleteFont.id)
          onDismissDeleteFont()
        },
      )
    }
  }
}

@Composable
private fun ChildModalPredictiveBackHandler(
  enabled: Boolean,
  backProgress: Animatable<Float, *>,
  backdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = enabled) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          backdrop?.invalidateConsumers()
        }
        scope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        scope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = TopBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  } else {
    BackHandler(enabled = enabled, onBack = onDismiss)
  }
}

@Composable
private fun FreeCanvasWorkspaceChildModalBackHandlers(
  shareEnabled: Boolean,
  shareBackProgress: Animatable<Float, *>,
  onDismissShare: () -> Unit,
  pdfExportConfirmEnabled: Boolean,
  pdfExportConfirmBackProgress: Animatable<Float, *>,
  onDismissPdfExportConfirm: () -> Unit,
  openPdfViewOnlyEnabled: Boolean,
  openPdfViewOnlyBackProgress: Animatable<Float, *>,
  onDismissOpenPdfViewOnly: () -> Unit,
  deleteFontEnabled: Boolean,
  deleteFontBackProgress: Animatable<Float, *>,
  onDismissDeleteFont: () -> Unit,
  adaptiveTextColorInfoEnabled: Boolean,
  adaptiveTextColorInfoBackProgress: Animatable<Float, *>,
  onDismissAdaptiveTextColorInfo: () -> Unit,
  topModalBackdrop: BackdropCaptureState?,
  settingsBackdrop: BackdropCaptureState?,
) {
  ChildModalPredictiveBackHandler(shareEnabled, shareBackProgress, topModalBackdrop, onDismissShare)
  ChildModalPredictiveBackHandler(
    pdfExportConfirmEnabled,
    pdfExportConfirmBackProgress,
    topModalBackdrop,
    onDismissPdfExportConfirm,
  )
  ChildModalPredictiveBackHandler(
    openPdfViewOnlyEnabled,
    openPdfViewOnlyBackProgress,
    settingsBackdrop,
    onDismissOpenPdfViewOnly,
  )
  ChildModalPredictiveBackHandler(
    deleteFontEnabled,
    deleteFontBackProgress,
    topModalBackdrop,
    onDismissDeleteFont,
  )
  ChildModalPredictiveBackHandler(
    adaptiveTextColorInfoEnabled,
    adaptiveTextColorInfoBackProgress,
    topModalBackdrop,
    onDismissAdaptiveTextColorInfo,
  )
}

@Composable
private fun FreeCanvasWorkspaceHandwritingPadHost(
  visibleState: MutableTransitionState<Boolean>,
  visible: Boolean,
  hwItemForPad: FreeCanvasTextItem?,
  handwritingTextId: Long?,
  isLandscape: Boolean,
  uiState: FreeCanvasUiState,
  repository: FreeCanvasRepository,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  backEnabled: Boolean,
  activeLanguage: HandwritingLanguage,
  downloadedLanguages: Set<HandwritingLanguage>,
  onPadHeightChanged: (Int) -> Unit,
  onSwitchLanguage: (HandwritingLanguage) -> Unit,
  onMathSuggestion: (Long, MathEvaluationResult) -> Unit,
  onClearHandwritingTextId: () -> Unit,
  onRequestModelDownload: (Long?, HandwritingLanguage) -> Unit,
) {
  if (!(visibleState.currentState || visibleState.targetState)) return
  val context = LocalContext.current
  FreeCanvasHandwritingPadOverlay(
    visible = visible,
    visibleState = visibleState,
    isLandscape = isLandscape,
    textId = hwItemForPad?.id,
    inkColor =
      hwItemForPad?.resolvedColor(uiState.canvasBackgroundColor, uiState.textPaletteColors)
        ?: FreeCanvasTextPalette.resolveContrastAutoColor(uiState.canvasBackgroundColor),
    existingTextProvider = {
      val targetId = hwItemForPad?.id ?: return@FreeCanvasHandwritingPadOverlay ""
      repository.state.value.textItems.firstOrNull { it.id == targetId }?.text.orEmpty()
    },
    disableBlur = disableBlur,
    backdrop = canvasBackdrop,
    backEnabled = backEnabled,
    onPadHeightChanged = onPadHeightChanged,
    activeLanguage = activeLanguage,
    downloadedLanguages = downloadedLanguages,
    onSwitchLanguage = onSwitchLanguage,
    onNewline = repository::appendNewlineToText,
    onEnableCheckboxEveryLine = { id ->
      repository.setTextItemCheckboxEveryLine(id, true)
      repository.showHudMessage(
        context.getString(R.string.handwriting_pad_checkbox_enabled_toast)
      )
    },
    onAppendRecognizedText = { id, text ->
      repository.appendHandwrittenText(id, text, activeLanguage)
      if (uiState.mathFunctionsDetectionEnabled && text.contains('=')) {
        val updatedLine =
          repository.state.value.textItems.firstOrNull { it.id == id }?.text.orEmpty()
        FreeCanvasMathEngine.evaluateFromHandwritingLine(updatedLine, activeLanguage)?.let {
          onMathSuggestion(id, it)
        }
      }
    },
    onAppendRecognizedTextWithLanguage = { id, text, lang ->
      repository.appendHandwrittenText(id, text, lang)
      if (uiState.mathFunctionsDetectionEnabled && text.contains('=')) {
        val updatedLine =
          repository.state.value.textItems.firstOrNull { it.id == id }?.text.orEmpty()
        FreeCanvasMathEngine.evaluateFromHandwritingLine(updatedLine, lang)?.let {
          onMathSuggestion(id, it)
        }
      }
    },
    onReplaceText = repository::replaceHandwrittenText,
    onBackspace = repository::backspaceHandwrittenText,
    onClose = {
      val closingId = handwritingTextId ?: hwItemForPad?.id
      onClearHandwritingTextId()
      if (closingId != null) {
        repository.finishHandwritingOnText(closingId)
      } else {
        repository.commitOrClearTextFocus()
      }
    },
    onRequestModelDownload = { lang ->
      onRequestModelDownload(handwritingTextId ?: hwItemForPad?.id, lang)
    },
  )
}

@Composable
private fun FreeCanvasMathDetectionHost(
  repository: FreeCanvasRepository,
  mathDetectionEnabled: Boolean,
  suggestion: MathSuggestionState?,
  onUpdateSuggestion: (MathSuggestionState?) -> Unit,
  onAllocateSuggestionId: () -> Long,
  onClearSuggestionTextId: () -> Unit,
  suggestionTextId: Long?,
  onRequestEnglishModelDownload: () -> Unit,
  onApplyStatuses: (Map<HandwritingLanguage, Boolean>) -> Unit,
  overlayTransparency: com.sc.drawing.OverlayTransparency,
  backdrop: BackdropCaptureState? = null,
  disableBlur: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val englishEngine =
    remember(context) { MlKitHandwritingEngine(context.applicationContext, HandwritingLanguage.ENGLISH) }
  DisposableEffect(englishEngine) {
    onDispose { englishEngine.close() }
  }

  val latestSuggestion by rememberUpdatedState(suggestion)
  LaunchedEffect(repository) {
    repository.mathLiveStrokeIdsEvent.collect { event ->
      val liveIds = event?.second ?: return@collect
      val activeBrush = latestSuggestion?.brushResult ?: return@collect
      if (activeBrush.sourceStrokeIds.isNotEmpty() && !activeBrush.sourceStrokeIds.all { it in liveIds }) {
        onClearSuggestionTextId()
        onUpdateSuggestion(null)
      }
    }
  }

  LaunchedEffect(repository, mathDetectionEnabled) {
    if (!mathDetectionEnabled) return@LaunchedEffect
    repository.brushMathCandidate.collectLatest { active ->
      if (active == null) return@collectLatest
      val (token, strokes) = active
      try {
        val downloadedNow = HandwritingModelStatusStore.downloaded.value
        val englishReadyResult: Result<Boolean> =
          if (HandwritingModelStatusStore.hasChecked.value) {
            Result.success(HandwritingLanguage.ENGLISH in downloadedNow)
          } else {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
              HandwritingModelDownloadController.checkAllModelStatuses(context) { result ->
                val mapped =
                  result
                    .onSuccess { onApplyStatuses(it) }
                    .map { it[HandwritingLanguage.ENGLISH] == true }
                if (cont.isActive) cont.resumeWith(Result.success(mapped))
              }
            }
          }
        val englishReady = englishReadyResult.getOrNull() ?: return@collectLatest
        if (!englishReady) {
          onRequestEnglishModelDownload()
          return@collectLatest
        }
        val analyzed =
          kotlinx.coroutines.withContext(Dispatchers.Default) {
            FreeCanvasMath2DAnalyzer.analyze2DExpression(
              strokes,
              englishEngine,
              preferredNearStrokeId = strokes.lastOrNull()?.strokeId,
            )
          }
        if (analyzed != null) {
          onClearSuggestionTextId()
          onUpdateSuggestion(
            MathSuggestionState(
              id = onAllocateSuggestionId(),
              evaluation = analyzed.evaluation,
              brushResult = analyzed,
            )
          )
        }
      } finally {
        repository.consumeBrushMathCandidate(token)
      }
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier,
  ) {
    FreeCanvasMathResultPopup(
      suggestion = suggestion,
      onAccept = { accepted ->
        val brushRes = accepted.brushResult
        if (brushRes != null) {
          val inserted = repository.insertMathResultStrokes(brushRes)
          if (inserted) {
            repository.showHudMessage(context.getString(R.string.math_result_inserted_toast))
          }
        } else if (suggestionTextId != null) {
          repository.appendMathResultToText(suggestionTextId, accepted.evaluation.insertText)
        }
        onClearSuggestionTextId()
        onUpdateSuggestion(null)
      },
      onDismiss = {
        onClearSuggestionTextId()
        onUpdateSuggestion(null)
      },
      overlayTransparency = overlayTransparency,
      backdrop = backdrop,
      disableBlur = disableBlur,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun FreeCanvasWorkspaceTopDialogs(
  removePageConfirmModalActive: Boolean,
  pendingRemovePageIndex: Int?,
  lastPendingRemovePageIndex: Int?,
  removePageConfirmVisibleState: MutableTransitionState<Boolean>,
  isViewingPdf: Boolean,
  shareModalActive: Boolean,
  pendingShareResult: FreeCanvasExportResult?,
  lastShareResult: FreeCanvasExportResult?,
  shareVisibleState: MutableTransitionState<Boolean>,
  shareBackProgressValue: Float,
  pdfExportConfirmModalActive: Boolean,
  pendingPdfExportConfirm: Pair<FreeCanvasSaveSlot, FreeCanvasUiState>?,
  lastPdfExportConfirm: Pair<FreeCanvasSaveSlot, FreeCanvasUiState>?,
  pdfExportConfirmVisibleState: MutableTransitionState<Boolean>,
  pdfExportConfirmBackProgressValue: Float,
  handwritingModelDialogActive: Boolean,
  handwritingModelDownloadState: HandwritingModelDownloadState,
  lastHandwritingModelDialogState: HandwritingModelDownloadState,
  handwritingModelDialogVisibleState: MutableTransitionState<Boolean>,
  pendingHandwriteTextId: Long?,
  pendingHandwriteShowToast: Boolean,
  hasCheckedHandwritingModels: Boolean,
  downloadedHandwritingLanguages: Set<HandwritingLanguage>,
  isAppPersianAtLaunch: Boolean,
  deleteHandwritingModelDialogActive: Boolean,
  pendingDeleteHandwritingLanguage: HandwritingLanguage?,
  lastDeleteHandwritingLanguage: HandwritingLanguage,
  deleteHandwritingModelVisibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  topModalBackdrop: BackdropCaptureState?,
  repository: FreeCanvasRepository,
  onDismissRemovePage: () -> Unit,
  onDismissShare: () -> Unit,
  onDismissPdfExportConfirm: () -> Unit,
  onLaunchExportPdf: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit,
  onToggleHandwritingDownloadLanguage: (HandwritingLanguage) -> Unit,
  onStartHandwritingModelDownload: () -> Unit,
  onLaunchHandwritingForText: (Long, Boolean) -> Unit,
  onCompleteHandwritingDownload: () -> Unit,
  onDismissHandwritingModelDialog: () -> Unit,
  onClearPendingDeleteHandwritingLanguage: () -> Unit,
  onHandwritingLanguageDeleted: (HandwritingLanguage) -> Unit,
) {
  val context = LocalContext.current

  if (removePageConfirmModalActive) {
    val targetPageIdx = pendingRemovePageIndex ?: lastPendingRemovePageIndex
    if (targetPageIdx != null) {
      AnimatedVisibility(
        visibleState = removePageConfirmVisibleState,
        enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = 0.40f))
              .pointerInput(Unit) {
                detectTapGestures { onDismissRemovePage() }
              }
        )
      }

      AnimatedVisibility(
        visibleState = removePageConfirmVisibleState,
        enter =
          slideInVertically(
            initialOffsetY = { it },
            animationSpec =
              spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 400f,
                visibilityThreshold = IntOffset.VisibilityThreshold,
              ),
          ),
        exit =
          slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(180, easing = FastOutSlowInEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        FreeCanvasRemovePageConfirmDialog(
          pageNumber = targetPageIdx + 1,
          isPdfCanvas = isViewingPdf,
          disableBlur = disableBlur,
          backdrop = topModalBackdrop,
          onDismiss = onDismissRemovePage,
          onConfirmDelete = {
            val removed = repository.removePageAt(targetPageIdx)
            onDismissRemovePage()
            if (removed) {
              repository.showHudMessage(
                context.getString(R.string.quick_actions_page_removed_toast)
              )
            }
          },
        )
      }
    }
  }

  // File Saved / Export Share modal blurs all stacked menus underneath (Save Info, Save/Load, Settings)
  if (shareModalActive) {
    val activeShare = pendingShareResult ?: lastShareResult
    if (activeShare != null) {
      AnimatedVisibility(
        visibleState = shareVisibleState,
        enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
      ) {
        val backVal = shareBackProgressValue.coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Color.Black.copy(alpha = (0.40f * (1f - 0.72f * backVal)).coerceIn(0f, 0.40f))
              )
              .pointerInput(Unit) {
                detectTapGestures { onDismissShare() }
              }
        )
      }

      AnimatedVisibility(
        visibleState = shareVisibleState,
        enter =
          slideInVertically(
            initialOffsetY = { it },
            animationSpec =
              spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 400f,
                visibilityThreshold = IntOffset.VisibilityThreshold,
              ),
          ),
        exit =
          slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(180, easing = FastOutSlowInEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        FreeCanvasExportShareDialog(
          fileName = activeShare.displayName ?: "Canvas.$DCF_FILE_EXTENSION",
          destinationDisplay =
            activeShare.destinationDisplay ?: DEFAULT_EXPORT_LOCATION_DISPLAY,
          isImage = activeShare.isImage,
          isPdf = activeShare.mimeType == "application/pdf",
          disableBlur = disableBlur,
          backdrop = topModalBackdrop,
          backProgress = shareBackProgressValue.coerceIn(0f, 1f),
          onDismiss = onDismissShare,
          onShare = {
            val uri = activeShare.fileUri
            if (uri != null) {
              val sendIntent =
                Intent(Intent.ACTION_SEND).apply {
                  type = activeShare.mimeType
                  putExtra(Intent.EXTRA_STREAM, uri)
                  putExtra(Intent.EXTRA_SUBJECT, activeShare.displayName)
                  clipData = ClipData.newRawUri(activeShare.displayName, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
              val chooserTitle =
                when {
                  activeShare.isImage ->
                    context.getString(R.string.free_canvas_share_image_chooser_title)
                  activeShare.mimeType == "application/pdf" ->
                    context.getString(R.string.free_canvas_share_pdf_chooser_title)
                  else ->
                    context.getString(R.string.free_canvas_share_chooser_title)
                }
              val chooser = Intent.createChooser(sendIntent, chooserTitle)
              runCatching { context.startActivity(chooser) }
            }
            onDismissShare()
          },
        )
      }
    }
  }

  if (pdfExportConfirmModalActive) {
    val activePayload = pendingPdfExportConfirm ?: lastPdfExportConfirm
    if (activePayload != null) {
      AnimatedVisibility(
        visibleState = pdfExportConfirmVisibleState,
        enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
      ) {
        val backVal = pdfExportConfirmBackProgressValue.coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Color.Black.copy(alpha = (0.40f * (1f - 0.72f * backVal)).coerceIn(0f, 0.40f))
              )
              .pointerInput(Unit) {
                detectTapGestures { onDismissPdfExportConfirm() }
              }
        )
      }

      AnimatedVisibility(
        visibleState = pdfExportConfirmVisibleState,
        enter =
          slideInVertically(
            initialOffsetY = { it },
            animationSpec =
              spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 400f,
                visibilityThreshold = IntOffset.VisibilityThreshold,
              ),
          ),
        exit =
          slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(180, easing = FastOutSlowInEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        FreeCanvasPdfExportConfirmDialog(
          slotName = activePayload.first.name,
          disableBlur = disableBlur,
          backdrop = topModalBackdrop,
          backProgress = pdfExportConfirmBackProgressValue.coerceIn(0f, 1f),
          onDismiss = onDismissPdfExportConfirm,
          onConfirmExport = {
            val payload = pendingPdfExportConfirm ?: lastPdfExportConfirm
            onDismissPdfExportConfirm()
            if (payload != null) {
              onLaunchExportPdf(payload.first, payload.second)
            }
          },
        )
      }
    }
  }

  // Hosted outside topModalBackdrop so liveBackdropBlur never creates a RenderNode recording cycle
  // and properly blurs FreeCanvasSettingsModal / FreeCanvasPlacedTextModal underneath.
  if (handwritingModelDialogActive) {
    val renderedDownloadState =
      if (handwritingModelDownloadState !is HandwritingModelDownloadState.Idle) {
        handwritingModelDownloadState
      } else {
        lastHandwritingModelDialogState
      }
    FreeCanvasHandwritingModelDownloadDialog(
      state = renderedDownloadState,
      visibleState = handwritingModelDialogVisibleState,
      disableBlur = disableBlur,
      backdrop = topModalBackdrop,
      onToggleLanguageSelection = onToggleHandwritingDownloadLanguage,
      onStartDownload = onStartHandwritingModelDownload,
      onRetryDownload = {
        val targetId = pendingHandwriteTextId
        if (renderedDownloadState is HandwritingModelDownloadState.Failed &&
          targetId != null &&
          !hasCheckedHandwritingModels
        ) {
          onLaunchHandwritingForText(targetId, pendingHandwriteShowToast)
        } else {
          onStartHandwritingModelDownload()
        }
      },
      onDone = onCompleteHandwritingDownload,
      onCancel = onDismissHandwritingModelDialog,
    )
  }

  if (deleteHandwritingModelDialogActive) {
    val deletingLang = pendingDeleteHandwritingLanguage ?: lastDeleteHandwritingLanguage
    FreeCanvasHandwritingModelDeleteDialog(
      visibleState = deleteHandwritingModelVisibleState,
      disableBlur = disableBlur,
      backdrop = topModalBackdrop,
      language = deletingLang,
      onConfirmDelete = {
        val langToDelete = deletingLang
        onClearPendingDeleteHandwritingLanguage()
        HandwritingModelDownloadController.deleteModel(context, langToDelete) { deleted ->
          if (deleted) {
            onHandwritingLanguageDeleted(langToDelete)
            val langName =
              context.getString(
                if (langToDelete == HandwritingLanguage.PERSIAN) R.string.handwriting_lang_persian
                else R.string.handwriting_lang_english
              )
            repository.showHudMessage(
              context.getString(R.string.handwriting_model_deleted_named_toast, langName)
            )
          }
        }
      },
      onCancel = onClearPendingDeleteHandwritingLanguage,
    )
  }
}

@Composable
private fun FreeCanvasWorkspaceSettingsAndItemModals(
  settingsModalActive: Boolean,
  showSettingsModal: Boolean,
  settingsVisibleState: MutableTransitionState<Boolean>,
  placedTextModalActive: Boolean,
  editingPlacedTextId: Long?,
  activePlacedTextItem: FreeCanvasTextItem?,
  placedTextVisibleState: MutableTransitionState<Boolean>,
  imageSettingsModalActive: Boolean,
  editingImageId: Long?,
  activeImageItem: FreeCanvasImageItem?,
  imageSettingsVisibleState: MutableTransitionState<Boolean>,
  imageBitmapProvider: (String) -> android.graphics.Bitmap?,
  uiState: FreeCanvasUiState,
  disableBlur: Boolean,
  settingsBackdrop: BackdropCaptureState?,
  isChildModalOpen: Boolean,
  repository: FreeCanvasRepository,
  onDismissSettings: () -> Unit,
  onSetEditingPaletteTarget: (PaletteEditTarget?) -> Unit,
  onShowAdaptiveTextColorInfo: () -> Unit,
  onImportFontsClick: () -> Unit,
  onRequestDeleteImportedFont: (ImportedFontFamily) -> Unit,
  onBrowseExportLocation: () -> Unit,
  onOpenGestureConfigurator: () -> Unit,
  onDismissPlacedText: () -> Unit,
  onStartHandwriteFromPlacedText: (Long) -> Unit,
  onDismissImageSettings: () -> Unit,
  onClearEditingImageId: () -> Unit,
  downloadedHandwritingLanguages: Set<HandwritingLanguage>,
  onRequestDownloadHandwritingModel: (HandwritingLanguage) -> Unit,
  onRequestDeleteHandwritingModel: (HandwritingLanguage) -> Unit,
  onToggleMathFunctionsDetection: (Boolean) -> Unit,
) {
  if (settingsModalActive) {
    FreeCanvasSettingsModal(
      visible = showSettingsModal,
      visibleState = settingsVisibleState,
      uiState = uiState,
      disableBlur = disableBlur,
      canvasBackdrop = settingsBackdrop,
      isChildModalOpen = isChildModalOpen,
      onDismiss = onDismissSettings,
      onSelectCanvasBackground = repository::selectPresetBackgroundColor,
      onOpenCustomBackgroundPicker = {
        val themeDefault =
          if (uiState.isDarkTheme) FreeCanvasBackgroundPresets.defaultDarkColor
          else FreeCanvasBackgroundPresets.defaultLightColor
        onSetEditingPaletteTarget(
          PaletteEditTarget.CanvasBackground(
            initialColor = uiState.canvasBackgroundColor,
            defaultColor = themeDefault,
          )
        )
      },
      onSelectPageDecoration = repository::setPageDecoration,
      onSelectPageDecorationType = repository::setPageDecorationType,
      onSelectPagePreset = repository::setPagePreset,
      onTogglePageRotated = repository::setPageRotated,
      onSelectSeamlessPages = repository::setSeamlessPages,
      onToggleAutoAddPages = repository::setAutoAddPagesEnabled,
      onToggleAutoRemoveEmptyPages = repository::setAutoRemoveEmptyPagesEnabled,
      onToggleViewpointChangeMarker = repository::setViewpointChangeMarkerEnabled,
      onSelectDirection = repository::setOverlayDirection,
      onToggleHorizontalLtr = repository::setHorizontalLeftToRight,
      onSelectSize = repository::setOverlaySize,
      onSelectTransparency = repository::setOverlayTransparency,
      onToggleDoubleClickToCollapse = repository::setDoubleClickToCollapseEnabled,
      onToggleAutoCollapseOverlay = repository::setAutoCollapseOverlayEnabled,
      onBrushSizeChange = repository::setAppBrushThickness,
      onClickBrushPaletteSlot = { slotIndex ->
        onSetEditingPaletteTarget(PaletteEditTarget.Brush(slotIndex))
      },
      onLongPressBrushPaletteSlot = { slotIndex ->
        uiState.paletteColors.getOrNull(slotIndex)?.let(repository::selectColor)
      },
      onHighlightSizeChange = repository::setAppHighlightThickness,
      onHighlightOpacityChange = repository::setAppHighlightOpacity,
      onClickHighlightPaletteSlot = { slotIndex ->
        onSetEditingPaletteTarget(PaletteEditTarget.Highlight(slotIndex))
      },
      onLongPressHighlightPaletteSlot = { slotIndex ->
        uiState.highlightPaletteColors.getOrNull(slotIndex)?.let(repository::selectHighlightColor)
      },
      onTextFontSizeChange = repository::setTextFontSize,
      onClickTextPaletteSlot = { slotIndex ->
        if (slotIndex == 0) {
          onShowAdaptiveTextColorInfo()
        } else {
          onSetEditingPaletteTarget(
            PaletteEditTarget.TextPalette(
              slotIndex = slotIndex,
              autoContrastColor =
                FreeCanvasTextPalette.resolveContrastAutoColor(uiState.canvasBackgroundColor),
            )
          )
        }
      },
      onLongPressTextPaletteSlot = repository::setTextColorIndex,
      onSelectCheckboxCheckedLineStyle = repository::setCheckboxCheckedLineStyle,
      onSelectTextFont = repository::setDefaultFontSelection,
      onImportFontClick = onImportFontsClick,
      onRequestDeleteImportedFont = onRequestDeleteImportedFont,
      downloadedHandwritingLanguages = downloadedHandwritingLanguages,
      onRequestDownloadHandwritingModel = onRequestDownloadHandwritingModel,
      onRequestDeleteHandwritingModel = onRequestDeleteHandwritingModel,
      onEraserSizeChange = repository::setAppEraserThickness,
      onToggleStrokeEraser = repository::setStrokeEraserEnabled,
      onToggleMathFunctionsDetection = onToggleMathFunctionsDetection,
      onToggleRelativeSizeScaling = repository::setRelativeSizeScaling,
      onBrowseExportLocation = onBrowseExportLocation,
      onResetExportLocation = { repository.setExportLocation(null, null) },
      onToggleAutoSave = repository::setAutoSaveEnabled,
      onToggleAutoSaveManualSavesOnly = repository::setAutoSaveManualSavesOnly,
      onToggleSaveViewpointLocation = repository::setSaveViewpointLocationEnabled,
      onTogglePreserveCanvasBackground = repository::setPreserveCanvasBackground,
      onOpenGestureConfigurator = onOpenGestureConfigurator,
      onToggleShapeAutoCorrection = repository::setShapeAutoCorrectionEnabled,
      onToggleAlignToEightAxis = repository::setAlignToEightAxisEnabled,
    )
  }

  if (placedTextModalActive) {
    FreeCanvasPlacedTextModal(
      visible = editingPlacedTextId != null && activePlacedTextItem != null,
      visibleState = placedTextVisibleState,
      item = activePlacedTextItem,
      textPaletteColors = uiState.textPaletteColors,
      canvasBackgroundColor = uiState.canvasBackgroundColor,
      pageDecoration = uiState.pageDecoration,
      pageDecorationType = uiState.pageDecorationType,
      importedFonts = uiState.importedFonts,
      defaultTextFont = uiState.defaultTextFont,
      defaultCustomFontId = uiState.defaultCustomFontId,
      checkboxCheckedLineStyle = uiState.checkboxCheckedLineStyle,
      disableBlur = disableBlur,
      canvasBackdrop = settingsBackdrop,
      onDismiss = onDismissPlacedText,
      onFontSizeSliderStart = repository::beginPlacedTextSliderEdit,
      onFontSizeChange = repository::updatePlacedTextFontSize,
      onFontSizeSliderEnd = repository::commitPlacedTextSliderEdit,
      onSelectFont = repository::updatePlacedTextFontSelection,
      onToggleBold = repository::togglePlacedTextBold,
      onToggleItalic = repository::togglePlacedTextItalic,
      onToggleUnderline = repository::togglePlacedTextUnderline,
      onToggleStrikethrough = repository::togglePlacedTextStrikethrough,
      onToggleCheckboxEveryLine = repository::togglePlacedTextCheckboxEveryLine,
      onUnavailableStyleClick = repository::showHudMessage,
      onSelectPaletteColor = repository::updatePlacedTextPaletteColor,
      onOpenCustomColorPicker = { item ->
        onSetEditingPaletteTarget(
          PaletteEditTarget.PlacedTextCustom(
            textId = item.id,
            initialColor =
              item.resolvedColor(uiState.canvasBackgroundColor, uiState.textPaletteColors),
            defaultColor =
              FreeCanvasTextPalette.resolveContrastAutoColor(uiState.canvasBackgroundColor),
          )
        )
      },
      onStartHandwrite = onStartHandwriteFromPlacedText,
      onDeleteText = repository::deletePlacedTextItem,
    )
  }

  if (imageSettingsModalActive) {
    FreeCanvasImageSettingsModal(
      visible = editingImageId != null && activeImageItem != null,
      visibleState = imageSettingsVisibleState,
      item = activeImageItem,
      disableBlur = disableBlur,
      canvasBackdrop = settingsBackdrop,
      bitmapProvider = imageBitmapProvider,
      onDismiss = onDismissImageSettings,
      onCropChangeStart = repository::beginImageCropChange,
      onCropChange = repository::updateImageCrop,
      onCropChangeEnd = repository::endImageCropChange,
      onRoundedCornersChange = repository::setImageRoundedCorners,
      onResetCrop = repository::resetImageCrop,
      onDeleteImage = { id ->
        onClearEditingImageId()
        repository.deleteImage(id)
      },
    )
  }
}

@Composable
private fun FreeCanvasWorkspaceSaveModalHost(
  saveModalActive: Boolean,
  showSaveModal: Boolean,
  saveVisibleState: MutableTransitionState<Boolean>,
  uiState: FreeCanvasUiState,
  activeImportKind: FreeCanvasImportKind,
  disableBlur: Boolean,
  settingsBackdrop: BackdropCaptureState?,
  context: android.content.Context,
  repository: FreeCanvasRepository,
  onDismissSaveModal: () -> Unit,
  onLaunchExportImage: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit,
  onLaunchExportPdf: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit,
  onLaunchExportFile: (FreeCanvasSaveSlot, FreeCanvasUiState) -> Unit,
  onRequestPdfExportConfirm: (Pair<FreeCanvasSaveSlot, FreeCanvasUiState>) -> Unit,
  onImportPdfClick: () -> Unit,
  onImportDcfClick: () -> Unit,
  onOpenPdfSlotAsViewOnly: (Long) -> Unit,
) {
  if (!saveModalActive) return
  FreeCanvasSaveModal(
    visible = showSaveModal,
    visibleState = saveVisibleState,
    uiState = uiState,
    activeImportKind = activeImportKind,
    disableBlur = disableBlur,
    canvasBackdrop = settingsBackdrop,
    onDismiss = { if (activeImportKind == FreeCanvasImportKind.NONE) onDismissSaveModal() },
    onSaveToSlot = { slotIndex, customName ->
      val saved = repository.saveToSlot(slotIndex, customName)
      onDismissSaveModal()
      val slotLabel =
        saved?.name
          ?: customName
          ?: context.getString(R.string.free_canvas_slot_default_name, slotIndex + 1)
      repository.showHudMessage(
        context.getString(R.string.free_canvas_saved_toast, slotLabel)
      )
    },
    onSaveActiveSlot = { slotIndex ->
      repository.saveToSlot(slotIndex, null)
      onDismissSaveModal()
      repository.showHudMessage(context.getString(R.string.free_canvas_saved_active_toast))
    },
    onLoadSlot = { slotIndex ->
      val loaded = repository.loadFromSlot(slotIndex)
      onDismissSaveModal()
      val slotLabel =
        loaded?.name
          ?: context.getString(R.string.free_canvas_slot_default_name, slotIndex + 1)
      repository.showHudMessage(
        context.getString(R.string.free_canvas_loaded_toast, slotLabel)
      )
    },
    onSaveChangesAndLoadSlot = { targetSlotId ->
      val loaded = repository.saveCurrentCanvasAndLoadSlot(targetSlotId)
      onDismissSaveModal()
      if (loaded != null) {
        repository.showHudMessage(
          context.getString(R.string.free_canvas_loaded_toast, loaded.name)
        )
      }
    },
    onExportSlotAsImage = { slotIndex ->
      val prepared = repository.prepareSlotSnapshotForExport(slotIndex)
      val slot = prepared?.first
      val stateSnapshot = prepared?.second ?: uiState
      onDismissSaveModal()
      if (slot != null) {
        onLaunchExportImage(slot, stateSnapshot)
      }
    },
    onExportSlotAsPdf = { slotIndex ->
      val prepared = repository.prepareSlotSnapshotForExport(slotIndex)
      val slot = prepared?.first
      val stateSnapshot = prepared?.second ?: uiState
      onDismissSaveModal()
      if (slot != null) {
        if (slot.isPdfDocument) {
          onRequestPdfExportConfirm(slot to stateSnapshot)
        } else {
          onLaunchExportPdf(slot, stateSnapshot)
        }
      }
    },
    onExportSlotAsFile = { slotIndex ->
      val prepared = repository.prepareSlotSnapshotForExport(slotIndex)
      val slot = prepared?.first
      val stateSnapshot = prepared?.second ?: uiState
      onDismissSaveModal()
      if (slot != null) {
        onLaunchExportFile(slot, stateSnapshot)
      }
    },
    onNewInfiniteCanvas = {
      repository.createNewInfiniteCanvasSlot()
      onDismissSaveModal()
    },
    onNewPagedCanvas = {
      repository.createNewPagedCanvasSlot()
      onDismissSaveModal()
    },
    onResetDiscardChanges = {
      repository.resetToEmptyCanvas()
      onDismissSaveModal()
    },
    onResetSaveAndDiscard = {
      val saved = repository.saveChangesAndResetToEmptyCanvas()
      onDismissSaveModal()
      if (saved) {
        repository.showHudMessage(context.getString(R.string.free_canvas_saved_active_toast))
      }
    },
    onImportPdfClick = onImportPdfClick,
    onImportDcfClick = onImportDcfClick,
    onDeleteSlot = { slotIndex ->
      val deleted = repository.deleteSaveSlot(slotIndex)
      val slotLabel =
        deleted?.name
          ?: context.getString(R.string.free_canvas_slot_default_name, slotIndex + 1)
      repository.showHudMessage(
        context.getString(R.string.free_canvas_deleted_toast, slotLabel)
      )
    },
    onRenameSlot = repository::renameSaveSlot,
    onOpenPdfSlotAsViewOnly = onOpenPdfSlotAsViewOnly,
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreeCanvasTopBar(
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  isLandscape: Boolean,
  titleText: String,
  isPdfViewMode: Boolean = false,
  showPdfViewImportButton: Boolean = true,
  isTitleClickable: Boolean = false,
  isTitleLongClickable: Boolean = isTitleClickable,
  interactionEnabled: Boolean = true,
  onTitleClick: () -> Unit = {},
  onTitleLongClick: () -> Unit = {},
  onTitleAnchorPositioned: (Rect) -> Unit = {},
  scrollOffsetProvider: () -> Int,
  onSaveClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onImportPdfViewClick: () -> Unit = {},
  onCloseClick: () -> Unit,
  onSizeMeasured: (IntSize) -> Unit,
) {
  val topBarView = LocalView.current
  val blurEnabled = !disableBlur && backdrop != null
  val barShape =
    if (isLandscape) AbsoluteRoundedCornerShape(topRight = 24.dp, bottomRight = 24.dp)
    else RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val barTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )

  val saveInteraction = remember { MutableInteractionSource() }
  val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.90f)
  val settingsInteraction = remember { MutableInteractionSource() }
  val settingsTactile = rememberTactileMotion(settingsInteraction, pressedScale = 0.90f)
  val importInteraction = remember { MutableInteractionSource() }
  val importTactile = rememberTactileMotion(importInteraction, pressedScale = 0.90f)
  val closeInteraction = remember { MutableInteractionSource() }
  val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.94f)

  val saveDesc = stringResource(R.string.cd_canvas_save)
  val settingsDesc = stringResource(R.string.cd_canvas_settings)
  val importDesc = stringResource(R.string.free_canvas_pdf_view_import_cd)
  val saveInfoCd = stringResource(R.string.free_canvas_save_info_cd)
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
  val animScope = rememberCoroutineScope()
  var saveIconAnimKey by remember { mutableIntStateOf(0) }
  val settingsGearRot = remember { Animatable(0f) }
  val titleInteraction = remember { MutableInteractionSource() }
  val isTitlePressed by titleInteraction.collectIsPressedAsState()
  val titleTactile = rememberTactileMotion(titleInteraction, pressedScale = 0.94f)
  var titleFlashHold by remember { mutableStateOf(false) }
  val showTitleHighlight =
    isTitleClickable && interactionEnabled && (isTitlePressed || titleFlashHold)
  val titleHighlightAlpha by
    animateFloatAsState(
      targetValue = if (showTitleHighlight) 1f else 0f,
      animationSpec =
        tween(
          durationMillis = if (showTitleHighlight) 110 else 240,
          easing = FastOutSlowInEasing,
        ),
      label = "freeCanvasTopBarTitleHighlightAlpha",
    )
  val titleBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f * titleHighlightAlpha)
  val titleLabelColor =
    lerp(
      MaterialTheme.colorScheme.onSurface,
      MaterialTheme.colorScheme.onSecondaryContainer,
      titleHighlightAlpha,
    )

  if (isLandscape) {
    val closeDesc = stringResource(R.string.cd_canvas_close)
    Surface(
      shape = barShape,
      color = Color.Transparent,
      border = null,
      tonalElevation = if (blurEnabled) 0.dp else 6.dp,
      shadowElevation = if (blurEnabled) 0.dp else 6.dp,
      modifier =
        Modifier.fillMaxHeight()
          .width(92.dp)
          .onSizeChanged(onSizeMeasured)
          .testTag("free_canvas_top_bar"),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .liveBackdropBlur(
              backdrop = backdrop,
              enabled = blurEnabled,
              shape = barShape,
              scrollOffsetProvider = scrollOffsetProvider,
              isDockedScrollChrome = true,
              alwaysLive = true,
            )
            .background(barTint)
            .endCurvedSideBarBorder(
              color = borderColor,
              cornerRadius = 24.dp,
              strokeWidth = 1.dp,
            )
            .displayCutoutPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 14.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.onGloballyPositioned { coords ->
                onTitleAnchorPositioned(coords.boundsInRoot())
              }
                .then(if (isTitleClickable) Modifier.tactileScale(titleTactile) else Modifier)
                .clip(RoundedCornerShape(14.dp))
                .background(titleBg)
                .combinedClickable(
                  enabled = interactionEnabled,
                  interactionSource = titleInteraction,
                  indication = null,
                  role = Role.Button,
                  onClick = {
                    if (isTitleClickable) {
                      titleTactile.triggerClickBounce()
                      animScope.launch {
                        titleFlashHold = true
                        delay(140L)
                        titleFlashHold = false
                      }
                      onTitleClick()
                    }
                  },
                  onLongClick = {
                    if (isTitleLongClickable) {
                      titleTactile.triggerClickBounce()
                      animScope.launch {
                        titleFlashHold = true
                        delay(140L)
                        titleFlashHold = false
                      }
                      topBarView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                      onTitleLongClick()
                    }
                  },
                )
                .then(
                  if (isTitleLongClickable) {
                    Modifier.semantics { contentDescription = saveInfoCd }
                      .testTag("free_canvas_topbar_save_info_button")
                  } else {
                    Modifier.testTag("free_canvas_topbar_title_area")
                  }
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.size(38.dp),
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
            AnimatedContent(
              targetState = titleText,
              transitionSpec = {
                (fadeIn(tween(durationMillis = 160, easing = LinearOutSlowInEasing)) togetherWith
                  fadeOut(tween(durationMillis = 120, easing = FastOutSlowInEasing)))
                  .using(SizeTransform(clip = false))
              },
              label = "freeCanvasTopBarTitleFadeLandscape",
            ) { animatedTitle ->
              Text(
                text = animatedTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = titleLabelColor,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("free_canvas_top_bar_title"),
              )
            }
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (isPdfViewMode) {
              if (showPdfViewImportButton) {
                FilledTonalIconButton(
                  onClick = {
                    importTactile.triggerClickBounce()
                    onImportPdfViewClick()
                  },
                  enabled = interactionEnabled,
                  interactionSource = importInteraction,
                  colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                      disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                      disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                  modifier =
                    Modifier.size(48.dp)
                      .tactileScale(importTactile)
                      .semantics { contentDescription = importDesc }
                      .testTag("free_canvas_pdf_view_import_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            } else {
              FilledTonalIconButton(
                onClick = {
                  saveTactile.triggerClickBounce()
                  saveIconAnimKey++
                  onSaveClick()
                },
                enabled = interactionEnabled,
                interactionSource = saveInteraction,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                modifier =
                  Modifier.size(48.dp)
                    .tactileScale(saveTactile)
                    .semantics { contentDescription = saveDesc }
                    .testTag("free_canvas_save_button"),
              ) {
                AnimatedSaveLoadIcon(
                  triggerKey = saveIconAnimKey,
                  modifier = Modifier.size(20.dp),
                )
              }

              FilledTonalIconButton(
                onClick = {
                  settingsTactile.triggerClickBounce()
                  animScope.launch {
                    settingsGearRot.snapTo(0f)
                    settingsGearRot.animateTo(360f, tween(200, easing = FastOutSlowInEasing))
                  }
                  onSettingsClick()
                },
                enabled = interactionEnabled,
                interactionSource = settingsInteraction,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                modifier =
                  Modifier.size(48.dp)
                    .tactileScale(settingsTactile)
                    .semantics { contentDescription = settingsDesc }
                    .testTag("free_canvas_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = null,
                  modifier =
                    Modifier.size(20.dp).graphicsLayer { rotationZ = settingsGearRot.value },
                )
              }
            }

            FilledTonalIconButton(
              onClick = {
                closeTactile.triggerClickBounce()
                onCloseClick()
              },
              enabled = interactionEnabled,
              interactionSource = closeInteraction,
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                  disabledContainerColor = MaterialTheme.colorScheme.secondary,
                  disabledContentColor = MaterialTheme.colorScheme.onSecondary,
                ),
              modifier =
                Modifier.size(48.dp)
                  .tactileScale(closeTactile)
                  .semantics { contentDescription = closeDesc }
                  .testTag("free_canvas_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
    return
  }

  val currentStatusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  var stablePortraitStatusTopDp by remember { mutableStateOf(currentStatusTopDp) }
  if (currentStatusTopDp > 0.dp) {
    stablePortraitStatusTopDp = currentStatusTopDp
  }
  val resolvedPortraitStatusTopDp = maxOf(currentStatusTopDp, stablePortraitStatusTopDp)

  Surface(
    shape = barShape,
    color = Color.Transparent,
    border = null,
    tonalElevation = if (blurEnabled) 0.dp else 6.dp,
    shadowElevation = if (blurEnabled) 0.dp else 6.dp,
    modifier =
      Modifier.fillMaxWidth()
        .onSizeChanged(onSizeMeasured)
        .testTag("free_canvas_top_bar"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = barShape,
            scrollOffsetProvider = scrollOffsetProvider,
            isDockedScrollChrome = true,
            alwaysLive = true,
          )
          .background(barTint)
          .bottomCurvedTopBarBorder(
            color = borderColor,
            cornerRadius = 24.dp,
            strokeWidth = 1.dp,
          )
          .padding(top = resolvedPortraitStatusTopDp)
          .padding(horizontal = 12.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier =
            Modifier.weight(1f)
              .padding(end = 8.dp)
              .onGloballyPositioned { coords ->
                onTitleAnchorPositioned(coords.boundsInRoot())
              }
              .then(if (isTitleClickable) Modifier.tactileScale(titleTactile) else Modifier)
              .clip(RoundedCornerShape(14.dp))
              .background(titleBg)
              .heightIn(min = 48.dp)
              .combinedClickable(
                enabled = interactionEnabled,
                interactionSource = titleInteraction,
                indication = null,
                role = Role.Button,
                onClick = {
                  if (isTitleClickable) {
                    titleTactile.triggerClickBounce()
                    animScope.launch {
                      titleFlashHold = true
                      delay(140L)
                      titleFlashHold = false
                    }
                    onTitleClick()
                  }
                },
                onLongClick = {
                  if (isTitleLongClickable) {
                    titleTactile.triggerClickBounce()
                    animScope.launch {
                      titleFlashHold = true
                      delay(140L)
                      titleFlashHold = false
                    }
                    topBarView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onTitleLongClick()
                  }
                },
              )
              .then(
                if (isTitleLongClickable) {
                  Modifier.semantics { contentDescription = saveInfoCd }
                    .testTag("free_canvas_topbar_save_info_button")
                } else {
                  Modifier.testTag("free_canvas_topbar_title_area")
                }
              )
              .padding(horizontal = 4.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Icon(
              painter = painterResource(id = R.drawable.ic_launcher_monochrome),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.fillMaxSize().padding(2.dp),
            )
          }
          AnimatedContent(
            targetState = titleText,
            transitionSpec = {
              (fadeIn(tween(durationMillis = 160, easing = LinearOutSlowInEasing)) togetherWith
                fadeOut(tween(durationMillis = 120, easing = FastOutSlowInEasing)))
                .using(SizeTransform(clip = false))
            },
            label = "freeCanvasTopBarTitleFadePortrait",
          ) { animatedTitle ->
            Text(
              text = animatedTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = titleLabelColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("free_canvas_top_bar_title"),
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isPdfViewMode) {
            if (showPdfViewImportButton) {
              FilledTonalIconButton(
                onClick = {
                  importTactile.triggerClickBounce()
                  onImportPdfViewClick()
                },
                enabled = interactionEnabled,
                interactionSource = importInteraction,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                modifier =
                  Modifier.size(48.dp)
                    .tactileScale(importTactile)
                    .semantics { contentDescription = importDesc }
                    .testTag("free_canvas_pdf_view_import_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.UploadFile,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          } else {
            FilledTonalIconButton(
              onClick = {
                saveTactile.triggerClickBounce()
                saveIconAnimKey++
                onSaveClick()
              },
              enabled = interactionEnabled,
              interactionSource = saveInteraction,
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
              modifier =
                Modifier.size(48.dp)
                  .tactileScale(saveTactile)
                  .semantics { contentDescription = saveDesc }
                  .testTag("free_canvas_save_button"),
            ) {
              AnimatedSaveLoadIcon(
                triggerKey = saveIconAnimKey,
                modifier = Modifier.size(20.dp),
              )
            }

            FilledTonalIconButton(
              onClick = {
                settingsTactile.triggerClickBounce()
                animScope.launch {
                  settingsGearRot.snapTo(0f)
                  settingsGearRot.animateTo(360f, tween(200, easing = FastOutSlowInEasing))
                }
                onSettingsClick()
              },
              enabled = interactionEnabled,
              interactionSource = settingsInteraction,
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
              modifier =
                Modifier.size(48.dp)
                  .tactileScale(settingsTactile)
                  .semantics { contentDescription = settingsDesc }
                  .testTag("free_canvas_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                modifier =
                  Modifier.size(20.dp).graphicsLayer { rotationZ = settingsGearRot.value },
              )
            }
          }

          Button(
            onClick = {
              closeTactile.triggerClickBounce()
              onCloseClick()
            },
            enabled = interactionEnabled,
            interactionSource = closeInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                disabledContainerColor = MaterialTheme.colorScheme.secondary,
                disabledContentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier =
              Modifier.heightIn(min = 48.dp)
                .tactileScale(closeTactile)
                .testTag("free_canvas_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_close),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FreeCanvasEraserCursorOverlay(
  eraserCursorCanvasFlow: StateFlow<Offset?>,
  panOffset: Offset,
  zoom: Float,
  eraserWorldThicknessPx: Float,
) {
  val cursorCanvasState = eraserCursorCanvasFlow.collectAsStateWithLifecycle()
  Canvas(modifier = Modifier.fillMaxSize().testTag("free_canvas_eraser_cursor_overlay")) {
    val canvasPos = cursorCanvasState.value ?: return@Canvas
    val viewportPos = Offset(canvasPos.x * zoom + panOffset.x, canvasPos.y * zoom + panOffset.y)
    val radius = ((eraserWorldThicknessPx * zoom) / 2f).coerceAtLeast(3f)
    drawCircle(
      color = Color.White.copy(alpha = 0.28f),
      radius = radius,
      center = viewportPos,
    )
    drawCircle(
      color = Color.Black.copy(alpha = 0.42f),
      radius = radius + 0.6.dp.toPx(),
      center = viewportPos,
      style = Stroke(width = 1.2.dp.toPx()),
    )
    drawCircle(
      color = Color.White.copy(alpha = 0.88f),
      radius = radius,
      center = viewportPos,
      style = Stroke(width = 1.2.dp.toPx()),
    )
  }
}

