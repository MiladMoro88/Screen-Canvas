package com.sc.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingUiState
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.PredictiveBackImeDismissHandler
import com.sc.ui.components.gesturePopupBackgroundAlpha
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberIsImeVisible
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SearchMorphOpenEasing = CubicBezierEasing(0.18f, 0.92f, 0.28f, 1f)
private val SearchMorphCloseEasing = CubicBezierEasing(0.32f, 0f, 0.85f, 0.12f)
private const val SEARCH_OPEN_MS = 320
private const val SEARCH_CLOSE_MS = 250

internal data class SearchPopupMorphFrame(
  val pillLeftPx: Float,
  val pillTopPx: Float,
  val pillWidthPx: Float,
  val pillHeightPx: Float,
  val popupLeftPx: Float,
  val popupTopPx: Float,
  val popupWidthPx: Float,
  val popupHeightPx: Float,
  val popupCornerDp: Float,
  val popupAlpha: Float,
  val resultsAlpha: Float,
  val scrimAlpha: Float,
)

internal fun computeSearchPopupMorphFrame(
  progress: Float,
  originRect: Rect,
  targetPillRect: Rect,
  targetPopupRect: Rect,
  pillCornerDp: Float = 26f,
  popupCornerDp: Float = 30f,
): SearchPopupMorphFrame {
  val t = progress.coerceIn(0f, 1f)
  val pillLeft = originRect.left + (targetPillRect.left - originRect.left) * t
  val pillTop = originRect.top + (targetPillRect.top - originRect.top) * t
  val pillWidth = originRect.width + (targetPillRect.width - originRect.width) * t
  val pillHeight = originRect.height + (targetPillRect.height - originRect.height) * t

  // Expand the popup outward from behind the pill smoothly while the pill travels upward
  val expandT = ((t - 0.06f) / 0.94f).coerceIn(0f, 1f)
  val popupLeft = pillLeft + (targetPopupRect.left - pillLeft) * expandT
  val popupTop = pillTop + (targetPopupRect.top - pillTop) * expandT
  val popupWidth = pillWidth + (targetPopupRect.width - pillWidth) * expandT
  val popupHeight = pillHeight + (targetPopupRect.height - pillHeight) * expandT
  val cornerDp = pillCornerDp + (popupCornerDp - pillCornerDp) * expandT
  val popupAlpha = if (t <= 0.004f) 0f else 1f
  // Results fade in after expansion starts and fade out first on close
  val resultsAlpha = ((t - 0.36f) / 0.44f).coerceIn(0f, 1f)
  val scrimAlpha = (0.42f * t).coerceIn(0f, 0.42f)

  return SearchPopupMorphFrame(
    pillLeftPx = pillLeft,
    pillTopPx = pillTop,
    pillWidthPx = pillWidth,
    pillHeightPx = pillHeight,
    popupLeftPx = popupLeft,
    popupTopPx = popupTop,
    popupWidthPx = popupWidth,
    popupHeightPx = popupHeight,
    popupCornerDp = cornerDp,
    popupAlpha = popupAlpha,
    resultsAlpha = resultsAlpha,
    scrimAlpha = scrimAlpha,
  )
}

@Composable
internal fun MainMenuSearchPopupOverlay(
  visible: Boolean,
  originBoundsInRoot: Rect?,
  query: String,
  onQueryChange: (String) -> Unit,
  onClearQuery: () -> Unit,
  uiState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  callbacks: MenuSettingsCallbacks,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onTransitioningChanged: (Boolean) -> Unit = {},
  onDismiss: () -> Unit,
  onFullyClosed: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val focusRequester = remember { FocusRequester() }
  val resultsScrollState = rememberScrollState()
  val blurEnabled = !disableBlur && screenBackdrop != null

  val morphProgress = remember { Animatable(0f) }
  var swipeDragPx by remember { mutableFloatStateOf(0f) }
  val swipeSettleAnim = remember { Animatable(0f) }
  var overlayPosInRoot by remember { mutableStateOf(Offset.Zero) }
  var isDismissing by remember { mutableStateOf(false) }

  val searchResults =
    rememberFilteredMainMenuSettings(
      query = query,
      uiState = uiState,
      freeCanvasState = freeCanvasState,
      callbacks = callbacks,
    )

  fun requestAnimatedDismiss(snapshotProgress: Float? = null) {
    if (isDismissing) return
    isDismissing = true
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
    if (snapshotProgress != null && snapshotProgress.isFinite()) {
      scope.launch {
        runCatching { morphProgress.snapTo(snapshotProgress.coerceIn(0f, 1f)) }
        swipeDragPx = 0f
        runCatching { swipeSettleAnim.snapTo(0f) }
        onDismiss()
      }
    } else {
      onDismiss()
    }
  }

  LaunchedEffect(visible) {
    if (visible) {
      isDismissing = false
      swipeDragPx = 0f
      swipeSettleAnim.snapTo(0f)
      onTransitioningChanged(true)
      val openJob =
        launch {
          morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = SEARCH_OPEN_MS, easing = SearchMorphOpenEasing),
          )
          onTransitioningChanged(false)
        }
      // Request focus & keyboard smoothly as the pill ascends
      delay(70L)
      runCatching { focusRequester.requestFocus() }
      keyboardController?.show()
      openJob.join()
    } else {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
      onTransitioningChanged(true)
      val combinedStart = morphProgress.value.coerceIn(0f, 1f)
      if (combinedStart > 0.001f) {
        morphProgress.animateTo(
          targetValue = 0f,
          animationSpec =
            tween(
              durationMillis = (SEARCH_CLOSE_MS * combinedStart).roundToInt().coerceAtLeast(110),
              easing = SearchMorphCloseEasing,
            ),
        )
      }
      swipeDragPx = 0f
      swipeSettleAnim.snapTo(0f)
      onTransitioningChanged(false)
      onFullyClosed()
    }
  }

  val isImeVisible = rememberIsImeVisible()
  val hasBackDispatcher = LocalOnBackPressedDispatcherOwner.current != null
  if (hasBackDispatcher) {
    PredictiveBackHandler(enabled = visible && !isImeVisible) { progress ->
      try {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onTransitioningChanged(true)
        progress.collect { backEvent ->
          val p = backEvent.progress.coerceIn(0f, 1f)
          morphProgress.snapTo((1f - p).coerceIn(0f, 1f))
          screenBackdrop?.invalidateConsumers()
        }
        isDismissing = true
        onDismiss()
      } catch (e: CancellationException) {
        scope.launch {
          morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = SearchMorphOpenEasing),
          )
          onTransitioningChanged(false)
        }
        throw e
      }
    }
    // Registered after popup-dismiss handler so LIFO priority guarantees IME slides down first
    // while the popup expands in real time to fill the freed viewport.
    PredictiveBackImeDismissHandler(enabled = visible)
  } else {
    BackHandler(enabled = visible && !isImeVisible) {
      requestAnimatedDismiss()
    }
    PredictiveBackImeDismissHandler(enabled = visible)
  }

  BoxWithConstraints(
    modifier =
      modifier.fillMaxSize()
        .onGloballyPositioned { coords -> overlayPosInRoot = coords.positionInRoot() }
        .testTag("settings_search_popup_overlay"),
  ) {
    val fullW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val fullH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
    val statusTopPx =
      with(density) {
        WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding().toPx()
      }
    val bottomInsetPx =
      with(density) {
        maxOf(
          WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
          WindowInsets.ime.asPaddingValues().calculateBottomPadding(),
        ).toPx()
      }
    val horizontalPopupPadPx = with(density) { 12.dp.toPx() }
    val innerPadPx = with(density) { 12.dp.toPx() }
    val topBarClearancePx = with(density) { 20.dp.toPx() }
    val bottomMarginPx = with(density) { 16.dp.toPx() }
    val maxPopupWidthPx = with(density) { 680.dp.toPx() }
    val popupW = (fullW - horizontalPopupPadPx * 2f).coerceAtMost(maxPopupWidthPx).coerceAtLeast(1f)
    val popupLeft = (fullW - popupW) * 0.5f
    val popupTop = statusTopPx + topBarClearancePx
    val dragOffsetPx = (swipeDragPx + swipeSettleAnim.value).coerceAtLeast(0f)
    val dragProgress = (dragOffsetPx / (fullH * 0.42f).coerceAtLeast(180f)).coerceIn(0f, 1f)
    val effectiveProgress = (morphProgress.value * (1f - dragProgress)).coerceIn(0f, 1f)

    val pillHeightPx = with(density) { 52.dp.toPx() }
    val handleBandPx = with(density) { 26.dp.toPx() }
    val minPopupBottom = popupTop + handleBandPx + pillHeightPx + with(density) { 12.dp.toPx() }
    val maxPopupBottom = (fullH - with(density) { 8.dp.toPx() }).coerceAtLeast(minPopupBottom)
    val popupBottom =
      (fullH - bottomInsetPx - bottomMarginPx).coerceIn(minPopupBottom, maxPopupBottom)
    val targetPopupRect =
      Rect(
        left = popupLeft,
        top = popupTop,
        right = (popupLeft + popupW).coerceAtLeast(popupLeft + 1f),
        bottom = popupBottom.coerceAtLeast(popupTop + 1f),
      )
    val targetPillRect =
      Rect(
        left = targetPopupRect.left + innerPadPx,
        top = targetPopupRect.top + handleBandPx,
        right = targetPopupRect.right - innerPadPx,
        bottom = targetPopupRect.top + handleBandPx + pillHeightPx,
      )
    val fallbackOrigin =
      Rect(
        left = targetPillRect.left,
        top = (fullH * 0.48f).coerceAtLeast(targetPillRect.top),
        right = targetPillRect.right,
        bottom = (fullH * 0.48f).coerceAtLeast(targetPillRect.top) + pillHeightPx,
      )
    val originRect =
      originBoundsInRoot?.let { b ->
        Rect(
          left = b.left - overlayPosInRoot.x,
          top = b.top - overlayPosInRoot.y,
          right = b.right - overlayPosInRoot.x,
          bottom = b.bottom - overlayPosInRoot.y,
        )
      } ?: fallbackOrigin

    val frame =
      computeSearchPopupMorphFrame(
        progress = effectiveProgress,
        originRect = originRect,
        targetPillRect = targetPillRect,
        targetPopupRect = targetPopupRect,
      )
    val dismissThresholdPx = with(density) { 104.dp.toPx() }

    val finishDrag: (Float) -> Unit = { velocityY ->
      if (isDismissing) {
        // Already dismissing; ignore duplicate drag-end / fling callback
      } else {
        val currentDrag = swipeDragPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        val safeVelY = if (velocityY.isFinite()) velocityY else 0f
        val flickDismiss = safeVelY > 750f && currentDrag >= dismissThresholdPx * 0.25f
        if (currentDrag >= dismissThresholdPx || dragProgress >= 0.24f || flickDismiss) {
          requestAnimatedDismiss(snapshotProgress = effectiveProgress)
        } else {
          scope.launch {
            runCatching { swipeSettleAnim.snapTo(currentDrag) }
            swipeDragPx = 0f
            runCatching {
              swipeSettleAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190, easing = SearchMorphOpenEasing),
              )
            }
          }
        }
      }
    }

    val nestedScrollConnection =
      remember(resultsScrollState) {
        object : NestedScrollConnection {
          override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (isDismissing) return Offset.Zero
            if (available.y.isFinite() && available.y < 0f && swipeDragPx > 0f) {
              val consumed = (-available.y).coerceAtMost(swipeDragPx)
              swipeDragPx = (swipeDragPx - consumed).coerceAtLeast(0f)
              return Offset(0f, -consumed)
            }
            return Offset.Zero
          }

          override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
          ): Offset {
            if (isDismissing) return Offset.Zero
            if (
              source == NestedScrollSource.UserInput &&
                available.y.isFinite() &&
                available.y > 0f &&
                resultsScrollState.value <= 0
            ) {
              swipeDragPx = (swipeDragPx + available.y).coerceAtLeast(0f)
              return Offset(0f, available.y)
            }
            return Offset.Zero
          }

          override suspend fun onPreFling(available: Velocity): Velocity {
            if (isDismissing) return Velocity.Zero
            if (swipeDragPx > 0f) {
              val safeVelY = if (available.y.isFinite()) available.y else 0f
              if (swipeDragPx >= dismissThresholdPx || safeVelY > 900f) {
                requestAnimatedDismiss(snapshotProgress = effectiveProgress)
              } else {
                finishDrag(safeVelY)
              }
              return available
            }
            return Velocity.Zero
          }
        }
      }

    // Dimmed backdrop scrim (matches GestureConfiguratorModal)
    if (frame.scrimAlpha > 0.004f) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = frame.scrimAlpha))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { requestAnimatedDismiss() },
            )
            .testTag("settings_search_popup_scrim"),
      )
    }

    // Expanding glassmorphic popup card behind the search pill
    val popupShape = RoundedCornerShape(frame.popupCornerDp.dp)
    val popupBgAlpha = gesturePopupBackgroundAlpha(disableBlur)
    val popupTint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = popupBgAlpha)

    val safePopupW = frame.popupWidthPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val safePopupH = frame.popupHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val safePopupLeft = frame.popupLeftPx.takeIf { it.isFinite() } ?: 0f
    val safePopupTop = frame.popupTopPx.takeIf { it.isFinite() } ?: 0f
    val keepSurfaceMounted =
      frame.popupAlpha > 0.004f || swipeDragPx > 0f || isDismissing || visible

    if (keepSurfaceMounted) {
      Surface(
        shape = popupShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
          BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f * frame.popupAlpha),
          ),
        tonalElevation = if (blurEnabled) 0.dp else 8.dp,
        shadowElevation = if (blurEnabled) 0.dp else 12.dp,
        modifier =
          Modifier.offset {
            IntOffset(safePopupLeft.roundToInt(), safePopupTop.roundToInt())
          }
            .size(
              width = with(density) { safePopupW.toDp() },
              height = with(density) { safePopupH.toDp() },
            )
            .graphicsLayer { alpha = frame.popupAlpha }
            .nestedScroll(nestedScrollConnection)
            .pointerInput(Unit) {
              val velocityTracker = VelocityTracker()
              detectVerticalDragGestures(
                onDragStart = { velocityTracker.resetTracking() },
                onVerticalDrag = { change, dragAmount ->
                  if (!isDismissing && dragAmount.isFinite() && (dragAmount > 0f || swipeDragPx > 0f)) {
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    swipeDragPx = (swipeDragPx + dragAmount).coerceAtLeast(0f)
                    change.consume()
                  }
                },
                onDragEnd = {
                  val vy = runCatching { velocityTracker.calculateVelocity().y }.getOrDefault(0f)
                  finishDrag(vy)
                },
                onDragCancel = { finishDrag(0f) },
              )
            }
            .testTag("settings_search_popup"),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = popupShape,
                scrollOffsetProvider = {
                  (effectiveProgress * 1000f).roundToInt()
                },
                scrimOverlayAlpha = frame.scrimAlpha,
              )
              .background(popupTint),
        ) {
          Column(modifier = Modifier.fillMaxSize()) {
            val handleAlpha = ((effectiveProgress - 0.12f) / 0.35f).coerceIn(0f, 1f)
            // Dedicated top drag handle strip above the search pill
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.fillMaxWidth()
                  .height(with(density) { handleBandPx.toDp() })
                  .graphicsLayer { alpha = handleAlpha }
                  .pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                      onDragStart = { velocityTracker.resetTracking() },
                      onVerticalDrag = { change, dragAmount ->
                        if (!isDismissing && dragAmount.isFinite() && (dragAmount > 0f || swipeDragPx > 0f)) {
                          velocityTracker.addPosition(change.uptimeMillis, change.position)
                          swipeDragPx = (swipeDragPx + dragAmount).coerceAtLeast(0f)
                          change.consume()
                        }
                      },
                      onDragEnd = {
                        val vy =
                          runCatching { velocityTracker.calculateVelocity().y }.getOrDefault(0f)
                        finishDrag(vy)
                      },
                      onDragCancel = { finishDrag(0f) },
                    )
                  }
                  .testTag("settings_search_popup_drag_handle"),
            ) {
              PopupDragHandleBar(width = 36.dp, height = 4.dp, verticalPadding = 0.dp)
            }

            // Reserve vertical space for the morphing search pill overlay
            Spacer(
              modifier =
                Modifier.fillMaxWidth()
                  .height(with(density) { (pillHeightPx + 10.dp.toPx()).toDp() }),
            )

            // Search Results content (fades in after expand, fades out first on collapse)
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f)
                  .graphicsLayer { alpha = frame.resultsAlpha },
            ) {
              HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(horizontal = 14.dp),
              )

              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(resultsScrollState)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("settings_search_results"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (query.isBlank()) {
                  Column(
                    modifier =
                      Modifier.fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                        .testTag("settings_search_hint"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Search,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                      modifier = Modifier.size(30.dp),
                    )
                    Text(
                      text = stringResource(R.string.settings_search_placeholder),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                    )
                  }
                } else if (searchResults.isEmpty()) {
                  Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().testTag("settings_search_empty"),
                  ) {
                    Text(
                      text = stringResource(R.string.settings_search_no_results),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                    )
                  }
                } else {
                  searchResults.forEach { item ->
                    key(item.id) {
                      MainMenuSearchResultCard(item = item, query = query)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Morphing search pill (rides directly in front of the popup & accepts swipe-down anywhere)
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border =
        BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f + 0.15f * effectiveProgress),
        ),
      modifier =
        Modifier.offset {
          IntOffset(frame.pillLeftPx.roundToInt(), frame.pillTopPx.roundToInt())
        }
          .size(
            width = with(density) { frame.pillWidthPx.toDp() },
            height = with(density) { frame.pillHeightPx.toDp() },
          )
          .pointerInput(Unit) {
            val velocityTracker = VelocityTracker()
            detectVerticalDragGestures(
              onDragStart = { velocityTracker.resetTracking() },
              onVerticalDrag = { change, dragAmount ->
                if (dragAmount > 0f || swipeDragPx > 0f) {
                  velocityTracker.addPosition(change.uptimeMillis, change.position)
                  swipeDragPx = (swipeDragPx + dragAmount).coerceAtLeast(0f)
                  change.consume()
                }
              },
              onDragEnd = { finishDrag(velocityTracker.calculateVelocity().y) },
              onDragCancel = { finishDrag(0f) },
            )
          }
          .testTag("settings_search_popup_pill"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint =
            if (effectiveProgress > 0.5f) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier = Modifier.weight(1f).clip(RectangleShapeShim),
        ) {
          if (query.isEmpty()) {
            Text(
              text = stringResource(R.string.settings_search_placeholder),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
              MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier =
              Modifier.fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag("settings_search_input"),
          )
        }
        AnimatedVisibility(
          visible = query.isNotEmpty(),
          enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.8f, animationSpec = tween(140)),
          exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.8f, animationSpec = tween(110)),
        ) {
          IconButton(
            onClick = {
              onClearQuery()
              runCatching { focusRequester.requestFocus() }
              keyboardController?.show()
            },
            modifier = Modifier.size(48.dp).testTag("settings_search_clear_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_clear_search),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        if (query.isEmpty()) {
          Spacer(modifier = Modifier.width(8.dp))
        }
      }
    }
  }
}

private val RectangleShapeShim = RoundedCornerShape(0.dp)
