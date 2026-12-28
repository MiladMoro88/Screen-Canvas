package com.sc.ui

import android.content.ClipData
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.LocalBackdropScrimAlpha
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.liveBackdropBlur
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.min

enum class AppDropFileKind {
  PDF,
  DCF,
  IMAGE,
  SETTINGS_XML,
  FONT,
  UNSUPPORTED,
}

data class ParsedDropItem(
  val uri: Uri,
  val displayName: String,
  val mimeType: String?,
  val sizeBytes: Long?,
  val kind: AppDropFileKind,
)

data class ParsedDropBatch(
  val items: List<ParsedDropItem>,
  val dropPositionInRoot: Offset? = null,
  val droppedOnEditableFreeCanvas: Boolean = false,
) {
  val pdfItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.PDF }
  val dcfItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.DCF }
  val imageItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.IMAGE }
  val settingsXmlItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.SETTINGS_XML }
  val fontItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.FONT }
  val unsupportedItems: List<ParsedDropItem> get() = items.filter { it.kind == AppDropFileKind.UNSUPPORTED }
  val supportedItems: List<ParsedDropItem> get() = items.filter { it.kind != AppDropFileKind.UNSUPPORTED }
}

/**
 * Classifies and parses files received via Android drag-and-drop (`ClipData`) across MIME type,
 * file extension, and magic-byte header inspection.
 */
object AppDropParser {

  private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
  private val fontExtensions = setOf("ttf", "otf", "ttc", "woff", "woff2")

  fun classifyByMetadataAndMagic(
    displayName: String?,
    mimeType: String?,
    headerBytes: ByteArray = ByteArray(0),
    zipEntryNames: Set<String> = emptySet(),
  ): AppDropFileKind {
    val ext = displayName?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase(Locale.ROOT).orEmpty()
    val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()

    // 1. DCF canvas packages (extension or ZIP containing Screen Canvas XML/JSON)
    if (ext == "dcf") return AppDropFileKind.DCF
    if (zipEntryNames.isNotEmpty()) {
      val lowerEntries = zipEntryNames.map { it.lowercase(Locale.ROOT) }.toSet()
      if (
        lowerEntries.any {
          it == "metadata.xml" ||
            it.endsWith("/metadata.xml") ||
            it == "modifications.xml" ||
            it.endsWith("/modifications.xml") ||
            it == "content.json"
        }
      ) {
        return AppDropFileKind.DCF
      }
    }

    // 2. PDF documents
    if (mime == "application/pdf" || ext == "pdf") return AppDropFileKind.PDF
    if (
      headerBytes.size >= 4 &&
        headerBytes[0] == '%'.code.toByte() &&
        headerBytes[1] == 'P'.code.toByte() &&
        headerBytes[2] == 'D'.code.toByte() &&
        headerBytes[3] == 'F'.code.toByte()
    ) {
      return AppDropFileKind.PDF
    }

    // 3. Images
    if (mime.startsWith("image/") || ext in imageExtensions) return AppDropFileKind.IMAGE
    if (isImageMagic(headerBytes)) return AppDropFileKind.IMAGE

    // 4. Settings XML
    if (ext == "xml" || mime == "text/xml" || mime == "application/xml") {
      val preview = runCatching { headerBytes.toString(Charsets.UTF_8) }.getOrDefault("")
      if (
        preview.contains("<ScreenCanvasSettings", ignoreCase = true) ||
          preview.contains("<screen_canvas", ignoreCase = true) ||
          preview.contains("<settings", ignoreCase = true) ||
          preview.contains("<?xml", ignoreCase = true) ||
          ext == "xml"
      ) {
        return AppDropFileKind.SETTINGS_XML
      }
    }

    // 5. Custom Fonts
    if (ext in fontExtensions || mime.startsWith("font/") || mime == "application/x-font-ttf" || mime == "application/vnd.ms-opentype") {
      return AppDropFileKind.FONT
    }
    if (isFontMagic(headerBytes)) return AppDropFileKind.FONT

    return AppDropFileKind.UNSUPPORTED
  }

  private fun isImageMagic(bytes: ByteArray): Boolean {
    if (bytes.size >= 8) {
      // PNG
      if (
        bytes[0] == 0x89.toByte() &&
          bytes[1] == 0x50.toByte() &&
          bytes[2] == 0x4E.toByte() &&
          bytes[3] == 0x47.toByte()
      ) {
        return true
      }
      // GIF
      if (bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte()) {
        return true
      }
    }
    if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
      return true
    }
    if (
      bytes.size >= 12 &&
        bytes[0] == 'R'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == 'F'.code.toByte() &&
        bytes[8] == 'W'.code.toByte() &&
        bytes[9] == 'E'.code.toByte() &&
        bytes[10] == 'B'.code.toByte() &&
        bytes[11] == 'P'.code.toByte()
    ) {
      return true
    }
    if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
      return true
    }
    return false
  }

  private fun isFontMagic(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    // TrueType 00 01 00 00
    if (bytes[0] == 0x00.toByte() && bytes[1] == 0x01.toByte() && bytes[2] == 0x00.toByte() && bytes[3] == 0x00.toByte()) {
      return true
    }
    val tag = String(bytes, 0, 4, Charsets.ISO_8859_1)
    return tag == "OTTO" || tag == "true" || tag == "ttcf" || tag == "wOFF" || tag == "wOF2"
  }

  private fun isZipMagic(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
      bytes[0] == 'P'.code.toByte() &&
      bytes[1] == 'K'.code.toByte() &&
      (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

  fun parseClipData(
    context: Context,
    clipData: ClipData?,
    dropPositionInRoot: Offset?,
    droppedOnEditableFreeCanvas: Boolean,
  ): ParsedDropBatch {
    if (clipData == null || clipData.itemCount <= 0) {
      return ParsedDropBatch(emptyList(), dropPositionInRoot, droppedOnEditableFreeCanvas)
    }
    val seen = HashSet<String>()
    val parsed = ArrayList<ParsedDropItem>(clipData.itemCount)
    val fallbackMime =
      if (clipData.description?.mimeTypeCount == 1) clipData.description.getMimeType(0) else null
    for (i in 0 until clipData.itemCount) {
      val uri = clipData.getItemAt(i)?.uri ?: continue
      val key = uri.toString()
      if (!seen.add(key)) continue
      parsed.add(parseSingleUri(context, uri, fallbackMime))
    }
    return ParsedDropBatch(
      items = parsed,
      dropPositionInRoot = dropPositionInRoot,
      droppedOnEditableFreeCanvas = droppedOnEditableFreeCanvas,
    )
  }

  private fun parseSingleUri(
    context: Context,
    uri: Uri,
    fallbackMime: String?,
  ): ParsedDropItem {
    val resolver = context.contentResolver
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
              displayName = cursor.getString(nameIdx)
            }
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
              val s = cursor.getLong(sizeIdx)
              if (s >= 0L) sizeBytes = s
            }
          }
        }
    }
    val safeName =
      displayName?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: context.getString(R.string.drag_drop_unknown_file)
    val mimeType = runCatching { resolver.getType(uri) }.getOrNull() ?: fallbackMime

    val header =
      runCatching {
        resolver.openInputStream(uri)?.use { stream ->
          val buf = ByteArray(256)
          val read = stream.read(buf)
          if (read > 0) buf.copyOf(read) else ByteArray(0)
        }
      }.getOrNull() ?: ByteArray(0)

    val zipEntries =
      if (isZipMagic(header)) {
        runCatching {
          resolver.openInputStream(uri)?.use { stream ->
            val names = HashSet<String>()
            ZipInputStream(stream).use { zis ->
              var count = 0
              var entry = zis.nextEntry
              while (entry != null && count < 48) {
                names.add(entry.name)
                count++
                entry = zis.nextEntry
              }
            }
            names
          }
        }.getOrNull().orEmpty()
      } else {
        emptySet()
      }

    // Fallback check when bytes were buffered directly in unit tests
    val finalZipEntries =
      if (zipEntries.isEmpty() && isZipMagic(header)) {
        runCatching {
          val names = HashSet<String>()
          ZipInputStream(ByteArrayInputStream(header)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
              names.add(entry.name)
              entry = zis.nextEntry
            }
          }
          names
        }.getOrNull().orEmpty()
      } else {
        zipEntries
      }

    val kind =
      classifyByMetadataAndMagic(
        displayName = safeName,
        mimeType = mimeType,
        headerBytes = header,
        zipEntryNames = finalZipEntries,
      )

    return ParsedDropItem(
      uri = uri,
      displayName = safeName,
      mimeType = mimeType,
      sizeBytes = sizeBytes,
      kind = kind,
    )
  }

  fun formatFileSize(bytes: Long?): String? {
    if (bytes == null || bytes < 0L) return null
    return when {
      bytes < 1024L -> "$bytes B"
      bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
      else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
  }
}

@Composable
internal fun AppDragDropHoverOverlay(
  visible: Boolean,
  isOverEditableFreeCanvas: Boolean,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val blurEnabled = !disableBlur && backdrop != null
  val pillBg =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.96f
    )

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
    exit = fadeOut(tween(140, easing = FastOutSlowInEasing)),
    modifier = modifier.fillMaxSize().zIndex(45f),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize()
          .background(primary.copy(alpha = 0.08f))
          .testTag("app_drag_drop_hover_overlay"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        val strokePx = 3.dp.toPx()
        val dashOn = 12.dp.toPx()
        val dashOff = 8.dp.toPx()
        val cornerPx = min(28.dp.toPx(), min(size.width, size.height) * 0.08f)
        drawRoundRect(
          color = primary.copy(alpha = 0.85f),
          topLeft = Offset.Zero,
          size = Size(size.width, size.height),
          cornerRadius = CornerRadius(cornerPx, cornerPx),
          style =
            Stroke(
              width = strokePx,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
            ),
        )
      }

      val hoverShape = RoundedCornerShape(28.dp)
      Surface(
        shape = hoverShape,
        color = Color.Transparent,
        border = BorderStroke(1.25.dp, primary.copy(alpha = 0.45f)),
        shadowElevation = if (blurEnabled) 0.dp else 10.dp,
        tonalElevation = if (blurEnabled) 0.dp else 8.dp,
        modifier =
          Modifier.widthIn(max = 360.dp)
            .padding(horizontal = 24.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.then(
              if (blurEnabled) {
                Modifier.liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = true,
                  shape = hoverShape,
                  alwaysLive = false,
                )
              } else {
                Modifier
              }
            )
              .background(pillBg)
              .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoveToInbox,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(30.dp),
            )
          }
          Spacer(Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.drag_drop_hover_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text =
              stringResource(
                if (isOverEditableFreeCanvas) R.string.drag_drop_hover_subtitle_canvas
                else R.string.drag_drop_hover_subtitle_app
              ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
internal fun AppDragDropPopupModal(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  batch: ParsedDropBatch?,
  isProcessing: Boolean,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onDismiss: () -> Unit,
  onConfirmImport: (ParsedDropBatch) -> Unit,
) {
  BackHandler(enabled = visible && !isProcessing) { onDismiss() }

  val activeBatch = batch ?: return
  val blurEnabled = !disableBlur && backdrop != null
  val surfaceColor =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val supportedCount = activeBatch.supportedItems.size
  val hasOnlyUnsupported = supportedCount == 0
  val hasImages = activeBatch.imageItems.isNotEmpty()
  val imagesNeedCanvasOpen = hasImages && !activeBatch.droppedOnEditableFreeCanvas

  val primaryLabel =
    when {
      hasOnlyUnsupported -> stringResource(R.string.drag_drop_action_dismiss)
      supportedCount == 1 && activeBatch.imageItems.size == 1 ->
        stringResource(
          if (imagesNeedCanvasOpen) R.string.drag_drop_action_open_canvas_insert
          else R.string.drag_drop_action_insert_image
        )
      supportedCount == 1 -> stringResource(R.string.drag_drop_action_import)
      else -> stringResource(R.string.drag_drop_action_import_all, supportedCount)
    }

  val modalShowing = visibleState.currentState || visibleState.targetState
  val modalTransitioning = visibleState.currentState != visibleState.targetState
  val listScrollState = rememberScrollState()

  LaunchedEffect(blurEnabled, modalShowing, modalTransitioning, listScrollState.isScrollInProgress) {
    if (blurEnabled && modalShowing) {
      withFrameNanos { backdrop.invalidateConsumers() }
      if (modalTransitioning || listScrollState.isScrollInProgress) {
        while (true) {
          withFrameNanos { backdrop.invalidateConsumers() }
        }
      }
    }
  }

  val popupScrimAlpha = 0.42f
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxSize().zIndex(50f),
  ) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
      exit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = popupScrimAlpha))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              enabled = !isProcessing,
              onClick = onDismiss,
            )
      )
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        fadeIn(tween(180, easing = FastOutSlowInEasing)) +
          scaleIn(
            initialScale = 0.92f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
          ),
      exit =
        fadeOut(tween(150, easing = FastOutSlowInEasing)) +
          scaleOut(targetScale = 0.94f, animationSpec = tween(150, easing = FastOutSlowInEasing)),
    ) {
      val shape = RoundedCornerShape(28.dp)
      CompositionLocalProvider(LocalBackdropScrimAlpha provides if (blurEnabled) popupScrimAlpha else 0f) {
        Surface(
          shape = shape,
          color = Color.Transparent,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 420.dp)
              .padding(horizontal = 20.dp, vertical = 24.dp)
              .testTag("app_drag_drop_popup_modal"),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (blurEnabled) {
                    Modifier.liveBackdropBlur(
                      backdrop = backdrop,
                      enabled = true,
                      shape = shape,
                      alwaysLive = false,
                      scrollOffsetProvider = { listScrollState.value },
                    )
                  } else {
                    Modifier
                  }
                )
                .background(surfaceColor)
                .padding(20.dp),
          ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoveToInbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.drag_drop_popup_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (activeBatch.items.size == 1) {
                    stringResource(R.string.drag_drop_popup_subtitle_single)
                  } else {
                    stringResource(R.string.drag_drop_popup_subtitle_multi, activeBatch.items.size)
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onDismiss,
              enabled = !isProcessing,
              modifier = Modifier.testTag("app_drag_drop_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.drag_drop_action_dismiss),
              )
            }
          }

          Spacer(Modifier.height(14.dp))

          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 280.dp)
                .verticalScroll(listScrollState),
          ) {
            activeBatch.items.forEach { item ->
              DropParsedItemRow(item = item)
            }
          }

          if (imagesNeedCanvasOpen) {
            Spacer(Modifier.height(10.dp))
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(R.string.drag_drop_image_outside_canvas_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              )
            }
          } else if (hasOnlyUnsupported) {
            Spacer(Modifier.height(10.dp))
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(R.string.drag_drop_no_supported_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              )
            }
          }

          Spacer(Modifier.height(18.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (!hasOnlyUnsupported) {
              TextButton(
                onClick = onDismiss,
                enabled = !isProcessing,
                modifier = Modifier.testTag("app_drag_drop_cancel_button"),
              ) {
                Text(stringResource(R.string.drag_drop_action_dismiss))
              }
            }
            if (hasOnlyUnsupported) {
              OutlinedButton(
                onClick = onDismiss,
                enabled = !isProcessing,
                modifier = Modifier.testTag("app_drag_drop_dismiss_button"),
              ) {
                Text(primaryLabel)
              }
            } else {
              Button(
                onClick = { onConfirmImport(activeBatch) },
                enabled = !isProcessing,
                modifier = Modifier.testTag("app_drag_drop_import_button"),
              ) {
                if (isProcessing) {
                  CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(Modifier.width(8.dp))
                }
                Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          }
        }
      }
    }
  }
}

@Composable
private fun DropParsedItemRow(item: ParsedDropItem) {
  val (icon, typeLabel, tint, badgeBg) = resolveDropVisuals(item.kind)
  val sizeText = remember(item.sizeBytes) { AppDropParser.formatFileSize(item.sizeBytes) }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(badgeBg),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = typeLabel,
          tint = tint,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = typeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = tint,
          )
          if (sizeText != null) {
            Text(
              text = "• $sizeText",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

private data class DropItemVisuals(
  val icon: ImageVector,
  val label: String,
  val tint: Color,
  val badgeBg: Color,
)

@Composable
private fun resolveDropVisuals(kind: AppDropFileKind): DropItemVisuals {
  val cs = MaterialTheme.colorScheme
  return when (kind) {
    AppDropFileKind.PDF ->
      DropItemVisuals(
        icon = Icons.Rounded.PictureAsPdf,
        label = stringResource(R.string.drag_drop_kind_pdf),
        tint = cs.error,
        badgeBg = cs.errorContainer.copy(alpha = 0.72f),
      )
    AppDropFileKind.DCF ->
      DropItemVisuals(
        icon = Icons.Rounded.Layers,
        label = stringResource(R.string.drag_drop_kind_dcf),
        tint = cs.primary,
        badgeBg = cs.primaryContainer.copy(alpha = 0.78f),
      )
    AppDropFileKind.IMAGE ->
      DropItemVisuals(
        icon = Icons.Rounded.Image,
        label = stringResource(R.string.drag_drop_kind_image),
        tint = cs.tertiary,
        badgeBg = cs.tertiaryContainer.copy(alpha = 0.78f),
      )
    AppDropFileKind.SETTINGS_XML ->
      DropItemVisuals(
        icon = Icons.Rounded.SettingsApplications,
        label = stringResource(R.string.drag_drop_kind_settings_xml),
        tint = cs.secondary,
        badgeBg = cs.secondaryContainer.copy(alpha = 0.78f),
      )
    AppDropFileKind.FONT ->
      DropItemVisuals(
        icon = Icons.Rounded.FontDownload,
        label = stringResource(R.string.drag_drop_kind_font),
        tint = cs.primary,
        badgeBg = cs.primaryContainer.copy(alpha = 0.6f),
      )
    AppDropFileKind.UNSUPPORTED ->
      DropItemVisuals(
        icon = Icons.Rounded.WarningAmber,
        label = stringResource(R.string.drag_drop_kind_unsupported),
        tint = cs.onSurfaceVariant,
        badgeBg = cs.surfaceContainerHighest,
      )
  }
}
