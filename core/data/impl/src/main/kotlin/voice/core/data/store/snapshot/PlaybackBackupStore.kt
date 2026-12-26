package voice.core.data.store.snapshot

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import voice.core.data.BookId
import voice.core.data.CaptionBinding
import voice.core.data.CaptionPreferences
import voice.core.data.store.UpNextStore

@Serializable
internal data class PlaybackBackup(
  val global: String? = null,
  val profiles: Map<String, String> = emptyMap(),
  val independent: Set<String> = emptySet(),
  val queue: List<String> = emptyList(),
  val captions: Map<String, CaptionBinding> = emptyMap(),
)

// Only accept settings understood by the renderer. No arbitrary preference keys from the archive.
@Serializable
private data class Profile(
  val enabled: Boolean = false,
  val preset: String = "Flat",
  val custom: List<Int> = List(10) { 0 },
  val boost: Float = 0f,
) {
  init {
    require(preset in setOf("Flat", "Vocal", "Treble", "BassCut", "DeEsser", "Custom"))
    require(custom.size == 10 && custom.all { it in -12..12 } && boost in 0f..18f)
  }
}

@SingleIn(AppScope::class)
@Inject
internal class PlaybackBackupStore(
  application: Application,
  @UpNextStore private val queue: DataStore<List<BookId>>,
) {
  private val effects = application.getSharedPreferences("playback_sound_profiles", Context.MODE_PRIVATE)
  private val captionStore = application.getSharedPreferences("voice_caption_bindings", Context.MODE_PRIVATE)
  private val captions = CaptionPreferences(application)

  fun changes(): Flow<Unit> = merge(
    queue.data.drop(1).map { },
    callbackFlow {
      val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
      effects.registerOnSharedPreferenceChangeListener(listener)
      captionStore.registerOnSharedPreferenceChangeListener(listener)
      awaitClose {
        effects.unregisterOnSharedPreferenceChangeListener(listener)
        captionStore.unregisterOnSharedPreferenceChangeListener(listener)
      }
    },
  )

  suspend fun capture(): PlaybackBackup {
    val saved = effects.all
    return PlaybackBackup(
      global = saved["global"] as? String,
      profiles = saved.mapNotNull { (key, value) ->
        if (key.startsWith("book/") && value is String) key.removePrefix("book/") to value else null
      }.toMap(),
      independent = saved.filter { (key, value) -> key.startsWith("override/") && value == true }
        .keys.mapTo(mutableSetOf()) { it.removePrefix("override/") },
      queue = queue.data.first().map { it.value },
      captions = captions.bindings(),
    )
  }

  suspend fun restore(
    saved: PlaybackBackup?,
    bookIds: Map<String, String>,
    chapterIds: Map<String, String>,
  ) = withContext(Dispatchers.IO) {
    if (saved == null || bookIds.isEmpty()) return@withContext
    val affected = bookIds.values.toSet()
    val incoming = saved.queue.mapNotNull(bookIds::get).distinct().map(::BookId)
    queue.updateData { existing -> incoming + existing.filterNot { it.value in affected } }
    val existingBindings = captions.bindings()
    val merged = existingBindings.toMutableMap()
    chapterIds.forEach { (source, target) ->
      val binding = saved.captions[source]
      if (binding == null) merged.remove(target) else merged[target] = binding
    }
    if (merged != existingBindings) captions.replace(merged)
    effects.edit(commit = true) {
      putProfile("global", saved.global)
      bookIds.forEach { (old, new) ->
        if (putProfile("book/$new", saved.profiles[old])) {
          val key = "override/$new"
          val enabled = old in saved.independent
          if (enabled || effects.contains(key)) putBoolean(key, enabled)
        }
      }
    }
  }

  @IgnorableReturnValue
  private fun SharedPreferences.Editor.putProfile(
    key: String,
    encoded: String?,
  ): Boolean {
    if (encoded != null && runCatching { Json.decodeFromString<Profile>(encoded) }.isFailure) return false
    putString(key, encoded)
    return true
  }
}
