package voice.features.sleepTimer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import voice.core.ui.GlassSheet
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.strings.R as StringsR

@Composable
fun SleepTimerDialog(
  viewState: SleepTimerViewState,
  onDismiss: () -> Unit,
  onIncrementSleepTime: () -> Unit,
  onDecrementSleepTime: () -> Unit,
  onAcceptSleepTime: (Int) -> Unit,
  onAcceptSleepAtEndOfChapter: () -> Unit,
  onIncrementChapterCount: () -> Unit = {},
  onDecrementChapterCount: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  GlassSheet(
    modifier = modifier,
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val accent = libraryAccent()
      Text(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp).semantics { heading() },
        text = stringResource(id = StringsR.string.sleep_timer_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      listOf(5, 15, 30, 60).chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          pair.forEach { time ->
            Text(
              minutes(time),
              Modifier.weight(1f).libraryGlass(RoundedCornerShape(19.dp))
                .clickable(role = Role.Button) { onAcceptSleepTime(time) }
                .padding(vertical = 16.dp, horizontal = 8.dp),
              style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.SemiBold,
              color = accent,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
      Column(Modifier.libraryGlass(RoundedCornerShape(24.dp))) {
        TimerChoice(
          label = minutes(viewState.customSleepTime),
          onAccept = { onAcceptSleepTime(viewState.customSleepTime) },
          onIncrement = onIncrementSleepTime,
          onDecrement = onDecrementSleepTime,
        )
        HorizontalDivider(
          Modifier.padding(start = 16.dp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = .12f),
          thickness = .5.dp,
        )
        TimerChoice(
          label = chapters(viewState.chapterCount),
          summary = stringResource(id = StringsR.string.end_of_chapter_subtitle),
          onAccept = onAcceptSleepAtEndOfChapter,
          onIncrement = onIncrementChapterCount,
          onDecrement = onDecrementChapterCount,
        )
      }
      Spacer(modifier = Modifier.size(12.dp))
    }
  }
}

@Composable
private fun TimerChoice(
  label: String,
  onAccept: () -> Unit,
  onIncrement: () -> Unit,
  onDecrement: () -> Unit,
  summary: String? = null,
) {
  Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onAccept)
      .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).padding(end = 8.dp)) {
      Text(label, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
      if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(
      Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .06f)),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ContinuousPressIcon(
        onEmit = onDecrement,
        icon = Icons.Outlined.Remove,
        contentDescription = stringResource(id = StringsR.string.sleep_timer_button_decrement),
      )
      VerticalDivider(Modifier.height(20.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f))
      ContinuousPressIcon(
        onEmit = onIncrement,
        icon = Icons.Outlined.Add,
        contentDescription = stringResource(id = StringsR.string.sleep_timer_button_increment),
      )
    }
  }
}

@Composable
private fun ContinuousPressIcon(
  onEmit: () -> Unit,
  icon: ImageVector,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  var isPressed by remember { mutableStateOf(false) }

  LaunchedEffect(isPressed, onEmit) {
    if (isPressed) {
      delay(500)
      while (isPressed) {
        onEmit()
        delay(100)
      }
    }
  }
  val interactionSource = remember { MutableInteractionSource() }
  Icon(
    imageVector = icon,
    tint = libraryAccent(),
    contentDescription = contentDescription,
    modifier = modifier
      .size(48.dp)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = ripple(),
        onClick = onEmit,
        onLongClick = { isPressed = true },
      )
      .padding(12.dp),
  )
  LaunchedEffect(interactionSource) {
    interactionSource.interactions.collect { interaction ->
      if (interaction is PressInteraction.Release ||
        interaction is PressInteraction.Cancel
      ) {
        isPressed = false
      }
    }
  }
}

@Composable
@ReadOnlyComposable
private fun minutes(minutes: Int): String {
  return pluralStringResource(StringsR.plurals.minutes, minutes, minutes)
}

@Composable
@ReadOnlyComposable
private fun chapters(count: Int): String {
  return pluralStringResource(StringsR.plurals.end_of_chapter_count, count, count)
}
