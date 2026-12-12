package voice.features.settings.views

import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import voice.core.ui.GlassAlertDialog
import voice.core.ui.libraryAccent
import kotlin.math.roundToInt
import voice.core.strings.R as StringsR

@Composable
fun TimeSettingDialog(
  title: String,
  currentSeconds: Int,
  @PluralsRes textPluralRes: Int,
  minSeconds: Int,
  maxSeconds: Int,
  onSecondsConfirm: (Int) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var sliderValue by remember { mutableFloatStateOf(currentSeconds.toFloat()) }
  GlassAlertDialog(
    onDismissRequest = onDismiss,
    modifier = modifier,
    title = {
      Text(text = title)
    },
    text = {
      val accent = libraryAccent()
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          LocalResources.current.getQuantityString(
            textPluralRes,
            sliderValue.roundToInt(),
            sliderValue.roundToInt(),
          ),
          color = accent,
          style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
        )
        Slider(
          valueRange = minSeconds.toFloat()..maxSeconds.toFloat(),
          value = sliderValue,
          modifier = Modifier.semantics { contentDescription = title },
          onValueChange = { sliderValue = it },
          thumb = {
            Box(Modifier.size(22.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape))
          },
          track = {
            val progress = ((sliderValue - minSeconds) / (maxSeconds - minSeconds)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(5.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .12f), CircleShape)) {
              Box(Modifier.fillMaxWidth(progress).height(5.dp).background(accent, CircleShape))
            }
          },
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onSecondsConfirm(sliderValue.roundToInt())
          onDismiss()
        },
      ) {
        Text(stringResource(StringsR.string.dialog_confirm))
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          onDismiss()
        },
      ) {
        Text(stringResource(StringsR.string.dialog_cancel))
      }
    },
  )
}
