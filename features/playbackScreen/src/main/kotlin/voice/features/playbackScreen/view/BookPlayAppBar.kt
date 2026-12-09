// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BedtimeOff
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.data.PlaybackToolbarAction
import voice.core.strings.R
import voice.core.ui.glassSurface
import voice.features.playbackScreen.BookPlayViewState

@Composable
internal fun BookPlayAppBar(
  onClose: () -> Unit,
  showChapters: Boolean,
  onChapters: () -> Unit,
  more: @Composable () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth()
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
      .padding(horizontal = 12.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CloseIcon(onClose)
    Spacer(Modifier.weight(1f))
    if (showChapters) {
      IconButton(onClick = onChapters) {
        Icon(Icons.AutoMirrored.Outlined.List, stringResource(R.string.chapter_editor_chapters))
      }
    }
    more()
  }
}

@Composable
internal fun PlaybackShortcuts(
  viewState: BookPlayViewState,
  pinnedActions: List<PlaybackToolbarAction>,
  onActionClick: (PlaybackToolbarAction) -> Unit,
  onSleepTimerClick: () -> Unit,
  onBookmarkLongClick: () -> Unit,
  onVolumeBoostClick: () -> Unit,
) {
  Box(Modifier.glassSurface(CircleShape, LocalPlayerBackdrop.current)) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onSleepTimerClick) {
        Icon(
          imageVector = if (viewState.sleepTimerState is BookPlayViewState.SleepTimerViewState.Disabled) {
            Icons.Outlined.Bedtime
          } else {
            Icons.Outlined.BedtimeOff
          },
          contentDescription = stringResource(id = R.string.action_sleep),
        )
      }
      pinnedActions.forEach { action ->
        when (action) {
          PlaybackToolbarAction.BOOKMARKS -> {
            // Not an IconButton: long-press adds a quick bookmark without leaving the screen.
            Box(
              modifier = Modifier
                .size(48.dp)
                .combinedClickable(
                  onClick = { onActionClick(action) },
                  onLongClick = onBookmarkLongClick,
                  indication = ripple(bounded = false, radius = 20.dp),
                  interactionSource = remember { MutableInteractionSource() },
                ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = action.icon,
                contentDescription = stringResource(id = action.labelRes),
              )
            }
          }
          PlaybackToolbarAction.CHARACTER_LIST -> {
            IconButton(onClick = { onActionClick(action) }) {
              BadgedBox(
                badge = {
                  if (viewState.characterCount > 0) {
                    Badge()
                  }
                },
              ) {
                Icon(
                  imageVector = action.icon,
                  contentDescription = stringResource(id = action.labelRes),
                )
              }
            }
          }
          else -> {
            IconButton(onClick = { onActionClick(action) }) {
              Icon(
                imageVector = action.icon,
                contentDescription = stringResource(id = action.labelRes),
              )
            }
          }
        }
      }
      IconButton(onClick = onVolumeBoostClick) {
        Icon(Icons.Outlined.GraphicEq, stringResource(R.string.sound_effects))
      }
    }
  }
}
