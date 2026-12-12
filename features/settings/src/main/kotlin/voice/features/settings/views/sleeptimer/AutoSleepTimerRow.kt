package voice.features.settings.views.sleeptimer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import java.time.LocalTime
import voice.core.ui.VoiceTheme
import voice.features.settings.views.SettingsToggle
import voice.core.strings.R as StringsR

@Composable
internal fun AutoSleepTimerRow(
  autoSleepTimer: Boolean,
  start: LocalTime,
  end: LocalTime,
  toggleAutoSleepTimer: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val localTimeFormatter = rememberLocalTimeFormatter()
  SettingsToggle(
    modifier = modifier,
    icon = Icons.Outlined.Bedtime,
    tint = Color(0xFF6054DA),
    title = stringResource(StringsR.string.auto_sleep_timer_title),
    summary = stringResource(
      StringsR.string.auto_sleep_timer_subtitle,
      localTimeFormatter.format(start),
      localTimeFormatter.format(end),
    ),
    checked = autoSleepTimer,
    onCheckedChange = toggleAutoSleepTimer,
  )
}

@Composable
@Preview
private fun AutoSleepTimerRowPreview() {
  VoiceTheme {
    AutoSleepTimerRow(
      autoSleepTimer = true,
      start = LocalTime.of(22, 0),
      end = LocalTime.of(6, 0),
      toggleAutoSleepTimer = {},
    )
  }
}
