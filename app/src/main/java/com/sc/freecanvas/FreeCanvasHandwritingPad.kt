package com.sc.freecanvas

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val HANDWRITING_RECOGNIZE_DELAY_MS = 1000L
internal const val HANDWRITING_READY_BADGE_AUTO_HIDE_MS = 3000L
private const val HANDWRITING_FADED_INK_WEIGHT = 0.22f
private const val HANDWRITING_SLIDE_MS = 320

private data class FadedHandwritingBatch(
  val id: Long,
  val strokes: List<HandwritingInkStroke>,
  val maxRightX: Float,
)

private data class HandwritingDetectionEntry(
  val previousText: String,
  val recognizedText: String,
  val strokes: List<HandwritingInkStroke>,
  val maxRightX: Float,
)

@Composable
internal fun FreeCanvasHandwritingPadOverlay(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  isLandscape: Boolean,
  textId: Long?,
  inkColor: Color,
  existingTextProvider: () -> String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onAppendRecognizedText: (Long, String) -> Unit,
  onReplaceText: (Long, String) -> Unit = { _, _ -> },
  onBackspace: (Long) -> Unit,
  onClose: () -> Unit,
  onRequestModelDownload: (() -> Unit)? = null,
  recognizerEngineFactory: (() -> HandwritingRecognizerEngine)? = null,
  modifier: Modifier = Modifier,
) {
  val showing = visibleState.currentState || visibleState.targetState
  if (!showing) return

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val blurEnabled = !disableBlur && backdrop != null
  val latestInkColor by rememberUpdatedState(inkColor)
  val latestTextId by rememberUpdatedState(textId)
  val latestExistingTextProvider by rememberUpdatedState(existingTextProvider)
  val latestOnAppend by rememberUpdatedState(onAppendRecognizedText)
  val latestOnReplace by rememberUpdatedState(onReplaceText)
  val latestOnBackspace by rememberUpdatedState(onBackspace)

  val engine =
    remember(textId) {
      recognizerEngineFactory?.invoke()
        ?: MlKitEnglishHandwritingEngine(context.applicationContext)
    }
  var modelStatus by remember(textId) { mutableStateOf(HandwritingModelStatus.CHECKING) }
  var showReadyBadge by remember(textId) { mutableStateOf(true) }

  DisposableEffect(engine) {
    engine.ensureModelReady { status -> modelStatus = status }
    onDispose { engine.close() }
  }

  LaunchedEffect(textId, modelStatus, visible) {
    if (visible && modelStatus == HandwritingModelStatus.READY) {
      showReadyBadge = true
      delay(HANDWRITING_READY_BADGE_AUTO_HIDE_MS)
      showReadyBadge = false
    } else if (modelStatus != HandwritingModelStatus.READY) {
      showReadyBadge = true
    }
  }

  val activeStrokes = remember(textId) { mutableStateListOf<HandwritingInkStroke>() }
  val detectionHistory = remember(textId) { mutableStateListOf<HandwritingDetectionEntry>() }
  var currentStrokePoints by remember(textId) { mutableStateOf<List<HandwritingStrokePoint>>(emptyList()) }
  var fadedBatch by remember(textId) { mutableStateOf<FadedHandwritingBatch?>(null) }
  var nextBatchId by remember(textId) { mutableStateOf(1L) }
  val fadedSlideProgress = remember(textId) { Animatable(0f) }
  var boardSize by remember { mutableStateOf(IntSize.Zero) }
  var recognizeJob by remember { mutableStateOf<Job?>(null) }
  var gestureRevision by remember(textId) { mutableIntStateOf(0) }
  var isRecognizing by remember(textId) { mutableStateOf(false) }
  var slideTargetShiftPx by remember(textId) { mutableFloatStateOf(0f) }

  // Cancel any delayed recognition when hidden or disposed.
  DisposableEffect(visible, textId) {
    onDispose { recognizeJob?.cancel() }
  }

  fun scheduleRecognition() {
    recognizeJob?.cancel()
    val revisionAtSchedule = gestureRevision
    recognizeJob =
      coroutineScope.launch {
        delay(HANDWRITING_RECOGNIZE_DELAY_MS)
        if (revisionAtSchedule != gestureRevision) return@launch
        val strokesSnapshot = activeStrokes.toList().filter { it.points.isNotEmpty() }
        if (strokesSnapshot.isEmpty()) return@launch
        val targetId = latestTextId ?: return@launch

        isRecognizing = true
        val width = boardSize.width.toFloat().coerceAtLeast(1f)
        val height = boardSize.height.toFloat().coerceAtLeast(1f)
        val preContext = latestExistingTextProvider()

        val maxRightX =
          strokesSnapshot.maxOfOrNull { stroke -> stroke.points.maxOfOrNull { it.x } ?: 0f }
            ?: (width * 0.5f)
        val desiredLeftAnchor = width * 0.24f
        val computedShift = (maxRightX - desiredLeftAnchor).coerceAtLeast(width * 0.26f)

        // Immediately unrender any older faded batch and slide this newly finished batch left.
        fadedBatch =
          FadedHandwritingBatch(
            id = nextBatchId++,
            strokes = strokesSnapshot,
            maxRightX = maxRightX,
          )
        slideTargetShiftPx = computedShift
        activeStrokes.clear()
        currentStrokePoints = emptyList()
        fadedSlideProgress.snapTo(0f)

        launch {
          fadedSlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = HANDWRITING_SLIDE_MS, easing = FastOutSlowInEasing),
          )
        }

        val recognized =
          runCatching {
            engine.recognize(
              strokes = strokesSnapshot,
              writingAreaWidth = width,
              writingAreaHeight = height,
              preContext = preContext,
            )
          }.getOrNull()

        isRecognizing = false
        if (!recognized.isNullOrBlank()) {
          val textBeforeAppend = latestExistingTextProvider()
          detectionHistory.add(
            HandwritingDetectionEntry(
              previousText = textBeforeAppend,
              recognizedText = recognized,
              strokes = strokesSnapshot,
              maxRightX = maxRightX,
            )
          )
          latestOnAppend(targetId, recognized)
        }
      }
  }

  val dockShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  val dockTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.96f
    )
  val dockBorder =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (blurEnabled) 0.42f else 0.65f))

  val boardHeight = if (isLandscape) 136.dp else 174.dp
  val boardShape = RoundedCornerShape(22.dp)
  val baseBoardColor = MaterialTheme.colorScheme.surfaceContainerLowest
  val contrastWithBase = colorContrastRatio(latestInkColor, baseBoardColor)
  val boardFillColor =
    if (contrastWithBase >= 2.2f) {
      baseBoardColor.copy(alpha = if (blurEnabled) 0.58f else 0.78f)
    } else if (latestInkColor.luminance() > 0.5f) {
      Color(0xFF1A1C20).copy(alpha = if (blurEnabled) 0.66f else 0.84f)
    } else {
      Color(0xFFF6F7FA).copy(alpha = if (blurEnabled) 0.72f else 0.88f)
    }
  val opaqueBoardBase =
    boardFillColor.compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f))
  val boardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
  val guideLineColor =
    if (boardFillColor.luminance() > 0.5f) Color.Black.copy(alpha = 0.14f)
    else Color.White.copy(alpha = 0.16f)
  val hintTextColor =
    if (boardFillColor.luminance() > 0.5f) Color.Black.copy(alpha = 0.40f)
    else Color.White.copy(alpha = 0.46f)

  val undoInteraction = remember { MutableInteractionSource() }
  val undoTactile = rememberTactileMotion(undoInteraction, pressedScale = 0.90f)
  val backspaceInteraction = remember { MutableInteractionSource() }
  val backspaceTactile = rememberTactileMotion(backspaceInteraction, pressedScale = 0.90f)
  val closeInteraction = remember { MutableInteractionSource() }
  val closeTactile = rememberTactileMotion(closeInteraction, pressedScale = 0.96f)

  val canUndo = detectionHistory.isNotEmpty()

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.BottomCenter,
  ) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(durationMillis = 170)),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(durationMillis = 150)),
    ) {
      Surface(
        shape = dockShape,
        color = Color.Transparent,
        border = dockBorder,
        shadowElevation = 10.dp,
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 760.dp)
            .liveBackdropBlur(
              backdrop = backdrop,
              enabled = blurEnabled,
              shape = dockShape,
              alwaysLive = false,
            )
            .background(dockTint, dockShape)
            .navigationBarsPadding()
            .imePadding()
            .pointerInput(Unit) {
              // Consume background taps inside the keyboard dock so they never leak to the canvas.
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
              }
            }
            .testTag("handwriting_pad_overlay"),
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Semi-opaque rounded-rectangle writing board
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(boardHeight)
                  .clip(boardShape)
                  .background(boardFillColor, boardShape)
                  .border(BorderStroke(1.dp, boardBorderColor), boardShape)
                  .clipToBounds()
                  .onSizeChanged { boardSize = it }
                  .pointerInput(textId) {
                    awaitEachGesture {
                      val down = awaitFirstDown(requireUnconsumed = false)
                      down.consume()
                      recognizeJob?.cancel()
                      gestureRevision++
                      val startTime = SystemClock.uptimeMillis()
                      val pts = mutableListOf(
                        HandwritingStrokePoint(down.position.x, down.position.y, startTime)
                      )
                      currentStrokePoints = pts.toList()

                      while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                          change.consume()
                          break
                        }
                        val last = pts.lastOrNull()
                        val dist =
                          if (last != null) {
                            abs(change.position.x - last.x) + abs(change.position.y - last.y)
                          } else {
                            10f
                          }
                        if (dist >= 1.5f) {
                          pts.add(
                            HandwritingStrokePoint(
                              x = change.position.x,
                              y = change.position.y,
                              tMs = SystemClock.uptimeMillis(),
                            )
                          )
                          currentStrokePoints = pts.toList()
                        }
                        change.consume()
                      }

                      if (pts.isNotEmpty()) {
                        activeStrokes.add(HandwritingInkStroke(pts.toList()))
                      }
                      currentStrokePoints = emptyList()
                      scheduleRecognition()
                    }
                  }
                  .testTag("handwriting_pad_board"),
            ) {
              // Handwriting drawing surface
              Canvas(
                modifier = Modifier.fillMaxSize().testTag("handwriting_pad_canvas"),
              ) {
                val brushWidth = 5.dp.toPx()
                val baselineY = size.height * 0.72f
                drawLine(
                  color = guideLineColor,
                  start = Offset(18.dp.toPx(), baselineY),
                  end = Offset(size.width - 18.dp.toPx(), baselineY),
                  strokeWidth = 1.25.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                )

                // Previous recognized batch sliding left with an opaque dimmed color so overlaps never darken
                val faded = fadedBatch
                if (faded != null && faded.strokes.isNotEmpty()) {
                  val p = fadedSlideProgress.value.coerceIn(0f, 1f)
                  val translateX = -slideTargetShiftPx * p
                  val dimFraction = (1f - HANDWRITING_FADED_INK_WEIGHT) * p
                  val dimmedOpaqueColor =
                    lerp(
                      start = latestInkColor.copy(alpha = 1f),
                      stop = opaqueBoardBase.copy(alpha = 1f),
                      fraction = dimFraction,
                    ).copy(alpha = 1f)
                  withTransform({ translate(left = translateX, top = 0f) }) {
                    drawHandwritingStrokes(
                      strokes = faded.strokes,
                      color = dimmedOpaqueColor,
                      strokeWidthPx = brushWidth,
                    )
                  }
                }

                // Active strokes currently being written
                if (activeStrokes.isNotEmpty()) {
                  drawHandwritingStrokes(
                    strokes = activeStrokes,
                    color = latestInkColor,
                    strokeWidthPx = brushWidth,
                  )
                }
                if (currentStrokePoints.isNotEmpty()) {
                  drawHandwritingStrokePoints(
                    points = currentStrokePoints,
                    color = latestInkColor,
                    strokeWidthPx = brushWidth,
                  )
                }
              }

              // Centered subtle hint when board is empty
              if (activeStrokes.isEmpty() && currentStrokePoints.isEmpty() && fadedBatch == null) {
                Text(
                  text = stringResource(R.string.handwriting_pad_hint),
                  style = MaterialTheme.typography.bodyMedium,
                  color = hintTextColor,
                  modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                )
              }

              // Discreet local English model status badge at top-start
              val statusModifier =
                Modifier.align(Alignment.TopStart)
                  .padding(10.dp)
                  .testTag("handwriting_pad_status_chip")
              when (modelStatus) {
                HandwritingModelStatus.READY -> {
                  androidx.compose.animation.AnimatedVisibility(
                    visible = showReadyBadge,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                  ) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                      modifier = Modifier.testTag("handwriting_pad_status_chip"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Translate,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                          modifier = Modifier.size(13.dp),
                        )
                        Text(
                          text = stringResource(R.string.handwriting_pad_badge_en),
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
                HandwritingModelStatus.CHECKING,
                HandwritingModelStatus.DOWNLOADING -> {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                    modifier = statusModifier,
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                      Text(
                        text =
                          stringResource(
                            if (modelStatus == HandwritingModelStatus.DOWNLOADING) {
                              R.string.handwriting_pad_downloading
                            } else {
                              R.string.handwriting_pad_checking
                            }
                          ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                    }
                  }
                }
                HandwritingModelStatus.UNAVAILABLE_OFFLINE,
                HandwritingModelStatus.ERROR -> {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                    modifier =
                      statusModifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button) {
                          val triggerDownload = onRequestModelDownload
                          if (triggerDownload != null) {
                            triggerDownload()
                          } else {
                            engine.ensureModelReady { status -> modelStatus = status }
                          }
                        },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(13.dp),
                      )
                      Text(
                        text = stringResource(R.string.handwriting_pad_offline_retry),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                    }
                  }
                }
              }

              if (isRecognizing) {
                CircularProgressIndicator(
                  modifier =
                    Modifier.align(Alignment.BottomEnd)
                      .padding(10.dp)
                      .size(16.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            // Bottom action row: [Undo]  [   Close (Check)   ]  [Backspace]
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              // Circular icon-only Undo button matching Close button height (52.dp)
              val undoContainerColor =
                if (canUndo) MaterialTheme.colorScheme.surfaceContainerHighest
                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
              val undoContentColor =
                if (canUndo) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
              Surface(
                shape = CircleShape,
                color = undoContainerColor,
                contentColor = undoContentColor,
                border =
                  BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (canUndo) 0.65f else 0.30f),
                  ),
                shadowElevation = if (canUndo) 2.dp else 0.dp,
                modifier =
                  Modifier.size(52.dp)
                    .tactileScale(undoTactile)
                    .clip(CircleShape)
                    .clickable(
                      enabled = canUndo,
                      interactionSource = undoInteraction,
                      indication = null,
                      role = Role.Button,
                      onClick = {
                        undoTactile.triggerClickBounce()
                        if (detectionHistory.isEmpty()) return@clickable
                        recognizeJob?.cancel()
                        gestureRevision++
                        val last = detectionHistory.removeAt(detectionHistory.lastIndex)
                        latestTextId?.let { id -> latestOnReplace(id, last.previousText) }
                        activeStrokes.clear()
                        activeStrokes.addAll(last.strokes)
                        currentStrokePoints = emptyList()
                        val previousEntry = detectionHistory.lastOrNull()
                        fadedBatch =
                          previousEntry?.let {
                            FadedHandwritingBatch(
                              id = nextBatchId++,
                              strokes = it.strokes,
                              maxRightX = it.maxRightX,
                            )
                          }
                      },
                    )
                    .testTag("handwriting_pad_undo_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.cd_handwriting_pad_undo),
                    modifier = Modifier.size(22.dp),
                  )
                }
              }

              // Wide rounded rectangle Close button with check icon (52.dp height)
              Button(
                onClick = {
                  closeTactile.triggerClickBounce()
                  recognizeJob?.cancel()
                  gestureRevision++
                  activeStrokes.clear()
                  currentStrokePoints = emptyList()
                  fadedBatch = null
                  detectionHistory.clear()
                  onClose()
                },
                interactionSource = closeInteraction,
                shape = RoundedCornerShape(16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                elevation =
                  ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 0.dp,
                  ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier =
                  Modifier.weight(1f)
                    .height(52.dp)
                    .tactileScale(closeTactile)
                    .testTag("handwriting_pad_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = stringResource(R.string.cd_handwriting_pad_close),
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.free_canvas_close),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }

              // Circular icon-only Backspace button matching Close button height (52.dp)
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                shadowElevation = 2.dp,
                modifier =
                  Modifier.size(52.dp)
                    .tactileScale(backspaceTactile)
                    .clip(CircleShape)
                    .clickable(
                      interactionSource = backspaceInteraction,
                      indication = null,
                      role = Role.Button,
                      onClick = {
                        backspaceTactile.triggerClickBounce()
                        if (activeStrokes.isNotEmpty() || currentStrokePoints.isNotEmpty()) {
                          recognizeJob?.cancel()
                          gestureRevision++
                          activeStrokes.clear()
                          currentStrokePoints = emptyList()
                        } else if (detectionHistory.isNotEmpty()) {
                          recognizeJob?.cancel()
                          gestureRevision++
                          val last = detectionHistory.removeAt(detectionHistory.lastIndex)
                          latestTextId?.let { id -> latestOnReplace(id, last.previousText) }
                          fadedBatch = null
                        } else {
                          latestTextId?.let { id -> latestOnBackspace(id) }
                        }
                      },
                    )
                    .testTag("handwriting_pad_backspace_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.cd_handwriting_pad_backspace),
                    modifier = Modifier.size(22.dp),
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

private fun DrawScope.drawHandwritingStrokes(
  strokes: List<HandwritingInkStroke>,
  color: Color,
  strokeWidthPx: Float,
) {
  for (stroke in strokes) {
    drawHandwritingStrokePoints(stroke.points, color, strokeWidthPx)
  }
}

private fun DrawScope.drawHandwritingStrokePoints(
  points: List<HandwritingStrokePoint>,
  color: Color,
  strokeWidthPx: Float,
) {
  if (points.isEmpty()) return
  if (points.size == 1) {
    drawCircle(
      color = color,
      radius = strokeWidthPx * 0.52f,
      center = Offset(points[0].x, points[0].y),
    )
    return
  }
  val path = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
      val prev = points[i - 1]
      val curr = points[i]
      val midX = (prev.x + curr.x) * 0.5f
      val midY = (prev.y + curr.y) * 0.5f
      quadraticTo(prev.x, prev.y, midX, midY)
    }
    val last = points.last()
    lineTo(last.x, last.y)
  }
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

private fun colorContrastRatio(fg: Color, bg: Color): Float {
  val l1 = fg.luminance()
  val l2 = bg.luminance()
  val lighter = maxOf(l1, l2)
  val darker = minOf(l1, l2)
  return (lighter + 0.05f) / (darker + 0.05f)
}
