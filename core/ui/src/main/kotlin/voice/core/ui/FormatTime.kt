package voice.core.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import java.util.concurrent.TimeUnit
import voice.core.strings.R as StringsR

fun formatTime(
  timeMs: Long,
  durationMs: Long = 0,
): String {
  val m = timeMs.minutes()
  val s = timeMs.seconds()
  val largerTime = maxOf(timeMs, durationMs)
  val hourDigits = largerTime.hours().digits()
  return if (hourDigits > 0) {
    val h = timeMs.hours()
    "%1\$0${hourDigits}d:%2\$02d:%3\$02d".format(h, m, s)
  } else {
    val minuteDigits = largerTime.minutes().digits()
    val pattern = if (minuteDigits == 0) {
      "%1\$d:%2\$02d"
    } else {
      "%1\$0${minuteDigits}d:%2\$02d"
    }
    pattern.format(m, s)
  }
}

/** A length at a glance: "14h 20m", or "45m" under an hour. Never "0m" for time that is still there. */
@Composable
fun formatShortTime(timeMs: Long): String = formatShortTime(timeMs, LocalResources.current)

fun formatShortTime(
  timeMs: Long,
  resources: Resources,
): String {
  val h = timeMs.hours()
  val m = if (timeMs in 1 until 60_000) 1L else timeMs.minutes()
  return if (h > 0) {
    resources.getString(StringsR.string.duration_hours_minutes, h, m)
  } else {
    resources.getString(StringsR.string.duration_minutes, m)
  }
}

private fun Long.digits(): Int {
  return if (this == 0L) {
    0
  } else {
    toString().length
  }
}

private fun Long.hours() = TimeUnit.MILLISECONDS.toHours(this)

private fun Long.minutes() = TimeUnit.MILLISECONDS.toMinutes(this) % 60

private fun Long.seconds() = TimeUnit.MILLISECONDS.toSeconds(this) % 60
