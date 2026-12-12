package voice.core.playback.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class SoundDspTest {
  private fun render(
    engine: SoundDsp,
    settings: SoundProfile,
    samples: ShortArray,
  ): ShortArray {
    val input = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    val output = ByteBuffer.allocate(input.capacity()).order(ByteOrder.LITTLE_ENDIAN)
    samples.forEach { input.putShort(it) }
    input.flip()
    engine.process(settings, input, output)
    assertEquals(samples.size * 2, output.position())
    output.flip()
    return ShortArray(samples.size) { output.short }
  }

  @Test fun presetsKeepTheirCurvesAndSavedCustomBands() {
    val custom = SoundProfile(enabled = true, preset = SoundPreset.Custom).withBand(5, 9)
    for (preset in SoundPreset.entries.filter { it != SoundPreset.Custom }) {
      val fixed = custom.copy(preset = preset)
      assertEquals(fixed, fixed.withBand(5, -12))
      val boosted = fixed.copy(boost = 13f)
      assertEquals(preset.bands, boosted.bands)
      assertEquals(custom.bands, boosted.copy(preset = SoundPreset.Custom).bands)
    }
    val disabled = custom.copy(enabled = false)
    assertEquals(disabled, disabled.withBand(5, -12))
  }

  @Test fun dryPathsAreBitExact() {
    val source = ShortArray(65536) { it.toShort() }
    for (profile in listOf(SoundProfile(enabled = true), SoundProfile(preset = SoundPreset.Vocal, boost = 18f))) {
      assertArrayEquals(source, render(SoundDsp(44100, 2, profile), profile, source))
    }
  }

  @Test fun frequencyResponseAndChannelIsolation() {
    for (rate in listOf(8000, 16000, 22050, 44100, 48000, 96000)) {
      val signal = ShortArray(rate * 2) { i ->
        if (i % 2 == 0) (4000 * sin(2 * PI * 1000 * (i / 2) / rate)).roundToInt().toShort() else 0
      }
      for (gain in listOf(-12, 12)) {
        val profile = SoundProfile(enabled = true, preset = SoundPreset.Custom).withBand(5, gain)
        val samples = render(SoundDsp(rate, 2, profile), profile, signal)
        var energy = 0.0
        var dry = 0.0
        for (i in rate until samples.size step 2) {
          energy += samples[i].toDouble() * samples[i]
          dry += signal[i].toDouble() * signal[i]
          assertEquals(0, samples[i + 1].toInt())
        }
        // Positive gain is offset by the same amount of preamp headroom at this band centre.
        assertEquals(minOf(0, gain).toDouble(), 20 * log10(sqrt(energy / dry)), 0.04)
      }
    }
  }

  @Test fun limiterIsMonotonicAndLowLevelsRemainLinear() {
    val profile = SoundProfile(enabled = true, boost = 18f)
    val ramp = ShortArray(65536) { (it - 32768).toShort() }
    val samples = render(SoundDsp(48000, 1, profile), profile, ramp)
    assertTrue(samples.indices.drop(1).all { samples[it] >= samples[it - 1] })
    assertEquals(7943.0, samples[32768 + 1000].toDouble(), 1.0)
    assertTrue(samples[32768 + 3900] in 30001..32766)
    assertEquals(32767, samples.last().toInt())
    assertEquals(-32768, samples.first().toInt())
  }

  @Test fun liveSwitchesAreContinuousAndReturnToBypass() {
    val dry = SoundProfile()
    val extreme = SoundProfile(enabled = true, preset = SoundPreset.Custom, boost = 18f).withBand(0, 12)
    val engine = SoundDsp(48000, 1, dry)
    val signal = ShortArray(73) { 5000 }
    var previous = 5000
    for (i in 0..79) {
      val requested = if (i in 0..16 || i == 18) extreme else dry
      val samples = render(engine, requested, signal)
      for (value in samples) {
        assertTrue("switch impulse at block $i", abs(value - previous) < 300)
        previous = value.toInt()
      }
      if (i > 50) assertArrayEquals(signal, samples)
    }
  }

  @Test fun outOfRangeBandsStayDryAndBlocksPreserveState() {
    val high = SoundProfile(enabled = true, preset = SoundPreset.Custom).withBand(9, 12)
    val input = ShortArray(4096) { ((it * 997) % 12000).toShort() }
    assertArrayEquals(input, render(SoundDsp(16000, 1, high), high, input))
    for (preset in SoundPreset.entries) {
      val p = SoundProfile(true, preset, List(10) { if (it % 2 == 0) 12 else -12 }, 18f)
      val continuous = render(SoundDsp(44100, 1, p), p, input)
      val engine = SoundDsp(44100, 1, p)
      val split = render(engine, p, input.copyOfRange(0, 73)) + render(engine, p, input.copyOfRange(73, input.size))
      assertArrayEquals(continuous, split)
    }
  }
}
