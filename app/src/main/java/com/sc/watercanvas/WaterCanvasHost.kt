package com.sc.watercanvas

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sc.R
import com.sc.freecanvas.FreeCanvasBackgroundPresets
import com.sc.ui.components.AnimatedColorPickerModal
import com.sc.ui.components.AppHaptics
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PaletteEditTarget
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.bottomCurvedTopBarBorder
import com.sc.ui.components.captureBackdrop
import com.sc.ui.components.drawWorldRegionPageDecoration
import com.sc.ui.components.endCurvedSideBarBorder
import com.sc.ui.components.freeCanvasPageDecorationColor
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WaterDecelerateEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private val WaterAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.78f, 0.2f)

internal data class WaterWorldTransform(
  val scale: Float,
  val offsetX: Float,
  val offsetY: Float,
) {
  fun toWorld(viewPos: Offset): Vec2 =
    Vec2(
      x = ((viewPos.x - offsetX) / scale).coerceIn(0f, WATER_WORLD_WIDTH),
      y = ((viewPos.y - offsetY) / scale).coerceIn(0f, WATER_WORLD_HEIGHT),
    )

  fun toView(worldPos: Vec2): Offset =
    Offset(
      x = offsetX + worldPos.x * scale,
      y = offsetY + worldPos.y * scale,
    )
}

internal fun computeWaterWorldTransform(
  viewWidth: Float,
  viewHeight: Float,
  topReservePx: Float,
  bottomReservePx: Float,
  horizontalPadPx: Float = 16f,
): WaterWorldTransform {
  val safeW = (viewWidth - horizontalPadPx * 2f).coerceAtLeast(100f)
  val safeH = (viewHeight - topReservePx - bottomReservePx).coerceAtLeast(160f)
  val scale = minOf(safeW / WATER_WORLD_WIDTH, safeH / WATER_WORLD_HEIGHT).coerceAtLeast(0.05f)
  val contentW = WATER_WORLD_WIDTH * scale
  val contentH = WATER_WORLD_HEIGHT * scale
  val offsetX = (viewWidth - contentW) * 0.5f
  val offsetY = topReservePx + (safeH - contentH) * 0.5f
  return WaterWorldTransform(scale = scale, offsetX = offsetX, offsetY = offsetY)
}

@Composable
internal fun WaterCanvasHost(
  visible: Boolean,
  disableBlur: Boolean = false,
  animateHostVisibility: Boolean = true,
  externalTopBarActive: Boolean = false,
  introAllowed: Boolean = true,
  musicActive: Boolean = visible,
  handleTopLevelBackExternally: Boolean = false,
  onOuterBackBlockChanged: (Boolean) -> Unit = {},
  repository: WaterCanvasRepository,
  onRequestClose: () -> Unit,
  onPredictiveBackProgress: (Float) -> Unit = {},
  onPredictiveBackCancel: () -> Unit = {},
  initialTopReservePx: Float? = null,
  initialBottomReservePx: Float? = null,
  onReservesMeasured: (Float, Float) -> Unit = { _, _ -> },
  onFirstFrameReady: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val systemDark = isSystemInDarkTheme()
  val lifecycleOwner = LocalLifecycleOwner.current
  var isAppInForeground by remember { mutableStateOf(true) }
  var prevMusicActive by remember { mutableStateOf<Boolean?>(null) }

  LaunchedEffect(systemDark, repository) {
    repository.updateSystemDarkTheme(systemDark)
  }

  DisposableEffect(lifecycleOwner, musicActive) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> {
          isAppInForeground = false
          WaterCanvasAudio.setFlowingWaterIntensity(0f)
          if (musicActive) {
            WaterCanvasAudio.setAmbientMusicActive(
              active = false,
              fadeDurationSec = WaterCanvasAudio.MUSIC_LIFECYCLE_FADE_SEC,
            )
          }
        }
        Lifecycle.Event.ON_START -> {
          isAppInForeground = true
          if (musicActive) {
            WaterCanvasAudio.setAmbientMusicActive(
              active = true,
              fadeDurationSec = WaterCanvasAudio.MUSIC_LIFECYCLE_FADE_SEC,
            )
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(musicActive) {
    val previous = prevMusicActive
    prevMusicActive = musicActive
    if (musicActive) {
      if (isAppInForeground) {
        WaterCanvasAudio.setAmbientMusicActive(
          active = true,
          fadeDurationSec = WaterCanvasAudio.MUSIC_FADE_IN_SEC,
        )
      }
    } else if (previous == true) {
      WaterCanvasAudio.setAmbientMusicActive(
        active = false,
        fadeDurationSec = WaterCanvasAudio.MUSIC_FADE_OUT_SEC,
      )
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      onOuterBackBlockChanged(false)
      WaterCanvasAudio.setFlowingWaterIntensity(0f)
      WaterCanvasAudio.setAmbientMusicActive(
        active = false,
        fadeDurationSec = WaterCanvasAudio.MUSIC_FADE_OUT_SEC,
      )
    }
  }

  if (animateHostVisibility) {
    val hostVisibleState = remember { MutableTransitionState(visible) }
    hostVisibleState.targetState = visible
    val isHostActive = hostVisibleState.currentState || hostVisibleState.targetState

    AnimatedVisibility(
      visibleState = hostVisibleState,
      enter = fadeIn(tween(durationMillis = 180, easing = LinearOutSlowInEasing)),
      exit =
        slideOutVertically(
          targetOffsetY = { (it * 0.22f).roundToInt() },
          animationSpec = tween(durationMillis = 220, easing = WaterAccelerateEasing),
        ) + fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
      modifier = modifier.fillMaxSize(),
    ) {
      if (!isHostActive) return@AnimatedVisibility
      WaterCanvasHostBody(
        visible = visible,
        disableBlur = disableBlur,
        externalTopBarActive = externalTopBarActive,
        introAllowed = introAllowed,
        handleTopLevelBackExternally = handleTopLevelBackExternally,
        onOuterBackBlockChanged = onOuterBackBlockChanged,
        repository = repository,
        onRequestClose = onRequestClose,
        onPredictiveBackProgress = onPredictiveBackProgress,
        onPredictiveBackCancel = onPredictiveBackCancel,
        initialTopReservePx = initialTopReservePx,
        initialBottomReservePx = initialBottomReservePx,
        onReservesMeasured = onReservesMeasured,
        onFirstFrameReady = onFirstFrameReady,
        modifier = Modifier.fillMaxSize(),
      )
    }
  } else if (visible) {
    WaterCanvasHostBody(
      visible = visible,
      disableBlur = disableBlur,
      externalTopBarActive = externalTopBarActive,
      introAllowed = introAllowed,
      handleTopLevelBackExternally = handleTopLevelBackExternally,
      onOuterBackBlockChanged = onOuterBackBlockChanged,
      repository = repository,
      onRequestClose = onRequestClose,
      onPredictiveBackProgress = onPredictiveBackProgress,
      onPredictiveBackCancel = onPredictiveBackCancel,
      initialTopReservePx = initialTopReservePx,
      initialBottomReservePx = initialBottomReservePx,
      onReservesMeasured = onReservesMeasured,
      onFirstFrameReady = onFirstFrameReady,
      modifier = modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun WaterCanvasHostBody(
  visible: Boolean,
  disableBlur: Boolean,
  externalTopBarActive: Boolean,
  introAllowed: Boolean,
  handleTopLevelBackExternally: Boolean,
  onOuterBackBlockChanged: (Boolean) -> Unit,
  repository: WaterCanvasRepository,
  onRequestClose: () -> Unit,
  onPredictiveBackProgress: (Float) -> Unit,
  onPredictiveBackCancel: () -> Unit,
  initialTopReservePx: Float?,
  initialBottomReservePx: Float?,
  onReservesMeasured: (Float, Float) -> Unit,
  onFirstFrameReady: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by repository.state.collectAsStateWithLifecycle()
  val view = LocalView.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val waterTextMeasurer = rememberTextMeasurer()
  val waterTypography = MaterialTheme.typography
  val waterTitleText = stringResource(R.string.water_canvas_title)
  val waterLevelText = stringResource(R.string.water_canvas_level_label, uiState.levelNumber)
  val waterScoreText = stringResource(R.string.water_canvas_score_label, uiState.score)
  val waterProceedText = stringResource(R.string.water_canvas_proceed)
  var showSettingsModal by remember { mutableStateOf(false) }
  var showDifficultyInfoDialog by remember { mutableStateOf(false) }
  var editingPaletteTarget by remember { mutableStateOf<PaletteEditTarget?>(null) }

  LaunchedEffect(showSettingsModal, visible) {
    if (!showSettingsModal || !visible) {
      showDifficultyInfoDialog = false
    }
  }

  LaunchedEffect(uiState.backgroundMusicVolumeFraction, uiState.soundEffectsVolumeFraction) {
    WaterCanvasAudio.setVolumes(
      musicVolume = uiState.backgroundMusicVolumeFraction,
      sfxVolume = uiState.soundEffectsVolumeFraction,
    )
  }

  val settingsVisibleState = remember { MutableTransitionState(false) }
  val difficultyInfoVisibleState = remember { MutableTransitionState(false) }
  val colorPickerVisibleState = remember { MutableTransitionState(false) }
  settingsVisibleState.targetState = showSettingsModal
  difficultyInfoVisibleState.targetState = showDifficultyInfoDialog && showSettingsModal && visible
  colorPickerVisibleState.targetState = editingPaletteTarget != null

  var resultDismissingForAction by remember { mutableStateOf(false) }
  var latchedResultWon by remember { mutableStateOf(true) }
  var latchedResultCaughtPercent by remember { mutableIntStateOf(0) }
  var latchedResultScoreEarned by remember { mutableIntStateOf(0) }

  val isResultPhase = uiState.phase == WaterGamePhase.WON || uiState.phase == WaterGamePhase.LOST
  LaunchedEffect(uiState.phase, uiState.levelNumber) {
    if (uiState.phase == WaterGamePhase.WON || uiState.phase == WaterGamePhase.LOST) {
      resultDismissingForAction = false
      latchedResultWon = uiState.phase == WaterGamePhase.WON
      latchedResultCaughtPercent = (uiState.capturedFraction * 100f).roundToInt().coerceIn(0, 100)
      latchedResultScoreEarned = uiState.lastLevelScoreEarned
    } else {
      resultDismissingForAction = false
    }
  }

  val resultVisibleState = remember { MutableTransitionState(false) }
  resultVisibleState.targetState = isResultPhase && !resultDismissingForAction && introAllowed

  LaunchedEffect(!uiState.introSeen && introAllowed) {
    if (!uiState.introSeen && introAllowed) {
      WaterCanvasAudio.playCue(WaterAudioCue.PLAY_POPUP)
    }
  }
  LaunchedEffect(uiState.phase, introAllowed) {
    if (!introAllowed) return@LaunchedEffect
    when (uiState.phase) {
      WaterGamePhase.WON -> WaterCanvasAudio.playCue(WaterAudioCue.WIN_POPUP)
      WaterGamePhase.LOST -> WaterCanvasAudio.playCue(WaterAudioCue.LOSS_POPUP)
      else -> Unit
    }
  }

  val settingsModalActive =
    settingsVisibleState.currentState || settingsVisibleState.targetState
  val difficultyInfoActive =
    difficultyInfoVisibleState.currentState || difficultyInfoVisibleState.targetState
  val colorPickerActive =
    colorPickerVisibleState.currentState || colorPickerVisibleState.targetState
  val resultDialogActive =
    resultVisibleState.currentState || resultVisibleState.targetState

  val blurEnabled = !disableBlur
  val canvasBackdrop = if (blurEnabled) rememberBackdropCaptureState() else null
  val topModalBackdrop = if (blurEnabled) rememberBackdropCaptureState() else null

  val captureCanvasChrome =
    blurEnabled &&
      (settingsModalActive || colorPickerActive || difficultyInfoActive || !uiState.introSeen || resultDialogActive || visible)
  val captureTopModalBackdrop =
    blurEnabled && (colorPickerActive || difficultyInfoActive)

  LaunchedEffect(
    blurEnabled,
    uiState.phase,
    captureTopModalBackdrop,
    canvasBackdrop,
    topModalBackdrop,
  ) {
    if (blurEnabled && uiState.phase == WaterGamePhase.SIMULATING && canvasBackdrop != null) {
      while (true) {
        withFrameNanos {
          canvasBackdrop.invalidateConsumers()
          if (captureTopModalBackdrop) {
            topModalBackdrop?.invalidateConsumers()
          }
        }
      }
    }
  }

  LaunchedEffect(uiState.phase, isLandscape, repository) {
    if (isLandscape) {
      WaterCanvasAudio.setFlowingWaterIntensity(0f)
      return@LaunchedEffect
    }
    if (uiState.phase == WaterGamePhase.SIMULATING) {
      var lastNanos = 0L
      while (true) {
        withFrameNanos { nowNanos ->
          if (lastNanos != 0L) {
            val dtSec = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.035f)
            repository.tickPhysics(dtSec)
          }
          lastNanos = nowNanos
        }
      }
    }
  }

  val hasBackDispatcher = LocalOnBackPressedDispatcherOwner.current != null
  val subOverlayOpen =
    colorPickerTargetIsOpen(editingPaletteTarget) ||
      showDifficultyInfoDialog ||
      showSettingsModal ||
      (!uiState.introSeen && introAllowed)
  LaunchedEffect(subOverlayOpen) {
    onOuterBackBlockChanged(subOverlayOpen)
  }

  val topLevelBackEnabled =
    !handleTopLevelBackExternally &&
      visible &&
      introAllowed &&
      !colorPickerTargetIsOpen(editingPaletteTarget) &&
      !showDifficultyInfoDialog &&
      !showSettingsModal &&
      uiState.introSeen

  if (hasBackDispatcher) {
    PredictiveBackHandler(enabled = topLevelBackEnabled) { progress ->
      var clearedEdgeOnStart = false
      try {
        progress.collect { backEvent ->
          if (!clearedEdgeOnStart) {
            clearedEdgeOnStart = true
            repository.cancelActiveOrRecentEdgeStroke()
          }
          onPredictiveBackProgress(backEvent.progress.coerceIn(0f, 1f))
        }
        repository.cancelActiveOrRecentEdgeStroke()
        onRequestClose()
      } catch (e: CancellationException) {
        onPredictiveBackCancel()
        throw e
      }
    }
  }

  BackHandler(
    enabled =
      visible &&
        introAllowed &&
        (subOverlayOpen || (!handleTopLevelBackExternally && !hasBackDispatcher))
  ) {
    when {
      colorPickerTargetIsOpen(editingPaletteTarget) -> editingPaletteTarget = null
      showDifficultyInfoDialog -> showDifficultyInfoDialog = false
      showSettingsModal -> showSettingsModal = false
      !uiState.introSeen -> repository.markIntroSeen()
      !handleTopLevelBackExternally -> {
        repository.cancelActiveOrRecentEdgeStroke()
        onRequestClose()
      }
    }
  }

  var viewportSize by remember { mutableStateOf(Size.Zero) }
  var topBarSize by remember { mutableStateOf(IntSize.Zero) }
  val topBarHeightPx = if (isLandscape) 0 else topBarSize.height
  var bottomControlsHeightPx by remember { mutableIntStateOf(0) }
  val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
  val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
  val horizPadPx = with(density) { 10.dp.toPx() }

  val primaryColor = MaterialTheme.colorScheme.primary
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val glassStrokeColor =
    if (uiState.canvasBackgroundColor.luminance() < 0.45f) Color(0xFFE2E8F0)
    else Color(0xFF334155)
  val glassFillTint = Color(0x3093C5FD)

  BoxWithConstraints(
    modifier =
      modifier.fillMaxSize()
        .onSizeChanged { viewportSize = Size(it.width.toFloat(), it.height.toFloat()) }
        .testTag("water_canvas_root"),
  ) {
    val boundedWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else 0f
    val boundedHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else 0f
    val resolvedWidthPx =
      if (boundedWidthPx > 0f) boundedWidthPx else viewportSize.width.coerceAtLeast(360f)
    val resolvedHeightPx =
      if (boundedHeightPx > 0f) boundedHeightPx else viewportSize.height.coerceAtLeast(640f)
    val computedDefaultReserves =
      remember(
        resolvedWidthPx,
        resolvedHeightPx,
        density.density,
        density.fontScale,
        layoutDirection,
        statusBarTopPx,
        navBarBottomPx,
        waterTitleText,
        waterLevelText,
        waterScoreText,
        waterProceedText,
        waterTypography,
      ) {
        computeWaterSnapshotDefaultReservesPx(
          viewWidthPx = resolvedWidthPx,
          viewHeightPx = resolvedHeightPx,
          density = density,
          layoutDirection = layoutDirection,
          titleText = waterTitleText,
          levelText = waterLevelText,
          scoreText = waterScoreText,
          proceedText = waterProceedText,
          statusBarTopPx = statusBarTopPx,
          navBarBottomPx = navBarBottomPx,
          textMeasurer = waterTextMeasurer,
          typography = waterTypography,
        )
      }
    val defaultTopReserve = initialTopReservePx ?: computedDefaultReserves.topReservePx
    val defaultBottomReserve = initialBottomReservePx ?: computedDefaultReserves.bottomReservePx
    val topReserve = if (topBarHeightPx > 0) topBarHeightPx.toFloat() + 12f else defaultTopReserve
    val bottomReserve =
      if (bottomControlsHeightPx > 0) bottomControlsHeightPx.toFloat() + 18f
      else defaultBottomReserve

    LaunchedEffect(isLandscape, topReserve, bottomReserve, topBarHeightPx, bottomControlsHeightPx) {
      if (!isLandscape && topBarHeightPx > 0 && bottomControlsHeightPx > 0) {
        onReservesMeasured(topReserve, bottomReserve)
      }
    }

    val worldTransform =
      remember(resolvedWidthPx, resolvedHeightPx, topReserve, bottomReserve, horizPadPx) {
        computeWaterWorldTransform(
          viewWidth = resolvedWidthPx,
          viewHeight = resolvedHeightPx,
          topReservePx = topReserve,
          bottomReservePx = bottomReserve,
          horizontalPadPx = horizPadPx,
        )
      }

    var hasReportedFirstFrame by remember { mutableStateOf(false) }
    LaunchedEffect(
      visible,
      isLandscape,
      resolvedWidthPx,
      resolvedHeightPx,
      topBarHeightPx,
      bottomControlsHeightPx,
    ) {
      if (!visible) {
        hasReportedFirstFrame = false
        return@LaunchedEffect
      }
      if (
        !hasReportedFirstFrame &&
          resolvedWidthPx > 0f &&
          resolvedHeightPx > 0f &&
          (isLandscape || (topBarHeightPx > 0 && bottomControlsHeightPx > 0))
      ) {
        canvasBackdrop?.invalidate()
        repeat(2) { withFrameNanos {} }
        hasReportedFirstFrame = true
        onFirstFrameReady()
      }
    }
    if (introAllowed) {
      Box(
        modifier =
          Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
          },
      )
    }
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureBackdrop(
            state = topModalBackdrop,
            active = captureTopModalBackdrop,
          ),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .captureBackdrop(
              state = canvasBackdrop,
              active = captureCanvasChrome,
            ),
      ) {
        val canDraw =
          !isLandscape &&
            uiState.phase == WaterGamePhase.DRAWING &&
            uiState.introSeen &&
            introAllowed &&
            !showSettingsModal &&
            editingPaletteTarget == null

        val wobbleTransition = rememberInfiniteTransition(label = "waterDropWobble")
        val wobblePhaseRad by
          wobbleTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec =
              infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
              ),
            label = "waterDropWobblePhase",
          )

        val glassVanishAnim = remember { Animatable(0f) }
        LaunchedEffect(uiState.glassRemovedFromPhysics) {
          if (uiState.glassRemovedFromPhysics) {
            glassVanishAnim.snapTo(0f)
            glassVanishAnim.animateTo(
              targetValue = 1f,
              animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
          } else {
            glassVanishAnim.snapTo(0f)
          }
        }
        val glassVanishProgress =
          if (uiState.glassRemovedFromPhysics) glassVanishAnim.value.coerceIn(0f, 1f)
          else 0f
        val arenaDrawScratch = remember { WaterArenaDrawScratch() }

        val edgeBackSlopPx = with(density) { 40.dp.toPx() }
        Canvas(
          modifier =
            Modifier.fillMaxSize()
              .pointerInput(worldTransform, canDraw, edgeBackSlopPx) {
                if (!canDraw) return@pointerInput
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  down.consume()
                  if (
                    size.width > 0 &&
                      (down.position.x <= edgeBackSlopPx ||
                        down.position.x >= size.width - edgeBackSlopPx)
                  ) {
                    repository.markActiveStrokeStartedFromEdge()
                  }
                  repository.startStroke(worldTransform.toWorld(down.position))
                  val trackingId = down.id
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val activeChanges = event.changes.filter { it.pressed }
                    if (activeChanges.size > 1) {
                      activeChanges.forEach { it.consume() }
                      repository.cancelActiveStroke()
                      break
                    }
                    val currentChange = event.changes.firstOrNull { it.id == trackingId }
                    if (currentChange == null || !currentChange.pressed) {
                      currentChange?.consume()
                      repository.finishStroke()
                      break
                    }
                    currentChange.consume()
                    repository.appendWorldPoint(worldTransform.toWorld(currentChange.position))
                  }
                }
              }
              .testTag("water_canvas_arena"),
        ) {
          drawRect(color = uiState.canvasBackgroundColor)
          val lineColor = freeCanvasPageDecorationColor(uiState.canvasBackgroundColor)
          val safeScale = worldTransform.scale.coerceAtLeast(0.15f)
          withTransform({
            translate(left = worldTransform.offsetX, top = worldTransform.offsetY)
            scale(scaleX = safeScale, scaleY = safeScale, pivot = Offset.Zero)
          }) {
            drawWorldRegionPageDecoration(
              decoration = uiState.pageDecoration,
              lineColor = lineColor,
              visLeft = -worldTransform.offsetX / safeScale,
              visTop = -worldTransform.offsetY / safeScale,
              visRight = (size.width - worldTransform.offsetX) / safeScale,
              visBottom = (size.height - worldTransform.offsetY) / safeScale,
              patternStrokeWidth = (1.25.dp.toPx() / safeScale).coerceAtLeast(1f),
              clampToFreeCanvasSheet = false,
              decorationType = uiState.pageDecorationType,
            )
          }

          drawWaterArenaWorld(
            uiState = uiState,
            transform = worldTransform,
            wobblePhaseRad = wobblePhaseRad,
            glassVanishProgress = glassVanishProgress,
            primaryObstacleColor = primaryColor,
            boxWallColor = onSurfaceColor.copy(alpha = 0.85f),
            glassWallColor = glassStrokeColor,
            glassFillTint = glassFillTint,
            drawScratch = arenaDrawScratch,
          )
        }
      }

      if (!isLandscape) {
        WaterCanvasTopBar(
          levelNumber = uiState.levelNumber,
          score = uiState.score,
          disableBlur = disableBlur,
          backdrop = canvasBackdrop,
          hiddenForExternalBar = externalTopBarActive,
          isLandscape = false,
          onCloseClick = onRequestClose,
          onSettingsClick = { showSettingsModal = true },
          onSizeMeasured = { sz -> if (sz.width > 0 && sz.height > 0) topBarSize = sz },
          modifier = Modifier.align(Alignment.TopCenter),
        )
      }

      WaterCanvasBottomControls(
        uiState = uiState,
        disableBlur = disableBlur,
        backdrop = canvasBackdrop,
        onProceed = {
          view.performHapticFeedback(AppHaptics.expandCollapseConstant(expanded = true))
          repository.proceedSimulation()
        },
        onReset = {
          view.performHapticFeedback(AppHaptics.clickConstant())
          repository.resetDrawingOrSimulation()
        },
        onUndo = { repository.undo() },
        onRedo = { repository.redo() },
        onHeightMeasured = { h -> if (h > 0) bottomControlsHeightPx = h },
        modifier = Modifier.align(Alignment.BottomCenter),
      )

      val introVisibleState = remember { MutableTransitionState(!uiState.introSeen && introAllowed) }
      introVisibleState.targetState = !uiState.introSeen && introAllowed && !isLandscape
      if (introVisibleState.currentState || introVisibleState.targetState) {
        AnimatedVisibility(
          visibleState = introVisibleState,
          enter =
            fadeIn(tween(durationMillis = 190, easing = LinearOutSlowInEasing)) +
              scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(durationMillis = 200, easing = WaterDecelerateEasing),
              ),
          exit =
            fadeOut(tween(durationMillis = 130, easing = FastOutSlowInEasing)) +
              scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
              ),
        ) {
          WaterCanvasIntroDialog(
            disableBlur = disableBlur,
            backdrop = canvasBackdrop,
            onDismiss = { repository.markIntroSeen() },
          )
        }
      }

      if (resultDialogActive) {
        WaterCanvasResultDialog(
          visibleState = resultVisibleState,
          won = latchedResultWon,
          caughtPercent = latchedResultCaughtPercent,
          scoreEarned = latchedResultScoreEarned,
          disableBlur = disableBlur,
          backdrop = canvasBackdrop,
          onBeginDismiss = { resultDismissingForAction = true },
          onNextLevel = { repository.nextLevel() },
          onClearAndRetry = { repository.retryClearLines() },
        )
      }

      if (settingsModalActive) {
        WaterCanvasSettingsModal(
          visible = showSettingsModal,
          visibleState = settingsVisibleState,
          uiState = uiState,
          disableBlur = disableBlur,
          canvasBackdrop = canvasBackdrop,
          isChildModalOpen = colorPickerActive || difficultyInfoActive,
          onOpenDifficultyInfo = { showDifficultyInfoDialog = true },
          onDismiss = { showSettingsModal = false },
          onSelectCanvasBackground = repository::selectPresetBackgroundColor,
          onOpenCustomBackgroundPicker = {
            val defaultBg =
              if (uiState.isDarkTheme) FreeCanvasBackgroundPresets.defaultDarkColor
              else FreeCanvasBackgroundPresets.defaultLightColor
            editingPaletteTarget =
              PaletteEditTarget.CanvasBackground(
                initialColor = uiState.canvasBackgroundColor,
                defaultColor = defaultBg,
              )
          },
          onSelectPageDecoration = repository::setPageDecoration,
          onSelectPageDecorationType = repository::setPageDecorationType,
          onSelectBrushSlot = repository::selectBrushPaletteSlot,
          onOpenCustomBrushColorPicker = {
            editingPaletteTarget =
              PaletteEditTarget.WaterBrushCustom(
                slotIndex = uiState.selectedBrushSlotIndex,
                initialColor = uiState.activeBrushColor,
                defaultColor = WaterCanvasBrushPalette.defaultColor,
              )
          },
          onSelectDifficulty = repository::setDifficulty,
          onBackgroundMusicVolumeChange = repository::setBackgroundMusicVolumePercent,
          onToggleBackgroundMusicMute = repository::toggleBackgroundMusicMute,
          onSoundEffectsVolumeChange = repository::setSoundEffectsVolumePercent,
          onToggleSoundEffectsMute = repository::toggleSoundEffectsMute,
        )
      }
    }

    if (difficultyInfoActive) {
      WaterDifficultyInfoDialog(
        visible = showDifficultyInfoDialog && showSettingsModal && visible,
        visibleState = difficultyInfoVisibleState,
        disableBlur = disableBlur,
        backdrop = topModalBackdrop,
        onDismiss = { showDifficultyInfoDialog = false },
      )
    }

    if (colorPickerActive) {
      AnimatedColorPickerModal(
        editingTarget = editingPaletteTarget,
        visibleState = colorPickerVisibleState,
        brushPaletteColors = emptyList(),
        highlightPaletteColors = emptyList(),
        disableBlur = disableBlur,
        screenBackdrop = topModalBackdrop,
        onDismiss = { editingPaletteTarget = null },
        onApplyColor = { target, color ->
          when (target) {
            is PaletteEditTarget.CanvasBackground -> repository.setCustomBackgroundColor(color)
            is PaletteEditTarget.WaterBrushCustom -> repository.setCustomBrushColor(color)
            else -> Unit
          }
        },
        onResetColor = { target ->
          when (target) {
            is PaletteEditTarget.CanvasBackground -> repository.resetCanvasBackgroundColor()
            is PaletteEditTarget.WaterBrushCustom -> repository.resetCustomBrushColor()
            else -> Unit
          }
        },
      )
    }

    if (isLandscape) {
      val railWidthDp = with(density) { topBarSize.width.toDp() }.coerceAtLeast(92.dp)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .pointerInput(Unit) { detectTapGestures {} }
            .displayCutoutPadding()
            .navigationBarsPadding()
            .absolutePadding(left = railWidthDp + 20.dp, right = 24.dp, top = 24.dp, bottom = 24.dp)
            .testTag("water_canvas_landscape_overlay"),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.widthIn(max = 380.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.water_canvas_landscape_overlay_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
          Text(
            text = stringResource(R.string.water_canvas_landscape_overlay_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          val quitInteraction = remember { MutableInteractionSource() }
          val quitTactile = rememberTactileMotion(quitInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              quitTactile.triggerClickBounce()
              onRequestClose()
            },
            interactionSource = quitInteraction,
            shape = CircleShape,
            modifier =
              Modifier.padding(top = 4.dp)
                .heightIn(min = 48.dp)
                .tactileScale(quitTactile)
                .testTag("water_canvas_landscape_quit_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.water_canvas_quit),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      WaterCanvasTopBar(
        levelNumber = uiState.levelNumber,
        score = uiState.score,
        disableBlur = disableBlur,
        backdrop = canvasBackdrop,
        hiddenForExternalBar = false,
        isLandscape = true,
        onCloseClick = onRequestClose,
        onSettingsClick = {},
        onSizeMeasured = { sz -> if (sz.width > 0 && sz.height > 0) topBarSize = sz },
        modifier = Modifier.align(AbsoluteAlignment.CenterLeft),
      )
    }
  }
}

private fun colorPickerTargetIsOpen(target: PaletteEditTarget?): Boolean = target != null

private val waterVectorPathCacheLock = Any()
private val waterVectorPathCache =
  HashMap<Pair<List<androidx.compose.ui.graphics.vector.PathNode>, PathFillType>, Path>(16)

private fun getCachedVectorPath(
  pathData: List<androidx.compose.ui.graphics.vector.PathNode>,
  fillType: PathFillType,
): Path {
  val key = pathData to fillType
  synchronized(waterVectorPathCacheLock) {
    waterVectorPathCache[key]?.let { return it }
  }
  val built =
    PathParser().addPathNodes(pathData).toPath().apply {
      this.fillType = fillType
    }
  synchronized(waterVectorPathCacheLock) {
    waterVectorPathCache[key]?.let { return it }
    if (waterVectorPathCache.size < 64) {
      waterVectorPathCache[key] = built
    }
  }
  return built
}

private fun DrawScope.drawVectorNode(node: VectorNode, tint: Color) {
  when (node) {
    is VectorPath -> {
      val path = getCachedVectorPath(node.pathData, node.pathFillType)
      if (node.fill != null) {
        val fillBaseAlpha = (node.fill as? SolidColor)?.value?.alpha ?: 1f
        val fillAlpha = (tint.alpha * node.fillAlpha * fillBaseAlpha).coerceIn(0f, 1f)
        if (fillAlpha > 0f) {
          drawPath(path = path, color = tint.copy(alpha = fillAlpha))
        }
      }
      if (node.stroke != null && node.strokeLineWidth > 0f) {
        val strokeBaseAlpha = (node.stroke as? SolidColor)?.value?.alpha ?: 1f
        val strokeAlpha = (tint.alpha * node.strokeAlpha * strokeBaseAlpha).coerceIn(0f, 1f)
        if (strokeAlpha > 0f) {
          drawPath(
            path = path,
            color = tint.copy(alpha = strokeAlpha),
            style =
              Stroke(
                width = node.strokeLineWidth,
                miter = node.strokeLineMiter,
                cap = node.strokeLineCap,
                join = node.strokeLineJoin,
              ),
          )
        }
      }
    }
    is VectorGroup -> {
      withTransform({
        if (node.translationX != 0f || node.translationY != 0f) {
          translate(left = node.translationX, top = node.translationY)
        }
        if (node.rotation != 0f) {
          rotate(degrees = node.rotation, pivot = Offset(node.pivotX, node.pivotY))
        }
        if (node.scaleX != 1f || node.scaleY != 1f) {
          scale(scaleX = node.scaleX, scaleY = node.scaleY, pivot = Offset(node.pivotX, node.pivotY))
        }
      }) {
        if (node.clipPathData.isNotEmpty()) {
          val clip = getCachedVectorPath(node.clipPathData, PathFillType.NonZero)
          clipPath(clip) {
            for (child in node) {
              drawVectorNode(child, tint)
            }
          }
        } else {
          for (child in node) {
            drawVectorNode(child, tint)
          }
        }
      }
    }
  }
}

private fun DrawScope.drawVectorImage(
  imageVector: ImageVector,
  tint: Color,
  topLeft: Offset,
  size: Size,
  layoutDirection: LayoutDirection,
) {
  val vw = imageVector.viewportWidth.takeIf { it > 0f } ?: return
  val vh = imageVector.viewportHeight.takeIf { it > 0f } ?: return
  val shouldMirror = imageVector.autoMirror && layoutDirection == LayoutDirection.Rtl
  withTransform({
    translate(left = topLeft.x, top = topLeft.y)
    if (shouldMirror) {
      translate(left = size.width, top = 0f)
      scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
    }
    scale(scaleX = size.width / vw, scaleY = size.height / vh, pivot = Offset.Zero)
  }) {
    drawVectorNode(imageVector.root, tint)
  }
}

internal data class WaterDefaultReservesPx(
  val topReservePx: Float,
  val bottomReservePx: Float,
)

internal class WaterSnapshotChromeLayout(
  val topH: Float,
  val rowLeft: Float,
  val rowRight: Float,
  val topIconSize: Float,
  val titleLeft: Float,
  val availTitleW: Float,
  val centerColH: Float,
  val levelH: Float,
  val scoreH: Float,
  val levelLayout: TextLayoutResult?,
  val scoreLayout: TextLayoutResult?,
  val fittedTitleLayout: TextLayoutResult?,
  val levelFallbackPaint: android.graphics.Paint,
  val scoreFallbackPaint: android.graphics.Paint,
  val proceedTextPaint: android.graphics.Paint,
  val fittedProceedLayout: TextLayoutResult?,
  val pillW: Float,
  val pillH: Float,
  val buttonRowH: Float,
  val scaledSmallD: Float,
  val scaledSmallR: Float,
  val scaledGap: Float,
  val scaledPadH: Float,
  val proceedW: Float,
  val scaledPlaySize: Float,
  val scaledPlayGap: Float,
  val shrinkRatio: Float,
  val topReservePx: Float,
  val bottomReservePx: Float,
)

internal class WaterCanvasSnapshotPrepared(
  val outW: Int,
  val outH: Int,
  val scaleDown: Float,
  val scaledDensity: Density,
  val layoutDirection: LayoutDirection,
  val uiState: WaterCanvasUiState,
  val primaryObstacleColor: Color,
  val onSurfaceColor: Color,
  val surfaceContainerHighColor: Color,
  val surfaceContainerHighestColor: Color,
  val errorColor: Color,
  val tertiaryColor: Color,
  val outlineVariantColor: Color,
  val primaryContainerColor: Color,
  val onPrimaryContainerColor: Color,
  val onPrimaryColor: Color,
  val secondaryColor: Color,
  val onSecondaryColor: Color,
  val secondaryContainerColor: Color,
  val onSecondaryContainerColor: Color,
  val onSurfaceVariantColor: Color,
  val titleText: String,
  val levelText: String,
  val scoreText: String,
  val proceedText: String,
  val scaledStatusTopPx: Float,
  val scaledNavBottomPx: Float,
  val topReserveOverrideScaledPx: Float?,
  val bottomReserveOverrideScaledPx: Float?,
  val disableBlur: Boolean,
  val chrome: WaterSnapshotChromeLayout,
)

private fun computeWaterSnapshotChromeLayout(
  viewWidthPx: Float,
  viewHeightPx: Float,
  scaledDensity: Density,
  layoutDirection: LayoutDirection,
  onSurfaceColor: Color,
  primaryObstacleColor: Color,
  titleText: String,
  levelText: String,
  scoreText: String,
  proceedText: String,
  scaledStatusTopPx: Float,
  scaledNavBottomPx: Float,
  scaleDown: Float,
  textMeasurer: TextMeasurer?,
  typography: Typography,
): WaterSnapshotChromeLayout {
  fun dp(v: Float): Float = (v * scaledDensity.density)
  fun sp(v: Float): Float = (v * scaledDensity.density * scaledDensity.fontScale)

  val levelStyle = typography.titleSmall.copy(fontWeight = FontWeight.Bold)
  val scoreStyle = typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
  val levelLayout =
    textMeasurer?.measure(
      text = levelText,
      style = levelStyle,
      maxLines = 1,
      softWrap = false,
      density = scaledDensity,
      layoutDirection = layoutDirection,
    )
  val scoreLayout =
    textMeasurer?.measure(
      text = scoreText,
      style = scoreStyle,
      maxLines = 1,
      softWrap = false,
      density = scaledDensity,
      layoutDirection = layoutDirection,
    )
  val levelFallbackPaint =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = onSurfaceColor.toArgb()
      textSize = sp(14f)
      typeface = android.graphics.Typeface.DEFAULT_BOLD
      textAlign = android.graphics.Paint.Align.CENTER
    }
  val scoreFallbackPaint =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = primaryObstacleColor.toArgb()
      textSize = sp(12f)
      typeface = android.graphics.Typeface.DEFAULT_BOLD
      textAlign = android.graphics.Paint.Align.CENTER
    }
  val levelW = levelLayout?.size?.width?.toFloat() ?: levelFallbackPaint.measureText(levelText)
  val scoreW = scoreLayout?.size?.width?.toFloat() ?: scoreFallbackPaint.measureText(scoreText)
  val levelH = levelLayout?.size?.height?.toFloat() ?: sp(20f)
  val scoreH = scoreLayout?.size?.height?.toFloat() ?: sp(16f)
  val centerColW = maxOf(levelW, scoreW) + dp(8f)
  val centerColH = levelH + dp(1f) + scoreH

  val maxRowW = minOf(viewWidthPx, dp(720f))
  val rowLeft = (viewWidthPx - maxRowW) * 0.5f + dp(12f)
  val rowRight = (viewWidthPx + maxRowW) * 0.5f - dp(12f)
  val rowSpan = (rowRight - rowLeft).coerceAtLeast(0f)
  val topIconSize = dp(36f)
  val titleLeft = rowLeft + topIconSize + dp(8f)
  val eachSideW = ((rowSpan - centerColW).coerceAtLeast(0f)) * 0.5f
  val centerColLeftBound = rowLeft + eachSideW
  val availTitleW = (centerColLeftBound - dp(6f) - titleLeft).coerceAtLeast(0f)
  val fittedTitleLayout =
    if (availTitleW > dp(8f) && textMeasurer != null) {
      val baseTitleStyle = typography.titleMedium.copy(fontWeight = FontWeight.Bold)
      var candidateSp = baseTitleStyle.fontSize.value
      var chosenLayout =
        textMeasurer.measure(
          text = titleText,
          style = baseTitleStyle,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          constraints = Constraints(maxWidth = availTitleW.roundToInt().coerceAtLeast(1)),
          density = scaledDensity,
          layoutDirection = layoutDirection,
        )
      while (
        (chosenLayout.didOverflowWidth || chosenLayout.hasVisualOverflow) &&
          candidateSp > 10f
      ) {
        candidateSp = (candidateSp - 0.5f).coerceAtLeast(10f)
        chosenLayout =
          textMeasurer.measure(
            text = titleText,
            style = baseTitleStyle.copy(fontSize = candidateSp.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = availTitleW.roundToInt().coerceAtLeast(1)),
            density = scaledDensity,
            layoutDirection = layoutDirection,
          )
        if (candidateSp <= 10f) break
      }
      chosenLayout
    } else {
      null
    }
  val topRowH = maxOf(dp(48f), centerColH, fittedTitleLayout?.size?.height?.toFloat() ?: 0f)
  val topH = minOf(scaledStatusTopPx + dp(20f) + topRowH, viewHeightPx * 0.35f)

  val proceedStyle = typography.labelLarge.copy(fontWeight = FontWeight.Bold)
  val baseProceedLayout =
    textMeasurer?.measure(
      text = proceedText,
      style = proceedStyle,
      maxLines = 1,
      softWrap = false,
      density = scaledDensity,
      layoutDirection = layoutDirection,
    )
  val proceedTextPaint =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      textSize = sp(14f)
      letterSpacing = 0.007f
      typeface = android.graphics.Typeface.DEFAULT_BOLD
      textAlign = android.graphics.Paint.Align.LEFT
    }
  val proceedLabelW =
    baseProceedLayout?.size?.width?.toFloat() ?: proceedTextPaint.measureText(proceedText)
  val proceedLabelH = baseProceedLayout?.size?.height?.toFloat() ?: sp(20f)
  val proceedIconSize = dp(20f)
  val proceedGap = dp(5f)
  val naturalProceedW = maxOf(dp(58f), dp(32f) + proceedIconSize + proceedGap + proceedLabelW)
  val smallBtnDiameter = dp(48f)
  val btnSpacing = dp(6f)
  val pillPadH = dp(8f)
  val pillPadV = dp(6f)
  val maxAllowedPillW = (viewWidthPx - dp(32f)).coerceAtLeast(dp(120f))
  val naturalPillW = pillPadH * 2f + smallBtnDiameter * 3f + btnSpacing * 3f + naturalProceedW
  val pillW = minOf(naturalPillW, maxAllowedPillW)
  val shrinkRatio = (pillW / naturalPillW).coerceIn(0.45f, 1f)
  val scaledSmallD = smallBtnDiameter * shrinkRatio
  val scaledSmallR = scaledSmallD * 0.5f
  val scaledGap = btnSpacing * shrinkRatio
  val scaledPadH = pillPadH * shrinkRatio
  val proceedW =
    (pillW - scaledPadH * 2f - scaledSmallD * 3f - scaledGap * 3f)
      .coerceAtLeast(scaledSmallD * 1.4f)
  val scaledPlaySize = proceedIconSize * shrinkRatio
  val scaledPlayGap = proceedGap * shrinkRatio
  val maxProceedTextW =
    (proceedW - dp(32f) * shrinkRatio - scaledPlaySize - scaledPlayGap).coerceAtLeast(dp(12f))
  val fittedProceedLayout =
    if (textMeasurer != null) {
      var candSp = proceedStyle.fontSize.value * shrinkRatio.coerceAtLeast(0.85f)
      var res =
        textMeasurer.measure(
          text = proceedText,
          style = proceedStyle.copy(fontSize = candSp.sp),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          constraints = Constraints(maxWidth = maxProceedTextW.roundToInt().coerceAtLeast(1)),
          density = scaledDensity,
          layoutDirection = layoutDirection,
        )
      while ((res.didOverflowWidth || res.hasVisualOverflow) && candSp > 10f) {
        candSp = (candSp - 0.5f).coerceAtLeast(10f)
        res =
          textMeasurer.measure(
            text = proceedText,
            style = proceedStyle.copy(fontSize = candSp.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = maxProceedTextW.roundToInt().coerceAtLeast(1)),
            density = scaledDensity,
            layoutDirection = layoutDirection,
          )
        if (candSp <= 10f) break
      }
      res
    } else {
      null
    }
  val fittedProceedH = fittedProceedLayout?.size?.height?.toFloat() ?: proceedLabelH
  val buttonRowH = maxOf(scaledSmallD, maxOf(dp(48f), maxOf(scaledPlaySize, fittedProceedH) + dp(20f)))
  val pillH = buttonRowH + pillPadV * 2f
  val bottomChromeTotalH = scaledNavBottomPx + dp(12f) + dp(14f) + dp(8f) + pillH + dp(12f)

  return WaterSnapshotChromeLayout(
    topH = topH,
    rowLeft = rowLeft,
    rowRight = rowRight,
    topIconSize = topIconSize,
    titleLeft = titleLeft,
    availTitleW = availTitleW,
    centerColH = centerColH,
    levelH = levelH,
    scoreH = scoreH,
    levelLayout = levelLayout,
    scoreLayout = scoreLayout,
    fittedTitleLayout = fittedTitleLayout,
    levelFallbackPaint = levelFallbackPaint,
    scoreFallbackPaint = scoreFallbackPaint,
    proceedTextPaint = proceedTextPaint,
    fittedProceedLayout = fittedProceedLayout,
    pillW = pillW,
    pillH = pillH,
    buttonRowH = buttonRowH,
    scaledSmallD = scaledSmallD,
    scaledSmallR = scaledSmallR,
    scaledGap = scaledGap,
    scaledPadH = scaledPadH,
    proceedW = proceedW,
    scaledPlaySize = scaledPlaySize,
    scaledPlayGap = scaledPlayGap,
    shrinkRatio = shrinkRatio,
    topReservePx = topH + 12f * scaleDown,
    bottomReservePx = bottomChromeTotalH + 18f * scaleDown,
  )
}

internal fun computeWaterSnapshotDefaultReservesPx(
  viewWidthPx: Float,
  viewHeightPx: Float,
  density: Density,
  layoutDirection: LayoutDirection = LayoutDirection.Ltr,
  titleText: String = "Water Canvas",
  levelText: String = "Level 1",
  scoreText: String = "Score: 0",
  proceedText: String = "Proceed",
  statusBarTopPx: Float = 0f,
  navBarBottomPx: Float = 0f,
  textMeasurer: TextMeasurer? = null,
  typography: Typography = Typography(),
): WaterDefaultReservesPx {
  val layout =
    computeWaterSnapshotChromeLayout(
      viewWidthPx = viewWidthPx.coerceAtLeast(100f),
      viewHeightPx = viewHeightPx.coerceAtLeast(160f),
      scaledDensity = density,
      layoutDirection = layoutDirection,
      onSurfaceColor = Color.Black,
      primaryObstacleColor = Color.Blue,
      titleText = titleText,
      levelText = levelText,
      scoreText = scoreText,
      proceedText = proceedText,
      scaledStatusTopPx = statusBarTopPx,
      scaledNavBottomPx = navBarBottomPx,
      scaleDown = 1f,
      textMeasurer = textMeasurer,
      typography = typography,
    )
  return WaterDefaultReservesPx(
    topReservePx = layout.topReservePx,
    bottomReservePx = layout.bottomReservePx,
  )
}

internal fun prepareWaterCanvasSnapshot(
  widthPx: Int,
  heightPx: Int,
  density: Density,
  layoutDirection: LayoutDirection,
  uiState: WaterCanvasUiState,
  primaryObstacleColor: Color,
  onSurfaceColor: Color,
  surfaceContainerHighColor: Color,
  surfaceContainerHighestColor: Color,
  errorColor: Color,
  tertiaryColor: Color,
  outlineVariantColor: Color,
  primaryContainerColor: Color = primaryObstacleColor.copy(alpha = 0.22f),
  onPrimaryContainerColor: Color = onSurfaceColor,
  onPrimaryColor: Color = Color.White,
  secondaryColor: Color = primaryObstacleColor,
  onSecondaryColor: Color = Color.White,
  secondaryContainerColor: Color = surfaceContainerHighestColor,
  onSecondaryContainerColor: Color = onSurfaceColor,
  onSurfaceVariantColor: Color = onSurfaceColor.copy(alpha = 0.72f),
  titleText: String = "Water Canvas",
  levelText: String = "Level ${uiState.levelNumber}",
  scoreText: String = "Score: ${uiState.score}",
  proceedText: String = "Proceed",
  statusBarTopPx: Float = 0f,
  navBarBottomPx: Float = 0f,
  topReserveOverridePx: Float? = null,
  bottomReserveOverridePx: Float? = null,
  disableBlur: Boolean = false,
  textMeasurer: TextMeasurer? = null,
  typography: Typography = Typography(),
  maxSide: Int = 2560,
): WaterCanvasSnapshotPrepared? {
  if (widthPx <= 0 || heightPx <= 0) return null
  val safeMaxSide = maxSide.coerceAtLeast(128)
  val scaleDown = minOf(1f, safeMaxSide.toFloat() / maxOf(widthPx, heightPx).coerceAtLeast(1))
  val outW = (widthPx * scaleDown).roundToInt().coerceIn(32, safeMaxSide)
  val outH = (heightPx * scaleDown).roundToInt().coerceIn(32, safeMaxSide)
  val scaledDensity =
    Density(
      density = (density.density * scaleDown).coerceAtLeast(0.5f),
      fontScale = density.fontScale,
    )
  val scaledStatusTopPx = statusBarTopPx * scaleDown
  val scaledNavBottomPx = navBarBottomPx * scaleDown
  val chrome =
    computeWaterSnapshotChromeLayout(
      viewWidthPx = outW.toFloat(),
      viewHeightPx = outH.toFloat(),
      scaledDensity = scaledDensity,
      layoutDirection = layoutDirection,
      onSurfaceColor = onSurfaceColor,
      primaryObstacleColor = primaryObstacleColor,
      titleText = titleText,
      levelText = levelText,
      scoreText = scoreText,
      proceedText = proceedText,
      scaledStatusTopPx = scaledStatusTopPx,
      scaledNavBottomPx = scaledNavBottomPx,
      scaleDown = scaleDown,
      textMeasurer = textMeasurer,
      typography = typography,
    )
  return WaterCanvasSnapshotPrepared(
    outW = outW,
    outH = outH,
    scaleDown = scaleDown,
    scaledDensity = scaledDensity,
    layoutDirection = layoutDirection,
    uiState = uiState,
    primaryObstacleColor = primaryObstacleColor,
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
    titleText = titleText,
    levelText = levelText,
    scoreText = scoreText,
    proceedText = proceedText,
    scaledStatusTopPx = scaledStatusTopPx,
    scaledNavBottomPx = scaledNavBottomPx,
    topReserveOverrideScaledPx = topReserveOverridePx?.let { it * scaleDown },
    bottomReserveOverrideScaledPx = bottomReserveOverridePx?.let { it * scaleDown },
    disableBlur = disableBlur,
    chrome = chrome,
  )
}

internal fun renderPreparedWaterCanvasSnapshot(prepared: WaterCanvasSnapshotPrepared): ImageBitmap? {
  val outW = prepared.outW
  val outH = prepared.outH
  val scaledDensity = prepared.scaledDensity
  val layoutDirection = prepared.layoutDirection
  val uiState = prepared.uiState
  val primaryObstacleColor = prepared.primaryObstacleColor
  val onSurfaceColor = prepared.onSurfaceColor
  val surfaceContainerHighColor = prepared.surfaceContainerHighColor
  val surfaceContainerHighestColor = prepared.surfaceContainerHighestColor
  val errorColor = prepared.errorColor
  val tertiaryColor = prepared.tertiaryColor
  val outlineVariantColor = prepared.outlineVariantColor
  val primaryContainerColor = prepared.primaryContainerColor
  val onPrimaryContainerColor = prepared.onPrimaryContainerColor
  val onPrimaryColor = prepared.onPrimaryColor
  val secondaryColor = prepared.secondaryColor
  val onSecondaryColor = prepared.onSecondaryColor
  val secondaryContainerColor = prepared.secondaryContainerColor
  val onSecondaryContainerColor = prepared.onSecondaryContainerColor
  val onSurfaceVariantColor = prepared.onSurfaceVariantColor
  val titleText = prepared.titleText
  val levelText = prepared.levelText
  val scoreText = prepared.scoreText
  val proceedText = prepared.proceedText
  val scaledStatusTopPx = prepared.scaledStatusTopPx
  val scaledNavBottomPx = prepared.scaledNavBottomPx
  val disableBlur = prepared.disableBlur
  val chrome = prepared.chrome

  return runCatching {
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val composeBitmap = bmp.asImageBitmap()
    val drawScope = CanvasDrawScope()
    val size = Size(outW.toFloat(), outH.toFloat())
    val glassStrokeColor =
      if (uiState.canvasBackgroundColor.luminance() < 0.45f) Color(0xFFE2E8F0)
      else Color(0xFF334155)
    val glassFillTint = Color(0x3093C5FD)
    val chromeAlpha = if (disableBlur) 1f else POPUP_BLUR_ACTIVE_ALPHA

    fun dp(v: Float): Float = (v * scaledDensity.density)
    fun sp(v: Float): Float = (v * scaledDensity.density * scaledDensity.fontScale)

    val topH = chrome.topH
    val rowLeft = chrome.rowLeft
    val rowRight = chrome.rowRight
    val topIconSize = chrome.topIconSize
    val titleLeft = chrome.titleLeft
    val availTitleW = chrome.availTitleW
    val centerColH = chrome.centerColH
    val levelH = chrome.levelH
    val scoreH = chrome.scoreH
    val levelLayout = chrome.levelLayout
    val scoreLayout = chrome.scoreLayout
    val fittedTitleLayout = chrome.fittedTitleLayout
    val levelFallbackPaint = chrome.levelFallbackPaint
    val scoreFallbackPaint = chrome.scoreFallbackPaint
    val proceedTextPaint = chrome.proceedTextPaint
    val fittedProceedLayout = chrome.fittedProceedLayout
    val pillW = chrome.pillW
    val pillH = chrome.pillH
    val buttonRowH = chrome.buttonRowH
    val scaledSmallD = chrome.scaledSmallD
    val scaledSmallR = chrome.scaledSmallR
    val scaledGap = chrome.scaledGap
    val scaledPadH = chrome.scaledPadH
    val proceedW = chrome.proceedW
    val scaledPlaySize = chrome.scaledPlaySize
    val scaledPlayGap = chrome.scaledPlayGap
    val shrinkRatio = chrome.shrinkRatio

    val topReservePx = prepared.topReserveOverrideScaledPx ?: chrome.topReservePx
    val bottomReservePx = prepared.bottomReserveOverrideScaledPx ?: chrome.bottomReservePx
    val horizPadPx = with(scaledDensity) { 10.dp.toPx() }
    val worldTransform =
      computeWaterWorldTransform(
        viewWidth = size.width.coerceAtLeast(100f),
        viewHeight = size.height.coerceAtLeast(160f),
        topReservePx = topReservePx,
        bottomReservePx = bottomReservePx,
        horizontalPadPx = horizPadPx,
      )

    drawScope.draw(
      density = scaledDensity,
      layoutDirection = layoutDirection,
      canvas = androidx.compose.ui.graphics.Canvas(composeBitmap),
      size = size,
    ) {
      drawRect(color = uiState.canvasBackgroundColor, size = size)
      val lineColor = freeCanvasPageDecorationColor(uiState.canvasBackgroundColor)
      val safeScale = worldTransform.scale.coerceAtLeast(0.15f)
      withTransform({
        translate(left = worldTransform.offsetX, top = worldTransform.offsetY)
        scale(scaleX = safeScale, scaleY = safeScale, pivot = Offset.Zero)
      }) {
        drawWorldRegionPageDecoration(
          decoration = uiState.pageDecoration,
          lineColor = lineColor,
          visLeft = -worldTransform.offsetX / safeScale,
          visTop = -worldTransform.offsetY / safeScale,
          visRight = (size.width - worldTransform.offsetX) / safeScale,
          visBottom = (size.height - worldTransform.offsetY) / safeScale,
          patternStrokeWidth = (1.25.dp.toPx() / safeScale).coerceAtLeast(1f),
          clampToFreeCanvasSheet = false,
          decorationType = uiState.pageDecorationType,
        )
      }

      drawWaterArenaWorld(
        uiState = uiState,
        transform = worldTransform,
        wobblePhaseRad = 0f,
        glassVanishProgress = if (uiState.glassRemovedFromPhysics) 1f else 0f,
        primaryObstacleColor = primaryObstacleColor,
        boxWallColor = onSurfaceColor.copy(alpha = 0.85f),
        glassWallColor = glassStrokeColor,
        glassFillTint = glassFillTint,
        drawScratch = WaterArenaDrawScratch(),
      )

      val native = drawContext.canvas.nativeCanvas

      // 1. Authentic WaterCanvasTopBar
      val topCorner = minOf(dp(24f), minOf(size.width * 0.5f, topH))
      val topBarColor = surfaceContainerHighColor.copy(alpha = chromeAlpha)
      if (disableBlur && topH > dp(4f)) {
        val shadowOffset = dp(2f)
        val shadowColor = Color.Black.copy(alpha = 0.08f)
        if (topH > topCorner && topCorner > 0.5f) {
          drawRoundRect(
            color = shadowColor,
            topLeft = Offset(0f, (topH - 2f * topCorner + shadowOffset).coerceAtLeast(0f)),
            size = Size(size.width, 2f * topCorner),
            cornerRadius = CornerRadius(topCorner, topCorner),
          )
        } else {
          drawRect(
            color = shadowColor,
            topLeft = Offset(0f, shadowOffset),
            size = Size(size.width, topH),
          )
        }
      }
      if (topH > topCorner && topCorner > 0.5f) {
        val straightH = (topH - topCorner).coerceAtLeast(0f)
        drawRect(
          color = topBarColor,
          topLeft = Offset.Zero,
          size = Size(size.width, straightH),
        )
        drawRoundRect(
          color = topBarColor,
          topLeft = Offset(0f, (topH - 2f * topCorner).coerceAtLeast(0f)),
          size = Size(size.width, 2f * topCorner),
          cornerRadius = CornerRadius(topCorner, topCorner),
        )
      } else {
        drawRect(color = topBarColor, topLeft = Offset.Zero, size = Size(size.width, topH))
      }

      val strokePx = dp(1f)
      val halfStroke = strokePx * 0.5f
      val borderColor = outlineVariantColor.copy(alpha = 0.5f)
      if (topCorner > halfStroke) {
        val leftRect =
          androidx.compose.ui.geometry.Rect(
            left = halfStroke,
            top = topH - 2f * topCorner + halfStroke,
            right = 2f * topCorner - halfStroke,
            bottom = topH - halfStroke,
          )
        val rightRect =
          androidx.compose.ui.geometry.Rect(
            left = size.width - 2f * topCorner + halfStroke,
            top = topH - 2f * topCorner + halfStroke,
            right = size.width - halfStroke,
            bottom = topH - halfStroke,
          )
        val topBorderPath =
          Path().apply {
            arcTo(rect = leftRect, startAngleDegrees = 180f, sweepAngleDegrees = -90f, forceMoveTo = true)
            lineTo(size.width - topCorner, topH - halfStroke)
            arcTo(rect = rightRect, startAngleDegrees = 90f, sweepAngleDegrees = -90f, forceMoveTo = false)
          }
        drawPath(
          path = topBorderPath,
          color = borderColor,
          style = Stroke(width = strokePx, cap = StrokeCap.Butt),
        )
      } else {
        drawLine(
          color = borderColor,
          start = Offset(0f, topH - halfStroke),
          end = Offset(size.width, topH - halfStroke),
          strokeWidth = strokePx,
        )
      }

      val rowCy = scaledStatusTopPx + (topH - scaledStatusTopPx) * 0.5f
      val topSquircleR = dp(12f)
      val topSquircleTopLeft = Offset(rowLeft, rowCy - topIconSize * 0.5f)
      drawRoundRect(
        color = primaryContainerColor,
        topLeft = topSquircleTopLeft,
        size = Size(topIconSize, topIconSize),
        cornerRadius = CornerRadius(topSquircleR, topSquircleR),
      )
      drawVectorImage(
        imageVector = Icons.Rounded.WaterDrop,
        tint = onPrimaryContainerColor,
        topLeft = Offset(topSquircleTopLeft.x + dp(7f), topSquircleTopLeft.y + dp(7f)),
        size = Size(dp(22f), dp(22f)),
        layoutDirection = layoutDirection,
      )

      // Right 48.dp Settings & ArrowUpward buttons
      val topBtnR = dp(24f)
      val topCloseCx = rowRight - topBtnR
      val topSettingsCx = topCloseCx - topBtnR * 2f - dp(6f)
      val topActionIconSize = dp(20f)
      val topActionHalf = topActionIconSize * 0.5f
      drawCircle(color = secondaryContainerColor, radius = topBtnR, center = Offset(topSettingsCx, rowCy))
      drawVectorImage(
        imageVector = Icons.Rounded.Settings,
        tint = onSecondaryContainerColor,
        topLeft = Offset(topSettingsCx - topActionHalf, rowCy - topActionHalf),
        size = Size(topActionIconSize, topActionIconSize),
        layoutDirection = layoutDirection,
      )
      drawCircle(color = secondaryColor, radius = topBtnR, center = Offset(topCloseCx, rowCy))
      drawVectorImage(
        imageVector = Icons.Rounded.ArrowUpward,
        tint = onSecondaryColor,
        topLeft = Offset(topCloseCx - topActionHalf, rowCy - topActionHalf),
        size = Size(topActionIconSize, topActionIconSize),
        layoutDirection = layoutDirection,
      )

      // Center Level + Score stack (dead center between weight(1f) sides)
      val centerColTop = rowCy - centerColH * 0.5f
      if (levelLayout != null && scoreLayout != null) {
        drawText(
          textLayoutResult = levelLayout,
          color = onSurfaceColor,
          topLeft = Offset((size.width - levelLayout.size.width) * 0.5f, centerColTop),
        )
        drawText(
          textLayoutResult = scoreLayout,
          color = primaryObstacleColor,
          topLeft =
            Offset(
              (size.width - scoreLayout.size.width) * 0.5f,
              centerColTop + levelLayout.size.height + dp(1f),
            ),
        )
      } else {
        val levelFm = levelFallbackPaint.fontMetrics
        val scoreFm = scoreFallbackPaint.fontMetrics
        val levelCenterY = centerColTop + levelH * 0.5f
        val scoreCenterY = centerColTop + levelH + dp(1f) + scoreH * 0.5f
        native.drawText(
          levelText,
          size.width * 0.5f,
          levelCenterY - (levelFm.ascent + levelFm.descent) * 0.5f,
          levelFallbackPaint,
        )
        native.drawText(
          scoreText,
          size.width * 0.5f,
          scoreCenterY - (scoreFm.ascent + scoreFm.descent) * 0.5f,
          scoreFallbackPaint,
        )
      }

      // Title text on left (weighted left slot matching SingleLineAutoSizeText)
      if (availTitleW > dp(8f)) {
        if (fittedTitleLayout != null) {
          drawText(
            textLayoutResult = fittedTitleLayout,
            color = onSurfaceColor,
            topLeft = Offset(titleLeft, rowCy - fittedTitleLayout.size.height * 0.5f),
          )
        } else {
          val titlePaint =
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
              color = onSurfaceColor.toArgb()
              textSize = sp(16f)
              typeface = android.graphics.Typeface.DEFAULT_BOLD
              textAlign = android.graphics.Paint.Align.LEFT
            }
          val measuredTitleW = titlePaint.measureText(titleText)
          if (measuredTitleW > availTitleW && measuredTitleW > 1f) {
            titlePaint.textSize = (titlePaint.textSize * (availTitleW / measuredTitleW)).coerceAtLeast(sp(10f))
          }
          val fm = titlePaint.fontMetrics
          val titleBaseline = rowCy - (fm.ascent + fm.descent) * 0.5f
          native.save()
          native.clipRect(titleLeft, rowCy - dp(24f), titleLeft + availTitleW, rowCy + dp(24f))
          native.drawText(titleText, titleLeft, titleBaseline, titlePaint)
          native.restore()
        }
      }

      // 2. Authentic WaterCanvasBottomControls: Ink bar + Undo / Redo / Reset icon circles + Proceed pill button
      val pillBottomPad = scaledNavBottomPx + dp(12f)
      val pillLeft = (size.width - pillW) * 0.5f
      val pillTop = (size.height - pillBottomPad - pillH).coerceAtLeast(0f)
      val pillRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
      val rowCenterY = pillTop + pillH * 0.5f

      if (disableBlur) {
        drawRoundRect(
          color = Color.Black.copy(alpha = 0.09f),
          topLeft = Offset(pillLeft, pillTop + dp(3f)),
          size = Size(pillW, pillH),
          cornerRadius = pillRadius,
        )
      }
      drawRoundRect(
        color = surfaceContainerHighColor.copy(alpha = chromeAlpha),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = pillRadius,
      )
      val pillBorderRadius =
        CornerRadius((pillH * 0.5f - halfStroke).coerceAtLeast(1f), (pillH * 0.5f - halfStroke).coerceAtLeast(1f))
      drawRoundRect(
        color = outlineVariantColor.copy(alpha = 0.6f),
        topLeft = Offset(pillLeft + halfStroke, pillTop + halfStroke),
        size = Size((pillW - strokePx).coerceAtLeast(1f), (pillH - strokePx).coerceAtLeast(1f)),
        cornerRadius = pillBorderRadius,
        style = Stroke(width = strokePx),
      )

      val disabledBtnBg = onSurfaceColor.copy(alpha = 0.06f)
      val disabledBtnFg = onSurfaceColor.copy(alpha = 0.28f)
      val undoBg = if (uiState.canUndo) surfaceContainerHighestColor else disabledBtnBg
      val undoFg = if (uiState.canUndo) onSurfaceVariantColor else disabledBtnFg
      val redoBg = if (uiState.canRedo) surfaceContainerHighestColor else disabledBtnBg
      val redoFg = if (uiState.canRedo) onSurfaceVariantColor else disabledBtnFg
      val resetBg = if (uiState.canReset) surfaceContainerHighestColor else disabledBtnBg
      val resetFg = if (uiState.canReset) onSurfaceVariantColor else disabledBtnFg

      val undoCx = pillLeft + scaledPadH + scaledSmallR
      val redoCx = undoCx + scaledSmallD + scaledGap
      val resetCx = redoCx + scaledSmallD + scaledGap
      val proceedLeft = resetCx + scaledSmallR + scaledGap
      val actionIconSide = dp(20f) * shrinkRatio
      val actionIconHalf = actionIconSide * 0.5f

      // Undo button
      drawCircle(color = undoBg, radius = scaledSmallR, center = Offset(undoCx, rowCenterY))
      drawVectorImage(
        imageVector = Icons.AutoMirrored.Rounded.Undo,
        tint = undoFg,
        topLeft = Offset(undoCx - actionIconHalf, rowCenterY - actionIconHalf),
        size = Size(actionIconSide, actionIconSide),
        layoutDirection = layoutDirection,
      )

      // Redo button
      drawCircle(color = redoBg, radius = scaledSmallR, center = Offset(redoCx, rowCenterY))
      drawVectorImage(
        imageVector = Icons.AutoMirrored.Rounded.Redo,
        tint = redoFg,
        topLeft = Offset(redoCx - actionIconHalf, rowCenterY - actionIconHalf),
        size = Size(actionIconSide, actionIconSide),
        layoutDirection = layoutDirection,
      )

      // Reset button
      drawCircle(color = resetBg, radius = scaledSmallR, center = Offset(resetCx, rowCenterY))
      drawVectorImage(
        imageVector = Icons.Rounded.RestartAlt,
        tint = resetFg,
        topLeft = Offset(resetCx - actionIconHalf, rowCenterY - actionIconHalf),
        size = Size(actionIconSide, actionIconSide),
        layoutDirection = layoutDirection,
      )

      // Proceed pill button
      val proceedBtnH = buttonRowH
      val proceedTop = rowCenterY - proceedBtnH * 0.5f
      val proceedCorner = CornerRadius(proceedBtnH * 0.5f, proceedBtnH * 0.5f)
      val proceedBg =
        if (uiState.canProceed) primaryObstacleColor
        else primaryObstacleColor.copy(alpha = 0.14f)
      val proceedFg =
        if (uiState.canProceed) onPrimaryColor
        else onSurfaceColor.copy(alpha = 0.36f)
      if (uiState.canProceed) {
        drawRoundRect(
          color = Color.Black.copy(alpha = 0.12f),
          topLeft = Offset(proceedLeft, proceedTop + dp(2f)),
          size = Size(proceedW, proceedBtnH),
          cornerRadius = proceedCorner,
        )
      }
      drawRoundRect(
        color = proceedBg,
        topLeft = Offset(proceedLeft, proceedTop),
        size = Size(proceedW, proceedBtnH),
        cornerRadius = proceedCorner,
      )

      proceedTextPaint.color = proceedFg.toArgb()
      if (shrinkRatio < 0.99f) {
        proceedTextPaint.textSize = (sp(14f) * shrinkRatio).coerceAtLeast(sp(10f))
      }
      val renderedLabelW =
        fittedProceedLayout?.size?.width?.toFloat() ?: proceedTextPaint.measureText(proceedText)
      val contentTotalW = scaledPlaySize + scaledPlayGap + renderedLabelW
      val contentStartX = proceedLeft + ((proceedW - contentTotalW) * 0.5f).coerceAtLeast(dp(6f))
      drawVectorImage(
        imageVector = Icons.Rounded.PlayArrow,
        tint = proceedFg,
        topLeft = Offset(contentStartX, rowCenterY - scaledPlaySize * 0.5f),
        size = Size(scaledPlaySize, scaledPlaySize),
        layoutDirection = layoutDirection,
      )
      if (fittedProceedLayout != null) {
        drawText(
          textLayoutResult = fittedProceedLayout,
          color = proceedFg,
          topLeft =
            Offset(
              contentStartX + scaledPlaySize + scaledPlayGap,
              rowCenterY - fittedProceedLayout.size.height * 0.5f,
            ),
        )
      } else {
        val proceedFm = proceedTextPaint.fontMetrics
        val proceedBaseline = rowCenterY - (proceedFm.ascent + proceedFm.descent) * 0.5f
        native.save()
        native.clipRect(proceedLeft, proceedTop, proceedLeft + proceedW, proceedTop + proceedBtnH)
        native.drawText(
          proceedText,
          contentStartX + scaledPlaySize + scaledPlayGap,
          proceedBaseline,
          proceedTextPaint,
        )
        native.restore()
      }

      // Ink supply bar above pill
      val inkBarW = minOf(dp(214f), size.width - dp(32f)).coerceAtLeast(60f)
      val inkBarH = dp(14f)
      val inkBarLeft = (size.width - inkBarW) * 0.5f
      val inkBarTop = (pillTop - dp(8f) - inkBarH).coerceAtLeast(0f)
      val inkRadius = CornerRadius(inkBarH * 0.5f, inkBarH * 0.5f)
      drawRoundRect(
        color = surfaceContainerHighColor.copy(alpha = chromeAlpha),
        topLeft = Offset(inkBarLeft, inkBarTop),
        size = Size(inkBarW, inkBarH),
        cornerRadius = inkRadius,
      )
      val inkBorderR = (inkBarH * 0.5f - halfStroke).coerceAtLeast(1f)
      drawRoundRect(
        color = outlineVariantColor.copy(alpha = 0.6f),
        topLeft = Offset(inkBarLeft + halfStroke, inkBarTop + halfStroke),
        size = Size((inkBarW - strokePx).coerceAtLeast(1f), (inkBarH - strokePx).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(inkBorderR, inkBorderR),
        style = Stroke(width = strokePx),
      )
      val inkFrac = uiState.remainingInkFraction.coerceIn(0f, 1f)
      val inkFillColor =
        when {
          inkFrac <= 0.16f -> errorColor
          inkFrac <= 0.35f -> tertiaryColor
          else -> uiState.activeBrushColor
        }
      val innerPad = dp(2.5f)
      val innerW = ((inkBarW - innerPad * 2f) * inkFrac).coerceAtLeast(0f)
      val innerH = (inkBarH - innerPad * 2f).coerceAtLeast(2f)
      if (innerW > 1f) {
        drawRoundRect(
          color = inkFillColor,
          topLeft = Offset(inkBarLeft + innerPad, inkBarTop + innerPad),
          size = Size(innerW, innerH),
          cornerRadius = CornerRadius(innerH * 0.5f, innerH * 0.5f),
        )
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching { bmp.prepareToDraw() }
    }
    composeBitmap
  }.getOrNull()
}

internal fun renderWaterCanvasSnapshotBitmap(
  widthPx: Int,
  heightPx: Int,
  density: Density,
  layoutDirection: LayoutDirection,
  uiState: WaterCanvasUiState,
  primaryObstacleColor: Color,
  onSurfaceColor: Color,
  surfaceContainerHighColor: Color,
  surfaceContainerHighestColor: Color,
  errorColor: Color,
  tertiaryColor: Color,
  outlineVariantColor: Color,
  primaryContainerColor: Color = primaryObstacleColor.copy(alpha = 0.22f),
  onPrimaryContainerColor: Color = onSurfaceColor,
  onPrimaryColor: Color = Color.White,
  secondaryColor: Color = primaryObstacleColor,
  onSecondaryColor: Color = Color.White,
  secondaryContainerColor: Color = surfaceContainerHighestColor,
  onSecondaryContainerColor: Color = onSurfaceColor,
  onSurfaceVariantColor: Color = onSurfaceColor.copy(alpha = 0.72f),
  titleText: String = "Water Canvas",
  levelText: String = "Level ${uiState.levelNumber}",
  scoreText: String = "Score: ${uiState.score}",
  proceedText: String = "Proceed",
  statusBarTopPx: Float = 0f,
  navBarBottomPx: Float = 0f,
  topReserveOverridePx: Float? = null,
  bottomReserveOverridePx: Float? = null,
  disableBlur: Boolean = false,
  textMeasurer: TextMeasurer? = null,
  typography: Typography = Typography(),
  maxSide: Int = 2560,
): ImageBitmap? {
  val prepared =
    prepareWaterCanvasSnapshot(
      widthPx = widthPx,
      heightPx = heightPx,
      density = density,
      layoutDirection = layoutDirection,
      uiState = uiState,
      primaryObstacleColor = primaryObstacleColor,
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
      titleText = titleText,
      levelText = levelText,
      scoreText = scoreText,
      proceedText = proceedText,
      statusBarTopPx = statusBarTopPx,
      navBarBottomPx = navBarBottomPx,
      topReserveOverridePx = topReserveOverridePx,
      bottomReserveOverridePx = bottomReserveOverridePx,
      disableBlur = disableBlur,
      textMeasurer = textMeasurer,
      typography = typography,
      maxSide = maxSide,
    ) ?: return null
  return renderPreparedWaterCanvasSnapshot(prepared)
}

private class WaterArenaDrawScratch {
  val curvePath = Path()
  val strokePath = Path()
  val glassInteriorPath = Path()
  val glassStrokePath = Path()
}

private fun DrawScope.drawWaterArenaWorld(
  uiState: WaterCanvasUiState,
  transform: WaterWorldTransform,
  wobblePhaseRad: Float,
  glassVanishProgress: Float,
  primaryObstacleColor: Color,
  boxWallColor: Color,
  glassWallColor: Color,
  glassFillTint: Color,
  drawScratch: WaterArenaDrawScratch = WaterArenaDrawScratch(),
) {
  val scale = transform.scale
  val level = uiState.level

  val box = uiState.targetBox
  val winThreshold = uiState.difficulty.winThreshold
  val boxInteriorTopLeft = transform.toView(Vec2(box.interiorLeft, box.interiorTop))
  val boxInteriorBottomRight = transform.toView(Vec2(box.interiorRight, box.interiorBottom))
  val interiorW = (boxInteriorBottomRight.x - boxInteriorTopLeft.x).coerceAtLeast(1f)
  val interiorH = (boxInteriorBottomRight.y - boxInteriorTopLeft.y).coerceAtLeast(1f)
  val capturedFrac = uiState.capturedFraction.coerceIn(0f, 1f)

  if (box.isMoving) {
    val trackLeft = transform.toView(Vec2(box.sweptMinX - box.width * 0.5f, box.bottomY + box.wallHalfWidth + 10f))
    val trackRight = transform.toView(Vec2(box.sweptMaxX + box.width * 0.5f, box.bottomY + box.wallHalfWidth + 10f))
    drawLine(
      color = boxWallColor.copy(alpha = 0.22f),
      start = trackLeft,
      end = trackRight,
      strokeWidth = (4f * scale).coerceAtLeast(2f),
      cap = StrokeCap.Round,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f * scale, 10f * scale), 0f),
    )
  }

  drawRect(
    color = Color(0xFF0EA5E9).copy(alpha = 0.08f),
    topLeft = boxInteriorTopLeft,
    size = Size(interiorW, interiorH),
  )
  if (capturedFrac > 0.01f) {
    val fillHeight = interiorH * capturedFrac
    drawRect(
      color = Color(0xFF0284C7).copy(alpha = 0.24f),
      topLeft = Offset(boxInteriorTopLeft.x, boxInteriorBottomRight.y - fillHeight),
      size = Size(interiorW, fillHeight),
    )
  }

  val thresholdY = boxInteriorBottomRight.y - interiorH * winThreshold
  drawLine(
    color =
      if (capturedFrac >= winThreshold) Color(0xFF16A34A).copy(alpha = 0.9f)
      else Color(0xFF0284C7).copy(alpha = 0.65f),
    start = Offset(boxInteriorTopLeft.x + 2f, thresholdY),
    end = Offset(boxInteriorBottomRight.x - 2f, thresholdY),
    strokeWidth = (2.2f * scale).coerceAtLeast(2f),
    pathEffect =
      PathEffect.dashPathEffect(
        floatArrayOf((10f * scale).coerceAtLeast(6f), (8f * scale).coerceAtLeast(5f)),
        0f,
      ),
  )

  val boxWallTopLeft = transform.toView(Vec2(box.left, box.top))
  val boxWallBottomLeft = transform.toView(Vec2(box.left, box.bottomY))
  val boxWallBottomRight = transform.toView(Vec2(box.right, box.bottomY))
  val boxWallTopRight = transform.toView(Vec2(box.right, box.top))
  val boxWallStrokePx = (box.wallHalfWidth * 2f * scale).coerceAtLeast(4f)
  drawLine(
    color = boxWallColor,
    start = boxWallTopLeft,
    end = boxWallBottomLeft,
    strokeWidth = boxWallStrokePx,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = boxWallColor,
    start = boxWallBottomLeft,
    end = boxWallBottomRight,
    strokeWidth = boxWallStrokePx,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = boxWallColor,
    start = boxWallBottomRight,
    end = boxWallTopRight,
    strokeWidth = boxWallStrokePx,
    cap = StrokeCap.Round,
  )

  level.obstacles.forEach { obs ->
    drawLine(
      color = primaryObstacleColor,
      start = transform.toView(obs.a),
      end = transform.toView(obs.b),
      strokeWidth = (obs.halfWidth * 2f * scale).coerceAtLeast(6f),
      cap = StrokeCap.Round,
    )
  }

  level.curvedObstacles.forEach { curve ->
    if (curve.points.size >= 2) {
      val path = drawScratch.curvePath
      path.rewind()
      val first = transform.toView(curve.points.first())
      path.moveTo(first.x, first.y)
      for (i in 1 until curve.points.size) {
        val pt = transform.toView(curve.points[i])
        path.lineTo(pt.x, pt.y)
      }
      drawPath(
        path = path,
        color = primaryObstacleColor,
        style =
          Stroke(
            width = (curve.halfWidth * 2f * scale).coerceAtLeast(6f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
      )
    }
  }

  level.circles.forEach { circle ->
    drawCircle(
      color = primaryObstacleColor,
      radius = (circle.radius * scale).coerceAtLeast(4f),
      center = transform.toView(circle.center),
    )
  }

  val strokeCount = uiState.strokes.size
  for (sIdx in 0..strokeCount) {
    val stroke =
      if (sIdx < strokeCount) uiState.strokes[sIdx] else uiState.activeStroke ?: continue
    if (stroke.points.size >= 2) {
      val path = drawScratch.strokePath
      path.rewind()
      val first = transform.toView(stroke.points.first())
      path.moveTo(first.x, first.y)
      for (i in 1 until stroke.points.size) {
        val pt = transform.toView(stroke.points[i])
        path.lineTo(pt.x, pt.y)
      }
      drawPath(
        path = path,
        color = stroke.color,
        style =
          Stroke(
            width = (stroke.strokeWidthWorld * scale).coerceAtLeast(4f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
      )
    } else if (stroke.points.size == 1) {
      drawCircle(
        color = stroke.color,
        radius = (stroke.strokeWidthWorld * 0.5f * scale).coerceAtLeast(2f),
        center = transform.toView(stroke.points.first()),
      )
    }
  }

  val pRadiusView = (WATER_PARTICLE_RADIUS * scale).coerceAtLeast(3f)
  uiState.particles.forEachIndexed { idx, p ->
    if (!p.isLost) {
      val center = transform.toView(Vec2(p.x, p.y))
      val speed = hypot(p.vx, p.vy)
      val stretch = 1f + (speed / 760f).coerceIn(0f, 0.44f)
      val phase = wobblePhaseRad + idx * 1.17f
      val wobbleX = 1f + 0.16f * sin(phase)
      val wobbleY = 1f - 0.14f * cos(phase * 1.3f)
      val rx = (pRadiusView * stretch * wobbleX).coerceAtLeast(2.2f)
      val ry = (pRadiusView / stretch * wobbleY).coerceAtLeast(2.2f)
      val angleDeg =
        if (speed > 32f) {
          (atan2(p.vy, p.vx) * (180.0 / PI)).toFloat()
        } else {
          sin(phase * 0.75f) * 28f
        }
      withTransform({
        rotate(degrees = angleDeg, pivot = center)
      }) {
        drawOval(
          color = Color(0xFF38BDF8).copy(alpha = 0.15f),
          topLeft = Offset(center.x - rx * 1.28f, center.y - ry * 1.28f),
          size = Size(rx * 2.56f, ry * 2.56f),
        )
        drawOval(
          color = Color(0xFF0284C7).copy(alpha = 0.56f),
          topLeft = Offset(center.x - rx, center.y - ry),
          size = Size(rx * 2f, ry * 2f),
        )
      }
    }
  }

  val glassOpacity = (1f - glassVanishProgress).coerceIn(0f, 1f)
  if (glassOpacity > 0.01f) {
    val glass = uiState.glass
    val glassPivot = transform.toView(Vec2(glass.cx, glass.cy))
    val gTl = transform.toView(glass.localToWorld(-glass.topHalfW, -glass.halfH))
    val gBl = transform.toView(glass.localToWorld(-glass.bottomHalfW, glass.halfH))
    val gBr = transform.toView(glass.localToWorld(glass.bottomHalfW, glass.halfH))
    val gTr = transform.toView(glass.localToWorld(glass.topHalfW, -glass.halfH))
    val glassInterior =
      drawScratch.glassInteriorPath.apply {
        rewind()
        moveTo(gTl.x, gTl.y)
        lineTo(gBl.x, gBl.y)
        lineTo(gBr.x, gBr.y)
        lineTo(gTr.x, gTr.y)
        close()
      }
    val glassPath =
      drawScratch.glassStrokePath.apply {
        rewind()
        moveTo(gTl.x, gTl.y)
        lineTo(gBl.x, gBl.y)
        lineTo(gBr.x, gBr.y)
        lineTo(gTr.x, gTr.y)
      }
    withTransform({
      if (glassVanishProgress > 0.001f) {
        rotate(degrees = 180f * glassVanishProgress, pivot = glassPivot)
      }
    }) {
      drawPath(
        path = glassInterior,
        color = glassFillTint.copy(alpha = glassFillTint.alpha * glassOpacity),
      )
      drawPath(
        path = glassPath,
        color = glassWallColor.copy(alpha = glassWallColor.alpha * glassOpacity),
        style =
          Stroke(
            width = (WATER_GLASS_WALL_HALF_T * 2f * scale).coerceAtLeast(4f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
      )
    }
  }
}

@Composable
private fun WaterCanvasTopBar(
  levelNumber: Int,
  score: Int,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  hiddenForExternalBar: Boolean = false,
  isLandscape: Boolean = false,
  onCloseClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onSizeMeasured: (IntSize) -> Unit,
  modifier: Modifier = Modifier,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val barShape =
    if (isLandscape) AbsoluteRoundedCornerShape(topRight = 24.dp, bottomRight = 24.dp)
    else RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val barTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
  val closeInteraction = remember { MutableInteractionSource() }
  val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.90f)
  val settingsInteraction = remember { MutableInteractionSource() }
  val settingsTactile = rememberTactileMotion(settingsInteraction, pressedScale = 0.90f)
  val animScope = rememberCoroutineScope()
  val settingsGearRot = remember { Animatable(0f) }

  val closeDesc = stringResource(R.string.cd_water_canvas_close)
  val settingsDesc = stringResource(R.string.cd_water_canvas_settings)

  if (isLandscape) {
    Surface(
      shape = barShape,
      color = Color.Transparent,
      border = null,
      tonalElevation = if (blurEnabled) 0.dp else 6.dp,
      shadowElevation = if (blurEnabled) 0.dp else 6.dp,
      modifier =
        modifier.fillMaxHeight()
          .width(92.dp)
          .onSizeChanged(onSizeMeasured)
          .testTag("water_canvas_top_bar"),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .liveBackdropBlur(
              backdrop = backdrop,
              enabled = blurEnabled,
              shape = barShape,
              isDockedScrollChrome = true,
              alwaysLive = true,
            )
            .background(barTint)
            .endCurvedSideBarBorder(
              color = borderColor,
              cornerRadius = 24.dp,
              strokeWidth = 1.dp,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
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
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(38.dp).testTag("water_canvas_top_bar_icon"),
            ) {
              Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(7.dp),
              )
            }
            Text(
              text = stringResource(R.string.water_canvas_title_landscape_two_line),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              lineHeight = 16.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("water_canvas_top_bar_title"),
            )
          }

          FilledTonalIconButton(
            onClick = {
              closeTactile.triggerClickBounce()
              onCloseClick()
            },
            interactionSource = closeInteraction,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            modifier =
              Modifier.size(48.dp)
                .tactileScale(closeTactile)
                .semantics { contentDescription = closeDesc }
                .testTag("water_canvas_close_button"),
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
    return
  }

  Surface(
    shape = barShape,
    color = Color.Transparent,
    border = null,
    tonalElevation = if (blurEnabled || hiddenForExternalBar) 0.dp else 6.dp,
    shadowElevation = if (blurEnabled || hiddenForExternalBar) 0.dp else 6.dp,
    modifier =
      modifier.fillMaxWidth()
        .onSizeChanged(onSizeMeasured)
        .graphicsLayer { alpha = if (hiddenForExternalBar) 0f else 1f }
        .let { if (hiddenForExternalBar) it else it.testTag("water_canvas_top_bar") },
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = barShape,
            isDockedScrollChrome = true,
            alwaysLive = true,
          )
          .background(barTint)
          .then(
            if (!hiddenForExternalBar) {
              Modifier.bottomCurvedTopBarBorder(
                color = borderColor,
                cornerRadius = 24.dp,
                strokeWidth = 1.dp,
              )
            } else {
              Modifier
            }
          )
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(36.dp).testTag("water_canvas_top_bar_icon"),
          ) {
            Icon(
              imageVector = Icons.Rounded.WaterDrop,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.fillMaxSize().padding(7.dp),
            )
          }
          SingleLineAutoSizeText(
            text = stringResource(R.string.water_canvas_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            minVisualFontSizeSp = 10f,
            modifier =
              Modifier.weight(1f, fill = false).testTag("water_canvas_top_bar_title"),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(1.dp),
          modifier = Modifier.padding(horizontal = 4.dp),
        ) {
          Text(
            text = stringResource(R.string.water_canvas_level_label, levelNumber),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.testTag("water_canvas_level_label"),
          )
          Text(
            text = stringResource(R.string.water_canvas_score_label, score),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier = Modifier.testTag("water_canvas_score_label"),
          )
        }

        Row(
          modifier = Modifier.weight(1f).padding(start = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        ) {
          FilledTonalIconButton(
            onClick = {
              settingsTactile.triggerClickBounce()
              animScope.launch {
                settingsGearRot.snapTo(0f)
                settingsGearRot.animateTo(360f, tween(200, easing = FastOutSlowInEasing))
              }
              onSettingsClick()
            },
            interactionSource = settingsInteraction,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            modifier =
              Modifier.size(48.dp)
                .tactileScale(settingsTactile)
                .semantics { contentDescription = settingsDesc }
                .testTag("water_canvas_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = settingsGearRot.value },
            )
          }

          FilledTonalIconButton(
            onClick = {
              closeTactile.triggerClickBounce()
              onCloseClick()
            },
            interactionSource = closeInteraction,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            modifier =
              Modifier.size(48.dp)
                .tactileScale(closeTactile)
                .semantics { contentDescription = closeDesc }
                .testTag("water_canvas_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ArrowUpward,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WaterCanvasBottomControls(
  uiState: WaterCanvasUiState,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onProceed: () -> Unit,
  onReset: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onHeightMeasured: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val pillTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
  val animatedInkFrac by
    animateFloatAsState(
      targetValue = uiState.remainingInkFraction,
      animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
      label = "waterInkProgress",
    )
  val inkFillColor by
    animateColorAsState(
      targetValue =
        when {
          uiState.remainingInkFraction <= 0.16f -> MaterialTheme.colorScheme.error
          uiState.remainingInkFraction <= 0.35f -> MaterialTheme.colorScheme.tertiary
          else -> uiState.activeBrushColor
        },
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "waterInkColor",
    )

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      modifier.onSizeChanged { onHeightMeasured(it.height) }
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    val inkPercent = (uiState.remainingInkFraction * 100f).roundToInt().coerceIn(0, 100)
    val inkSupplyLabel = stringResource(R.string.water_canvas_ink_supply)
    Surface(
      shape = CircleShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, borderColor),
      modifier =
        Modifier.width(214.dp)
          .height(14.dp)
          .semantics { contentDescription = "$inkSupplyLabel $inkPercent%" }
          .testTag("water_canvas_ink_bar"),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .liveBackdropBlur(
              backdrop = backdrop,
              enabled = blurEnabled,
              shape = CircleShape,
              alwaysLive = true,
            )
            .background(pillTint)
            .padding(2.5.dp),
      ) {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(animatedInkFrac.coerceIn(0f, 1f))
              .clip(CircleShape)
              .background(inkFillColor)
        )
      }
    }

    Surface(
      shape = CircleShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 10.dp,
      modifier = Modifier.testTag("water_canvas_floating_pill"),
    ) {
      val secondaryToolColors =
        IconButtonDefaults.filledTonalIconButtonColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
          disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
        )
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.liveBackdropBlur(
              backdrop = backdrop,
              enabled = blurEnabled,
              shape = CircleShape,
              alwaysLive = true,
            )
            .background(pillTint)
            .padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        val undoInteraction = remember { MutableInteractionSource() }
        val undoTactile = rememberTactileMotion(undoInteraction, pressedScale = 0.90f)
        val undoDesc = stringResource(R.string.action_undo)
        FilledTonalIconButton(
          onClick = {
            undoTactile.triggerClickBounce()
            onUndo()
          },
          enabled = uiState.canUndo,
          interactionSource = undoInteraction,
          colors = secondaryToolColors,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(undoTactile)
              .semantics { contentDescription = undoDesc }
              .testTag("water_canvas_undo_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Undo,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }

        val redoInteraction = remember { MutableInteractionSource() }
        val redoTactile = rememberTactileMotion(redoInteraction, pressedScale = 0.90f)
        val redoDesc = stringResource(R.string.action_redo)
        FilledTonalIconButton(
          onClick = {
            redoTactile.triggerClickBounce()
            onRedo()
          },
          enabled = uiState.canRedo,
          interactionSource = redoInteraction,
          colors = secondaryToolColors,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(redoTactile)
              .semantics { contentDescription = redoDesc }
              .testTag("water_canvas_redo_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Redo,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }

        val resetInteraction = remember { MutableInteractionSource() }
        val resetTactile = rememberTactileMotion(resetInteraction, pressedScale = 0.90f)
        val resetAnimScope = rememberCoroutineScope()
        val resetSpinRot = remember { Animatable(0f) }
        val resetDesc = stringResource(R.string.cd_water_canvas_reset)
        FilledTonalIconButton(
          onClick = {
            resetTactile.triggerClickBounce()
            resetAnimScope.launch {
              resetSpinRot.snapTo(0f)
              resetSpinRot.animateTo(-360f, tween(220, easing = FastOutSlowInEasing))
            }
            onReset()
          },
          enabled = uiState.canReset,
          interactionSource = resetInteraction,
          colors = secondaryToolColors,
          modifier =
            Modifier.size(48.dp)
              .tactileScale(resetTactile)
              .semantics { contentDescription = resetDesc }
              .testTag("water_canvas_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = resetSpinRot.value },
          )
        }

        val proceedInteraction = remember { MutableInteractionSource() }
        val proceedTactile = rememberTactileMotion(proceedInteraction, pressedScale = 0.94f)
        var proceedIconPulse by remember { mutableIntStateOf(0) }
        Button(
          onClick = {
            proceedIconPulse++
            proceedTactile.triggerClickBounce()
            onProceed()
          },
          enabled = uiState.canProceed,
          interactionSource = proceedInteraction,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f),
            ),
          elevation =
            ButtonDefaults.buttonElevation(
              defaultElevation = 4.dp,
              pressedElevation = 8.dp,
              disabledElevation = 0.dp,
            ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .tactileScale(proceedTactile)
              .testTag("water_canvas_proceed_button"),
        ) {
          AnimatedForwardSlideIcon(
            pulseKey = proceedIconPulse,
            imageVector = Icons.Rounded.PlayArrow,
            iconSize = 20.dp,
          )
          Spacer(modifier = Modifier.width(5.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.water_canvas_proceed),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
          )
        }
      }
      }
    }
  }
}

@Composable
private fun WaterCanvasIntroDialog(
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val shape = RoundedCornerShape(30.dp)
  val tint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
  val swipeState = rememberSwipeDownDismissState(resetKey = Unit, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = true) { progress ->
      try {
        progress.collect { backProgress.snapTo(it.progress.coerceIn(0f, 1f)) }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch { backProgress.animateTo(0f, tween(160)) }
        throw e
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.42f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
    )
    val introScrollState = rememberScrollState()
    Box(
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, border),
        tonalElevation = if (blurEnabled) 0.dp else 8.dp,
        shadowElevation = if (blurEnabled) 0.dp else 12.dp,
        modifier =
          Modifier.widthIn(max = 520.dp)
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .graphicsLayer {
              val p = backProgress.value.coerceIn(0f, 1f)
              val dy = swipeState.offsetPx
              if (p > 0f || dy > 0.01f) {
                translationY = (p * size.height * 0.45f) + dy
              }
            }
            .pointerInput(Unit) { detectTapGestures {} }
            .testTag("water_canvas_intro_dialog"),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .liveBackdropBlur(
                backdrop = backdrop,
                enabled = blurEnabled,
                shape = shape,
                scrollOffsetProvider = {
                  (swipeState.offsetPx * 10f).toInt() + (backProgress.value * 1000f).toInt()
                },
              )
              .background(tint)
              .swipeDownDismissHandle(swipeState)
              .padding(horizontal = 20.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          PopupDragHandleBar(verticalPadding = 2.dp)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(42.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.WaterDrop,
                  contentDescription = null,
                  modifier = Modifier.size(24.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.water_canvas_intro_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.water_canvas_intro_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            thickness = 1.dp,
          )

          Column(
            modifier =
              Modifier.weight(1f, fill = false)
                .fillMaxWidth()
                .nestedScroll(swipeNestedScroll)
                .verticalScroll(introScrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            WaterIntroRuleRow(
              icon = Icons.Rounded.Draw,
              title = stringResource(R.string.water_canvas_intro_rule_draw_title),
              body = stringResource(R.string.water_canvas_intro_rule_draw_body),
            )
            WaterIntroRuleRow(
              icon = Icons.Rounded.PlayArrow,
              title = stringResource(R.string.water_canvas_intro_rule_proceed_title),
              body = stringResource(R.string.water_canvas_intro_rule_proceed_body),
            )
            WaterIntroRuleRow(
              icon = Icons.Rounded.AutoAwesome,
              title = stringResource(R.string.water_canvas_intro_rule_goal_title),
              body = stringResource(R.string.water_canvas_intro_rule_goal_body),
            )
          }

          val okInteraction = remember { MutableInteractionSource() }
          val okTactile = rememberTactileMotion(okInteraction, pressedScale = 0.95f)
          Button(
            onClick = {
              okTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = okInteraction,
            shape = CircleShape,
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(okTactile)
                .testTag("water_canvas_intro_ok_button"),
          ) {
            Text(
              text = stringResource(R.string.water_canvas_intro_ok),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WaterIntroRuleRow(
  icon: ImageVector,
  title: String,
  body: String,
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(36.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun WaterCanvasResultDialog(
  visibleState: MutableTransitionState<Boolean>,
  won: Boolean,
  caughtPercent: Int,
  scoreEarned: Int,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onBeginDismiss: () -> Unit,
  onNextLevel: () -> Unit,
  onClearAndRetry: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val shape = RoundedCornerShape(28.dp)
  val tint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
      exit = fadeOut(tween(durationMillis = 185, easing = FastOutSlowInEasing)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))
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
          animationSpec = tween(durationMillis = 185, easing = WaterAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = shape,
          color = Color.Transparent,
          border = BorderStroke(1.dp, border),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
              .fillMaxWidth()
              .testTag(if (won) "water_canvas_won_dialog" else "water_canvas_lost_dialog"),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(backdrop = backdrop, enabled = blurEnabled, shape = shape)
                .background(tint)
                .padding(horizontal = 20.dp, vertical = 20.dp),
          ) {
            Surface(
              shape = CircleShape,
              color =
                if (won) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.errorContainer,
              contentColor =
                if (won) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(52.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (won) Icons.Rounded.CheckCircle else Icons.Rounded.WaterDrop,
                  contentDescription = null,
                  modifier = Modifier.size(28.dp),
                )
              }
            }

            Text(
              text =
                if (won) stringResource(R.string.water_canvas_won_title)
                else stringResource(R.string.water_canvas_lost_title),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )

            Text(
              text =
                if (won) {
                  stringResource(
                    R.string.water_canvas_won_subtitle,
                    caughtPercent,
                    scoreEarned,
                  )
                } else {
                  stringResource(R.string.water_canvas_lost_subtitle, caughtPercent)
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            if (won) {
              val nextInteraction = remember { MutableInteractionSource() }
              val nextTactile = rememberTactileMotion(nextInteraction, pressedScale = 0.94f)
              val nextScope = rememberCoroutineScope()
              var nextIconPulse by remember { mutableIntStateOf(0) }
              var nextPending by remember { mutableStateOf(false) }
              Button(
                onClick = {
                  if (nextPending) return@Button
                  nextPending = true
                  nextIconPulse++
                  nextTactile.triggerClickBounce()
                  onBeginDismiss()
                  nextScope.launch {
                    delay(195L)
                    onNextLevel()
                  }
                },
                interactionSource = nextInteraction,
                shape = CircleShape,
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .tactileScale(nextTactile)
                    .testTag("water_canvas_next_level_button"),
              ) {
                AnimatedForwardSlideIcon(
                  pulseKey = nextIconPulse,
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  iconSize = 18.dp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.water_canvas_next_level),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                )
              }
            } else {
              val retryInteraction = remember { MutableInteractionSource() }
              val retryTactile = rememberTactileMotion(retryInteraction, pressedScale = 0.94f)
              val retryScope = rememberCoroutineScope()
              val retrySpinRot = remember { Animatable(0f) }
              var retryPending by remember { mutableStateOf(false) }
              Button(
                onClick = {
                  if (retryPending) return@Button
                  retryPending = true
                  retryTactile.triggerClickBounce()
                  onBeginDismiss()
                  retryScope.launch {
                    launch {
                      retrySpinRot.snapTo(0f)
                      retrySpinRot.animateTo(-360f, tween(175, easing = FastOutSlowInEasing))
                    }
                    delay(195L)
                    onClearAndRetry()
                  }
                },
                interactionSource = retryInteraction,
                shape = CircleShape,
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .tactileScale(retryTactile)
                    .testTag("water_canvas_retry_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.RestartAlt,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = retrySpinRot.value },
                )
                Spacer(modifier = Modifier.width(6.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.water_canvas_retry),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AnimatedForwardSlideIcon(
  pulseKey: Int,
  imageVector: ImageVector,
  iconSize: androidx.compose.ui.unit.Dp,
) {
  AnimatedContent(
    targetState = pulseKey,
    transitionSpec = {
      (slideInHorizontally(
        initialOffsetX = { -it },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      ) + fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)))
        .togetherWith(
          slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
          ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing))
        )
        .using(SizeTransform(clip = false) { _, _ -> snap() })
    },
    label = "forwardSlideIconTransition",
  ) {
    Icon(
      imageVector = imageVector,
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
  }
}
