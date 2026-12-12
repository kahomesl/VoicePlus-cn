package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR

@Composable
internal fun SeekTimeRow(
  seekTimeInSeconds: Int,
  openSeekTimeDialog: () -> Unit,
) {
  SettingsRow(
    icon = Icons.Outlined.Timelapse,
    tint = Color(0xFF2389F5),
    title = stringResource(StringsR.string.pref_seek_time),
    value = pluralStringResource(StringsR.plurals.seconds, seekTimeInSeconds, seekTimeInSeconds),
    modifier = Modifier.clickable(onClick = openSeekTimeDialog),
    showChevron = true,
  )
}

@Composable
internal fun SeekAmountDialog(
  currentSeconds: Int,
  onSecondsConfirm: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  TimeSettingDialog(
    title = stringResource(StringsR.string.pref_seek_time),
    currentSeconds = currentSeconds,
    minSeconds = 3,
    maxSeconds = 60,
    textPluralRes = StringsR.plurals.seconds,
    onSecondsConfirm = onSecondsConfirm,
    onDismiss = onDismiss,
  )
}
