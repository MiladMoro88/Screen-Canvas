package com.sc.freecanvas

import android.graphics.Bitmap
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale
import com.sc.ui.components.verticalScrollEdgeFade
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ImageModalAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)
private val ImageModalDecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class CropDragEdge {
  LEFT,
  TOP,
  RIGHT,
  BOTTOM,
}

/**
 * Modal for configuring a placed Free Canvas image (held / long-pressed).
 *
 * Features:
 * - Large aspect-ratio-matched preview of the full image.
 * - Direct edge-swipe cropping on all 4 sides (left, top, right, bottom). Cropped-out areas remain
 *   visible outside the active crop border under a dimmed scrim so they can be pulled back out.
 * - Rounded Corners checkbox (default ON) controlling both the preview and the placed canvas image.
 */
@Composable
internal fun FreeCanvasImageSettingsModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  item: FreeCanvasImageItem?,
  disableBlur: Boolean,
  canvasBackdrop: BackdropCaptureState?,
  bitmapProvider: ((String) -> Bitmap?)? = null,
  onDismiss: () -> Unit,
  onCropChangeStart: (Long) -> Unit = {},
  onCropChange: (Long, Float, Float, Float, Float) -> Unit,
  onCropChangeEnd: () -> Unit = {},
  onRoundedCornersChange: (Long, Boolean) -> Unit,
  onResetCrop: (Long) -> Unit,
  onDeleteImage: (Long) -> Unit,
) {
  val context = LocalContext.current
  val blurEnabled = !disableBlur && canvasBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val scrollState = rememberScrollState()
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState)

  var lastItem by remember { mutableStateOf<FreeCanvasImageItem?>(null) }
  if (item != null) {
    lastItem = item
  }
  val activeItem = item ?: lastItem ?: return

  val bitmap =
    remember(activeItem.imageFileId, bitmapProvider) {
      bitmapProvider?.invoke(activeItem.imageFileId)
        ?: FreeCanvasImageStorage.decodeBitmapCached(context, activeItem.imageFileId, maxDimPx = 1280)
    }

  LaunchedEffect(visible) {
    if (visible) backProgress.snapTo(0f)
  }
  LaunchedEffect(modalShowing) {
    if (!modalShowing) backProgress.snapTo(0f)
  }
  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
    scrollState.isScrollInProgress,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f ||
          scrollState.isScrollInProgress)
    ) {
      while (true) {
        withFrameNanos { canvasBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) canvasBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = ImageModalAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = ImageModalDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value.coerceIn(0f, 1f), swipeFrac)
      val scrimAlpha = (0.38f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.38f)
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
          initialOffsetY = { fullHeight -> fullHeight },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 400f,
              visibilityThreshold = IntOffset.VisibilityThreshold,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { fullHeight -> fullHeight },
          animationSpec = tween(190, easing = ImageModalAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val modalShape = RoundedCornerShape(28.dp)
      val modalTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = modalShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          modifier =
            Modifier.widthIn(max = 380.dp)
              .fillMaxWidth()
              .heightIn(max = 660.dp)
              .graphicsLayer {
                val p = backProgress.value.coerceIn(0f, 1f)
                val dy = swipeState.offsetPx
                if (p > 0f || dy > 0.01f) {
                  translationY = (p * size.height * 0.45f) + dy
                }
                if (dy > 0.01f) {
                  val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                  alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
                }
              }
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag("image_settings_modal"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .liveBackdropBlur(
                  backdrop = canvasBackdrop,
                  enabled = blurEnabled,
                  shape = modalShape,
                  scrollOffsetProvider = {
                    scrollState.value +
                      (swipeState.offsetPx * 10f).toInt() +
                      (backProgress.value * 1000f).toInt()
                  },
                )
                .background(modalTint)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                  modifier = Modifier.weight(1f),
                ) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                      Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.image_settings_title),
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = stringResource(R.string.image_settings_crop_hint),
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
                      .testTag("image_settings_close_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(android.R.string.cancel),
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              thickness = 1.dp,
              modifier = Modifier.testTag("image_settings_header_divider"),
            )

            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f, fill = false)
                  .nestedScroll(swipeNestedScroll)
                  .verticalScrollEdgeFade(scrollState)
                  .verticalScroll(scrollState)
                  .padding(top = 4.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Aspect-ratio-matched crop preview box
              ImageCropPreviewBox(
                item = activeItem,
                bitmap = bitmap,
                onCropChangeStart = { onCropChangeStart(activeItem.id) },
                onCropChange = { l, t, r, b -> onCropChange(activeItem.id, l, t, r, b) },
                onCropChangeEnd = onCropChangeEnd,
              )

              // Rounded Corners checkbox row (with icon)
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                border =
                  BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      onRoundedCornersChange(activeItem.id, !activeItem.roundedCorners)
                    }
                    .testTag("image_settings_rounded_corners_row"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.RoundedCorner,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = stringResource(R.string.image_settings_rounded_corners),
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Checkbox(
                    checked = activeItem.roundedCorners,
                    onCheckedChange = { checked ->
                      onRoundedCornersChange(activeItem.id, checked)
                    },
                    modifier = Modifier.testTag("image_settings_rounded_corners_checkbox"),
                  )
                }
              }
            }

            // Action footer: Reset Crop + Delete Image + Done
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = { onResetCrop(activeItem.id) },
                enabled = activeItem.hasCrop,
                modifier = Modifier.weight(1f).testTag("image_settings_reset_crop_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.RestartAlt,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.image_settings_reset_crop),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              TextButton(
                onClick = {
                  onDeleteImage(activeItem.id)
                  onDismiss()
                },
                modifier = Modifier.testTag("image_settings_delete_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Delete,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.image_settings_delete),
                  color = MaterialTheme.colorScheme.error,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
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
private fun ImageCropPreviewBox(
  item: FreeCanvasImageItem,
  bitmap: Bitmap?,
  onCropChangeStart: () -> Unit,
  onCropChange: (Float, Float, Float, Float) -> Unit,
  onCropChangeEnd: () -> Unit,
) {
  val density = LocalDensity.current
  val aspect = (item.safeWidthWorld / item.safeHeightWorld).coerceIn(0.25f, 4f)
  val borderColor = MaterialTheme.colorScheme.primary
  val outerBorderColor = MaterialTheme.colorScheme.outlineVariant
  val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
  val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

  val latestItem = rememberUpdatedState(item)
  val latestStart = rememberUpdatedState(onCropChangeStart)
  val latestChange = rememberUpdatedState(onCropChange)
  val latestEnd = rememberUpdatedState(onCropChangeEnd)

  var activeEdge by remember { mutableStateOf<CropDragEdge?>(null) }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 180.dp, max = 320.dp)
        .testTag("image_settings_crop_preview_container"),
    contentAlignment = Alignment.Center,
  ) {
    val maxW = maxWidth
    val maxH = min(maxHeight.value, 310f).dp
    val (boxW, boxH) =
      if (maxW.value / aspect <= maxH.value) {
        maxW to (maxW.value / aspect).dp
      } else {
        (maxH.value * aspect).dp to maxH
      }
    val edgeGrabPx = with(density) { 36.dp.toPx() }
    val previewShapeCornerPx =
      with(density) {
        if (item.roundedCorners) {
          (min(boxW.value, boxH.value) * FREE_CANVAS_IMAGE_CORNER_RADIUS_RATIO).dp.toPx()
        } else {
          0f
        }
      }

    Box(
      modifier =
        Modifier.size(width = boxW, height = boxH)
          .pointerInput(item.id) {
            var dragEdge: CropDragEdge? = null
            var startCrop = latestItem.value.sanitizedCrop()
            var totalDragX = 0f
            var totalDragY = 0f
            detectDragGestures(
              onDragStart = { startOffset ->
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                val crop = latestItem.value.sanitizedCrop()
                startCrop = crop
                totalDragX = 0f
                totalDragY = 0f
                val activeLeft = w * crop.left
                val activeTop = h * crop.top
                val activeRight = w * (1f - crop.right)
                val activeBottom = h * (1f - crop.bottom)

                val dLeft = abs(startOffset.x - activeLeft)
                val dRight = abs(startOffset.x - activeRight)
                val dTop = abs(startOffset.y - activeTop)
                val dBottom = abs(startOffset.y - activeBottom)

                val candidates =
                  listOf(
                    CropDragEdge.LEFT to dLeft,
                    CropDragEdge.RIGHT to dRight,
                    CropDragEdge.TOP to dTop,
                    CropDragEdge.BOTTOM to dBottom,
                  )
                val nearest = candidates.minByOrNull { it.second }
                dragEdge =
                  if (nearest != null && nearest.second <= maxOf(edgeGrabPx, min(w, h) * 0.28f)) {
                    nearest.first
                  } else {
                    // Fallback: pick whichever side of the frame the user touched closest to.
                    candidates.minByOrNull { it.second }?.first
                  }
                activeEdge = dragEdge
                if (dragEdge != null) {
                  latestStart.value()
                }
              },
              onDrag = { change, dragAmount ->
                val edge = dragEdge ?: return@detectDragGestures
                change.consume()
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                totalDragX += dragAmount.x
                totalDragY += dragAmount.y
                var l = startCrop.left
                var t = startCrop.top
                var r = startCrop.right
                var b = startCrop.bottom
                when (edge) {
                  CropDragEdge.LEFT -> {
                    l =
                      (startCrop.left + totalDragX / w)
                        .coerceIn(0f, (FREE_CANVAS_IMAGE_MAX_CROP_SUM - r).coerceAtLeast(0f))
                  }
                  CropDragEdge.RIGHT -> {
                    r =
                      (startCrop.right - totalDragX / w)
                        .coerceIn(0f, (FREE_CANVAS_IMAGE_MAX_CROP_SUM - l).coerceAtLeast(0f))
                  }
                  CropDragEdge.TOP -> {
                    t =
                      (startCrop.top + totalDragY / h)
                        .coerceIn(0f, (FREE_CANVAS_IMAGE_MAX_CROP_SUM - b).coerceAtLeast(0f))
                  }
                  CropDragEdge.BOTTOM -> {
                    b =
                      (startCrop.bottom - totalDragY / h)
                        .coerceIn(0f, (FREE_CANVAS_IMAGE_MAX_CROP_SUM - t).coerceAtLeast(0f))
                  }
                }
                latestChange.value(l, t, r, b)
              },
              onDragEnd = {
                if (dragEdge != null) latestEnd.value()
                dragEdge = null
                activeEdge = null
              },
              onDragCancel = {
                if (dragEdge != null) latestEnd.value()
                dragEdge = null
                activeEdge = null
              },
            )
          }
          .testTag("image_settings_crop_canvas"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val crop = item.sanitizedCrop()
        val activeRect =
          Rect(
            left = w * crop.left,
            top = h * crop.top,
            right = w * (1f - crop.right),
            bottom = h * (1f - crop.bottom),
          )
        val activeRadiusPx =
          if (item.roundedCorners) {
            min(activeRect.width, activeRect.height) * FREE_CANVAS_IMAGE_CORNER_RADIUS_RATIO
          } else {
            0f
          }
        val activeCornerRadius = CornerRadius(activeRadiusPx, activeRadiusPx)
        val outerCornerRadius = CornerRadius(previewShapeCornerPx, previewShapeCornerPx)

        val outerPath =
          Path().apply {
            addRoundRect(
              RoundRect(
                rect = Rect(0f, 0f, w, h),
                cornerRadius = outerCornerRadius,
              )
            )
          }
        val activePath =
          Path().apply {
            addRoundRect(
              RoundRect(
                rect = activeRect,
                cornerRadius = activeCornerRadius,
              )
            )
          }

        // Full image clipped to the outer preview rectangle (keeps cut-off parts visible).
        clipPath(outerPath) {
          drawRect(color = surfaceBg, size = size)
          if (imageBitmap != null) {
            drawImage(
              image = imageBitmap,
              dstOffset = IntOffset.Zero,
              dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
            )
          } else {
            drawRect(color = outerBorderColor.copy(alpha = 0.25f), size = size)
          }

          // Dim everything OUTSIDE the active crop rounded rectangle.
          val dimPath =
            Path().apply {
              fillType = PathFillType.EvenOdd
              addRect(Rect(0f, 0f, w, h))
              addRoundRect(
                RoundRect(
                  rect = activeRect,
                  cornerRadius = activeCornerRadius,
                )
              )
            }
          drawPath(
            path = dimPath,
            color = Color.Black.copy(alpha = 0.56f),
          )
        }

        // Subtle frame outline for the full image bounds.
        drawPath(
          path = outerPath,
          color = outerBorderColor.copy(alpha = 0.45f),
          style = Stroke(width = 1.dp.toPx()),
        )

        // Active crop outline.
        drawPath(
          path = activePath,
          color = borderColor,
          style = Stroke(width = 2.5.dp.toPx()),
        )

        // Side drag handle pills centered along each of the 4 sides.
        val pillThickness = 4.dp.toPx()
        val maxHBar = (activeRect.width * 0.34f).coerceIn(18.dp.toPx(), 42.dp.toPx())
        val maxVBar = (activeRect.height * 0.34f).coerceIn(18.dp.toPx(), 42.dp.toPx())

        fun handleColor(edge: CropDragEdge): Color =
          if (activeEdge == edge) borderColor else Color.White

        // Top handle
        drawRoundRect(
          color = handleColor(CropDragEdge.TOP),
          topLeft = Offset(activeRect.center.x - maxHBar * 0.5f, activeRect.top - pillThickness * 0.5f),
          size = Size(maxHBar, pillThickness),
          cornerRadius = CornerRadius(pillThickness, pillThickness),
        )
        // Bottom handle
        drawRoundRect(
          color = handleColor(CropDragEdge.BOTTOM),
          topLeft =
            Offset(activeRect.center.x - maxHBar * 0.5f, activeRect.bottom - pillThickness * 0.5f),
          size = Size(maxHBar, pillThickness),
          cornerRadius = CornerRadius(pillThickness, pillThickness),
        )
        // Left handle
        drawRoundRect(
          color = handleColor(CropDragEdge.LEFT),
          topLeft = Offset(activeRect.left - pillThickness * 0.5f, activeRect.center.y - maxVBar * 0.5f),
          size = Size(pillThickness, maxVBar),
          cornerRadius = CornerRadius(pillThickness, pillThickness),
        )
        // Right handle
        drawRoundRect(
          color = handleColor(CropDragEdge.RIGHT),
          topLeft = Offset(activeRect.right - pillThickness * 0.5f, activeRect.center.y - maxVBar * 0.5f),
          size = Size(pillThickness, maxVBar),
          cornerRadius = CornerRadius(pillThickness, pillThickness),
        )
      }

      if (bitmap == null) {
        Icon(
          imageVector = Icons.Rounded.Crop,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.align(Alignment.Center).size(36.dp),
        )
      }
    }
  }
}
