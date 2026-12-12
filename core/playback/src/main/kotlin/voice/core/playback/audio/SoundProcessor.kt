// SPDX-License-Identifier: GPL-3.0-only
// Adapted from the Clio contributors' peaking EQ and tanh gain stage. See app/src/main/assets/licenses/Clio-audio.md.
package voice.core.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

internal class SoundProcessor(private val profile: () -> SoundProfile) : BaseAudioProcessor() {
  private var dsp: SoundDsp? = null

  // Stay in Media3's processor list even while dry so enabling never requires a flush/reload.
  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw UnhandledAudioFormatException(inputAudioFormat)
    return inputAudioFormat
  }

  override fun onFlush(streamMetadata: StreamMetadata) {
    dsp = SoundDsp(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, profile())
  }

  override fun onReset() {
    dsp = null
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    if (!inputBuffer.hasRemaining()) return
    val out = replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.LITTLE_ENDIAN)
    checkNotNull(dsp).process(profile(), inputBuffer.order(ByteOrder.LITTLE_ENDIAN), out)
    out.flip()
  }
}

internal class SoundDsp(
  private val rate: Int,
  private val channels: Int,
  initial: SoundProfile,
) {
  private var target = initial
  private var current = Bank(initial, rate, channels)
  private var previous: Bank? = null
  private val fadeFrames = (rate * 0.015).roundToInt().coerceAtLeast(1)
  private var remaining = 0

  fun process(
    profile: SoundProfile,
    input: ByteBuffer,
    out: ByteBuffer,
  ) {
    while (input.hasRemaining()) {
      // Finish an in-flight transition before coalescing subsequent slider events.
      if (remaining == 0 && profile !== target && profile != target) {
        previous = current
        current = Bank(profile, rate, channels)
        remaining = fadeFrames
        target = profile
      }
      if (remaining == 0 && current.dry) {
        out.put(input)
        return
      }
      val frames = input.remaining() / (2 * channels)
      require(frames > 0) { "Incomplete PCM frame" }
      val batch = if (remaining == 0) frames else minOf(frames, remaining)
      repeat(batch) {
        val fraction = if (remaining == 0) 1.0 else 1.0 - remaining.toDouble() / fadeFrames
        for (ch in 0 until channels) {
          val raw = input.short.toDouble()
          val wet = current.sample(raw, ch)
          val old = previous
          val value = if (old == null) wet else old.sample(raw, ch) * (1.0 - fraction) + wet * fraction
          out.putShort(value.roundToInt().coerceIn(-32768, 32767).toShort())
        }
        if (remaining > 0 && --remaining == 0) previous = null
      }
    }
  }

  private class Bank(
    profile: SoundProfile,
    rate: Int,
    channels: Int,
  ) {
    private val bands = profile.bands
    private val active = bandFrequencies.indices.filter { profile.enabled && bands[it] != 0 && bandFrequencies[it] * 2 < rate }
    private val filters = active.map { Peak(bandFrequencies[it], bands[it], rate, channels) }.toTypedArray()
    private val headroom = active.maxOfOrNull { bands[it] }?.coerceAtLeast(0) ?: 0
    private val preamp = 10.0.pow(-headroom / 20.0)
    private val gain = 10.0.pow(profile.boost / 20.0)
    val dry = !profile.enabled || (filters.isEmpty() && profile.boost == 0f)

    fun sample(
      raw: Double,
      channel: Int,
    ): Double {
      if (dry) return raw
      var value = raw * preamp
      for (filter in filters) value = filter.apply(value, channel)
      value *= gain
      return when {
        value > 30000 -> 30000 + 2767 * tanh((value - 30000) / 2767)
        value < -30000 -> -30000 - 2768 * tanh((-value - 30000) / 2768)
        else -> value
      }
    }
  }

  // RBJ peaking biquad, transposed direct form II. Each channel has its own delay line.
  private class Peak(
    hz: Int,
    db: Int,
    rate: Int,
    channels: Int,
  ) {
    private val w = 2 * PI * hz / rate
    private val amplitude = 10.0.pow(db / 40.0)
    private val alpha = sin(w) / (2 * 1.2)
    private val a0 = 1 + alpha / amplitude
    private val b0 = (1 + alpha * amplitude) / a0
    private val b1 = -2 * cos(w) / a0
    private val b2 = (1 - alpha * amplitude) / a0
    private val a2 = (1 - alpha / amplitude) / a0
    private val z1 = DoubleArray(channels)
    private val z2 = DoubleArray(channels)

    fun apply(
      x: Double,
      ch: Int,
    ): Double {
      val y = b0 * x + z1[ch]
      z1[ch] = b1 * (x - y) + z2[ch]
      z2[ch] = b2 * x - a2 * y
      return y
    }
  }
}
