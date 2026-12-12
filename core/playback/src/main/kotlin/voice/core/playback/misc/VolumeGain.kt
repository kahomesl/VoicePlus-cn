package voice.core.playback.misc

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import voice.core.data.BookId
import voice.core.playback.audio.SoundEffectStore

/** Existing gain records remain the fallback until the user saves a sound profile. */
@SingleIn(AppScope::class)
@Inject
class VolumeGain(private val effects: SoundEffectStore) {
  private var book: BookId? = null
  var gain = Decibel.Zero
    set(value) {
      field = value
      effects.select(book, value.value)
    }

  fun selectBook(
    id: BookId,
    savedGain: Decibel,
  ) {
    book = id
    gain = savedGain
  }

  companion object {
    val MAX_GAIN = Decibel(18F)
  }
}
