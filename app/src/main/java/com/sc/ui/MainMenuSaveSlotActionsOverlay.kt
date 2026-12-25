package com.sc.ui

import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sc.R
import com.sc.freecanvas.DCF_FILE_EXTENSION
import com.sc.freecanvas.DEFAULT_EXPORT_LOCATION_DISPLAY
import com.sc.freecanvas.FreeCanvasDeleteConfirmDialog
import com.sc.freecanvas.FreeCanvasExportFormatDialog
import com.sc.freecanvas.FreeCanvasExportProgressToast
import com.sc.freecanvas.FreeCanvasExportResult
import com.sc.freecanvas.FreeCanvasExportShareDialog
import com.sc.freecanvas.FreeCanvasPdfExportConfirmDialog
import com.sc.freecanvas.FreeCanvasRenameSlotDialog
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasSlotActionsDialog
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.exportFreeCanvasSlotToDcf
import com.sc.freecanvas.exportFreeCanvasSlotToPdf
import com.sc.freecanvas.exportFreeCanvasSlotToPng
import com.sc.ui.components.BackdropCaptureState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MainMenuSaveSlotActionsOverlay(
  actionSlotIndex: Int?,
  onActionSlotIndexChanged: (Int?) -> Unit,
  freeCanvasState: FreeCanvasUiState,
  freeCanvasRepository: FreeCanvasRepository,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onOpenPdfAsViewOnly: (Long) -> Unit,
  onAnyDialogActiveChanged: (Boolean) -> Unit = {},
  onAnyTransitioningChanged: (Boolean) -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var lastActionIdx by remember { mutableIntStateOf(0) }
  if (actionSlotIndex != null) lastActionIdx = actionSlotIndex

  var renamingSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastRenameIdx by remember { mutableIntStateOf(0) }
  if (renamingSlotIndex != null) lastRenameIdx = renamingSlotIndex!!

  var exportFormatSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastExportFormatIdx by remember { mutableIntStateOf(0) }
  if (exportFormatSlotIndex != null) lastExportFormatIdx = exportFormatSlotIndex!!

  var pdfConfirmSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastPdfConfirmIdx by remember { mutableIntStateOf(0) }
  if (pdfConfirmSlotIndex != null) lastPdfConfirmIdx = pdfConfirmSlotIndex!!

  var pendingDeleteSlotIndex by remember { mutableStateOf<Int?>(null) }
  var lastDeleteIdx by remember { mutableIntStateOf(0) }
  if (pendingDeleteSlotIndex != null) lastDeleteIdx = pendingDeleteSlotIndex!!

  var pendingShareResult by remember { mutableStateOf<FreeCanvasExportResult?>(null) }
  var lastShareResult by remember { mutableStateOf<FreeCanvasExportResult?>(null) }
  if (pendingShareResult != null) lastShareResult = pendingShareResult

  val actionsVisibleState =
    remember { MutableTransitionState(false) }.apply { targetState = actionSlotIndex != null }
  val renameVisibleState =
    remember { MutableTransitionState(false) }.apply { targetState = renamingSlotIndex != null }
  val exportFormatVisibleState =
    remember { MutableTransitionState(false) }.apply {
      targetState = exportFormatSlotIndex != null
    }
  val pdfConfirmVisibleState =
    remember { MutableTransitionState(false) }.apply { targetState = pdfConfirmSlotIndex != null }
  val deleteVisibleState =
    remember { MutableTransitionState(false) }.apply {
      targetState = pendingDeleteSlotIndex != null
    }
  val shareVisibleState =
    remember { MutableTransitionState(false) }.apply { targetState = pendingShareResult != null }

  val actionsActive = actionsVisibleState.currentState || actionsVisibleState.targetState
  val renameActive = renameVisibleState.currentState || renameVisibleState.targetState
  val exportFormatActive =
    exportFormatVisibleState.currentState || exportFormatVisibleState.targetState
  val pdfConfirmActive = pdfConfirmVisibleState.currentState || pdfConfirmVisibleState.targetState
  val deleteActive = deleteVisibleState.currentState || deleteVisibleState.targetState
  val shareActive = shareVisibleState.currentState || shareVisibleState.targetState
  val anyDialogActive =
    actionsActive || renameActive || exportFormatActive || pdfConfirmActive || deleteActive || shareActive
  val anyDialogTransitioning =
    (actionsVisibleState.currentState != actionsVisibleState.targetState) ||
      (renameVisibleState.currentState != renameVisibleState.targetState) ||
      (exportFormatVisibleState.currentState != exportFormatVisibleState.targetState) ||
      (pdfConfirmVisibleState.currentState != pdfConfirmVisibleState.targetState) ||
      (deleteVisibleState.currentState != deleteVisibleState.targetState) ||
      (shareVisibleState.currentState != shareVisibleState.targetState)
  LaunchedEffect(anyDialogActive) { onAnyDialogActiveChanged(anyDialogActive) }
  LaunchedEffect(anyDialogTransitioning) { onAnyTransitioningChanged(anyDialogTransitioning) }

  val actionsBack = remember { Animatable(0f) }
  val renameBack = remember { Animatable(0f) }
  val exportFormatBack = remember { Animatable(0f) }
  val pdfConfirmBack = remember { Animatable(0f) }
  val deleteBack = remember { Animatable(0f) }
  val shareBack = remember { Animatable(0f) }

  LaunchedEffect(actionSlotIndex) { if (actionSlotIndex != null) actionsBack.snapTo(0f) }
  LaunchedEffect(renamingSlotIndex) { if (renamingSlotIndex != null) renameBack.snapTo(0f) }
  LaunchedEffect(exportFormatSlotIndex) {
    if (exportFormatSlotIndex != null) exportFormatBack.snapTo(0f)
  }
  LaunchedEffect(pdfConfirmSlotIndex) { if (pdfConfirmSlotIndex != null) pdfConfirmBack.snapTo(0f) }
  LaunchedEffect(pendingDeleteSlotIndex) { if (pendingDeleteSlotIndex != null) deleteBack.snapTo(0f) }
  LaunchedEffect(pendingShareResult) { if (pendingShareResult != null) shareBack.snapTo(0f) }

  val exportProgressFlow = remember { MutableStateFlow<Float?>(null) }
  val exportProgress by exportProgressFlow.collectAsState()

  val launchExportPng: (Int) -> Unit = { idx ->
    val slot = freeCanvasRepository.state.value.saveSlots.getOrNull(idx)
    if (slot != null) {
      val snapshot = freeCanvasRepository.state.value
      scope.launch {
        exportProgressFlow.value = 0.02f
        val result =
          try {
            withContext(Dispatchers.IO) {
              exportFreeCanvasSlotToPng(
                context = context,
                slot = slot,
                uiState = snapshot,
                targetPdfPageIndex = 0,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
            }
          } finally {
            exportProgressFlow.value = null
          }
        if (result.success && result.displayName != null) {
          pendingShareResult = result
        } else {
          Toast.makeText(
              context,
              context.getString(R.string.free_canvas_export_failed_toast),
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }
    }
  }

  val launchExportPdf: (Int) -> Unit = { idx ->
    val slot = freeCanvasRepository.state.value.saveSlots.getOrNull(idx)
    if (slot != null) {
      val snapshot = freeCanvasRepository.state.value
      scope.launch {
        exportProgressFlow.value = 0.02f
        val result =
          try {
            withContext(Dispatchers.IO) {
              exportFreeCanvasSlotToPdf(
                context = context,
                slot = slot,
                uiState = snapshot,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
            }
          } finally {
            exportProgressFlow.value = null
          }
        if (result.success && result.displayName != null) {
          pendingShareResult = result
        } else {
          Toast.makeText(
              context,
              context.getString(R.string.free_canvas_export_failed_toast),
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }
    }
  }

  val launchExportDcf: (Int) -> Unit = { idx ->
    val slot = freeCanvasRepository.state.value.saveSlots.getOrNull(idx)
    if (slot != null) {
      val snapshot = freeCanvasRepository.state.value
      scope.launch {
        exportProgressFlow.value = 0.02f
        val result =
          try {
            withContext(Dispatchers.IO) {
              exportFreeCanvasSlotToDcf(
                context = context,
                slot = slot,
                uiState = snapshot,
                onProgress = { prog -> exportProgressFlow.value = prog.coerceIn(0f, 1f) },
              )
            }
          } finally {
            exportProgressFlow.value = null
          }
        if (result.success && result.displayName != null) {
          pendingShareResult = result
        } else {
          Toast.makeText(
              context,
              context.getString(R.string.free_canvas_export_failed_toast),
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }
    }
  }

  @Composable
  fun ModalLayer(
    visibleState: MutableTransitionState<Boolean>,
    backProgress: Animatable<Float, *>,
    onDismiss: () -> Unit,
    isTopEnabled: Boolean,
    content: @Composable (Float) -> Unit,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      PredictiveBackHandler(enabled = isTopEnabled) { progress ->
        try {
          progress.collect { backEvent ->
            backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
            screenBackdrop?.invalidateConsumers()
          }
          scope.launch {
            backProgress.animateTo(1f, tween(115, easing = FastOutSlowInEasing))
          }
          onDismiss()
        } catch (e: CancellationException) {
          scope.launch {
            backProgress.animateTo(0f, tween(150, easing = LinearOutSlowInEasing))
          }
          throw e
        }
      }
    } else {
      BackHandler(enabled = isTopEnabled, onBack = onDismiss)
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val bv = backProgress.value.coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (0.35f * (1f - 0.72f * bv)).coerceIn(0f, 0.35f)))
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
              stiffness = 410f,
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
      content(backProgress.value.coerceIn(0f, 1f))
    }
  }

  if (actionsActive) {
    val activeIdx = actionSlotIndex ?: lastActionIdx
    val activeSlot = freeCanvasState.saveSlots.getOrNull(activeIdx)
    val activeName =
      activeSlot?.name?.ifBlank { stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1) }
        ?: stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1)
    Box(modifier = Modifier.fillMaxSize().zIndex(14f)) {
      ModalLayer(
        visibleState = actionsVisibleState,
        backProgress = actionsBack,
        onDismiss = { onActionSlotIndexChanged(null) },
        isTopEnabled =
          actionSlotIndex != null &&
            renamingSlotIndex == null &&
            exportFormatSlotIndex == null &&
            pdfConfirmSlotIndex == null &&
            pendingDeleteSlotIndex == null &&
            pendingShareResult == null,
      ) { bp ->
        FreeCanvasSlotActionsDialog(
          slotIndex = activeIdx,
          slot = activeSlot,
          slotName = activeName,
          uiState = freeCanvasState,
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onDismiss = { onActionSlotIndexChanged(null) },
          onOpenAsViewOnly =
            if (activeSlot?.isPdfDocument == true) {
              {
                val targetId = activeSlot.id
                onActionSlotIndexChanged(null)
                onOpenPdfAsViewOnly(targetId)
              }
            } else {
              null
            },
          onRename = {
            onActionSlotIndexChanged(null)
            renamingSlotIndex = activeIdx
          },
          onExport = {
            onActionSlotIndexChanged(null)
            exportFormatSlotIndex = activeIdx
          },
          onRequestDelete = {
            onActionSlotIndexChanged(null)
            pendingDeleteSlotIndex = activeIdx
          },
        )
      }
    }
  }

  if (renameActive) {
    val activeIdx = renamingSlotIndex ?: lastRenameIdx
    val activeInitial =
      freeCanvasState.saveSlots.getOrNull(activeIdx)?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1)
    Box(modifier = Modifier.fillMaxSize().zIndex(15f)) {
      ModalLayer(
        visibleState = renameVisibleState,
        backProgress = renameBack,
        onDismiss = { renamingSlotIndex = null },
        isTopEnabled = renamingSlotIndex != null,
      ) { bp ->
        FreeCanvasRenameSlotDialog(
          slotKey = activeIdx,
          initialName = activeInitial,
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onDismiss = { renamingSlotIndex = null },
          onSaveName = { edited ->
            val finalName = edited.trim().ifEmpty { "Save ${activeIdx + 1}" }
            if (activeIdx in freeCanvasState.saveSlots.indices) {
              freeCanvasRepository.renameSaveSlot(activeIdx, finalName)
            }
            renamingSlotIndex = null
          },
        )
      }
    }
  }

  if (exportFormatActive) {
    val activeIdx = exportFormatSlotIndex ?: lastExportFormatIdx
    val activeSlot = freeCanvasState.saveSlots.getOrNull(activeIdx)
    val activeName =
      activeSlot?.name?.ifBlank { stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1) }
        ?: stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1)
    Box(modifier = Modifier.fillMaxSize().zIndex(15f)) {
      ModalLayer(
        visibleState = exportFormatVisibleState,
        backProgress = exportFormatBack,
        onDismiss = { exportFormatSlotIndex = null },
        isTopEnabled = exportFormatSlotIndex != null && pdfConfirmSlotIndex == null,
      ) { bp ->
        FreeCanvasExportFormatDialog(
          slotName = activeName,
          isPdfSlot = activeSlot?.isPdfDocument == true,
          showPdfExport = activeSlot?.isInfiniteCanvas != true,
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onDismiss = { exportFormatSlotIndex = null },
          onExportAsImage = {
            exportFormatSlotIndex = null
            launchExportPng(activeIdx)
          },
          onExportAsPdf = {
            exportFormatSlotIndex = null
            if (activeSlot?.isPdfDocument == true) {
              pdfConfirmSlotIndex = activeIdx
            } else {
              launchExportPdf(activeIdx)
            }
          },
          onExportAsFile = {
            exportFormatSlotIndex = null
            launchExportDcf(activeIdx)
          },
        )
      }
    }
  }

  if (pdfConfirmActive) {
    val activeIdx = pdfConfirmSlotIndex ?: lastPdfConfirmIdx
    val activeName =
      freeCanvasState.saveSlots.getOrNull(activeIdx)?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1)
    Box(modifier = Modifier.fillMaxSize().zIndex(16f)) {
      ModalLayer(
        visibleState = pdfConfirmVisibleState,
        backProgress = pdfConfirmBack,
        onDismiss = { pdfConfirmSlotIndex = null },
        isTopEnabled = pdfConfirmSlotIndex != null,
      ) { bp ->
        FreeCanvasPdfExportConfirmDialog(
          slotName = activeName,
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onDismiss = { pdfConfirmSlotIndex = null },
          onConfirmExport = {
            pdfConfirmSlotIndex = null
            launchExportPdf(activeIdx)
          },
        )
      }
    }
  }

  if (deleteActive) {
    val activeIdx = pendingDeleteSlotIndex ?: lastDeleteIdx
    val activeName =
      freeCanvasState.saveSlots.getOrNull(activeIdx)?.name
        ?: stringResource(R.string.free_canvas_slot_default_name, activeIdx + 1)
    Box(modifier = Modifier.fillMaxSize().zIndex(15f)) {
      ModalLayer(
        visibleState = deleteVisibleState,
        backProgress = deleteBack,
        onDismiss = { pendingDeleteSlotIndex = null },
        isTopEnabled = pendingDeleteSlotIndex != null,
      ) { bp ->
        FreeCanvasDeleteConfirmDialog(
          slotName = activeName,
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onCancel = { pendingDeleteSlotIndex = null },
          onConfirmDelete = {
            pendingDeleteSlotIndex = null
            freeCanvasRepository.deleteSaveSlot(activeIdx)
          },
        )
      }
    }
  }

  val activeShare = pendingShareResult ?: lastShareResult
  if (shareActive && activeShare != null) {
    Box(modifier = Modifier.fillMaxSize().zIndex(17f)) {
      ModalLayer(
        visibleState = shareVisibleState,
        backProgress = shareBack,
        onDismiss = { pendingShareResult = null },
        isTopEnabled = pendingShareResult != null,
      ) { bp ->
        FreeCanvasExportShareDialog(
          fileName = activeShare.displayName ?: "Canvas.$DCF_FILE_EXTENSION",
          destinationDisplay = activeShare.destinationDisplay ?: DEFAULT_EXPORT_LOCATION_DISPLAY,
          isImage = activeShare.isImage,
          isPdf = activeShare.mimeType == "application/pdf",
          disableBlur = disableBlur,
          backdrop = screenBackdrop,
          backProgress = bp,
          onDismiss = { pendingShareResult = null },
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
                  else -> context.getString(R.string.free_canvas_share_chooser_title)
                }
              runCatching { context.startActivity(Intent.createChooser(sendIntent, chooserTitle)) }
            }
            pendingShareResult = null
          },
        )
      }
    }
  }

  if (exportProgress != null) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().zIndex(18f)) {
      val isLandscapeLayout = maxWidth > maxHeight
      val toastTopDp = if (isLandscapeLayout) 14.dp else 74.dp
      FreeCanvasExportProgressToast(
        progress = exportProgress,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .then(if (isLandscapeLayout) Modifier else Modifier.statusBarsPadding())
            .padding(top = toastTopDp),
      )
    }
  }
}
