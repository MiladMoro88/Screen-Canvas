package com.sc.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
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

internal tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

/**
 * Classifies and parses files received via Android drag-and-drop (`ClipData`) across MIME type,
 * file extension, MediaStore/Openable metadata, ZIP entries, and magic-byte header inspection.
 */
object AppDropParser {

  private const val HEADER_SNIFF_BYTES = 8192
  private const val MAX_ZIP_ENTRIES_SCAN = 128
  private const val DROP_CACHE_DIR = "dropped_imports"

  private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
  private val fontExtensions = setOf("ttf", "otf", "ttc", "woff", "woff2")
  private val genericMimeTypes = setOf("*/*", "application/octet-stream", "binary/octet-stream")
  private val digitsOnlyRegex = Regex("^\\d+$")

  fun clearCachedDropFiles(context: Context) {
    runCatching {
      val dir = File(context.cacheDir, DROP_CACHE_DIR)
      if (dir.exists()) dir.deleteRecursively()
    }
  }

  private fun isGenericMime(mime: String?): Boolean {
    val clean = mime?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return clean.isEmpty() || clean in genericMimeTypes
  }

  private fun isBareProviderId(name: String?): Boolean {
    val clean = name?.trim().orEmpty()
    if (clean.isEmpty()) return true
    if (digitsOnlyRegex.matches(clean)) return true
    val ext = clean.substringAfterLast('.', missingDelimiterValue = "")
    return clean.contains(':') && (ext.isEmpty() || ext.length > 6 || !ext.all { it.isLetterOrDigit() })
  }

  private fun hasKnownExtension(name: String): Boolean {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot >= name.lastIndex) return false
    val ext = name.substring(dot + 1).lowercase(Locale.ROOT)
    return ext.length in 1..6 && ext.all { it.isLetterOrDigit() }
  }

  private fun stripUtf8Bom(raw: String): String =
    if (raw.startsWith('\uFEFF')) raw.substring(1) else raw

  private fun looksLikeSettingsXml(headerBytes: ByteArray): Boolean {
    if (headerBytes.isEmpty()) return false
    val preview = stripUtf8Bom(runCatching { headerBytes.toString(Charsets.UTF_8) }.getOrDefault("")).trimStart()
    return preview.contains("<screenCanvasSettings", ignoreCase = true) ||
      preview.contains("<screen_canvas", ignoreCase = true) ||
      (preview.startsWith("<?xml", ignoreCase = true) &&
        (preview.contains("<screenCanvasSettings", ignoreCase = true) ||
          preview.contains("<settings", ignoreCase = true) ||
          preview.contains("<app>", ignoreCase = true) ||
          preview.contains("<overlay>", ignoreCase = true) ||
          preview.contains("<freeCanvas>", ignoreCase = true) ||
          preview.contains("<waterCanvas>", ignoreCase = true)))
  }

  fun classifyByMetadataAndMagic(
    displayName: String?,
    mimeType: String?,
    headerBytes: ByteArray = ByteArray(0),
    zipEntryNames: Set<String> = emptySet(),
  ): AppDropFileKind {
    val ext = displayName?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase(Locale.ROOT).orEmpty()
    val mime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()

    // 1. DCF canvas packages (extension or ZIP containing Screen Canvas XML/JSON/Assets)
    if (ext == "dcf") return AppDropFileKind.DCF
    if (zipEntryNames.isNotEmpty()) {
      val lowerEntries = zipEntryNames.map { it.lowercase(Locale.ROOT) }.toSet()
      if (
        lowerEntries.any {
          it == "metadata.xml" ||
            it.endsWith("/metadata.xml") ||
            it == "modifications.xml" ||
            it.endsWith("/modifications.xml") ||
            it == "content.json" ||
            it.startsWith("assets/images/")
        }
      ) {
        return AppDropFileKind.DCF
      }
    }

    // 2. PDF documents
    if (mime == "application/pdf" || ext == "pdf") return AppDropFileKind.PDF
    if (isPdfMagic(headerBytes)) return AppDropFileKind.PDF

    // 3. Images
    if (mime.startsWith("image/") || ext in imageExtensions) return AppDropFileKind.IMAGE
    if (isImageMagic(headerBytes)) return AppDropFileKind.IMAGE

    // 4. Settings XML (also detect by XML content even with missing extension or generic MIME)
    if (looksLikeSettingsXml(headerBytes)) return AppDropFileKind.SETTINGS_XML
    if (ext == "xml" || mime == "text/xml" || mime == "application/xml") {
      val preview = stripUtf8Bom(runCatching { headerBytes.toString(Charsets.UTF_8) }.getOrDefault(""))
      if (
        preview.contains("<settings", ignoreCase = true) ||
          preview.contains("<?xml", ignoreCase = true) ||
          ext == "xml"
      ) {
        return AppDropFileKind.SETTINGS_XML
      }
    }

    // 5. Custom Fonts
    if (
      ext in fontExtensions ||
        mime.startsWith("font/") ||
        mime == "application/x-font-ttf" ||
        mime == "application/x-font-otf" ||
        mime == "application/vnd.ms-opentype"
    ) {
      return AppDropFileKind.FONT
    }
    if (isFontMagic(headerBytes)) return AppDropFileKind.FONT

    return AppDropFileKind.UNSUPPORTED
  }

  private fun isPdfMagic(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
      bytes[0] == '%'.code.toByte() &&
      bytes[1] == 'P'.code.toByte() &&
      bytes[2] == 'D'.code.toByte() &&
      bytes[3] == 'F'.code.toByte()

  private fun resolveImageExtensionFromMagic(bytes: ByteArray): String? {
    if (bytes.size >= 8) {
      if (
        bytes[0] == 0x89.toByte() &&
          bytes[1] == 0x50.toByte() &&
          bytes[2] == 0x4E.toByte() &&
          bytes[3] == 0x47.toByte()
      ) {
        return "png"
      }
      if (bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte()) {
        return "gif"
      }
    }
    if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
      return "jpg"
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
      return "webp"
    }
    if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
      return "bmp"
    }
    return null
  }

  private fun isImageMagic(bytes: ByteArray): Boolean = resolveImageExtensionFromMagic(bytes) != null

  private fun resolveFontExtensionFromMagic(bytes: ByteArray): String? {
    if (bytes.size < 4) return null
    if (bytes[0] == 0x00.toByte() && bytes[1] == 0x01.toByte() && bytes[2] == 0x00.toByte() && bytes[3] == 0x00.toByte()) {
      return "ttf"
    }
    return when (String(bytes, 0, 4, Charsets.ISO_8859_1)) {
      "true" -> "ttf"
      "OTTO" -> "otf"
      "ttcf" -> "ttc"
      "wOFF" -> "woff"
      "wOF2" -> "woff2"
      else -> null
    }
  }

  private fun isFontMagic(bytes: ByteArray): Boolean = resolveFontExtensionFromMagic(bytes) != null

  private fun isZipMagic(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
      bytes[0] == 'P'.code.toByte() &&
      bytes[1] == 'K'.code.toByte() &&
      (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

  private fun inferExtension(
    kind: AppDropFileKind,
    headerBytes: ByteArray,
    mimeType: String?,
  ): String? {
    val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
    val mimeExt =
      if (!isGenericMime(cleanMime) && cleanMime != null) {
        runCatching { MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime) }
          .getOrNull()
          ?.takeIf { it.isNotBlank() }
      } else {
        null
      }
    return when (kind) {
      AppDropFileKind.PDF -> "pdf"
      AppDropFileKind.DCF -> "dcf"
      AppDropFileKind.SETTINGS_XML -> "xml"
      AppDropFileKind.IMAGE -> resolveImageExtensionFromMagic(headerBytes) ?: mimeExt ?: "png"
      AppDropFileKind.FONT -> resolveFontExtensionFromMagic(headerBytes) ?: mimeExt ?: "ttf"
      AppDropFileKind.UNSUPPORTED -> mimeExt
    }
  }

  private fun defaultMimeForKind(kind: AppDropFileKind, ext: String?): String? =
    when (kind) {
      AppDropFileKind.PDF -> "application/pdf"
      AppDropFileKind.DCF -> "application/zip"
      AppDropFileKind.SETTINGS_XML -> "text/xml"
      AppDropFileKind.IMAGE ->
        when (ext?.lowercase(Locale.ROOT)) {
          "jpg", "jpeg" -> "image/jpeg"
          "webp" -> "image/webp"
          "gif" -> "image/gif"
          "bmp" -> "image/bmp"
          else -> "image/png"
        }
      AppDropFileKind.FONT ->
        when (ext?.lowercase(Locale.ROOT)) {
          "otf" -> "font/otf"
          "woff" -> "font/woff"
          "woff2" -> "font/woff2"
          else -> "font/ttf"
        }
      AppDropFileKind.UNSUPPORTED -> null
    }

  private fun sanitizeFileName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_").trim().trim('.').ifBlank { "dropped_file" }

  private fun readZipEntries(stream: InputStream): Set<String> =
    runCatching {
      val names = HashSet<String>()
      ZipInputStream(stream).use { zis ->
        var count = 0
        var entry = zis.nextEntry
        while (entry != null && count < MAX_ZIP_ENTRIES_SCAN) {
          names.add(entry.name)
          count++
          entry = zis.nextEntry
        }
      }
      names
    }.getOrNull().orEmpty()

  fun parseClipData(
    context: Context,
    clipData: ClipData?,
    dropPositionInRoot: Offset?,
    droppedOnEditableFreeCanvas: Boolean,
  ): ParsedDropBatch {
    if (clipData == null || clipData.itemCount <= 0) {
      return ParsedDropBatch(emptyList(), dropPositionInRoot, droppedOnEditableFreeCanvas)
    }
    val uris = ArrayList<Uri>(clipData.itemCount)
    for (i in 0 until clipData.itemCount) {
      val item = clipData.getItemAt(i) ?: continue
      val uri = item.uri ?: item.intent?.data ?: continue
      uris.add(uri)
    }
    val mimeHints =
      buildList {
        val desc = clipData.description
        if (desc != null) {
          for (i in 0 until desc.mimeTypeCount) {
            desc.getMimeType(i)?.takeIf { it.isNotBlank() }?.let(::add)
          }
        }
      }
    return parseUris(
      context = context,
      uris = uris,
      mimeHints = mimeHints,
      dropPositionInRoot = dropPositionInRoot,
      droppedOnEditableFreeCanvas = droppedOnEditableFreeCanvas,
    )
  }

  fun parseUris(
    context: Context,
    uris: List<Uri>,
    mimeHints: List<String> = emptyList(),
    dropPositionInRoot: Offset? = null,
    droppedOnEditableFreeCanvas: Boolean = false,
  ): ParsedDropBatch {
    clearCachedDropFiles(context)
    if (uris.isEmpty()) {
      return ParsedDropBatch(emptyList(), dropPositionInRoot, droppedOnEditableFreeCanvas)
    }
    val seen = HashSet<String>()
    val parsed = ArrayList<ParsedDropItem>(uris.size)
    val specificMimeHint = mimeHints.firstOrNull { !isGenericMime(it) }
    val singleFallbackMime = specificMimeHint ?: mimeHints.firstOrNull { it.isNotBlank() }
    val dropDir = File(context.cacheDir, DROP_CACHE_DIR)
    dropDir.mkdirs()

    for (uri in uris) {
      val key = uri.toString()
      if (!seen.add(key)) continue
      parsed.add(
        parseSingleUri(
          context = context,
          uri = uri,
          fallbackMime = singleFallbackMime,
          dropDir = dropDir,
        )
      )
    }
    return ParsedDropBatch(
      items = parsed,
      dropPositionInRoot = dropPositionInRoot,
      droppedOnEditableFreeCanvas = droppedOnEditableFreeCanvas,
    )
  }

  private fun queryBestDisplayNameAndSize(context: Context, uri: Uri): Pair<String?, Long?> {
    if (uri.scheme.equals("file", ignoreCase = true)) {
      val file = uri.path?.let(::File)
      if (file != null) {
        return file.name.takeIf { it.isNotBlank() } to file.length().takeIf { file.exists() }
      }
    }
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
              displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }
            }
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
              val s = cursor.getLong(sizeIdx)
              if (s >= 0L) sizeBytes = s
            }
          }
        }
    }
    if (isBareProviderId(displayName)) {
      runCatching {
        resolver.query(
          uri,
          arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.TITLE),
          null,
          null,
          null,
        )?.use { cursor ->
          if (cursor.moveToFirst()) {
            val dnIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val titleIdx = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
            val mediaName = if (dnIdx >= 0 && !cursor.isNull(dnIdx)) cursor.getString(dnIdx) else null
            val mediaTitle = if (titleIdx >= 0 && !cursor.isNull(titleIdx)) cursor.getString(titleIdx) else null
            if (!isBareProviderId(mediaName)) {
              displayName = mediaName
            } else if (displayName.isNullOrBlank() && !mediaTitle.isNullOrBlank()) {
              displayName = mediaTitle
            }
          }
        }
      }
    }
    return displayName to sizeBytes
  }

  private fun parseSingleUri(
    context: Context,
    uri: Uri,
    fallbackMime: String?,
    dropDir: File,
  ): ParsedDropItem {
    val resolver = context.contentResolver
    val (queriedName, queriedSize) = queryBestDisplayNameAndSize(context, uri)
    val rawCandidateName =
      queriedName?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: context.getString(R.string.drag_drop_unknown_file)

    val resolvedMime =
      runCatching { resolver.getType(uri) }.getOrNull()?.takeIf { !isGenericMime(it) }
        ?: fallbackMime?.takeIf { !isGenericMime(it) }
        ?: runCatching { resolver.getType(uri) }.getOrNull()
        ?: fallbackMime

    // Stream the dropped URI once into a local temp file so flaky/single-read ContentProviders
    // work reliably for both magic-byte sniffing AND later import when the user confirms the popup.
    val tempFile = File(dropDir, "drop_${UUID.randomUUID()}.bin")
    var header = ByteArray(0)
    var copiedBytes: Long? = null
    val copiedOk =
      runCatching {
        val inputStream =
          if (uri.scheme.equals("file", ignoreCase = true)) {
            uri.path?.let(::File)?.takeIf { it.isFile }?.let(::FileInputStream)
          } else {
            resolver.openInputStream(uri)
          }
        if (inputStream == null) {
          false
        } else {
          inputStream.use { input ->
            FileOutputStream(tempFile).use { output ->
              val buffer = ByteArray(HEADER_SNIFF_BYTES)
              val headerOut = ArrayList<Byte>(HEADER_SNIFF_BYTES)
              var total = 0L
              while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                total += read
                if (headerOut.size < HEADER_SNIFF_BYTES) {
                  val take = (HEADER_SNIFF_BYTES - headerOut.size).coerceAtMost(read)
                  for (idx in 0 until take) {
                    headerOut.add(buffer[idx])
                  }
                }
              }
              output.flush()
              header = headerOut.toByteArray()
              copiedBytes = total
            }
          }
          tempFile.isFile && (copiedBytes ?: 0L) > 0L
        }
      }.getOrDefault(false)

    val finalZipEntries =
      if (copiedOk && isZipMagic(header)) {
        runCatching { FileInputStream(tempFile).use(::readZipEntries) }.getOrNull().orEmpty()
      } else if (isZipMagic(header)) {
        readZipEntries(ByteArrayInputStream(header))
      } else {
        emptySet()
      }

    val kind =
      classifyByMetadataAndMagic(
        displayName = rawCandidateName,
        mimeType = resolvedMime,
        headerBytes = header,
        zipEntryNames = finalZipEntries,
      )

    val inferredExt = inferExtension(kind = kind, headerBytes = header, mimeType = resolvedMime)
    val finalDisplayName =
      if (!hasKnownExtension(rawCandidateName) && !inferredExt.isNullOrBlank()) {
        val base = rawCandidateName.substringAfterLast(':').trim().ifBlank { "file" }
        "$base.$inferredExt"
      } else {
        rawCandidateName
      }
    val effectiveMimeType =
      if (isGenericMime(resolvedMime)) defaultMimeForKind(kind, inferredExt) ?: resolvedMime
      else resolvedMime

    val finalUri =
      if (copiedOk && kind != AppDropFileKind.UNSUPPORTED) {
        val safeFileName = sanitizeFileName(finalDisplayName)
        var targetFile = File(dropDir, safeFileName)
        if (targetFile.exists()) {
          val dot = safeFileName.lastIndexOf('.')
          val stem = if (dot > 0) safeFileName.substring(0, dot) else safeFileName
          val extPart = if (dot > 0) safeFileName.substring(dot) else ""
          targetFile = File(dropDir, "${stem}_${UUID.randomUUID().toString().take(6)}$extPart")
        }
        val renamed = runCatching { tempFile.renameTo(targetFile) }.getOrDefault(false)
        Uri.fromFile(if (renamed) targetFile else tempFile)
      } else {
        runCatching { tempFile.delete() }
        uri
      }

    return ParsedDropItem(
      uri = finalUri,
      displayName = finalDisplayName,
      mimeType = effectiveMimeType,
      sizeBytes = queriedSize ?: copiedBytes,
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
