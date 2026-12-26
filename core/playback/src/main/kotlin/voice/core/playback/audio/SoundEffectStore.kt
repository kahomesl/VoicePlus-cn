package voice.core.playback.audio

import android.content.Context
import android.content.SharedPreferences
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

  // A drag publishes the latest immutable value immediately. Only the final value goes to disk.
  private data class Pending(
    val key: String,
    val value: SoundProfile,
  )
  private var pending: Pending? = null

  // Settings restored from a snapshot can change outside the editor. Keep a strong reference:
  // SharedPreferences itself only holds a weak reference to listeners.
  private val restored = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
    synchronized(this) {
      val before = current.value
      refresh()
      if (current.value != before) changes.value++
    }
  }

  init {
    prefs.registerOnSharedPreferenceChangeListener(restored)
  }

  private fun profileKey(book: BookId) = if (independent(book)) "book/${book.value}" else "global"

  fun independent(book: BookId): Boolean = prefs.getBoolean("override/${book.value}", false)

  private fun read(key: String): SoundProfile? {
    pending?.takeIf { it.key == key }?.let { return it.value }
    val encoded = prefs.getString(key, null) ?: return null
    return runCatching { Json.decodeFromString<SoundProfile>(encoded) }.getOrNull()
  }

  @Synchronized fun profile(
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
    flush()
    prefs.edit {
      if (enabled && !prefs.contains("book/${book.value}")) {
        putString("book/${book.value}", Json.encodeToString(profile(book, fallback)))
      }
      putBoolean("override/${book.value}", enabled)
    }
    changed()
  }

  @Synchronized fun preview(
    book: BookId,
    profile: SoundProfile,
  ) {
    val key = profileKey(book)
    if (pending?.key != key) flush()
    if (pending?.value == profile) return
    pending = Pending(key, profile)
    changed()
  }

  @Synchronized fun flush() {
    val update = pending ?: return
    prefs.edit { putString(update.key, Json.encodeToString(update.value)) }
    pending = null
  }

  @Synchronized fun save(
    book: BookId,
    profile: SoundProfile,
  ) {
    preview(book, profile)
    flush()
  }

  @Synchronized fun select(
    book: BookId?,
    fallback: Float,
  ) {
    if (book == playingBook && fallback == legacyBoost) return
    flush()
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
