package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class SoundscapePreset(val title: String, val subtitle: String) {
  OFF("Off", "Silent study"),
  BROWN_LIBRARY("Library Hum", "Deep warm brownian ambient"),
  SOFT_RAIN("Calm Rain", "Filtered pink-noise rainfall"),
  FOCUS_40HZ("40Hz Focus", "Subtle gamma concentration tone"),
}

data class SoundscapeState(
  val preset: SoundscapePreset = SoundscapePreset.OFF,
  val volume: Float = 0.35f,
  val isPlaying: Boolean = false,
)

/**
 * Pure Kotlin real-time PCM ambient soundscape synthesizer using Android AudioTrack.
 * Runs 100% offline with zero external audio assets or extra permissions.
 */
object FocusSoundscapeEngine {

  private const val SAMPLE_RATE = 22050
  private const val BUFFER_SAMPLES = 2048

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var playbackJob: Job? = null

  private val _state = MutableStateFlow(SoundscapeState())
  val state: StateFlow<SoundscapeState> = _state.asStateFlow()

  @Volatile private var currentVolume: Float = 0.35f

  fun selectPreset(preset: SoundscapePreset) {
    if (preset == SoundscapePreset.OFF) {
      stop()
      return
    }
    val previousPreset = _state.value.preset
    if (previousPreset == preset && _state.value.isPlaying) {
      stop()
      return
    }
    startPlayback(preset)
  }

  fun setVolume(volume: Float) {
    val clamped = volume.coerceIn(0.05f, 1.0f)
    currentVolume = clamped
    _state.value = _state.value.copy(volume = clamped)
  }

  fun stop() {
    playbackJob?.cancel()
    playbackJob = null
    _state.value = _state.value.copy(preset = SoundscapePreset.OFF, isPlaying = false)
  }

  private fun startPlayback(preset: SoundscapePreset) {
    playbackJob?.cancel()
    _state.value = _state.value.copy(preset = preset, isPlaying = true)

    playbackJob =
      scope.launch {
        var audioTrack: AudioTrack? = null
        try {
          val minBytes =
            AudioTrack.getMinBufferSize(
              SAMPLE_RATE,
              AudioFormat.CHANNEL_OUT_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
            )
          val bufferBytes = maxOf(minBytes, BUFFER_SAMPLES * 2)
          audioTrack =
            AudioTrack.Builder()
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_MEDIA)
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
              .setBufferSizeInBytes(bufferBytes)
              .setTransferMode(AudioTrack.MODE_STREAM)
              .build()

          audioTrack.play()

          val pcmBuffer = ShortArray(BUFFER_SAMPLES)
          var brownLast = 0.0
          var pinkB0 = 0.0
          var pinkB1 = 0.0
          var pinkB2 = 0.0
          var phaseLeft = 0.0
          var phaseRight = 0.0
          val rng = Random(42)

          while (isActive) {
            val vol = currentVolume.toDouble()
            for (i in 0 until BUFFER_SAMPLES) {
              val white = rng.nextDouble() * 2.0 - 1.0
              val sample =
                when (preset) {
                  SoundscapePreset.BROWN_LIBRARY -> {
                    brownLast = (brownLast + 0.025 * white) / 1.025
                    (brownLast * 2.8).coerceIn(-1.0, 1.0)
                  }
                  SoundscapePreset.SOFT_RAIN -> {
                    pinkB0 = 0.997 * pinkB0 + white * 0.029
                    pinkB1 = 0.985 * pinkB1 + white * 0.032
                    pinkB2 = 0.950 * pinkB2 + white * 0.048
                    val dropRipple = if (rng.nextDouble() < 0.0015) white * 0.25 else 0.0
                    ((pinkB0 + pinkB1 + pinkB2) * 1.45 + dropRipple).coerceIn(-1.0, 1.0)
                  }
                  SoundscapePreset.FOCUS_40HZ -> {
                    phaseLeft += 2.0 * PI * 180.0 / SAMPLE_RATE
                    phaseRight += 2.0 * PI * 220.0 / SAMPLE_RATE
                    if (phaseLeft > 2.0 * PI) phaseLeft -= 2.0 * PI
                    if (phaseRight > 2.0 * PI) phaseRight -= 2.0 * PI
                    val carrier = 0.35 * sin(phaseLeft) + 0.35 * sin(phaseRight)
                    brownLast = (brownLast + 0.018 * white) / 1.018
                    (carrier * 0.45 + brownLast * 1.2).coerceIn(-1.0, 1.0)
                  }
                  SoundscapePreset.OFF -> 0.0
                }
              pcmBuffer[i] = (sample * vol * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size)
            if (written < 0) break
          }
        } catch (_: Throwable) {
          // Graceful fallback in environments without audio hardware (e.g. Robolectric JVM tests)
        } finally {
          runCatching {
            audioTrack?.stop()
            audioTrack?.release()
          }
        }
      }
  }
}
