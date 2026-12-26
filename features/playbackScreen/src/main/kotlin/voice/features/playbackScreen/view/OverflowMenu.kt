package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.data.PlaybackToolbarAction
import voice.core.ui.GlassSwitch
import voice.core.strings.R as StringsR

@Composable
internal fun OverflowMenu(
  skipSilence: Boolean,
  onSkipSilenceClick: () -> Unit,
  onVolumeBoostClick: () -> Unit,
  overflowActions: List<PlaybackToolbarAction>,
  onActionClick: (PlaybackToolbarAction) -> Unit,
  onQuickBookmarkClick: (() -> Unit)?,
  onCustomizeToolbarClick: () -> Unit,
  onCaptionClick: () -> Unit,
) {
  Box {
    var expanded by remember { mutableStateOf(false) }
    IconButton(
      onClick = {
        expanded = !expanded
      },
    ) {
      Icon(
        imageVector = Icons.Rounded.MoreHoriz,
        contentDescription = stringResource(id = StringsR.string.more),
      )
    }
    DropdownMenu(
      expanded = expanded,
      shape = RoundedCornerShape(24.dp),
      containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
      tonalElevation = 0.dp,
      onDismissRequest = { expanded = false },
    ) {
      DropdownMenuItem(
        onClick = {
          expanded = false
          onSkipSilenceClick()
        },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.GraphicEq, contentDescription = null)
        },
        text = {
          Text(text = stringResource(id = StringsR.string.skip_silence))
        },
        trailingIcon = {
          GlassSwitch(
            checked = skipSilence,
            onCheckedChange = {
              expanded = false
              onSkipSilenceClick()
            },
          )
        },
      )
      DropdownMenuItem(
        onClick = {
          expanded = false
          onVolumeBoostClick()
        },
        leadingIcon = {
          Icon(imageVector = Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null)
        },
        text = {
          Text(text = stringResource(id = StringsR.string.sound_effects))
        },
      )
      DropdownMenuItem(
        onClick = {
          expanded = false
          onCaptionClick()
        },
        leadingIcon = { Icon(Icons.Outlined.Subtitles, contentDescription = null) },
        text = { Text(stringResource(StringsR.string.caption_reader)) },
      )
      overflowActions.forEach { action ->
        DropdownMenuItem(
          onClick = {
            expanded = false
            onActionClick(action)
          },
          leadingIcon = {
            Icon(imageVector = action.icon, contentDescription = null)
          },
          text = {
            Text(text = stringResource(id = action.labelRes))
          },
        )
      }
      onQuickBookmarkClick?.let { onClick ->
        DropdownMenuItem(
          onClick = {
            expanded = false
            onClick()
          },
          leadingIcon = {
            Icon(imageVector = Icons.Outlined.BookmarkAdd, contentDescription = null)
          },
          text = {
            Text(text = stringResource(id = StringsR.string.bookmark_type_quick))
          },
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
      DropdownMenuItem(
        onClick = {
          expanded = false
          onCustomizeToolbarClick()
        },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.Tune, contentDescription = null)
        },
        text = {
          Text(text = stringResource(id = StringsR.string.playback_toolbar_customize))
        },
      )
    }
  }
}
