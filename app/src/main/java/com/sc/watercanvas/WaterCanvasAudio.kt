package com.sc.watercanvas

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class WaterAudioCue {
  PLAY_POPUP,
  WIN_POPUP,
  LOSS_POPUP,
}

internal object WaterCanvasAudio {
  private const val SAMPLE_RATE = 22050
  private const val MAX_MUSIC_GAIN = 0.32f
  private const val MAX_SFX_GAIN = 0.90f
  const val MUSIC_FADE_IN_SEC = 8.0f
  const val MUSIC_FADE_OUT_SEC = 8.0f

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val lock = Any()
  private var musicJob: Job? = null

  @Volatile private var desiredMusicActive: Boolean = false
  @Volatile private var currentMusicGain: Float = 0f
  @Volatile private var musicVolumeFraction: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
  @Volatile private var sfxVolumeFraction: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
  @Volatile private var predictiveBackProgress: Float = 0f

  val lastPlayedCue = AtomicReference<WaterAudioCue?>(null)
  @Volatile var isMusicDesiredActiveForTest: Boolean = false
    private set
  @Volatile var lastPredictiveBackProgressForTest: Float = 0f
    private set
  @Volatile var lastMusicVolumeForTest: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
    private set
  @Volatile var lastSfxVolumeForTest: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
    private set

  private fun isHeadlessOrTestRuntime(): Boolean =
    Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
      Build.HARDWARE.equals("robolectric", ignoreCase = true)

  fun setVolumes(musicVolume: Float, sfxVolume: Float) {
    val safeMusic = musicVolume.coerceIn(0f, 1f)
    val safeSfx = sfxVolume.coerceIn(0f, 1f)
    musicVolumeFraction = safeMusic
    sfxVolumeFraction = safeSfx
    lastMusicVolumeForTest = safeMusic
    lastSfxVolumeForTest = safeSfx
  }

  fun setPredictiveBackProgress(progress: Float) {
    val safe = progress.coerceIn(0f, 1f)
    predictiveBackProgress = safe
    lastPredictiveBackProgressForTest = safe
  }

  fun effectiveMusicGainFractionForTest(): Float =
    (currentMusicGain * (1f - predictiveBackProgress) * musicVolumeFraction).coerceIn(0f, 1f)

  fun setAmbientMusicActive(active: Boolean) {
    if (active) {
      predictiveBackProgress = 0f
      lastPredictiveBackProgressForTest = 0f
    }
    desiredMusicActive = active
    isMusicDesiredActiveForTest = active
    if (isHeadlessOrTestRuntime()) {
      currentMusicGain = if (active) 1f else 0f
      if (!active) {
        predictiveBackProgress = 0f
        lastPredictiveBackProgressForTest = 0f
      }
      return
    }
    synchronized(lock) {
      if (active && (musicJob == null || musicJob?.isActive != true)) {
        musicJob = scope.launch { runAmbientMusicLoop() }
      }
    }
  }

  fun playCue(cue: WaterAudioCue) {
    val activeSfxVol = sfxVolumeFraction
    if (activeSfxVol <= 0.001f) return
    lastPlayedCue.set(cue)
    if (isHeadlessOrTestRuntime()) return
    scope.launch { playSynthesizedCue(cue, activeSfxVol) }
  }

  fun stopAllImmediately() {
    desiredMusicActive = false
    isMusicDesiredActiveForTest = false
    currentMusicGain = 0f
    predictiveBackProgress = 0f
    lastPredictiveBackProgressForTest = 0f
    synchronized(lock) {
      musicJob?.cancel()
      musicJob = null
    }
  }

  private fun runAmbientMusicLoop() {
    val minBufBytes =
      runCatching {
          AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        }
        .getOrDefault(-1)
    if (minBufBytes <= 0) return

    val chunkSamples = 441 // 20 ms per write for click-free gain & gesture fading
    val bufferBytes = maxOf(minBufBytes, chunkSamples * 2 * 4)
    val track =
      runCatching {
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferBytes)
            .build()
        }
        .getOrNull() ?: return

    val pcmChunk = ShortArray(chunkSamples)
    // Calm pentatonic chord tones & gentle water-bell notes (Hz)
    val bassNotesHz = floatArrayOf(130.81f, 110.00f, 87.31f, 98.00f) // C3, A2, F2, G2
    val melodyNotesHz =
      floatArrayOf(329.63f, 392.00f, 440.00f, 523.25f, 392.00f, 329.63f, 293.66f, 392.00f)

    var sampleClock = 0L
    var padPhase = 0.0
    var harmPhase = 0.0
    var bellPhase = 0.0
    var bellHarmPhase = 0.0
    var gain = currentMusicGain.coerceIn(0f, 1f)
    var backMul = (1f - predictiveBackProgress).coerceIn(0f, 1f)
    var volMul = musicVolumeFraction.coerceIn(0f, 1f)
    var wasDesiredActive = desiredMusicActive
    val fadeInStep = 1f / (SAMPLE_RATE * MUSIC_FADE_IN_SEC)
    val fadeOutStep = 1f / (SAMPLE_RATE * MUSIC_FADE_OUT_SEC)
    val bassStepSamples = (SAMPLE_RATE * 3.2f).toInt()
    val bellStepSamples = (SAMPLE_RATE * 0.8f).toInt()

    try {
      track.play()
      while (scope.isActive) {
        val targetActive = desiredMusicActive
        if (wasDesiredActive && !targetActive) {
          // Fold any active predictive-back attenuation directly into fade gain on exit so audio never jumps back up
          val latchedBackMul = (1f - predictiveBackProgress).coerceIn(0f, 1f)
          gain = (gain * latchedBackMul).coerceIn(0f, 1f)
          predictiveBackProgress = 0f
          lastPredictiveBackProgressForTest = 0f
          backMul = 1f
        }
        wasDesiredActive = targetActive

        if (!targetActive && gain <= 0.0004f) {
          break
        }

        val targetBackMul = if (targetActive) (1f - predictiveBackProgress).coerceIn(0f, 1f) else 1f
        val targetVolMul = musicVolumeFraction.coerceIn(0f, 1f)

        for (i in 0 until chunkSamples) {
          gain =
            if (targetActive) {
              (gain + fadeInStep).coerceAtMost(1f)
            } else {
              (gain - fadeOutStep).coerceAtLeast(0f)
            }
          backMul += (targetBackMul - backMul) * 0.008f
          volMul += (targetVolMul - volMul) * 0.004f

          val sIdx = sampleClock++
          val bassIndex = ((sIdx / bassStepSamples) % bassNotesHz.size).toInt()
          val bassLocalSec = (sIdx % bassStepSamples).toFloat() / SAMPLE_RATE.toFloat()
          val bassFreq = bassNotesHz[bassIndex]
          val bassEnv =
            (bassLocalSec / 0.35f).coerceIn(0f, 1f) *
              ((3.2f - bassLocalSec) / 0.45f).coerceIn(0f, 1f)

          padPhase += 2.0 * PI * bassFreq / SAMPLE_RATE
          harmPhase += 2.0 * PI * (bassFreq * 1.5) / SAMPLE_RATE
          if (padPhase > 2.0 * PI) padPhase -= 2.0 * PI
          if (harmPhase > 2.0 * PI) harmPhase -= 2.0 * PI

          val bellIndex = ((sIdx / bellStepSamples) % melodyNotesHz.size).toInt()
          val bellLocalSec = (sIdx % bellStepSamples).toFloat() / SAMPLE_RATE.toFloat()
          val bellFreq = melodyNotesHz[bellIndex]
          val bellAttack = (bellLocalSec / 0.025f).coerceIn(0f, 1f)
          val bellEnv = bellAttack * exp(-4.2f * bellLocalSec)

          bellPhase += 2.0 * PI * bellFreq / SAMPLE_RATE
          bellHarmPhase += 2.0 * PI * (bellFreq * 2.0) / SAMPLE_RATE
          if (bellPhase > 2.0 * PI) bellPhase -= 2.0 * PI
          if (bellHarmPhase > 2.0 * PI) bellHarmPhase -= 2.0 * PI

          val padSample =
            (sin(padPhase).toFloat() * 0.65f + sin(harmPhase).toFloat() * 0.22f) * bassEnv * 0.48f
          val bellSample =
            (sin(bellPhase).toFloat() * 0.80f + sin(bellHarmPhase).toFloat() * 0.16f) * bellEnv * 0.52f
          val shapedFade = gain * gain * (3f - 2f * gain)
          val mixed = (padSample + bellSample) * shapedFade * backMul * volMul * MAX_MUSIC_GAIN
          pcmChunk[i] = (mixed.coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).roundToInt().toShort()
        }
        currentMusicGain = gain
        val written = runCatching { track.write(pcmChunk, 0, chunkSamples) }.getOrDefault(-1)
        if (written < 0) break
      }
    } catch (_: Throwable) {
      // Ignore audio backend interruptions cleanly
    } finally {
      currentMusicGain = 0f
      runCatching { track.stop() }
      runCatching { track.release() }
      synchronized(lock) {
        if (!desiredMusicActive) {
          musicJob = null
        } else {
          // If desired became true right as fade-out ended, restart smoothly
          musicJob = scope.launch { runAmbientMusicLoop() }
        }
      }
    }
  }

  private fun playSynthesizedCue(cue: WaterAudioCue, sfxVolume: Float) {
    val samples = buildCueSamples(cue, sfxVolume)
    if (samples.isEmpty()) return
    val byteCount = samples.size * 2
    val track =
      runCatching {
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteCount)
            .build()
        }
        .getOrNull() ?: return

    try {
      track.write(samples, 0, samples.size)
      track.play()
      val durationMs = ((samples.size.toFloat() / SAMPLE_RATE) * 1000f).roundToInt() + 45
      Thread.sleep(durationMs.toLong())
    } catch (_: Throwable) {
      // Ignore interrupted playback cleanly
    } finally {
      runCatching { track.stop() }
      runCatching { track.release() }
    }
  }

  internal fun buildCueSamples(
    cue: WaterAudioCue,
    sfxVolume: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f,
  ): ShortArray {
    val vol = sfxVolume.coerceIn(0f, 1f)
    data class ToneSpec(
      val startSec: Float,
      val durSec: Float,
      val freqHz: Float,
      val amp: Float,
      val harmMix: Float = 0.18f,
    )
    val tones =
      when (cue) {
        WaterAudioCue.PLAY_POPUP ->
          listOf(
            ToneSpec(0.00f, 0.14f, 587.33f, 0.62f), // D5
            ToneSpec(0.08f, 0.22f, 880.00f, 0.72f), // A5
          )
        WaterAudioCue.WIN_POPUP ->
          listOf(
            ToneSpec(0.00f, 0.16f, 523.25f, 0.90f, 0.20f), // C5
            ToneSpec(0.08f, 0.17f, 659.25f, 0.94f, 0.20f), // E5
            ToneSpec(0.16f, 0.19f, 783.99f, 0.98f, 0.22f), // G5
            ToneSpec(0.24f, 0.32f, 1046.50f, 1.00f, 0.22f), // C6
          )
        WaterAudioCue.LOSS_POPUP ->
          listOf(
            ToneSpec(0.00f, 0.24f, 329.63f, 1.00f, 0.28f), // E4
            ToneSpec(0.14f, 0.32f, 246.94f, 0.98f, 0.30f), // B3
          )
      }

    // Perceptual loudness curve gives default 50% clear audibility while preserving smooth 0%..100% headroom
    val effectiveVol =
      if (vol <= 0.001f) 0f else Math.pow(vol.toDouble(), 0.65).toFloat().coerceIn(0f, 1f)
    val totalSec = tones.maxOf { it.startSec + it.durSec }
    val count = (totalSec * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
    val out = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toFloat() / SAMPLE_RATE.toFloat()
      var sum = 0f
      for (tone in tones) {
        val local = t - tone.startSec
        if (local in 0f..tone.durSec) {
          val attack = (local / 0.012f).coerceIn(0f, 1f)
          val decay = exp(-5.0f * (local / tone.durSec))
          val tailFade = ((tone.durSec - local) / 0.025f).coerceIn(0f, 1f)
          val fundMix = 1f - tone.harmMix
          val wave =
            sin(2.0 * PI * tone.freqHz * local).toFloat() * fundMix +
              sin(2.0 * PI * tone.freqHz * 2.0 * local).toFloat() * tone.harmMix
          sum += wave * attack * decay * tailFade * tone.amp
        }
      }
      val scaled = (sum * MAX_SFX_GAIN * effectiveVol).coerceIn(-0.98f, 0.98f)
      out[i] = (scaled * Short.MAX_VALUE).roundToInt().toShort()
    }
    return out
  }
}
