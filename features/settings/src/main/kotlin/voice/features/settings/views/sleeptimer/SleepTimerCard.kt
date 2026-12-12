package voice.features.settings.views.sleeptimer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import voice.core.ui.VoiceTheme
import voice.features.settings.SettingsListener
import voice.features.settings.SettingsViewState
import voice.features.settings.views.SettingsDivider
import voice.features.settings.views.SettingsRow
import voice.features.settings.views.SettingsToggle
import voice.core.strings.R as StringsR

@Composable
internal fun SleepTimerCard(
  autoSleepTimer: SettingsViewState.AutoSleepTimerViewState,
  autoResetEnabled: Boolean,
  listener: SettingsListener,
) {
  Column {
    AutoSleepTimerRow(
      autoSleepTimer = autoSleepTimer.enabled,
      start = autoSleepTimer.startTime,
      end = autoSleepTimer.endTime,
      toggleAutoSleepTimer = listener::setAutoSleepTimer,
    )
    Row(
      modifier = Modifier.padding(start = 56.dp, end = 14.dp, bottom = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AutoSleepTimerSetting(
        modifier = Modifier.weight(1f),
        time = autoSleepTimer.startTime,
        label = stringResource(StringsR.string.auto_sleep_timer_start),
        enabled = autoSleepTimer.enabled,
        setAutoSleepTime = listener::setAutoSleepTimerStart,
      )
      AutoSleepTimerSetting(
        modifier = Modifier.weight(1f),
        time = autoSleepTimer.endTime,
        label = stringResource(StringsR.string.auto_sleep_timer_end),
        enabled = autoSleepTimer.enabled,
        setAutoSleepTime = listener::setAutoSleepTimerEnd,
      )
    }
    SettingsDivider()
    val minutes = autoSleepTimer.duration.inWholeMinutes.toInt()
    SettingsRow(
      modifier = Modifier
        .alpha(if (autoSleepTimer.enabled) 1f else 0.5f)
        .clickable(enabled = autoSleepTimer.enabled) { listener.onAutoSleepTimerDurationClick() },
      icon = Icons.Outlined.Timer,
      tint = Color(0xFF5551B8),
      title = stringResource(StringsR.string.auto_sleep_timer_duration_label),
      value = pluralStringResource(StringsR.plurals.minutes, minutes, minutes),
      showChevron = true,
    )
    SettingsDivider()
    SettingsToggle(
      icon = Icons.Outlined.Refresh,
      tint = Color(0xFF7667D7),
      title = stringResource(StringsR.string.pref_sleep_timer_auto_reset),
      checked = autoResetEnabled,
      onCheckedChange = listener::setSleepTimerAutoReset,
      infoLabel = stringResource(StringsR.string.pref_sleep_timer_info),
      onInfo = listener::onSleepTimerAutoResetInfoClick,
    )
  }
}

@Composable
@Preview
private fun SleepTimerCardPreview() {
  VoiceTheme {
    SleepTimerCard(
      autoSleepTimer = SettingsViewState.AutoSleepTimerViewState.preview(),
      autoResetEnabled = true,
      listener = SettingsListener.noop(),
    )
  }
}
