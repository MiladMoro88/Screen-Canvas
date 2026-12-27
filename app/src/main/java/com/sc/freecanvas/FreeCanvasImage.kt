package com.sc.freecanvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Rect as AndroidRect
import android.graphics.RectF as AndroidRectF
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val FREE_CANVAS_IMAGE_MAX_CROP_SUM = 0.90f
const val FREE_CANVAS_IMAGE_MIN_VISIBLE_FRACTION = 0.10f
const val FREE_CANVAS_IMAGE_MIN_WORLD_SIZE = 24f
const val FREE_CANVAS_IMAGE_MAX_WORLD_SIZE = 16000f
const val FREE_CANVAS_IMAGE_CORNER_RADIUS_RATIO = 0.065f
const val FREE_CANVAS_IMAGE_DEFAULT_MAX_DIM_PX = 4096
const val FREE_CANVAS_IMAGE_MAX_IMPORT_BYTES = 24L * 1024L * 1024L

/**
 * Non-destructive image element placed on a Free Canvas.
 *
 * [widthWorld] and [heightWorld] represent the FULL uncropped image frame matching its natural
 * aspect ratio. [cropLeft], [cropTop], [cropRight], and [cropBottom] are normalized fractions
 * (`0f..0.90f`) trimming inward from each edge while keeping the original image data intact.
 */
data class FreeCanvasImageItem(
  val id: Long,
  val imageFileId: String,
  val centerX: Float,
  val centerY: Float,
  val widthWorld: Float,
  val heightWorld: Float,
  val cropLeft: Float = 0f,
  val cropTop: Float = 0f,
  val cropRight: Float = 0f,
  val cropBottom: Float = 0f,
  val rotationDegrees: Float = 0f,
  val roundedCorners: Boolean = true,
  val zOrder: Long = 0L,
) {
  val center: Offset
    get() = Offset(centerX, centerY)

  val hasCrop: Boolean
    get() {
      val (l, t, r, b) = sanitizedCrop()
      return l > 0.001f || t > 0.001f || r > 0.001f || b > 0.001f
    }

  val safeWidthWorld: Float
    get() =
      if (widthWorld.isFinite()) {
        widthWorld.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE)
      } else {
        320f
      }

  val safeHeightWorld: Float
    get() =
      if (heightWorld.isFinite()) {
        heightWorld.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE)
      } else {
        240f
      }

  data class CropInsets(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
  )

  fun sanitizedCrop(): CropInsets =
    sanitizeImageCrop(cropLeft, cropTop, cropRight, cropBottom)

  fun fullLocalRect(): Rect {
    val hw = safeWidthWorld * 0.5f
    val hh = safeHeightWorld * 0.5f
    return Rect(-hw, -hh, hw, hh)
  }

  fun visibleLocalRect(): Rect {
    val w = safeWidthWorld
    val h = safeHeightWorld
    val hw = w * 0.5f
    val hh = h * 0.5f
    val (l, t, r, b) = sanitizedCrop()
    return Rect(
      left = -hw + w * l,
      top = -hh + h * t,
      right = hw - w * r,
      bottom = hh - h * b,
    )
  }

  fun visibleWidthWorld(): Float = visibleLocalRect().width.coerceAtLeast(1f)

  fun visibleHeightWorld(): Float = visibleLocalRect().height.coerceAtLeast(1f)

  fun croppedCornerRadiusWorld(): Float {
    if (!roundedCorners) return 0f
    return (min(visibleWidthWorld(), visibleHeightWorld()) * FREE_CANVAS_IMAGE_CORNER_RADIUS_RATIO)
      .coerceAtLeast(0f)
  }

  fun localToWorld(localPoint: Offset): Offset {
    val rad = Math.toRadians(rotationDegrees.toDouble())
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return Offset(
      x = centerX + localPoint.x * c - localPoint.y * s,
      y = centerY + localPoint.x * s + localPoint.y * c,
    )
  }

  fun worldToLocal(worldPoint: Offset): Offset {
    val dx = worldPoint.x - centerX
    val dy = worldPoint.y - centerY
    val rad = Math.toRadians((-rotationDegrees).toDouble())
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return Offset(
      x = dx * c - dy * s,
      y = dx * s + dy * c,
    )
  }

  fun visibleCenterWorld(): Offset = localToWorld(visibleLocalRect().center)

  fun worldCorners(includeCrop: Boolean = true): List<Offset> {
    val r = if (includeCrop) visibleLocalRect() else fullLocalRect()
    return listOf(
      localToWorld(Offset(r.left, r.top)),
      localToWorld(Offset(r.right, r.top)),
      localToWorld(Offset(r.right, r.bottom)),
      localToWorld(Offset(r.left, r.bottom)),
    )
  }

  fun worldBounds(includeCrop: Boolean = true): Rect {
    val corners = worldCorners(includeCrop = includeCrop)
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (p in corners) {
      if (p.x < minX) minX = p.x
      if (p.y < minY) minY = p.y
      if (p.x > maxX) maxX = p.x
      if (p.y > maxY) maxY = p.y
    }
    return Rect(minX, minY, maxX, maxY)
  }

  fun containsPoint(worldPoint: Offset, hitPaddingWorld: Float = 0f): Boolean {
    if (!worldPoint.x.isFinite() || !worldPoint.y.isFinite()) return false
    val local = worldToLocal(worldPoint)
    val rect = visibleLocalRect().inflate(hitPaddingWorld.coerceAtLeast(0f))
    return local.x in rect.left..rect.right && local.y in rect.top..rect.bottom
  }

  fun withCrop(
    left: Float = cropLeft,
    top: Float = cropTop,
    right: Float = cropRight,
    bottom: Float = cropBottom,
  ): FreeCanvasImageItem {
    val clamped = sanitizeImageCrop(left, top, right, bottom)
    return copy(
      cropLeft = clamped.left,
      cropTop = clamped.top,
      cropRight = clamped.right,
      cropBottom = clamped.bottom,
    )
  }

  companion object {
    fun sanitizeImageCrop(
      left: Float,
      top: Float,
      right: Float,
      bottom: Float,
    ): FreeCanvasImageItem.CropInsets {
      var l = if (left.isFinite()) left.coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM) else 0f
      var t = if (top.isFinite()) top.coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM) else 0f
      var r = if (right.isFinite()) right.coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM) else 0f
      var b = if (bottom.isFinite()) bottom.coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM) else 0f
      if (l + r > FREE_CANVAS_IMAGE_MAX_CROP_SUM) {
        val excess = l + r - FREE_CANVAS_IMAGE_MAX_CROP_SUM
        val total = (l + r).coerceAtLeast(0.0001f)
        l = (l - excess * (l / total)).coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM)
        r = (FREE_CANVAS_IMAGE_MAX_CROP_SUM - l).coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM)
      }
      if (t + b > FREE_CANVAS_IMAGE_MAX_CROP_SUM) {
        val excess = t + b - FREE_CANVAS_IMAGE_MAX_CROP_SUM
        val total = (t + b).coerceAtLeast(0.0001f)
        t = (t - excess * (t / total)).coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM)
        b = (FREE_CANVAS_IMAGE_MAX_CROP_SUM - t).coerceIn(0f, FREE_CANVAS_IMAGE_MAX_CROP_SUM)
      }
      return FreeCanvasImageItem.CropInsets(l, t, r, b)
    }

    /**
     * Computes initial world width & height preserving the image's natural aspect ratio so it fits
     * comfortably in the current viewport without covering the entire screen.
     */
    fun computeInitialWorldSize(
      naturalWidthPx: Int,
      naturalHeightPx: Int,
      viewportWidthPx: Int,
      viewportHeightPx: Int,
      renderScale: Float,
      pagedPageWidth: Float? = null,
    ): Pair<Float, Float> {
      val natW = naturalWidthPx.coerceAtLeast(1).toFloat()
      val natH = naturalHeightPx.coerceAtLeast(1).toFloat()
      val aspect = (natW / natH).coerceIn(0.1f, 10f)
      val safeScale = if (renderScale.isFinite() && renderScale > 0.01f) renderScale else 1f

      val maxWorldW: Float
      val maxWorldH: Float
      if (pagedPageWidth != null && pagedPageWidth > 1f) {
        maxWorldW = pagedPageWidth * 0.62f
        maxWorldH = maxWorldW * 1.15f
      } else {
        val vpW = if (viewportWidthPx > 0) viewportWidthPx.toFloat() else 1080f
        val vpH = if (viewportHeightPx > 0) viewportHeightPx.toFloat() else 1920f
        maxWorldW = (vpW * 0.56f) / safeScale
        maxWorldH = (vpH * 0.42f) / safeScale
      }

      val targetW: Float
      val targetH: Float
      if (maxWorldW / aspect <= maxWorldH) {
        targetW = maxWorldW
        targetH = maxWorldW / aspect
      } else {
        targetH = maxWorldH
        targetW = maxWorldH * aspect
      }
      return targetW.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE) to
        targetH.coerceIn(FREE_CANVAS_IMAGE_MIN_WORLD_SIZE, FREE_CANVAS_IMAGE_MAX_WORLD_SIZE)
    }
  }
}

data class ImportedCanvasImageResult(
  val imageFileId: String,
  val naturalWidthPx: Int,
  val naturalHeightPx: Int,
)

/**
 * Manages persisted image binaries under `filesDir/free_canvas_images/` and an in-memory LRU
 * bitmap cache for smooth canvas rendering and fast Image Settings preview.
 */
object FreeCanvasImageStorage {
  const val IMAGES_DIR_NAME = "free_canvas_images"
  const val DCF_IMAGES_DIR_PATH = "Assets/Images/"

  private val maxCacheBytes: Int =
    (Runtime.getRuntime().maxMemory() / 10L).coerceIn(8L * 1024L * 1024L, 48L * 1024L * 1024L).toInt()

  private val bitmapCache =
    object : LruCache<String, Bitmap>(maxCacheBytes) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

  private val dimensionsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Int>>()

  fun imagesDir(filesDir: File): File {
    val dir = File(filesDir, IMAGES_DIR_NAME)
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  /**
   * Sanitizes an image file identifier to prevent directory traversal / zip-slip attacks.
   */
  fun sanitizeFileId(raw: String): String {
    val baseName = raw.replace('\\', '/').substringAfterLast('/').trim()
    val cleaned =
      baseName
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trimStart('.')
        .take(96)
    return cleaned.ifBlank { "img_${UUID.randomUUID().toString().replace("-", "").take(16)}.png" }
  }

  fun imageFileForId(filesDir: File, fileId: String): File {
    val safeName = sanitizeFileId(fileId)
    val dir = imagesDir(filesDir)
    val candidate = File(dir, safeName)
    // Defensive canonical boundary check
    val dirCanonical = runCatching { dir.canonicalPath }.getOrNull()
    val fileCanonical = runCatching { candidate.canonicalPath }.getOrNull()
    return if (
      dirCanonical != null &&
        fileCanonical != null &&
        fileCanonical.startsWith(dirCanonical + File.separator)
    ) {
      candidate
    } else {
      File(dir, "img_safe_${abs(safeName.hashCode())}.png")
    }
  }

  fun detectExtension(mimeType: String?, bytes: ByteArray): String {
    val lowerMime = mimeType?.lowercase().orEmpty()
    when {
      lowerMime.contains("png") -> return "png"
      lowerMime.contains("webp") -> return "webp"
      lowerMime.contains("jpeg") || lowerMime.contains("jpg") -> return "jpg"
    }
    if (bytes.size >= 12) {
      // PNG magic
      if (
        bytes[0] == 0x89.toByte() &&
          bytes[1] == 0x50.toByte() &&
          bytes[2] == 0x4E.toByte() &&
          bytes[3] == 0x47.toByte()
      ) {
        return "png"
      }
      // JPEG magic
      if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) {
        return "jpg"
      }
      // RIFF....WEBP
      if (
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
    }
    return "png"
  }

  fun readImageDimensions(bytes: ByteArray): Pair<Int, Int>? {
    if (bytes.isEmpty()) return null
    return runCatching {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
      if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }.getOrNull()
  }

  fun readImageDimensions(file: File): Pair<Int, Int>? {
    if (!file.isFile || file.length() <= 0L) return null
    val cached = dimensionsCache[file.name]
    if (cached != null) return cached
    return runCatching {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, opts)
      if (opts.outWidth > 0 && opts.outHeight > 0) {
        val pair = opts.outWidth to opts.outHeight
        dimensionsCache[file.name] = pair
        pair
      } else {
        null
      }
    }.getOrNull()
  }

  fun writeImageBytes(filesDir: File, fileId: String, bytes: ByteArray): File {
    val safeId = sanitizeFileId(fileId)
    val target = imageFileForId(filesDir, safeId)
    val tmp = File(target.parentFile ?: imagesDir(filesDir), "$safeId.tmp")
    FileOutputStream(tmp).use { out ->
      out.write(bytes)
      out.flush()
    }
    if (!tmp.renameTo(target)) {
      target.writeBytes(bytes)
      tmp.delete()
    }
    dimensionsCache.remove(safeId)
    evictForFileId(safeId)
    return target
  }

  fun readImageBytes(filesDir: File, fileId: String): ByteArray? {
    val f = imageFileForId(filesDir, fileId)
    if (!f.isFile || f.length() <= 0L) return null
    return runCatching { f.readBytes() }.getOrNull()
  }

  fun deleteImageFile(filesDir: File, fileId: String): Boolean {
    val safeId = sanitizeFileId(fileId)
    evictForFileId(safeId)
    dimensionsCache.remove(safeId)
    return runCatching {
      val f = imageFileForId(filesDir, safeId)
      if (f.exists()) f.delete() else false
    }.getOrDefault(false)
  }

  fun importImageFromUri(context: Context, uri: Uri): ImportedCanvasImageResult? {
    return runCatching {
      val resolver = context.contentResolver
      val rawBytes =
        resolver.openInputStream(uri)?.use { input ->
          val out = ByteArrayOutputStream()
          val buf = ByteArray(16 * 1024)
          var total = 0L
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > FREE_CANVAS_IMAGE_MAX_IMPORT_BYTES) return null
            out.write(buf, 0, read)
          }
          out.toByteArray()
        } ?: return null
      if (rawBytes.isEmpty()) return null
      val mimeType = resolver.getType(uri)
      val ext = detectExtension(mimeType, rawBytes)
      val normalized = normalizeImportedImageBytes(rawBytes, ext) ?: return null
      val uniqueId = "img_${UUID.randomUUID().toString().replace("-", "").take(16)}.${normalized.extension}"
      writeImageBytes(context.filesDir, uniqueId, normalized.bytes)
      dimensionsCache[uniqueId] = normalized.widthPx to normalized.heightPx
      ImportedCanvasImageResult(
        imageFileId = uniqueId,
        naturalWidthPx = normalized.widthPx,
        naturalHeightPx = normalized.heightPx,
      )
    }.getOrNull()
  }

  private data class NormalizedImageBytes(
    val bytes: ByteArray,
    val extension: String,
    val widthPx: Int,
    val heightPx: Int,
  )

  private fun normalizeImportedImageBytes(
    rawBytes: ByteArray,
    detectedExt: String,
  ): NormalizedImageBytes? {
    val bounds = readImageDimensions(rawBytes) ?: return null
    val (origW, origH) = bounds
    val exifOrientation =
      if (detectedExt == "jpg") {
        runCatching {
          ExifInterface(ByteArrayInputStream(rawBytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
      } else {
        ExifInterface.ORIENTATION_NORMAL
      }
    val needsRotate =
      exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
        exifOrientation == ExifInterface.ORIENTATION_ROTATE_180 ||
        exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
        exifOrientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL ||
        exifOrientation == ExifInterface.ORIENTATION_FLIP_VERTICAL
    val needsDownsample = max(origW, origH) > FREE_CANVAS_IMAGE_DEFAULT_MAX_DIM_PX
    if (!needsRotate && !needsDownsample) {
      return NormalizedImageBytes(rawBytes, detectedExt, origW, origH)
    }

    val sampleSize = computeInSampleSize(origW, origH, FREE_CANVAS_IMAGE_DEFAULT_MAX_DIM_PX)
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
    val transformed = applyExifOrientation(decoded, exifOrientation)
    val out = ByteArrayOutputStream()
    val hasAlpha = transformed.hasAlpha()
    val (outFormat, outExt, quality) =
      when {
        detectedExt == "png" || hasAlpha -> Triple(Bitmap.CompressFormat.PNG, "png", 100)
        detectedExt == "webp" -> Triple(Bitmap.CompressFormat.PNG, "png", 100)
        else -> Triple(Bitmap.CompressFormat.JPEG, "jpg", 92)
      }
    transformed.compress(outFormat, quality, out)
    val finalW = transformed.width
    val finalH = transformed.height
    if (transformed !== decoded) decoded.recycle()
    transformed.recycle()
    return NormalizedImageBytes(out.toByteArray(), outExt, finalW, finalH)
  }

  private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
      else -> return src
    }
    return runCatching {
      Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }.getOrDefault(src)
  }

  private fun computeInSampleSize(width: Int, height: Int, maxDimPx: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (max(w, h) > maxDimPx) {
      sample *= 2
      w /= 2
      h /= 2
    }
    return sample.coerceAtLeast(1)
  }

  fun decodeBitmapCached(
    filesDir: File,
    fileId: String,
    maxDimPx: Int = 2048,
  ): Bitmap? {
    val safeId = sanitizeFileId(fileId)
    val cacheKey = "$safeId@$maxDimPx"
    synchronized(bitmapCache) {
      val cached = bitmapCache.get(cacheKey)
      if (cached != null && !cached.isRecycled) return cached
    }
    val file = imageFileForId(filesDir, safeId)
    val decoded = decodeBitmapFromFile(file, maxDimPx) ?: return null
    synchronized(bitmapCache) {
      bitmapCache.put(cacheKey, decoded)
    }
    return decoded
  }

  fun decodeBitmapCached(
    context: Context,
    fileId: String,
    maxDimPx: Int = 2048,
  ): Bitmap? = decodeBitmapCached(context.filesDir, fileId, maxDimPx)

  fun decodeBitmapFromFile(file: File, maxDimPx: Int = 2048): Bitmap? {
    if (!file.isFile || file.length() <= 0L) return null
    return runCatching {
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
      val w = boundsOpts.outWidth
      val h = boundsOpts.outHeight
      if (w <= 0 || h <= 0) return null
      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = computeInSampleSize(w, h, maxDimPx)
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()
  }

  fun evictForFileId(fileId: String) {
    val safeId = sanitizeFileId(fileId)
    synchronized(bitmapCache) {
      val keysToRemove = bitmapCache.snapshot().keys.filter { it.startsWith("$safeId@") }
      keysToRemove.forEach { bitmapCache.remove(it) }
    }
  }

  fun trimForBackground() {
    synchronized(bitmapCache) {
      bitmapCache.trimToSize(maxCacheBytes / 4)
    }
  }

  fun clearMemoryCache() {
    synchronized(bitmapCache) {
      bitmapCache.evictAll()
    }
    dimensionsCache.clear()
  }

  /**
   * Removes orphaned image files in `filesDir/free_canvas_images/` that are no longer referenced
   * by any save slot or active canvas state.
   */
  fun cleanupOrphanedFiles(filesDir: File, referencedFileIds: Set<String>) {
    val dir = File(filesDir, IMAGES_DIR_NAME)
    if (!dir.isDirectory) return
    val sanitizedKeep = referencedFileIds.map(::sanitizeFileId).toSet()
    dir.listFiles()?.forEach { file ->
      if (file.isFile && file.name !in sanitizedKeep && !file.name.endsWith(".tmp")) {
        evictForFileId(file.name)
        dimensionsCache.remove(file.name)
        runCatching { file.delete() }
      }
    }
  }
}

private val canvasImageDrawPaint =
  AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)

private val canvasImagePlaceholderPaint =
  AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
    style = AndroidPaint.Style.FILL
    color = android.graphics.Color.argb(38, 128, 128, 128)
  }

private val canvasImagePlaceholderStrokePaint =
  AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
    style = AndroidPaint.Style.STROKE
    strokeWidth = 2f
    color = android.graphics.Color.argb(90, 128, 128, 128)
  }

/**
 * Draws a single [FreeCanvasImageItem] onto an Android [android.graphics.Canvas] in world space,
 * honoring non-destructive crop bounds, rounded/sharp corner clipping, and rotation.
 */
fun drawSingleFreeCanvasImageItemOnAndroidCanvas(
  canvas: android.graphics.Canvas,
  item: FreeCanvasImageItem,
  bitmap: Bitmap?,
) {
  val visRect = item.visibleLocalRect()
  if (visRect.width <= 0.5f || visRect.height <= 0.5f) return
  val cornerR = item.croppedCornerRadiusWorld()

  canvas.save()
  canvas.translate(item.centerX, item.centerY)
  if (abs(item.rotationDegrees) > 0.001f) {
    canvas.rotate(item.rotationDegrees)
  }

  val dstRect = AndroidRectF(visRect.left, visRect.top, visRect.right, visRect.bottom)
  if (cornerR > 0.5f) {
    val clipPath = AndroidPath().apply {
      addRoundRect(dstRect, cornerR, cornerR, AndroidPath.Direction.CW)
    }
    canvas.clipPath(clipPath)
  } else {
    canvas.clipRect(dstRect)
  }

  if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
    val (cl, ct, cr, cb) = item.sanitizedCrop()
    val bw = bitmap.width
    val bh = bitmap.height
    val srcL = (bw * cl).toInt().coerceIn(0, bw - 1)
    val srcT = (bh * ct).toInt().coerceIn(0, bh - 1)
    val srcR = (bw * (1f - cr)).toInt().coerceIn(srcL + 1, bw)
    val srcB = (bh * (1f - cb)).toInt().coerceIn(srcT + 1, bh)
    val srcRect = AndroidRect(srcL, srcT, srcR, srcB)
    canvas.drawBitmap(bitmap, srcRect, dstRect, canvasImageDrawPaint)
  } else {
    canvas.drawRect(dstRect, canvasImagePlaceholderPaint)
    canvas.drawRect(dstRect, canvasImagePlaceholderStrokePaint)
  }

  canvas.restore()
}

/**
 * Returns the topmost image item whose visible rotated bounds contain [worldPt], or null.
 */
fun hitTestImageItemsWorld(
  items: List<FreeCanvasImageItem>,
  worldPt: Offset,
  zoom: Float,
  hitPaddingDp: Float = 4f,
): FreeCanvasImageItem? {
  if (items.isEmpty() || !worldPt.x.isFinite() || !worldPt.y.isFinite()) return null
  val safeZoom = if (zoom.isFinite() && zoom > 0.01f) zoom else 1f
  val padWorld = (hitPaddingDp / safeZoom).coerceAtLeast(0f)
  var best: FreeCanvasImageItem? = null
  for (i in items.indices) {
    val item = items[i]
    if (item.containsPoint(worldPt, hitPaddingWorld = padWorld)) {
      if (best == null || item.zOrder > best.zOrder || (item.zOrder == best.zOrder && item.id > best.id)) {
        best = item
      }
    }
  }
  return best
}

/**
 * Draws the dashed selection border around the currently selected placed image, matching the
 * exact color, stroke weight, and dash pattern of [FreeCanvasTextLayer].
 */
@Composable
internal fun FreeCanvasImageSelectionOverlay(
  imageItems: List<FreeCanvasImageItem>,
  selectedImageId: Long?,
  canvasBackgroundColor: Color,
  pagedLayout: FreeCanvasPagedLayout? = null,
  seamlessPages: Boolean = false,
  panOffset: Offset,
  zoom: Float,
  modifier: Modifier = Modifier,
) {
  val selectedItem =
    selectedImageId?.let { id -> imageItems.firstOrNull { it.id == id } } ?: return
  val isLightPaper = FreeCanvasBackgroundPresets.isLightColor(canvasBackgroundColor)
  val borderColor =
    if (isLightPaper) Color(0xFF2563EB).copy(alpha = 0.88f)
    else Color(0xFF93C5FD).copy(alpha = 0.92f)

  Canvas(modifier = modifier.fillMaxSize().testTag("free_canvas_image_selection_overlay")) {
    withTransform({
      translate(left = panOffset.x, top = panOffset.y)
      scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
    }) {
      val invZoom = 1f / zoom.coerceAtLeast(0.05f)
      val strokeW = 2.dp.toPx() * invZoom
      val dashOn = 6.dp.toPx() * invZoom
      val dashOff = 4.5.dp.toPx() * invZoom
      val visRect = selectedItem.visibleLocalRect()
      val cornerR = if (selectedItem.roundedCorners) selectedItem.croppedCornerRadiusWorld() else 0f
      val selectedVisY =
        pagedLayout?.docYToVisualY(selectedItem.centerY, seamlessPages) ?: selectedItem.centerY

      withTransform({
        translate(left = selectedItem.centerX, top = selectedVisY)
        rotate(degrees = selectedItem.rotationDegrees, pivot = Offset.Zero)
      }) {
        drawRoundRect(
          color = borderColor,
          topLeft = Offset(visRect.left, visRect.top),
          size = Size(visRect.width, visRect.height),
          cornerRadius = CornerRadius(cornerR, cornerR),
          style =
            Stroke(
              width = strokeW,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
            ),
        )
      }
    }
  }
}

