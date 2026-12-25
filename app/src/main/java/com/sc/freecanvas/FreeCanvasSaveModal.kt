package com.sc.freecanvas

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.PredictiveBackImeDismissHandler
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import com.sc.ui.components.verticalScrollEdgeFade
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

private val SaveModalDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val SaveModalAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FreeCanvasSaveModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  uiState: FreeCanvasUiState,
  activeImportKind: FreeCanvasImportKind = FreeCanvasImportKind.NONE,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onSaveToSlot: (slotIndex: Int, customName: String?) -> Unit,
  onSaveActiveSlot: (slotIndex: Int) -> Unit = { idx -> onSaveToSlot(idx, null) },
  onLoadSlot: (slotIndex: Int) -> Unit,
  onSaveChangesAndLoadSlot: (targetSlotId: Long) -> Unit = {},
  onExportSlotAsImage: (slotIndex: Int) -> Unit,
  onExportSlotAsPdf: (slotIndex: Int) -> Unit = {},
  onExportSlotAsFile: (slotIndex: Int) -> Unit,
  onNewEmptyCanvas: () -> Unit = {},
  onNewInfiniteCanvas: () -> Unit = onNewEmptyCanvas,
  onNewPagedCanvas: () -> Unit = {},
  onResetDiscardChanges: () -> Unit = {},
  onResetSaveAndDiscard: () -> Unit = {},
  onImportPdfClick: () -> Unit,
  onImportDcfClick: () -> Unit,
  onDeleteSlot: (slotIndex: Int) -> Unit,
  onRenameSlot: (slotIndex: Int, newName: String) -> Unit,
  onOpenPdfSlotAsViewOnly: (slotId: Long) -> Unit = {},
) {
  val isImporting = activeImportKind != FreeCanvasImportKind.NONE
  val haptics = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()

  var pendingOverwriteSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastOverwriteSlotIndex by remember { mutableIntStateOf(0) }
  var actionMenuSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastActionMenuSlotIndex by remember { mutableIntStateOf(0) }
  var exportFormatSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastExportFormatSlotIndex by remember { mutableIntStateOf(0) }
  var pendingDeleteSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastDeleteSlotIndex by remember { mutableIntStateOf(0) }
  var renamingSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastRenamingSlotIndex by remember { mutableIntStateOf(0) }
  var showImportOptions by rememberSaveable { mutableStateOf(false) }
  var showResetConfirm by rememberSaveable { mutableStateOf(false) }
  var pendingLoadSlotId by remember { mutableStateOf<Long?>(null) }
  var lastLoadSlotId by remember { mutableStateOf<Long?>(null) }
  var prevVisible by rememberSaveable { mutableStateOf(false) }

  if (visible && !prevVisible) {
    pendingOverwriteSlotIndex = null
    actionMenuSlotIndex = null
    exportFormatSlotIndex = null
    pendingDeleteSlotIndex = null
    renamingSlotIndex = null
    showImportOptions = false
    showResetConfirm = false
    pendingLoadSlotId = null
  }
  prevVisible = visible

  val overwriteVisibleState = remember { MutableTransitionState(false) }
  overwriteVisibleState.targetState = visible && pendingOverwriteSlotIndex != null
  val slotActionsVisibleState = remember { MutableTransitionState(false) }
  slotActionsVisibleState.targetState = visible && actionMenuSlotIndex != null
  val exportFormatVisibleState = remember { MutableTransitionState(false) }
  exportFormatVisibleState.targetState = visible && exportFormatSlotIndex != null
  val deleteConfirmVisibleState = remember { MutableTransitionState(false) }
  deleteConfirmVisibleState.targetState = visible && pendingDeleteSlotIndex != null
  val renameVisibleState = remember { MutableTransitionState(false) }
  renameVisibleState.targetState = visible && renamingSlotIndex != null
  val importOptionsVisibleState = remember { MutableTransitionState(false) }
  importOptionsVisibleState.targetState = visible && showImportOptions
  val resetConfirmVisibleState = remember { MutableTransitionState(false) }
  resetConfirmVisibleState.targetState = visible && showResetConfirm
  val loadUnsavedVisibleState = remember { MutableTransitionState(false) }
  loadUnsavedVisibleState.targetState = visible && pendingLoadSlotId != null

  val overwriteShowing =
    overwriteVisibleState.currentState || overwriteVisibleState.targetState
  val actionsShowing =
    slotActionsVisibleState.currentState || slotActionsVisibleState.targetState
  val exportFormatShowing =
    exportFormatVisibleState.currentState || exportFormatVisibleState.targetState
  val deleteConfirmShowing =
    deleteConfirmVisibleState.currentState || deleteConfirmVisibleState.targetState
  val renameShowing = renameVisibleState.currentState || renameVisibleState.targetState
  val importOptionsShowing =
    importOptionsVisibleState.currentState || importOptionsVisibleState.targetState
  val resetConfirmShowing =
    resetConfirmVisibleState.currentState || resetConfirmVisibleState.targetState
  val loadUnsavedShowing =
    loadUnsavedVisibleState.currentState || loadUnsavedVisibleState.targetState
  val nestedModalShowing =
    overwriteShowing ||
      actionsShowing ||
      exportFormatShowing ||
      deleteConfirmShowing ||
      renameShowing ||
      importOptionsShowing ||
      resetConfirmShowing ||
      loadUnsavedShowing

  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val nestedTransitioning =
    (overwriteVisibleState.currentState != overwriteVisibleState.targetState) ||
      (slotActionsVisibleState.currentState != slotActionsVisibleState.targetState) ||
      (exportFormatVisibleState.currentState != exportFormatVisibleState.targetState) ||
      (deleteConfirmVisibleState.currentState != deleteConfirmVisibleState.targetState) ||
      (renameVisibleState.currentState != renameVisibleState.targetState) ||
      (importOptionsVisibleState.currentState != importOptionsVisibleState.targetState) ||
      (resetConfirmVisibleState.currentState != resetConfirmVisibleState.targetState) ||
      (loadUnsavedVisibleState.currentState != loadUnsavedVisibleState.targetState)

  val blurEnabled = !disableBlur && canvasBackdrop != null
  val saveNestedBackdrop = if (!disableBlur) rememberBackdropCaptureState() else null

  val mainBackProgress = remember { Animatable(0f) }
  val overwriteBackProgress = remember { Animatable(0f) }
  val actionsBackProgress = remember { Animatable(0f) }
  val exportFormatBackProgress = remember { Animatable(0f) }
  val deleteBackProgress = remember { Animatable(0f) }
  val renameBackProgress = remember { Animatable(0f) }
  val importOptionsBackProgress = remember { Animatable(0f) }
  val resetConfirmBackProgress = remember { Animatable(0f) }
  val loadUnsavedBackProgress = remember { Animatable(0f) }

  val listScrollState = rememberScrollState()
  val swipeState =
    rememberSwipeDownDismissState(
      resetKey = visible,
      onDismiss = { if (!isImporting) onDismiss() },
    )
  val nestedScrollConnection = rememberSwipeDownNestedScrollConnection(swipeState)

  LaunchedEffect(visible) {
    if (visible) {
      mainBackProgress.snapTo(0f)
      overwriteBackProgress.snapTo(0f)
      actionsBackProgress.snapTo(0f)
      exportFormatBackProgress.snapTo(0f)
      deleteBackProgress.snapTo(0f)
      renameBackProgress.snapTo(0f)
      importOptionsBackProgress.snapTo(0f)
      resetConfirmBackProgress.snapTo(0f)
      loadUnsavedBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) {
      mainBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(overwriteShowing) {
    if (!overwriteShowing) {
      overwriteBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(actionsShowing) {
    if (!actionsShowing) {
      actionsBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(exportFormatShowing) {
    if (!exportFormatShowing) {
      exportFormatBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(deleteConfirmShowing) {
    if (!deleteConfirmShowing) {
      deleteBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(renameShowing) {
    if (!renameShowing) {
      renameBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(importOptionsShowing) {
    if (!importOptionsShowing) {
      importOptionsBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(resetConfirmShowing) {
    if (!resetConfirmShowing) {
      resetConfirmBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(loadUnsavedShowing) {
    if (!loadUnsavedShowing) {
      loadUnsavedBackProgress.snapTo(0f)
    }
  }

  val anyPredictiveRunning =
    mainBackProgress.isRunning ||
      overwriteBackProgress.isRunning ||
      actionsBackProgress.isRunning ||
      exportFormatBackProgress.isRunning ||
      deleteBackProgress.isRunning ||
      renameBackProgress.isRunning ||
      importOptionsBackProgress.isRunning ||
      resetConfirmBackProgress.isRunning ||
      loadUnsavedBackProgress.isRunning
  val swipeAnimating = swipeState.isDragging || swipeState.offsetPx > 0.5f

  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    nestedTransitioning,
    anyPredictiveRunning,
    swipeAnimating,
    listScrollState.isScrollInProgress,
    nestedModalShowing,
  ) {
    if (
      !disableBlur &&
        modalShowing &&
        (modalTransitioning ||
          nestedTransitioning ||
          anyPredictiveRunning ||
          swipeAnimating ||
          listScrollState.isScrollInProgress)
    ) {
      while (true) {
        withFrameNanos {
          if (modalTransitioning || mainBackProgress.isRunning || swipeAnimating) {
            canvasBackdrop?.invalidateConsumers()
          }
          if (nestedModalShowing) {
            saveNestedBackdrop?.invalidate()
          }
        }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(
      enabled =
        visible &&
          !isImporting &&
          pendingOverwriteSlotIndex == null &&
          actionMenuSlotIndex == null &&
          exportFormatSlotIndex == null &&
          pendingDeleteSlotIndex == null &&
          renamingSlotIndex == null &&
          !showImportOptions &&
          !showResetConfirm &&
          pendingLoadSlotId == null
    ) { progress ->
      try {
        progress.collect { backEvent ->
          mainBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) {
            canvasBackdrop.invalidateConsumers()
          }
        }
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = SaveModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && pendingOverwriteSlotIndex != null) { progress ->
      try {
        progress.collect { backEvent ->
          overwriteBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          overwriteBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        pendingOverwriteSlotIndex = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          overwriteBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && actionMenuSlotIndex != null) { progress ->
      try {
        progress.collect { backEvent ->
          actionsBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          actionsBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        actionMenuSlotIndex = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          actionsBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && exportFormatSlotIndex != null) { progress ->
      try {
        progress.collect { backEvent ->
          exportFormatBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          exportFormatBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        exportFormatSlotIndex = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          exportFormatBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && pendingDeleteSlotIndex != null) { progress ->
      try {
        progress.collect { backEvent ->
          deleteBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          deleteBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        pendingDeleteSlotIndex = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          deleteBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && renamingSlotIndex != null) { progress ->
      try {
        progress.collect { backEvent ->
          renameBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          renameBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        renamingSlotIndex = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          renameBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackImeDismissHandler(enabled = visible && renamingSlotIndex != null)

    PredictiveBackHandler(enabled = visible && showImportOptions && !isImporting) { progress ->
      try {
        progress.collect { backEvent ->
          importOptionsBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          importOptionsBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        showImportOptions = false
      } catch (e: CancellationException) {
        coroutineScope.launch {
          importOptionsBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && showResetConfirm && !isImporting) { progress ->
      try {
        progress.collect { backEvent ->
          resetConfirmBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          resetConfirmBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        showResetConfirm = false
      } catch (e: CancellationException) {
        coroutineScope.launch {
          resetConfirmBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && pendingLoadSlotId != null && !isImporting) { progress ->
      try {
        progress.collect { backEvent ->
          loadUnsavedBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) {
            saveNestedBackdrop?.invalidate()
          }
        }
        coroutineScope.launch {
          loadUnsavedBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveModalAccelerateEasing),
          )
        }
        pendingLoadSlotId = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          loadUnsavedBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveModalDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureBackdrop(
            state = saveNestedBackdrop,
            active = !disableBlur && modalShowing && nestedModalShowing,
          )
    ) {
      AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
      ) {
        val swipeFrac =
          (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
        val combinedBack = maxOf(mainBackProgress.value.coerceIn(0f, 1f), swipeFrac)
        val scrimAlpha = (0.42f * (1f - 0.72f * combinedBack)).coerceIn(0f, 0.42f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = scrimAlpha))
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!isImporting) onDismiss() },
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
            animationSpec = tween(200, easing = SaveModalAccelerateEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        val popupShape = RoundedCornerShape(30.dp)
        val popupTint =
          MaterialTheme.colorScheme.surfaceContainerHigh.copy(
            alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
          )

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
              BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            tonalElevation = if (blurEnabled) 0.dp else 8.dp,
            shadowElevation = if (blurEnabled) 0.dp else 12.dp,
            modifier =
              Modifier.widthIn(max = 680.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .graphicsLayer {
                  val p = mainBackProgress.value.coerceIn(0f, 1f)
                  val dy = if (isImporting) 0f else swipeState.offsetPx
                  val totalY = (if (p > 0f) p * size.height * 0.45f else 0f) + dy
                  if (totalY > 0.01f) {
                    translationY = totalY
                  }
                  if (dy > 0.01f) {
                    val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                  }
                }
                .pointerInput(Unit) { detectTapGestures {} }
                .testTag("free_canvas_save_popup"),
          ) {
            Column(
              modifier =
                Modifier.fillMaxSize()
                  .liveBackdropBlur(
                    backdrop = canvasBackdrop,
                    enabled = blurEnabled,
                    shape = popupShape,
                    scrollOffsetProvider = {
                      (swipeState.offsetPx * 10f).toInt() +
                        (mainBackProgress.value * 1000f).toInt()
                    },
                  )
                  .background(popupTint)
                  .padding(horizontal = 18.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .then(if (!isImporting) Modifier.swipeDownDismissHandle(swipeState) else Modifier),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                PopupDragHandleBar(verticalPadding = 2.dp)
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
                          painter = painterResource(id = R.drawable.ic_save_load_page),
                          contentDescription = null,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = stringResource(R.string.free_canvas_save_modal_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = stringResource(R.string.free_canvas_save_modal_subtitle),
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
                        .testTag("free_canvas_save_close_button"),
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

              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .verticalScrollEdgeFade(
                        scrollState = listScrollState,
                        topFadeHeight = 18.dp,
                        bottomFadeHeight = 36.dp,
                      )
                      .nestedScroll(nestedScrollConnection)
                ) {
                  Column(
                    modifier =
                      Modifier.fillMaxSize()
                        .verticalScroll(listScrollState)
                        .padding(top = 4.dp, bottom = 8.dp)
                        .testTag("free_canvas_save_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    if (uiState.saveSlots.isEmpty()) {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp)
                            .testTag("free_canvas_empty_saves_state"),
                      ) {
                        Box(
                          contentAlignment = Alignment.Center,
                          modifier =
                            Modifier.size(56.dp)
                              .clip(CircleShape)
                              .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                              ),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(28.dp),
                          )
                        }
                        Text(
                          text = stringResource(R.string.free_canvas_no_saves_message),
                          style = MaterialTheme.typography.bodyMedium,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          textAlign = TextAlign.Center,
                        )
                      }
                    } else {
                      for (index in uiState.saveSlots.indices) {
                        val slot = uiState.saveSlots[index]
                        val isActiveSlot = slot.id == uiState.activeSaveSlotId
                        val slotTitle = slot.name
                        val slotInteraction = remember(index) { MutableInteractionSource() }
                        val slotTactile = rememberTactileMotion(slotInteraction, pressedScale = 0.97f)
                        val slotShape = RoundedCornerShape(22.dp)

                        Surface(
                          shape = slotShape,
                          color =
                            MaterialTheme.colorScheme.surfaceContainer.copy(
                              alpha = if (blurEnabled) 0.86f else 1f
                            ),
                          border =
                            BorderStroke(
                              width = if (isActiveSlot) 1.6.dp else 1.dp,
                              color =
                                if (isActiveSlot) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            ),
                          modifier = Modifier.fillMaxWidth().tactileScale(slotTactile),
                        ) {
                          Row(
                            modifier =
                              Modifier.fillMaxWidth()
                                .clip(slotShape)
                                .combinedClickable(
                                  interactionSource = slotInteraction,
                                  indication = LocalIndication.current,
                                  role = Role.Button,
                                  onClick = {
                                    slotTactile.triggerClickBounce()
                                    if (uiState.hasUnsavedChanges) {
                                      lastLoadSlotId = slot.id
                                      pendingLoadSlotId = slot.id
                                    } else {
                                      onLoadSlot(index)
                                    }
                                  },
                                  onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    slotTactile.triggerClickBounce(performHaptic = false)
                                    lastActionMenuSlotIndex = index
                                    actionMenuSlotIndex = index
                                  },
                                )
                                .padding(12.dp)
                                .testTag("free_canvas_save_slot_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                          ) {
                            FreeCanvasSlotPreview(
                              slot = slot,
                              fallbackBackgroundColor = uiState.canvasBackgroundColor,
                              fallbackDecoration = uiState.pageDecoration,
                              fallbackDecorationType = uiState.pageDecorationType,
                              isDarkTheme = uiState.isDarkTheme,
                              preserveBackground = uiState.preserveCanvasBackground,
                              isEmptySlot = false,
                              textPaletteColors = uiState.textPaletteColors,
                              importedFonts = uiState.importedFonts,
                              fallbackTextFont = uiState.defaultTextFont,
                              fallbackCustomFontId = uiState.defaultCustomFontId,
                              modifier = Modifier.testTag("free_canvas_save_slot_preview_$index"),
                            )

                            Column(
                              modifier = Modifier.weight(1f),
                              verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                              Text(
                                text = slotTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                              )
                              val isPdf = slot.isPdfDocument
                              val badgeContainerColor =
                                if (isPdf) {
                                  MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.58f)
                                } else {
                                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
                                }
                              val badgeContentColor =
                                if (isPdf) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer
                              val badgeBorderColor =
                                if (isPdf) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                              val badgeLabel =
                                if (isPdf) stringResource(R.string.free_canvas_save_type_pdf)
                                else stringResource(R.string.free_canvas_save_type_canvas)
                              Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeContainerColor,
                                contentColor = badgeContentColor,
                                border = BorderStroke(0.8.dp, badgeBorderColor),
                                modifier = Modifier.testTag("free_canvas_save_slot_type_badge_$index"),
                              ) {
                                Row(
                                  verticalAlignment = Alignment.CenterVertically,
                                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                ) {
                                  if (isPdf) {
                                    Icon(
                                      painter = painterResource(id = R.drawable.ic_save_load_page),
                                      contentDescription = null,
                                      modifier = Modifier.size(14.dp),
                                    )
                                  } else {
                                    Box(
                                      contentAlignment = Alignment.Center,
                                      modifier =
                                        Modifier.size(14.dp)
                                          .border(
                                            width = 1.3.dp,
                                            color = badgeContentColor,
                                            shape = RoundedCornerShape(3.5.dp),
                                          ),
                                    ) {
                                      Icon(
                                        imageVector = Icons.Rounded.Brush,
                                        contentDescription = null,
                                        modifier = Modifier.size(9.dp),
                                      )
                                    }
                                  }
                                  Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                  )
                                }
                              }
                            }

                            val saveActionInteraction = remember(index) { MutableInteractionSource() }
                            val saveActionTactile =
                              rememberTactileMotion(saveActionInteraction, pressedScale = 0.90f)
                            val saveCd = stringResource(R.string.cd_save_slot, slotTitle)
                            Surface(
                              onClick = {
                                saveActionTactile.triggerClickBounce()
                                if (isActiveSlot) {
                                  onSaveActiveSlot(index)
                                } else {
                                  lastOverwriteSlotIndex = index
                                  pendingOverwriteSlotIndex = index
                                }
                              },
                              interactionSource = saveActionInteraction,
                              shape = RoundedCornerShape(14.dp),
                              color = MaterialTheme.colorScheme.secondaryContainer,
                              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                              border =
                                BorderStroke(
                                  1.dp,
                                  MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                ),
                              modifier =
                                Modifier.defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
                                  .tactileScale(saveActionTactile)
                                  .semantics { contentDescription = saveCd }
                                  .testTag("free_canvas_save_to_slot_$index"),
                            ) {
                              Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                              ) {
                                Icon(
                                  imageVector = Icons.Rounded.Save,
                                  contentDescription = null,
                                  modifier = Modifier.size(18.dp),
                                )
                                Text(
                                  text = stringResource(R.string.action_save),
                                  style = MaterialTheme.typography.labelSmall,
                                  fontWeight = FontWeight.Bold,
                                  maxLines = 1,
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

              val resetSpin = remember { Animatable(0f) }
              Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                val resetInteraction = remember { MutableInteractionSource() }
                val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.96f)
                FilledTonalButton(
                  onClick = {
                    if (!isImporting) {
                      resetTactile.triggerClickBounce()
                      coroutineScope.launch {
                        resetSpin.snapTo(0f)
                        resetSpin.animateTo(
                          targetValue = -360f,
                          animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        )
                      }
                      showResetConfirm = true
                    }
                  },
                  enabled = !isImporting,
                  interactionSource = resetInteraction,
                  shape = CircleShape,
                  colors =
                    ButtonDefaults.filledTonalButtonColors(
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                  contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .tactileScale(resetTactile)
                      .testTag("free_canvas_reset_canvas_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier =
                      Modifier.size(20.dp).graphicsLayer { rotationZ = resetSpin.value },
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  SingleLineAutoSizeText(
                    text = stringResource(R.string.free_canvas_reset_canvas_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                }

                val newInteraction = remember { MutableInteractionSource() }
                val newTactile = rememberTactileMotion(newInteraction, pressedScale = 0.96f)
                Button(
                  onClick = {
                    if (!isImporting) {
                      newTactile.triggerClickBounce()
                      showImportOptions = true
                    }
                  },
                  enabled = !isImporting,
                  interactionSource = newInteraction,
                  shape = CircleShape,
                  colors =
                    ButtonDefaults.buttonColors(
                      disabledContainerColor = MaterialTheme.colorScheme.primary,
                      disabledContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  elevation =
                    ButtonDefaults.buttonElevation(
                      defaultElevation = 4.dp,
                      pressedElevation = 1.dp,
                    ),
                  contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .tactileScale(newTactile)
                      .testTag("free_canvas_new_canvas_button"),
                ) {
                  if (isImporting) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.5.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.Add,
                      contentDescription = null,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  SingleLineAutoSizeText(
                    text =
                      stringResource(
                        if (isImporting) R.string.free_canvas_importing_pdf
                        else R.string.free_canvas_new_button
                      ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Overwrite Confirmation Dialog (blurs Save modal + workspace underneath)
    val activeOverwriteIdx = pendingOverwriteSlotIndex ?: lastOverwriteSlotIndex
    val activeOverwriteSlot = uiState.saveSlots.getOrNull(activeOverwriteIdx)
    val overwriteSlotName =
      activeOverwriteSlot?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeOverwriteIdx + 1)

    AnimatedVisibility(
      visibleState = overwriteVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = overwriteBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { pendingOverwriteSlotIndex = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = overwriteVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasOverwriteConfirmDialog(
        slotName = overwriteSlotName,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = overwriteBackProgress.value.coerceIn(0f, 1f),
        onCancel = { pendingOverwriteSlotIndex = null },
        onConfirm = {
          pendingOverwriteSlotIndex = null
          onSaveToSlot(activeOverwriteIdx, null)
        },
      )
    }

    // Rename Slot Dialog (blurs Save modal + workspace underneath)
    val activeRenameIdx = renamingSlotIndex ?: lastRenamingSlotIndex
    val activeRenameInitial =
      uiState.saveSlots.getOrNull(activeRenameIdx)?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeRenameIdx + 1)

    AnimatedVisibility(
      visibleState = renameVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = renameBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { renamingSlotIndex = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = renameVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasRenameSlotDialog(
        slotKey = activeRenameIdx,
        initialName = activeRenameInitial,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = renameBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { renamingSlotIndex = null },
        onSaveName = { edited ->
          val cleaned = edited.trim()
          val defaultName = "Save ${activeRenameIdx + 1}"
          val finalName = cleaned.ifEmpty { defaultName }
          if (activeRenameIdx in uiState.saveSlots.indices) {
            onRenameSlot(activeRenameIdx, finalName)
          }
          renamingSlotIndex = null
        },
      )
    }

    // Slot Actions Popup (Rename / Export / Delete) triggered by long-pressing a saved slot
    val activeActionIdx = actionMenuSlotIndex ?: lastActionMenuSlotIndex
    val activeActionSlot = uiState.saveSlots.getOrNull(activeActionIdx)
    val activeActionName =
      activeActionSlot?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeActionIdx + 1)

    AnimatedVisibility(
      visibleState = slotActionsVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = actionsBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { actionMenuSlotIndex = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = slotActionsVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasSlotActionsDialog(
        slotIndex = activeActionIdx,
        slot = activeActionSlot,
        slotName = activeActionName,
        uiState = uiState,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = actionsBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { actionMenuSlotIndex = null },
        onOpenAsViewOnly =
          if (activeActionSlot?.isPdfDocument == true) {
            {
              val targetId = activeActionSlot.id
              actionMenuSlotIndex = null
              onOpenPdfSlotAsViewOnly(targetId)
            }
          } else {
            null
          },
        onRename = {
          actionMenuSlotIndex = null
          lastRenamingSlotIndex = activeActionIdx
          renamingSlotIndex = activeActionIdx
        },
        onExport = {
          actionMenuSlotIndex = null
          lastExportFormatSlotIndex = activeActionIdx
          exportFormatSlotIndex = activeActionIdx
        },
        onRequestDelete = {
          actionMenuSlotIndex = null
          lastDeleteSlotIndex = activeActionIdx
          pendingDeleteSlotIndex = activeActionIdx
        },
      )
    }

    // Export Format Dialog (Export as image / Export as file)
    val activeExportFormatIdx = exportFormatSlotIndex ?: lastExportFormatSlotIndex
    val activeExportFormatSlot = uiState.saveSlots.getOrNull(activeExportFormatIdx)
    val activeExportFormatName =
      activeExportFormatSlot?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeExportFormatIdx + 1)

    AnimatedVisibility(
      visibleState = exportFormatVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = exportFormatBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { exportFormatSlotIndex = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = exportFormatVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasExportFormatDialog(
        slotName = activeExportFormatName,
        isPdfSlot = activeExportFormatSlot?.isPdfDocument == true,
        showPdfExport = activeExportFormatSlot?.isInfiniteCanvas != true,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = exportFormatBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { exportFormatSlotIndex = null },
        onExportAsImage = {
          exportFormatSlotIndex = null
          onExportSlotAsImage(activeExportFormatIdx)
        },
        onExportAsPdf = {
          exportFormatSlotIndex = null
          onExportSlotAsPdf(activeExportFormatIdx)
        },
        onExportAsFile = {
          exportFormatSlotIndex = null
          onExportSlotAsFile(activeExportFormatIdx)
        },
      )
    }

    // Delete Confirmation Dialog (blurs Save modal + workspace underneath)
    val activeDeleteIdx = pendingDeleteSlotIndex ?: lastDeleteSlotIndex
    val activeDeleteSlot = uiState.saveSlots.getOrNull(activeDeleteIdx)
    val activeDeleteName =
      activeDeleteSlot?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeDeleteIdx + 1)

    AnimatedVisibility(
      visibleState = deleteConfirmVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = deleteBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { pendingDeleteSlotIndex = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = deleteConfirmVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasDeleteConfirmDialog(
        slotName = activeDeleteName,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = deleteBackProgress.value.coerceIn(0f, 1f),
        onCancel = { pendingDeleteSlotIndex = null },
        onConfirmDelete = {
          pendingDeleteSlotIndex = null
          onDeleteSlot(activeDeleteIdx)
        },
      )
    }

    // New Options Dialog (New Empty Canvas / Import PDF / Import DCF)
    AnimatedVisibility(
      visibleState = importOptionsVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = importOptionsBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { if (!isImporting) showImportOptions = false },
            )
      )
    }

    AnimatedVisibility(
      visibleState = importOptionsVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasNewDialog(
        resetKey = showImportOptions,
        activeImportKind = activeImportKind,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = importOptionsBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { if (!isImporting) showImportOptions = false },
        onCreateNewInfiniteCanvas = {
          if (!isImporting) {
            showImportOptions = false
            onNewInfiniteCanvas()
          }
        },
        onCreateNewPagedCanvas = {
          if (!isImporting) {
            showImportOptions = false
            onNewPagedCanvas()
          }
        },
        onImportPdf = {
          if (!isImporting) {
            onImportPdfClick()
          }
        },
        onImportDcf = {
          if (!isImporting) {
            onImportDcfClick()
          }
        },
      )
    }

    // Reset Canvas Confirmation Dialog
    val activeSlot =
      uiState.activeSaveSlotId?.let { activeId ->
        uiState.saveSlots.firstOrNull { it.id == activeId }
      }
    val hasActiveSaveSlot = activeSlot != null
    val activeSlotName =
      activeSlot?.name ?: stringResource(R.string.free_canvas_slot_default_name, 1)

    AnimatedVisibility(
      visibleState = resetConfirmVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = resetConfirmBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { showResetConfirm = false },
            )
      )
    }

    AnimatedVisibility(
      visibleState = resetConfirmVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasResetConfirmDialog(
        hasActiveSaveSlot = hasActiveSaveSlot,
        activeSlotName = activeSlotName,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = resetConfirmBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { showResetConfirm = false },
        onConfirmResetUnsaved = {
          showResetConfirm = false
          onResetDiscardChanges()
        },
        onSaveChangesAndReset = {
          showResetConfirm = false
          onResetSaveAndDiscard()
        },
        onDiscardChangesAndReset = {
          showResetConfirm = false
          onResetDiscardChanges()
        },
      )
    }

    // Load With Unsaved Changes Confirmation Dialog
    val activeLoadSlotId = pendingLoadSlotId ?: lastLoadSlotId
    val resolvedLoadSlotIndex =
      activeLoadSlotId?.let { targetId -> uiState.saveSlots.indexOfFirst { it.id == targetId } }
        ?.takeIf { it >= 0 } ?: 0
    val targetLoadSlot = uiState.saveSlots.getOrNull(resolvedLoadSlotIndex)
    val targetLoadName =
      targetLoadSlot?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, resolvedLoadSlotIndex + 1)

    AnimatedVisibility(
      visibleState = loadUnsavedVisibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = SaveModalAccelerateEasing)),
    ) {
      val backVal = loadUnsavedBackProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f)))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { pendingLoadSlotId = null },
            )
      )
    }

    AnimatedVisibility(
      visibleState = loadUnsavedVisibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 410f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(180, easing = SaveModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      FreeCanvasLoadUnsavedDialog(
        hasActiveSaveSlot = hasActiveSaveSlot,
        activeSlotName = activeSlotName,
        targetSlotName = targetLoadName,
        disableBlur = disableBlur,
        backdrop = saveNestedBackdrop,
        backProgress = loadUnsavedBackProgress.value.coerceIn(0f, 1f),
        onDismiss = { pendingLoadSlotId = null },
        onSaveAndLoad = {
          val idToLoad = activeLoadSlotId ?: targetLoadSlot?.id
          pendingLoadSlotId = null
          if (idToLoad != null) {
            onSaveChangesAndLoadSlot(idToLoad)
          } else {
            onLoadSlot(resolvedLoadSlotIndex)
          }
        },
        onDiscardAndLoad = {
          pendingLoadSlotId = null
          onLoadSlot(resolvedLoadSlotIndex)
        },
      )
    }
  }
}

@Composable
private fun FreeCanvasOverwriteConfirmDialog(
  slotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = slotName, onDismiss = onCancel)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 360.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = swipeState.offsetPx
            val totalY = (if (backProgress > 0f) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("free_canvas_overwrite_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 0.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_overwrite_title, slotName),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = stringResource(R.string.free_canvas_overwrite_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val noInteraction = remember { MutableInteractionSource() }
          val noTactile = rememberTactileMotion(noInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              noTactile.triggerClickBounce()
              onCancel()
            },
            interactionSource = noInteraction,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(noTactile)
                .testTag("free_canvas_overwrite_no_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_no),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          val yesInteraction = remember { MutableInteractionSource() }
          val yesTactile = rememberTactileMotion(yesInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              yesTactile.triggerClickBounce()
              onConfirm()
            },
            interactionSource = yesInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(yesTactile)
                .testTag("free_canvas_overwrite_yes_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_yes),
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
internal fun FreeCanvasRenameSlotDialog(
  slotKey: Int,
  initialName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onSaveName: (String) -> Unit,
  titleText: String = stringResource(R.string.free_canvas_rename_slot_title),
  fieldLabel: String = stringResource(R.string.free_canvas_rename_slot_label),
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  var nameText by remember(slotKey, initialName) { mutableStateOf(initialName) }
  val swipeState = rememberSwipeDownDismissState(resetKey = slotKey, onDismiss = onDismiss)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 360.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = swipeState.offsetPx
            val totalY = (if (backProgress > 0f) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("free_canvas_rename_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 0.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = titleText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        OutlinedTextField(
          value = nameText,
          onValueChange = { nameText = it },
          label = { Text(fieldLabel) },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("free_canvas_rename_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
          TextButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(cancelTactile)
                .testTag("free_canvas_rename_cancel_button"),
          ) {
            SingleLineAutoSizeText(text = stringResource(R.string.action_cancel))
          }

          val saveInteraction = remember { MutableInteractionSource() }
          val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              saveTactile.triggerClickBounce()
              onSaveName(nameText)
            },
            interactionSource = saveInteraction,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(saveTactile)
                .testTag("free_canvas_rename_save_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_save),
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
