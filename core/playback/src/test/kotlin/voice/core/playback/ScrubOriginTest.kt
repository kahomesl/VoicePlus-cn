package voice.core.playback

import io.kotest.matchers.shouldBe
import org.junit.Test
import voice.core.data.BookId
import voice.core.data.Chapter
import voice.core.data.ChapterId
import voice.core.data.MarkData
import voice.core.playback.session.search.book
import java.time.Instant

class ScrubOriginTest {

  private val first = Chapter(
    id = ChapterId("first"),
    name = null,
    duration = 120_000L,
    fileLastModified = Instant.EPOCH,
    markData = listOf(MarkData(0L, "A"), MarkData(60_000L, "B")),
  )
  private val second = first.copy(id = ChapterId("second"), duration = 240_000L)
  private val book = book(chapters = listOf(first, second))
  private val origin = ScrubOrigin(book.id, 0L)
  private val playing = LivePlaybackState(book.id, first.id, 59_999L, true, 1F)

  @Test
  fun `accepts same mark and the saved position before preparation`() {
    origin.matches(book, 0, playing) shouldBe true
    origin.matches(book, 0, null) shouldBe true
  }

  @Test
  fun `a new file with the same mark start cannot inherit the drag`() {
    origin.matches(book, 0, playing.copy(chapterId = second.id, positionMs = 1L)) shouldBe false
  }

  @Test
  fun `crossing an embedded chapter while dragging cancels the old seek`() {
    val next = playing.copy(positionMs = 60_000L)
    origin.matches(book, 0, next) shouldBe false
    ScrubOrigin(book.id, 60_000L).matches(book, 0, next) shouldBe true
  }

  @Test
  fun `a different book cannot inherit a seek even if the file is shared`() {
    origin.matches(book, 0, playing.copy(bookId = BookId("other"))) shouldBe false
    ScrubOrigin(BookId("other"), 0L).matches(book, 0, null) shouldBe false
  }
}
