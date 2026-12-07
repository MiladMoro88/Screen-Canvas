package com.sc.freecanvas

import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.decorationStrokeStyle
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale

@Composable
internal fun FreeCanvasSlotPreview(
  slot: FreeCanvasSaveSlot?,
  fallbackBackgroundColor: Color,
  fallbackDecoration: FreeCanvasPageDecoration,
  fallbackDecorationType: FreeCanvasPageDecorationType = FreeCanvasPageDecorationType.SOLID,
  isDarkTheme: Boolean,
  preserveBackground: Boolean,
  isEmptySlot: Boolean,
  textPaletteColors: List<Color?> = FreeCanvasTextPalette.defaultPaletteColors,
  importedFonts: List<ImportedFontFamily> = emptyList(),
  previewSize: Dp = 72.dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val useSlotBg = slot != null && preserveBackground && slot.hasSavedBackground
  val bgColor =
    if (useSlotBg) slot.resolvedBackgroundColor(isDarkTheme) else fallbackBackgroundColor
  val decoration = if (useSlotBg) slot.pageDecoration else fallbackDecoration
  val decorationType = if (useSlotBg) slot.pageDecorationType else fallbackDecorationType
  val isLightBg = FreeCanvasBackgroundPresets.isLightColor(bgColor)
  val patternColor =
    if (isLightBg) Color(0xFF64748B).copy(alpha = 0.28f)
    else Color(0xFFCBD5E1).copy(alpha = 0.24f)
  val previewShape = RoundedCornerShape(16.dp)
  val pdfDoc =
    remember(slot?.schemaMetadataJson) {
      FreeCanvasPdfDocument.parseFromSchemaMetadataJson(slot?.schemaMetadataJson)
    }
  var pdfThumbRevision by remember { mutableLongStateOf(0L) }
  val strokesToRender =
    remember(slot?.strokes, pdfDoc != null) {
      slot?.strokes?.map { stroke ->
        if (pdfDoc == null && !stroke.isEraser && stroke.strokeWidthPx < 30f) {
          stroke.copy(strokeWidthPx = 30f)
        } else {
          stroke
        }
      }
        ?: emptyList()
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(previewSize)
        .clip(previewShape)
        .background(bgColor)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, previewShape),
  ) {
    if (pdfDoc != null) {
      val page0 = pdfDoc.pages.firstOrNull()
      val thumbWorldW = pdfDoc.totalWidth.coerceAtLeast(32f)
      val thumbWorldH =
        if (page0 != null) maxOf(page0.bottom, thumbWorldW * 0.75f).coerceAtLeast(32f)
        else pdfDoc.totalHeight.coerceAtLeast(32f)
      Canvas(modifier = Modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE")
        val revRead = pdfThumbRevision
        val scale = minOf(size.width / thumbWorldW, size.height / thumbWorldH)
        val dx = (size.width - thumbWorldW * scale) * 0.5f
        val dy = (size.height - thumbWorldH * scale) * 0.5f
        withTransform({
          translate(left = dx, top = dy)
          scale(scale, scale, pivot = Offset.Zero)
        }) {
          pdfDoc.pages.forEach { page ->
            if (page.top <= thumbWorldH) {
              drawRect(
                color = Color.White,
                topLeft = Offset(page.left, page.top),
                size = Size(page.width, page.height),
              )
              val bmp =
                FreeCanvasPdfBitmapCache.getOrRequestPageBitmap(
                  context = context,
                  pdfFileId = pdfDoc.pdfFileId,
                  page = page,
                  desiredWidthPx = (page.width * scale).coerceIn(180f, 360f),
                  onBitmapReady = { pdfThumbRevision++ },
                )
              if (bmp != null && !bmp.isRecycled) {
                drawImage(
                  image = bmp.asImageBitmap(),
                  dstOffset = IntOffset(page.left.roundToInt(), page.top.roundToInt()),
                  dstSize = IntSize(page.width.roundToInt().coerceAtLeast(1), page.height.roundToInt().coerceAtLeast(1)),
                )
              }
              drawRect(
                color = Color(0xFF94A3B8).copy(alpha = 0.35f),
                topLeft = Offset(page.left, page.top),
                size = Size(page.width, page.height),
                style = Stroke(width = (1f / scale.coerceAtLeast(0.01f))),
              )
            }
          }
        }
      }
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineStroke = 1.dp.toPx()
        val strokeStyle = decorationStrokeStyle(decorationType, lineStroke)
        when (decoration) {
          FreeCanvasPageDecoration.BLANK -> Unit
          FreeCanvasPageDecoration.CLOSE_LINES -> {
            val count = 6
            for (i in 1..count) {
              val y = h * i / (count + 1)
              drawLine(
                color = patternColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
            }
          }
          FreeCanvasPageDecoration.NORMAL_LINES -> {
            val count = 4
            for (i in 1..count) {
              val y = h * i / (count + 1)
              drawLine(
                color = patternColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
            }
          }
          FreeCanvasPageDecoration.FAR_LINES -> {
            val count = 2
            for (i in 1..count) {
              val y = h * i / (count + 1)
              drawLine(
                color = patternColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
            }
          }
          FreeCanvasPageDecoration.SMALL_GRID -> {
            val count = 4
            for (i in 1..count) {
              val y = h * i / (count + 1)
              val x = w * i / (count + 1)
              drawLine(
                color = patternColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
              drawLine(
                color = patternColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
            }
          }
          FreeCanvasPageDecoration.BIG_GRID -> {
            val count = 2
            for (i in 1..count) {
              val y = h * i / (count + 1)
              val x = w * i / (count + 1)
              drawLine(
                color = patternColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
              drawLine(
                color = patternColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = lineStroke,
                cap = strokeStyle.cap,
                pathEffect = strokeStyle.pathEffect,
              )
            }
          }
        }
      }
    }

    val previewTextItems = slot?.textItems?.filter { it.text.isNotEmpty() }.orEmpty()
    if (strokesToRender.isNotEmpty() || previewTextItems.isNotEmpty()) {
      Canvas(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
      ) {
        val page0 = pdfDoc?.pages?.firstOrNull()
        val worldW = pdfDoc?.totalWidth?.coerceAtLeast(32f) ?: FREE_CANVAS_WORLD_WIDTH
        val worldH =
          if (pdfDoc != null && page0 != null) {
            maxOf(page0.bottom, worldW * 0.75f).coerceAtLeast(32f)
          } else {
            pdfDoc?.totalHeight?.coerceAtLeast(32f) ?: FREE_CANVAS_WORLD_HEIGHT
          }
        val scale = minOf(size.width / worldW, size.height / worldH)
        val dx = if (pdfDoc != null) (size.width - worldW * scale) * 0.5f else 0f
        val dy = if (pdfDoc != null) (size.height - worldH * scale) * 0.5f else 0f
        withTransform({
          translate(left = dx, top = dy)
          scale(scale, scale, pivot = Offset.Zero)
        }) {
          drawInterleavedFreeCanvasContent(
            drawScope = this,
            strokes = strokesToRender,
            activeStroke = null,
            textItems = previewTextItems,
            canvasBackgroundColor = if (pdfDoc != null) Color.White else bgColor,
            context = context,
            textPaletteColors = textPaletteColors,
            importedFonts = importedFonts,
            pathCache = null,
            cullBounds = null,
            worldWidth = pdfDoc?.totalWidth ?: FREE_CANVAS_WORLD_WIDTH,
            worldHeight = pdfDoc?.totalHeight ?: FREE_CANVAS_WORLD_HEIGHT,
          )
        }
      }
    }

    if (isEmptySlot) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(28.dp)
            .clip(CircleShape)
            .background(
              (if (isLightBg) Color.Black else Color.White).copy(alpha = 0.08f)
            ),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          tint = if (isLightBg) Color(0xFF334155) else Color(0xFFE2E8F0),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
internal fun FreeCanvasImportOptionsDialog(
  resetKey: Any?,
  isImportingPdf: Boolean = false,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onImportPdf: () -> Unit,
  onImportDcf: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState =
    rememberSwipeDownDismissState(
      resetKey = resetKey,
      onDismiss = { if (!isImportingPdf) onDismiss() },
    )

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
            val dy = if (isImportingPdf) 0f else swipeState.offsetPx
            val totalY = (if (backProgress > 0f && !isImportingPdf) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("free_canvas_import_options_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
          )
            .background(dialogTint)
            .then(
              if (!isImportingPdf) Modifier.swipeDownDismissHandle(swipeState)
              else Modifier
            )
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
                imageVector = Icons.Rounded.UploadFile,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.free_canvas_import_options_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.free_canvas_import_options_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        val pdfInteraction = remember { MutableInteractionSource() }
        val pdfTactile = rememberTactileMotion(pdfInteraction, pressedScale = 0.95f)
        FilledTonalButton(
          onClick = {
            if (!isImportingPdf) {
              pdfTactile.triggerClickBounce()
              onImportPdf()
            }
          },
          enabled = !isImportingPdf,
          interactionSource = pdfInteraction,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 56.dp)
              .tactileScale(pdfTactile)
              .testTag("free_canvas_import_pdf_button"),
        ) {
          if (isImportingPdf) {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              strokeWidth = 3.dp,
              color = MaterialTheme.colorScheme.primary,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.PictureAsPdf,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            SingleLineAutoSizeText(
              text =
                stringResource(
                  if (isImportingPdf) R.string.free_canvas_importing_pdf
                  else R.string.free_canvas_import_pdf_title
                ),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = stringResource(R.string.free_canvas_import_pdf_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        AnimatedVisibility(visible = isImportingPdf) {
          LinearProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            modifier =
              Modifier.fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .testTag("free_canvas_pdf_import_loading_bar"),
          )
        }

        val dcfInteraction = remember { MutableInteractionSource() }
        val dcfTactile = rememberTactileMotion(dcfInteraction, pressedScale = 0.95f)
        Button(
          onClick = {
            if (!isImportingPdf) {
              dcfTactile.triggerClickBounce()
              onImportDcf()
            }
          },
          enabled = !isImportingPdf,
          interactionSource = dcfInteraction,
          shape = RoundedCornerShape(18.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 56.dp)
              .tactileScale(dcfTactile)
              .testTag("free_canvas_import_dcf_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.UploadFile,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_import_dcf_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = stringResource(R.string.free_canvas_import_dcf_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasSlotActionsDialog(
  slotIndex: Int,
  slot: FreeCanvasSaveSlot?,
  slotName: String,
  uiState: FreeCanvasUiState,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onRename: () -> Unit,
  onExport: () -> Unit,
  onRequestDelete: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = slotIndex, onDismiss = onDismiss)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val mutedDeleteBg = if (isDarkSurface) Color(0xFF472729) else Color(0xFFF3D9DA)
  val mutedDeleteContent = if (isDarkSurface) Color(0xFFF1B2B4) else Color(0xFF93272B)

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
        Modifier.widthIn(max = 350.dp)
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
          .testTag("free_canvas_slot_actions_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 0.dp)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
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
            previewSize = 48.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = slotName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.free_canvas_slot_actions_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val renameInteraction = remember { MutableInteractionSource() }
          val renameTactile = rememberTactileMotion(renameInteraction, pressedScale = 0.94f)
          FilledTonalButton(
            onClick = {
              renameTactile.triggerClickBounce()
              onRename()
            },
            interactionSource = renameInteraction,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(renameTactile)
                .testTag("free_canvas_slot_action_rename"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_rename),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }

          val exportInteraction = remember { MutableInteractionSource() }
          val exportTactile = rememberTactileMotion(exportInteraction, pressedScale = 0.94f)
          FilledTonalButton(
            onClick = {
              exportTactile.triggerClickBounce()
              onExport()
            },
            interactionSource = exportInteraction,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(exportTactile)
                .testTag("free_canvas_slot_action_export"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_export),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        val deleteInteraction = remember { MutableInteractionSource() }
        val deleteTactile = rememberTactileMotion(deleteInteraction, pressedScale = 0.95f)
        Button(
          onClick = {
            deleteTactile.triggerClickBounce()
            onRequestDelete()
          },
          interactionSource = deleteInteraction,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = mutedDeleteBg,
              contentColor = mutedDeleteContent,
            ),
          border = BorderStroke(1.dp, mutedDeleteContent.copy(alpha = 0.28f)),
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .tactileScale(deleteTactile)
              .testTag("free_canvas_slot_action_delete"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.free_canvas_action_delete),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasDeleteConfirmDialog(
  slotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onCancel: () -> Unit,
  onConfirmDelete: () -> Unit,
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

  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val mutedRedYesBg = if (isDarkSurface) Color(0xFF8C3B3E) else Color(0xFFB3261E)
  val mutedRedYesContent = if (isDarkSurface) Color(0xFFFFDAD9) else Color.White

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
        Modifier.widthIn(max = 350.dp)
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
          .testTag("free_canvas_delete_confirm_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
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
            color = mutedRedYesBg.copy(alpha = 0.16f),
            contentColor = mutedRedYesBg,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_delete_title, slotName),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = stringResource(R.string.free_canvas_delete_subtitle),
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
                .testTag("free_canvas_delete_no_button"),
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
              onConfirmDelete()
            },
            interactionSource = yesInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = mutedRedYesBg,
                contentColor = mutedRedYesContent,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(yesTactile)
                .testTag("free_canvas_delete_yes_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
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

@Composable
internal fun FreeCanvasExportFormatDialog(
  slotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onExportAsImage: () -> Unit,
  onExportAsFile: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = slotName, onDismiss = onDismiss)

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
        Modifier.widthIn(max = 350.dp)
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
          .testTag("free_canvas_export_format_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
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
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.free_canvas_export_format_title, slotName),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.free_canvas_export_format_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        val imageInteraction = remember { MutableInteractionSource() }
        val imageTactile = rememberTactileMotion(imageInteraction, pressedScale = 0.95f)
        FilledTonalButton(
          onClick = {
            imageTactile.triggerClickBounce()
            onExportAsImage()
          },
          interactionSource = imageInteraction,
          shape = RoundedCornerShape(18.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 50.dp)
              .tactileScale(imageTactile)
              .testTag("free_canvas_export_as_image_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Image,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.free_canvas_export_as_image),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }

        val fileInteraction = remember { MutableInteractionSource() }
        val fileTactile = rememberTactileMotion(fileInteraction, pressedScale = 0.95f)
        Button(
          onClick = {
            fileTactile.triggerClickBounce()
            onExportAsFile()
          },
          interactionSource = fileInteraction,
          shape = RoundedCornerShape(18.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 50.dp)
              .tactileScale(fileTactile)
              .testTag("free_canvas_export_as_file_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.free_canvas_export_as_file),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasExportShareDialog(
  fileName: String,
  destinationDisplay: String,
  isImage: Boolean = false,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onShare: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = fileName, onDismiss = onDismiss)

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
          .testTag("free_canvas_export_share_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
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
                imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Description,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text =
              stringResource(
                if (isImage) R.string.free_canvas_share_image_title
                else R.string.free_canvas_share_file_title
              ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text =
            stringResource(
              R.string.free_canvas_share_file_subtitle,
              fileName,
              destinationDisplay,
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val doneInteraction = remember { MutableInteractionSource() }
          val doneTactile = rememberTactileMotion(doneInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              doneTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = doneInteraction,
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
                .tactileScale(doneTactile)
                .testTag("free_canvas_export_share_close_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_done),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          val shareInteraction = remember { MutableInteractionSource() }
          val shareTactile = rememberTactileMotion(shareInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              shareTactile.triggerClickBounce()
              onShare()
            },
            interactionSource = shareInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(shareTactile)
                .testTag("free_canvas_export_share_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Share,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_share),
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
internal fun FreeCanvasDcfFontPromptDialog(
  fontNames: List<String>,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onFallbackDefault: () -> Unit,
  onInstallFonts: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val joinedNames = fontNames.distinct().joinToString(", ").ifBlank { "Custom Font" }
  val swipeState = rememberSwipeDownDismissState(resetKey = joinedNames, onDismiss = onFallbackDefault)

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
          .testTag("free_canvas_dcf_font_prompt_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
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
                imageVector = Icons.Rounded.Title,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_dcf_font_prompt_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = stringResource(R.string.free_canvas_dcf_font_prompt_body, joinedNames),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val fallbackInteraction = remember { MutableInteractionSource() }
          val fallbackTactile = rememberTactileMotion(fallbackInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              fallbackTactile.triggerClickBounce()
              onFallbackDefault()
            },
            interactionSource = fallbackInteraction,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
              ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(fallbackTactile)
                .testTag("free_canvas_dcf_font_fallback_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_dcf_font_fallback),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          val installInteraction = remember { MutableInteractionSource() }
          val installTactile = rememberTactileMotion(installInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              installTactile.triggerClickBounce()
              onInstallFonts()
            },
            interactionSource = installInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(installTactile)
                .testTag("free_canvas_dcf_font_install_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_dcf_font_install),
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
