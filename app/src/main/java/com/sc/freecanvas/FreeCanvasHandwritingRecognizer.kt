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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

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
    val sourceLabel: String = HandwritingModelFormatter.EN_US_MODEL_SOURCE_LABEL,
    val estimatedSizeBytes: Long = HandwritingModelFormatter.ESTIMATED_EN_US_MODEL_BYTES,
  ) : HandwritingModelDownloadState

  data class Downloading(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long?,
    val progressFraction: Float?,
  ) : HandwritingModelDownloadState

  data object Installing : HandwritingModelDownloadState

  data object Complete : HandwritingModelDownloadState

  data class Failed(
    val reason: String? = null,
    val kind: HandwritingDownloadFailureKind = HandwritingDownloadFailureKind.NETWORK,
  ) : HandwritingModelDownloadState
}

internal object HandwritingModelFormatter {
  const val EN_US_LANGUAGE_TAG = "en-US"
  const val EN_US_MODEL_SOURCE_LABEL = "Google ML Kit · en-US Digital Ink"
  // Compressed archive size of en_us.20191208.compact.fst.zip from ML Kit's bundled manifest.json.
  const val ESTIMATED_EN_US_MODEL_BYTES = 10_457_976L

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

  private fun createModel(): DigitalInkRecognitionModel? {
    val id =
      runCatching {
        DigitalInkRecognitionModelIdentifier.fromLanguageTag(
          HandwritingModelFormatter.EN_US_LANGUAGE_TAG
        )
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

  fun checkEnglishModelStatus(context: Context, onResult: (Result<Boolean>) -> Unit) {
    if (!ensureMlKitInitialized(context)) {
      onResult(Result.failure(IllegalStateException("ML Kit initialization failed")))
      return
    }
    val targetModel = createModel()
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

  fun isEnglishModelDownloaded(context: Context, onResult: (Boolean) -> Unit) {
    checkEnglishModelStatus(context) { result -> onResult(result.getOrDefault(false)) }
  }

  fun deleteEnglishModel(context: Context, onResult: (Boolean) -> Unit) {
    if (!ensureMlKitInitialized(context)) {
      onResult(false)
      return
    }
    val targetModel = createModel()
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

  /**
   * Downloads and installs the ML Kit `en-US` Digital Ink model via [RemoteModelManager.download]
   * so the model is registered inside ML Kit's internal storage and works locally offline.
   *
   * ML Kit 19.0.0 downloads internally via WorkManager + OkHttp3 rather than Android's system
   * [DownloadManager], so live transfer speed and byte progress are tracked via
   * [TrafficStats.getUidRxBytes] against the known compressed archive size (falling back to
   * [DownloadManager] polling only when [TrafficStats] reports [TrafficStats.UNSUPPORTED]).
   */
  suspend fun downloadEnglishModel(
    context: Context,
    onState: (HandwritingModelDownloadState) -> Unit,
  ) = coroutineScope {
    if (!ensureMlKitInitialized(context)) {
      onState(
        HandwritingModelDownloadState.Failed(
          reason = "ML Kit initialization failed",
          kind = HandwritingDownloadFailureKind.OTHER,
        )
      )
      return@coroutineScope
    }
    val targetModel = createModel()
    val manager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
    if (targetModel == null || manager == null) {
      onState(
        HandwritingModelDownloadState.Failed(
          reason = "Model manager unavailable",
          kind = HandwritingDownloadFailureKind.OTHER,
        )
      )
      return@coroutineScope
    }

    val estimatedTotalBytes = HandwritingModelFormatter.ESTIMATED_EN_US_MODEL_BYTES
    val uid = Process.myUid()
    val baselineRxBytes = runCatching { TrafficStats.getUidRxBytes(uid) }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
    val useTrafficStats = baselineRxBytes != TrafficStats.UNSUPPORTED.toLong() && baselineRxBytes >= 0L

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
                HandwritingModelDownloadState.Installing
              } else if (enteredInstalling) {
                HandwritingModelDownloadState.Installing
              } else {
                val fraction =
                  HandwritingModelFormatter.computeProgressFraction(downloaded, estimatedTotalBytes)
                    ?.coerceAtMost(0.98f)
                HandwritingModelDownloadState.Downloading(
                  downloadedBytes = downloaded.coerceAtMost(estimatedTotalBytes),
                  totalBytes = estimatedTotalBytes,
                  speedBytesPerSec = effectiveSpeedBps,
                  progressFraction = fraction,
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
                  HandwritingModelDownloadState.Installing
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
      if (result.isSuccess) {
        onState(HandwritingModelDownloadState.Complete)
      } else {
        val error = result.exceptionOrNull()
        onState(
          HandwritingModelDownloadState.Failed(
            reason = error?.localizedMessage,
            kind = classifyFailure(error, error?.localizedMessage),
          )
        )
      }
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

  private val NO_LEADING_SPACE_CHARS =
    setOf('.', ',', '!', '?', ':', ';', ')', ']', '%', '"', '\'')

  private val NO_TRAILING_SPACE_CHARS =
    setOf(' ', '\n', '\t', '(', '[', '"', '/', '-')

  /**
   * Filters a raw ML Kit recognition candidate strictly to English (ASCII letters, digits,
   * whitespace, and common English punctuation).
   */
  fun normalizeEnglishHandwritingText(raw: String): String {
    if (raw.isBlank()) return ""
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
   * Appends recognized English words or punctuation into [existing] using natural English spacing
   * (no space before closing punctuation like `. , ! ? : ;`, single space between words).
   */
  fun appendRecognizedWordWithSpacing(existing: String, incoming: String): String {
    val cleanIncoming = normalizeEnglishHandwritingText(incoming)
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
   * Removes the last character (or trailing space + char cleanly) from [existing].
   */
  fun removeLastChar(existing: String): String =
    if (existing.isEmpty()) "" else existing.dropLast(1)
}

internal interface HandwritingRecognizerEngine {
  fun ensureModelReady(onStatus: (HandwritingModelStatus) -> Unit)
  suspend fun recognize(
    strokes: List<HandwritingInkStroke>,
    writingAreaWidth: Float,
    writingAreaHeight: Float,
    preContext: String,
  ): String?
  fun close()
}

internal class MlKitEnglishHandwritingEngine(
  private val context: Context? = null,
) : HandwritingRecognizerEngine {
  private val modelIdentifier: DigitalInkRecognitionModelIdentifier? by lazy {
    if (context != null) HandwritingModelDownloadController.ensureMlKitInitialized(context)
    runCatching {
      DigitalInkRecognitionModelIdentifier.fromLanguageTag(
        HandwritingModelFormatter.EN_US_LANGUAGE_TAG
      )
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
                .map { HandwritingTextFormatter.normalizeEnglishHandwritingText(it.text) }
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
