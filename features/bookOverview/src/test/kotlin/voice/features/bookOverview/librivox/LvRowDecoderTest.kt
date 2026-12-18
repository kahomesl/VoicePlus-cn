package voice.features.bookOverview.librivox

import io.kotest.matchers.shouldBe
import org.json.JSONArray
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LvRowDecoderTest {
  @Test
  fun `recordings share repeated metadata without merging their contents`() {
    val decoder = LvRowDecoder()
    val first = decoder.parseRow(JSONArray("""[1,"呐喊","鲁迅","Chinese",60,2,"one","Short Stories"]"""))
    val second = decoder.parseRow(
      JSONArray("""[2,"选集","鲁迅","Chinese",30,1,"two","Short Stories","选集","Lu Xun",[["故乡",30,"Jing Li"]]]"""),
    )
    assertSame(first.author, second.author)
    assertSame(first.language, second.language)
    assertSame(first.categories, second.categories)
    first.count shouldBe 2
    first.chapters.isEmpty() shouldBe true
    first.original shouldBe first.title
    second.count shouldBe 1
    filterLv(listOf(first, second), "Lu 故乡 Jing", "Chinese", "fiction") shouldBe listOf(second)
  }
}
