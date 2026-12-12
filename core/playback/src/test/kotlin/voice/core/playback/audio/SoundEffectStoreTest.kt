package voice.core.playback.audio

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import voice.core.data.BookId
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class SoundEffectStoreTest {
  @Test fun switchesBooksAndRetainsCustomCurvesAcrossRestarts() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SoundEffectStore(context)
    val first = BookId("one")
    val second = BookId("two")
    store.select(first, 4f)
    assertEquals(4f, store.playing.value.boost)
    val global = SoundProfile(enabled = true, preset = SoundPreset.Vocal)
    store.save(first, global)
    store.setIndependent(first, true, 4f)
    assertEquals(global, store.playing.value)
    val custom = global.copy(preset = SoundPreset.Custom).withBand(3, 11).copy(boost = 18f)
    store.save(first, custom)
    store.select(second, 0f)
    assertEquals(global, store.playing.value)
    store.setIndependent(first, false, 4f)
    store.setIndependent(first, true, 4f)
    store.save(first, custom.copy(preset = SoundPreset.Treble))
    val restarted = SoundEffectStore(context)
    restarted.select(first, 4f)
    assertEquals(custom, restarted.playing.value.copy(preset = SoundPreset.Custom))
    restarted.save(first, SoundProfile())
    assertEquals(SoundProfile(), restarted.playing.value)
    assertEquals(global, restarted.profile(second, 0f))
  }

  @Suppress("DEPRECATION")
  @Test
  fun media3KeepsProcessorAvailableAndFlushResetsChapterHistory() {
    var target = SoundProfile()
    val processor = SoundProcessor { target }
    processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
    processor.flush()
    assertTrue(processor.isActive)
    fun render(): ShortArray {
      val buf = ByteBuffer.allocateDirect(8192).order(ByteOrder.nativeOrder())
      repeat(buf.capacity() / 2) { buf.putShort(1234) }
      buf.flip()
      processor.queueInput(buf)
      val out = processor.output.order(ByteOrder.nativeOrder())
      return ShortArray(out.remaining() / 2) { out.short }
    }
    assertTrue(render().all { it.toInt() == 1234 })
    target = SoundProfile(enabled = true, preset = SoundPreset.Vocal, boost = 18f)
    assertTrue(render().last().toInt() > 1234)
    processor.flush()
    val start = render()
    assertEquals(start.size, render().size)
    processor.flush()
    assertArrayEquals(start, render())
    processor.reset()
  }
}
