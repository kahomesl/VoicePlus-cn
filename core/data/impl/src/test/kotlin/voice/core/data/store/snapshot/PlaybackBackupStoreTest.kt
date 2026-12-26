package voice.core.data.store.snapshot

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import voice.core.data.BookId
import voice.core.data.CaptionBinding
import voice.core.data.CaptionPreferences
import voice.core.data.ChapterId
import voice.core.data.repo.internals.MemoryDataStore

@RunWith(RobolectricTestRunner::class)
class PlaybackBackupStoreTest {
  private val app = ApplicationProvider.getApplicationContext<Application>()
  private val effects = app.getSharedPreferences("playback_sound_profiles", Context.MODE_PRIVATE)
  private val captions = CaptionPreferences(app)
  private val queue = MemoryDataStore(listOf(BookId("old"), BookId("missing")))
  private val store = PlaybackBackupStore(app, queue)

  @Test
  fun remapsOnlyMatchedProfilesTracksAndQueueEntries() = runTest {
    val custom = """{"preset":"Custom","custom":[-12,0,0,0,12,0,0,0,0,0],"boost":7.5}"""
    val global = """{"enabled":true,"preset":"Vocal"}"""
    effects.edit().putString("global", global).putBoolean("override/old", true)
      .putString("book/old", custom).putString("book/missing", custom).putString("extra", "private").apply()
    val binding = CaptionBinding("content://docs/lyrics", -350L)
    captions.save(ChapterId("audio"), binding)
    val captured = store.capture()
    val decoded = snapshotTestJson.decodeFromString<PlaybackBackup>(snapshotTestJson.encodeToString(PlaybackBackup.serializer(), captured))
    effects.edit().clear().putString("book/untouched", "{}").apply()
    queue.updateData { listOf(BookId("untouched")) }
    captions.replace(mapOf("other" to CaptionBinding(null, 125L)))
    repeat(2) {
      store.restore(decoded, mapOf("old" to "new"), mapOf("audio" to "track"))
    }
    queue.data.first() shouldBe listOf(BookId("new"), BookId("untouched"))
    captions.read(ChapterId("track")) shouldBe binding
    captions.read(ChapterId("other")) shouldBe CaptionBinding(null, 125L)
    effects.getBoolean("override/new", false) shouldBe true
    effects.getString("global", null) shouldBe global
    effects.getString("book/new", null) shouldBe custom
    effects.getString("book/untouched", null) shouldBe "{}"
    effects.contains("book/missing") shouldBe false
    effects.contains("extra") shouldBe false
  }

  @Test
  fun legacyAndUnmatchedBackupsLeaveCurrentPreferencesIntact() = runTest {
    effects.edit().putBoolean("override/old", true).putString("global", "{}").apply()
    captions.save(ChapterId("audio"), CaptionBinding(null, -800L))
    val before = store.capture()
    store.restore(null, mapOf("old" to "old"), mapOf("audio" to "audio"))
    store.restore(PlaybackBackup(), emptyMap(), emptyMap())
    store.capture() shouldBe before
  }

  @Test
  fun invalidSoundProfileCannotReplaceExistingConfiguration() = runTest {
    effects.edit().putString("global", "{}").apply()
    store.restore(PlaybackBackup(global = """{"boost":200.0}"""), mapOf("old" to "old"), emptyMap())
    effects.getString("global", null) shouldBe "{}"
  }
}
