package voice.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptionPreferencesTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val store = CaptionPreferences(context)
  private val chapter = ChapterId("one")

  @Test fun bindingsAreIsolatedAndSurviveRecreation() {
    val manual = CaptionBinding("content://files/123", -700)
    store.save(chapter, manual)
    CaptionPreferences(context).read(chapter) shouldBe manual
    store.read(ChapterId("two")) shouldBe CaptionBinding()
    store.save(chapter, CaptionBinding())
    store.bindings() shouldBe emptyMap()
  }

  @Test fun invalidEntriesCannotDestroyExistingSettings() {
    val prior = CaptionBinding(offsetMs = 100)
    store.save(chapter, prior)
    runCatching { store.replace(mapOf("bad" to CaptionBinding("file:///tmp/file"))) }.isFailure shouldBe true
    store.read(chapter) shouldBe prior
    runCatching { store.save(chapter, CaptionBinding(offsetMs = Long.MAX_VALUE)) }.isFailure shouldBe true
    store.read(chapter) shouldBe prior
  }
}
