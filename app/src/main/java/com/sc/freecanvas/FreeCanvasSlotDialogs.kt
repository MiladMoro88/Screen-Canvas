package com.sc.freecanvas

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.StickyBarAccelerateEasing
import com.sc.ui.StickyBarDecelerateEasing
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.decorationStrokeStyle
import com.sc.ui.components.drawInterleavedFreeCanvasContent
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale

internal enum class FreeCanvasImportKind {
  NONE,
  PDF,
  DCF,
}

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
  fallbackTextFont: FreeCanvasFontOption = FreeCanvasFontOption.SYSTEM_FONT,
  fallbackCustomFontId: String? = null,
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
  val pdfPage0 = pdfDoc?.pages?.firstOrNull()
  var pdfThumbTick by remember(pdfDoc?.pdfFileId) { mutableIntStateOf(0) }
  val pdfThumbBitmap =
    remember(pdfDoc?.pdfFileId, pdfDoc?.pages?.size, pdfThumbTick, context) {
      if (pdfDoc != null) {
        FreeCanvasPdfBitmapCache.getOrRequestPdfThumbnail(
          context = context,
          pdfDoc = pdfDoc,
        ) {
          pdfThumbTick++
        }
      } else {
        null
      }
    }
  val pdfThumbImage =
    remember(pdfThumbBitmap) {
      pdfThumbBitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
  val strokesToRender =
    remember(slot?.strokes, pdfDoc, pdfPage0) {
      val raw = slot?.strokes ?: emptyList()
      if (pdfDoc != null) {
        if (pdfPage0 == null) emptyList()
        else {
          val bandBot =
            pdfDoc.pages.getOrNull(1)?.let { (pdfPage0.bottom + it.top) * 0.5f }
              ?: pdfPage0.bottom
          raw.filter { s ->
            s.points.any { pt -> pt.x.isFinite() && pt.y.isFinite() && pt.y <= bandBot + 64f }
          }
        }
      } else {
        raw.map { stroke ->
          if (!stroke.isEraser && stroke.strokeWidthPx < 30f) {
            stroke.copy(strokeWidthPx = 30f)
          } else {
            stroke
          }
        }
      }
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
      if (pdfThumbImage != null && pdfPage0 != null) {
        Image(
          bitmap = pdfThumbImage,
          contentDescription = stringResource(R.string.cd_pdf_save_slot_icon),
          contentScale = ContentScale.Crop,
          alignment = Alignment.TopCenter,
          modifier = Modifier.fillMaxSize().testTag("free_canvas_slot_pdf_thumbnail"),
        )
        val page0TextItems =
          remember(slot?.textItems, pdfPage0) {
            val nextTop = pdfDoc.pages.getOrNull(1)?.top
            val bandBot =
              if (nextTop != null) (pdfPage0.bottom + nextTop) * 0.5f else pdfPage0.bottom
            slot?.textItems
              ?.filter { it.text.isNotEmpty() && it.centerY <= bandBot + 64f }
              .orEmpty()
          }
        val page0ImageItems =
          remember(slot?.imageItems, pdfPage0) {
            val nextTop = pdfDoc.pages.getOrNull(1)?.top
            val bandBot =
              if (nextTop != null) (pdfPage0.bottom + nextTop) * 0.5f else pdfPage0.bottom
            slot?.imageItems
              ?.filter { it.worldBounds(includeCrop = true).top <= bandBot + 64f }
              .orEmpty()
          }
        if (strokesToRender.isNotEmpty() || page0TextItems.isNotEmpty() || page0ImageItems.isNotEmpty()) {
          Canvas(
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
          ) {
            val thumbW = pdfThumbImage.width.toFloat().coerceAtLeast(1f)
            val thumbH = pdfThumbImage.height.toFloat().coerceAtLeast(1f)
            val scaleCrop = maxOf(size.width / thumbW, size.height / thumbH)
            val drawnW = thumbW * scaleCrop
            val dx = (size.width - drawnW) * 0.5f
            val worldToView = drawnW / pdfPage0.width.coerceAtLeast(1f)
            withTransform({
              translate(left = dx, top = 0f)
              scale(scaleX = worldToView, scaleY = worldToView, pivot = Offset.Zero)
              translate(left = -pdfPage0.left, top = -pdfPage0.top)
            }) {
              drawInterleavedFreeCanvasContent(
                drawScope = this,
                strokes = strokesToRender,
                activeStroke = null,
                textItems = page0TextItems,
                imageItems = page0ImageItems,
                imageBitmapProvider = { fileId ->
                  FreeCanvasImageStorage.decodeBitmapCached(context, fileId, maxDimPx = 512)
                },
                canvasBackgroundColor = bgColor,
                context = context,
                textPaletteColors = textPaletteColors,
                importedFonts = importedFonts,
                defaultTextFont = fallbackTextFont,
                defaultCustomFontId = fallbackCustomFontId,
                pathCache = null,
                cullBounds = null,
                worldWidth = pdfDoc.totalWidth,
                worldHeight = pdfDoc.totalHeight,
                pdfDocument = pdfDoc,
                pdfPageBitmapProvider = { pageIndex ->
                  if (pageIndex == pdfPage0.pageIndex) pdfThumbBitmap else null
                },
              )
            }
          }
        }
      } else {
        Image(
          painter = painterResource(id = R.drawable.img_pdf_save_icon),
          contentDescription = stringResource(R.string.cd_pdf_save_slot_icon),
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize().padding(6.dp).testTag("free_canvas_slot_pdf_icon"),
        )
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
          FreeCanvasPageDecoration.DOTTED -> {
            val count = 3
            val radius = 1.1.dp.toPx()
            for (iy in 1..count) {
              val y = h * iy / (count + 1)
              for (ix in 1..count) {
                val x = w * ix / (count + 1)
                drawCircle(
                  color = patternColor,
                  radius = radius,
                  center = Offset(x, y),
                )
              }
            }
          }
          FreeCanvasPageDecoration.DENSELY_DOTTED -> {
            val count = 5
            val radius = 0.9.dp.toPx()
            for (iy in 1..count) {
              val y = h * iy / (count + 1)
              for (ix in 1..count) {
                val x = w * ix / (count + 1)
                drawCircle(
                  color = patternColor,
                  radius = radius,
                  center = Offset(x, y),
                )
              }
            }
          }
          FreeCanvasPageDecoration.LARGE_DOTTED -> {
            val count = 3
            val radius = 2.1.dp.toPx()
            for (iy in 1..count) {
              val y = h * iy / (count + 1)
              for (ix in 1..count) {
                val x = w * ix / (count + 1)
                drawCircle(
                  color = patternColor,
                  radius = radius,
                  center = Offset(x, y),
                )
              }
            }
          }
          FreeCanvasPageDecoration.DENSELY_LARGE_DOTTED -> {
            val count = 5
            val radius = 1.7.dp.toPx()
            for (iy in 1..count) {
              val y = h * iy / (count + 1)
              for (ix in 1..count) {
                val x = w * ix / (count + 1)
                drawCircle(
                  color = patternColor,
                  radius = radius,
                  center = Offset(x, y),
                )
              }
            }
          }
        }
      }
    }

    val previewTextItems =
      if (pdfDoc == null) slot?.textItems?.filter { it.text.isNotEmpty() }.orEmpty()
      else emptyList()
    val previewImageItems =
      if (pdfDoc == null) slot?.imageItems.orEmpty()
      else emptyList()
    if (pdfDoc == null && (strokesToRender.isNotEmpty() || previewTextItems.isNotEmpty() || previewImageItems.isNotEmpty())) {
      Canvas(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
      ) {
        val worldW = FREE_CANVAS_WORLD_WIDTH
        val worldH = FREE_CANVAS_WORLD_HEIGHT
        val scale = minOf(size.width / worldW, size.height / worldH)
        withTransform({
          scale(scale, scale, pivot = Offset.Zero)
        }) {
          drawInterleavedFreeCanvasContent(
            drawScope = this,
            strokes = strokesToRender,
            activeStroke = null,
            textItems = previewTextItems,
            imageItems = previewImageItems,
            imageBitmapProvider = { fileId ->
              FreeCanvasImageStorage.decodeBitmapCached(context, fileId, maxDimPx = 512)
            },
            canvasBackgroundColor = bgColor,
            context = context,
            textPaletteColors = textPaletteColors,
            importedFonts = importedFonts,
            defaultTextFont = fallbackTextFont,
            defaultCustomFontId = fallbackCustomFontId,
            pathCache = null,
            cullBounds = null,
            worldWidth = worldW,
            worldHeight = worldH,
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
internal fun FreeCanvasNewDialog(
  resetKey: Any?,
  activeImportKind: FreeCanvasImportKind = FreeCanvasImportKind.NONE,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onCreateNewEmptyCanvas: () -> Unit = {},
  onCreateNewInfiniteCanvas: () -> Unit = onCreateNewEmptyCanvas,
  onCreateNewPagedCanvas: () -> Unit = {},
  onImportPdf: () -> Unit,
  onImportDcf: () -> Unit,
) {
  val isImporting = activeImportKind != FreeCanvasImportKind.NONE
  val isImportingPdf = activeImportKind == FreeCanvasImportKind.PDF
  val isImportingDcf = activeImportKind == FreeCanvasImportKind.DCF
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState =
    rememberSwipeDownDismissState(
      resetKey = resetKey,
      onDismiss = { if (!isImporting) onDismiss() },
    )
  val swipeNestedScroll =
    rememberSwipeDownNestedScrollConnection(swipeState, enabled = !isImporting)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 370.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = if (isImporting) 0f else swipeState.offsetPx
            val totalY =
              (if (backProgress > 0f && !isImporting) backProgress * size.height * 0.45f else 0f) + dy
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
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .then(
              if (!isImporting) Modifier.swipeDownDismissHandle(swipeState)
              else Modifier
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 2.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .nestedScroll(swipeNestedScroll)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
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
                imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.free_canvas_new_dialog_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.free_canvas_new_dialog_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { if (!isImporting) onDismiss() },
            enabled = !isImporting,
            modifier = Modifier.size(48.dp).testTag("free_canvas_new_dialog_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_dialog),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        // Group 1: Create New
        Row(
          modifier = Modifier.padding(top = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AddCircleOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.free_canvas_create_new_group),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        val infiniteContainer = MaterialTheme.colorScheme.tertiaryContainer
        val infiniteContent = MaterialTheme.colorScheme.onTertiaryContainer
        val pagedContainer = MaterialTheme.colorScheme.primaryContainer
        val pagedContent = MaterialTheme.colorScheme.onPrimaryContainer

        val newInfiniteInteraction = remember { MutableInteractionSource() }
        val newInfiniteTactile = rememberTactileMotion(newInfiniteInteraction, pressedScale = 0.95f)
        FilledTonalButton(
          onClick = {
            if (!isImporting) {
              newInfiniteTactile.triggerClickBounce()
              onCreateNewInfiniteCanvas()
            }
          },
          enabled = !isImporting,
          interactionSource = newInfiniteInteraction,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = infiniteContainer,
              contentColor = infiniteContent,
              disabledContainerColor = infiniteContainer,
              disabledContentColor = infiniteContent,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .graphicsLayer { alpha = if (isImporting) 0.45f else 1f }
              .tactileScale(newInfiniteTactile)
              .testTag("free_canvas_new_infinite_canvas_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AllInclusive,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_new_infinite_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = stringResource(R.string.free_canvas_new_infinite_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = infiniteContent.copy(alpha = 0.85f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        val newPagedInteraction = remember { MutableInteractionSource() }
        val newPagedTactile = rememberTactileMotion(newPagedInteraction, pressedScale = 0.95f)
        FilledTonalButton(
          onClick = {
            if (!isImporting) {
              newPagedTactile.triggerClickBounce()
              onCreateNewPagedCanvas()
            }
          },
          enabled = !isImporting,
          interactionSource = newPagedInteraction,
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = pagedContainer,
              contentColor = pagedContent,
              disabledContainerColor = pagedContainer,
              disabledContentColor = pagedContent,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .graphicsLayer { alpha = if (isImporting) 0.45f else 1f }
              .tactileScale(newPagedTactile)
              .testTag("free_canvas_new_paged_canvas_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoStories,
            contentDescription = null,
            tint = pagedContent,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_new_paged_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = pagedContent,
            )
            Text(
              text = stringResource(R.string.free_canvas_new_paged_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = pagedContent.copy(alpha = 0.9f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Group 2: Import
        Row(
          modifier = Modifier.padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.UploadFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.free_canvas_import_group),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        val pdfInteraction = remember { MutableInteractionSource() }
        val pdfTactile = rememberTactileMotion(pdfInteraction, pressedScale = 0.95f)
        FilledTonalButton(
          onClick = {
            if (!isImporting) {
              pdfTactile.triggerClickBounce()
              onImportPdf()
            }
          },
          enabled = !isImporting,
          interactionSource = pdfInteraction,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .graphicsLayer { alpha = if (isImportingDcf) 0.45f else 1f }
              .tactileScale(pdfTactile)
              .testTag("free_canvas_import_pdf_button"),
        ) {
          if (isImportingPdf) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              strokeWidth = 2.8.dp,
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
                  if (isImportingPdf) R.string.free_canvas_importing_pdf_label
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

        val dcfInteraction = remember { MutableInteractionSource() }
        val dcfTactile = rememberTactileMotion(dcfInteraction, pressedScale = 0.95f)
        Button(
          onClick = {
            if (!isImporting) {
              dcfTactile.triggerClickBounce()
              onImportDcf()
            }
          },
          enabled = !isImporting,
          interactionSource = dcfInteraction,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.buttonColors(
              disabledContainerColor = MaterialTheme.colorScheme.primary,
              disabledContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .graphicsLayer { alpha = if (isImportingPdf) 0.45f else 1f }
              .tactileScale(dcfTactile)
              .testTag("free_canvas_import_dcf_button"),
        ) {
          if (isImportingDcf) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              strokeWidth = 2.8.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.UploadFile,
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
                  if (isImportingDcf) R.string.free_canvas_importing_dcf_label
                  else R.string.free_canvas_import_dcf_title
                ),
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

        AnimatedVisibility(visible = isImporting) {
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
  onOpenAsViewOnly: (() -> Unit)? = null,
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
            fallbackTextFont = uiState.defaultTextFont,
            fallbackCustomFontId = uiState.defaultCustomFontId,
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

        if (slot?.isPdfDocument == true && onOpenAsViewOnly != null) {
          val viewOnlyInteraction = remember { MutableInteractionSource() }
          val viewOnlyTactile = rememberTactileMotion(viewOnlyInteraction, pressedScale = 0.95f)
          Button(
            onClick = {
              viewOnlyTactile.triggerClickBounce()
              onOpenAsViewOnly()
            },
            interactionSource = viewOnlyInteraction,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(viewOnlyTactile)
                .testTag("free_canvas_slot_action_open_view_only"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Visibility,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_open_view_only),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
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
  titleOverride: String? = null,
  subtitleOverride: String? = null,
  dialogTag: String = "free_canvas_delete_confirm_dialog",
  noButtonTag: String = "free_canvas_delete_no_button",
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
          .testTag(dialogTag),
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
            text = titleOverride ?: stringResource(R.string.free_canvas_delete_title, slotName),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = subtitleOverride ?: stringResource(R.string.free_canvas_delete_subtitle),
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
                .testTag(noButtonTag),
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
  isPdfSlot: Boolean = false,
  showPdfExport: Boolean = true,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onExportAsImage: () -> Unit,
  onExportAsPdf: () -> Unit = {},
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

        if (showPdfExport) {
          val pdfInteraction = remember { MutableInteractionSource() }
          val pdfTactile = rememberTactileMotion(pdfInteraction, pressedScale = 0.95f)
          FilledTonalButton(
            onClick = {
              pdfTactile.triggerClickBounce()
              onExportAsPdf()
            },
            interactionSource = pdfInteraction,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 50.dp)
                .tactileScale(pdfTactile)
                .testTag("free_canvas_export_as_pdf_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PictureAsPdf,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_export_as_pdf),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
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
internal fun FreeCanvasPdfExportConfirmDialog(
  slotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onConfirmExport: () -> Unit,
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
          .testTag("free_canvas_pdf_export_confirm_dialog"),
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
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_export_pdf_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = stringResource(R.string.free_canvas_export_pdf_confirm_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(cancelTactile)
                .testTag("free_canvas_pdf_export_confirm_cancel_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }

          val exportInteraction = remember { MutableInteractionSource() }
          val exportTactile = rememberTactileMotion(exportInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              exportTactile.triggerClickBounce()
              onConfirmExport()
            },
            interactionSource = exportInteraction,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .tactileScale(exportTactile)
                .testTag("free_canvas_pdf_export_confirm_export_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_action_export),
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
internal fun FreeCanvasExportShareDialog(
  fileName: String,
  destinationDisplay: String,
  isImage: Boolean = false,
  isPdf: Boolean = false,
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
                imageVector =
                  when {
                    isImage -> Icons.Rounded.Image
                    isPdf -> Icons.Rounded.PictureAsPdf
                    else -> Icons.Rounded.Description
                  },
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text =
              stringResource(
                when {
                  isImage -> R.string.free_canvas_share_image_title
                  isPdf -> R.string.free_canvas_share_pdf_title
                  else -> R.string.free_canvas_share_file_title
                }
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
              com.sc.ui.theme.wrapWithStrongBidiIsolate(fileName),
              com.sc.ui.theme.wrapWithStrongBidiIsolate(destinationDisplay),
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

@Composable
internal fun FreeCanvasResetConfirmDialog(
  hasActiveSaveSlot: Boolean,
  activeSlotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onConfirmResetUnsaved: () -> Unit,
  onSaveChangesAndReset: () -> Unit,
  onDiscardChangesAndReset: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState =
    rememberSwipeDownDismissState(resetKey = hasActiveSaveSlot, onDismiss = onDismiss)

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
          .testTag("free_canvas_reset_confirm_dialog"),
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
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_reset_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text =
            if (hasActiveSaveSlot) {
              stringResource(R.string.free_canvas_reset_active_body, activeSlotName)
            } else {
              stringResource(R.string.free_canvas_reset_unsaved_body)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!hasActiveSaveSlot) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val noInteraction = remember { MutableInteractionSource() }
            val noTactile = rememberTactileMotion(noInteraction, pressedScale = 0.94f)
            OutlinedButton(
              onClick = {
                noTactile.triggerClickBounce()
                onDismiss()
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
                  .testTag("free_canvas_reset_no_button"),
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
                onConfirmResetUnsaved()
              },
              interactionSource = yesInteraction,
              shape = CircleShape,
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .tactileScale(yesTactile)
                  .testTag("free_canvas_reset_yes_button"),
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
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val saveInteraction = remember { MutableInteractionSource() }
            val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.96f)
            Button(
              onClick = {
                saveTactile.triggerClickBounce()
                onSaveChangesAndReset()
              },
              interactionSource = saveInteraction,
              shape = CircleShape,
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .tactileScale(saveTactile)
                  .testTag("free_canvas_reset_save_changes_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.free_canvas_reset_save_changes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }

            val discardInteraction = remember { MutableInteractionSource() }
            val discardTactile = rememberTactileMotion(discardInteraction, pressedScale = 0.96f)
            FilledTonalButton(
              onClick = {
                discardTactile.triggerClickBounce()
                onDiscardChangesAndReset()
              },
              interactionSource = discardInteraction,
              shape = CircleShape,
              colors =
                ButtonDefaults.filledTonalButtonColors(
                  containerColor = mutedDeleteBg,
                  contentColor = mutedDeleteContent,
                ),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .tactileScale(discardTactile)
                  .testTag("free_canvas_reset_discard_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              SingleLineAutoSizeText(
                text = stringResource(R.string.free_canvas_reset_discard_changes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }

            val cancelInteraction = remember { MutableInteractionSource() }
            val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.96f)
            TextButton(
              onClick = {
                cancelTactile.triggerClickBounce()
                onDismiss()
              },
              interactionSource = cancelInteraction,
              shape = CircleShape,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .tactileScale(cancelTactile)
                  .testTag("free_canvas_reset_cancel_button"),
            ) {
              SingleLineAutoSizeText(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasCloseUnsavedDialog(
  hasActiveSaveSlot: Boolean,
  activeSlotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  scrollOffsetProvider: (() -> Int)? = null,
  onDismiss: () -> Unit,
  onSaveAndClose: () -> Unit,
  onDiscardAndClose: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState =
    rememberSwipeDownDismissState(resetKey = hasActiveSaveSlot, onDismiss = onDismiss)

  LaunchedEffect(blurEnabled, backdrop) {
    if (blurEnabled) {
      withFrameNanos { backdrop.invalidate() }
      withFrameNanos { backdrop.invalidateConsumers() }
    }
  }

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
          .testTag("free_canvas_close_confirm_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            scrollOffsetProvider = scrollOffsetProvider,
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
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_close_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text =
            if (hasActiveSaveSlot) {
              stringResource(R.string.free_canvas_close_confirm_active_body, activeSlotName)
            } else {
              stringResource(R.string.free_canvas_close_confirm_unsaved_body)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val saveInteraction = remember { MutableInteractionSource() }
          val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.96f)
          Button(
            onClick = {
              saveTactile.triggerClickBounce()
              onSaveAndClose()
            },
            interactionSource = saveInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(saveTactile)
                .testTag("free_canvas_close_save_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Save,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_close_save_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          val discardInteraction = remember { MutableInteractionSource() }
          val discardTactile = rememberTactileMotion(discardInteraction, pressedScale = 0.96f)
          FilledTonalButton(
            onClick = {
              discardTactile.triggerClickBounce()
              onDiscardAndClose()
            },
            interactionSource = discardInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor = mutedDeleteBg,
                contentColor = mutedDeleteContent,
              ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(discardTactile)
                .testTag("free_canvas_close_discard_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_close_discard_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }

          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.96f)
          TextButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
            shape = CircleShape,
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(cancelTactile)
                .testTag("free_canvas_close_cancel_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasLoadUnsavedDialog(
  hasActiveSaveSlot: Boolean,
  activeSlotName: String,
  targetSlotName: String,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onSaveAndLoad: () -> Unit,
  onDiscardAndLoad: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState =
    rememberSwipeDownDismissState(resetKey = targetSlotName, onDismiss = onDismiss)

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
          .testTag("free_canvas_load_confirm_dialog"),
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
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.FileOpen,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.free_canvas_close_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text =
            if (hasActiveSaveSlot) {
              stringResource(
                R.string.free_canvas_load_confirm_active_body,
                activeSlotName,
                targetSlotName,
              )
            } else {
              stringResource(R.string.free_canvas_load_confirm_unsaved_body, targetSlotName)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val saveInteraction = remember { MutableInteractionSource() }
          val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.96f)
          Button(
            onClick = {
              saveTactile.triggerClickBounce()
              onSaveAndLoad()
            },
            interactionSource = saveInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(saveTactile)
                .testTag("free_canvas_load_save_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Save,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_load_save_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          val discardInteraction = remember { MutableInteractionSource() }
          val discardTactile = rememberTactileMotion(discardInteraction, pressedScale = 0.96f)
          FilledTonalButton(
            onClick = {
              discardTactile.triggerClickBounce()
              onDiscardAndLoad()
            },
            interactionSource = discardInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor = mutedDeleteBg,
                contentColor = mutedDeleteContent,
              ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(discardTactile)
                .testTag("free_canvas_load_discard_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_load_discard_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }

          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.96f)
          TextButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
            shape = CircleShape,
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .tactileScale(cancelTactile)
                .testTag("free_canvas_load_cancel_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun FreeCanvasDeleteFontConfirmDialog(
  font: ImportedFontFamily,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = font.id, onDismiss = onDismiss)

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
          .testTag("settings_delete_font_dialog"),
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
            text = stringResource(R.string.settings_delete_font_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = stringResource(R.string.settings_delete_font_message, font.displayName),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("settings_delete_font_message"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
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
                .tactileScale(cancelTactile)
                .testTag("settings_delete_font_cancel_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          val confirmInteraction = remember { MutableInteractionSource() }
          val confirmTactile = rememberTactileMotion(confirmInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              confirmTactile.triggerClickBounce()
              onConfirmDelete()
            },
            interactionSource = confirmInteraction,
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
                .tactileScale(confirmTactile)
                .testTag("settings_delete_font_confirm_button"),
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
internal fun FreeCanvasRemovePageConfirmDialog(
  pageNumber: Int,
  isPdfCanvas: Boolean,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = pageNumber, onDismiss = onDismiss)

  LaunchedEffect(blurEnabled, pageNumber) {
    if (blurEnabled) {
      withFrameNanos { backdrop.invalidateConsumers() }
    }
  }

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
            if (dy > 0.01f) {
              translationY = dy
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("remove_page_confirm_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            alwaysLive = false,
            scrollOffsetProvider = { (swipeState.offsetPx * 10f).toInt() },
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
            text = stringResource(R.string.quick_actions_remove_page_dialog_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text =
            stringResource(
              if (isPdfCanvas) R.string.quick_actions_remove_page_dialog_message_pdf
              else R.string.quick_actions_remove_page_dialog_message,
              pageNumber,
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("remove_page_confirm_message"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val cancelInteraction = remember { MutableInteractionSource() }
          val cancelTactile = rememberTactileMotion(cancelInteraction, pressedScale = 0.94f)
          OutlinedButton(
            onClick = {
              cancelTactile.triggerClickBounce()
              onDismiss()
            },
            interactionSource = cancelInteraction,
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
                .tactileScale(cancelTactile)
                .testTag("remove_page_cancel_button"),
          ) {
            SingleLineAutoSizeText(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          val confirmInteraction = remember { MutableInteractionSource() }
          val confirmTactile = rememberTactileMotion(confirmInteraction, pressedScale = 0.94f)
          Button(
            onClick = {
              confirmTactile.triggerClickBounce()
              onConfirmDelete()
            },
            interactionSource = confirmInteraction,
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
                .tactileScale(confirmTactile)
                .testTag("remove_page_confirm_delete_button"),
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
internal fun ExternalPdfChoiceModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  pdfFileSummary: String,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onChooseView: () -> Unit,
  onChooseEdit: () -> Unit,
) {
  val blurEnabled = !disableBlur && screenBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)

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
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f)
    ) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) screenBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = StickyBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFrac)
      val scrimAlpha = (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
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
          animationSpec = tween(190, easing = StickyBarAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val dialogShape = RoundedCornerShape(28.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )
      val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.75f
        )

      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
              .fillMaxWidth()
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
              .testTag("external_pdf_choice_dialog"),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                scrollOffsetProvider = {
                  (swipeState.offsetPx * 10f).toInt() + (backProgress.value * 1000f).toInt()
                },
              )
                .background(popupTint)
                .swipeDownDismissHandle(swipeState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PopupDragHandleBar(verticalPadding = 0.dp)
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
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = stringResource(R.string.external_pdf_choice_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (pdfFileSummary.isNotBlank()) {
                  Text(
                    text = pdfFileSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val viewInteraction = remember { MutableInteractionSource() }
              val viewTactile = rememberTactileMotion(viewInteraction, pressedScale = 0.96f)
              Button(
                onClick = {
                  viewTactile.triggerClickBounce()
                  onChooseView()
                },
                interactionSource = viewInteraction,
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(viewTactile)
                    .testTag("external_pdf_view_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Visibility,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.external_pdf_action_view),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }

              val editInteraction = remember { MutableInteractionSource() }
              val editTactile = rememberTactileMotion(editInteraction, pressedScale = 0.96f)
              FilledTonalButton(
                onClick = {
                  editTactile.triggerClickBounce()
                  onChooseEdit()
                },
                interactionSource = editInteraction,
                shape = RoundedCornerShape(18.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(editTactile)
                    .testTag("external_pdf_edit_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.external_pdf_action_edit),
                  style = MaterialTheme.typography.titleSmall,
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

@Composable
internal fun ExternalXmlRestoreModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  fileName: String,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmRestore: () -> Unit,
) {
  ExternalSlideUpConfirmModal(
    visible = visible,
    visibleState = visibleState,
    dialogTestTag = "external_xml_restore_dialog",
    icon = Icons.Rounded.RestartAlt,
    title = stringResource(R.string.external_xml_restore_title),
    subtitle = stringResource(R.string.external_xml_restore_subtitle, fileName),
    confirmLabel = stringResource(R.string.external_xml_action_restore),
    confirmTestTag = "external_xml_restore_confirm_button",
    cancelTestTag = "external_xml_restore_cancel_button",
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    onDismiss = onDismiss,
    onConfirm = onConfirmRestore,
  )
}

@Composable
internal fun ExternalDcfImportModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  fileSummary: String,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmImport: () -> Unit,
) {
  ExternalSlideUpConfirmModal(
    visible = visible,
    visibleState = visibleState,
    dialogTestTag = "external_dcf_import_dialog",
    icon = Icons.Rounded.FileOpen,
    title = stringResource(R.string.external_dcf_import_title),
    subtitle = stringResource(R.string.external_dcf_import_subtitle, fileSummary),
    confirmLabel = stringResource(R.string.external_dcf_action_import),
    confirmTestTag = "external_dcf_import_confirm_button",
    cancelTestTag = "external_dcf_import_cancel_button",
    disableBlur = disableBlur,
    screenBackdrop = screenBackdrop,
    onDismiss = onDismiss,
    onConfirm = onConfirmImport,
  )
}

@Composable
private fun ExternalSlideUpConfirmModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  dialogTestTag: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  confirmLabel: String,
  confirmTestTag: String,
  cancelTestTag: String,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val blurEnabled = !disableBlur && screenBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)

  LaunchedEffect(visible) { if (visible) backProgress.snapTo(0f) }
  LaunchedEffect(modalShowing) { if (!modalShowing) backProgress.snapTo(0f) }
  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f)
    ) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) screenBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = StickyBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFrac)
      val scrimAlpha = (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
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
          animationSpec = tween(190, easing = StickyBarAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val dialogShape = RoundedCornerShape(28.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )
      val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.75f
        )

      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
              .fillMaxWidth()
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
              .testTag(dialogTestTag),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                scrollOffsetProvider = {
                  (swipeState.offsetPx * 10f).toInt() + (backProgress.value * 1000f).toInt()
                },
              )
                .background(popupTint)
                .swipeDownDismissHandle(swipeState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PopupDragHandleBar(verticalPadding = 0.dp)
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
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(cancelTestTag),
              ) {
                SingleLineAutoSizeText(
                  text = stringResource(R.string.action_cancel),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Medium,
                )
              }
              Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(confirmTestTag),
              ) {
                SingleLineAutoSizeText(
                  text = confirmLabel,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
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
internal fun ExternalImageChoiceModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  fileSummary: String,
  disableBlur: Boolean,
  screenBackdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onCreateInfiniteCanvas: () -> Unit,
  onCreatePagedCanvas: () -> Unit,
) {
  val blurEnabled = !disableBlur && screenBackdrop != null
  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val coroutineScope = rememberCoroutineScope()
  val backProgress = remember { Animatable(0f) }
  val swipeState = rememberSwipeDownDismissState(resetKey = visible, onDismiss = onDismiss)

  LaunchedEffect(visible) { if (visible) backProgress.snapTo(0f) }
  LaunchedEffect(modalShowing) { if (!modalShowing) backProgress.snapTo(0f) }
  LaunchedEffect(
    blurEnabled,
    modalShowing,
    modalTransitioning,
    backProgress.isRunning,
    swipeState.isDragging,
    swipeState.offsetPx > 0.5f,
  ) {
    if (
      blurEnabled &&
        modalShowing &&
        (modalTransitioning ||
          backProgress.isRunning ||
          swipeState.isDragging ||
          swipeState.offsetPx > 0.5f)
    ) {
      while (true) {
        withFrameNanos { screenBackdrop.invalidateConsumers() }
      }
    }
  }

  if (LocalOnBackPressedDispatcherOwner.current != null) {
    PredictiveBackHandler(enabled = visible) { progress ->
      try {
        progress.collect { backEvent ->
          backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
          if (blurEnabled) screenBackdrop.invalidateConsumers()
        }
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 115, easing = StickyBarAccelerateEasing),
          )
        }
        onDismiss()
      } catch (e: CancellationException) {
        coroutineScope.launch {
          backProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 160, easing = StickyBarDecelerateEasing),
          )
        }
        throw e
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)),
      exit = fadeOut(tween(130, easing = FastOutSlowInEasing)),
    ) {
      val swipeFrac = (swipeState.offsetPx / (swipeState.dismissThresholdPx * 2f)).coerceIn(0f, 1f)
      val dismissFrac = maxOf(backProgress.value, swipeFrac)
      val scrimAlpha = (0.42f * (1f - 0.72f * dismissFrac)).coerceIn(0f, 0.42f)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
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
          animationSpec = tween(190, easing = StickyBarAccelerateEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      val dialogShape = RoundedCornerShape(28.dp)
      val popupTint =
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
        )
      val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(
          alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.75f
        )

      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
              .fillMaxWidth()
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
              .testTag("external_image_choice_dialog"),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = screenBackdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                scrollOffsetProvider = {
                  (swipeState.offsetPx * 10f).toInt() + (backProgress.value * 1000f).toInt()
                },
              )
                .background(popupTint)
                .swipeDownDismissHandle(swipeState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PopupDragHandleBar(verticalPadding = 0.dp)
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
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = stringResource(R.string.external_image_choice_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.external_image_choice_subtitle, fileSummary),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val infiniteInteraction = remember { MutableInteractionSource() }
              val infiniteTactile = rememberTactileMotion(infiniteInteraction, pressedScale = 0.96f)
              Button(
                onClick = {
                  infiniteTactile.triggerClickBounce()
                  onCreateInfiniteCanvas()
                },
                interactionSource = infiniteInteraction,
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(infiniteTactile)
                    .testTag("external_image_infinite_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AllInclusive,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.external_image_action_infinite),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }

              val pagedInteraction = remember { MutableInteractionSource() }
              val pagedTactile = rememberTactileMotion(pagedInteraction, pressedScale = 0.96f)
              FilledTonalButton(
                onClick = {
                  pagedTactile.triggerClickBounce()
                  onCreatePagedCanvas()
                },
                interactionSource = pagedInteraction,
                shape = RoundedCornerShape(18.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactileScale(pagedTactile)
                    .testTag("external_image_paged_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoStories,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.external_image_action_paged),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }

              OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("external_image_cancel_button"),
              ) {
                SingleLineAutoSizeText(
                  text = stringResource(R.string.action_cancel),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Medium,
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
internal fun FreeCanvasExportProgressToast(
  progress: Float?,
  modifier: Modifier = Modifier,
) {
  val exportingToastText = stringResource(R.string.free_canvas_exporting_toast)
  AnimatedVisibility(
    visible = progress != null,
    enter =
      fadeIn(tween(150, easing = FastOutSlowInEasing)) +
        androidx.compose.animation.scaleIn(
          initialScale = 0.92f,
          animationSpec = tween(150, easing = FastOutSlowInEasing),
        ),
    exit =
      fadeOut(tween(130, easing = FastOutSlowInEasing)) +
        androidx.compose.animation.scaleOut(
          targetScale = 0.92f,
          animationSpec = tween(130, easing = FastOutSlowInEasing),
        ),
    modifier = modifier,
  ) {
    val progVal = (progress ?: 0f).coerceIn(0f, 1f)
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      contentColor = MaterialTheme.colorScheme.onSurface,
      shadowElevation = 6.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier.widthIn(min = 180.dp, max = 250.dp).testTag("free_canvas_exporting_toast"),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Rounded.Download,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = exportingToastText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
        LinearProgressIndicator(
          progress = { progVal },
          modifier = Modifier.fillMaxWidth().heightIn(min = 4.dp),
        )
      }
    }
  }
}

