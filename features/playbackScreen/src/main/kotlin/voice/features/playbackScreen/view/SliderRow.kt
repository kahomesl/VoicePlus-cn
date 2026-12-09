// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.time.Duration
import kotlinx.coroutines.delay
import voice.core.strings.R
import voice.core.ui.formatTime
import voice.features.playbackScreen.atSpeed

@Composable
internal fun SliderRow(
  duration: Duration,
  playedTime: Duration,
  playbackSpeed: Float,
  onSeek: (Duration) -> Unit,
  showRemaining: Boolean,
  onTimeClick: () -> Unit,
  playing: Boolean,
  clock: () -> Float,
) {
  Column(Modifier.fillMaxWidth()) {
    var localValue by remember { mutableFloatStateOf(0F) }
    var dragging by remember { mutableStateOf(false) }
    // The reported position lags a seek (it is persisted asynchronously), so after release we keep
    // showing the value the user chose until the report catches up — otherwise the thumb snaps back
    // to the stale pre-drag position for a beat and then leaps forward, which reads as jitter.
    var heldAfterSeek by remember { mutableStateOf<Float?>(null) }

    val liveFraction = (playedTime / duration).toFloat().coerceIn(0F, 1F)
    heldAfterSeek?.let { held ->
      // Release the hold as soon as the reported position lands near the chosen target. Done in an
      // effect, not the composition body — writing state that this pass already read is the classic
      // backwards write and forces a guaranteed extra recomposition frame.
      val caughtUp = abs(liveFraction - held) * duration.inWholeMilliseconds <= CATCH_UP_TOLERANCE_MS
      LaunchedEffect(caughtUp) {
        if (caughtUp) heldAfterSeek = null
      }
      // Hard deadline keyed on the hold itself (not the ticking position), so a seek that never
      // reflects back — book switched mid-hold, seek rejected — can't freeze the thumb.
      LaunchedEffect(held) {
        delay(HOLD_TIMEOUT_MS)
        heldAfterSeek = null
      }
    }

    val displayedFraction = when {
      dragging -> localValue
      else -> heldAfterSeek ?: liveFraction
    }
    // Labels show listening time at the current speed; the slider itself stays on audio time.
    val listeningMs = duration.atSpeed(playbackSpeed).inWholeMilliseconds
    val elapsedMs = (listeningMs * displayedFraction).toLong()
    Slider(
      modifier = Modifier.fillMaxWidth(),
      thumb = { Box(Modifier.size(width = 4.dp, height = 24.dp)) },
      track = { WaveTrack(displayedFraction, playing && !dragging, clock) },
      value = displayedFraction,
      onValueChange = {
        dragging = true
        localValue = it
      },
      onValueChangeFinished = {
        onSeek(duration * localValue.toDouble())
        heldAfterSeek = localValue
        dragging = false
      },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically) {
      Text(formatTime(timeMs = elapsedMs, durationMs = listeningMs), style = MaterialTheme.typography.labelMedium)
      Text(
        text = if (showRemaining) "−" + formatTime(timeMs = listeningMs - elapsedMs + 999, durationMs = listeningMs)
          else formatTime(timeMs = listeningMs, durationMs = listeningMs),
        modifier = Modifier.clip(MaterialTheme.shapes.small)
          .clickable(onClickLabel = stringResource(R.string.chapter_time_toggle), role = Role.Button, onClick = onTimeClick)
          .padding(horizontal = 4.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

// How close (in playback time) the reported position must get to the seek target before the
// slider trusts it again. Position persists at 1s granularity; 2.5s absorbs one write cycle
// plus the auto-rewind-free seek landing slightly off the exact target.
private const val CATCH_UP_TOLERANCE_MS = 2_500L

private const val HOLD_TIMEOUT_MS = 2_000L


@Composable
private fun WaveTrack(fraction: Float, playing: Boolean, clock: () -> Float) {
  val colors = MaterialTheme.colorScheme
  val path = remember { Path() }
  Canvas(Modifier.fillMaxWidth().height(24.dp)) {
    drawWavyTrack(path, fraction, if (playing) 1f else 0f, clock() * 2f * PI.toFloat() * 0.2f,
      4.dp.toPx(), 24.dp.toPx(), colors.primary, colors.secondaryContainer)
  }
}

private fun DrawScope.drawWavyTrack(
  path: Path,
  fraction: Float,
  amplitudeFactor: Float,
  phase: Float,
  thumbWidth: Float,
  thumbHeight: Float,
  activeColor: Color,
  inactiveColor: Color,
) {
  val inset = 0f
  val strokeWidth = 5.dp.toPx()
  val gap = 5.dp.toPx()
  val centerY = size.height / 2
  val end = size.width - inset
  val thumbX = inset + (end - inset) * fraction
  val amplitude = 1.75.dp.toPx() * amplitudeFactor
  val wavelength = 44.dp.toPx()
  val step = 1.5.dp.toPx()

  val activeEnd = thumbX - thumbWidth / 2 - gap
  if (activeEnd > inset) {
    path.reset()
    var x = inset
    path.moveTo(x, centerY + amplitude * sin(phase))
    while (x < activeEnd) {
      x = min(x + step, activeEnd)
      val angle = (x - inset) / wavelength * 2F * PI.toFloat() + phase
      path.lineTo(x, centerY + amplitude * sin(angle))
    }
    drawPath(
      path = path,
      color = activeColor,
      style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }

  val inactiveStart = thumbX + thumbWidth / 2 + gap
  if (inactiveStart < end) {
    drawLine(
      color = inactiveColor,
      start = Offset(inactiveStart, centerY),
      end = Offset(end, centerY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Round,
    )
    drawCircle(color = activeColor, radius = 1.5.dp.toPx(), center = Offset(end, centerY))
  }

  drawRoundRect(
    color = activeColor,
    topLeft = Offset(thumbX - thumbWidth / 2, centerY - thumbHeight / 2),
    size = Size(thumbWidth, thumbHeight),
    cornerRadius = CornerRadius(thumbWidth / 2),
  )
}
