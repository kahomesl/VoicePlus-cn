package voice.features.bookOverview.librivox

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.Assert.assertSame
import org.junit.Test

class LvBrowseTest {
  private val collection = LvBook(
    id = 6123,
    title = "呐喊",
    author = "鲁迅",
    original = "呐喊 (Call to Arms)",
    aliases = "魯迅 Lu Xun Xun Lu",
    language = "Chinese",
    categories = lvCategories("Short Stories"),
    chapters = listOf(
      LvChapter("孔乙己", 661, "Jing Li", ""),
      LvChapter("阿Q正传", 1900, "Jing Li", ""),
    ),
  )
  private val english = LvBook(
    id = 4023,
    title = "Pride and Prejudice (version 4)",
    author = "Jane Austen",
    aliases = "傲慢与偏见",
    language = "English",
    categories = lvCategories("Romance|Fiction"),
  )
  private val books = listOf(
    collection,
    collection.copy(id = 9414, title = "阿Q正传", original = "The True Story of Ah Q", chapters = emptyList()),
    english,
    english.copy(id = 969, title = "Pride and Prejudice (version 5)"),
    LvBook(10, "The Moon", language = "English", categories = lvCategories("Non-fiction|Astronomy")),
  )

  @Test
  fun `all terms can match across author aliases book titles chapter names and readers`() {
    for (query in listOf("鲁迅 孔乙己", "魯迅 jING Li", "Lu Xun Call to Arms", "呐喊 Xun Lu")) {
      filterLv(books, query, "", "") shouldBe listOf(collection)
    }
  }

  @Test
  fun `standalone recording precedes matching anthology chapter`() {
    filterLv(books, "阿q正传", "", "").map { it.id } shouldBe listOf(9414, 6123)
  }

  @Test
  fun `narration language and genre narrow matches without merging editions`() {
    filterLv(books, "傲慢与偏见", "English", "fiction").map { it.id } shouldBe listOf(4023, 969)
    filterLv(books, "傲慢与偏见", "Chinese", "").isEmpty() shouldBe true
    filterLv(books, "", "English", "science").map { it.id } shouldBe listOf(10)
    filterLv(books, "", "English", "fiction").map { it.id } shouldBe listOf(4023, 969)
    filterLv(books, "", "", "") shouldBe books
  }

  @Test
  fun `browsing the complete catalog reuses the source list`() {
    assertSame(books, filterLv(books, "", "", ""))
    assertSame(books, filterLv(books, "  …  ", "", ""))
    filterLv(books, "", "Chinese", "").map { it.id } shouldBe listOf(6123, 9414)
    filterLv(books, "", "", "science").map { it.id } shouldBe listOf(10)
  }

  @Test
  fun `genres can belong to multiple shelves and distinguish science fiction`() {
    lvCategories("Adventure|Detective Fiction").toSet() shouldBe setOf("mystery", "adventure", "fiction")
    lvCategories("Science Fiction") shouldBe listOf("fiction")
    lvCategories("") shouldBe listOf("other")
  }

  @Test
  fun `valid recording manifest accepts small duration rounding errors`() {
    val chapters = listOf(LvChapter("One", 600, "", "01.mp3"), LvChapter("Two", 500, "", "02.mp3"))
    validateLvChapters(chapters, 1101)
    validateLvChapters(chapters, 0)
  }

  @Test
  fun `incomplete or duplicate files must not satisfy the recording manifest`() {
    val chapter = LvChapter("One", 600, "", "01.mp3")
    shouldThrow<IllegalArgumentException> { validateLvChapters(emptyList(), 0) }
    shouldThrow<IllegalArgumentException> { validateLvChapters(listOf(chapter.copy(url = "")), 600) }
    shouldThrow<IllegalArgumentException> { validateLvChapters(listOf(chapter.copy(url = "null")), 600) }
    shouldThrow<IllegalArgumentException> { validateLvChapters(listOf(chapter, chapter.copy(title = "Two")), 1200) }
    shouldThrow<IllegalArgumentException> { validateLvChapters(listOf(chapter), 1100) }
  }
}
