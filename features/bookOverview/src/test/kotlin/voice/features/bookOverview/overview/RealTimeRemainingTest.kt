package voice.features.bookOverview.overview

import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import voice.core.data.realTimeRemainingMs
import voice.core.ui.formatShortTime
import voice.features.bookOverview.book
import voice.features.bookOverview.chapter

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class RealTimeRemainingTest {

  @Test
  fun `remaining time is wall-clock at the book's playback speed`() {
    val book = book(
      chapters = listOf(chapter(duration = 10_000), chapter(duration = 10_000)),
      time = 4_000,
    )
    book.realTimeRemainingMs() shouldBe 16_000L

    val atDoubleSpeed = book.copy(content = book.content.copy(playbackSpeed = 2f))
    atDoubleSpeed.realTimeRemainingMs() shouldBe 8_000L

    val finished = book.copy(content = book.content.copy(positionInChapter = 10_000, currentChapter = book.chapters.last().id))
    finished.realTimeRemainingMs() shouldBe 0L
  }

  @Test
  fun `short times read as hours and minutes`() {
    val resources = RuntimeEnvironment.getApplication().resources
    formatShortTime((14 * 60 + 20) * 60_000L + 59_000, resources) shouldBe "14h 20m"
    formatShortTime(3 * 3_600_000L, resources) shouldBe "3h 0m"
    formatShortTime(45 * 60_000L, resources) shouldBe "45m"
    formatShortTime(20_000, resources) shouldBe "1m"
    formatShortTime(0, resources) shouldBe "0m"
  }

  @Test
  @Config(qualifiers = "zh-rCN")
  fun `short times use Chinese units`() {
    val resources = RuntimeEnvironment.getApplication().resources
    formatShortTime(3_660_000, resources) shouldBe "1 小时 1 分"
    formatShortTime(20_000, resources) shouldBe "1 分"
  }
}
