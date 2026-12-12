package voice.features.settings.views.sleeptimer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import voice.core.ui.libraryAccent
import voice.features.settings.views.TimePickerDialog

@Composable
internal fun AutoSleepTimerSetting(
  time: LocalTime,
  label: String,
  enabled: Boolean,
  setAutoSleepTime: (LocalTime) -> Unit,
  modifier: Modifier = Modifier,
) {
  var shouldShowTimePicker by remember { mutableStateOf(false) }
  TextButton(
    modifier = modifier,
    shape = RoundedCornerShape(15.dp),
    colors = ButtonDefaults.textButtonColors(
      containerColor = libraryAccent().copy(alpha = .08f),
      contentColor = libraryAccent(),
      disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .06f),
    ),
    enabled = enabled,
    onClick = {
      shouldShowTimePicker = true
    },
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
      Text(rememberLocalTimeFormatter().format(time), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
    }
  }
  if (shouldShowTimePicker) {
    TimePickerDialog(
      initialHour = time.hour,
      initialMinute = time.minute,
      onConfirm = { timePickerState ->
        setAutoSleepTime(LocalTime.of(timePickerState.hour, timePickerState.minute))
        shouldShowTimePicker = false
      },
      onDismiss = {
        shouldShowTimePicker = false
      },
    )
  }
}
