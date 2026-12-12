// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import voice.core.strings.R
import voice.core.ui.formatTime
import voice.features.playbackScreen.atSpeed
import kotlin.math.abs
import kotlin.time.Duration

@Composable
internal fun SliderRow(
  duration: Duration,
  playedTime: Duration,
  playbackSpeed: Float,
  onSeek: (Duration) -> Unit,
  showRemaining: Boolean,
  onTimeClick: () -> Unit,
) {
  Column(Modifier.fillMaxWidth()) {
    var localValue by remember { mutableFloatStateOf(0F) }
    var dragging by remember { mutableStateOf(false) }
    // The reported position lags a seek (it is persisted asynchronously), so after release we keep
    // showing the value the user chose until the report catches up — otherwise the thumb snaps back
    // to the stale pre-drag position for a beat and then leaps forward, which reads as jitter.
    var heldAfterSeek by remember { mutableStateOf<Float?>(null) }

    val liveFraction = if (duration > Duration.ZERO) (playedTime / duration).toFloat().coerceIn(0F, 1F) else 0f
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
    PlayerSlider(
      modifier = Modifier.fillMaxWidth(),
      value = displayedFraction,
      accent = MaterialTheme.colorScheme.primary,
      timeline = true,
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
    val timeStyle = MaterialTheme.typography.labelMedium.copy(
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      fontFeatureSettings = "tnum",
    )
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(formatTime(timeMs = elapsedMs, durationMs = listeningMs), style = timeStyle)
      Text(
        text = if (showRemaining) {
          "−" + formatTime(timeMs = listeningMs - elapsedMs + 999, durationMs = listeningMs)
        } else {
          formatTime(timeMs = listeningMs, durationMs = listeningMs)
        },
        modifier = Modifier.clip(MaterialTheme.shapes.small)
          .clickable(onClickLabel = stringResource(R.string.chapter_time_toggle), role = Role.Button, onClick = onTimeClick)
          .padding(horizontal = 4.dp, vertical = 4.dp),
        style = timeStyle,
      )
    }
  }
}

// How close (in playback time) the reported position must get to the seek target before the
// slider trusts it again. Position persists at 1s granularity; 2.5s absorbs one write cycle
// plus the auto-rewind-free seek landing slightly off the exact target.
private const val CATCH_UP_TOLERANCE_MS = 2_500L

private const val HOLD_TIMEOUT_MS = 2_000L

/** Keep Slider's focus, accessibility range, discrete steps and touch target while drawing a slim track. */
@Composable
internal fun PlayerSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  enabled: Boolean = true,
  accent: Color = MaterialTheme.colorScheme.primary,
  timeline: Boolean = false,
  onValueChangeFinished: (() -> Unit)? = null,
) {
  val interactions = remember { MutableInteractionSource() }
  val dragging by interactions.collectIsDraggedAsState()
  val pressed by interactions.collectIsPressedAsState()
  val active = (dragging || pressed) && enabled
  val thumbSize by animateDpAsState(
    when {
      active -> 23.dp
      timeline -> 6.dp
      else -> 18.dp
    },
    label = "sliderThumb",
  )
  val thickness by animateDpAsState(
    when {
      active && timeline -> 11.dp
      active -> 7.dp
      timeline -> 6.dp
      else -> 5.dp
    },
    label = "sliderTrack",
  )
  val trackColor = MaterialTheme.colorScheme.onSurface
  val range = valueRange.endInclusive - valueRange.start
  val start = ((0f - valueRange.start) / range).coerceIn(0f, 1f)
  val end = ((value - valueRange.start) / range).coerceIn(0f, 1f)
  Slider(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    steps = steps,
    valueRange = valueRange,
    onValueChangeFinished = onValueChangeFinished,
    interactionSource = interactions,
    thumb = {
      // The fixed outer size keeps the thumb under the finger while it expands.
      Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Box(
          Modifier.size(if (enabled) thumbSize else 11.dp)
            .shadow(if (enabled && (!timeline || active)) 3.dp else 0.dp, CircleShape)
            .background(
              when {
                !enabled -> trackColor.copy(alpha = .5f)
                timeline && !active -> accent
                else -> Color.White
              },
              CircleShape,
            ),
        )
      }
    },
    track = {
      Canvas(Modifier.fillMaxWidth().height(thickness)) {
        val y = center.y
        drawLine(trackColor.copy(alpha = 0.15f), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
        if (start != end) {
          val rtl = layoutDirection == LayoutDirection.Rtl
          drawLine(
            if (enabled) accent else trackColor.copy(alpha = 0.36f),
            Offset(size.width * (if (rtl) 1f - start else start), y),
            Offset(size.width * (if (rtl) 1f - end else end), y),
            size.height,
            StrokeCap.Round,
          )
        }
      }
    },
  )
}
