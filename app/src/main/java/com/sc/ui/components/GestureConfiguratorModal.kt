package com.sc.ui.components

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureFingerGroup
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayTransparency
import com.sc.overlay.popoverContainerAlpha
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal fun gesturePopupBackgroundAlpha(disableBlur: Boolean): Float =
  if (disableBlur) 1f else POPUP_BLUR_ACTIVE_ALPHA

private val ModalDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ModalAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)
private val TabSlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GestureConfiguratorModal(
  visible: Boolean,
  savedBindings: Map<GestureTrigger, GestureAction>,
  disableBlur: Boolean = false,
  overlayTransparency: OverlayTransparency? = null,
  screenBackdrop: BackdropCaptureState? = null,
  visibleState: MutableTransitionState<Boolean>? = null,
  availableFingerGroups: List<GestureFingerGroup> = GestureFingerGroup.entries,
  availableActions: List<GestureAction> = GestureAction.entries,
  subtitleText: String? = null,
  onDismiss: () -> Unit,
  onSave: (Map<GestureTrigger, GestureAction>) -> Unit,
) {
  val fingerGroups = remember(availableFingerGroups) { availableFingerGroups.ifEmpty { GestureFingerGroup.entries } }
  val effectiveVisibleState = visibleState ?: remember { MutableTransitionState(false) }.apply {
    targetState = visible
  }
  val modalShowing = effectiveVisibleState.currentState || effectiveVisibleState.targetState

  val pagerState =
    rememberPagerState(initialPage = 0, pageCount = { fingerGroups.size })
  val selectedGroup by remember(fingerGroups) {
    derivedStateOf { fingerGroups[pagerState.targetPage.coerceIn(fingerGroups.indices)] }
  }
  var currentBindings by remember { mutableStateOf(savedBindings) }
  var editingTrigger by remember { mutableStateOf<GestureTrigger?>(null) }
  var lastActiveTrigger by remember { mutableStateOf<GestureTrigger?>(null) }
  var prevVisible by remember { mutableStateOf(false) }

  LaunchedEffect(savedBindings) {
    currentBindings = savedBindings
  }

  // Reset transient UI state synchronously on open frame so slide-up never stutters mid-transition.
  if (visible && !prevVisible) {
    currentBindings = savedBindings
    editingTrigger = null
  }
  prevVisible = visible
  if (editingTrigger != null) {
    lastActiveTrigger = editingTrigger
  }

  val actionPickerVisibleState = remember { MutableTransitionState(false) }
  actionPickerVisibleState.targetState = visible && editingTrigger != null
  val actionPickerShowing =
    actionPickerVisibleState.currentState || actionPickerVisibleState.targetState

  val coroutineScope = rememberCoroutineScope()
  val mainBackProgress = remember { Animatable(0f) }
  val pickerBackProgress = remember { Animatable(0f) }
  val mainSwipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val mainSwipeNested = rememberSwipeDownNestedScrollConnection(mainSwipeState)
  val pickerSwipeState =
    rememberSwipeDownDismissState(resetKey = editingTrigger, onDismiss = { editingTrigger = null })

  LaunchedEffect(visible) {
    if (visible) {
      mainBackProgress.snapTo(0f)
      pickerBackProgress.snapTo(0f)
      pagerState.scrollToPage(0)
    }
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) {
      mainBackProgress.snapTo(0f)
      pickerBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(actionPickerShowing) {
    if (!actionPickerShowing) {
      pickerBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(editingTrigger) {
    if (editingTrigger != null) {
      pickerBackProgress.snapTo(0f)
    }
  }

  val isOverlayMode = overlayTransparency != null
  val blurEnabled = !disableBlur && !isOverlayMode
  val modalBackdrop = rememberBackdropCaptureState()
  val tabListBackdrop = rememberBackdropCaptureState()
  val tabScrollStates = remember {
    mapOf(
      GestureFingerGroup.TWO_FINGERS to ScrollState(0),
      GestureFingerGroup.THREE_FINGERS to ScrollState(0),
      GestureFingerGroup.FOUR_FINGERS to ScrollState(0),
    )
  }
  val activeTabScrollState = tabScrollStates.getValue(selectedGroup)

  val mainModalTransitioning =
    effectiveVisibleState.currentState != effectiveVisibleState.targetState
  val actionPickerTransitioning =
    actionPickerVisibleState.currentState != actionPickerVisibleState.targetState
  val tabTransitionRunning = pagerState.isScrollInProgress
  val tabScrolling = activeTabScrollState.isScrollInProgress
  val mainPredictiveBackActive =
    mainBackProgress.isRunning || mainSwipeState.isDragging || mainSwipeState.offsetPx > 0.5f
  val pickerPredictiveBackActive =
    pickerBackProgress.isRunning || pickerSwipeState.isDragging || pickerSwipeState.offsetPx > 0.5f

  LaunchedEffect(
    blurEnabled,
    modalShowing,
    mainModalTransitioning,
    tabTransitionRunning,
    tabScrolling,
    actionPickerTransitioning,
    mainPredictiveBackActive,
    pickerPredictiveBackActive,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (mainModalTransitioning ||
          tabTransitionRunning ||
          tabScrolling ||
          actionPickerTransitioning ||
          mainPredictiveBackActive ||
          pickerPredictiveBackActive)
    ) {
      while (true) {
        withFrameNanos {
          if (tabTransitionRunning || tabScrolling) {
            tabListBackdrop.invalidate()
          } else if (mainModalTransitioning || mainPredictiveBackActive) {
            tabListBackdrop.invalidateConsumers()
          }
          if (actionPickerTransitioning || mainPredictiveBackActive || pickerPredictiveBackActive) {
            modalBackdrop.invalidate()
          } else if (actionPickerShowing) {
            modalBackdrop.invalidateConsumers()
          }
          if (mainModalTransitioning || mainPredictiveBackActive) {
            screenBackdrop?.invalidateConsumers()
          }
        }
      }
    }
  }

  if (!isOverlayMode && LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible && editingTrigger == null) { progress ->
      try {
        progress.collect { backEvent ->
          mainBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) {
            tabListBackdrop.invalidate()
            if (actionPickerShowing) modalBackdrop.invalidate()
            screenBackdrop?.invalidateConsumers()
          }
        }
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = ModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = ModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && editingTrigger != null) { progress ->
      try {
        progress.collect { backEvent ->
          pickerBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) {
            modalBackdrop.invalidate()
          }
        }
        coroutineScope.launch {
          pickerBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = ModalAccelerateEasing),
          )
        }
        editingTrigger = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          pickerBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = ModalDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // Capture scrim + main configurator popup so the nested action picker blurs live behind it
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureBackdrop(
            state = modalBackdrop,
            active = modalShowing && actionPickerShowing && blurEnabled,
          )
    ) {
      AnimatedVisibility(
        visibleState = effectiveVisibleState,
        enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
      ) {
        val mainSwipeFrac =
          (mainSwipeState.offsetPx / (mainSwipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
        val mainDismissFrac = maxOf(mainBackProgress.value.coerceIn(0f, 1f), mainSwipeFrac)
        val scrimAlpha =
          if (isOverlayMode) {
            (0.24f * (1f - 0.72f * mainDismissFrac)).coerceIn(0f, 0.24f)
          } else {
            (0.45f * (1f - 0.72f * mainDismissFrac)).coerceIn(0f, 0.45f)
          }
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

      val modalSlideExitMs = if (isOverlayMode) 230 else 200
      AnimatedVisibility(
        visibleState = effectiveVisibleState,
        enter =
          slideInVertically(
            initialOffsetY = { it },
            animationSpec =
              spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = if (isOverlayMode) 320f else 380f,
                visibilityThreshold = IntOffset.VisibilityThreshold,
              ),
          ),
        exit =
          slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(modalSlideExitMs, easing = ModalAccelerateEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        val popupShape = RoundedCornerShape(30.dp)
        val popupBgAlpha =
          if (overlayTransparency != null) {
            popoverContainerAlpha(overlayTransparency)
          } else {
            gesturePopupBackgroundAlpha(disableBlur)
          }
        val popupTint =
          if (isOverlayMode) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = popupBgAlpha)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = popupBgAlpha)
          }
        val popupBorderAlpha = if (overlayTransparency != null) popupBgAlpha else 0.65f

        Box(
          modifier =
            Modifier.fillMaxSize()
              .statusBarsPadding()
              .navigationBarsPadding()
              .padding(horizontal = 12.dp, vertical = 18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = popupShape,
            color = Color.Transparent,
            border =
              BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = popupBorderAlpha),
              ),
            tonalElevation = if (blurEnabled || isOverlayMode) 0.dp else 8.dp,
            shadowElevation = if (blurEnabled || isOverlayMode) 0.dp else 12.dp,
            modifier =
              Modifier.widthIn(max = 680.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .graphicsLayer {
                  val p = mainBackProgress.value.coerceIn(0f, 1f)
                  val dy = mainSwipeState.offsetPx
                  if (p > 0f || dy > 0.01f) {
                    translationY = (p * size.height * 0.45f) + dy
                  }
                  if (dy > 0.01f) {
                    val fadeT = (dy / (mainSwipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                  }
                }
                .pointerInput(Unit) { detectTapGestures {} }
                .testTag("gesture_configurator_popup"),
          ) {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .liveBackdropBlur(
                  backdrop = screenBackdrop,
                  enabled = blurEnabled,
                  shape = popupShape,
                  scrollOffsetProvider = {
                    (mainSwipeState.offsetPx + mainBackProgress.value * 1000f).roundToInt()
                  },
                  scrimOverlayAlpha =
                    if (isOverlayMode) {
                      0f
                    } else {
                      val swipeF =
                        (mainSwipeState.offsetPx / (mainSwipeState.dismissThresholdPx * 2f))
                          .coerceIn(0f, 1f)
                      val dF = maxOf(mainBackProgress.value.coerceIn(0f, 1f), swipeF)
                      (0.45f * (1f - 0.72f * dF)).coerceIn(0f, 0.45f)
                    },
                )
                .background(popupTint)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(mainSwipeState),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              PopupDragHandleBar(verticalPadding = 2.dp)
              // Popup Header
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.BackHand,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Column {
                    Text(
                      text = stringResource(R.string.configure_gestures_popup_title),
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = subtitleText ?: stringResource(R.string.gestures_subtitle),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                val closeInteraction = remember { MutableInteractionSource() }
                val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.88f)
                IconButton(
                  onClick = {
                    closeTactile.triggerClickBounce()
                    onDismiss()
                  },
                  interactionSource = closeInteraction,
                  modifier =
                    Modifier.size(48.dp)
                      .tactileScale(closeTactile)
                      .testTag("gesture_configurator_close_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              thickness = 1.dp,
            )

            // Categorized swipeable pager + Floating Bottom Tab Bar
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
              HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier =
                  Modifier.fillMaxSize()
                    .clipToBounds()
                    .captureBackdrop(
                      state = tabListBackdrop,
                      active = modalShowing && blurEnabled,
                    )
                    .testTag("gesture_tab_pager"),
              ) { page ->
                val group = fingerGroups[page]
                val triggers =
                  remember(group, currentBindings) {
                    GestureTrigger.forGroup(group).sortedBy { trigger ->
                      (currentBindings[trigger] ?: GestureAction.NONE) == GestureAction.NONE
                    }
                  }
                val tabScrollState = tabScrollStates.getValue(group)
                val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
                val bottomBarReservePx = with(LocalDensity.current) { 74.dp.toPx() }
                val tabListBringIntoViewSpec =
                  remember(defaultBringIntoViewSpec, bottomBarReservePx) {
                    object : BringIntoViewSpec {
                      override fun calculateScrollDistance(
                        offset: Float,
                        size: Float,
                        containerSize: Float,
                      ): Float {
                        val effectiveContainerSize =
                          (containerSize - bottomBarReservePx).coerceAtLeast(size)
                        return defaultBringIntoViewSpec.calculateScrollDistance(
                          offset = offset,
                          size = size,
                          containerSize = effectiveContainerSize,
                        )
                      }
                    }
                  }
                CompositionLocalProvider(LocalBringIntoViewSpec provides tabListBringIntoViewSpec) {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .verticalScrollEdgeFade(
                          scrollState = tabScrollState,
                          topFadeHeight = 24.dp,
                          bottomFadeHeight = 48.dp,
                        )
                        .nestedScroll(mainSwipeNested)
                  ) {
                    Column(
                      modifier =
                        Modifier.fillMaxSize()
                          .verticalScroll(tabScrollState)
                          .padding(top = 4.dp, bottom = 78.dp)
                          .testTag("gesture_tab_list_${group.fingerCount}_fingers"),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      triggers.forEach { trigger ->
                        key(trigger.name) {
                          val assignedAction = currentBindings[trigger] ?: GestureAction.NONE
                          GestureBindingRow(
                            trigger = trigger,
                            assignedAction = assignedAction,
                            blurEnabled = blurEnabled,
                            onClickDefine = { editingTrigger = trigger },
                          )
                        }
                      }
                    }
                  }
                }
              }

              // Floating bottom tab bar inside the popup
              FloatingFingerTabBar(
                fingerGroups = fingerGroups,
                selectedGroup = selectedGroup,
                blurEnabled = blurEnabled,
                overlayTransparency = overlayTransparency,
                tabListBackdrop = tabListBackdrop,
                onSelectGroup = { targetGroup ->
                  val targetIndex = fingerGroups.indexOf(targetGroup)
                  if (targetIndex >= 0) {
                    coroutineScope.launch {
                      pagerState.animateScrollToPage(
                        page = targetIndex,
                        animationSpec = tween(280, easing = TabSlideEasing),
                      )
                    }
                  }
                },
                modifier =
                  Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
              )
            }
          }
        }
        }
      }
    }

    // Smaller nested popup to define a specific gesture's action
    val displayTrigger = editingTrigger ?: lastActiveTrigger
    AnimatedVisibility(
      visibleState = actionPickerVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = ModalAccelerateEasing)),
    ) {
      val pickerSwipeFrac =
        (pickerSwipeState.offsetPx / (pickerSwipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val pickerBack = maxOf(pickerBackProgress.value.coerceIn(0f, 1f), pickerSwipeFrac)
      val scrimMax = if (overlayTransparency != null) 0.2f else 0.35f
      val scrimAlpha = (scrimMax * (1f - 0.72f * pickerBack)).coerceIn(0f, scrimMax)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { editingTrigger = null },
            )
      )
    }
    AnimatedVisibility(
      visibleState = actionPickerVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = if (isOverlayMode) 350f else 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(if (isOverlayMode) 200 else 180, easing = ModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (displayTrigger != null) {
        GestureActionPickerPopup(
          trigger = displayTrigger,
          selectedAction = currentBindings[displayTrigger] ?: GestureAction.NONE,
          availableActions = availableActions,
          blurEnabled = blurEnabled,
          overlayTransparency = overlayTransparency,
          backProgress = pickerBackProgress.value.coerceIn(0f, 1f),
          swipeState = pickerSwipeState,
          modalBackdrop = modalBackdrop,
          onSelectAction = { action ->
            val updated = currentBindings.toMutableMap().apply { put(displayTrigger, action) }
            currentBindings = updated
            onSave(updated)
            editingTrigger = null
          },
          onDismiss = { editingTrigger = null },
        )
      }
    }
  }
}

@Composable
private fun FloatingFingerTabBar(
  fingerGroups: List<GestureFingerGroup>,
  selectedGroup: GestureFingerGroup,
  blurEnabled: Boolean,
  overlayTransparency: OverlayTransparency? = null,
  tabListBackdrop: BackdropCaptureState,
  onSelectGroup: (GestureFingerGroup) -> Unit,
  modifier: Modifier = Modifier,
) {
  val barAlpha =
    when {
      overlayTransparency != null -> popoverContainerAlpha(overlayTransparency)
      blurEnabled -> POPUP_BLUR_ACTIVE_ALPHA
      else -> 1f
    }
  val barTint = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = barAlpha)
  val borderAlpha = if (overlayTransparency != null) barAlpha else 0.7f

  Surface(
    shape = CircleShape,
    color = Color.Transparent,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = borderAlpha)),
    shadowElevation = if (blurEnabled || overlayTransparency != null) 0.dp else 4.dp,
    modifier = modifier.fillMaxWidth().testTag("gesture_floating_tab_bar"),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .liveBackdropBlur(
            backdrop = tabListBackdrop,
            enabled = blurEnabled,
            shape = CircleShape,
            alwaysLive = true,
          )
          .background(barTint)
          .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      fingerGroups.forEach { group ->
        val selected = group == selectedGroup
        val bg by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            animationSpec = tween(180, easing = FastOutSlowInEasing),
            label = "fingerTabBg",
          )
        val fg by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(180, easing = FastOutSlowInEasing),
            label = "fingerTabFg",
          )
        val interaction = remember { MutableInteractionSource() }
        val tactile = rememberTactileMotion(interaction, pressedScale = 0.94f)
        val labelRes =
          when (group) {
            GestureFingerGroup.TWO_FINGERS -> R.string.gesture_tab_two_fingers
            GestureFingerGroup.THREE_FINGERS -> R.string.gesture_tab_three_fingers
            GestureFingerGroup.FOUR_FINGERS -> R.string.gesture_tab_four_fingers
          }
        val tag = "gesture_tab_${group.fingerCount}_fingers"

        Surface(
          onClick = {
            tactile.triggerClickBounce()
            onSelectGroup(group)
          },
          interactionSource = interaction,
          shape = CircleShape,
          color = bg,
          contentColor = fg,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).tactileScale(tactile).testTag(tag),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            SingleLineAutoSizeText(
              text = stringResource(labelRes),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GestureBindingRow(
  trigger: GestureTrigger,
  assignedAction: GestureAction,
  blurEnabled: Boolean,
  onClickDefine: () -> Unit,
) {
  val isAssigned = assignedAction != GestureAction.NONE

  Surface(
    shape = RoundedCornerShape(20.dp),
    color =
      MaterialTheme.colorScheme.surfaceContainerLow.copy(
        alpha = if (blurEnabled) 0.78f else 1f
      ),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isAssigned) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("gesture_row_${trigger.name.lowercase()}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color =
          if (isAssigned) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor =
          if (isAssigned) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(42.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = iconForGestureTrigger(trigger),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = trigger.localizedLabel(),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = assignedAction.localizedLabel(),
          style = MaterialTheme.typography.bodySmall,
          fontWeight = if (isAssigned) FontWeight.SemiBold else FontWeight.Normal,
          color =
            if (isAssigned) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val btnInteraction = remember { MutableInteractionSource() }
      val btnTactile = rememberTactileMotion(btnInteraction, pressedScale = 0.92f)
      val defineContentDesc = stringResource(R.string.gesture_define_button)
      Surface(
        onClick = {
          btnTactile.triggerClickBounce()
          onClickDefine()
        },
        interactionSource = btnInteraction,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier =
          Modifier.size(48.dp)
            .tactileScale(btnTactile)
            .semantics {
              role = Role.Button
              contentDescription = defineContentDesc
            }
            .testTag("gesture_define_${trigger.name.lowercase()}"),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun GestureActionPickerPopup(
  trigger: GestureTrigger,
  selectedAction: GestureAction,
  availableActions: List<GestureAction>,
  blurEnabled: Boolean,
  overlayTransparency: OverlayTransparency? = null,
  backProgress: Float = 0f,
  swipeState: SwipeDownDismissState,
  modalBackdrop: BackdropCaptureState,
  onSelectAction: (GestureAction) -> Unit,
  onDismiss: () -> Unit,
) {
  val pickerSwipeNested = rememberSwipeDownNestedScrollConnection(swipeState)
  val pickerShape = RoundedCornerShape(26.dp)
  val pickerAlpha =
    when {
      overlayTransparency != null -> popoverContainerAlpha(overlayTransparency)
      blurEnabled -> POPUP_BLUR_ACTIVE_ALPHA
      else -> 1f
    }
  val pickerTint =
    (if (overlayTransparency != null) MaterialTheme.colorScheme.surfaceContainerLow
    else MaterialTheme.colorScheme.surfaceContainerHigh).copy(alpha = pickerAlpha)
  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = pickerShape,
      color = Color.Transparent,
      border =
        BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = if (overlayTransparency != null) pickerAlpha else 0.7f
          ),
        ),
      tonalElevation = if (blurEnabled || overlayTransparency != null) 0.dp else 8.dp,
      modifier =
        Modifier.padding(16.dp)
          .widthIn(max = 420.dp)
          .fillMaxWidth()
          .heightIn(max = 480.dp)
          .graphicsLayer {
            val dy = swipeState.offsetPx
            if (backProgress > 0f || dy > 0.01f) {
              translationY = (backProgress * size.height * 0.45f) + dy
            }
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("gesture_action_picker_dialog"),
    ) {
      Column(
          modifier =
            Modifier.liveBackdropBlur(
              backdrop = modalBackdrop,
              enabled = blurEnabled,
              shape = pickerShape,
              scrollOffsetProvider = {
                (swipeState.offsetPx + backProgress * 1000f).roundToInt()
              },
            )
              .background(pickerTint)
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        Column(
          modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          PopupDragHandleBar(verticalPadding = 2.dp)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = iconForGestureTrigger(trigger),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${trigger.group.localizedLabel()} • ${trigger.localizedLabel()}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.gesture_picker_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        val actionScrollState = rememberScrollState()
        Box(
          modifier =
            Modifier.weight(1f, fill = false)
              .fillMaxWidth()
              .verticalScrollEdgeFade(
                scrollState = actionScrollState,
                topFadeHeight = 20.dp,
                bottomFadeHeight = 20.dp,
              )
              .nestedScroll(pickerSwipeNested)
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .verticalScroll(actionScrollState)
                .padding(vertical = 2.dp)
                .testTag("gesture_action_picker_list"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            availableActions.forEach { action ->
              val selected = action == selectedAction
              val optionInteraction = remember { MutableInteractionSource() }
              val optionTactile = rememberTactileMotion(optionInteraction, pressedScale = 0.96f)
              Surface(
                onClick = {
                  optionTactile.triggerClickBounce()
                  onSelectAction(action)
                },
                interactionSource = optionInteraction,
                shape = RoundedCornerShape(16.dp),
                color =
                  when {
                    selected && blurEnabled ->
                      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    blurEnabled -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                  },
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .tactileScale(optionTactile)
                    .testTag("gesture_action_option_${action.name.lowercase()}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = iconForGestureAction(action),
                    contentDescription = null,
                    tint =
                      if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = action.localizedLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color =
                      if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
          TextButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
            modifier =
              Modifier.heightIn(min = 48.dp)
                .tactileScale(cancelTactile)
                .testTag("gesture_picker_cancel_button"),
          ) {
            SingleLineAutoSizeText(text = stringResource(R.string.action_cancel))
          }
        }
        }
    }
  }
}

internal fun iconForGestureTrigger(trigger: GestureTrigger): ImageVector =
  when (trigger) {
    GestureTrigger.TWO_FINGER_PINCH_IN -> Icons.Rounded.CloseFullscreen
    GestureTrigger.TWO_FINGER_PINCH_OUT -> Icons.Rounded.OpenInFull
    GestureTrigger.TWO_FINGER_SWIPE_LEFT,
    GestureTrigger.THREE_FINGER_SWIPE_LEFT,
    GestureTrigger.FOUR_FINGER_SWIPE_LEFT -> Icons.AutoMirrored.Rounded.ArrowBack
    GestureTrigger.TWO_FINGER_SWIPE_RIGHT,
    GestureTrigger.THREE_FINGER_SWIPE_RIGHT,
    GestureTrigger.FOUR_FINGER_SWIPE_RIGHT -> Icons.AutoMirrored.Rounded.ArrowForward
    GestureTrigger.TWO_FINGER_SWIPE_UP,
    GestureTrigger.THREE_FINGER_SWIPE_UP,
    GestureTrigger.FOUR_FINGER_SWIPE_UP -> Icons.Rounded.ArrowUpward
    GestureTrigger.TWO_FINGER_SWIPE_DOWN,
    GestureTrigger.THREE_FINGER_SWIPE_DOWN,
    GestureTrigger.FOUR_FINGER_SWIPE_DOWN -> Icons.Rounded.ArrowDownward
    GestureTrigger.TWO_FINGER_TAP,
    GestureTrigger.THREE_FINGER_TAP,
    GestureTrigger.FOUR_FINGER_TAP -> Icons.Rounded.TouchApp
    GestureTrigger.TWO_FINGER_DOUBLE_TAP,
    GestureTrigger.THREE_FINGER_DOUBLE_TAP,
    GestureTrigger.FOUR_FINGER_DOUBLE_TAP -> Icons.Rounded.AdsClick
    GestureTrigger.TWO_FINGER_TRIPLE_TAP,
    GestureTrigger.THREE_FINGER_TRIPLE_TAP,
    GestureTrigger.FOUR_FINGER_TRIPLE_TAP -> Icons.Rounded.AutoAwesomeMotion
    GestureTrigger.TWO_FINGER_HOLD,
    GestureTrigger.THREE_FINGER_HOLD,
    GestureTrigger.FOUR_FINGER_HOLD -> Icons.Rounded.Timer
    GestureTrigger.TWO_FINGER_DOUBLE_TAP_HOLD,
    GestureTrigger.THREE_FINGER_DOUBLE_TAP_HOLD,
    GestureTrigger.FOUR_FINGER_DOUBLE_TAP_HOLD -> Icons.Rounded.Schedule
    GestureTrigger.TWO_FINGER_TRIPLE_TAP_HOLD,
    GestureTrigger.THREE_FINGER_TRIPLE_TAP_HOLD,
    GestureTrigger.FOUR_FINGER_TRIPLE_TAP_HOLD -> Icons.Rounded.HourglassBottom
  }

internal fun iconForGestureAction(action: GestureAction): ImageVector =
  when (action) {
    GestureAction.NONE -> Icons.Rounded.Block
    GestureAction.SELECT_BRUSH -> Icons.Rounded.Brush
    GestureAction.SELECT_HIGHLIGHTER -> Icons.Rounded.BorderColor
    GestureAction.SELECT_ERASER -> Icons.Rounded.CleaningServices
    GestureAction.TOGGLE_TOUCH_MODE -> Icons.Rounded.TouchApp
    GestureAction.UNDO -> Icons.AutoMirrored.Rounded.Undo
    GestureAction.REDO -> Icons.AutoMirrored.Rounded.Redo
    GestureAction.CLEAR_CANVAS -> Icons.Rounded.DeleteOutline
    GestureAction.TOGGLE_STROKE_ERASER -> Icons.Rounded.LayersClear
    GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION -> Icons.Rounded.AutoAwesome
    GestureAction.TOGGLE_OVERLAY_COLLAPSE -> Icons.Rounded.UnfoldLess
    GestureAction.CLOSE_OVERLAY -> Icons.Rounded.Close
    GestureAction.TOGGLE_OVERLAY_DIRECTION -> Icons.Rounded.SwapVert
    GestureAction.TOGGLE_HORIZONTAL_LTR -> Icons.Rounded.SwapHoriz
    GestureAction.OPEN_OVERLAY_SIZE_PICKER -> Icons.Rounded.PhotoSizeSelectLarge
    GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER -> Icons.Rounded.Contrast
    GestureAction.OPEN_BRUSH_SIZE_SLIDER -> Icons.Rounded.LineWeight
    GestureAction.OPEN_BRUSH_COLOR_PICKER -> Icons.Rounded.Palette
    GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER -> Icons.Rounded.LineWeight
    GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER -> Icons.Rounded.Opacity
    GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER -> Icons.Rounded.ColorLens
    GestureAction.OPEN_ERASER_SIZE_SLIDER -> Icons.Rounded.LineWeight
    GestureAction.OPEN_GESTURE_SETTINGS -> Icons.Rounded.BackHand
  }

@Composable
internal fun GestureFingerGroup.localizedLabel(): String =
  stringResource(
    when (this) {
      GestureFingerGroup.TWO_FINGERS -> R.string.gesture_tab_two_fingers
      GestureFingerGroup.THREE_FINGERS -> R.string.gesture_tab_three_fingers
      GestureFingerGroup.FOUR_FINGERS -> R.string.gesture_tab_four_fingers
    }
  )

@Composable
internal fun GestureTrigger.localizedLabel(): String =
  stringResource(
    when (this) {
      GestureTrigger.TWO_FINGER_PINCH_IN -> R.string.gesture_trigger_pinch_in
      GestureTrigger.TWO_FINGER_PINCH_OUT -> R.string.gesture_trigger_pinch_out
      GestureTrigger.TWO_FINGER_TAP,
      GestureTrigger.THREE_FINGER_TAP,
      GestureTrigger.FOUR_FINGER_TAP -> R.string.gesture_trigger_tap
      GestureTrigger.TWO_FINGER_DOUBLE_TAP,
      GestureTrigger.THREE_FINGER_DOUBLE_TAP,
      GestureTrigger.FOUR_FINGER_DOUBLE_TAP -> R.string.gesture_trigger_double_tap
      GestureTrigger.TWO_FINGER_TRIPLE_TAP,
      GestureTrigger.THREE_FINGER_TRIPLE_TAP,
      GestureTrigger.FOUR_FINGER_TRIPLE_TAP -> R.string.gesture_trigger_triple_tap
      GestureTrigger.TWO_FINGER_HOLD,
      GestureTrigger.THREE_FINGER_HOLD,
      GestureTrigger.FOUR_FINGER_HOLD -> R.string.gesture_trigger_hold
      GestureTrigger.TWO_FINGER_DOUBLE_TAP_HOLD,
      GestureTrigger.THREE_FINGER_DOUBLE_TAP_HOLD,
      GestureTrigger.FOUR_FINGER_DOUBLE_TAP_HOLD -> R.string.gesture_trigger_double_tap_hold
      GestureTrigger.TWO_FINGER_TRIPLE_TAP_HOLD,
      GestureTrigger.THREE_FINGER_TRIPLE_TAP_HOLD,
      GestureTrigger.FOUR_FINGER_TRIPLE_TAP_HOLD -> R.string.gesture_trigger_triple_tap_hold
      GestureTrigger.TWO_FINGER_SWIPE_UP,
      GestureTrigger.THREE_FINGER_SWIPE_UP,
      GestureTrigger.FOUR_FINGER_SWIPE_UP -> R.string.gesture_trigger_swipe_up
      GestureTrigger.TWO_FINGER_SWIPE_DOWN,
      GestureTrigger.THREE_FINGER_SWIPE_DOWN,
      GestureTrigger.FOUR_FINGER_SWIPE_DOWN -> R.string.gesture_trigger_swipe_down
      GestureTrigger.TWO_FINGER_SWIPE_LEFT,
      GestureTrigger.THREE_FINGER_SWIPE_LEFT,
      GestureTrigger.FOUR_FINGER_SWIPE_LEFT -> R.string.gesture_trigger_swipe_left
      GestureTrigger.TWO_FINGER_SWIPE_RIGHT,
      GestureTrigger.THREE_FINGER_SWIPE_RIGHT,
      GestureTrigger.FOUR_FINGER_SWIPE_RIGHT -> R.string.gesture_trigger_swipe_right
    }
  )

@Composable
internal fun GestureAction.localizedLabel(): String =
  stringResource(
    when (this) {
      GestureAction.NONE -> R.string.gesture_action_none
      GestureAction.SELECT_BRUSH -> R.string.gesture_action_select_brush
      GestureAction.SELECT_HIGHLIGHTER -> R.string.gesture_action_select_highlighter
      GestureAction.SELECT_ERASER -> R.string.gesture_action_select_eraser
      GestureAction.TOGGLE_TOUCH_MODE -> R.string.gesture_action_toggle_touch_mode
      GestureAction.UNDO -> R.string.gesture_action_undo
      GestureAction.REDO -> R.string.gesture_action_redo
      GestureAction.CLEAR_CANVAS -> R.string.gesture_action_clear_canvas
      GestureAction.TOGGLE_OVERLAY_COLLAPSE -> R.string.gesture_action_toggle_overlay_collapse
      GestureAction.CLOSE_OVERLAY -> R.string.gesture_action_close_overlay
      GestureAction.TOGGLE_OVERLAY_DIRECTION -> R.string.gesture_action_toggle_overlay_direction
      GestureAction.TOGGLE_HORIZONTAL_LTR -> R.string.gesture_action_toggle_horizontal_ltr
      GestureAction.OPEN_OVERLAY_SIZE_PICKER -> R.string.gesture_action_open_overlay_size_picker
      GestureAction.OPEN_OVERLAY_TRANSPARENCY_PICKER ->
        R.string.gesture_action_open_overlay_transparency_picker
      GestureAction.OPEN_BRUSH_SIZE_SLIDER -> R.string.gesture_action_open_brush_size_slider
      GestureAction.OPEN_BRUSH_COLOR_PICKER -> R.string.gesture_action_open_brush_color_picker
      GestureAction.OPEN_HIGHLIGHT_SIZE_SLIDER -> R.string.gesture_action_open_highlight_size_slider
      GestureAction.OPEN_HIGHLIGHT_OPACITY_SLIDER ->
        R.string.gesture_action_open_highlight_opacity_slider
      GestureAction.OPEN_HIGHLIGHT_COLOR_PICKER -> R.string.gesture_action_open_highlight_color_picker
      GestureAction.OPEN_ERASER_SIZE_SLIDER -> R.string.gesture_action_open_eraser_size_slider
      GestureAction.TOGGLE_STROKE_ERASER -> R.string.gesture_action_toggle_stroke_eraser
      GestureAction.OPEN_GESTURE_SETTINGS -> R.string.gesture_action_open_gesture_settings
      GestureAction.TOGGLE_SHAPE_AUTO_CORRECTION ->
        R.string.gesture_action_toggle_shape_auto_correction
    }
  )
