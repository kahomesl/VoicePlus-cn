package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import voice.core.data.MediaButtonClickAction
import voice.core.ui.GlassAlertDialog
import voice.core.strings.R as StringsR

@Composable
internal fun MediaButtonActionRow(
  title: String,
  currentAction: MediaButtonClickAction,
  onClick: () -> Unit,
) {
  SettingsRow(
    icon = Icons.Outlined.TouchApp,
    tint = Color(0xFF00A390),
    title = title,
    value = stringResource(currentAction.toLabelRes()),
    modifier = Modifier.clickable(onClick = onClick),
    showChevron = true,
  )
}

@Composable
internal fun MediaButtonActionDialog(
  title: String,
  currentAction: MediaButtonClickAction,
  onActionConfirm: (MediaButtonClickAction) -> Unit,
  onDismiss: () -> Unit,
) {
  GlassAlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title) },
    text = {
      Column(Modifier.selectableGroup()) {
        MediaButtonClickAction.entries.forEach { action ->
          SettingsChoice(
            label = stringResource(action.toLabelRes()),
            selected = action == currentAction,
            onClick = { onActionConfirm(action) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.close))
      }
    },
  )
}

private fun MediaButtonClickAction.toLabelRes(): Int = when (this) {
  MediaButtonClickAction.NONE -> StringsR.string.media_button_action_none
  MediaButtonClickAction.SKIP_FORWARD -> StringsR.string.media_button_action_skip_forward
  MediaButtonClickAction.SKIP_BACKWARD -> StringsR.string.media_button_action_skip_backward
  MediaButtonClickAction.SKIP_FORWARD_CHAPTER -> StringsR.string.media_button_action_skip_forward_chapter
  MediaButtonClickAction.SKIP_BACKWARD_CHAPTER -> StringsR.string.media_button_action_skip_backward_chapter
  MediaButtonClickAction.QUICK_BOOKMARK -> StringsR.string.media_button_action_quick_bookmark
}
