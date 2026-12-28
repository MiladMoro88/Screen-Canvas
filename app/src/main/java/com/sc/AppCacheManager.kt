package com.sc

import android.content.Context
import com.sc.freecanvas.FreeCanvasFontStorage
import com.sc.freecanvas.FreeCanvasImageStorage
import com.sc.freecanvas.FreeCanvasPdfBitmapCache
import com.sc.freecanvas.FreeCanvasPdfStorage
import com.sc.freecanvas.FreeCanvasSaveIndexCache
import com.sc.ui.MainMenuUiCache
import com.sc.ui.theme.ScreenCanvasThemeCache
import java.io.File
import org.json.JSONObject

/**
 * Centralized metadata & lifecycle manager for Screen Canvas caches.
 * Tracks the app version and cache schema version on disk so stale GUI, theme, font, PDF, and save
 * index caches are invalidated and freshly rebuilt whenever the app updates.
 */
object AppCacheManager {
  internal const val CACHE_META_FILE_NAME = "app_cache_meta.json"
  internal const val CACHE_SCHEMA_VERSION = 2

  internal data class CacheMetadata(
    val versionCode: Int,
    val versionName: String,
    val cacheSchemaVersion: Int,
    val updatedAtMs: Long,
    val lastGuiPrewarmAtMs: Long = 0L,
    val lastFastStartupPrewarmAtMs: Long = 0L,
  )

  data class CacheValidationResult(
    val invalidated: Boolean,
    val previousVersionCode: Int?,
    val previousVersionName: String?,
  )

  private val lock = Any()
  @Volatile private var validatedVersionKey: String? = null
  @Volatile private var warmedGuiVersionKey: String? = null
  @Volatile private var warmedFastStartupVersionKey: String? = null
  @Volatile private var drawPipelineWarmed: Boolean = false

  private fun versionKey(versionCode: Int, versionName: String): String =
    "$versionCode|$versionName|$CACHE_SCHEMA_VERSION"

  internal fun metaFile(context: Context): File = File(context.filesDir, CACHE_META_FILE_NAME)

  internal fun readMetadata(context: Context): CacheMetadata? {
    return runCatching {
      val file = metaFile(context)
      if (!file.isFile) return null
      val root = JSONObject(file.readText())
      val code = root.optInt("versionCode", -1)
      val name = root.optString("versionName", "")
      val schema = root.optInt("cacheSchemaVersion", -1)
      if (code < 0 || name.isBlank() || schema < 0) return null
      CacheMetadata(
        versionCode = code,
        versionName = name,
        cacheSchemaVersion = schema,
        updatedAtMs = root.optLong("updatedAtMs", 0L),
        lastGuiPrewarmAtMs = root.optLong("lastGuiPrewarmAtMs", 0L),
        lastFastStartupPrewarmAtMs = root.optLong("lastFastStartupPrewarmAtMs", 0L),
      )
    }.getOrNull()
  }

  private fun writeMetadata(context: Context, meta: CacheMetadata) {
    runCatching {
      val target = metaFile(context)
      val tmp = File(context.filesDir, "$CACHE_META_FILE_NAME.tmp")
      val json =
        JSONObject()
          .apply {
            put("versionCode", meta.versionCode)
            put("versionName", meta.versionName)
            put("cacheSchemaVersion", meta.cacheSchemaVersion)
            put("updatedAtMs", meta.updatedAtMs)
            put("lastGuiPrewarmAtMs", meta.lastGuiPrewarmAtMs)
            put("lastFastStartupPrewarmAtMs", meta.lastFastStartupPrewarmAtMs)
          }
          .toString()
      tmp.writeText(json)
      if (!tmp.renameTo(target)) {
        target.writeText(json)
        tmp.delete()
      }
    }
  }

  /**
   * Validates persisted cache metadata against the current app version & schema version.
   * Safe to call repeatedly across entry points (MainActivity, FreeCanvasRepository,
   * FastStartupService); fast-paths once validated for the current version in-process.
   */
  fun validateAndPrepare(
    context: Context,
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
    nowMs: Long = System.currentTimeMillis(),
  ): CacheValidationResult {
    val appCtx = context.applicationContext ?: context
    val key = versionKey(currentVersionCode, currentVersionName)
    if (validatedVersionKey == key && metaFile(appCtx).isFile) {
      return CacheValidationResult(
        invalidated = false,
        previousVersionCode = currentVersionCode,
        previousVersionName = currentVersionName,
      )
    }
    synchronized(lock) {
      if (validatedVersionKey == key && metaFile(appCtx).isFile) {
        return CacheValidationResult(
          invalidated = false,
          previousVersionCode = currentVersionCode,
          previousVersionName = currentVersionName,
        )
      }
      val existing = readMetadata(appCtx)
      val matches =
        existing != null &&
          existing.versionCode == currentVersionCode &&
          existing.versionName == currentVersionName &&
          existing.cacheSchemaVersion == CACHE_SCHEMA_VERSION
      if (!matches) {
        invalidateAllCachesLocked(appCtx)
        writeMetadata(
          appCtx,
          CacheMetadata(
            versionCode = currentVersionCode,
            versionName = currentVersionName,
            cacheSchemaVersion = CACHE_SCHEMA_VERSION,
            updatedAtMs = nowMs,
          ),
        )
        validatedVersionKey = key
        return CacheValidationResult(
          invalidated = true,
          previousVersionCode = existing?.versionCode,
          previousVersionName = existing?.versionName,
        )
      }
      validatedVersionKey = key
      return CacheValidationResult(
        invalidated = false,
        previousVersionCode = existing.versionCode,
        previousVersionName = existing.versionName,
      )
    }
  }

  private fun invalidateAllCachesLocked(appCtx: Context) {
    warmedGuiVersionKey = null
    warmedFastStartupVersionKey = null
    drawPipelineWarmed = false
    runCatching { FreeCanvasSaveIndexCache.invalidate(appCtx) }
    runCatching { FreeCanvasPdfStorage.clearPdfViewCache(appCtx) }
    runCatching { FreeCanvasPdfStorage.closeAllRenderers() }
    runCatching { FreeCanvasPdfBitmapCache.clearAllThumbnailsAndDiskCache(appCtx) }
    runCatching { FreeCanvasFontStorage.clearCaches() }
    runCatching { FreeCanvasImageStorage.clearMemoryCache() }
    runCatching { ScreenCanvasThemeCache.clear() }
    runCatching { MainMenuUiCache.clearAll() }
  }

  /**
   * Lightweight GUI cache validation & warm-up executed during normal startup even when
   * Fast Startup is disabled, so Main Menu theme schemes, icons, and drawables load smoothly.
   */
  fun warmMainMenuAndGuiCache(
    context: Context,
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    val appCtx = context.applicationContext ?: context
    validateAndPrepare(appCtx, currentVersionCode, currentVersionName, nowMs)
    val key = versionKey(currentVersionCode, currentVersionName)
    if (warmedGuiVersionKey == key) return
    synchronized(lock) {
      if (warmedGuiVersionKey == key) return
      runCatching { ScreenCanvasThemeCache.warmUp(appCtx) }
      runCatching { MainMenuUiCache.warmUp(appCtx) }
      warmedGuiVersionKey = key
      val existing = readMetadata(appCtx)
      writeMetadata(
        appCtx,
        (existing
            ?: CacheMetadata(
              versionCode = currentVersionCode,
              versionName = currentVersionName,
              cacheSchemaVersion = CACHE_SCHEMA_VERSION,
              updatedAtMs = nowMs,
            ))
          .copy(lastGuiPrewarmAtMs = nowMs),
      )
    }
  }

  fun shouldRunFastStartupPrewarm(
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
  ): Boolean {
    return warmedFastStartupVersionKey != versionKey(currentVersionCode, currentVersionName)
  }

  fun shouldWarmDrawPipeline(): Boolean = !drawPipelineWarmed

  fun markDrawPipelineWarmed() {
    drawPipelineWarmed = true
  }

  fun recordFastStartupPrewarmCompleted(
    context: Context,
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    val appCtx = context.applicationContext ?: context
    val key = versionKey(currentVersionCode, currentVersionName)
    synchronized(lock) {
      warmedFastStartupVersionKey = key
      val existing = readMetadata(appCtx)
      writeMetadata(
        appCtx,
        (existing
            ?: CacheMetadata(
              versionCode = currentVersionCode,
              versionName = currentVersionName,
              cacheSchemaVersion = CACHE_SCHEMA_VERSION,
              updatedAtMs = nowMs,
            ))
          .copy(
            lastGuiPrewarmAtMs = maxOf(existing?.lastGuiPrewarmAtMs ?: 0L, nowMs),
            lastFastStartupPrewarmAtMs = nowMs,
          ),
      )
    }
  }

  /**
   * Sheds heavy runtime memory when leaving the foreground or under OS memory pressure.
   * When [keepLightweightWarmCache] is true (Fast Startup enabled and UI hidden), full-res
   * PDF pages/tiles and native PdfRenderer sessions are evicted while keeping compact thumbnails,
   * theme color schemes, Main Menu icons/drawables, and save index entries warm for instant relaunch.
   */
  fun trimHeavyMemoryForBackground(
    context: Context,
    keepLightweightWarmCache: Boolean,
  ) {
    val appCtx = context.applicationContext ?: context
    // Always close idle native PdfRenderer instances and evict full-resolution page/tile bitmaps.
    runCatching { FreeCanvasPdfStorage.closeAllRenderers() }
    runCatching {
      FreeCanvasPdfBitmapCache.trimForBackground(keepThumbnails = keepLightweightWarmCache)
    }
    runCatching { com.sc.freecanvas.FreeCanvasImageStorage.trimForBackground() }
    if (!keepLightweightWarmCache) {
      runCatching { FreeCanvasFontStorage.clearCaches() }
      runCatching { FreeCanvasImageStorage.clearMemoryCache() }
      runCatching { MainMenuUiCache.clearDrawables() }
      warmedFastStartupVersionKey = null
    }
    // Keep appCtx referenced for future targeted cleanup hooks without holding Activity references.
    @Suppress("UNUSED_EXPRESSION") appCtx
  }

  internal fun resetInMemoryStateForTesting() {
    synchronized(lock) {
      validatedVersionKey = null
      warmedGuiVersionKey = null
      warmedFastStartupVersionKey = null
      drawPipelineWarmed = false
    }
  }
}
