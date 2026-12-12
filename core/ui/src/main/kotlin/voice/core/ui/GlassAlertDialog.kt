package voice.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Keep actions on screen when the keyboard opens. Lazy content owns its own scrolling. */
@Composable
fun GlassAlertDialog(
  onDismissRequest: () -> Unit,
  confirmButton: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  dismissButton: (@Composable () -> Unit)? = null,
  icon: (@Composable () -> Unit)? = null,
  title: (@Composable () -> Unit)? = null,
  text: (@Composable () -> Unit)? = null,
  scrollable: Boolean = true,
) {
  Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(
      modifier = modifier.padding(14.dp).widthIn(max = 420.dp).fillMaxWidth(),
      shape = RoundedCornerShape(30.dp),
      color = Color.Transparent,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
      Column(
        Modifier.libraryMist().padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        icon?.invoke()
        if (title != null) {
          ProvideTextStyle(
            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            title,
          )
        }
        if (text != null) {
          val scroll = if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
          Box(Modifier.weight(1f, fill = false).fillMaxWidth().then(scroll), contentAlignment = Alignment.TopCenter) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
          }
        }
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          dismissButton?.invoke()
          confirmButton()
        }
      }
    }
  }
}
