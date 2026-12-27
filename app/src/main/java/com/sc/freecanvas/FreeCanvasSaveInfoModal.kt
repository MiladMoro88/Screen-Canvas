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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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

private val SaveInfoDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val SaveInfoAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FreeCanvasSaveInfoModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  uiState: FreeCanvasUiState,
  slot: FreeCanvasSaveSlot?,
  isPdfViewMode: Boolean,
  isTemporarySave: Boolean = false,
  isInfiniteCanvas: Boolean = false,
  currentCoordX: Int = 0,
  currentCoordY: Int = 0,
  showPdfExport: Boolean = true,
  pdfStoragePath: String?,
  currentPage: Int,
  totalPages: Int,
  bookmarks: List<FreeCanvasBookmark>,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onRenameSave: (String) -> Unit,
  onExportAsImage: () -> Unit,
  onExportAsPdf: () -> Unit,
  onExportAsFile: () -> Unit,
  onJumpToPage: (Int) -> Unit,
  onJumpToCoord: (Int, Int) -> Unit = { _, _ -> },
  onToggleBookmark: (Int) -> Unit,
  onToggleCoordBookmark: (Int, Int) -> Unit = { _, _ -> },
  onRenameBookmark: (bookmarkId: Long, newName: String) -> Unit,
  onDeleteBookmark: (bookmarkId: Long) -> Unit = {},
  onSaveNow: (() -> Unit)? = null,
  onImportToEdit: (() -> Unit)? = null,
  onDeleteSave: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val coroutineScope = rememberCoroutineScope()

  var showRenameSaveDialog by rememberSaveable { mutableStateOf(false) }
  var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }
  var renamingBookmark by remember { mutableStateOf<FreeCanvasBookmark?>(null) }
  var lastRenamingBookmark by remember { mutableStateOf<FreeCanvasBookmark?>(null) }
  var deletingBookmark by remember { mutableStateOf<FreeCanvasBookmark?>(null) }
  var lastDeletingBookmark by remember { mutableStateOf<FreeCanvasBookmark?>(null) }
  var prevVisible by rememberSaveable { mutableStateOf(false) }

  if (visible && !prevVisible) {
    showRenameSaveDialog = false
    showDeleteConfirmDialog = false
    renamingBookmark = null
    deletingBookmark = null
  }
  prevVisible = visible

  LaunchedEffect(renamingBookmark) {
    if (renamingBookmark != null) {
      lastRenamingBookmark = renamingBookmark
    }
  }
  LaunchedEffect(deletingBookmark) {
    if (deletingBookmark != null) {
      lastDeletingBookmark = deletingBookmark
    }
  }

  val renameSaveVisibleState = remember { MutableTransitionState(false) }
  renameSaveVisibleState.targetState = visible && showRenameSaveDialog && !isPdfViewMode
  val renameBookmarkVisibleState = remember { MutableTransitionState(false) }
  renameBookmarkVisibleState.targetState = visible && renamingBookmark != null
  val deleteBookmarkVisibleState = remember { MutableTransitionState(false) }
  deleteBookmarkVisibleState.targetState = visible && deletingBookmark != null
  val deleteConfirmVisibleState = remember { MutableTransitionState(false) }
  deleteConfirmVisibleState.targetState = visible && showDeleteConfirmDialog && !isPdfViewMode

  val renameSaveShowing =
    renameSaveVisibleState.currentState || renameSaveVisibleState.targetState
  val renameBookmarkShowing =
    renameBookmarkVisibleState.currentState || renameBookmarkVisibleState.targetState
  val deleteBookmarkShowing =
    deleteBookmarkVisibleState.currentState || deleteBookmarkVisibleState.targetState
  val deleteConfirmShowing =
    deleteConfirmVisibleState.currentState || deleteConfirmVisibleState.targetState
  val nestedModalShowing =
    renameSaveShowing || renameBookmarkShowing || deleteBookmarkShowing || deleteConfirmShowing

  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val nestedTransitioning =
    (renameSaveVisibleState.currentState != renameSaveVisibleState.targetState) ||
      (renameBookmarkVisibleState.currentState != renameBookmarkVisibleState.targetState) ||
      (deleteBookmarkVisibleState.currentState != deleteBookmarkVisibleState.targetState) ||
      (deleteConfirmVisibleState.currentState != deleteConfirmVisibleState.targetState)

  val blurEnabled = !disableBlur && canvasBackdrop != null
  val nestedBackdrop = if (!disableBlur) rememberBackdropCaptureState() else null

  val mainBackProgress = remember { Animatable(0f) }
  val renameSaveBackProgress = remember { Animatable(0f) }
  val renameBookmarkBackProgress = remember { Animatable(0f) }
  val deleteBookmarkBackProgress = remember { Animatable(0f) }
  val deleteBackProgress = remember { Animatable(0f) }

  val listScrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val nestedScrollConnection = rememberSwipeDownNestedScrollConnection(swipeState)

  LaunchedEffect(visible) {
    if (visible) {
      mainBackProgress.snapTo(0f)
      renameSaveBackProgress.snapTo(0f)
      renameBookmarkBackProgress.snapTo(0f)
      deleteBookmarkBackProgress.snapTo(0f)
      deleteBackProgress.snapTo(0f)
    }
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) mainBackProgress.snapTo(0f)
  }
  LaunchedEffect(renameSaveShowing) {
    if (!renameSaveShowing) renameSaveBackProgress.snapTo(0f)
  }
  LaunchedEffect(renameBookmarkShowing) {
    if (!renameBookmarkShowing) renameBookmarkBackProgress.snapTo(0f)
  }
  LaunchedEffect(deleteBookmarkShowing) {
    if (!deleteBookmarkShowing) deleteBookmarkBackProgress.snapTo(0f)
  }
  LaunchedEffect(deleteConfirmShowing) {
    if (!deleteConfirmShowing) deleteBackProgress.snapTo(0f)
  }

  val anyPredictiveRunning =
    mainBackProgress.isRunning ||
      renameSaveBackProgress.isRunning ||
      renameBookmarkBackProgress.isRunning ||
      deleteBookmarkBackProgress.isRunning ||
      deleteBackProgress.isRunning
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
            nestedBackdrop?.invalidate()
          }
        }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(
      enabled =
        visible &&
          !showRenameSaveDialog &&
          renamingBookmark == null &&
          deletingBookmark == null &&
          !showDeleteConfirmDialog
    ) { progress ->
      try {
        progress.collect { backEvent ->
          mainBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) canvasBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = SaveInfoAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          mainBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = SaveInfoDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && showRenameSaveDialog && !isPdfViewMode) { progress ->
      try {
        progress.collect { backEvent ->
          renameSaveBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) nestedBackdrop?.invalidate()
        }
        coroutineScope.launch {
          renameSaveBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveInfoAccelerateEasing),
          )
        }
        showRenameSaveDialog = false
      } catch (e: CancellationException) {
        coroutineScope.launch {
          renameSaveBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveInfoDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && renamingBookmark != null) { progress ->
      try {
        progress.collect { backEvent ->
          renameBookmarkBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) nestedBackdrop?.invalidate()
        }
        coroutineScope.launch {
          renameBookmarkBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveInfoAccelerateEasing),
          )
        }
        renamingBookmark = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          renameBookmarkBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveInfoDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackImeDismissHandler(
      enabled = visible && ((showRenameSaveDialog && !isPdfViewMode) || renamingBookmark != null),
    )

    PredictiveBackHandler(enabled = visible && deletingBookmark != null) { progress ->
      try {
        progress.collect { backEvent ->
          deleteBookmarkBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) nestedBackdrop?.invalidate()
        }
        coroutineScope.launch {
          deleteBookmarkBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveInfoAccelerateEasing),
          )
        }
        deletingBookmark = null
      } catch (e: CancellationException) {
        coroutineScope.launch {
          deleteBookmarkBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveInfoDecelerateEasing),
          )
        }
        throw e
      }
    }

    PredictiveBackHandler(enabled = visible && showDeleteConfirmDialog && !isPdfViewMode) { progress ->
      try {
        progress.collect { backEvent ->
          deleteBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (!disableBlur) nestedBackdrop?.invalidate()
        }
        coroutineScope.launch {
          deleteBackProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = SaveInfoAccelerateEasing),
          )
        }
        showDeleteConfirmDialog = false
      } catch (e: CancellationException) {
        coroutineScope.launch {
          deleteBackProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = SaveInfoDecelerateEasing),
          )
        }
        throw e
      }
    }
  } else {
    androidx.activity.compose.BackHandler(
      enabled =
        visible &&
          !showRenameSaveDialog &&
          renamingBookmark == null &&
          deletingBookmark == null &&
          !showDeleteConfirmDialog
    ) {
      onDismiss()
    }
    androidx.activity.compose.BackHandler(
      enabled = visible && showRenameSaveDialog && !isPdfViewMode
    ) {
      showRenameSaveDialog = false
    }
    androidx.activity.compose.BackHandler(enabled = visible && renamingBookmark != null) {
      renamingBookmark = null
    }
    androidx.activity.compose.BackHandler(enabled = visible && deletingBookmark != null) {
      deletingBookmark = null
    }
    androidx.activity.compose.BackHandler(
      enabled = visible && showDeleteConfirmDialog && !isPdfViewMode
    ) {
      showDeleteConfirmDialog = false
    }
  }

  val safeTotalPages = totalPages.coerceAtLeast(1)
  val safeCurrentPage = currentPage.coerceIn(1, safeTotalPages)
  val isCurrentBookmarked =
    if (isInfiniteCanvas) {
      bookmarks.any {
        it.isCoordinate && it.coordX == currentCoordX && it.coordY == currentCoordY
      }
    } else {
      bookmarks.any { !it.isCoordinate && it.pageNumber == safeCurrentPage }
    }
  val resolvedTitle =
    slot?.name?.takeIf { it.isNotBlank() }
      ?: uiState.temporarySaveName?.takeIf { !isPdfViewMode && it.isNotBlank() }
      ?: uiState.pdfViewDisplayName?.takeIf { it.isNotBlank() }
      ?: stringResource(R.string.free_canvas_title)
  val isPdfDoc = isPdfViewMode || slot?.isPdfDocument == true || uiState.isViewingPdf

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureBackdrop(
            state = nestedBackdrop,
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
            animationSpec = tween(200, easing = SaveInfoAccelerateEasing),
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
                  val dy = swipeState.offsetPx
                  val totalY = (if (p > 0f) p * size.height * 0.45f else 0f) + dy
                  if (totalY > 0.01f) translationY = totalY
                  if (dy > 0.01f) {
                    val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                  }
                }
                .pointerInput(Unit) { detectTapGestures {} }
                .testTag("free_canvas_save_info_popup"),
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
                modifier = Modifier.fillMaxWidth().swipeDownDismissHandle(swipeState),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  ) {
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(40.dp).testTag("save_info_header_icon"),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Rounded.Save,
                          contentDescription = null,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                    Text(
                      text = resolvedTitle,
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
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
                        .testTag("save_info_close_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.cd_canvas_close),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                thickness = 1.dp,
                modifier = Modifier.testTag("save_info_header_divider"),
              )

              Column(
                modifier =
                  Modifier.weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(nestedScrollConnection)
                    .verticalScrollEdgeFade(listScrollState)
                    .verticalScroll(listScrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // 1. Save group
                SaveInfoGroupCard(
                  title = stringResource(R.string.free_canvas_save_info_group_save),
                  icon = Icons.Rounded.Save,
                  blurEnabled = blurEnabled,
                  testTag = "save_info_group_save",
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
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
                      isEmptySlot = slot == null,
                      textPaletteColors = uiState.textPaletteColors,
                      importedFonts = uiState.importedFonts,
                      fallbackTextFont = uiState.defaultTextFont,
                      fallbackCustomFontId = uiState.defaultCustomFontId,
                      previewSize = 86.dp,
                      modifier = Modifier.testTag("save_info_preview"),
                    )

                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Text(
                          text = resolvedTitle,
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f).testTag("save_info_name_text"),
                        )
                        if (!isPdfViewMode) {
                          val renameInteraction = remember { MutableInteractionSource() }
                          val renameTactile =
                            rememberTactileMotion(renameInteraction, pressedScale = 0.88f)
                          val renameCd = stringResource(R.string.free_canvas_save_info_cd_rename)
                          IconButton(
                            onClick = {
                              renameTactile.triggerClickBounce()
                              showRenameSaveDialog = true
                            },
                            interactionSource = renameInteraction,
                            modifier =
                              Modifier.size(48.dp)
                                .tactileScale(renameTactile)
                                .semantics { contentDescription = renameCd }
                                .testTag("save_info_rename_button"),
                          ) {
                            Icon(
                              imageVector = Icons.Rounded.Edit,
                              contentDescription = null,
                              tint = MaterialTheme.colorScheme.primary,
                              modifier = Modifier.size(18.dp),
                            )
                          }
                        }
                      }

                      if (isPdfViewMode) {
                        val storageSummary =
                          pdfStoragePath?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.free_canvas_pdf_view_path_fallback)
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = storageSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("save_info_pdf_path"),
                          )
                        }
                      } else {
                        val badgeContainerColor =
                          if (isPdfDoc) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.58f)
                          } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
                          }
                        val badgeContentColor =
                          if (isPdfDoc) MaterialTheme.colorScheme.onTertiaryContainer
                          else MaterialTheme.colorScheme.onPrimaryContainer
                        val badgeBorderColor =
                          if (isPdfDoc) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                          else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        val badgeLabel =
                          if (isPdfDoc) stringResource(R.string.free_canvas_save_type_pdf)
                          else stringResource(R.string.free_canvas_save_type_canvas)
                        Surface(
                          shape = RoundedCornerShape(8.dp),
                          color = badgeContainerColor,
                          contentColor = badgeContentColor,
                          border = BorderStroke(0.8.dp, badgeBorderColor),
                          modifier = Modifier.testTag("save_info_type_badge"),
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                          ) {
                            if (isPdfDoc) {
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
                    }
                  }
                  if (!isPdfViewMode && onSaveNow != null) {
                    val saveNowInteraction = remember { MutableInteractionSource() }
                    val saveNowTactile =
                      rememberTactileMotion(saveNowInteraction, pressedScale = 0.96f)
                    Button(
                      onClick = {
                        saveNowTactile.triggerClickBounce()
                        onSaveNow()
                      },
                      interactionSource = saveNowInteraction,
                      shape = RoundedCornerShape(16.dp),
                      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .tactileScale(saveNowTactile)
                          .testTag("save_info_save_now_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      SingleLineAutoSizeText(
                        text = stringResource(R.string.free_canvas_save_now),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                    }
                    AnimatedVisibility(
                      visible = isTemporarySave,
                      enter = fadeIn(tween(200, easing = LinearOutSlowInEasing)),
                      exit = fadeOut(tween(280, easing = FastOutSlowInEasing)),
                    ) {
                      Text(
                        text = stringResource(R.string.free_canvas_save_info_temporary_save),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(top = 2.dp)
                            .testTag("save_info_temporary_save_label"),
                      )
                    }
                  } else if (isPdfViewMode && onImportToEdit != null) {
                    val importToEditInteraction = remember { MutableInteractionSource() }
                    val importToEditTactile =
                      rememberTactileMotion(importToEditInteraction, pressedScale = 0.96f)
                    Button(
                      onClick = {
                        importToEditTactile.triggerClickBounce()
                        onDismiss()
                        onImportToEdit()
                      },
                      interactionSource = importToEditInteraction,
                      shape = RoundedCornerShape(16.dp),
                      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .tactileScale(importToEditTactile)
                          .testTag("save_info_import_to_edit_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      SingleLineAutoSizeText(
                        text = stringResource(R.string.quick_actions_import_to_edit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                    }
                  }
                }

                // 2. Page / Location & Bookmarks group (placed above Export)
                SaveInfoGroupCard(
                  title =
                    stringResource(
                      if (isInfiniteCanvas) R.string.free_canvas_save_info_group_location
                      else R.string.free_canvas_save_info_group_page
                    ),
                  icon =
                    if (isInfiniteCanvas) Icons.Rounded.MyLocation
                    else Icons.Rounded.Description,
                  blurEnabled = blurEnabled,
                  testTag = if (isInfiniteCanvas) "save_info_group_location" else "save_info_group_page",
                ) {
                  var pageText by remember(visible) { mutableStateOf(safeCurrentPage.toString()) }
                  var pageInputFocused by remember { mutableStateOf(false) }

                  LaunchedEffect(safeCurrentPage, visible) {
                    if (!pageInputFocused || !visible) {
                      pageText = safeCurrentPage.toString()
                    }
                  }

                  val commitPageInput = {
                    val parsed = pageText.trim().toIntOrNull()
                    if (parsed != null && parsed in 1..safeTotalPages) {
                      onJumpToPage(parsed)
                      pageText = parsed.toString()
                    } else if (parsed != null) {
                      val clamped = parsed.coerceIn(1, safeTotalPages)
                      onJumpToPage(clamped)
                      pageText = clamped.toString()
                    } else {
                      pageText = safeCurrentPage.toString()
                    }
                  }

                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (isInfiniteCanvas) {
                        Text(
                          text = stringResource(R.string.free_canvas_save_info_current_coords),
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.weight(1f),
                        )
                        Surface(
                          shape = CircleShape,
                          color = MaterialTheme.colorScheme.secondaryContainer,
                          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                          Text(
                            text = "($currentCoordX,$currentCoordY)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier =
                              Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("save_info_current_coords_label"),
                          )
                        }
                      } else {
                        Text(
                          text = stringResource(R.string.free_canvas_save_info_page_number),
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.weight(1f),
                        )

                        OutlinedTextField(
                          value = pageText,
                          onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() }.take(6)
                            pageText = filtered
                            val parsed = filtered.toIntOrNull()
                            if (parsed != null && parsed in 1..safeTotalPages && parsed != safeCurrentPage) {
                              onJumpToPage(parsed)
                            }
                          },
                          singleLine = true,
                          textStyle =
                            MaterialTheme.typography.bodyMedium.copy(
                              fontWeight = FontWeight.Bold,
                              textAlign = TextAlign.Center,
                            ),
                          keyboardOptions =
                            KeyboardOptions(
                              keyboardType = KeyboardType.Number,
                              imeAction = ImeAction.Done,
                            ),
                          keyboardActions =
                            KeyboardActions(
                              onDone = {
                                commitPageInput()
                                focusManager.clearFocus()
                              }
                            ),
                          shape = RoundedCornerShape(12.dp),
                          modifier =
                            Modifier.width(74.dp)
                              .onFocusChanged { fs ->
                                val wasFocused = pageInputFocused
                                pageInputFocused = fs.isFocused
                                if (wasFocused && !fs.isFocused) {
                                  commitPageInput()
                                }
                              }
                              .testTag("save_info_page_number_input"),
                        )

                        Text(
                          text =
                            stringResource(
                              R.string.free_canvas_save_info_page_total,
                              safeTotalPages,
                            ),
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.testTag("save_info_page_total_label"),
                        )
                      }

                      val bmInteraction = remember { MutableInteractionSource() }
                      val bmTactile = rememberTactileMotion(bmInteraction, pressedScale = 0.88f)
                      val bmCd =
                        stringResource(
                          when {
                            isInfiniteCanvas && isCurrentBookmarked ->
                              R.string.free_canvas_save_info_cd_bookmark_coord_remove
                            isInfiniteCanvas ->
                              R.string.free_canvas_save_info_cd_bookmark_coord_add
                            isCurrentBookmarked ->
                              R.string.free_canvas_save_info_cd_bookmark_remove
                            else ->
                              R.string.free_canvas_save_info_cd_bookmark_add
                          }
                        )
                      IconButton(
                        onClick = {
                          bmTactile.triggerClickBounce()
                          focusManager.clearFocus()
                          if (isInfiniteCanvas) {
                            onToggleCoordBookmark(currentCoordX, currentCoordY)
                          } else {
                            onToggleBookmark(safeCurrentPage)
                          }
                        },
                        interactionSource = bmInteraction,
                        modifier =
                          Modifier.size(48.dp)
                            .tactileScale(bmTactile)
                            .semantics { contentDescription = bmCd }
                            .testTag("save_info_bookmark_toggle_button"),
                      ) {
                        Icon(
                          imageVector =
                            if (isCurrentBookmarked) Icons.Rounded.Bookmark
                            else Icons.Rounded.BookmarkBorder,
                          contentDescription = null,
                          tint =
                            if (isCurrentBookmarked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }

                    HorizontalDivider(
                      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    Text(
                      text = stringResource(R.string.free_canvas_save_info_bookmarks),
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (bookmarks.isEmpty()) {
                      Text(
                        text =
                          stringResource(
                            if (isInfiniteCanvas) R.string.free_canvas_save_info_bookmarks_coords_empty
                            else R.string.free_canvas_save_info_bookmarks_empty
                          ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                          Modifier.padding(vertical = 4.dp).testTag("save_info_bookmarks_empty"),
                      )
                    } else {
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        for (bookmark in bookmarks) {
                          val rowShape = RoundedCornerShape(14.dp)
                          val rowInteraction = remember(bookmark.id) { MutableInteractionSource() }
                          val rowTactile =
                            rememberTactileMotion(rowInteraction, pressedScale = 0.97f)
                          val isCurrentBookmark =
                            if (bookmark.isCoordinate) {
                              isInfiniteCanvas &&
                                bookmark.coordX == currentCoordX &&
                                bookmark.coordY == currentCoordY
                            } else {
                              !isInfiniteCanvas && bookmark.pageNumber == safeCurrentPage
                            }
                          Surface(
                            shape = rowShape,
                            color =
                              if (isCurrentBookmark) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                              } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                              },
                            border =
                              BorderStroke(
                                width = 1.dp,
                                color =
                                  if (isCurrentBookmark) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                  } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                  },
                              ),
                            modifier = Modifier.fillMaxWidth().tactileScale(rowTactile),
                          ) {
                            Row(
                              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                              Row(
                                modifier =
                                  Modifier.weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(rowShape)
                                    .combinedClickable(
                                      interactionSource = rowInteraction,
                                      indication = LocalIndication.current,
                                      role = Role.Button,
                                      onClick = {
                                        rowTactile.triggerClickBounce()
                                        if (bookmark.isCoordinate) {
                                          onJumpToCoord(bookmark.coordX, bookmark.coordY)
                                        } else {
                                          onJumpToPage(bookmark.pageNumber)
                                        }
                                        onDismiss()
                                      },
                                      onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        rowTactile.triggerClickBounce(performHaptic = false)
                                        renamingBookmark = bookmark
                                      },
                                    )
                                    .padding(vertical = 10.dp)
                                    .testTag("save_info_bookmark_item_${bookmark.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                              ) {
                                Icon(
                                  imageVector = Icons.Rounded.Bookmark,
                                  contentDescription = null,
                                  tint = MaterialTheme.colorScheme.primary,
                                  modifier = Modifier.size(18.dp),
                                )
                                Text(
                                  text = bookmark.name,
                                  style = MaterialTheme.typography.bodyMedium,
                                  fontWeight = FontWeight.SemiBold,
                                  color = MaterialTheme.colorScheme.onSurface,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                  modifier = Modifier.weight(1f),
                                )
                                Surface(
                                  shape = CircleShape,
                                  color = MaterialTheme.colorScheme.secondaryContainer,
                                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                  Text(
                                    text =
                                      if (bookmark.isCoordinate) {
                                        bookmark.formatCoordTag()
                                      } else {
                                        stringResource(
                                          R.string.free_canvas_save_info_bookmark_default_name,
                                          bookmark.pageNumber,
                                        )
                                      },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier =
                                      Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        .testTag("save_info_bookmark_tag_${bookmark.id}"),
                                  )
                                }
                              }

                              val renameBmInteraction =
                                remember(bookmark.id) { MutableInteractionSource() }
                              val renameBmTactile =
                                rememberTactileMotion(renameBmInteraction, pressedScale = 0.88f)
                              val renameBmCd =
                                stringResource(R.string.free_canvas_save_info_cd_rename_bookmark)
                              IconButton(
                                onClick = {
                                  renameBmTactile.triggerClickBounce()
                                  renamingBookmark = bookmark
                                },
                                interactionSource = renameBmInteraction,
                                modifier =
                                  Modifier.size(48.dp)
                                    .tactileScale(renameBmTactile)
                                    .semantics { contentDescription = renameBmCd }
                                    .testTag("save_info_rename_bookmark_${bookmark.id}"),
                              ) {
                                Icon(
                                  imageVector = Icons.Rounded.Edit,
                                  contentDescription = null,
                                  tint = MaterialTheme.colorScheme.primary,
                                  modifier = Modifier.size(18.dp),
                                )
                              }

                              val delBmInteraction =
                                remember(bookmark.id) { MutableInteractionSource() }
                              val delBmTactile =
                                rememberTactileMotion(delBmInteraction, pressedScale = 0.88f)
                              val delBmCd =
                                stringResource(R.string.free_canvas_save_info_cd_delete_bookmark)
                              IconButton(
                                onClick = {
                                  delBmTactile.triggerClickBounce()
                                  deletingBookmark = bookmark
                                },
                                interactionSource = delBmInteraction,
                                modifier =
                                  Modifier.size(48.dp)
                                    .tactileScale(delBmTactile)
                                    .semantics { contentDescription = delBmCd }
                                    .testTag("save_info_delete_bookmark_${bookmark.id}"),
                              ) {
                                Icon(
                                  imageVector = Icons.Rounded.DeleteOutline,
                                  contentDescription = null,
                                  tint = MaterialTheme.colorScheme.error,
                                  modifier = Modifier.size(20.dp),
                                )
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }

                // 3. Export group
                SaveInfoGroupCard(
                  title = stringResource(R.string.free_canvas_save_info_group_export),
                  icon = Icons.Rounded.Download,
                  blurEnabled = blurEnabled,
                  testTag = "save_info_group_export",
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    val imgInteraction = remember { MutableInteractionSource() }
                    val imgTactile = rememberTactileMotion(imgInteraction, pressedScale = 0.96f)
                    FilledTonalButton(
                      onClick = {
                        imgTactile.triggerClickBounce()
                        onExportAsImage()
                      },
                      interactionSource = imgInteraction,
                      shape = RoundedCornerShape(16.dp),
                      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .tactileScale(imgTactile)
                          .testTag("save_info_export_image_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      SingleLineAutoSizeText(
                        text = stringResource(R.string.free_canvas_export_as_image),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                    }

                    if (showPdfExport) {
                      val pdfInteraction = remember { MutableInteractionSource() }
                      val pdfTactile = rememberTactileMotion(pdfInteraction, pressedScale = 0.96f)
                      FilledTonalButton(
                        onClick = {
                          pdfTactile.triggerClickBounce()
                          onExportAsPdf()
                        },
                        interactionSource = pdfInteraction,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier =
                          Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .tactileScale(pdfTactile)
                            .testTag("save_info_export_pdf_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.PictureAsPdf,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SingleLineAutoSizeText(
                          text = stringResource(R.string.free_canvas_export_as_pdf),
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.Bold,
                          textAlign = TextAlign.Center,
                          modifier = Modifier.weight(1f, fill = false),
                        )
                      }
                    }

                    val fileInteraction = remember { MutableInteractionSource() }
                    val fileTactile = rememberTactileMotion(fileInteraction, pressedScale = 0.96f)
                    FilledTonalButton(
                      onClick = {
                        fileTactile.triggerClickBounce()
                        onExportAsFile()
                      },
                      interactionSource = fileInteraction,
                      shape = RoundedCornerShape(16.dp),
                      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .tactileScale(fileTactile)
                          .testTag("save_info_export_file_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      SingleLineAutoSizeText(
                        text = stringResource(R.string.free_canvas_export_as_file),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                    }
                  }
                }

                // 4. Danger Zone group (normal saved mode only)
                if (!isPdfViewMode) {
                  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                  val mutedDeleteBg =
                    if (isDarkSurface) Color(0xFF4F2B2D) else Color(0xFFDFB8BA)
                  val mutedDeleteContent =
                    if (isDarkSurface) Color(0xFFFFDAD9) else Color(0xFF5F1418)

                  SaveInfoGroupCard(
                    title = stringResource(R.string.free_canvas_save_info_group_danger),
                    icon = Icons.Rounded.Warning,
                    iconContainerColor = mutedDeleteBg.copy(alpha = 0.45f),
                    iconContentColor = mutedDeleteContent,
                    blurEnabled = blurEnabled,
                    testTag = "save_info_group_danger",
                  ) {
                    val deleteInteraction = remember { MutableInteractionSource() }
                    val deleteTactile =
                      rememberTactileMotion(deleteInteraction, pressedScale = 0.96f)
                    Button(
                      onClick = {
                        deleteTactile.triggerClickBounce()
                        showDeleteConfirmDialog = true
                      },
                      interactionSource = deleteInteraction,
                      shape = CircleShape,
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = mutedDeleteBg,
                          contentColor = mutedDeleteContent,
                        ),
                      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .tactileScale(deleteTactile)
                          .testTag("save_info_delete_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      SingleLineAutoSizeText(
                        text = stringResource(R.string.free_canvas_action_delete),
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
        }
      }
    }

    // Nested: Rename Save Dialog
    if (renameSaveShowing) {
      AnimatedVisibility(
        visibleState = renameSaveVisibleState,
        enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = SaveInfoAccelerateEasing)),
      ) {
        val backVal = renameSaveBackProgress.value.coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f))
              )
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { showRenameSaveDialog = false },
              )
        )
      }

      AnimatedVisibility(
        visibleState = renameSaveVisibleState,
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
            animationSpec = tween(180, easing = SaveInfoAccelerateEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        FreeCanvasRenameSlotDialog(
          slotKey = (slot?.id ?: 0L).toInt(),
          initialName = resolvedTitle,
          disableBlur = disableBlur,
          backdrop = nestedBackdrop,
          backProgress = renameSaveBackProgress.value.coerceIn(0f, 1f),
          onDismiss = { showRenameSaveDialog = false },
          onSaveName = { edited ->
            val cleaned = edited.trim().ifEmpty { resolvedTitle }
            onRenameSave(cleaned)
            showRenameSaveDialog = false
          },
        )
      }
    }

    // Nested: Rename Bookmark Dialog
    if (renameBookmarkShowing) {
      val targetBm = renamingBookmark ?: lastRenamingBookmark
      if (targetBm != null) {
        AnimatedVisibility(
          visibleState = renameBookmarkVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = SaveInfoAccelerateEasing)),
        ) {
          val backVal = renameBookmarkBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { renamingBookmark = null },
                )
          )
        }

        AnimatedVisibility(
          visibleState = renameBookmarkVisibleState,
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
              animationSpec = tween(180, easing = SaveInfoAccelerateEasing),
            ),
          modifier = Modifier.fillMaxSize(),
        ) {
          FreeCanvasRenameSlotDialog(
            slotKey = targetBm.id.toInt(),
            initialName = targetBm.name,
            disableBlur = disableBlur,
            backdrop = nestedBackdrop,
            backProgress = renameBookmarkBackProgress.value.coerceIn(0f, 1f),
            onDismiss = { renamingBookmark = null },
            onSaveName = { edited ->
              onRenameBookmark(targetBm.id, edited)
              renamingBookmark = null
            },
            titleText = stringResource(R.string.free_canvas_save_info_rename_bookmark_title),
            fieldLabel = stringResource(R.string.free_canvas_save_info_rename_bookmark_label),
          )
        }
      }
    }

    // Nested: Delete Bookmark Confirmation Dialog
    if (deleteBookmarkShowing) {
      val targetBm = deletingBookmark ?: lastDeletingBookmark
      if (targetBm != null) {
        AnimatedVisibility(
          visibleState = deleteBookmarkVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = SaveInfoAccelerateEasing)),
        ) {
          val backVal = deleteBookmarkBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { deletingBookmark = null },
                )
          )
        }

        AnimatedVisibility(
          visibleState = deleteBookmarkVisibleState,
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
              animationSpec = tween(180, easing = SaveInfoAccelerateEasing),
            ),
          modifier = Modifier.fillMaxSize(),
        ) {
          FreeCanvasDeleteConfirmDialog(
            slotName = targetBm.name,
            disableBlur = disableBlur,
            backdrop = nestedBackdrop,
            backProgress = deleteBookmarkBackProgress.value.coerceIn(0f, 1f),
            onCancel = { deletingBookmark = null },
            onConfirmDelete = {
              onDeleteBookmark(targetBm.id)
              deletingBookmark = null
            },
            titleOverride = stringResource(R.string.free_canvas_save_info_delete_bookmark_title),
            subtitleOverride =
              stringResource(R.string.free_canvas_save_info_delete_bookmark_message, targetBm.name),
            dialogTag = "save_info_delete_bookmark_dialog",
            noButtonTag = "save_info_delete_bookmark_no_button",
          )
        }
      }
    }

    // Nested: Delete Confirmation Dialog
    if (deleteConfirmShowing) {
      AnimatedVisibility(
        visibleState = deleteConfirmVisibleState,
        enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
        exit = fadeOut(tween(130, easing = SaveInfoAccelerateEasing)),
      ) {
        val backVal = deleteBackProgress.value.coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Color.Black.copy(alpha = (0.35f * (1f - 0.72f * backVal)).coerceIn(0f, 0.35f))
              )
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { showDeleteConfirmDialog = false },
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
            animationSpec = tween(180, easing = SaveInfoAccelerateEasing),
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        FreeCanvasDeleteConfirmDialog(
          slotName = resolvedTitle,
          disableBlur = disableBlur,
          backdrop = nestedBackdrop,
          backProgress = deleteBackProgress.value.coerceIn(0f, 1f),
          onCancel = { showDeleteConfirmDialog = false },
          onConfirmDelete = {
            showDeleteConfirmDialog = false
            onDeleteSave()
          },
        )
      }
    }
  }
}

@Composable
private fun SaveInfoGroupCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  blurEnabled: Boolean,
  testTag: String,
  iconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
  iconContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color =
      MaterialTheme.colorScheme.surfaceContainer.copy(
        alpha = if (blurEnabled) 0.86f else 1f
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val titleColor =
        if (iconContentColor != MaterialTheme.colorScheme.onSecondaryContainer) {
          iconContentColor
        } else {
          MaterialTheme.colorScheme.onSurface
        }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(11.dp),
          color = iconContainerColor,
          contentColor = iconContentColor,
          modifier = Modifier.size(32.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = titleColor,
        )
      }
      content()
    }
  }
}
