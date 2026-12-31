package com.sc.ui

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import android.view.DragAndDropPermissions
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import com.sc.freecanvas.FreeCanvasImageStorage
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sc.BuildConfig
import com.sc.R
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.ExternalDcfImportModal
import com.sc.freecanvas.ExternalImageChoiceModal
import com.sc.freecanvas.ExternalPdfChoiceModal
import com.sc.freecanvas.ExternalXmlRestoreModal
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.freecanvas.FreeCanvasDeleteFontConfirmDialog
import com.sc.freecanvas.FreeCanvasGestureDefaults
import com.sc.freecanvas.FreeCanvasHandwritingModelDeleteDialog
import com.sc.freecanvas.FreeCanvasHandwritingModelDownloadDialog
import com.sc.freecanvas.FreeCanvasHost
import com.sc.freecanvas.FreeCanvasImportKind
import com.sc.freecanvas.FreeCanvasNewDialog
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.HandwritingLanguage
import com.sc.freecanvas.HandwritingModelDownloadController
import com.sc.freecanvas.HandwritingModelDownloadState
import com.sc.freecanvas.HandwritingModelStatusStore
import com.sc.freecanvas.ImportedFontFamily
import com.sc.freecanvas.deriveDisplayPathFromTreeUri
import com.sc.freecanvas.readAndDecodeDcfPackageUri
import com.sc.drawing.GestureFingerGroup
import com.sc.ui.components.AnimatedColorPickerModal
import com.sc.ui.components.GestureConfiguratorModal
import com.sc.ui.components.LocalBlurEnabled
import com.sc.ui.components.LocalEnhancedBlurEnabled
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.watercanvas.WaterCanvasAudio
import com.sc.watercanvas.WaterCanvasHost
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import com.sc.watercanvas.prepareWaterCanvasSnapshot
import com.sc.watercanvas.renderPreparedWaterCanvasSnapshot
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScreenCanvasScreen(
  uiState: DrawingUiState,
  hasOverlayPermission: Boolean,
  onRequestOverlayPermission: () -> Unit,
  onToggleOverlay: () -> Unit,
  onSelectDirection: (OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
  onSelectSize: (OverlaySize) -> Unit,
  onSelectTransparency: (OverlayTransparency) -> Unit,
  onToggleDoubleClickToCollapse: (Boolean) -> Unit = {},
  onToggleAutoCollapseOverlay: (Boolean) -> Unit = {},
  onBrushSizeChange: (Float) -> Unit,
  onHighlightSizeChange: (Float) -> Unit,
  onHighlightOpacityChange: (Int) -> Unit,
  onUpdatePaletteColor: (Int, Color) -> Unit,
  onResetPaletteColor: (Int) -> Unit,
  onUpdateHighlightPaletteColor: (Int, Color) -> Unit,
  onResetHighlightPaletteColor: (Int) -> Unit,
  onSelectOverlayColor: (Color) -> Unit = {},
  onSelectOverlayHighlightColor: (Color) -> Unit = {},
  onToggleStrokeEraser: (Boolean) -> Unit = {},
  onEraserSizeChange: (Float) -> Unit = {},
  onSaveGestureBindings: (Map<GestureTrigger, GestureAction>) -> Unit = {},
  onToggleShapeAutoCorrection: (Boolean) -> Unit = {},
  onToggleAlignToEightAxis: (Boolean) -> Unit = {},
  onToggleOverlayMathFunctionsDetection: (Boolean) -> Unit = {},
  onToggleScreenAlwaysOn: (Boolean) -> Unit = {},
  onToggleAutoHideTopBarInFreeCanvas: (Boolean) -> Unit = {},
  onToggleRotateScreenIndependently: (Boolean) -> Unit = {},
  onToggleDisableBlur: (Boolean) -> Unit = {},
  onToggleEnhancedBlur: (Boolean) -> Unit = {},
  onToggleFastStartup: (Boolean) -> Unit = {},
  onSelectAppLanguage: (com.sc.drawing.AppLanguage) -> Unit = {},
  onSetSyncSettingsEnabled: (Boolean) -> Unit = {},
  onUnlockEasterEgg: () -> Unit = {},
  onToggleEasterEgg: (Boolean) -> Unit = {},
  onSetEasterEggState: (Boolean?, Boolean?) -> Unit = { _, enabled ->
    if (enabled != null) onToggleEasterEgg(enabled)
  },
  onForgetEasterEgg: () -> Unit = {},
  onResetAllSettings: () -> Unit = {},
  onStopActiveOverlay: () -> Unit = {},
  onCloseApp: () -> Unit = {},
  onHidePortraitStatusBarChanged: (Boolean) -> Unit = {},
  onWaterCanvasActiveChanged: (Boolean) -> Unit = {},
  openFreeCanvasShortcutTrigger: Int = 0,
  openWaterCanvasShortcutTrigger: Int = 0,
  pendingExternalPdfChoice: PendingExternalPdfChoice? = null,
  onDismissExternalPdfChoice: () -> Unit = {},
  pendingExternalXmlRestore: PendingExternalXmlRestore? = null,
  onDismissExternalXmlRestore: () -> Unit = {},
  onConsumeExternalXmlRestore: () -> PendingExternalXmlRestore? = { null },
  pendingExternalDcfImport: PendingExternalDcfImport? = null,
  onDismissExternalDcfImport: () -> Unit = {},
  onConfirmExternalDcfImport: () -> Unit = {},
  pendingExternalImageChoice: PendingExternalImageChoice? = null,
  onDismissExternalImageChoice: () -> Unit = {},
  onConfirmExternalImageChoice: (Boolean) -> Unit = {},
  onChooseViewExternalPdf: () -> Unit = {},
  onChooseEditExternalPdf: () -> Unit = {},
  onStageDroppedPdfUris: (suspend (List<Uri>) -> Boolean)? = null,
  freeCanvasUiState: FreeCanvasUiState? = null,
  freeCanvasRepository: FreeCanvasRepository? = null,
  waterCanvasUiState: WaterCanvasUiState? = null,
  waterCanvasRepository: WaterCanvasRepository? = null,
) {
  var editingPaletteRequest by remember { mutableStateOf<MenuPaletteEditRequest?>(null) }
  var gestureConfiguratorScope by remember { mutableStateOf<MenuSettingsScope?>(null) }
  var lastGestureScope by remember { mutableStateOf(MenuSettingsScope.OVERLAY) }
  if (gestureConfiguratorScope != null) {
    lastGestureScope = gestureConfiguratorScope!!
  }
  var showResetConfirm by remember { mutableStateOf(false) }
  var showSyncConfirm by remember { mutableStateOf(false) }
  var showForgetEasterEggConfirm by remember { mutableStateOf(false) }
  var showFreeCanvasNewDialog by remember { mutableStateOf(false) }
  var mainMenuActionSlotIndex by remember { mutableStateOf<Int?>(null) }
  var mainMenuSaveActionsActive by remember { mutableStateOf(false) }
  var mainMenuSaveActionsTransitioning by remember { mutableStateOf(false) }
  var showImportExportDialog by remember { mutableStateOf(false) }
  var showAdaptiveTextColorInfo by remember { mutableStateOf(false) }
  var pendingSettingsImportErrors by remember { mutableStateOf<List<SettingsImportError>?>(null) }
  var isDragHoveringFiles by remember { mutableStateOf(false) }
  var pendingDropBatch by remember { mutableStateOf<ParsedDropBatch?>(null) }
  var lastDropBatch by remember { mutableStateOf<ParsedDropBatch?>(null) }
  if (pendingDropBatch != null) {
    lastDropBatch = pendingDropBatch
  }
  var isProcessingDropImport by remember { mutableStateOf(false) }
  var activeDropPermissions by remember { mutableStateOf<DragAndDropPermissions?>(null) }
  val dropPopupVisibleState = remember { MutableTransitionState(false) }
  dropPopupVisibleState.targetState = pendingDropBatch != null
  val dropPopupActive = dropPopupVisibleState.currentState || dropPopupVisibleState.targetState
  var lastSettingsImportErrors by remember { mutableStateOf<List<SettingsImportError>>(emptyList()) }
  if (pendingSettingsImportErrors != null) {
    lastSettingsImportErrors = pendingSettingsImportErrors!!
  }
  var showSearchPopup by remember { mutableStateOf(false) }
  var searchPopupActive by remember { mutableStateOf(false) }
  var searchPopupTransitioning by remember { mutableStateOf(false) }
  var searchPopupQuery by rememberSaveable("main_menu_settings_search_query") { mutableStateOf("") }
  var searchPillOriginBounds by remember { mutableStateOf<Rect?>(null) }
  var menuImportKind by remember { mutableStateOf(FreeCanvasImportKind.NONE) }
  var pendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  var lastPendingDeleteFont by remember { mutableStateOf<ImportedFontFamily?>(null) }
  if (pendingDeleteFont != null) {
    lastPendingDeleteFont = pendingDeleteFont
  }
  var menuHandwritingModelDownloadState by remember {
    mutableStateOf<HandwritingModelDownloadState>(HandwritingModelDownloadState.Idle)
  }
  var lastMenuHandwritingDialogState by remember {
    mutableStateOf<HandwritingModelDownloadState>(HandwritingModelDownloadState.ConfirmRequired())
  }
  if (menuHandwritingModelDownloadState !is HandwritingModelDownloadState.Idle) {
    lastMenuHandwritingDialogState = menuHandwritingModelDownloadState
  }
  var menuHandwritingDownloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
  var pendingEnableMathAfterMenuDownload by remember { mutableStateOf(false) }
  var pendingEnableOverlayMathAfterMenuDownload by remember { mutableStateOf(false) }
  var menuHandwritingCheckGeneration by remember { mutableStateOf(0) }
  var menuPendingDeleteHandwritingLang by remember { mutableStateOf<HandwritingLanguage?>(null) }
  var menuLastDeleteHandwritingLang by remember { mutableStateOf(HandwritingLanguage.ENGLISH) }
  if (menuPendingDeleteHandwritingLang != null) {
    menuLastDeleteHandwritingLang = menuPendingDeleteHandwritingLang!!
  }
  val menuHwDownloadVisibleState = remember { MutableTransitionState(false) }
  val menuHwDeleteVisibleState = remember { MutableTransitionState(false) }
  menuHwDownloadVisibleState.targetState =
    menuHandwritingModelDownloadState !is HandwritingModelDownloadState.Idle
  menuHwDeleteVisibleState.targetState = menuPendingDeleteHandwritingLang != null
  val gestureModalVisibleState = remember { MutableTransitionState(false) }
  val colorPickerVisibleState = remember { MutableTransitionState(false) }
  val resetConfirmVisibleState = remember { MutableTransitionState(false) }
  val syncConfirmVisibleState = remember { MutableTransitionState(false) }
  val forgetConfirmVisibleState = remember { MutableTransitionState(false) }
  val freeCanvasNewVisibleState = remember { MutableTransitionState(false) }
  val importExportVisibleState = remember { MutableTransitionState(false) }
  val settingsImportErrorsVisibleState = remember { MutableTransitionState(false) }
  val adaptiveTextColorInfoVisibleState = remember { MutableTransitionState(false) }
  val deleteFontVisibleState = remember { MutableTransitionState(false) }
  val externalPdfChoiceVisibleState = remember { MutableTransitionState(false) }
  var lastPendingExternalPdfSummary by remember { mutableStateOf("") }
  if (pendingExternalPdfChoice != null) {
    lastPendingExternalPdfSummary = pendingExternalPdfChoice.summaryName
  }
  val externalXmlRestoreVisibleState = remember { MutableTransitionState(false) }
  var lastPendingExternalXmlFileName by remember { mutableStateOf("") }
  if (pendingExternalXmlRestore != null) {
    lastPendingExternalXmlFileName = pendingExternalXmlRestore.fileName
  }
  val externalDcfImportVisibleState = remember { MutableTransitionState(false) }
  var lastPendingExternalDcfSummary by remember { mutableStateOf("") }
  if (pendingExternalDcfImport != null) {
    lastPendingExternalDcfSummary = pendingExternalDcfImport.summaryName
  }
  val externalImageChoiceVisibleState = remember { MutableTransitionState(false) }
  var lastPendingExternalImageSummary by remember { mutableStateOf("") }
  if (pendingExternalImageChoice != null) {
    lastPendingExternalImageSummary = pendingExternalImageChoice.summaryName
  }
  gestureModalVisibleState.targetState = gestureConfiguratorScope != null
  colorPickerVisibleState.targetState = editingPaletteRequest != null
  resetConfirmVisibleState.targetState = showResetConfirm
  syncConfirmVisibleState.targetState = showSyncConfirm
  forgetConfirmVisibleState.targetState = showForgetEasterEggConfirm
  freeCanvasNewVisibleState.targetState = showFreeCanvasNewDialog
  importExportVisibleState.targetState = showImportExportDialog
  settingsImportErrorsVisibleState.targetState = pendingSettingsImportErrors != null
  adaptiveTextColorInfoVisibleState.targetState = showAdaptiveTextColorInfo
  deleteFontVisibleState.targetState = pendingDeleteFont != null
  externalPdfChoiceVisibleState.targetState = pendingExternalPdfChoice != null
  externalXmlRestoreVisibleState.targetState = pendingExternalXmlRestore != null
  externalDcfImportVisibleState.targetState = pendingExternalDcfImport != null
  externalImageChoiceVisibleState.targetState = pendingExternalImageChoice != null

  val effectiveFreeCanvasRepo =
    freeCanvasRepository ?: remember { FreeCanvasRepository.createForTesting() }
  val effectiveWaterCanvasRepo =
    waterCanvasRepository ?: remember { WaterCanvasRepository.createForTesting() }
  val systemDarkTheme = isSystemInDarkTheme()
  val easterEggActive = uiState.easterEggDiscovered && uiState.easterEggEnabled
  val initialShortcutOpen = openFreeCanvasShortcutTrigger > 0
  val initialWaterShortcutOpen = openWaterCanvasShortcutTrigger > 0 && !initialShortcutOpen
  var freeCanvasVisible by rememberSaveable { mutableStateOf(initialShortcutOpen) }
  LaunchedEffect(effectiveFreeCanvasRepo) {
    effectiveFreeCanvasRepo.expediteInitialLoad()
  }
  LaunchedEffect(systemDarkTheme, freeCanvasVisible, effectiveFreeCanvasRepo) {
    if (!freeCanvasVisible) {
      effectiveFreeCanvasRepo.updateSystemDarkTheme(systemDarkTheme)
    }
  }
  val mainMenuFreeCanvasState: FreeCanvasUiState =
    if (freeCanvasUiState != null) {
      freeCanvasUiState
    } else {
      val menuFreeCanvasFlow =
        remember(effectiveFreeCanvasRepo) {
          effectiveFreeCanvasRepo.state.distinctUntilChanged { old, new ->
            old.saveSlots == new.saveSlots &&
              old.activeSaveSlotId == new.activeSaveSlotId &&
              old.isDarkTheme == new.isDarkTheme &&
              old.lightBackgroundColor == new.lightBackgroundColor &&
              old.darkBackgroundColor == new.darkBackgroundColor &&
              old.activeBackgroundOverride == new.activeBackgroundOverride &&
              old.pageDecoration == new.pageDecoration &&
              old.pageDecorationType == new.pageDecorationType &&
              old.overlayDirection == new.overlayDirection &&
              old.horizontalLeftToRight == new.horizontalLeftToRight &&
              old.overlaySize == new.overlaySize &&
              old.overlayTransparency == new.overlayTransparency &&
              old.doubleClickToCollapseEnabled == new.doubleClickToCollapseEnabled &&
              old.autoCollapseOverlayEnabled == new.autoCollapseOverlayEnabled &&
              old.savedBrushThicknessPx == new.savedBrushThicknessPx &&
              old.paletteColors == new.paletteColors &&
              old.savedHighlightThicknessPx == new.savedHighlightThicknessPx &&
              old.highlightOpacityPercent == new.highlightOpacityPercent &&
              old.highlightPaletteColors == new.highlightPaletteColors &&
              old.textFontSizeWorld == new.textFontSizeWorld &&
              old.selectedTextColorIndex == new.selectedTextColorIndex &&
              old.checkboxCheckedLineStyle == new.checkboxCheckedLineStyle &&
              old.textPaletteColors == new.textPaletteColors &&
              old.defaultTextFont == new.defaultTextFont &&
              old.defaultCustomFontId == new.defaultCustomFontId &&
              old.importedFonts == new.importedFonts &&
              old.eraserThicknessPx == new.eraserThicknessPx &&
              old.strokeEraserEnabled == new.strokeEraserEnabled &&
              old.autoSaveEnabled == new.autoSaveEnabled &&
              old.autoSaveManualSavesOnly == new.autoSaveManualSavesOnly &&
              old.saveViewpointLocationEnabled == new.saveViewpointLocationEnabled &&
              old.preserveCanvasBackground == new.preserveCanvasBackground &&
              old.exportTreeUri == new.exportTreeUri &&
              old.exportLocationDisplay == new.exportLocationDisplay &&
              old.gestureBindings == new.gestureBindings &&
              old.shapeAutoCorrectionEnabled == new.shapeAutoCorrectionEnabled &&
              old.alignToEightAxisEnabled == new.alignToEightAxisEnabled &&
              old.mathFunctionsDetectionEnabled == new.mathFunctionsDetectionEnabled &&
              old.relativeSizeScaling == new.relativeSizeScaling &&
              old.isPdfViewMode == new.isPdfViewMode &&
              old.pdfViewOpenedFromInAppSave == new.pdfViewOpenedFromInAppSave
          }
        }
      val collectedFc by
        menuFreeCanvasFlow.collectAsStateWithLifecycle(
          initialValue = effectiveFreeCanvasRepo.state.value
        )
      collectedFc
    }
  var freeCanvasOpenDirectToken by rememberSaveable {
    mutableIntStateOf(if (initialShortcutOpen) 1 else 0)
  }
  var handledShortcutTrigger by rememberSaveable {
    mutableIntStateOf(openFreeCanvasShortcutTrigger)
  }
  var directWaterShortcutSession by rememberSaveable { mutableStateOf(initialWaterShortcutOpen) }
  var handledWaterShortcutTrigger by rememberSaveable {
    mutableIntStateOf(openWaterCanvasShortcutTrigger)
  }
  if (openFreeCanvasShortcutTrigger > handledShortcutTrigger) {
    handledShortcutTrigger = openFreeCanvasShortcutTrigger
    directWaterShortcutSession = false
    freeCanvasOpenDirectToken++
    freeCanvasVisible = true
  }
  if (openWaterCanvasShortcutTrigger > handledWaterShortcutTrigger) {
    handledWaterShortcutTrigger = openWaterCanvasShortcutTrigger
    freeCanvasVisible = false
    gestureConfiguratorScope = null
    editingPaletteRequest = null
    showResetConfirm = false
    showSyncConfirm = false
    showForgetEasterEggConfirm = false
    showFreeCanvasNewDialog = false
    pendingDeleteFont = null
    directWaterShortcutSession = true
  }
  val waterFeatureActive = easterEggActive || directWaterShortcutSession
  val allowWaterCanvasLoading =
    waterFeatureActive &&
      !freeCanvasVisible &&
      pendingExternalPdfChoice == null &&
      pendingExternalXmlRestore == null &&
      pendingExternalDcfImport == null &&
      pendingExternalImageChoice == null &&
      freeCanvasUiState?.isPdfViewMode != true
  LaunchedEffect(allowWaterCanvasLoading, effectiveWaterCanvasRepo) {
    if (allowWaterCanvasLoading) {
      effectiveWaterCanvasRepo.ensureLoaded()
    }
  }
  val activeWaterCanvasState: WaterCanvasUiState? =
    when {
      waterCanvasUiState != null -> waterCanvasUiState
      !allowWaterCanvasLoading -> null
      else -> {
        val chromeFilteredFlow =
          remember(effectiveWaterCanvasRepo) {
            effectiveWaterCanvasRepo.state.distinctUntilChanged { old, new ->
              old.levelNumber == new.levelNumber &&
                old.score == new.score &&
                old.difficulty == new.difficulty &&
                old.strokes.size == new.strokes.size &&
                old.phase == new.phase &&
                old.canvasBackgroundColor == new.canvasBackgroundColor &&
                old.pageDecoration == new.pageDecoration &&
                old.pageDecorationType == new.pageDecorationType &&
                old.glassRemovedFromPhysics == new.glassRemovedFromPhysics &&
                old.canUndo == new.canUndo &&
                old.canRedo == new.canRedo &&
                old.canReset == new.canReset &&
                old.canProceed == new.canProceed &&
                old.remainingInk == new.remainingInk &&
                old.activeBrushColor == new.activeBrushColor &&
                old.isDarkTheme == new.isDarkTheme
            }
          }
        val collectedWaterState by
          chromeFilteredFlow.collectAsStateWithLifecycle(
            initialValue = effectiveWaterCanvasRepo.state.value
          )
        collectedWaterState
      }
    }
  var freeCanvasButtonBounds by remember { mutableStateOf<Rect?>(null) }
  var freeCanvasOpenOriginBounds by remember { mutableStateOf<Rect?>(null) }
  var freeCanvasOpenOriginSlot by remember { mutableStateOf<com.sc.freecanvas.FreeCanvasSaveSlot?>(null) }
  var freeCanvasOpenOriginSlotIndex by remember { mutableIntStateOf(0) }
  var stickyTopBarBottomPx by remember { mutableFloatStateOf(0f) }
  var freeCanvasHostZIndex by remember { mutableFloatStateOf(10f) }
  var freeCanvasHostActive by remember { mutableStateOf(false) }
  var suppressMainTopBarForOutsideClose by remember { mutableStateOf(false) }
  var freeCanvasLiveTopBarSlideBlur by remember { mutableStateOf(false) }
  var freeCanvasTopBarSlideProgress by remember { mutableFloatStateOf(0f) }
  var freeCanvasCloseDrivingTopBar by remember { mutableStateOf(false) }
  var freeCanvasClosingButtonHidden by remember { mutableStateOf(false) }
  var waterSubModalBlockingBack by remember { mutableStateOf(false) }

  val context = LocalContext.current
  LaunchedEffect(Unit) {
    HandwritingModelStatusStore.refresh(context)
  }
  androidx.compose.runtime.DisposableEffect(Unit) {
    onDispose { menuHandwritingDownloadJob?.cancel() }
  }
  val view = LocalView.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val hasBackDispatcher = LocalOnBackPressedDispatcherOwner.current != null

  val triggerThresholdPx = with(density) { 92.dp.toPx() }
  val maxRawPullPx = with(density) { 340.dp.toPx() }
  val maxBayHeightDp = 164.dp
  val maxBayHeightPx = with(density) { maxBayHeightDp.toPx() }
  val stiffnessPullPx = with(density) { 180.dp.toPx() }
  var persistedWaterOpen by rememberSaveable { mutableStateOf(false) }

  val overscrollMotion =
    remember(triggerThresholdPx, maxRawPullPx, maxBayHeightPx, stiffnessPullPx) {
      OverscrollMotionState(
        triggerThresholdPx = triggerThresholdPx,
        maxRawPullPx = maxRawPullPx,
        maxBayHeightPx = maxBayHeightPx,
        stiffnessPullPx = stiffnessPullPx,
        initialOpen = (persistedWaterOpen || initialWaterShortcutOpen) && waterFeatureActive,
      )
    }
  LaunchedEffect(openWaterCanvasShortcutTrigger, directWaterShortcutSession) {
    if (openWaterCanvasShortcutTrigger > 0 && directWaterShortcutSession) {
      onStopActiveOverlay()
      overscrollMotion.isBackGestureActive = false
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.releaseReturnAnim.snapTo(0f)
      overscrollMotion.isEggReady = false
      overscrollMotion.hasActiveWaterSession = true
      overscrollMotion.target = WaterCanvasTarget.WATER
      overscrollMotion.transitionAnim.snapTo(1f)
      persistedWaterOpen = true
    }
  }
  var versionTapCount by remember(uiState.easterEggDiscovered) { mutableIntStateOf(0) }
  var lastVersionTapElapsedMs by remember(uiState.easterEggDiscovered) { mutableLongStateOf(0L) }
  var activeEasterEggToast by remember { mutableStateOf<Toast?>(null) }
  var landscapeBlockedToastSeq by remember { mutableIntStateOf(0) }
  var showLandscapeBlockedToast by remember { mutableStateOf(false) }

  LaunchedEffect(landscapeBlockedToastSeq) {
    if (landscapeBlockedToastSeq > 0) {
      showLandscapeBlockedToast = true
      delay(2400L)
      showLandscapeBlockedToast = false
    }
  }
  LaunchedEffect(isLandscape) {
    if (!isLandscape) {
      showLandscapeBlockedToast = false
    }
  }

  val showWaterCanvasLayer = waterFeatureActive && overscrollMotion.isWaterLayerVisible
  val waterCanvasInteractive = overscrollMotion.isWaterSettledInteractive
  val mountLiveWaterHost = waterCanvasInteractive || overscrollMotion.hasActiveWaterSession
  val isWaterTransitionChrome = overscrollMotion.isTransitionChromeActive
  val isWaterCanvasOnScreen =
    waterFeatureActive &&
      (overscrollMotion.target == WaterCanvasTarget.WATER || overscrollMotion.isWaterLayerVisible)
  LaunchedEffect(isWaterCanvasOnScreen) {
    onWaterCanvasActiveChanged(isWaterCanvasOnScreen)
  }
  androidx.compose.runtime.DisposableEffect(Unit) {
    onDispose { onWaterCanvasActiveChanged(false) }
  }
  var waterHostSettled by remember { mutableStateOf(false) }
  LaunchedEffect(mountLiveWaterHost, waterFeatureActive) {
    if (!mountLiveWaterHost || !waterFeatureActive) {
      waterHostSettled = false
    }
  }
  LaunchedEffect(waterCanvasInteractive, overscrollMotion.target) {
    if (overscrollMotion.target == WaterCanvasTarget.WATER && waterCanvasInteractive) {
      overscrollMotion.hasActiveWaterSession = true
      persistedWaterOpen = true
    } else if (overscrollMotion.target == WaterCanvasTarget.WATER) {
      persistedWaterOpen = true
    }
  }
  LaunchedEffect(systemDarkTheme, effectiveWaterCanvasRepo, allowWaterCanvasLoading) {
    if (allowWaterCanvasLoading) {
      effectiveWaterCanvasRepo.updateSystemDarkTheme(systemDarkTheme)
    }
  }

  LaunchedEffect(freeCanvasOpenDirectToken) {
    if (freeCanvasOpenDirectToken > 0) {
      onStopActiveOverlay()
    }
  }
  LaunchedEffect(freeCanvasUiState?.isPdfViewMode) {
    if (freeCanvasUiState?.isPdfViewMode == true && !freeCanvasVisible) {
      onStopActiveOverlay()
      freeCanvasOpenDirectToken++
      freeCanvasVisible = true
    }
  }

  val mainScrollState = rememberScrollState()
  var headerHeightPx by remember { mutableIntStateOf(0) }
  var stickyTopBarLeftWidthPx by remember { mutableIntStateOf(0) }
  val defaultTopBarTriggerPx = with(density) { 150.dp.toPx() }
  val topBarReservePx = if (isLandscape) 0f else with(density) { 84.dp.toPx() }
  val showStickyTopBar by remember(mainScrollState, headerHeightPx, defaultTopBarTriggerPx) {
    derivedStateOf {
      val threshold =
        if (headerHeightPx > 0) headerHeightPx * 0.80f else defaultTopBarTriggerPx
      mainScrollState.value.toFloat() >= threshold
    }
  }
  val isFramePacedCloseBar = freeCanvasCloseDrivingTopBar && showStickyTopBar
  val stickyTopBarAnim = remember { Animatable(0f) }
  var wasFramePacedCloseBar by remember { mutableStateOf(false) }
  val immediateSuppressForClose =
    suppressMainTopBarForOutsideClose ||
      (freeCanvasHostActive && !freeCanvasVisible && !freeCanvasLiveTopBarSlideBlur && !freeCanvasCloseDrivingTopBar)
  val stickyTopBarTarget =
    if (showStickyTopBar && (isFramePacedCloseBar || !immediateSuppressForClose)) 1f else 0f
  if (isFramePacedCloseBar) {
    SideEffect { wasFramePacedCloseBar = true }
  }
  LaunchedEffect(isFramePacedCloseBar, stickyTopBarTarget, isLandscape) {
    if (isFramePacedCloseBar) {
      return@LaunchedEffect
    }
    if (wasFramePacedCloseBar) {
      stickyTopBarAnim.snapTo(stickyTopBarTarget)
      wasFramePacedCloseBar = false
      return@LaunchedEffect
    }
    if (immediateSuppressForClose && stickyTopBarTarget == 0f) {
      stickyTopBarAnim.snapTo(0f)
      return@LaunchedEffect
    }
    val isEntering = stickyTopBarTarget > stickyTopBarAnim.value
    stickyTopBarAnim.animateTo(
      targetValue = stickyTopBarTarget,
      animationSpec =
        tween(
          durationMillis = if (isEntering) 160 else 130,
          easing = if (isEntering) StickyBarDecelerateEasing else StickyBarAccelerateEasing,
        ),
    )
  }
  val effectiveStickyTopBarProgress =
    when {
      isFramePacedCloseBar -> freeCanvasTopBarSlideProgress.coerceIn(0f, 1f)
      wasFramePacedCloseBar -> stickyTopBarTarget
      else -> stickyTopBarAnim.value.coerceIn(0f, 1f)
    }

  val gestureModalActive =
    gestureModalVisibleState.currentState || gestureModalVisibleState.targetState
  val colorPickerActive =
    colorPickerVisibleState.currentState || colorPickerVisibleState.targetState
  val resetConfirmActive =
    resetConfirmVisibleState.currentState || resetConfirmVisibleState.targetState
  val syncConfirmActive =
    syncConfirmVisibleState.currentState || syncConfirmVisibleState.targetState
  val forgetConfirmActive =
    forgetConfirmVisibleState.currentState || forgetConfirmVisibleState.targetState
  val freeCanvasNewActive =
    freeCanvasNewVisibleState.currentState || freeCanvasNewVisibleState.targetState
  val deleteFontActive =
    deleteFontVisibleState.currentState || deleteFontVisibleState.targetState
  val externalPdfChoiceActive =
    externalPdfChoiceVisibleState.currentState || externalPdfChoiceVisibleState.targetState
  val externalXmlRestoreActive =
    externalXmlRestoreVisibleState.currentState || externalXmlRestoreVisibleState.targetState
  val externalDcfImportActive =
    externalDcfImportVisibleState.currentState || externalDcfImportVisibleState.targetState
  val externalImageChoiceActive =
    externalImageChoiceVisibleState.currentState || externalImageChoiceVisibleState.targetState
  val stickyTopBarActive =
    isFramePacedCloseBar ||
      (wasFramePacedCloseBar && stickyTopBarTarget > 0.5f) ||
      stickyTopBarAnim.value > 0.001f ||
      stickyTopBarTarget > 0.5f
  val modalConsumerRefreshRunning =
    !uiState.disableBlur &&
      uiState.enhancedBlurEnabled &&
      ((gestureModalVisibleState.currentState != gestureModalVisibleState.targetState) ||
        (colorPickerVisibleState.currentState != colorPickerVisibleState.targetState) ||
        (resetConfirmVisibleState.currentState != resetConfirmVisibleState.targetState) ||
        (syncConfirmVisibleState.currentState != syncConfirmVisibleState.targetState) ||
        (forgetConfirmVisibleState.currentState != forgetConfirmVisibleState.targetState) ||
        (freeCanvasNewVisibleState.currentState != freeCanvasNewVisibleState.targetState) ||
        (importExportVisibleState.currentState != importExportVisibleState.targetState) ||
        (settingsImportErrorsVisibleState.currentState != settingsImportErrorsVisibleState.targetState) ||
        (adaptiveTextColorInfoVisibleState.currentState != adaptiveTextColorInfoVisibleState.targetState) ||
        (deleteFontVisibleState.currentState != deleteFontVisibleState.targetState) ||
        (externalPdfChoiceVisibleState.currentState != externalPdfChoiceVisibleState.targetState) ||
        (externalXmlRestoreVisibleState.currentState != externalXmlRestoreVisibleState.targetState) ||
        (externalDcfImportVisibleState.currentState != externalDcfImportVisibleState.targetState) ||
        (externalImageChoiceVisibleState.currentState != externalImageChoiceVisibleState.targetState) ||
        mainMenuSaveActionsTransitioning ||
        stickyTopBarAnim.isRunning ||
        searchPopupTransitioning)

  val importExportDialogActive =
    importExportVisibleState.currentState || importExportVisibleState.targetState
  val settingsImportErrorsActive =
    settingsImportErrorsVisibleState.currentState || settingsImportErrorsVisibleState.targetState
  val adaptiveTextColorInfoActive =
    adaptiveTextColorInfoVisibleState.currentState || adaptiveTextColorInfoVisibleState.targetState

  var freeCanvasUnsavedBackdropActive by remember { mutableStateOf(false) }
  val captureScreenForOverlayChrome =
    !uiState.disableBlur &&
      (gestureModalActive ||
        colorPickerActive ||
        resetConfirmActive ||
        syncConfirmActive ||
        forgetConfirmActive ||
        freeCanvasNewActive ||
        importExportDialogActive ||
        settingsImportErrorsActive ||
        adaptiveTextColorInfoActive ||
        deleteFontActive ||
        menuHwDownloadVisibleState.currentState ||
        menuHwDownloadVisibleState.targetState ||
        menuHwDeleteVisibleState.currentState ||
        menuHwDeleteVisibleState.targetState ||
        externalPdfChoiceActive ||
        externalXmlRestoreActive ||
        externalDcfImportActive ||
        externalImageChoiceActive ||
        mainMenuSaveActionsActive ||
        freeCanvasUnsavedBackdropActive ||
        searchPopupActive ||
        stickyTopBarActive ||
        isWaterTransitionChrome ||
        (waterCanvasInteractive && !waterHostSettled))
  val screenBackdrop =
    if (!uiState.disableBlur) rememberBackdropCaptureState() else null
  val topBarSlideBackdrop =
    if (!uiState.disableBlur) rememberBackdropCaptureState() else null
  val searchPopupBackdrop =
    if (!uiState.disableBlur) rememberBackdropCaptureState() else null
  LaunchedEffect(freeCanvasLiveTopBarSlideBlur, topBarSlideBackdrop) {
    if (freeCanvasLiveTopBarSlideBlur && topBarSlideBackdrop != null) {
      while (true) {
        withFrameNanos {
          topBarSlideBackdrop.invalidate()
          topBarSlideBackdrop.invalidateConsumers()
        }
      }
    }
  }

  LaunchedEffect(captureScreenForOverlayChrome, screenBackdrop) {
    if (captureScreenForOverlayChrome && screenBackdrop != null) {
      withFrameNanos { screenBackdrop.invalidate() }
      withFrameNanos { screenBackdrop.invalidateConsumers() }
    }
  }

  val dragDropBackdropActive = isDragHoveringFiles || dropPopupActive
  LaunchedEffect(searchPopupActive, dragDropBackdropActive, searchPopupBackdrop) {
    if ((searchPopupActive || dragDropBackdropActive) && searchPopupBackdrop != null) {
      withFrameNanos { searchPopupBackdrop.invalidate() }
      withFrameNanos { searchPopupBackdrop.invalidateConsumers() }
    }
  }

  LaunchedEffect(modalConsumerRefreshRunning, screenBackdrop, searchPopupBackdrop, searchPopupActive, dragDropBackdropActive) {
    if (modalConsumerRefreshRunning && (screenBackdrop != null || searchPopupBackdrop != null)) {
      while (true) {
        withFrameNanos {
          screenBackdrop?.invalidateConsumers()
          if (searchPopupActive || dragDropBackdropActive) {
            searchPopupBackdrop?.invalidateConsumers()
          }
        }
      }
    }
  }

  val backgroundColor = MaterialTheme.colorScheme.background
  val surfaceContainerLowColor = MaterialTheme.colorScheme.surfaceContainerLow
  val primaryColor = MaterialTheme.colorScheme.primary
  val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
  val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val onSecondaryColor = MaterialTheme.colorScheme.onSecondary
  val secondaryContainerColor = MaterialTheme.colorScheme.secondaryContainer
  val onSecondaryContainerColor = MaterialTheme.colorScheme.onSecondaryContainer
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
  val surfaceContainerHighColor = MaterialTheme.colorScheme.surfaceContainerHigh
  val surfaceContainerHighestColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val errorColor = MaterialTheme.colorScheme.error
  val tertiaryColor = MaterialTheme.colorScheme.tertiary
  val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
  val waterSnapshotWanted =
    allowWaterCanvasLoading || (waterFeatureActive && waterCanvasUiState != null)
  val waterTitleText =
    if (waterSnapshotWanted) stringResource(R.string.water_canvas_title) else ""
  val waterLevelText =
    if (waterSnapshotWanted && activeWaterCanvasState != null) {
      stringResource(R.string.water_canvas_level_label, activeWaterCanvasState.levelNumber)
    } else {
      ""
    }
  val waterScoreText =
    if (waterSnapshotWanted && activeWaterCanvasState != null) {
      stringResource(R.string.water_canvas_score_label, activeWaterCanvasState.score)
    } else {
      ""
    }
  val waterProceedText =
    if (waterSnapshotWanted) stringResource(R.string.water_canvas_proceed) else ""
  val waterTextMeasurer = if (waterSnapshotWanted) rememberTextMeasurer() else null
  val waterTypography = MaterialTheme.typography
  val screenGradientBrush =
    remember(backgroundColor, surfaceContainerLowColor) {
      Brush.verticalGradient(colors = listOf(backgroundColor, surfaceContainerLowColor))
    }
  val menuScope = rememberCoroutineScope()
  val menuExportFolderLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
      if (treeUri != null) {
        val flags =
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }
        val displayPath = deriveDisplayPathFromTreeUri(treeUri)
        effectiveFreeCanvasRepo.setExportLocation(treeUri.toString(), displayPath)
      }
    }
  val menuImportFontsLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
      if (uris.isNotEmpty()) {
        menuScope.launch {
          val result = withContext(Dispatchers.IO) { effectiveFreeCanvasRepo.importFonts(uris) }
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
          Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
      }
    }
  val menuImportPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        menuScope.launch {
          menuImportKind = FreeCanvasImportKind.PDF
          try {
            val imported = effectiveFreeCanvasRepo.importPdfFromUri(context, uri)
            if (imported != null) {
              showFreeCanvasNewDialog = false
              onStopActiveOverlay()
              freeCanvasOpenDirectToken++
              freeCanvasVisible = true
            } else {
              Toast.makeText(
                  context,
                  context.getString(R.string.free_canvas_import_pdf_failed_toast),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          } finally {
            menuImportKind = FreeCanvasImportKind.NONE
          }
        }
      }
    }
  val menuImportDcfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        menuScope.launch {
          menuImportKind = FreeCanvasImportKind.DCF
          val pkg =
            try {
              withContext(Dispatchers.IO) { readAndDecodeDcfPackageUri(context, uri) }
            } finally {
              menuImportKind = FreeCanvasImportKind.NONE
            }
          if (pkg != null) {
            showFreeCanvasNewDialog = false
            effectiveFreeCanvasRepo.beginDcfPackageImport(context, listOf(pkg), openFirst = true)
            onStopActiveOverlay()
            freeCanvasOpenDirectToken++
            freeCanvasVisible = true
          } else {
            Toast.makeText(
                context,
                context.getString(R.string.free_canvas_import_failed_toast),
                Toast.LENGTH_SHORT,
              )
              .show()
          }
        }
      }
    }

  val menuSettingsCallbacks =
    remember(
      effectiveFreeCanvasRepo,
      onToggleScreenAlwaysOn,
      onToggleAutoHideTopBarInFreeCanvas,
      onToggleRotateScreenIndependently,
      onToggleDisableBlur,
      onToggleEnhancedBlur,
      onToggleFastStartup,
      onSelectAppLanguage,
      onToggleEasterEgg,
      onSelectDirection,
      onToggleHorizontalLtr,
      onSelectSize,
      onSelectTransparency,
      onToggleDoubleClickToCollapse,
      onToggleAutoCollapseOverlay,
      onBrushSizeChange,
      onHighlightSizeChange,
      onHighlightOpacityChange,
      onEraserSizeChange,
      onToggleStrokeEraser,
      onToggleShapeAutoCorrection,
      onToggleAlignToEightAxis,
      onToggleOverlayMathFunctionsDetection,
      onSetSyncSettingsEnabled,
    ) {
      MenuSettingsCallbacks(
        onToggleScreenAlwaysOn = onToggleScreenAlwaysOn,
        onToggleAutoHideTopBarInFreeCanvas = onToggleAutoHideTopBarInFreeCanvas,
        onToggleRotateScreenIndependently = onToggleRotateScreenIndependently,
        onToggleDisableBlur = onToggleDisableBlur,
        onToggleEnhancedBlur = onToggleEnhancedBlur,
        onToggleFastStartup = onToggleFastStartup,
        onSelectAppLanguage = onSelectAppLanguage,
        onToggleEasterEgg = onToggleEasterEgg,
        onSelectOverlayDirection = onSelectDirection,
        onToggleOverlayHorizontalLtr = onToggleHorizontalLtr,
        onSelectOverlaySize = onSelectSize,
        onSelectOverlayTransparency = onSelectTransparency,
        onToggleOverlayDoubleClickToCollapse = onToggleDoubleClickToCollapse,
        onToggleOverlayAutoCollapseOverlay = onToggleAutoCollapseOverlay,
        onOverlayBrushSizeChange = onBrushSizeChange,
        onOverlayHighlightSizeChange = onHighlightSizeChange,
        onOverlayHighlightOpacityChange = onHighlightOpacityChange,
        onOverlayEraserSizeChange = onEraserSizeChange,
        onToggleOverlayStrokeEraser = onToggleStrokeEraser,
        onToggleOverlayShapeAutoCorrection = onToggleShapeAutoCorrection,
        onToggleOverlayAlignToEightAxis = onToggleAlignToEightAxis,
        onToggleOverlayMathFunctionsDetection = { enabled ->
          if (!enabled) {
            pendingEnableOverlayMathAfterMenuDownload = false
            onToggleOverlayMathFunctionsDetection(false)
          } else if (HandwritingModelStatusStore.hasChecked.value) {
            if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true)) {
              pendingEnableOverlayMathAfterMenuDownload = true
              menuHandwritingModelDownloadState =
                HandwritingModelDownloadState.ConfirmRequired(
                  availableLanguages = listOf(HandwritingLanguage.ENGLISH),
                  selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
                )
            } else {
              pendingEnableOverlayMathAfterMenuDownload = false
              onToggleOverlayMathFunctionsDetection(true)
            }
          } else {
            val gen = ++menuHandwritingCheckGeneration
            pendingEnableOverlayMathAfterMenuDownload = true
            menuHandwritingModelDownloadState = HandwritingModelDownloadState.Checking
            HandwritingModelStatusStore.refresh(context) { result ->
              if (gen != menuHandwritingCheckGeneration) return@refresh
              result
                .onSuccess { statusMap ->
                  val downloaded = statusMap.filterValues { it }.keys.toSet()
                  if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true, downloaded)) {
                    menuHandwritingModelDownloadState =
                      HandwritingModelDownloadState.ConfirmRequired(
                        availableLanguages = listOf(HandwritingLanguage.ENGLISH),
                        selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
                      )
                  } else {
                    pendingEnableOverlayMathAfterMenuDownload = false
                    menuHandwritingModelDownloadState = HandwritingModelDownloadState.Idle
                    onToggleOverlayMathFunctionsDetection(true)
                  }
                }
                .onFailure { error ->
                  menuHandwritingModelDownloadState =
                    HandwritingModelDownloadState.Failed(
                      reason = error.localizedMessage,
                      kind =
                        HandwritingModelDownloadController.classifyFailure(
                          error,
                          error.localizedMessage,
                        ),
                      retryLanguages = listOf(HandwritingLanguage.ENGLISH),
                    )
                }
            }
          }
        },
        onOpenOverlayGestures = { gestureConfiguratorScope = MenuSettingsScope.OVERLAY },
        onSelectFreeCanvasBg = { color ->
          effectiveFreeCanvasRepo.selectPresetBackgroundColor(color)
        },
        onOpenFreeCanvasBgPicker = {
          val defaultBg =
            if (systemDarkTheme) FreeCanvasBackgroundPresets.defaultDarkColor
            else FreeCanvasBackgroundPresets.defaultLightColor
          editingPaletteRequest =
            MenuPaletteEditRequest(
              target =
                PaletteEditTarget.CanvasBackground(
                  initialColor = mainMenuFreeCanvasState.canvasBackgroundColor,
                  defaultColor = defaultBg,
                ),
              scope = MenuSettingsScope.FREE_CANVAS,
            )
        },
        onSelectFreeCanvasPageDecoration = effectiveFreeCanvasRepo::setPageDecoration,
        onSelectFreeCanvasPageDecorationType = effectiveFreeCanvasRepo::setPageDecorationType,
        onSelectFreeCanvasPagePreset = effectiveFreeCanvasRepo::setPagePreset,
        onToggleFreeCanvasPageRotated = effectiveFreeCanvasRepo::setPageRotated,
        onSelectFreeCanvasSeamlessPages = effectiveFreeCanvasRepo::setSeamlessPages,
        onToggleFreeCanvasAutoAddPages = effectiveFreeCanvasRepo::setAutoAddPagesEnabled,
        onToggleFreeCanvasAutoRemoveEmptyPages =
          effectiveFreeCanvasRepo::setAutoRemoveEmptyPagesEnabled,
        onToggleFreeCanvasViewpointChangeMarker =
          effectiveFreeCanvasRepo::setViewpointChangeMarkerEnabled,
        onSelectFreeCanvasDirection = effectiveFreeCanvasRepo::setOverlayDirection,
        onToggleFreeCanvasHorizontalLtr = effectiveFreeCanvasRepo::setHorizontalLeftToRight,
        onSelectFreeCanvasSize = effectiveFreeCanvasRepo::setOverlaySize,
        onSelectFreeCanvasTransparency = effectiveFreeCanvasRepo::setOverlayTransparency,
        onToggleFreeCanvasDoubleClickToCollapse =
          effectiveFreeCanvasRepo::setDoubleClickToCollapseEnabled,
        onToggleFreeCanvasAutoCollapseOverlay =
          effectiveFreeCanvasRepo::setAutoCollapseOverlayEnabled,
        onFreeCanvasBrushSizeChange = effectiveFreeCanvasRepo::setAppBrushThickness,
        onFreeCanvasHighlightSizeChange = effectiveFreeCanvasRepo::setAppHighlightThickness,
        onFreeCanvasHighlightOpacityChange = effectiveFreeCanvasRepo::setAppHighlightOpacity,
        onFreeCanvasTextSizeChange = effectiveFreeCanvasRepo::setTextFontSize,
        onSelectFreeCanvasFont = { opt, customId ->
          effectiveFreeCanvasRepo.setDefaultFontSelection(opt, customId)
        },
        onImportFontClick = {
          runCatching {
            menuImportFontsLauncher.launch(arrayOf("font/*", "application/octet-stream", "*/*"))
          }
        },
        onRequestDeleteFont = { fam -> pendingDeleteFont = fam },
        onFreeCanvasEraserSizeChange = effectiveFreeCanvasRepo::setAppEraserThickness,
        onToggleFreeCanvasStrokeEraser = effectiveFreeCanvasRepo::setStrokeEraserEnabled,
        onToggleAutoSave = effectiveFreeCanvasRepo::setAutoSaveEnabled,
        onToggleAutoSaveManualOnly = effectiveFreeCanvasRepo::setAutoSaveManualSavesOnly,
        onToggleSaveViewpointLocation = effectiveFreeCanvasRepo::setSaveViewpointLocationEnabled,
        onTogglePreserveCanvasBg = effectiveFreeCanvasRepo::setPreserveCanvasBackground,
        onBrowseExportLocation = {
          runCatching { menuExportFolderLauncher.launch(null) }
        },
        onResetExportLocation = { effectiveFreeCanvasRepo.setExportLocation(null, null) },
        onOpenFreeCanvasGestures = { gestureConfiguratorScope = MenuSettingsScope.FREE_CANVAS },
        onToggleFreeCanvasShapeAutoCorrection =
          effectiveFreeCanvasRepo::setShapeAutoCorrectionEnabled,
        onToggleFreeCanvasAlignToEightAxis = effectiveFreeCanvasRepo::setAlignToEightAxisEnabled,
        onToggleMathFunctionsDetection = { enabled ->
          if (!enabled) {
            pendingEnableMathAfterMenuDownload = false
            effectiveFreeCanvasRepo.setMathFunctionsDetection(false)
          } else if (HandwritingModelStatusStore.hasChecked.value) {
            if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true)) {
              pendingEnableMathAfterMenuDownload = true
              menuHandwritingModelDownloadState =
                HandwritingModelDownloadState.ConfirmRequired(
                  availableLanguages = listOf(HandwritingLanguage.ENGLISH),
                  selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
                )
            } else {
              pendingEnableMathAfterMenuDownload = false
              effectiveFreeCanvasRepo.setMathFunctionsDetection(true)
            }
          } else {
            val gen = ++menuHandwritingCheckGeneration
            pendingEnableMathAfterMenuDownload = true
            menuHandwritingModelDownloadState = HandwritingModelDownloadState.Checking
            HandwritingModelStatusStore.refresh(context) { result ->
              if (gen != menuHandwritingCheckGeneration) return@refresh
              result
                .onSuccess { statusMap ->
                  val downloaded = statusMap.filterValues { it }.keys.toSet()
                  if (HandwritingModelStatusStore.shouldPromptEnglishModelForMathDetection(true, downloaded)) {
                    menuHandwritingModelDownloadState =
                      HandwritingModelDownloadState.ConfirmRequired(
                        availableLanguages = listOf(HandwritingLanguage.ENGLISH),
                        selectedLanguages = setOf(HandwritingLanguage.ENGLISH),
                      )
                  } else {
                    pendingEnableMathAfterMenuDownload = false
                    menuHandwritingModelDownloadState = HandwritingModelDownloadState.Idle
                    effectiveFreeCanvasRepo.setMathFunctionsDetection(true)
                  }
                }
                .onFailure { error ->
                  menuHandwritingModelDownloadState =
                    HandwritingModelDownloadState.Failed(
                      reason = error.localizedMessage,
                      kind =
                        HandwritingModelDownloadController.classifyFailure(
                          error,
                          error.localizedMessage,
                        ),
                      retryLanguages = listOf(HandwritingLanguage.ENGLISH),
                    )
                }
            }
          }
        },
        onToggleRelativeSizeScaling = effectiveFreeCanvasRepo::setRelativeSizeScaling,
        onRequestDownloadHandwritingModel = { lang ->
          menuHandwritingModelDownloadState =
            HandwritingModelDownloadState.ConfirmRequired(
              availableLanguages = listOf(lang),
              selectedLanguages = setOf(lang),
            )
        },
        onRequestDeleteHandwritingModel = { lang ->
          menuPendingDeleteHandwritingLang = lang
        },
        onOpenPalettePicker = { req -> editingPaletteRequest = req },
        onToggleSyncSettings = { wantEnabled ->
          if (wantEnabled) {
            showSyncConfirm = true
          } else {
            onSetSyncSettingsEnabled(false)
          }
        },
        onSelectOverlayBrushSlot = { slot ->
          uiState.paletteColors.getOrNull(slot)?.let(onSelectOverlayColor)
        },
        onSelectOverlayHighlightSlot = { slot ->
          uiState.highlightPaletteColors.getOrNull(slot)?.let(onSelectOverlayHighlightColor)
        },
        onSelectFreeCanvasBrushSlot = { slot ->
          mainMenuFreeCanvasState.paletteColors.getOrNull(slot)?.let(effectiveFreeCanvasRepo::selectColor)
        },
        onSelectFreeCanvasHighlightSlot = { slot ->
          mainMenuFreeCanvasState.highlightPaletteColors
            .getOrNull(slot)
            ?.let(effectiveFreeCanvasRepo::selectHighlightColor)
        },
        onSelectFreeCanvasTextSlot = { slot ->
          effectiveFreeCanvasRepo.setTextColorIndex(slot)
        },
        onSelectCheckboxCheckedLineStyle = effectiveFreeCanvasRepo::setCheckboxCheckedLineStyle,
        onClickAdaptiveTextColorInfo = { showAdaptiveTextColorInfo = true },
      )
    }
  val settingsImportXmlLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        menuScope.launch {
          val xmlText =
            withContext(Dispatchers.IO) {
              runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                  it.readText()
                }
              }.getOrNull()
            }
          if (xmlText == null) {
            pendingSettingsImportErrors =
              listOf(SettingsImportError("file", uri.toString(), "Could not read XML file"))
          } else {
            val result = withContext(Dispatchers.IO) { parseAndValidateSettingsXml(xmlText) }
            if (result.appliedCount > 0) {
              effectiveWaterCanvasRepo.awaitInitialLoad()
              applyValidatedSettingsImport(
                result = result,
                callbacks = menuSettingsCallbacks,
                onSetSyncSettingsEnabled = onSetSyncSettingsEnabled,
                onSelectOverlayColor = onSelectOverlayColor,
                onSelectOverlayHighlightColor = onSelectOverlayHighlightColor,
                onUpdateOverlayPaletteColor = onUpdatePaletteColor,
                onUpdateOverlayHighlightPaletteColor = onUpdateHighlightPaletteColor,
                onSaveOverlayGestureBindings = onSaveGestureBindings,
                currentOverlayGestures = uiState.gestureBindings,
                freeCanvasRepo = effectiveFreeCanvasRepo,
                waterCanvasRepo = effectiveWaterCanvasRepo,
                onSetEasterEggState = onSetEasterEggState,
              )
            }
            if (result.errors.isNotEmpty()) {
              pendingSettingsImportErrors = result.errors
            } else {
              Toast.makeText(
                  context,
                  context.getString(R.string.settings_import_success, result.appliedCount),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }
          showImportExportDialog = false
        }
      }
    }
  var rootWidthPx by remember { mutableIntStateOf(0) }
  var rootHeightPx by remember { mutableIntStateOf(0) }
  val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
  val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
  var measuredWaterTopReservePx by remember { mutableStateOf<Float?>(null) }
  var measuredWaterBottomReservePx by remember { mutableStateOf<Float?>(null) }

  var cachedWaterSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
  var cachedWaterSnapshotKey by remember { mutableStateOf<Any?>(null) }
  val waterSnapshotKey =
    remember(
      waterSnapshotWanted,
      rootWidthPx,
      rootHeightPx,
      density.density,
      density.fontScale,
      statusBarTopPx,
      navBarBottomPx,
      measuredWaterTopReservePx,
      measuredWaterBottomReservePx,
      systemDarkTheme,
      uiState.disableBlur,
      waterTitleText,
      waterLevelText,
      waterScoreText,
      waterProceedText,
      activeWaterCanvasState?.levelNumber,
      activeWaterCanvasState?.score,
      activeWaterCanvasState?.difficulty,
      activeWaterCanvasState?.strokes?.size,
      activeWaterCanvasState?.particles?.size,
      activeWaterCanvasState?.targetBox?.centerX,
      activeWaterCanvasState?.phase,
      activeWaterCanvasState?.canvasBackgroundColor,
      activeWaterCanvasState?.pageDecoration,
      activeWaterCanvasState?.pageDecorationType,
      activeWaterCanvasState?.glassRemovedFromPhysics,
      activeWaterCanvasState?.canUndo,
      activeWaterCanvasState?.canRedo,
      activeWaterCanvasState?.canReset,
      activeWaterCanvasState?.canProceed,
      activeWaterCanvasState?.remainingInk,
      activeWaterCanvasState?.activeBrushColor,
    ) {
      if (!waterSnapshotWanted || activeWaterCanvasState == null) {
        null
      } else {
        listOf(
          rootWidthPx,
          rootHeightPx,
          density.density,
          density.fontScale,
          statusBarTopPx,
          navBarBottomPx,
          measuredWaterTopReservePx,
          measuredWaterBottomReservePx,
          systemDarkTheme,
          uiState.disableBlur,
          waterTitleText,
          waterLevelText,
          waterScoreText,
          waterProceedText,
          activeWaterCanvasState.levelNumber,
          activeWaterCanvasState.score,
          activeWaterCanvasState.difficulty,
          activeWaterCanvasState.strokes.size,
          activeWaterCanvasState.particles.size,
          activeWaterCanvasState.targetBox.centerX,
          activeWaterCanvasState.phase,
          activeWaterCanvasState.canvasBackgroundColor,
          activeWaterCanvasState.pageDecoration,
          activeWaterCanvasState.pageDecorationType,
          activeWaterCanvasState.glassRemovedFromPhysics,
          activeWaterCanvasState.canUndo,
          activeWaterCanvasState.canRedo,
          activeWaterCanvasState.canReset,
          activeWaterCanvasState.canProceed,
          activeWaterCanvasState.remainingInk,
          activeWaterCanvasState.activeBrushColor,
        )
      }
    }

  val shouldWarmWaterSnapshot =
    waterSnapshotWanted &&
      activeWaterCanvasState != null &&
      rootWidthPx > 0 &&
      rootHeightPx > 0 &&
      (!mountLiveWaterHost || !waterHostSettled)

  LaunchedEffect(shouldWarmWaterSnapshot, waterSnapshotKey) {
    val targetState = activeWaterCanvasState ?: return@LaunchedEffect
    val targetKey = waterSnapshotKey ?: return@LaunchedEffect
    if (!shouldWarmWaterSnapshot) return@LaunchedEffect
    if (cachedWaterSnapshot != null && cachedWaterSnapshotKey == targetKey) return@LaunchedEffect
    if (cachedWaterSnapshot == null) {
      withFrameNanos {}
      withFrameNanos {}
    }
    if (waterCanvasUiState == null) {
      effectiveWaterCanvasRepo.awaitInitialLoad()
    }
    if (!isActive || waterSnapshotKey != targetKey) return@LaunchedEffect
    val prepared =
      prepareWaterCanvasSnapshot(
        widthPx = rootWidthPx,
        heightPx = rootHeightPx,
        density = density,
        layoutDirection = layoutDirection,
        uiState = targetState,
        primaryObstacleColor = primaryColor,
        onSurfaceColor = onSurfaceColor,
        surfaceContainerHighColor = surfaceContainerHighColor,
        surfaceContainerHighestColor = surfaceContainerHighestColor,
        errorColor = errorColor,
        tertiaryColor = tertiaryColor,
        outlineVariantColor = outlineVariantColor,
        primaryContainerColor = primaryContainerColor,
        onPrimaryContainerColor = onPrimaryContainerColor,
        onPrimaryColor = onPrimaryColor,
        secondaryColor = secondaryColor,
        onSecondaryColor = onSecondaryColor,
        secondaryContainerColor = secondaryContainerColor,
        onSecondaryContainerColor = onSecondaryContainerColor,
        onSurfaceVariantColor = onSurfaceVariantColor,
        titleText = waterTitleText,
        levelText = waterLevelText,
        scoreText = waterScoreText,
        proceedText = waterProceedText,
        statusBarTopPx = statusBarTopPx,
        navBarBottomPx = navBarBottomPx,
        topReserveOverridePx = measuredWaterTopReservePx,
        bottomReserveOverridePx = measuredWaterBottomReservePx,
        disableBlur = uiState.disableBlur,
        textMeasurer = waterTextMeasurer,
        typography = waterTypography,
        maxSide = 1280,
      ) ?: return@LaunchedEffect
    val rendered =
      withContext(Dispatchers.Default) {
        renderPreparedWaterCanvasSnapshot(prepared)
      }
    if (isActive && rendered != null) {
      cachedWaterSnapshot = rendered
      cachedWaterSnapshotKey = targetKey
    }
  }

  LaunchedEffect(waterFeatureActive) {
    if (!waterFeatureActive) {
      cachedWaterSnapshot = null
      cachedWaterSnapshotKey = null
      persistedWaterOpen = false
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.releaseReturnAnim.snapTo(0f)
      overscrollMotion.target = WaterCanvasTarget.MENU
      overscrollMotion.isBackGestureActive = false
      overscrollMotion.hasActiveWaterSession = false
      overscrollMotion.transitionAnim.snapTo(0f)
    }
  }

  LaunchedEffect(overscrollMotion.releaseReturnSeq) {
    if (overscrollMotion.releaseReturnSeq > 0) {
      val startPull = overscrollMotion.pullRawPx.floatValue.coerceAtLeast(0f)
      if (
        startPull > 0.5f &&
          !overscrollMotion.isUserDraggingPullFlag &&
          overscrollMotion.target == WaterCanvasTarget.MENU
      ) {
        overscrollMotion.releaseReturnAnim.snapTo(startPull)
        overscrollMotion.releaseReturnAnim.animateTo(
          targetValue = 0f,
          animationSpec =
            spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        ) {
          if (
            !overscrollMotion.isUserDraggingPullFlag &&
              overscrollMotion.target == WaterCanvasTarget.MENU
          ) {
            overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
          }
        }
      }
      if (
        !overscrollMotion.isUserDraggingPullFlag &&
          overscrollMotion.target == WaterCanvasTarget.MENU
      ) {
        overscrollMotion.pullRawPx.floatValue = 0f
      }
    }
  }

  LaunchedEffect(overscrollMotion.flingPeekSeq) {
    if (overscrollMotion.flingPeekSeq > 0) {
      val velMag = overscrollMotion.pendingFlingPeekVelocityY.coerceAtLeast(0f)
      val peekTarget = (velMag * 0.024f).coerceIn(12f, triggerThresholdPx * 0.62f)
      if (
        !overscrollMotion.isUserDraggingPullFlag &&
          overscrollMotion.target == WaterCanvasTarget.MENU &&
          overscrollMotion.transitionAnim.value <= 0.001f &&
          easterEggActive
      ) {
        overscrollMotion.releaseReturnAnim.snapTo(overscrollMotion.pullRawPx.floatValue)
        overscrollMotion.releaseReturnAnim.animateTo(
          targetValue = peekTarget,
          animationSpec = tween(durationMillis = 120, easing = LinearOutSlowInEasing),
        ) {
          if (
            !overscrollMotion.isUserDraggingPullFlag &&
              overscrollMotion.target == WaterCanvasTarget.MENU
          ) {
            overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
          }
        }
        if (
          !overscrollMotion.isUserDraggingPullFlag &&
            overscrollMotion.target == WaterCanvasTarget.MENU
        ) {
          overscrollMotion.releaseReturnAnim.animateTo(
            targetValue = 0f,
            animationSpec =
              spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
          ) {
            if (
              !overscrollMotion.isUserDraggingPullFlag &&
                overscrollMotion.target == WaterCanvasTarget.MENU
            ) {
              overscrollMotion.pullRawPx.floatValue = value.coerceAtLeast(0f)
            }
          }
          if (
            !overscrollMotion.isUserDraggingPullFlag &&
              overscrollMotion.target == WaterCanvasTarget.MENU
          ) {
            overscrollMotion.pullRawPx.floatValue = 0f
          }
        }
      }
    }
  }

  val handlePullRelease: () -> Unit = {
    val activePull = overscrollMotion.pullRawPx.floatValue
    val wasReady = overscrollMotion.isEggReady || activePull >= triggerThresholdPx
    if (
      wasReady &&
        easterEggActive &&
        overscrollMotion.target == WaterCanvasTarget.MENU
    ) {
      overscrollMotion.isUserDraggingPullFlag = false
      onStopActiveOverlay()
      overscrollMotion.target = WaterCanvasTarget.WATER
      overscrollMotion.animateTargetSeq++
    } else if (
      overscrollMotion.isUserDraggingPullFlag ||
        (activePull > 0.5f && !overscrollMotion.releaseReturnAnim.isRunning)
    ) {
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.releaseReturnSeq++
    } else {
      overscrollMotion.isUserDraggingPullFlag = false
    }
  }

  val latestEasterEggActive by rememberUpdatedState(easterEggActive)
  val latestIsLandscape by rememberUpdatedState(isLandscape)
  val latestHandlePullRelease by rememberUpdatedState(handlePullRelease)

  LaunchedEffect(overscrollMotion.target, overscrollMotion.animateTargetSeq) {
    if (overscrollMotion.isBackGestureActive) return@LaunchedEffect
    val destination = if (overscrollMotion.target == WaterCanvasTarget.WATER) 1f else 0f
    val current = overscrollMotion.transitionAnim.value.coerceIn(0f, 1f)
    val delta = abs(destination - current)
    if (delta > 0.001f) {
      val baseMs =
        if (overscrollMotion.target == WaterCanvasTarget.WATER) WATER_LAUNCH_SLIDE_MS
        else WATER_CLOSE_SLIDE_MS
      val durationMs = (baseMs * delta).roundToInt().coerceAtLeast(90)
      overscrollMotion.transitionAnim.animateTo(
        targetValue = destination,
        animationSpec = tween(durationMillis = durationMs, easing = WaterCanvasSlideEasing),
      )
    } else {
      overscrollMotion.transitionAnim.snapTo(destination)
    }
    if (
      overscrollMotion.target == WaterCanvasTarget.WATER &&
        overscrollMotion.transitionAnim.value >= 0.999f
    ) {
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.releaseReturnAnim.snapTo(0f)
      overscrollMotion.isEggReady = false
    } else if (
      overscrollMotion.target == WaterCanvasTarget.MENU &&
        overscrollMotion.transitionAnim.value <= 0.001f &&
        !overscrollMotion.isBackGestureActive
    ) {
      overscrollMotion.pullRawPx.floatValue = 0f
      overscrollMotion.isUserDraggingPullFlag = false
      overscrollMotion.isEggReady = false
      overscrollMotion.hasActiveWaterSession = false
      persistedWaterOpen = false
      directWaterShortcutSession = false
      WaterCanvasAudio.setPredictiveBackProgress(0f)
    }
  }

  val outerPredictiveBackEnabled =
    hasBackDispatcher &&
      waterFeatureActive &&
      !waterSubModalBlockingBack &&
      (overscrollMotion.target == WaterCanvasTarget.WATER ||
        overscrollMotion.transitionAnim.value > 0.04f)
  PredictiveBackHandler(enabled = outerPredictiveBackEnabled) { progress ->
    effectiveWaterCanvasRepo.cancelActiveOrRecentEdgeStroke()
    overscrollMotion.isBackGestureActive = true
    val startP = overscrollMotion.transitionAnim.value.coerceIn(0f, 1f)
    try {
      progress.collect { backEvent ->
        val p = backEvent.progress.coerceIn(0f, 1f)
        val newP = (startP * (1f - p)).coerceIn(0f, 1f)
        overscrollMotion.transitionAnim.snapTo(newP)
        WaterCanvasAudio.setPredictiveBackProgress(p)
      }
      overscrollMotion.isBackGestureActive = false
      overscrollMotion.target = WaterCanvasTarget.MENU
      overscrollMotion.animateTargetSeq++
    } catch (_: CancellationException) {
      overscrollMotion.isBackGestureActive = false
      WaterCanvasAudio.setPredictiveBackProgress(0f)
      overscrollMotion.animateTargetSeq++
    }
  }

  val easterEggNestedScroll =
    remember(overscrollMotion, view, mainScrollState) {
      createEasterEggNestedScrollConnection(
        motion = overscrollMotion,
        view = view,
        isEnabledProvider = {
          !latestIsLandscape &&
            latestEasterEggActive &&
            overscrollMotion.target == WaterCanvasTarget.MENU &&
            overscrollMotion.transitionAnim.value <= 0.001f
        },
        isLandscapeBlockedProvider = {
          latestIsLandscape &&
            latestEasterEggActive &&
            overscrollMotion.target == WaterCanvasTarget.MENU &&
            overscrollMotion.transitionAnim.value <= 0.001f
        },
        isAtBottomProvider = {
          mainScrollState.value >= (mainScrollState.maxValue - 3).coerceAtLeast(0)
        },
        onBlockedLandscapePull = { landscapeBlockedToastSeq++ },
        onHandleRelease = { latestHandlePullRelease() },
      )
    }

  val stageScrollOffsetProvider =
    remember(mainScrollState, overscrollMotion) {
      {
        val safeRoot = rootHeightPx.takeIf { it > 0 }?.toFloat() ?: 1800f
        mainScrollState.value - overscrollMotion.menuTranslationY(safeRoot).roundToInt()
      }
    }

  val latestFreeCanvasVisibleForDrop by rememberUpdatedState(freeCanvasVisible)
  val latestIsPdfViewModeForDrop by rememberUpdatedState(mainMenuFreeCanvasState.isPdfViewMode)
  val rootDragAndDropTarget =
    remember(context, menuScope) {
      object : DragAndDropTarget {
        override fun onStarted(event: DragAndDropEvent) {
          isDragHoveringFiles = true
        }

        override fun onEntered(event: DragAndDropEvent) {
          isDragHoveringFiles = true
        }

        override fun onExited(event: DragAndDropEvent) {
          isDragHoveringFiles = false
        }

        override fun onEnded(event: DragAndDropEvent) {
          isDragHoveringFiles = false
        }

        override fun onDrop(event: DragAndDropEvent): Boolean {
          isDragHoveringFiles = false
          val androidEvent = event.toAndroidDragEvent()
          val clipData = androidEvent.clipData ?: return false
          if (clipData.itemCount <= 0) return false
          // Snapshot URIs and MIME hints synchronously before returning from onDrop so OEM
          // DragEvent/ClipData wrappers cannot be recycled before the IO parser runs.
          val droppedUris =
            buildList {
              for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i) ?: continue
                val uri = item.uri ?: item.intent?.data ?: continue
                add(uri)
              }
            }
          if (droppedUris.isEmpty()) return false
          val mimeHints =
            buildList {
              val desc = clipData.description
              if (desc != null) {
                for (i in 0 until desc.mimeTypeCount) {
                  desc.getMimeType(i)?.takeIf { it.isNotBlank() }?.let(::add)
                }
              }
            }
          val dropPos = Offset(androidEvent.x, androidEvent.y)
          val onEditableCanvas = latestFreeCanvasVisibleForDrop && !latestIsPdfViewModeForDrop
          val perms =
            runCatching {
              context.findActivity()?.requestDragAndDropPermissions(androidEvent)
            }.getOrNull()
          activeDropPermissions?.let { runCatching { it.release() } }
          activeDropPermissions = perms
          menuScope.launch {
            val batch =
              withContext(Dispatchers.IO) {
                AppDropParser.parseUris(
                  context = context,
                  uris = droppedUris,
                  mimeHints = mimeHints,
                  dropPositionInRoot = dropPos,
                  droppedOnEditableFreeCanvas = onEditableCanvas,
                )
              }
            if (batch.items.isNotEmpty()) {
              pendingDropBatch = batch
            } else {
              AppDropParser.clearCachedDropFiles(context)
              activeDropPermissions?.let { runCatching { it.release() } }
              activeDropPermissions = null
            }
          }
          return true
        }
      }
    }

  CompositionLocalProvider(
    LocalBlurEnabled provides !uiState.disableBlur,
    LocalEnhancedBlurEnabled provides uiState.enhancedBlurEnabled,
  ) {
    Surface(
      color = backgroundColor,
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .onSizeChanged {
              rootWidthPx = it.width
              rootHeightPx = it.height
            }
            .dragAndDropTarget(
              shouldStartDragAndDrop = { event ->
                event.toAndroidDragEvent().clipDescription != null
              },
              target = rootDragAndDropTarget,
            ),
    ) {
      val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
      val stickyTopBringIntoViewSpec =
        remember(defaultBringIntoViewSpec, topBarReservePx) {
          object : BringIntoViewSpec {
            override fun calculateScrollDistance(
              offset: Float,
              size: Float,
              containerSize: Float,
            ): Float {
              val trailing = offset + size
              return when {
                offset < 0f && trailing > containerSize -> 0f
                offset < topBarReservePx -> {
                  val shifted = offset - topBarReservePx
                  if (trailing - shifted <= containerSize) shifted
                  else defaultBringIntoViewSpec.calculateScrollDistance(offset, size, containerSize)
                }
                trailing > containerSize -> trailing - containerSize
                else -> 0f
              }
            }
          }
        }

      val contentStageZIndex =
        when {
          !freeCanvasHostActive -> 1f
          freeCanvasLiveTopBarSlideBlur || freeCanvasHostZIndex < 3f -> 2f
          else -> freeCanvasHostZIndex
        }
      // Capture both main stage and ScrolledTopAppBar for the Settings Search popup without cyclic capture.
      Box(
        modifier =
          Modifier.fillMaxSize()
            .zIndex(maxOf(contentStageZIndex, 3f))
            .captureBackdrop(
              state = searchPopupBackdrop,
              active = (searchPopupActive || isDragHoveringFiles || dropPopupActive) && !uiState.disableBlur,
              scrollOffsetProvider = null,
            ),
      ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .zIndex(contentStageZIndex)
            .captureBackdrop(
              state = topBarSlideBackdrop,
              active = (isFramePacedCloseBar || freeCanvasLiveTopBarSlideBlur) && !uiState.disableBlur,
              scrollOffsetProvider = null,
            ),
      ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .zIndex(1f)
            .captureBackdrop(
              state = screenBackdrop,
              active = captureScreenForOverlayChrome,
              scrollOffsetProvider = stageScrollOffsetProvider,
            ),
      ) {
        if (showWaterCanvasLayer) {
          if (mountLiveWaterHost) {
            Box(
              modifier = Modifier.fillMaxSize().zIndex(if (waterHostSettled && waterCanvasInteractive) 2f else 0.5f),
            ) {
              WaterCanvasHost(
                visible = true,
                disableBlur = uiState.disableBlur,
                animateHostVisibility = false,
                externalTopBarActive = !isLandscape && (!waterCanvasInteractive || !waterHostSettled),
                introAllowed = waterHostSettled,
                musicActive = overscrollMotion.target == WaterCanvasTarget.WATER,
                handleTopLevelBackExternally = hasBackDispatcher && waterFeatureActive,
                onOuterBackBlockChanged = { waterSubModalBlockingBack = it },
                repository = effectiveWaterCanvasRepo,
                onRequestClose = {
                  overscrollMotion.target = WaterCanvasTarget.MENU
                  overscrollMotion.animateTargetSeq++
                },
                initialTopReservePx = measuredWaterTopReservePx,
                initialBottomReservePx = measuredWaterBottomReservePx,
                onReservesMeasured = { topRes, bottomRes ->
                  measuredWaterTopReservePx = topRes
                  measuredWaterBottomReservePx = bottomRes
                },
                onFirstFrameReady = { waterHostSettled = true },
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          if (!mountLiveWaterHost || !waterHostSettled) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .zIndex(if (mountLiveWaterHost) 1f else 0f)
                  .graphicsLayer {
                    applyWaterBackdropBlur(
                      disableBlur = uiState.disableBlur,
                      backdropFraction = overscrollMotion.backdropOverlayFraction(),
                    )
                  }
                  .testTag("water_canvas_snapshot_backdrop"),
            ) {
              val snap = cachedWaterSnapshot
              if (snap != null) {
                Image(
                  bitmap = snap,
                  contentDescription = null,
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        activeWaterCanvasState?.canvasBackgroundColor ?: backgroundColor
                      ),
                )
              }
            }
          }

          if (!waterCanvasInteractive) {
            WaterBackdropOverlayScrim(
              motion = overscrollMotion,
              fractionProvider = { overscrollMotion.backdropOverlayFraction() },
              modifier = Modifier.zIndex(if (mountLiveWaterHost) 0.75f else 0.25f),
            )
          }
        }

        if (
          easterEggActive &&
            (overscrollMotion.hasOverscrollPull ||
              (overscrollMotion.target == WaterCanvasTarget.WATER &&
                overscrollMotion.transitionAnim.value < 0.85f))
        ) {
          EasterEggOverscrollBay(
            motion = overscrollMotion,
            eggReady =
              overscrollMotion.isEggReady ||
                overscrollMotion.target == WaterCanvasTarget.WATER,
            maxBayHeightDp = maxBayHeightDp,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(0.5f),
          )
        }

        // Disable platform stretch overscroll when easterEggActive so Android EdgeEffect never
        // swallows bottom drag deltas/fling velocity or locks scrolling after release.
        val activeOverscrollConfig =
          if (easterEggActive) null else LocalOverscrollConfiguration.current
        val menuBottomClipShape =
          remember(overscrollMotion) {
            DynamicBottomRoundedShape { overscrollMotion.menuBottomCornerFrac() }
          }

        CompositionLocalProvider(
          LocalBringIntoViewSpec provides stickyTopBringIntoViewSpec,
          LocalOverscrollConfiguration provides activeOverscrollConfig,
        ) {
          BoxWithConstraints(
            modifier =
              Modifier.fillMaxSize()
                .zIndex(if (waterCanvasInteractive) 0f else 1f)
                .graphicsLayer { alpha = if (waterCanvasInteractive) 0f else 1f }
                .pointerInput(easterEggActive, mainScrollState) {
                  if (!easterEggActive) return@pointerInput
                  var anyPointerDownPrev = false
                  awaitPointerEventScope {
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Final)
                      val anyDown = event.changes.any { it.pressed }
                      if (anyDown && !anyPointerDownPrev) {
                        val atBottomNow =
                          mainScrollState.value >= (mainScrollState.maxValue - 3).coerceAtLeast(0)
                        overscrollMotion.landscapePullArmed = atBottomNow
                        overscrollMotion.landscapeBlockedNotified = false
                        overscrollMotion.landscapeBlockedAccumPx = 0f
                      } else if (!anyDown && anyPointerDownPrev) {
                        if (
                          overscrollMotion.pullRawPx.floatValue > 0.5f ||
                            overscrollMotion.isUserDraggingPullFlag
                        ) {
                          latestHandlePullRelease()
                        }
                      }
                      anyPointerDownPrev = anyDown
                    }
                  }
                }
                .nestedScroll(easterEggNestedScroll)
                .verticalScroll(mainScrollState, enabled = !overscrollMotion.isTransitionChromeActive && !waterCanvasInteractive),
          ) {
            val landscapeRailTargetDp =
              if (isLandscape && (stickyTopBarActive || (showStickyTopBar && immediateSuppressForClose))) {
                with(density) { stickyTopBarLeftWidthPx.toDp() }
              } else {
                0.dp
              }
            val landscapeRailClearanceDp by
              animateDpAsState(
                targetValue = landscapeRailTargetDp,
                animationSpec = tween(durationMillis = 140, easing = StickyBarDecelerateEasing),
                label = "mainMenuLandscapeRailClearance",
              )
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = maxHeight)
                  .graphicsLayer {
                    val safeRoot = rootHeightPx.takeIf { it > 0 }?.toFloat() ?: 1800f
                    translationY = overscrollMotion.menuTranslationY(safeRoot)
                    val cornerFrac = overscrollMotion.menuBottomCornerFrac()
                    shape = menuBottomClipShape
                    clip = cornerFrac > 0.002f
                  }
                  .background(screenGradientBrush)
                  .statusBarsPadding()
                  .navigationBarsPadding()
                  .then(if (isLandscape) Modifier.displayCutoutPadding() else Modifier)
                  .absolutePadding(
                    left = 18.dp + landscapeRailClearanceDp,
                    right = 18.dp,
                    top = 18.dp,
                    bottom = 18.dp,
                  ),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              Column(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
              ) {
                // Card 1 + Card 2 combined height drives the sticky top bar trigger.
                Column(
                  modifier =
                    Modifier.fillMaxWidth().onSizeChanged { headerHeightPx = it.height },
                  verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                  WelcomeCard(
                    morphToWaterCanvas = overscrollMotion.target == WaterCanvasTarget.WATER,
                  )

                  OverlayCard(
                    isOverlayActive = uiState.isOverlayActive,
                    hasOverlayPermission = hasOverlayPermission,
                    overlayDirection = uiState.overlayDirection,
                    horizontalLeftToRight = uiState.horizontalLeftToRight,
                    overlaySize = uiState.overlaySize,
                    overlayTransparency = uiState.overlayTransparency,
                    onToggleOverlay = onToggleOverlay,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                  )
                }

                OverlayPermissionCard(
                  visible = !hasOverlayPermission,
                  onRequestOverlayPermission = onRequestOverlayPermission,
                )

                FreeCanvasCard(
                  freeCanvasState = mainMenuFreeCanvasState,
                  morphToWaterCanvas = overscrollMotion.target == WaterCanvasTarget.WATER,
                  hideFreeCanvasButton = freeCanvasClosingButtonHidden && freeCanvasHostActive,
                  onOpenFreeCanvas = {
                    effectiveFreeCanvasRepo.expediteInitialLoad()
                    effectiveFreeCanvasRepo.ensureInitialSlotOnOpen()
                    freeCanvasOpenOriginSlot = null
                    freeCanvasOpenOriginBounds = freeCanvasButtonBounds
                    onStopActiveOverlay()
                    freeCanvasVisible = true
                  },
                  onOpenSaveSlot = { slotIndex, originBounds ->
                    effectiveFreeCanvasRepo.expediteInitialLoad()
                    freeCanvasOpenOriginSlot = mainMenuFreeCanvasState.saveSlots.getOrNull(slotIndex)
                    freeCanvasOpenOriginSlotIndex = slotIndex
                    freeCanvasOpenOriginBounds = originBounds ?: freeCanvasButtonBounds
                    onStopActiveOverlay()
                    effectiveFreeCanvasRepo.loadFromSlot(slotIndex)
                    freeCanvasVisible = true
                  },
                  onClickNew = { showFreeCanvasNewDialog = true },
                  onLongPressSaveSlot = { slotIndex -> mainMenuActionSlotIndex = slotIndex },
                  onFreeCanvasBoundsChanged = { freeCanvasButtonBounds = it },
                )

                MainMenuSettingsCard(
                  uiState = uiState,
                  freeCanvasState = mainMenuFreeCanvasState,
                  callbacks = menuSettingsCallbacks,
                  onClickResetSettings = { showResetConfirm = true },
                  onClickImportExportSettings = { showImportExportDialog = true },
                  searchQueryPreview = searchPopupQuery,
                  searchPillHidden = searchPopupActive,
                  onOpenSearch = { bounds ->
                    searchPillOriginBounds = bounds
                    searchPopupActive = true
                    showSearchPopup = true
                  },
                  onSearchPillBoundsChanged = { bounds ->
                    searchPillOriginBounds = bounds
                  },
                )

                VersionLabelPillButton(
                  versionName = BuildConfig.VERSION_NAME,
                  easterEggDiscovered = uiState.easterEggDiscovered,
                  canForgetEasterEgg = uiState.easterEggDiscovered,
                  onClickUnlock = {
                    if (!uiState.easterEggDiscovered) {
                      val now = SystemClock.elapsedRealtime()
                      val nextCount =
                        if (
                          lastVersionTapElapsedMs > 0L &&
                            now - lastVersionTapElapsedMs > 3_500L
                        ) {
                          1
                        } else {
                          versionTapCount + 1
                        }
                      lastVersionTapElapsedMs = now
                      versionTapCount = nextCount
                      when {
                        nextCount in 4..6 -> {
                          val stepsAway = 7 - nextCount
                          val message =
                            if (stepsAway == 1) {
                              context.getString(R.string.easter_egg_steps_away_singular)
                            } else {
                              context.getString(R.string.easter_egg_steps_away_plural, stepsAway)
                            }
                          activeEasterEggToast?.cancel()
                          activeEasterEggToast =
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).also { it.show() }
                        }
                        nextCount >= 7 -> {
                          versionTapCount = 0
                          lastVersionTapElapsedMs = 0L
                          activeEasterEggToast?.cancel()
                          activeEasterEggToast =
                            Toast.makeText(
                                context,
                                context.getString(R.string.easter_egg_unlocked_toast),
                                Toast.LENGTH_SHORT,
                              )
                              .also { it.show() }
                          onUnlockEasterEgg()
                        }
                      }
                    }
                  },
                  onLongPressForget = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showForgetEasterEggConfirm = true
                  },
                )
              }
            }
          }
        }
      }

        Box(modifier = Modifier.fillMaxSize().zIndex(freeCanvasHostZIndex)) {
          FreeCanvasHost(
            visible = freeCanvasVisible,
            originBoundsInRoot = freeCanvasButtonBounds,
            openOriginBoundsInRoot = freeCanvasOpenOriginBounds,
            openOriginSaveSlot = freeCanvasOpenOriginSlot,
            openOriginSaveSlotIndex = freeCanvasOpenOriginSlotIndex,
            uiState = freeCanvasUiState,
            disableBlur = uiState.disableBlur,
            autoHideTopBarEnabled = uiState.autoHideTopBarInFreeCanvas,
            openDirectlyToken = freeCanvasOpenDirectToken,
            stickyTopBarActive = showStickyTopBar,
            stickyTopBarBottomPx = stickyTopBarBottomPx,
            isLandscape = isLandscape,
            onHostZIndexChanged = { freeCanvasHostZIndex = it },
            onHostActiveChanged = { freeCanvasHostActive = it },
            onOutsideCloseChromeChanged = { suppress, liveSlide, slideProgress, closeDriving ->
              suppressMainTopBarForOutsideClose = suppress
              freeCanvasLiveTopBarSlideBlur = liveSlide
              freeCanvasTopBarSlideProgress = slideProgress
              freeCanvasCloseDrivingTopBar = closeDriving
            },
            onClosingButtonHiddenChanged = { freeCanvasClosingButtonHidden = it },
            screenBackdrop = screenBackdrop,
            onUnsavedBackdropNeededChanged = { freeCanvasUnsavedBackdropActive = it },
            onPortraitStatusBarHiddenChanged = { rawHidden ->
              onHidePortraitStatusBarChanged(rawHidden && freeCanvasVisible && !isWaterCanvasOnScreen)
            },
            repository = effectiveFreeCanvasRepo,
            onRequestClose = { freeCanvasVisible = false },
            onCloseApp = onCloseApp,
          )
        }
      }

      if (!waterCanvasInteractive || !waterHostSettled) {
        if (isWaterTransitionChrome || (waterCanvasInteractive && !waterHostSettled)) {
          Box(
            modifier =
              Modifier.align(Alignment.TopCenter)
                .zIndex(3f)
                .graphicsLayer {
                  alpha =
                    if (waterCanvasInteractive) 1f
                    else overscrollMotion.transitionTopBarAlpha(showStickyTopBar)
                },
          ) {
            ScrolledTopAppBar(
              isOverlayActive = uiState.isOverlayActive,
              hasOverlayPermission = hasOverlayPermission,
              disableBlur = uiState.disableBlur,
              waterMorphActive = true,
              waterBlendProvider = { overscrollMotion.waterTopBarMorphBlend() },
              waterLevelNumber = activeWaterCanvasState?.levelNumber ?: 1,
              waterScore = activeWaterCanvasState?.score ?: 0,
              screenBackdrop = screenBackdrop,
              scrollOffsetProvider = stageScrollOffsetProvider,
              onToggleOverlay = onToggleOverlay,
              onRequestOverlayPermission = onRequestOverlayPermission,
            )
          }
        } else if (
          (!mountLiveWaterHost || overscrollMotion.transitionAnim.value <= 0.15f) &&
            stickyTopBarActive
        ) {
          Box(
            modifier =
              Modifier.align(if (isLandscape) AbsoluteAlignment.CenterLeft else Alignment.TopCenter)
                .zIndex(3f)
                .onGloballyPositioned { coords ->
                  if (!isLandscape) {
                    val pos = coords.positionInRoot()
                    val sz = coords.size
                    stickyTopBarBottomPx = pos.y + sz.height
                  }
                }
                .graphicsLayer {
                  val p = effectiveStickyTopBarProgress.coerceIn(0f, 1f)
                  if (isLandscape) {
                    val easedSlide =
                      if (isFramePacedCloseBar) StickyBarDecelerateEasing.transform(p) else p
                    translationX = if (size.width > 0f) -size.width * (1f - easedSlide) else -10000f
                    translationY = 0f
                    alpha = 1f
                  } else {
                    val easedSlide =
                      if (isFramePacedCloseBar) StickyBarDecelerateEasing.transform(p) else p
                    translationX = 0f
                    translationY =
                      if (size.height > 0f) -size.height * (1f - easedSlide) else -10000f
                    alpha = 1f
                  }
                },
          ) {
            ScrolledTopAppBar(
              isOverlayActive = uiState.isOverlayActive,
              hasOverlayPermission = hasOverlayPermission,
              disableBlur = uiState.disableBlur,
              isLandscape = isLandscape,
              waterMorphActive = false,
              waterLevelNumber = activeWaterCanvasState?.levelNumber ?: 1,
              waterScore = activeWaterCanvasState?.score ?: 0,
              screenBackdrop =
                if (freeCanvasLiveTopBarSlideBlur && topBarSlideBackdrop != null) {
                  topBarSlideBackdrop
                } else {
                  screenBackdrop
                },
              scrollOffsetProvider =
                if (freeCanvasLiveTopBarSlideBlur) { { 0 } } else stageScrollOffsetProvider,
              onToggleOverlay = onToggleOverlay,
              onRequestOverlayPermission = onRequestOverlayPermission,
              onWidthMeasured = { w -> stickyTopBarLeftWidthPx = w },
            )
          }
        }
      }
      }

      AnimatedVisibility(
        visible = showLandscapeBlockedToast && isLandscape,
        enter =
          fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.92f, animationSpec = tween(180, easing = FastOutSlowInEasing)) +
            slideInVertically(
              initialOffsetY = { -it / 2 },
              animationSpec = tween(180, easing = FastOutSlowInEasing),
            ),
        exit =
          fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.92f, animationSpec = tween(140, easing = FastOutSlowInEasing)) +
            slideOutVertically(
              targetOffsetY = { -it / 2 },
              animationSpec = tween(140, easing = FastOutSlowInEasing),
            ),
        modifier =
          Modifier.align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 18.dp, start = 16.dp, end = 16.dp)
            .zIndex(6f),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.onSurface,
          shadowElevation = 6.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 520.dp).testTag("main_menu_hud_toast"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Warning,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.water_canvas_landscape_menu_toast),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      if (searchPopupActive) {
        Box(modifier = Modifier.fillMaxSize().zIndex(5f)) {
          MainMenuSearchPopupOverlay(
            visible = showSearchPopup,
            originBoundsInRoot = searchPillOriginBounds,
            query = searchPopupQuery,
            onQueryChange = { searchPopupQuery = it },
            onClearQuery = { searchPopupQuery = "" },
            uiState = uiState,
            freeCanvasState = mainMenuFreeCanvasState,
            callbacks = menuSettingsCallbacks,
            disableBlur = uiState.disableBlur,
            screenBackdrop = searchPopupBackdrop,
            onTransitioningChanged = { searchPopupTransitioning = it },
            onDismiss = { showSearchPopup = false },
            onFullyClosed = {
              searchPopupTransitioning = false
              searchPopupActive = false
            },
          )
        }
      }

      Box(modifier = Modifier.fillMaxSize().zIndex(7f)) {
      if (colorPickerActive) {
        val activeRequest = editingPaletteRequest
        val pickerScope = activeRequest?.scope ?: MenuSettingsScope.OVERLAY
        val activeBrushColors =
          if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
            mainMenuFreeCanvasState.paletteColors
          } else {
            uiState.paletteColors
          }
        val activeHighlightColors =
          if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
            mainMenuFreeCanvasState.highlightPaletteColors
          } else {
            uiState.highlightPaletteColors
          }
        AnimatedColorPickerModal(
          editingTarget = activeRequest?.target,
          visibleState = colorPickerVisibleState,
          brushPaletteColors = activeBrushColors,
          highlightPaletteColors = activeHighlightColors,
          textPaletteColors = mainMenuFreeCanvasState.textPaletteColors,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { editingPaletteRequest = null },
          onApplyColor = { target, color ->
            when (target) {
              is PaletteEditTarget.Brush -> {
                if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
                  effectiveFreeCanvasRepo.setPaletteColor(target.slotIndex, color)
                } else {
                  onUpdatePaletteColor(target.slotIndex, color)
                }
              }
              is PaletteEditTarget.Highlight -> {
                if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
                  effectiveFreeCanvasRepo.setHighlightPaletteColor(target.slotIndex, color)
                } else {
                  onUpdateHighlightPaletteColor(target.slotIndex, color)
                }
              }
              is PaletteEditTarget.TextPalette -> {
                effectiveFreeCanvasRepo.setTextPaletteColor(target.slotIndex, color)
              }
              is PaletteEditTarget.CanvasBackground -> {
                effectiveFreeCanvasRepo.setCustomBackgroundColor(color)
              }
              is PaletteEditTarget.PlacedTextCustom,
              is PaletteEditTarget.WaterBrushCustom -> Unit
            }
          },
          onResetColor = { target ->
            when (target) {
              is PaletteEditTarget.Brush -> {
                if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
                  effectiveFreeCanvasRepo.resetPaletteColor(target.slotIndex)
                } else {
                  onResetPaletteColor(target.slotIndex)
                }
              }
              is PaletteEditTarget.Highlight -> {
                if (pickerScope == MenuSettingsScope.FREE_CANVAS) {
                  effectiveFreeCanvasRepo.resetHighlightPaletteColor(target.slotIndex)
                } else {
                  onResetHighlightPaletteColor(target.slotIndex)
                }
              }
              is PaletteEditTarget.TextPalette -> {
                effectiveFreeCanvasRepo.resetTextPaletteColor(target.slotIndex)
              }
              is PaletteEditTarget.CanvasBackground -> {
                effectiveFreeCanvasRepo.resetCanvasBackgroundColor()
              }
              is PaletteEditTarget.PlacedTextCustom,
              is PaletteEditTarget.WaterBrushCustom -> Unit
            }
          },
        )
      }

      if (gestureModalActive) {
        val gScope = gestureConfiguratorScope ?: lastGestureScope
        GestureConfiguratorModal(
          visible = gestureConfiguratorScope != null,
          visibleState = gestureModalVisibleState,
          savedBindings =
            if (gScope == MenuSettingsScope.FREE_CANVAS) {
              mainMenuFreeCanvasState.gestureBindings
            } else {
              uiState.gestureBindings
            },
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          availableFingerGroups =
            if (gScope == MenuSettingsScope.FREE_CANVAS) {
              FreeCanvasGestureDefaults.supportedFingerGroups
            } else {
              GestureFingerGroup.entries
            },
          availableActions =
            if (gScope == MenuSettingsScope.FREE_CANVAS) {
              FreeCanvasGestureDefaults.supportedActions
            } else {
              GestureAction.entries
            },
          subtitleText =
            if (gScope == MenuSettingsScope.FREE_CANVAS) {
              stringResource(R.string.free_canvas_gestures_subtitle)
            } else {
              null
            },
          onDismiss = { gestureConfiguratorScope = null },
          onSave = { bindings ->
            if (gScope == MenuSettingsScope.FREE_CANVAS) {
              effectiveFreeCanvasRepo.setGestureBindings(bindings)
            } else {
              onSaveGestureBindings(bindings)
            }
          },
        )
      }

      if (syncConfirmActive) {
        SyncSettingsConfirmModal(
          visible = showSyncConfirm,
          visibleState = syncConfirmVisibleState,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showSyncConfirm = false },
          onConfirmSync = {
            onSetSyncSettingsEnabled(true)
            showSyncConfirm = false
          },
        )
      }

      if (freeCanvasNewActive) {
        val newDialogBackProgress = remember { Animatable(0f) }
        val canDismissNewDialog =
          showFreeCanvasNewDialog && menuImportKind == FreeCanvasImportKind.NONE
        LaunchedEffect(freeCanvasNewActive) {
          if (!freeCanvasNewActive) newDialogBackProgress.snapTo(0f)
        }
        if (hasBackDispatcher) {
          PredictiveBackHandler(enabled = canDismissNewDialog) { progress ->
            try {
              progress.collect { backEvent ->
                newDialogBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                screenBackdrop?.invalidateConsumers()
              }
              menuScope.launch {
                newDialogBackProgress.animateTo(
                  targetValue = 1f,
                  animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
                )
              }
              showFreeCanvasNewDialog = false
            } catch (e: CancellationException) {
              menuScope.launch {
                newDialogBackProgress.animateTo(
                  targetValue = 0f,
                  animationSpec = tween(durationMillis = 150, easing = StickyBarDecelerateEasing),
                )
              }
              throw e
            }
          }
        } else {
          BackHandler(enabled = canDismissNewDialog) { showFreeCanvasNewDialog = false }
        }
        AnimatedVisibility(
          visibleState = freeCanvasNewVisibleState,
          enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
        ) {
          val backVal = newDialogBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.38f * (1f - 0.72f * backVal)).coerceIn(0f, 0.38f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { if (canDismissNewDialog) showFreeCanvasNewDialog = false },
                )
          )
        }
        AnimatedVisibility(
          visibleState = freeCanvasNewVisibleState,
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
          FreeCanvasNewDialog(
            resetKey = showFreeCanvasNewDialog,
            activeImportKind = menuImportKind,
            disableBlur = uiState.disableBlur,
            backdrop = screenBackdrop,
            backProgress = newDialogBackProgress.value,
            onDismiss = { showFreeCanvasNewDialog = false },
            onCreateNewInfiniteCanvas = {
              effectiveFreeCanvasRepo.expediteInitialLoad()
              effectiveFreeCanvasRepo.createNewInfiniteCanvasSlot()
              showFreeCanvasNewDialog = false
              onStopActiveOverlay()
              freeCanvasOpenDirectToken++
              freeCanvasVisible = true
            },
            onCreateNewPagedCanvas = {
              effectiveFreeCanvasRepo.expediteInitialLoad()
              effectiveFreeCanvasRepo.createNewPagedCanvasSlot()
              showFreeCanvasNewDialog = false
              onStopActiveOverlay()
              freeCanvasOpenDirectToken++
              freeCanvasVisible = true
            },
            onImportPdf = {
              runCatching { menuImportPdfLauncher.launch(arrayOf("application/pdf")) }
            },
            onImportDcf = {
              runCatching { menuImportDcfLauncher.launch(arrayOf("*/*")) }
            },
          )
        }
      }

      if (importExportDialogActive) {
        val importExportBackProgress = remember { Animatable(0f) }
        LaunchedEffect(importExportDialogActive) {
          if (!importExportDialogActive) importExportBackProgress.snapTo(0f)
        }
        if (hasBackDispatcher) {
          PredictiveBackHandler(enabled = showImportExportDialog) { progress ->
            try {
              progress.collect { backEvent ->
                importExportBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                screenBackdrop?.invalidateConsumers()
              }
              menuScope.launch {
                importExportBackProgress.animateTo(
                  targetValue = 1f,
                  animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
                )
              }
              showImportExportDialog = false
            } catch (e: CancellationException) {
              menuScope.launch {
                importExportBackProgress.animateTo(
                  targetValue = 0f,
                  animationSpec = tween(durationMillis = 150, easing = StickyBarDecelerateEasing),
                )
              }
              throw e
            }
          }
        } else {
          BackHandler(enabled = showImportExportDialog) { showImportExportDialog = false }
        }
        AnimatedVisibility(
          visibleState = importExportVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
        ) {
          val backVal = importExportBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.38f * (1f - 0.72f * backVal)).coerceIn(0f, 0.38f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { showImportExportDialog = false },
                )
          )
        }
        AnimatedVisibility(
          visibleState = importExportVisibleState,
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
          ImportExportSettingsDialog(
            resetKey = importExportDialogActive,
            disableBlur = uiState.disableBlur,
            backdrop = screenBackdrop,
            backProgress = importExportBackProgress.value.coerceIn(0f, 1f),
            onDismiss = { showImportExportDialog = false },
            onImportSettings = {
              runCatching {
                settingsImportXmlLauncher.launch(arrayOf("text/xml", "application/xml", "*/*"))
              }
            },
            onExportAllSettings = {
              menuScope.launch {
                effectiveWaterCanvasRepo.awaitInitialLoad()
                val result =
                  withContext(Dispatchers.IO) {
                    exportAllSettingsToXml(
                      context = context,
                      drawingState = uiState,
                      freeCanvasState = effectiveFreeCanvasRepo.state.value,
                      waterCanvasState = effectiveWaterCanvasRepo.state.value,
                    )
                  }
                showImportExportDialog = false
                if (result.success) {
                  Toast.makeText(
                      context,
                      context.getString(
                        R.string.settings_export_success,
                        com.sc.ui.theme.wrapWithStrongBidiIsolate(
                          result.displayName ?: "Settings.xml"
                        ),
                        com.sc.ui.theme.wrapWithStrongBidiIsolate(
                          result.destinationDisplay ?: "Downloads/ScreenCanvas"
                        ),
                      ),
                      Toast.LENGTH_LONG,
                    )
                    .show()
                } else {
                  Toast.makeText(
                      context,
                      context.getString(
                        R.string.settings_export_failed,
                        result.errorMessage ?: "Unknown error",
                      ),
                      Toast.LENGTH_LONG,
                    )
                    .show()
                }
              }
            },
          )
        }
      }

      if (settingsImportErrorsActive) {
        val importErrorsBackProgress = remember { Animatable(0f) }
        LaunchedEffect(settingsImportErrorsActive) {
          if (!settingsImportErrorsActive) importErrorsBackProgress.snapTo(0f)
        }
        if (hasBackDispatcher) {
          PredictiveBackHandler(enabled = pendingSettingsImportErrors != null) { progress ->
            try {
              progress.collect { backEvent ->
                importErrorsBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                screenBackdrop?.invalidateConsumers()
              }
              menuScope.launch {
                importErrorsBackProgress.animateTo(
                  targetValue = 1f,
                  animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
                )
              }
              pendingSettingsImportErrors = null
            } catch (e: CancellationException) {
              menuScope.launch {
                importErrorsBackProgress.animateTo(
                  targetValue = 0f,
                  animationSpec = tween(durationMillis = 150, easing = StickyBarDecelerateEasing),
                )
              }
              throw e
            }
          }
        } else {
          BackHandler(enabled = pendingSettingsImportErrors != null) {
            pendingSettingsImportErrors = null
          }
        }
        AnimatedVisibility(
          visibleState = settingsImportErrorsVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
        ) {
          val backVal = importErrorsBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.38f * (1f - 0.72f * backVal)).coerceIn(0f, 0.38f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { pendingSettingsImportErrors = null },
                )
          )
        }
        AnimatedVisibility(
          visibleState = settingsImportErrorsVisibleState,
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
          SettingsImportErrorsDialog(
            resetKey = settingsImportErrorsActive,
            errors = pendingSettingsImportErrors ?: lastSettingsImportErrors,
            disableBlur = uiState.disableBlur,
            backdrop = screenBackdrop,
            backProgress = importErrorsBackProgress.value.coerceIn(0f, 1f),
            onDismiss = { pendingSettingsImportErrors = null },
          )
        }
      }

      if (adaptiveTextColorInfoActive) {
        val adaptiveInfoBackProgress = remember { Animatable(0f) }
        LaunchedEffect(adaptiveTextColorInfoActive) {
          if (!adaptiveTextColorInfoActive) adaptiveInfoBackProgress.snapTo(0f)
        }
        if (hasBackDispatcher) {
          PredictiveBackHandler(enabled = showAdaptiveTextColorInfo) { progress ->
            try {
              progress.collect { backEvent ->
                adaptiveInfoBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                screenBackdrop?.invalidateConsumers()
              }
              menuScope.launch {
                adaptiveInfoBackProgress.animateTo(
                  targetValue = 1f,
                  animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
                )
              }
              showAdaptiveTextColorInfo = false
            } catch (e: CancellationException) {
              menuScope.launch {
                adaptiveInfoBackProgress.animateTo(
                  targetValue = 0f,
                  animationSpec = tween(durationMillis = 150, easing = StickyBarDecelerateEasing),
                )
              }
              throw e
            }
          }
        } else {
          BackHandler(enabled = showAdaptiveTextColorInfo) {
            showAdaptiveTextColorInfo = false
          }
        }
        AnimatedVisibility(
          visibleState = adaptiveTextColorInfoVisibleState,
          enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
          exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
        ) {
          val backVal = adaptiveInfoBackProgress.value.coerceIn(0f, 1f)
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Color.Black.copy(alpha = (0.38f * (1f - 0.72f * backVal)).coerceIn(0f, 0.38f))
                )
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { showAdaptiveTextColorInfo = false },
                )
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
          AdaptiveTextColorInfoDialog(
            resetKey = adaptiveTextColorInfoActive,
            disableBlur = uiState.disableBlur,
            backdrop = screenBackdrop,
            backProgress = adaptiveInfoBackProgress.value.coerceIn(0f, 1f),
            onDismiss = { showAdaptiveTextColorInfo = false },
          )
        }
      }

      if (deleteFontActive) {
        val targetFont = pendingDeleteFont ?: lastPendingDeleteFont
        if (targetFont != null) {
          val deleteFontBackProgress = remember { Animatable(0f) }
          LaunchedEffect(deleteFontActive) {
            if (!deleteFontActive) deleteFontBackProgress.snapTo(0f)
          }
          if (hasBackDispatcher) {
            PredictiveBackHandler(enabled = pendingDeleteFont != null) { progress ->
              try {
                progress.collect { backEvent ->
                  deleteFontBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                  screenBackdrop?.invalidateConsumers()
                }
                menuScope.launch {
                  deleteFontBackProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
                  )
                }
                pendingDeleteFont = null
              } catch (e: CancellationException) {
                menuScope.launch {
                  deleteFontBackProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 150, easing = StickyBarDecelerateEasing),
                  )
                }
                throw e
              }
            }
          } else {
            BackHandler(enabled = pendingDeleteFont != null) { pendingDeleteFont = null }
          }
          AnimatedVisibility(
            visibleState = deleteFontVisibleState,
            enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
            exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
          ) {
            val backVal = deleteFontBackProgress.value.coerceIn(0f, 1f)
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Color.Black.copy(alpha = (0.38f * (1f - 0.72f * backVal)).coerceIn(0f, 0.38f))
                  )
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { pendingDeleteFont = null },
                  )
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
            FreeCanvasDeleteFontConfirmDialog(
              font = targetFont,
              disableBlur = uiState.disableBlur,
              backdrop = screenBackdrop,
              backProgress = deleteFontBackProgress.value,
              onDismiss = { pendingDeleteFont = null },
              onConfirmDelete = {
                effectiveFreeCanvasRepo.deleteImportedFont(targetFont.id)
                pendingDeleteFont = null
              },
            )
          }
        }
      }

      if (menuHwDownloadVisibleState.currentState || menuHwDownloadVisibleState.targetState) {
        val renderedMenuDownloadState =
          if (menuHandwritingModelDownloadState !is HandwritingModelDownloadState.Idle) {
            menuHandwritingModelDownloadState
          } else {
            lastMenuHandwritingDialogState
          }
        val startMenuDownload: () -> Unit = {
          val queue =
            when (val current = menuHandwritingModelDownloadState) {
              is HandwritingModelDownloadState.ConfirmRequired -> current.selectedLanguages.toList()
              is HandwritingModelDownloadState.Failed -> current.retryLanguages
              else -> emptyList()
            }
          if (queue.isNotEmpty()) {
            menuHandwritingDownloadJob?.cancel()
            menuHandwritingDownloadJob =
              menuScope.launch {
                HandwritingModelDownloadController.downloadModels(context, queue) { next ->
                  if (next is HandwritingModelDownloadState.Complete) {
                    HandwritingModelStatusStore.markDownloaded(next.downloadedLanguages)
                    if (HandwritingLanguage.ENGLISH in next.downloadedLanguages) {
                      if (pendingEnableMathAfterMenuDownload) {
                        effectiveFreeCanvasRepo.setMathFunctionsDetection(true)
                        pendingEnableMathAfterMenuDownload = false
                      }
                      if (pendingEnableOverlayMathAfterMenuDownload) {
                        onToggleOverlayMathFunctionsDetection(true)
                        pendingEnableOverlayMathAfterMenuDownload = false
                      }
                    }
                  }
                  menuHandwritingModelDownloadState = next
                }
              }
          }
        }
        FreeCanvasHandwritingModelDownloadDialog(
          state = renderedMenuDownloadState,
          visibleState = menuHwDownloadVisibleState,
          disableBlur = uiState.disableBlur,
          backdrop = screenBackdrop,
          onToggleLanguageSelection = { lang ->
            val current = menuHandwritingModelDownloadState
            if (current is HandwritingModelDownloadState.ConfirmRequired) {
              val nextSelected =
                if (lang in current.selectedLanguages) current.selectedLanguages - lang
                else current.selectedLanguages + lang
              menuHandwritingModelDownloadState =
                current.copy(
                  selectedLanguages = nextSelected,
                  sourceLabel =
                    if (nextSelected.size == 1) nextSelected.first().sourceLabel
                    else "Google ML Kit · en-US & fa",
                  estimatedSizeBytes = nextSelected.sumOf { it.estimatedSizeBytes },
                )
            }
          },
          onStartDownload = startMenuDownload,
          onRetryDownload = startMenuDownload,
          onDone = {
            menuHandwritingCheckGeneration++
            menuHandwritingDownloadJob = null
            pendingEnableMathAfterMenuDownload = false
            pendingEnableOverlayMathAfterMenuDownload = false
            menuHandwritingModelDownloadState = HandwritingModelDownloadState.Idle
          },
          onCancel = {
            menuHandwritingCheckGeneration++
            menuHandwritingDownloadJob?.cancel()
            menuHandwritingDownloadJob = null
            pendingEnableMathAfterMenuDownload = false
            pendingEnableOverlayMathAfterMenuDownload = false
            menuHandwritingModelDownloadState = HandwritingModelDownloadState.Idle
          },
        )
      }

      if (menuHwDeleteVisibleState.currentState || menuHwDeleteVisibleState.targetState) {
        val deletingLang = menuPendingDeleteHandwritingLang ?: menuLastDeleteHandwritingLang
        FreeCanvasHandwritingModelDeleteDialog(
          visibleState = menuHwDeleteVisibleState,
          disableBlur = uiState.disableBlur,
          backdrop = screenBackdrop,
          language = deletingLang,
          onConfirmDelete = {
            val langToDelete = deletingLang
            menuPendingDeleteHandwritingLang = null
            HandwritingModelDownloadController.deleteModel(context, langToDelete) { deleted ->
              if (deleted) {
                HandwritingModelStatusStore.markDeleted(langToDelete)
                val langName =
                  context.getString(
                    if (langToDelete == HandwritingLanguage.PERSIAN) R.string.handwriting_lang_persian
                    else R.string.handwriting_lang_english
                  )
                Toast.makeText(
                  context,
                  context.getString(R.string.handwriting_model_deleted_named_toast, langName),
                  Toast.LENGTH_SHORT,
                ).show()
              }
            }
          },
          onCancel = { menuPendingDeleteHandwritingLang = null },
        )
      }

      if (resetConfirmActive) {
        ResetSettingsConfirmModal(
          visible = showResetConfirm,
          visibleState = resetConfirmVisibleState,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showResetConfirm = false },
          onConfirmReset = {
            onResetAllSettings()
            effectiveFreeCanvasRepo.resetAllSettings()
            showResetConfirm = false
          },
        )
      }

      if (forgetConfirmActive) {
        ForgetEasterEggConfirmModal(
          visible = showForgetEasterEggConfirm,
          visibleState = forgetConfirmVisibleState,
          disableBlur = uiState.disableBlur,
          screenBackdrop = screenBackdrop,
          onDismiss = { showForgetEasterEggConfirm = false },
          onConfirmForget = {
            onForgetEasterEgg()
            effectiveWaterCanvasRepo.forgetAndResetProgress()
            showForgetEasterEggConfirm = false
          },
        )
      }
      }

      MainMenuSaveSlotActionsOverlay(
        actionSlotIndex = mainMenuActionSlotIndex,
        onActionSlotIndexChanged = { mainMenuActionSlotIndex = it },
        freeCanvasState = mainMenuFreeCanvasState,
        freeCanvasRepository = effectiveFreeCanvasRepo,
        disableBlur = uiState.disableBlur,
        screenBackdrop = screenBackdrop,
        onOpenPdfAsViewOnly = { slotId ->
          effectiveFreeCanvasRepo.expediteInitialLoad()
          effectiveFreeCanvasRepo.openSavedPdfSlotInViewMode(slotId)
          freeCanvasOpenOriginSlot = null
          freeCanvasOpenOriginBounds = freeCanvasButtonBounds
          onStopActiveOverlay()
          freeCanvasVisible = true
        },
        onAnyDialogActiveChanged = { mainMenuSaveActionsActive = it },
        onAnyTransitioningChanged = { mainMenuSaveActionsTransitioning = it },
      )

      if (externalPdfChoiceActive) {
        Box(modifier = Modifier.fillMaxSize().zIndex(20f)) {
          ExternalPdfChoiceModal(
            visible = pendingExternalPdfChoice != null,
            visibleState = externalPdfChoiceVisibleState,
            pdfFileSummary = pendingExternalPdfChoice?.summaryName ?: lastPendingExternalPdfSummary,
            disableBlur = uiState.disableBlur,
            screenBackdrop = screenBackdrop,
            onDismiss = onDismissExternalPdfChoice,
            onChooseView = onChooseViewExternalPdf,
            onChooseEdit = onChooseEditExternalPdf,
          )
        }
      }

      if (externalXmlRestoreActive) {
        Box(modifier = Modifier.fillMaxSize().zIndex(21f)) {
          ExternalXmlRestoreModal(
            visible = pendingExternalXmlRestore != null,
            visibleState = externalXmlRestoreVisibleState,
            fileName = pendingExternalXmlRestore?.fileName ?: lastPendingExternalXmlFileName,
            disableBlur = uiState.disableBlur,
            screenBackdrop = screenBackdrop,
            onDismiss = onDismissExternalXmlRestore,
            onConfirmRestore = {
              val pending = onConsumeExternalXmlRestore() ?: return@ExternalXmlRestoreModal
              menuScope.launch {
                val result =
                  withContext(Dispatchers.IO) { parseAndValidateSettingsXml(pending.xmlText) }
                if (result.appliedCount > 0) {
                  effectiveWaterCanvasRepo.awaitInitialLoad()
                  applyValidatedSettingsImport(
                    result = result,
                    callbacks = menuSettingsCallbacks,
                    onSetSyncSettingsEnabled = onSetSyncSettingsEnabled,
                    onSelectOverlayColor = onSelectOverlayColor,
                    onSelectOverlayHighlightColor = onSelectOverlayHighlightColor,
                    onUpdateOverlayPaletteColor = onUpdatePaletteColor,
                    onUpdateOverlayHighlightPaletteColor = onUpdateHighlightPaletteColor,
                    onSaveOverlayGestureBindings = onSaveGestureBindings,
                    currentOverlayGestures = uiState.gestureBindings,
                    freeCanvasRepo = effectiveFreeCanvasRepo,
                    waterCanvasRepo = effectiveWaterCanvasRepo,
                    onSetEasterEggState = onSetEasterEggState,
                  )
                }
                if (result.errors.isNotEmpty()) {
                  pendingSettingsImportErrors = result.errors
                } else {
                  Toast.makeText(
                    context,
                    context.getString(R.string.settings_import_success, result.appliedCount),
                    Toast.LENGTH_SHORT,
                  ).show()
                }
              }
            },
          )
        }
      }

      if (externalDcfImportActive) {
        Box(modifier = Modifier.fillMaxSize().zIndex(22f)) {
          ExternalDcfImportModal(
            visible = pendingExternalDcfImport != null,
            visibleState = externalDcfImportVisibleState,
            fileSummary = pendingExternalDcfImport?.summaryName ?: lastPendingExternalDcfSummary,
            disableBlur = uiState.disableBlur,
            screenBackdrop = screenBackdrop,
            onDismiss = onDismissExternalDcfImport,
            onConfirmImport = onConfirmExternalDcfImport,
          )
        }
      }

      if (externalImageChoiceActive) {
        Box(modifier = Modifier.fillMaxSize().zIndex(23f)) {
          ExternalImageChoiceModal(
            visible = pendingExternalImageChoice != null,
            visibleState = externalImageChoiceVisibleState,
            fileSummary = pendingExternalImageChoice?.summaryName ?: lastPendingExternalImageSummary,
            disableBlur = uiState.disableBlur,
            screenBackdrop = screenBackdrop,
            onDismiss = onDismissExternalImageChoice,
            onCreateInfiniteCanvas = { onConfirmExternalImageChoice(false) },
            onCreatePagedCanvas = { onConfirmExternalImageChoice(true) },
          )
        }
      }

      AppDragDropHoverOverlay(
        visible = isDragHoveringFiles,
        isOverEditableFreeCanvas = freeCanvasVisible && !mainMenuFreeCanvasState.isPdfViewMode,
        disableBlur = uiState.disableBlur,
        backdrop = searchPopupBackdrop,
      )

      if (dropPopupActive) {
        val dismissDropPopup: () -> Unit = {
          if (!isProcessingDropImport) {
            pendingDropBatch = null
            AppDropParser.clearCachedDropFiles(context)
            activeDropPermissions?.let { runCatching { it.release() } }
            activeDropPermissions = null
          }
        }
        AppDragDropPopupModal(
          visible = pendingDropBatch != null,
          visibleState = dropPopupVisibleState,
          batch = pendingDropBatch ?: lastDropBatch,
          isProcessing = isProcessingDropImport,
          disableBlur = uiState.disableBlur,
          backdrop = searchPopupBackdrop,
          onDismiss = dismissDropPopup,
          onConfirmImport = { batch ->
            if (!isProcessingDropImport) {
              isProcessingDropImport = true
              menuScope.launch {
                try {
                  // 1. Settings XML
                  for (xmlItem in batch.settingsXmlItems) {
                    val xmlText =
                      withContext(Dispatchers.IO) {
                        runCatching {
                          context.contentResolver.openInputStream(xmlItem.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                          }
                        }.getOrNull()
                      }
                    if (xmlText == null) {
                      pendingSettingsImportErrors =
                        listOf(SettingsImportError("file", xmlItem.displayName, "Could not read XML file"))
                    } else {
                      val result = withContext(Dispatchers.IO) { parseAndValidateSettingsXml(xmlText) }
                      if (result.appliedCount > 0) {
                        effectiveWaterCanvasRepo.awaitInitialLoad()
                        applyValidatedSettingsImport(
                          result = result,
                          callbacks = menuSettingsCallbacks,
                          onSetSyncSettingsEnabled = onSetSyncSettingsEnabled,
                          onSelectOverlayColor = onSelectOverlayColor,
                          onSelectOverlayHighlightColor = onSelectOverlayHighlightColor,
                          onUpdateOverlayPaletteColor = onUpdatePaletteColor,
                          onUpdateOverlayHighlightPaletteColor = onUpdateHighlightPaletteColor,
                          onSaveOverlayGestureBindings = onSaveGestureBindings,
                          currentOverlayGestures = uiState.gestureBindings,
                          freeCanvasRepo = effectiveFreeCanvasRepo,
                          waterCanvasRepo = effectiveWaterCanvasRepo,
                          onSetEasterEggState = onSetEasterEggState,
                        )
                      }
                      if (result.errors.isNotEmpty()) {
                        pendingSettingsImportErrors = result.errors
                      } else {
                        Toast.makeText(
                          context,
                          context.getString(R.string.settings_import_success, result.appliedCount),
                          Toast.LENGTH_SHORT,
                        ).show()
                      }
                    }
                  }

                  // 2. Custom Fonts
                  if (batch.fontItems.isNotEmpty()) {
                    val fontUris = batch.fontItems.map { it.uri }
                    val result = withContext(Dispatchers.IO) { effectiveFreeCanvasRepo.importFonts(fontUris) }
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
                        result.importedFileCount > 0 ->
                          context.getString(
                            R.string.text_imported_font_multi_toast,
                            result.importedFileCount,
                          )
                        else -> context.getString(R.string.text_import_font_failed_toast)
                      }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                  }

                  // 3. Images (insert onto editable Free Canvas at drop coordinates, or open canvas first)
                  if (batch.imageItems.isNotEmpty()) {
                    val needOpenCanvas = !batch.droppedOnEditableFreeCanvas
                    if (needOpenCanvas) {
                      onStopActiveOverlay()
                      if (effectiveFreeCanvasRepo.state.value.isPdfViewMode) {
                        effectiveFreeCanvasRepo.resetToEmptyCanvas()
                      }
                      freeCanvasOpenDirectToken++
                      freeCanvasVisible = true
                    }
                    var failedCount = 0
                    batch.imageItems.forEachIndexed { idx, imgItem ->
                      val imported =
                        withContext(Dispatchers.IO) {
                          FreeCanvasImageStorage.importImageFromUri(context, imgItem.uri)
                        }
                      if (imported != null) {
                        effectiveFreeCanvasRepo.addImageAtViewportCenter(
                          imageFileId = imported.imageFileId,
                          naturalWidthPx = imported.naturalWidthPx,
                          naturalHeightPx = imported.naturalHeightPx,
                          overrideViewPoint =
                            if (!needOpenCanvas && batch.imageItems.size == 1 && idx == 0) {
                              batch.dropPositionInRoot
                            } else {
                              null
                            },
                        )
                      } else {
                        failedCount++
                      }
                    }
                    if (failedCount > 0) {
                      Toast.makeText(
                        context,
                        context.getString(R.string.image_import_failed_toast),
                        Toast.LENGTH_SHORT,
                      ).show()
                    }
                  }

                  // 4. DCF Canvas Packages
                  if (batch.dcfItems.isNotEmpty()) {
                    val pkgs =
                      withContext(Dispatchers.IO) {
                        batch.dcfItems.mapNotNull { item -> readAndDecodeDcfPackageUri(context, item.uri) }
                      }
                    if (pkgs.isNotEmpty()) {
                      showFreeCanvasNewDialog = false
                      effectiveFreeCanvasRepo.beginDcfPackageImport(
                        context = context,
                        packages = pkgs,
                        openFirst = batch.pdfItems.isEmpty() && batch.imageItems.isEmpty(),
                      )
                      onStopActiveOverlay()
                      freeCanvasOpenDirectToken++
                      freeCanvasVisible = true
                    } else {
                      Toast.makeText(
                        context,
                        context.getString(R.string.free_canvas_import_failed_toast),
                        Toast.LENGTH_SHORT,
                      ).show()
                    }
                  }

                  // 5. PDF Documents
                  if (batch.pdfItems.isNotEmpty()) {
                    val pdfUris = batch.pdfItems.map { it.uri }
                    if (onStageDroppedPdfUris != null) {
                      val stagedOk = onStageDroppedPdfUris(pdfUris)
                      if (!stagedOk) {
                        Toast.makeText(
                          context,
                          context.getString(R.string.free_canvas_import_pdf_failed_toast),
                          Toast.LENGTH_SHORT,
                        ).show()
                      }
                    } else {
                      val imported = effectiveFreeCanvasRepo.importPdfFromUri(context, pdfUris.first())
                      if (imported != null) {
                        showFreeCanvasNewDialog = false
                        onStopActiveOverlay()
                        freeCanvasOpenDirectToken++
                        freeCanvasVisible = true
                      } else {
                        Toast.makeText(
                          context,
                          context.getString(R.string.free_canvas_import_pdf_failed_toast),
                          Toast.LENGTH_SHORT,
                        ).show()
                      }
                    }
                  }
                } finally {
                  isProcessingDropImport = false
                  pendingDropBatch = null
                  AppDropParser.clearCachedDropFiles(context)
                  activeDropPermissions?.let { runCatching { it.release() } }
                  activeDropPermissions = null
                }
              }
            }
          },
        )
      }
      }
    }
  }
}
