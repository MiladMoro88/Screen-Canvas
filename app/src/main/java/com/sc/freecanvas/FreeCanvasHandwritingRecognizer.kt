package com.sc.freecanvas

import android.app.DownloadManager
import android.content.Context
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import com.google.mlkit.common.MlKit
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal enum class HandwritingLanguage(
  val languageTag: String,
  val badgeLabel: String,
  val isRtl: Boolean,
  val estimatedSizeBytes: Long,
  val sourceLabel: String,
) {
  ENGLISH(
    languageTag = "en-US",
    badgeLabel = "En",
    isRtl = false,
    estimatedSizeBytes = HandwritingModelFormatter.ESTIMATED_EN_US_MODEL_BYTES,
    sourceLabel = "Google ML Kit · en-US Digital Ink",
  ),
  PERSIAN(
    languageTag = "fa",
    badgeLabel = "فا",
    isRtl = true,
    estimatedSizeBytes = HandwritingModelFormatter.ESTIMATED_FA_MODEL_BYTES,
    sourceLabel = "Google ML Kit · fa Digital Ink",
  );

  companion object {
    fun fromLanguageTag(tag: String?): HandwritingLanguage? =
      entries.firstOrNull { it.languageTag.equals(tag, ignoreCase = true) }
  }
}

/**
 * Single shared in-memory store for downloaded handwriting models so Main Menu Settings
 * and Free Canvas Settings always stay in sync.
 */
internal object HandwritingModelStatusStore {
  private val _downloaded = kotlinx.coroutines.flow.MutableStateFlow<Set<HandwritingLanguage>>(emptySet())
  val downloaded: kotlinx.coroutines.flow.StateFlow<Set<HandwritingLanguage>> = _downloaded

  private val _hasChecked = kotlinx.coroutines.flow.MutableStateFlow(false)
  val hasChecked: kotlinx.coroutines.flow.StateFlow<Boolean> = _hasChecked

  fun updateFromStatusMap(statusMap: Map<HandwritingLanguage, Boolean>) {
    _downloaded.value = statusMap.filterValues { it }.keys.toSet()
    _hasChecked.value = true
  }

  fun markDownloaded(languages: Collection<HandwritingLanguage>) {
    if (languages.isEmpty()) return
    _downloaded.value = _downloaded.value + languages
    _hasChecked.value = true
  }

  fun markDeleted(language: HandwritingLanguage) {
    _downloaded.value = _downloaded.value - language
    _hasChecked.value = true
  }

  fun shouldPromptEnglishModelForMathDetection(
    requestedEnabled: Boolean,
    downloadedLanguages: Set<HandwritingLanguage> = _downloaded.value,
  ): Boolean = requestedEnabled && HandwritingLanguage.ENGLISH !in downloadedLanguages

  fun refresh(context: Context, onComplete: ((Result<Map<HandwritingLanguage, Boolean>>) -> Unit)? = null) {
    HandwritingModelDownloadController.checkAllModelStatuses(context) { result ->
      result.onSuccess { statusMap -> updateFromStatusMap(statusMap) }
      onComplete?.invoke(result)
    }
  }
}

internal object HandwritingLanguagePreference {
  private const val PREFS_NAME = "sc_handwriting_prefs"
  private const val KEY_ACTIVE_LANGUAGE = "active_handwriting_language"

  fun getStoredLanguage(context: Context): HandwritingLanguage? =
    runCatching {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      HandwritingLanguage.fromLanguageTag(prefs.getString(KEY_ACTIVE_LANGUAGE, null))
    }.getOrNull()

  fun setStoredLanguage(context: Context, language: HandwritingLanguage) {
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACTIVE_LANGUAGE, language.languageTag)
        .apply()
    }
  }

  /**
   * Resolves the active handwriting language:
   * - If exactly one model is downloaded, always use that single language.
   * - Otherwise honor the user's persisted handwriting language (independent of app language).
   * - Only on initial launch (no stored choice yet), pick based on the app's current language.
   */
  fun resolveActiveLanguage(
    isAppPersian: Boolean,
    downloadedLanguages: Set<HandwritingLanguage>,
    storedLanguage: HandwritingLanguage?,
  ): HandwritingLanguage {
    if (downloadedLanguages.size == 1) {
      return downloadedLanguages.first()
    }
    if (storedLanguage != null && (downloadedLanguages.isEmpty() || storedLanguage in downloadedLanguages)) {
      return storedLanguage
    }
    val initialFromApp =
      if (isAppPersian) HandwritingLanguage.PERSIAN else HandwritingLanguage.ENGLISH
    if (downloadedLanguages.isEmpty() || initialFromApp in downloadedLanguages) {
      return initialFromApp
    }
    return downloadedLanguages.first()
  }
}

internal data class HandwritingStrokePoint(
  val x: Float,
  val y: Float,
  val tMs: Long,
)

internal data class HandwritingInkStroke(
  val points: List<HandwritingStrokePoint>,
)

internal enum class HandwritingModelStatus {
  CHECKING,
  DOWNLOADING,
  READY,
  UNAVAILABLE_OFFLINE,
  ERROR,
}

internal enum class HandwritingDownloadFailureKind {
  NETWORK,
  REGION_BLOCKED_403,
  OTHER,
}

internal sealed interface HandwritingModelDownloadState {
  data object Idle : HandwritingModelDownloadState

  data object Checking : HandwritingModelDownloadState

  data class ConfirmRequired(
    val availableLanguages: List<HandwritingLanguage> = listOf(HandwritingLanguage.ENGLISH),
    val selectedLanguages: Set<HandwritingLanguage> = availableLanguages.toSet(),
    val sourceLabel: String =
      if (selectedLanguages.size == 1) selectedLanguages.first().sourceLabel
      else HandwritingModelFormatter.EN_US_MODEL_SOURCE_LABEL,
    val estimatedSizeBytes: Long =
      selectedLanguages.sumOf { it.estimatedSizeBytes }
        .takeIf { selectedLanguages.isNotEmpty() } ?: 0L,
  ) : HandwritingModelDownloadState

  data class Downloading(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long?,
    val progressFraction: Float?,
    val activeLanguage: HandwritingLanguage = HandwritingLanguage.ENGLISH,
    val queueIndex: Int = 1,
    val queueTotal: Int = 1,
  ) : HandwritingModelDownloadState

  data class Installing(
    val activeLanguage: HandwritingLanguage = HandwritingLanguage.ENGLISH,
    val queueIndex: Int = 1,
    val queueTotal: Int = 1,
  ) : HandwritingModelDownloadState

  data class Complete(
    val downloadedLanguages: Set<HandwritingLanguage> = setOf(HandwritingLanguage.ENGLISH),
  ) : HandwritingModelDownloadState

  data class Failed(
    val reason: String? = null,
    val kind: HandwritingDownloadFailureKind = HandwritingDownloadFailureKind.NETWORK,
    val retryLanguages: List<HandwritingLanguage> = listOf(HandwritingLanguage.ENGLISH),
  ) : HandwritingModelDownloadState
}

internal object HandwritingModelFormatter {
  const val EN_US_LANGUAGE_TAG = "en-US"
  const val FA_LANGUAGE_TAG = "fa"
  const val EN_US_MODEL_SOURCE_LABEL = "Google ML Kit · en-US Digital Ink"
  const val FA_MODEL_SOURCE_LABEL = "Google ML Kit · fa Digital Ink"
  // Compressed archive size of en_us.20191208.compact.fst.zip from ML Kit's bundled manifest.json.
  const val ESTIMATED_EN_US_MODEL_BYTES = 10_457_976L
  // Approximate compressed archive size of ML Kit's fa Digital Ink model.
  const val ESTIMATED_FA_MODEL_BYTES = 10_457_976L

  fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
      safe < 1024L -> "$safe B"
      safe < 1024L * 1024L -> {
        val kb = safe / 1024.0
        if (kb >= 100.0) String.format(Locale.US, "%.0f KB", kb)
        else String.format(Locale.US, "%.1f KB", kb)
      }
      safe < 1024L * 1024L * 1024L -> {
        val mb = safe / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f MB", mb)
      }
      else -> {
        val gb = safe / (1024.0 * 1024.0 * 1024.0)
        String.format(Locale.US, "%.2f GB", gb)
      }
    }
  }

  fun formatSpeed(bytesPerSec: Long): String = formatBytes(bytesPerSec.coerceAtLeast(0L))

  fun computeProgressFraction(downloadedBytes: Long, totalBytes: Long): Float? {
    if (totalBytes <= 0L) return null
    return (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
  }
}

internal object HandwritingModelDownloadController {
  private const val POLL_INTERVAL_MS = 200L

  @Volatile
  private var isMlKitInitialized: Boolean = false

  /**
   * Lazily initializes ML Kit on first handwriting access (because `MlKitInitProvider` is removed
   * from the manifest so ML Kit never runs before `Application.onCreate()` or crashes background
   * processes at startup).
   */
  fun ensureMlKitInitialized(context: Context): Boolean {
    if (isMlKitInitialized) return true
    synchronized(this) {
      if (isMlKitInitialized) return true
      val appContext = context.applicationContext
      return runCatching {
        MlKit.initialize(appContext)
        isMlKitInitialized = true
        true
      }.getOrElse { error ->
        val alreadyInit =
          error is IllegalStateException &&
            error.message?.contains("already initialized", ignoreCase = true) == true
        if (alreadyInit) {
          isMlKitInitialized = true
          true
        } else {
          false
        }
      }
    }
  }

  fun createModel(language: HandwritingLanguage): DigitalInkRecognitionModel? {
    val id =
      runCatching {
        DigitalInkRecognitionModelIdentifier.fromLanguageTag(language.languageTag)
      }.getOrNull() ?: return null
    return runCatching { DigitalInkRecognitionModel.builder(id).build() }.getOrNull()
  }

  fun classifyFailure(error: Throwable?, message: String? = null): HandwritingDownloadFailureKind {
    val combined = buildString {
      if (!message.isNullOrBlank()) {
        append(message).append(' ')
      }
      var current: Throwable? = error
      var depth = 0
      while (current != null && depth < 8) {
        current.message?.let { append(it).append(' ') }
        append(current::class.java.simpleName).append(' ')
        current = current.cause
        depth++
      }
    }.lowercase(Locale.US)

    val is403OrRegion =
      Regex("""\b403\b""").containsMatchIn(combined) ||
        combined.contains("forbidden") ||
        combined.contains("permission_denied") ||
        combined.contains("permission denied") ||
        combined.contains("access denied") ||
        combined.contains("region") ||
        combined.contains("country") ||
        combined.contains("unsupported location") ||
        combined.contains("not available in your") ||
        combined.contains("blocked") ||
        combined.contains("geo")
    if (is403OrRegion) {
      return HandwritingDownloadFailureKind.REGION_BLOCKED_403
    }

    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 8) {
      val className = current::class.java.name.lowercase(Locale.US)
      if (
        current is java.net.UnknownHostException ||
          current is java.net.ConnectException ||
          current is java.net.SocketTimeoutException ||
          current is java.net.SocketException ||
          current is java.net.NoRouteToHostException ||
          current is javax.net.ssl.SSLException ||
          current is java.io.InterruptedIOException ||
          current is java.io.IOException ||
          className.contains("network") ||
          className.contains("timeout")
      ) {
        return HandwritingDownloadFailureKind.NETWORK
      }
      current = current.cause
      depth++
    }

    val looksLikeNetwork =
      combined.contains("network") ||
        combined.contains("internet") ||
        combined.contains("offline") ||
        combined.contains("timeout") ||
        combined.contains("timed out") ||
        combined.contains("unreachable") ||
        combined.contains("resolve host") ||
        combined.contains("connection") ||
        combined.contains("socket") ||
        combined.contains("dns") ||
        combined.contains("ssl")
    return if (looksLikeNetwork) {
      HandwritingDownloadFailureKind.NETWORK
    } else {
      HandwritingDownloadFailureKind.OTHER
    }
  }

  fun checkModelStatus(
    context: Context,
    language: HandwritingLanguage,
    onResult: (Result<Boolean>) -> Unit,
  ) {
    if (!ensureMlKitInitialized(context)) {
      onResult(Result.failure(IllegalStateException("ML Kit initialization failed")))
      return
    }
    val targetModel = createModel(language)
    val manager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
    if (targetModel == null || manager == null) {
      onResult(Result.failure(IllegalStateException("Model manager unavailable")))
      return
    }
    runCatching {
      manager
        .isModelDownloaded(targetModel)
        .addOnSuccessListener { downloaded -> onResult(Result.success(downloaded)) }
        .addOnFailureListener { error -> onResult(Result.failure(error)) }
    }.onFailure { error ->
      onResult(Result.failure(error))
    }
  }

  fun checkAllModelStatuses(
    context: Context,
    onResult: (Result<Map<HandwritingLanguage, Boolean>>) -> Unit,
  ) {
    if (!ensureMlKitInitialized(context)) {
      onResult(Result.failure(IllegalStateException("ML Kit initialization failed")))
      return
    }
    val languages = HandwritingLanguage.entries
    val results = mutableMapOf<HandwritingLanguage, Boolean>()
    var firstFailure: Throwable? = null
    var completedCount = 0

    for (language in languages) {
      checkModelStatus(context, language) { result ->
        result
          .onSuccess { downloaded -> results[language] = downloaded }
          .onFailure { error ->
            if (firstFailure == null) firstFailure = error
            results[language] = false
          }
        completedCount++
        if (completedCount == languages.size) {
          val failure = firstFailure
          if (results.values.any { it } || failure == null) {
            onResult(Result.success(results.toMap()))
          } else {
            onResult(Result.failure(failure))
          }
        }
      }
    }
  }

  fun checkEnglishModelStatus(context: Context, onResult: (Result<Boolean>) -> Unit) {
    checkModelStatus(context, HandwritingLanguage.ENGLISH, onResult)
  }

  fun isEnglishModelDownloaded(context: Context, onResult: (Boolean) -> Unit) {
    checkEnglishModelStatus(context) { result -> onResult(result.getOrDefault(false)) }
  }

  fun deleteModel(
    context: Context,
    language: HandwritingLanguage,
    onResult: (Boolean) -> Unit,
  ) {
    if (!ensureMlKitInitialized(context)) {
      onResult(false)
      return
    }
    val targetModel = createModel(language)
    val manager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
    if (targetModel == null || manager == null) {
      onResult(false)
      return
    }
    runCatching {
      manager
        .deleteDownloadedModel(targetModel)
        .addOnSuccessListener { onResult(true) }
        .addOnFailureListener { onResult(false) }
    }.onFailure {
      onResult(false)
    }
  }

  fun deleteEnglishModel(context: Context, onResult: (Boolean) -> Unit) {
    deleteModel(context, HandwritingLanguage.ENGLISH, onResult)
  }

  suspend fun downloadEnglishModel(
    context: Context,
    onState: (HandwritingModelDownloadState) -> Unit,
  ) {
    downloadModels(context, listOf(HandwritingLanguage.ENGLISH), onState)
  }

  /**
   * Downloads and installs one or more ML Kit Digital Ink models sequentially via
   * [RemoteModelManager.download], reporting live progress and speed per model.
   */
  suspend fun downloadModels(
    context: Context,
    languages: List<HandwritingLanguage>,
    onState: (HandwritingModelDownloadState) -> Unit,
  ) {
    val queue = languages.distinct()
    if (queue.isEmpty()) return

    if (!ensureMlKitInitialized(context)) {
      onState(
        HandwritingModelDownloadState.Failed(
          reason = "ML Kit initialization failed",
          kind = HandwritingDownloadFailureKind.OTHER,
          retryLanguages = queue,
        )
      )
      return
    }

    val downloaded = mutableSetOf<HandwritingLanguage>()
    for ((idx, language) in queue.withIndex()) {
      val result =
        downloadSingleModel(
          context = context,
          language = language,
          queueIndex = idx + 1,
          queueTotal = queue.size,
          onState = onState,
        )
      if (result.isSuccess) {
        downloaded.add(language)
      } else {
        val error = result.exceptionOrNull()
        onState(
          HandwritingModelDownloadState.Failed(
            reason = error?.localizedMessage,
            kind = classifyFailure(error, error?.localizedMessage),
            retryLanguages = queue.drop(idx),
          )
        )
        return
      }
    }
    onState(HandwritingModelDownloadState.Complete(downloaded.toSet()))
  }

  private suspend fun downloadSingleModel(
    context: Context,
    language: HandwritingLanguage,
    queueIndex: Int,
    queueTotal: Int,
    onState: (HandwritingModelDownloadState) -> Unit,
  ): Result<Unit> = coroutineScope {
    val targetModel = createModel(language)
    val manager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
    if (targetModel == null || manager == null) {
      return@coroutineScope Result.failure(IllegalStateException("Model manager unavailable"))
    }

    val estimatedTotalBytes = language.estimatedSizeBytes
    val uid = Process.myUid()
    val baselineRxBytes =
      runCatching { TrafficStats.getUidRxBytes(uid) }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
    val useTrafficStats =
      baselineRxBytes != TrafficStats.UNSUPPORTED.toLong() && baselineRxBytes >= 0L

    val downloadManager =
      if (useTrafficStats) null
      else runCatching { context.applicationContext.getSystemService(DownloadManager::class.java) }.getOrNull()
    val preExistingIds =
      if (useTrafficStats) emptySet()
      else withContext(Dispatchers.IO) { queryExistingDownloadIds(downloadManager) }

    onState(
      HandwritingModelDownloadState.Downloading(
        downloadedBytes = 0L,
        totalBytes = estimatedTotalBytes,
        speedBytesPerSec = null,
        progressFraction = 0f,
        activeLanguage = language,
        queueIndex = queueIndex,
        queueTotal = queueTotal,
      )
    )

    val pollJob =
      launch(Dispatchers.IO) {
        if (useTrafficStats) {
          var lastRxBytes = baselineRxBytes
          var lastByteChangeMs = SystemClock.elapsedRealtime()
          var lastSampleMs = lastByteChangeMs
          var smoothedSpeedBps = 0.0
          var hasSpeedSample = false
          var enteredInstalling = false

          while (isActive) {
            delay(250L)
            val currentRx = runCatching { TrafficStats.getUidRxBytes(uid) }.getOrDefault(-1L)
            if (currentRx < 0L) continue
            val nowMs = SystemClock.elapsedRealtime()
            val downloaded = (currentRx - baselineRxBytes).coerceAtLeast(0L)
            val deltaBytes = (currentRx - lastRxBytes).coerceAtLeast(0L)

            if (deltaBytes > 0L) {
              val dtMs = (nowMs - lastSampleMs).coerceAtLeast(1L)
              val instantBps = (deltaBytes * 1000.0) / dtMs.toDouble()
              smoothedSpeedBps =
                if (!hasSpeedSample) instantBps
                else (smoothedSpeedBps * 0.60) + (instantBps * 0.40)
              hasSpeedSample = true
              lastRxBytes = currentRx
              lastSampleMs = nowMs
              lastByteChangeMs = nowMs
            }

            val stallMs = nowMs - lastByteChangeMs
            val effectiveSpeedBps =
              when {
                !hasSpeedSample || smoothedSpeedBps <= 1.0 -> null
                stallMs > 2_500L -> null
                else -> smoothedSpeedBps.toLong()
              }

            val nextState =
              if (downloaded >= estimatedTotalBytes && stallMs > 400L) {
                enteredInstalling = true
                HandwritingModelDownloadState.Installing(
                  activeLanguage = language,
                  queueIndex = queueIndex,
                  queueTotal = queueTotal,
                )
              } else if (enteredInstalling) {
                HandwritingModelDownloadState.Installing(
                  activeLanguage = language,
                  queueIndex = queueIndex,
                  queueTotal = queueTotal,
                )
              } else {
                val fraction =
                  HandwritingModelFormatter.computeProgressFraction(downloaded, estimatedTotalBytes)
                    ?.coerceAtMost(0.98f)
                HandwritingModelDownloadState.Downloading(
                  downloadedBytes = downloaded.coerceAtMost(estimatedTotalBytes),
                  totalBytes = estimatedTotalBytes,
                  speedBytesPerSec = effectiveSpeedBps,
                  progressFraction = fraction,
                  activeLanguage = language,
                  queueIndex = queueIndex,
                  queueTotal = queueTotal,
                )
              }
            withContext(Dispatchers.Main) { onState(nextState) }
          }
        } else {
          var trackedId: Long? = null
          var prevBytes = 0L
          var prevSampleMs = SystemClock.elapsedRealtime()
          var smoothedSpeedBps = 0.0
          var hasSpeedSample = false

          while (isActive) {
            delay(POLL_INTERVAL_MS)
            val snapshot =
              queryActiveModelDownload(
                downloadManager = downloadManager,
                preExistingIds = preExistingIds,
                trackedId = trackedId,
              )
            if (snapshot != null) {
              trackedId = snapshot.id
              val nowMs = SystemClock.elapsedRealtime()
              val dtMs = (nowMs - prevSampleMs).coerceAtLeast(1L)
              val deltaBytes = (snapshot.downloadedBytes - prevBytes).coerceAtLeast(0L)
              if (snapshot.downloadedBytes > prevBytes) {
                val instantBps = (deltaBytes * 1000.0) / dtMs.toDouble()
                smoothedSpeedBps =
                  if (!hasSpeedSample) instantBps
                  else (smoothedSpeedBps * 0.65) + (instantBps * 0.35)
                hasSpeedSample = true
                prevBytes = snapshot.downloadedBytes
                prevSampleMs = nowMs
              }

              val total = if (snapshot.totalBytes > 0L) snapshot.totalBytes else estimatedTotalBytes
              val isInstalling =
                snapshot.status == DownloadManager.STATUS_SUCCESSFUL ||
                  (total > 0L && snapshot.downloadedBytes >= total)

              val nextState =
                if (isInstalling) {
                  HandwritingModelDownloadState.Installing(
                    activeLanguage = language,
                    queueIndex = queueIndex,
                    queueTotal = queueTotal,
                  )
                } else {
                  HandwritingModelDownloadState.Downloading(
                    downloadedBytes = snapshot.downloadedBytes,
                    totalBytes = total,
                    speedBytesPerSec =
                      if (hasSpeedSample && smoothedSpeedBps > 1.0) smoothedSpeedBps.toLong()
                      else null,
                    progressFraction =
                      HandwritingModelFormatter.computeProgressFraction(
                        snapshot.downloadedBytes,
                        total,
                      ),
                    activeLanguage = language,
                    queueIndex = queueIndex,
                    queueTotal = queueTotal,
                  )
                }
              withContext(Dispatchers.Main) { onState(nextState) }
            }
          }
        }
      }

    try {
      val result =
        suspendCancellableCoroutine<Result<Unit>> { cont ->
          runCatching {
            val conditions = DownloadConditions.Builder().build()
            manager
              .download(targetModel, conditions)
              .addOnSuccessListener {
                if (cont.isActive) cont.resume(Result.success(Unit))
              }
              .addOnFailureListener { error ->
                if (cont.isActive) cont.resume(Result.failure(error))
              }
          }.onFailure { error ->
            if (cont.isActive) cont.resume(Result.failure(error))
          }
        }
      pollJob.cancel()
      result
    } catch (cancel: CancellationException) {
      withContext(NonCancellable) { pollJob.cancel() }
      throw cancel
    }
  }

  private data class DownloadRowSnapshot(
    val id: Long,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: Int,
  )

  private fun queryExistingDownloadIds(downloadManager: DownloadManager?): Set<Long> {
    if (downloadManager == null) return emptySet()
    val ids = mutableSetOf<Long>()
    runCatching {
      val query = DownloadManager.Query()
      downloadManager.query(query)?.use { cursor ->
        val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
        if (idCol >= 0) {
          while (cursor.moveToNext()) {
            ids.add(cursor.getLong(idCol))
          }
        }
      }
    }
    return ids
  }

  private fun queryActiveModelDownload(
    downloadManager: DownloadManager?,
    preExistingIds: Set<Long>,
    trackedId: Long?,
  ): DownloadRowSnapshot? {
    if (downloadManager == null) return null
    return runCatching {
      val query =
        if (trackedId != null) {
          DownloadManager.Query().setFilterById(trackedId)
        } else {
          DownloadManager.Query()
            .setFilterByStatus(
              DownloadManager.STATUS_PENDING or
                DownloadManager.STATUS_RUNNING or
                DownloadManager.STATUS_PAUSED or
                DownloadManager.STATUS_SUCCESSFUL
            )
        }
      downloadManager.query(query)?.use { cursor ->
        val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
        val dlCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
        val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
        val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_URI)
        if (idCol < 0 || dlCol < 0 || totalCol < 0 || statusCol < 0) return@use null

        var bestMatch: DownloadRowSnapshot? = null
        var bestScore = -1
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          if (trackedId == null && id in preExistingIds) continue
          val status = cursor.getInt(statusCol)
          val downloaded = cursor.getLong(dlCol).coerceAtLeast(0L)
          val total = cursor.getLong(totalCol).coerceAtLeast(0L)
          val title = if (titleCol >= 0) cursor.getString(titleCol).orEmpty().lowercase(Locale.US) else ""
          val uri = if (uriCol >= 0) cursor.getString(uriCol).orEmpty().lowercase(Locale.US) else ""
          val score =
            when {
              trackedId != null && id == trackedId -> 100
              uri.contains("mlkit") || uri.contains("digitalink") || uri.contains("digital_ink") -> 90
              title.contains("mlkit") || title.contains("digital ink") || title.contains("handwriting") -> 80
              title.contains("en") || uri.contains("en-us") || uri.contains("model") -> 40
              status == DownloadManager.STATUS_RUNNING -> 20
              else -> 10
            }
          if (score > bestScore) {
            bestScore = score
            bestMatch = DownloadRowSnapshot(id, downloaded, total, status)
          }
        }
        bestMatch
      }
    }.getOrNull()
  }
}

internal object HandwritingTextFormatter {
  private val ALLOWED_PUNCTUATION =
    setOf(
      '.', ',', '!', '?', ':', ';', '-', '\'', '"', '(', ')', '[', ']', '/', '&', '@', '#', '$',
      '%', '+', '=', '*', '_', '~', '`', '^',
    )

  private val ALLOWED_PERSIAN_PUNCTUATION =
    ALLOWED_PUNCTUATION + setOf('،', '؛', '؟', '«', '»', '٬', '٫', '٪')

  private val NO_LEADING_SPACE_CHARS =
    setOf('.', ',', '!', '?', ':', ';', ')', ']', '%', '"', '\'', '،', '؛', '؟', '»', '٪')

  private val NO_TRAILING_SPACE_CHARS =
    setOf(' ', '\n', '\t', '(', '[', '"', '/', '-', '«')

  fun normalizeHandwritingText(
    raw: String,
    language: HandwritingLanguage = HandwritingLanguage.ENGLISH,
  ): String =
    when (language) {
      HandwritingLanguage.ENGLISH -> normalizeEnglishHandwritingText(raw)
      HandwritingLanguage.PERSIAN -> normalizePersianHandwritingText(raw)
    }

  /**
   * Filters a raw ML Kit recognition candidate strictly to English (ASCII letters, digits,
   * whitespace, and common English punctuation).
   */
  fun normalizeEnglishHandwritingText(raw: String): String {
    if (raw.isBlank()) return ""
    val cursiveNormalized = FreeCanvasMathEngine.normalizeCursiveMathLetters(raw)
    val filtered = buildString(cursiveNormalized.length) {
      for (ch in cursiveNormalized) {
        val mapped =
          when (ch) {
            '\u2018', '\u2019' -> '\''
            '\u201C', '\u201D' -> '"'
            '\u2013', '\u2014' -> '-'
            '\u2026' -> {
              append("...")
              continue
            }
            else -> ch
          }
        if (
          mapped in 'a'..'z' ||
            mapped in 'A'..'Z' ||
            mapped in '0'..'9' ||
            mapped == ' ' ||
            mapped in ALLOWED_PUNCTUATION
        ) {
          append(mapped)
        } else if (mapped.isWhitespace()) {
          append(' ')
        }
      }
    }
    return filtered.replace(Regex("\\s+"), " ").trim()
  }

  /**
   * Normalizes a raw ML Kit candidate for English math detection while preserving math operators,
   * Unicode symbols (`×`, `÷`, `−`, `√`, `π`, superscript digits), letters, digits, and parens.
   */
  fun normalizeMathHandwritingText(raw: String): String {
    if (raw.isBlank()) return ""
    val preCleaned = FreeCanvasMathEngine.normalizeCursiveMathLetters(raw)
    val withSuperscripts = FreeCanvasMathEngine.collapseUnicodeSuperscriptRuns(preCleaned)
    val filtered = buildString(withSuperscripts.length + 4) {
      for (ch in withSuperscripts) {
        when (ch) {
          '\u2018', '\u2019', '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF' -> Unit
          '×' -> append('×')
          '✕', '✖', '·', '⋅', '∗' -> append('*')
          '÷', '∕', '⁄' -> append('/')
          '−', '–', '—', '‐', '‑', '‒' -> append('-')
          '√' -> append("sqrt")
          'π', 'Π' -> append("pi")
          '（', '［', '｛', '[', '{' -> append('(')
          '）', '］', '｝', ']', '}' -> append(')')
          '＝' -> append('=')
          else -> {
            if (
              ch in 'a'..'z' ||
                ch in 'A'..'Z' ||
                ch in '0'..'9' ||
                ch in charArrayOf('+', '-', '*', '/', '^', '(', ')', '.', '=', ' ')
            ) {
              append(ch)
            } else if (ch.isWhitespace()) {
              append(' ')
            }
          }
        }
      }
    }
    val compacted = filtered.replace(Regex("\\s+"), "").trim()
    return FreeCanvasMathEngine.normalizeMathInput(compacted, allowNamedFunctions = true)
  }

  /**
   * Filters a raw ML Kit Persian recognition candidate to Persian/Arabic script, ZWNJ, digits,
   * whitespace, and Persian/common punctuation.
   */
  fun normalizePersianHandwritingText(raw: String): String {
    if (raw.isBlank()) return ""
    val looksLikeMath =
      raw.any { it == '=' || it == '+' || it == '×' || it == '÷' || it == '^' || it == '/' || it == '*' }
    val filtered = buildString(raw.length) {
      for (ch in raw) {
        val mapped =
          when (ch) {
            '\u2018', '\u2019' -> '\''
            '\u201C', '\u201D' -> '"'
            '\u2013', '\u2014' -> '-'
            '\u2026' -> {
              append("...")
              continue
            }
            ',' -> if (looksLikeMath) ',' else '،'
            ';' -> if (looksLikeMath) ';' else '؛'
            '?' -> if (looksLikeMath) '?' else '؟'
            else -> ch
          }
        val isPersianOrArabicScript =
          mapped in '\u0600'..'\u06FF' ||
            mapped in '\u0750'..'\u077F' ||
            mapped in '\u08A0'..'\u08FF' ||
            mapped in '\uFB50'..'\uFDFF' ||
            mapped in '\uFE70'..'\uFEFF'
        val isZwnj = mapped == '\u200C'
        val isDigit = mapped in '0'..'9' || mapped in '\u06F0'..'\u06F9' || mapped in '\u0660'..'\u0669'
        if (
          isPersianOrArabicScript ||
            isZwnj ||
            isDigit ||
            mapped == ' ' ||
            mapped in ALLOWED_PERSIAN_PUNCTUATION
        ) {
          append(mapped)
        } else if (mapped.isWhitespace()) {
          append(' ')
        }
      }
    }
    return filtered.replace(Regex("[ \\t\\r\\n]+"), " ").trim()
  }

  /**
   * Appends recognized words or punctuation into [existing] using natural spacing for [language]
   * (no space before closing punctuation or immediately after a newline).
   */
  fun appendRecognizedWordWithSpacing(
    existing: String,
    incoming: String,
    language: HandwritingLanguage = HandwritingLanguage.ENGLISH,
  ): String {
    val cleanIncoming = normalizeHandwritingText(incoming, language)
    if (cleanIncoming.isEmpty()) return existing
    if (existing.isEmpty()) return cleanIncoming
    val lastChar = existing.last()
    val firstIncoming = cleanIncoming.first()
    val attachDirectly =
      lastChar in NO_TRAILING_SPACE_CHARS || firstIncoming in NO_LEADING_SPACE_CHARS
    return if (attachDirectly) {
      existing + cleanIncoming
    } else {
      "$existing $cleanIncoming"
    }
  }

  /**
   * Removes the last character from [existing].
   */
  fun removeLastChar(existing: String): String =
    if (existing.isEmpty()) "" else existing.dropLast(1)
}

internal object HandwritingCheckboxGestureDetector {
  /**
   * Detects a single hand-drawn closed (or slightly gapped/imperfect) square or rounded square
   * stroke (intended to be drawn on an empty textbox before the first character to enable
   * checkbox-every-line mode).
   */
  fun isSquareOrRoundedSquare(stroke: HandwritingInkStroke): Boolean {
    val pts = stroke.points
    if (pts.size < 5) return false

    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var pathLen = 0f
    var signedAreaSum = 0.0

    for (i in pts.indices) {
      val p = pts[i]
      if (!p.x.isFinite() || !p.y.isFinite()) return false
      if (p.x < minX) minX = p.x
      if (p.x > maxX) maxX = p.x
      if (p.y < minY) minY = p.y
      if (p.y > maxY) maxY = p.y
      if (i > 0) {
        val prev = pts[i - 1]
        pathLen += hypot(p.x - prev.x, p.y - prev.y)
        signedAreaSum += prev.x.toDouble() * p.y.toDouble() - p.x.toDouble() * prev.y.toDouble()
      }
    }
    // Close shoelace polygon for area estimate
    val first = pts.first()
    val last = pts.last()
    signedAreaSum += last.x.toDouble() * first.y.toDouble() - first.x.toDouble() * last.y.toDouble()

    val w = maxX - minX
    val h = maxY - minY
    val minSide = min(w, h)
    val maxSide = max(w, h)
    if (minSide < 20f || maxSide <= 0f) return false

    val aspectRatio = minSide / maxSide
    if (aspectRatio < 0.48f) return false

    val diag = hypot(w, h)
    if (diag <= 0f) return false

    // Allow small gaps or slight overshoot where the stroke finishes near its start.
    val endGap = hypot(last.x - first.x, last.y - first.y)
    if (endGap > diag * 0.48f) return false

    // Path length must be reasonably close to the bounding rectangle perimeter (filters lines & scribbles).
    val bboxPerimeter = 2f * (w + h)
    val perimeterRatio = pathLen / bboxPerimeter
    if (perimeterRatio < 0.62f || perimeterRatio > 1.85f) return false

    // Distinguish squares / rounded squares (including slightly gapped or wobbly ones) from circles / ovals.
    // A circle fills ~0.785 of its bbox with all 4 corners ~0.1464*diag away and mean edge dist ~0.095.
    // An imperfect/gapped square still has 3 corners close to bbox corners and lower mean corner/edge distances.
    val bboxArea = (w.toDouble() * h.toDouble()).coerceAtLeast(1.0)
    val areaRatio = (abs(signedAreaSum) * 0.5) / bboxArea
    if (areaRatio < 0.68) return false

    val corners =
      arrayOf(
        minX to minY,
        maxX to minY,
        maxX to maxY,
        minX to maxY,
      )
    val cornerDistRatios =
      FloatArray(4) { idx ->
        val (cx, cy) = corners[idx]
        var bestCornerDist = Float.POSITIVE_INFINITY
        for (p in pts) {
          val d = hypot(p.x - cx, p.y - cy)
          if (d < bestCornerDist) bestCornerDist = d
        }
        bestCornerDist / diag
      }.sorted()

    val thirdCornerDistRatio = cornerDistRatios[2]
    val maxCornerDistRatio = cornerDistRatios[3]
    val meanCornerDistRatio = cornerDistRatios.average().toFloat()
    if (thirdCornerDistRatio > 0.122f) return false
    if (maxCornerDistRatio > 0.24f) return false
    if (meanCornerDistRatio > 0.118f) return false

    // Ensure points hug the four bounding-box edges on average.
    var edgeDistSum = 0f
    for (p in pts) {
      val dLeft = p.x - minX
      val dRight = maxX - p.x
      val dTop = p.y - minY
      val dBottom = maxY - p.y
      edgeDistSum += min(min(dLeft, dRight), min(dTop, dBottom))
    }
    val meanEdgeDistRatio = (edgeDistSum / pts.size) / sqrt(w * h)
    if (meanEdgeDistRatio > 0.092f) return false
    if (areaRatio < 0.80 && (meanCornerDistRatio > 0.105f || meanEdgeDistRatio > 0.080f)) {
      return false
    }
    return true
  }
}

internal interface HandwritingRecognizerEngine {
  fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit)
  suspend fun recognize(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
    preContext: String,
  ): String?
  suspend fun recognizeMathCandidates(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
  ): List<String> = listOfNotNull(recognize(strokes, writingAreaWidth, writingAreaHeight, ""))
  fun close()
}

internal open class MlKitHandwritingEngine(
  private val context: Context? = null,
  val language: HandwritingLanguage = HandwritingLanguage.ENGLISH,
) : HandwritingRecognizerEngine {
  private val modelIdentifier: DigitalInkRecognitionModelIdentifier? by lazy {
    if (context != null) HandwritingModelDownloadController.ensureMlKitInitialized(context)
    runCatching {
      DigitalInkRecognitionModelIdentifier.fromLanguageTag(language.languageTag)
    }.getOrNull()
  }

  private val model: DigitalInkRecognitionModel? by lazy {
    modelIdentifier?.let { id ->
      runCatching { DigitalInkRecognitionModel.builder(id).build() }.getOrNull()
    }
  }

  private val remoteModelManager: RemoteModelManager? by lazy {
    if (context != null) HandwritingModelDownloadController.ensureMlKitInitialized(context)
    runCatching { RemoteModelManager.getInstance() }.getOrNull()
  }

  @Volatile
  private var recognizer: DigitalInkRecognizer? = null

  @Volatile
  private var isClosed: Boolean = false

  /**
   * Checks whether the local `en-US` model is already installed without silently starting a
   * download; model downloads must go through the user-confirmed download popup.
   */
  override fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit) {
    val targetModel = model
    val manager = remoteModelManager
    if (targetModel == null || manager == null) {
      onStatus(HandwritingModelStatus.ERROR)
      return
    }
    if (isClosed) return
    onStatus(HandwritingModelStatus.CHECKING)
    runCatching {
      manager
        .isModelDownloaded(targetModel)
        .addOnSuccessListener { downloaded ->
          if (isClosed) return@addOnSuccessListener
          if (downloaded) {
            ensureRecognizerInstance(targetModel)
            onStatus(HandwritingModelStatus.READY)
          } else {
            onStatus(HandwritingModelStatus.UNAVAILABLE_OFFLINE)
          }
        }
        .addOnFailureListener {
          if (isClosed) return@addOnFailureListener
          onStatus(HandwritingModelStatus.UNAVAILABLE_OFFLINE)
        }
    }.onFailure {
      onStatus(HandwritingModelStatus.ERROR)
    }
  }

  private fun ensureRecognizerInstance(targetModel: DigitalInkRecognitionModel): DigitalInkRecognizer? {
    recognizer?.let { return it }
    val created =
      runCatching {
        val options = DigitalInkRecognizerOptions.builder(targetModel).build()
        DigitalInkRecognition.getClient(options)
      }.getOrNull()
    recognizer = created
    return created
  }

  override suspend fun recognize(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
    preContext: String,
  ): String? {
    val targetModel = model ?: return null
    val activeRecognizer = ensureRecognizerInstance(targetModel) ?: return null
    val ink = buildInk(strokes) ?: return null
    val context =
      runCatching {
        RecognitionContext.builder()
          .setWritingArea(
            WritingArea(
              writingAreaWidth.coerceAtLeast(1f),
              writingAreaHeight.coerceAtLeast(1f),
            )
          )
          .setPreContext(preContext.takeLast(24))
          .build()
      }.getOrNull()

    return suspendCancellableCoroutine { cont ->
      runCatching {
        val task =
          if (context != null) {
            activeRecognizer.recognize(ink, context)
          } else {
            activeRecognizer.recognize(ink)
          }
        task
          .addOnSuccessListener { result ->
            if (!cont.isActive) return@addOnSuccessListener
            val best =
              result.candidates
                .asSequence()
                .map { HandwritingTextFormatter.normalizeHandwritingText(it.text, language) }
                .firstOrNull { it.isNotEmpty() }
            cont.resume(best)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }.onFailure {
        if (cont.isActive) cont.resume(null)
      }
    }
  }

  override suspend fun recognizeMathCandidates(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
  ): List<String> {
    val targetModel = model ?: return emptyList()
    val activeRecognizer = ensureRecognizerInstance(targetModel) ?: return emptyList()
    val ink = buildInk(strokes) ?: return emptyList()
    val context =
      runCatching {
        RecognitionContext.builder()
          .setWritingArea(
            WritingArea(
              writingAreaWidth.coerceAtLeast(1f),
              writingAreaHeight.coerceAtLeast(1f),
            )
          )
          .setPreContext("")
          .build()
      }.getOrNull()

    return suspendCancellableCoroutine { cont ->
      runCatching {
        val task =
          if (context != null) {
            activeRecognizer.recognize(ink, context)
          } else {
            activeRecognizer.recognize(ink)
          }
        task
          .addOnSuccessListener { result ->
            if (!cont.isActive) return@addOnSuccessListener
            val candidates =
              result.candidates
                .asSequence()
                .map { HandwritingTextFormatter.normalizeMathHandwritingText(it.text) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
                .toList()
            cont.resume(candidates)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(emptyList())
          }
      }.onFailure {
        if (cont.isActive) cont.resume(emptyList())
      }
    }
  }

  private fun buildInk(strokes: List<HandwritingInkStroke>): Ink? {
    val builder = Ink.builder()
    var strokeCount = 0
    for (stroke in strokes) {
      if (stroke.points.isEmpty()) continue
      val strokeBuilder = Ink.Stroke.builder()
      for (pt in stroke.points) {
        strokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, pt.tMs))
      }
      builder.addStroke(strokeBuilder.build())
      strokeCount++
    }
    return if (strokeCount > 0) builder.build() else null
  }

  override fun close() {
    isClosed = true
    runCatching { recognizer?.close() }
    recognizer = null
  }
}
