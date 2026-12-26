package voice.features.playbackScreen.view

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import voice.core.data.PlaybackToolbarAction
import voice.core.ui.GlassAlertDialog
import voice.core.ui.GlassSwitch
import voice.core.strings.R as StringsR

/** Picks which [PlaybackToolbarAction]s are pinned as icons on the now-playing app bar. */
@Composable
internal fun PlaybackToolbarDialog(
  pinnedActions: Set<PlaybackToolbarAction>,
  onActionToggle: (PlaybackToolbarAction, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  GlassAlertDialog(
    scrollable = false,
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(StringsR.string.playback_toolbar_customize)) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(
          text = pluralStringResource(
            StringsR.plurals.playback_toolbar_description,
            PlaybackToolbarAction.MAX_PINNED,
            PlaybackToolbarAction.MAX_PINNED,
          ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 8.dp),
        )
        val atCapacity = pinnedActions.size >= PlaybackToolbarAction.MAX_PINNED
        PlaybackToolbarAction.entries.forEach { action ->
          val checked = action in pinnedActions
          val enabled = checked || !atCapacity
          val press = remember { MutableInteractionSource() }
          Row(
            Modifier
              .fillMaxWidth().heightIn(min = 50.dp)
              .toggleable(
                value = checked,
                interactionSource = press,
                indication = LocalIndication.current,
                enabled = enabled,
                onValueChange = { onActionToggle(action, it) },
                role = Role.Switch,
              ),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = action.icon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Text(
              modifier = Modifier.weight(1f).padding(end = 8.dp),
              text = stringResource(action.labelRes),
              color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassSwitch(checked = checked, onCheckedChange = null, enabled = enabled, interactionSource = press)
          }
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
