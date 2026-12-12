package voice.features.playbackScreen

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import java.text.DecimalFormat
import voice.core.ui.GlassAlertDialog
import voice.features.playbackScreen.view.PlayerSlider
import voice.core.strings.R as StringsR

@Composable
internal fun SpeedDialog(
  dialogState: BookPlayDialogViewState.SpeedDialog,
  viewModel: BookPlayViewModel,
) {
  val speedFormatter = remember { DecimalFormat("0.00×") }

  GlassAlertDialog(
    onDismissRequest = { viewModel.dismissDialog() },
    confirmButton = {
      TextButton(onClick = { viewModel.dismissDialog() }) { Text(stringResource(StringsR.string.close)) }
    },
    title = {
      Text(stringResource(id = StringsR.string.playback_speed))
    },
    text = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val label = stringResource(StringsR.string.playback_speed)
        Text(
          speedFormatter.format(dialogState.speed),
          style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        val valueRange = 0.5F..dialogState.maxSpeed
        val rangeSize = valueRange.endInclusive - valueRange.start
        val stepSize = 0.05
        val steps = (rangeSize / stepSize).toInt() - 1
        PlayerSlider(
          modifier = Modifier.semantics { contentDescription = label },
          steps = steps,
          valueRange = valueRange,
          value = dialogState.speed,
          onValueChange = {
            viewModel.onPlaybackSpeedChanged(it)
          },
        )
      }
    },
  )
}
