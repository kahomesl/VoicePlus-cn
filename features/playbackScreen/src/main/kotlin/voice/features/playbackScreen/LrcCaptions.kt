package voice.features.playbackScreen

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

internal data class CaptionCue(
  val startMs: Long,
  val text: String,
)

private val timeTag = Regex("""\[(\d{1,7}):([0-5]\d)(?:[.:](\d{1,3}))?]""")
private val offsetTag = Regex("""\[offset:\s*([+-]?\d{1,9})\s*]""", RegexOption.IGNORE_CASE)

internal fun parseLrc(source: String): List<CaptionCue> {
  val lines = sortedMapOf<Long, MutableSet<String>>()
  var offset = 0L
  for (raw in source.lineSequence()) {
    val line = raw.trim().removePrefix("\uFEFF")
    val header = offsetTag.matchEntire(line)
    if (header != null) {
      offset = header.groupValues[1].toLong()
      continue
    }
    var tag = timeTag.matchAt(line, 0) ?: continue
    val starts = mutableListOf<Long>()
    var end: Int
    while (true) {
      val (minutes, seconds, fraction) = tag.destructured
      starts += minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fraction.padEnd(3, '0').toLong()
      end = tag.range.last + 1
      while (end < line.length && line[end].isWhitespace()) end++
      tag = timeTag.matchAt(line, end) ?: break
    }
    val text = line.substring(end).trim()
    for (start in starts) {
      val group = lines.getOrPut(start) { linkedSetOf() }
      if (text.isNotEmpty()) group.add(text)
    }
  }
  return lines.map { (time, text) -> CaptionCue(time - offset, text.joinToString("\n")) }
}

internal fun List<CaptionCue>.captionAt(positionMs: Long): String? = getOrNull(captionIndexAt(positionMs))?.text

/** Positive calibration delays display and seeks equally. The file's own offset was applied while parsing. */
internal fun CaptionCue.fileTime(offsetMs: Long): Long = (startMs + offsetMs).coerceAtLeast(0)

internal fun List<CaptionCue>.captionMatches(query: String): List<Int> {
  val term = query.trim()
  return indices.filter { this[it].text.isNotBlank() && this[it].text.contains(term, ignoreCase = true) }
}

/** Keep repeated lyrics distinct. Blank cues explicitly clear the display until the next time tag. */
internal fun List<CaptionCue>.captionIndexAt(
  positionMs: Long,
  offsetMs: Long = 0L,
): Int {
  val match = binarySearchBy(positionMs - offsetMs) { it.startMs }
  val index = if (match >= 0) match else -match - 2
  return if (index < 0 || this[index].text.isBlank()) -1 else index
}

internal fun decodeLrc(bytes: ByteArray): String {
  if (bytes.size >= 2) {
    if ((bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte()) ||
      (bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte())
    ) {
      return bytes.toString(Charsets.UTF_16)
    }
  }
  return try {
    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
  } catch (_: CharacterCodingException) {
    bytes.toString(Charset.forName("GB18030"))
  }
}
