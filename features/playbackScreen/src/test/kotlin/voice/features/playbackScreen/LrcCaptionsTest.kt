package voice.features.playbackScreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.charset.Charset

class LrcCaptionsTest {
  @Test fun calibrationUsesFileTimeAndDoesNotDoubleApplyTheLrcOffsetOrMarkStart() {
    val lines = parseLrc("[offset:+100]\n[12:30.1]second chapter")
    val cue = lines.single()
    assertEquals(750_500L, cue.fileTime(500))
    assertEquals(749_500L, cue.fileTime(-500))
    assertEquals(-1, lines.captionIndexAt(750_499, 500))
    assertEquals(0, lines.captionIndexAt(750_500, 500))
    assertEquals(0L, CaptionCue(100, "start").fileTime(-500))
  }

  @Test fun textSearchKeepsDistinctTimesAndIgnoresClearingTags() {
    val lines = parseLrc("[00:00][00:10]渡口\n[00:01]\n[00:02]The RIVER")
    assertEquals(listOf(0, 2, 3), lines.captionMatches(" "))
    assertEquals(listOf(0, 3), lines.captionMatches(" 渡口 "))
    assertEquals(listOf(2), lines.captionMatches("river"))
    assertEquals(emptyList<Int>(), lines.captionMatches("missing"))
  }

  @Test fun chapterSearchRetainsOriginalNumberAndMatchesUneditedNames() {
    val item = BookPlayDialogViewState.SelectChapterDialog.ItemViewState(7, "渡口", false, "20:00", "At the river")
    assertEquals(true, item.matches("07"))
    assertEquals(true, item.matches("RIVER"))
    assertEquals(true, item.matches("渡"))
    assertEquals(false, item.matches("8"))
  }

  @Test fun repeatedTagsOffsetsAndSeekingUseFileTime() {
    val lyrics = parseLrc(
      """
        [ti:沿江散步]
        [00:05.250]桥边
        [00:01.2][00:03.04]出发
        [00:05.250]At the bridge
        [00:06]
        [invalid]ignored
        [offset:+100]
      """.trimIndent(),
    )
    assertNull(lyrics.captionAt(1_099))
    assertEquals("出发", lyrics.captionAt(1_100))
    assertEquals("桥边\nAt the bridge", lyrics.captionAt(5_150))
    assertNull(lyrics.captionAt(5_900))
    assertEquals("出发", lyrics.captionAt(2_940))
  }

  @Test fun focusFollowsRepeatedLinesSilenceAndBackwardSeeks() {
    val lines = parseLrc("[00:01][00:03]同一句\n[00:04.5]\n[00:06]最后一句")
    assertEquals(-1, emptyList<CaptionCue>().captionIndexAt(0))
    assertEquals(-1, lines.captionIndexAt(999))
    assertEquals(0, lines.captionIndexAt(1_000))
    assertEquals(1, lines.captionIndexAt(3_000))
    assertEquals(-1, lines.captionIndexAt(4_500))
    assertEquals(-1, lines.captionIndexAt(5_999))
    assertEquals(3, lines.captionIndexAt(6_000))
    assertEquals(0, lines.captionIndexAt(2_999))
  }

  @Test fun supportsCommonChineseEncodingsAndDelayedCaptions() {
    val text = "[offset:-200]\r\n[00:00.00]清晨"
    for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16, Charset.forName("GB18030"))) {
      val cues = parseLrc(decodeLrc(text.toByteArray(charset)))
      assertNull(cues.captionAt(199))
      assertEquals("清晨", cues.captionAt(200))
    }
    assertEquals("清晨", parseLrc("\uFEFF[00:00]清晨").captionAt(0))
  }
}
