package com.sc.watercanvas

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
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

internal enum class AmbientVoiceTimbre {
  WARM_PAD,
  SOFT_EP,
  HARP_PLUCK,
  GLASS_CHIME,
}

internal data class AmbientNoteEvent(
  val startSec: Float,
  val durationSec: Float,
  val freqHz: Float,
  val amplitude: Float,
  val timbre: AmbientVoiceTimbre,
  val sectionIndex: Int,
)

internal object WaterCanvasAudio {
  private const val SAMPLE_RATE = 22050
  private const val MAX_MUSIC_GAIN = 0.34f
  private const val MAX_SFX_GAIN = 0.90f
  private const val MAX_FLOWING_WATER_GAIN = 0.28f
  const val MUSIC_FADE_IN_SEC = 8.0f
  const val MUSIC_FADE_OUT_SEC = 2.0f
  const val MUSIC_LIFECYCLE_FADE_SEC = 1.0f
  const val AMBIENT_SONG_DURATION_SEC = 180.0f

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val lock = Any()
  private var musicJob: Job? = null
  private var flowingWaterJob: Job? = null

  @Volatile private var desiredMusicActive: Boolean = false
  @Volatile private var currentMusicGain: Float = 0f
  @Volatile private var currentFadeInSec: Float = MUSIC_FADE_IN_SEC
  @Volatile private var currentFadeOutSec: Float = MUSIC_FADE_OUT_SEC
  @Volatile private var musicVolumeFraction: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
  @Volatile private var sfxVolumeFraction: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
  @Volatile private var predictiveBackProgress: Float = 0f
  @Volatile private var flowingWaterIntensity: Float = 0f

  val lastPlayedCue = AtomicReference<WaterAudioCue?>(null)
  @Volatile var isMusicDesiredActiveForTest: Boolean = false
    private set
  @Volatile var lastRequestedFadeDurationSecForTest: Float = MUSIC_FADE_IN_SEC
    private set
  @Volatile var lastPredictiveBackProgressForTest: Float = 0f
    private set
  @Volatile var lastMusicVolumeForTest: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
    private set
  @Volatile var lastSfxVolumeForTest: Float = DEFAULT_WATER_SOUND_VOLUME_PERCENT / 100f
    private set
  @Volatile var lastFlowingWaterIntensityForTest: Float = 0f
    private set

  private val ambientTimeline: List<AmbientNoteEvent> by lazy { buildAmbientTimelineEvents() }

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

  fun setFlowingWaterIntensity(intensity: Float) {
    val safe = intensity.coerceIn(0f, 1f)
    flowingWaterIntensity = safe
    lastFlowingWaterIntensityForTest = safe
    if (isHeadlessOrTestRuntime()) return
    if (safe > 0.02f && sfxVolumeFraction > 0.001f) {
      synchronized(lock) {
        if (flowingWaterJob == null || flowingWaterJob?.isActive != true) {
          flowingWaterJob = scope.launch { runFlowingWaterLoop() }
        }
      }
    }
  }

  fun effectiveMusicGainFractionForTest(): Float =
    (currentMusicGain * (1f - predictiveBackProgress) * musicVolumeFraction).coerceIn(0f, 1f)

  fun setAmbientMusicActive(active: Boolean, fadeDurationSec: Float? = null) {
    val resolvedFade =
      (fadeDurationSec ?: if (active) MUSIC_FADE_IN_SEC else MUSIC_FADE_OUT_SEC).coerceAtLeast(0.05f)
    lastRequestedFadeDurationSecForTest = resolvedFade
    if (active) {
      currentFadeInSec = resolvedFade
      predictiveBackProgress = 0f
      lastPredictiveBackProgressForTest = 0f
    } else {
      currentFadeOutSec = resolvedFade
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

  /**
   * Builds a curated 180-second (3-minute) ambient composition divided into 6 evolving 30-second
   * movements with varied harmonic keys, chord voicings, timbres, phrasing, and breathing rests.
   */
  internal fun buildAmbientTimelineEvents(): List<AmbientNoteEvent> {
    val events = ArrayList<AmbientNoteEvent>(380)

    data class ChordMeasure(
      val durationSec: Float,
      val rootHz: Float,
      val padToneHz: Float,
      val arpNotesHz: FloatArray,
      val leadPhrase: List<Pair<Float, Float>>, // offsetFraction within bar -> freqHz (0f = rest)
    )

    data class MovementSpec(
      val sectionIndex: Int,
      val startSec: Float,
      val padGain: Float,
      val epGain: Float,
      val harpGain: Float,
      val chimeGain: Float,
      val harmonicShimmer: Boolean,
      val bars: List<ChordMeasure>,
    )

    // Note frequencies (Hz)
    val C2 = 65.41f
    val D2 = 73.42f
    val Eb2 = 77.78f
    val F2 = 87.31f
    val G2 = 98.00f
    val Ab2 = 103.83f
    val A2 = 110.00f
    val Bb2 = 116.54f
    val C3 = 130.81f
    val D3 = 146.83f
    val Eb3 = 155.56f
    val E3 = 164.81f
    val F3 = 174.61f
    val G3 = 196.00f
    val Ab3 = 207.65f
    val A3 = 220.00f
    val Bb3 = 233.08f
    val B3 = 246.94f
    val C4 = 261.63f
    val D4 = 293.66f
    val Eb4 = 311.13f
    val E4 = 329.63f
    val F4 = 349.23f
    val G4 = 392.00f
    val Ab4 = 415.30f
    val A4 = 440.00f
    val Bb4 = 466.16f
    val B4 = 493.88f
    val C5 = 523.25f
    val D5 = 587.33f
    val Eb5 = 622.25f
    val E5 = 659.25f
    val F5 = 698.46f
    val G5 = 783.99f
    val Ab5 = 830.61f
    val A5 = 880.00f
    val Bb5 = 932.33f
    val B5 = 987.77f
    val C6 = 1046.50f

    val movements =
      listOf(
        // Section 0 (0s - 30s): Warm Pre5-Inspired Prelude in C Major (gentle nostalgic Cmaj7-Am-F-G arpeggios & slow chime bells)
        MovementSpec(
          sectionIndex = 0,
          startSec = 0f,
          padGain = 0.42f,
          epGain = 0.34f,
          harpGain = 0.24f,
          chimeGain = 0.16f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                7.5f,
                C3,
                G3,
                floatArrayOf(C4, E4, G4, B4),
                listOf(0.06f to E4, 0.30f to G4, 0.56f to B4, 0.80f to G4),
              ),
              ChordMeasure(
                7.5f,
                A2,
                E3,
                floatArrayOf(A3, C4, E4, G4),
                listOf(0.08f to C4, 0.34f to E4, 0.62f to G4, 0.84f to E4),
              ),
              ChordMeasure(
                7.5f,
                F2,
                C3,
                floatArrayOf(A3, C4, E4, A4),
                listOf(0.10f to A4, 0.42f to E4, 0.72f to G4),
              ),
              ChordMeasure(
                7.5f,
                G2,
                D3,
                floatArrayOf(B3, D4, G4, A4),
                listOf(0.08f to B4, 0.40f to A4, 0.74f to D4),
              ),
            ),
        ),
        // Section 1 (30s - 60s): Driftwood Currents (warm Rhodes EP + gentle lower-register harp ripples)
        MovementSpec(
          sectionIndex = 1,
          startSec = 30f,
          padGain = 0.38f,
          epGain = 0.34f,
          harpGain = 0.28f,
          chimeGain = 0.14f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                6.0f,
                D3,
                A3,
                floatArrayOf(F3, A3, C4, E4),
                listOf(0.06f to F4, 0.28f to A4, 0.54f to C5, 0.78f to A4),
              ),
              ChordMeasure(
                6.0f,
                G2,
                D3,
                floatArrayOf(F3, B3, D4, E4),
                listOf(0.10f to G4, 0.38f to B4, 0.66f to D5),
              ),
              ChordMeasure(
                6.0f,
                E3,
                B3,
                floatArrayOf(G3, B3, D4, G4),
                listOf(0.08f to E4, 0.34f to D4, 0.62f to B3),
              ),
              ChordMeasure(
                6.0f,
                A2,
                E3,
                floatArrayOf(C4, E4, G4, B4),
                listOf(0.12f to C5, 0.46f to B4, 0.78f to G4),
              ),
              ChordMeasure(
                6.0f,
                F2,
                C3,
                floatArrayOf(A3, C4, E4, A4),
                listOf(0.10f to E4, 0.52f to C4),
              ),
            ),
        ),
        // Section 2 (60s - 90s): Warm Key Shift to Eb Major (rich mellow mid-register chordal beds)
        MovementSpec(
          sectionIndex = 2,
          startSec = 60f,
          padGain = 0.46f,
          epGain = 0.34f,
          harpGain = 0.30f,
          chimeGain = 0.14f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                7.5f,
                Eb2,
                Bb3,
                floatArrayOf(G3, Bb3, D4, G4),
                listOf(0.06f to Bb4, 0.30f to D5, 0.56f to Eb4, 0.80f to Bb4),
              ),
              ChordMeasure(
                7.5f,
                C3,
                G3,
                floatArrayOf(Eb4, G4, Bb4, D5),
                listOf(0.10f to G4, 0.42f to F4, 0.72f to D4),
              ),
              ChordMeasure(
                7.5f,
                Ab2,
                Eb3,
                floatArrayOf(C4, Eb4, G4, C5),
                listOf(0.08f to Eb4, 0.38f to C4, 0.68f to G3),
              ),
              ChordMeasure(
                7.5f,
                Bb2,
                F3,
                floatArrayOf(D4, F4, Bb4, C5),
                listOf(0.12f to F4, 0.46f to D4, 0.78f to Bb3),
              ),
            ),
        ),
        // Section 3 (90s - 120s): Deep Pool Reflection (warm lower chimes & spacious breathing rests)
        MovementSpec(
          sectionIndex = 3,
          startSec = 90f,
          padGain = 0.36f,
          epGain = 0.26f,
          harpGain = 0.22f,
          chimeGain = 0.18f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                7.5f,
                F2,
                C3,
                floatArrayOf(Ab3, C4, Eb4, G4),
                listOf(0.10f to Ab4, 0.44f to G4, 0.78f to Eb4),
              ),
              ChordMeasure(
                7.5f,
                Bb2,
                F3,
                floatArrayOf(Ab3, D4, F4, Ab4),
                listOf(0.14f to F4, 0.52f to D4, 0.82f to C4),
              ),
              ChordMeasure(
                7.5f,
                Eb2,
                Bb2,
                floatArrayOf(G3, Bb3, D4, F4),
                listOf(0.08f to G4, 0.36f to Bb4, 0.72f to G4),
              ),
              ChordMeasure(
                7.5f,
                G2,
                D3,
                floatArrayOf(F3, B3, D4, G4),
                listOf(0.16f to F4, 0.56f to D4),
              ),
            ),
        ),
        // Section 4 (120s - 150s): Sunlit Ripples back to C Major (warm melodic lift without shrill treble)
        MovementSpec(
          sectionIndex = 4,
          startSec = 120f,
          padGain = 0.44f,
          epGain = 0.36f,
          harpGain = 0.32f,
          chimeGain = 0.15f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                5.0f,
                F2,
                C3,
                floatArrayOf(A3, C4, E4, G4),
                listOf(0.06f to A4, 0.28f to C5, 0.52f to E4, 0.76f to G4),
              ),
              ChordMeasure(
                5.0f,
                G2,
                D3,
                floatArrayOf(B3, D4, F4, A4),
                listOf(0.08f to D4, 0.36f to G4, 0.68f to E4),
              ),
              ChordMeasure(
                5.0f,
                E3,
                B3,
                floatArrayOf(G3, B3, D4, A4),
                listOf(0.10f to A4, 0.40f to G4, 0.72f to D4),
              ),
              ChordMeasure(
                5.0f,
                A2,
                E3,
                floatArrayOf(C4, E4, G4, B4),
                listOf(0.08f to E4, 0.34f to C5, 0.66f to B4),
              ),
              ChordMeasure(
                5.0f,
                D2,
                A2,
                floatArrayOf(F3, A3, C4, E4),
                listOf(0.12f to A4, 0.48f to E4, 0.78f to C4),
              ),
              ChordMeasure(
                5.0f,
                G2,
                D3,
                floatArrayOf(C4, D4, G4, A4),
                listOf(0.10f to D4, 0.54f to B3),
              ),
            ),
        ),
        // Section 5 (150s - 180s): Evening Calm echoing Pre5 theme back into peaceful tonic rest
        MovementSpec(
          sectionIndex = 5,
          startSec = 150f,
          padGain = 0.38f,
          epGain = 0.30f,
          harpGain = 0.20f,
          chimeGain = 0.14f,
          harmonicShimmer = true,
          bars =
            listOf(
              ChordMeasure(
                6.0f,
                C2,
                G3,
                floatArrayOf(C4, E4, G4, B4),
                listOf(0.08f to G4, 0.42f to E4, 0.74f to D4),
              ),
              ChordMeasure(
                6.0f,
                F2,
                C3,
                floatArrayOf(A3, C4, E4, A4),
                listOf(0.12f to C5, 0.50f to A4),
              ),
              ChordMeasure(
                6.0f,
                A2,
                E3,
                floatArrayOf(C4, E4, G4, B4),
                listOf(0.14f to B4, 0.56f to G4),
              ),
              ChordMeasure(
                6.0f,
                G2,
                D3,
                floatArrayOf(C4, D4, G4, A4),
                listOf(0.16f to E4, 0.58f to D4),
              ),
              ChordMeasure(
                6.0f,
                C3,
                G3,
                floatArrayOf(E4, G4),
                // Last 2.5s gently breathes in quiet stillness for seamless loop transition
                listOf(0.10f to G4, 0.38f to E4),
              ),
            ),
        ),
      )

    for (movement in movements) {
      var barCursor = movement.startSec
      for ((barIdx, bar) in movement.bars.withIndex()) {
        val barStart = barCursor
        val barDur = bar.durationSec
        barCursor += barDur

        // Warm deep pad root & soft fifth tone
        val fadePadDur = if (movement.sectionIndex == 5 && barIdx == movement.bars.lastIndex) {
          (barDur - 1.4f).coerceAtLeast(2.0f)
        } else {
          barDur + 0.35f
        }
        if (movement.padGain > 0.01f) {
          events.add(
            AmbientNoteEvent(
              startSec = barStart,
              durationSec = fadePadDur,
              freqHz = bar.rootHz,
              amplitude = movement.padGain,
              timbre = AmbientVoiceTimbre.WARM_PAD,
              sectionIndex = movement.sectionIndex,
            )
          )
          events.add(
            AmbientNoteEvent(
              startSec = barStart + 0.15f,
              durationSec = (fadePadDur - 0.3f).coerceAtLeast(1.5f),
              freqHz = bar.padToneHz,
              amplitude = movement.padGain * 0.55f,
              timbre = AmbientVoiceTimbre.WARM_PAD,
              sectionIndex = movement.sectionIndex,
            )
          )
        }

        // Electric-piano expressive melody tones
        if (movement.epGain > 0.01f) {
          for ((frac, freq) in bar.leadPhrase) {
            if (freq <= 0f) continue
            val noteStart = barStart + barDur * frac
            val noteDur = (barDur * 0.36f).coerceIn(1.4f, 3.2f)
            events.add(
              AmbientNoteEvent(
                startSec = noteStart,
                durationSec = noteDur,
                freqHz = freq,
                amplitude = movement.epGain,
                timbre = AmbientVoiceTimbre.SOFT_EP,
                sectionIndex = movement.sectionIndex,
              )
            )
          }
        }

        // Harp/kalimba gentle arpeggio ripples (varied pattern per bar to prevent robotic repetition)
        if (movement.harpGain > 0.01f && bar.arpNotesHz.isNotEmpty()) {
          val stepCount = if (movement.sectionIndex == 5) 3 else 4
          for (step in 0 until stepCount) {
            val offsetFrac = 0.16f + step * 0.19f
            val noteIndex =
              if (barIdx % 2 == 0) step % bar.arpNotesHz.size
              else (bar.arpNotesHz.size - 1 - step).coerceIn(0, bar.arpNotesHz.lastIndex)
            val harpFreq = bar.arpNotesHz[noteIndex]
            events.add(
              AmbientNoteEvent(
                startSec = barStart + barDur * offsetFrac,
                durationSec = 1.65f,
                freqHz = harpFreq,
                amplitude = movement.harpGain * (0.85f + 0.15f * ((step + barIdx) % 2)),
                timbre = AmbientVoiceTimbre.HARP_PLUCK,
                sectionIndex = movement.sectionIndex,
              )
            )
          }
        }

        // Warm, soft bell accents strictly kept in gentle mid register (no shrill >600Hz peaks)
        if (movement.chimeGain > 0.01f && bar.arpNotesHz.isNotEmpty()) {
          val rawAccent = bar.arpNotesHz[barIdx % bar.arpNotesHz.size]
          val accentFreq = if (rawAccent > 560f) rawAccent * 0.5f else rawAccent
          val chimeFrac = if (barIdx % 2 == 0) 0.24f else 0.58f
          if (!(movement.sectionIndex == 5 && barIdx == movement.bars.lastIndex)) {
            events.add(
              AmbientNoteEvent(
                startSec = barStart + barDur * chimeFrac,
                durationSec = 2.8f,
                freqHz = accentFreq.coerceAtMost(587.33f),
                amplitude = movement.chimeGain,
                timbre = AmbientVoiceTimbre.GLASS_CHIME,
                sectionIndex = movement.sectionIndex,
              )
            )
          }
        }
      }
    }

    events.sortBy { it.startSec }
    return events
  }

  private fun evaluateTimbreSample(
    timbre: AmbientVoiceTimbre,
    freqHz: Float,
    localSec: Float,
    durSec: Float,
  ): Float {
    if (localSec < 0f || localSec >= durSec || freqHz <= 0f) return 0f
    val twoPiF = 2.0 * PI * freqHz
    return when (timbre) {
      AmbientVoiceTimbre.WARM_PAD -> {
        val attack = (localSec / 0.85f).coerceIn(0f, 1f)
        val release = ((durSec - localSec) / 0.95f).coerceIn(0f, 1f)
        val env = attack * release
        val fund = sin(twoPiF * localSec).toFloat()
        val octave = sin(twoPiF * 2.0 * localSec + 0.4).toFloat()
        (fund * 0.84f + octave * 0.08f) * env
      }
      AmbientVoiceTimbre.SOFT_EP -> {
        val attack = (localSec / 0.036f).coerceIn(0f, 1f)
        val decay = exp(-1.65f * localSec)
        val release = ((durSec - localSec) / 0.22f).coerceIn(0f, 1f)
        val env = attack * decay * release
        val fund = sin(twoPiF * localSec).toFloat()
        val bellOver = sin(twoPiF * 2.0 * localSec).toFloat() * exp(-5.4f * localSec)
        val warmth = sin(twoPiF * 3.0 * localSec).toFloat() * exp(-8.5f * localSec)
        (fund * 0.82f + bellOver * 0.12f + warmth * 0.03f) * env
      }
      AmbientVoiceTimbre.HARP_PLUCK -> {
        val attack = (localSec / 0.016f).coerceIn(0f, 1f)
        val decay = exp(-3.1f * localSec)
        val release = ((durSec - localSec) / 0.14f).coerceIn(0f, 1f)
        val env = attack * decay * release
        val fund = sin(twoPiF * localSec).toFloat()
        val over2 = sin(twoPiF * 2.0 * localSec).toFloat() * exp(-6.2f * localSec)
        val over3 = sin(twoPiF * 3.0 * localSec).toFloat() * exp(-10.0f * localSec)
        (fund * 0.78f + over2 * 0.14f + over3 * 0.04f) * env
      }
      AmbientVoiceTimbre.GLASS_CHIME -> {
        val attack = (localSec / 0.055f).coerceIn(0f, 1f)
        val decay = exp(-1.9f * localSec)
        val release = ((durSec - localSec) / 0.25f).coerceIn(0f, 1f)
        val trem = 0.90f + 0.10f * cos(2.0 * PI * 2.8 * localSec).toFloat()
        val env = attack * decay * release * trem
        val fund = sin(twoPiF * localSec).toFloat()
        val harmonic = sin(twoPiF * 2.0 * localSec).toFloat() * 0.09f
        (fund * 0.88f + harmonic) * env
      }
    }
  }

  /**
   * Evaluates one normalized audio sample [-1f..1f] at song position [songTimeSec] (0..180s)
   * using active events near that timestamp. Used both by the real-time synthesizer loop and tests.
   */
  internal fun sampleAmbientMixAt(songTimeSec: Float): Float {
    val wrapped = ((songTimeSec % AMBIENT_SONG_DURATION_SEC) + AMBIENT_SONG_DURATION_SEC) %
      AMBIENT_SONG_DURATION_SEC
    val events = ambientTimeline
    var mix = 0f
    for (idx in events.indices) {
      val ev = events[idx]
      if (ev.startSec > wrapped) break
      val local = wrapped - ev.startSec
      if (local < ev.durationSec) {
        mix += evaluateTimbreSample(ev.timbre, ev.freqHz, local, ev.durationSec) * ev.amplitude
      }
    }
    return mix.coerceIn(-0.95f, 0.95f)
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

    val events = ambientTimeline
    val songSamplesCount = (AMBIENT_SONG_DURATION_SEC * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
    val pcmChunk = ShortArray(chunkSamples)
    val activeIndices = ArrayList<Int>(24)

    var sampleClock = 0L
    var nextEventScanIdx = 0
    var prevSongSample = 0
    var gain = currentMusicGain.coerceIn(0f, 1f)
    var backMul = (1f - predictiveBackProgress).coerceIn(0f, 1f)
    var volMul = musicVolumeFraction.coerceIn(0f, 1f)
    var wasDesiredActive = desiredMusicActive

    try {
      track.play()
      while (scope.isActive) {
        val targetActive = desiredMusicActive
        if (wasDesiredActive && !targetActive) {
          // Fold active predictive-back attenuation directly into fade gain on exit so audio never jumps back up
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

        val chunkStartSongSample = (sampleClock % songSamplesCount).toInt()
        if (chunkStartSongSample < prevSongSample) {
          // Seamless wrap around 180s boundary
          nextEventScanIdx = 0
          activeIndices.clear()
        }
        prevSongSample = chunkStartSongSample

        val chunkStartSec = chunkStartSongSample.toFloat() / SAMPLE_RATE.toFloat()
        val chunkEndSec =
          chunkStartSec + (chunkSamples.toFloat() / SAMPLE_RATE.toFloat())

        // Activate events whose start time falls before the end of this 20ms chunk
        while (nextEventScanIdx < events.size && events[nextEventScanIdx].startSec <= chunkEndSec) {
          val ev = events[nextEventScanIdx]
          if (ev.startSec + ev.durationSec > chunkStartSec) {
            activeIndices.add(nextEventScanIdx)
          }
          nextEventScanIdx++
        }
        // Drop events that finished before this chunk began
        var writePtr = 0
        for (k in 0 until activeIndices.size) {
          val evIdx = activeIndices[k]
          val ev = events[evIdx]
          if (ev.startSec + ev.durationSec > chunkStartSec) {
            activeIndices[writePtr++] = evIdx
          }
        }
        while (activeIndices.size > writePtr) {
          activeIndices.removeAt(activeIndices.lastIndex)
        }

        val fadeInStep = 1f / (SAMPLE_RATE * currentFadeInSec.coerceAtLeast(0.05f))
        val fadeOutStep = 1f / (SAMPLE_RATE * currentFadeOutSec.coerceAtLeast(0.05f))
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
          val songSec = (sIdx % songSamplesCount).toFloat() / SAMPLE_RATE.toFloat()
          var mix = 0f
          for (k in 0 until activeIndices.size) {
            val ev = events[activeIndices[k]]
            val local = songSec - ev.startSec
            if (local >= 0f && local < ev.durationSec) {
              mix +=
                evaluateTimbreSample(ev.timbre, ev.freqHz, local, ev.durationSec) * ev.amplitude
            }
          }

          val shapedFade = gain * gain * (3f - 2f * gain)
          val scaled =
            (mix.coerceIn(-0.98f, 0.98f) * shapedFade * backMul * volMul * MAX_MUSIC_GAIN)
              .coerceIn(-0.98f, 0.98f)
          pcmChunk[i] = (scaled * Short.MAX_VALUE).roundToInt().toShort()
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

  internal class FlowingWaterSynthState(
    private val sampleRate: Int = SAMPLE_RATE,
  ) {
    private companion object {
      const val VOICE_COUNT = 10
    }

    private var prng: Int = 0x6D2B79F5
    var env: Float = 0f
      private set
    private var sampleClock: Long = 0L

    // Pinkish noise approximation state + warm bandpass stages
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var lpSub = 0f
    private var lpBody = 0f
    private var lpCrisp = 0f
    private var prevSplash = 0f

    // Non-periodic organic turbulence envelopes (no periodic sine LFO)
    private var turbEnv = 0.65f
    private var turbTarget = 0.65f
    private var turbCounter = 0
    private var crestEnv = 0.40f
    private var crestTarget = 0.40f
    private var crestCounter = 0

    // Polyphonic Minnaert resonant bubble voices with upward pitch chirp
    private val vActive = BooleanArray(VOICE_COUNT)
    private val vPhaseRad = FloatArray(VOICE_COUNT)
    private val vFreqHz = FloatArray(VOICE_COUNT)
    private val vChirpHzPerSample = FloatArray(VOICE_COUNT)
    private val vAmp = FloatArray(VOICE_COUNT)
    private val vDecay = FloatArray(VOICE_COUNT)
    private val vAge = IntArray(VOICE_COUNT)
    private var nextBubbleSamples = 180
    private var roundRobinVoice = 0

    private fun nextRand01(): Float {
      var x = prng
      x = x xor (x shl 13)
      x = x xor (x ushr 17)
      x = x xor (x shl 5)
      prng = x
      return ((x ushr 8) and 0xFFFF) / 65535.0f
    }

    private fun spawnBubble(intensity: Float) {
      val idx = roundRobinVoice
      roundRobinVoice = (roundRobinVoice + 1) % VOICE_COUNT
      val rFreq = nextRand01()
      val rDur = nextRand01()
      val rAmp = nextRand01()
      // Natural warm stream/pour bubble pitch distribution (460 Hz .. 1950 Hz)
      val baseHz = 460f + rFreq * rFreq * 1490f
      val durSec = 0.014f + rDur * 0.026f
      val durSamples = (durSec * sampleRate).coerceAtLeast(180f)
      val chirpSpanHz = baseHz * (0.16f + 0.22f * nextRand01())

      vActive[idx] = true
      vPhaseRad[idx] = 0f
      vFreqHz[idx] = baseHz
      vChirpHzPerSample[idx] = chirpSpanHz / durSamples
      vAmp[idx] = (0.08f + 0.13f * rAmp) * (0.45f + 0.55f * intensity)
      vDecay[idx] = exp(-4.8f / durSamples)
      vAge[idx] = 0
    }

    fun renderChunk(
      out: ShortArray,
      count: Int,
      rawTarget: Float,
      effectiveVol: Float,
      maxGain: Float = MAX_FLOWING_WATER_GAIN,
    ) {
      val clampedTarget = rawTarget.coerceIn(0f, 1f)
      val targetEnv = if (clampedTarget > 0.02f) clampedTarget * effectiveVol.coerceIn(0f, 1f) else 0f
      val twoPiOverSr = (2.0 * PI / sampleRate.toDouble()).toFloat()

      for (i in 0 until count) {
        env += (targetEnv - env) * 0.0042f
        val white = nextRand01() * 2f - 1f

        // Paul Kellet 3-pole pinking filter gives rich, smooth liquid noise spectrum
        b0 = 0.99765f * b0 + white * 0.0990460f
        b1 = 0.96300f * b1 + white * 0.2965164f
        b2 = 0.57000f * b2 + white * 1.0526913f
        val pink = (b0 + b1 + b2 + white * 0.1848f) * 0.14f

        // Band-shaped brook rush: warm body (~220-1200 Hz) + delicate aerated trickle (~1200-3400 Hz)
        lpSub += (pink - lpSub) * 0.06f
        lpBody += (pink - lpBody) * 0.30f
        lpCrisp += (pink - lpCrisp) * 0.62f
        val warmRush = lpBody - lpSub * 0.85f
        val splashSpray = (lpCrisp - lpBody) * 0.45f + (lpCrisp - prevSplash) * 0.12f
        prevSplash = lpCrisp

        if (turbCounter-- <= 0) {
          turbTarget = 0.42f + 0.58f * nextRand01()
          turbCounter = 900 + (nextRand01() * 1900f).roundToInt()
        }
        turbEnv += (turbTarget - turbEnv) * 0.0022f

        if (crestCounter-- <= 0) {
          crestTarget = 0.25f + 0.75f * nextRand01()
          crestCounter = 450 + (nextRand01() * 1100f).roundToInt()
        }
        crestEnv += (crestTarget - crestEnv) * 0.0038f

        if (clampedTarget > 0.04f && nextBubbleSamples-- <= 0) {
          spawnBubble(clampedTarget)
          // Mean spawn interval scales naturally from ~75ms at low flow to ~18ms at rapid cascade
          val minGap = (180 + (1f - clampedTarget) * 900f).roundToInt()
          val jitterSpan = (480 + (1f - clampedTarget) * 1450f).roundToInt()
          nextBubbleSamples = minGap + (nextRand01() * jitterSpan).roundToInt()
        }

        var bubblesSum = 0f
        for (v in 0 until VOICE_COUNT) {
          if (vActive[v]) {
            val age = vAge[v]++
            val onset = if (age < 44) age / 44f else 1f
            val freq = vFreqHz[v]
            val phase = vPhaseRad[v] + freq * twoPiOverSr
            vPhaseRad[v] = if (phase > (2.0 * PI).toFloat()) phase - (2.0 * PI).toFloat() else phase
            vFreqHz[v] = freq + vChirpHzPerSample[v]
            val sampleAmp = vAmp[v]
            bubblesSum += sin(vPhaseRad[v]) * sampleAmp * onset
            val nextAmp = sampleAmp * vDecay[v]
            if (nextAmp < 0.0008f) {
              vActive[v] = false
            } else {
              vAmp[v] = nextAmp
            }
          }
        }

        val waterMix = warmRush * (0.58f * turbEnv) + splashSpray * (0.34f * crestEnv) + bubblesSum
        val scaled = (waterMix * env * maxGain).coerceIn(-0.92f, 0.92f)
        out[i] = (scaled * Short.MAX_VALUE).roundToInt().toShort()
        sampleClock++
      }
    }
  }

  private fun runFlowingWaterLoop() {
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

    val chunkSamples = 441 // 20 ms chunks
    val bufferBytes = maxOf(minBufBytes, chunkSamples * 2 * 4)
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
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferBytes)
            .build()
        }
        .getOrNull() ?: return

    val pcmChunk = ShortArray(chunkSamples)
    val synth = FlowingWaterSynthState(SAMPLE_RATE)

    try {
      track.play()
      while (scope.isActive) {
        val rawTarget = flowingWaterIntensity.coerceIn(0f, 1f)
        val sfxVol = sfxVolumeFraction.coerceIn(0f, 1f)
        val effectiveVol =
          if (sfxVol <= 0.001f) 0f else Math.pow(sfxVol.toDouble(), 0.65).toFloat().coerceIn(0f, 1f)
        if (rawTarget <= 0.02f && synth.env <= 0.003f) {
          break
        }

        synth.renderChunk(
          out = pcmChunk,
          count = chunkSamples,
          rawTarget = rawTarget,
          effectiveVol = effectiveVol,
          maxGain = MAX_FLOWING_WATER_GAIN,
        )

        val written = runCatching { track.write(pcmChunk, 0, chunkSamples) }.getOrDefault(-1)
        if (written < 0) break
      }
    } catch (_: Throwable) {
      // Ignore audio backend interruptions cleanly
    } finally {
      runCatching { track.stop() }
      runCatching { track.release() }
      synchronized(lock) {
        if (flowingWaterIntensity > 0.02f && sfxVolumeFraction > 0.001f && !isHeadlessOrTestRuntime()) {
          flowingWaterJob = scope.launch { runFlowingWaterLoop() }
        } else {
          flowingWaterJob = null
        }
      }
    }
  }
}
