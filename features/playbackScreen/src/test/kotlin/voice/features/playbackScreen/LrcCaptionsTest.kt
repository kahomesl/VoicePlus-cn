package voice.features.playbackScreen

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LrcCaptionsTest {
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
