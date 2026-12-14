package voice.core.playback.audio

import android.content.Context
import androidx.core.content.edit
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import voice.core.data.BookId

@SingleIn(AppScope::class)
@Inject
class SoundEffectStore(context: Context) {
  private val prefs = context.getSharedPreferences("playback_sound_profiles", Context.MODE_PRIVATE)
  private val changes = MutableStateFlow(0L)
  val revision = changes.asStateFlow()

  // Only immutable snapshots cross from the controls to the renderer thread.
  private val current = MutableStateFlow(SoundProfile())
  val playing = current.asStateFlow()
  private var playingBook: BookId? = null
  private var legacyBoost = 0f

  fun independent(book: BookId): Boolean = prefs.getBoolean("override/${book.value}", false)

  private fun read(key: String): SoundProfile? {
    val encoded = prefs.getString(key, null) ?: return null
    return runCatching { Json.decodeFromString<SoundProfile>(encoded) }.getOrNull()
  }

  fun profile(
    book: BookId,
    fallback: Float,
  ): SoundProfile {
    if (independent(book)) read("book/${book.value}")?.let { return it }
    return read("global") ?: SoundProfile(enabled = fallback > 0f, boost = fallback.coerceIn(0f, 18f))
  }

  @Synchronized fun setIndependent(
    book: BookId,
    enabled: Boolean,
    fallback: Float,
  ) {
    prefs.edit {
      if (enabled && !prefs.contains("book/${book.value}")) {
        putString("book/${book.value}", Json.encodeToString(profile(book, fallback)))
      }
      putBoolean("override/${book.value}", enabled)
    }
    changed()
  }

  @Synchronized fun save(
    book: BookId,
    profile: SoundProfile,
  ) {
    val key = if (independent(book)) "book/${book.value}" else "global"
    prefs.edit { putString(key, Json.encodeToString(profile)) }
    changed()
  }

  @Synchronized fun select(
    book: BookId?,
    fallback: Float,
  ) {
    if (book == playingBook && fallback == legacyBoost) return
    playingBook = book
    legacyBoost = fallback
    refresh()
  }

  private fun changed() {
    refresh()
    changes.value++
  }

  private fun refresh() {
    current.value = playingBook?.let { profile(it, legacyBoost) } ?: SoundProfile()
  }
}
