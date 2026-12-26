// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.strings.R
import voice.core.ui.TransportIconButton

@Composable
internal fun PlaybackRow(
  playing: Boolean,
  backdrop: LayerBackdrop?,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  showChapters: Boolean,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  compact: Boolean,
) {
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val playSize = if (compact || maxWidth < 300.dp) 68.dp else 82.dp
    val secondary = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)
    val sideSize = ((maxWidth - playSize) / (if (showChapters) 4 else 2)).coerceIn(0.dp, 54.dp)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showChapters) {
        TransportIconButton(onClick = onPrevious, modifier = Modifier.size(sideSize).testTag("previous_chapter")) {
          Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.previous_track), Modifier.size(25.dp), tint = secondary)
        }
      }
      SkipButton(forward = false, onClick = onRewindClick, modifier = Modifier.size(sideSize).testTag("rewind"))
      FullscreenPlayButton(playing = playing, backdrop = backdrop, onClick = onPlayClick, size = playSize)
      SkipButton(forward = true, onClick = onFastForwardClick, modifier = Modifier.size(sideSize).testTag("fast_forward"))
      if (showChapters) {
        TransportIconButton(onClick = onNext, modifier = Modifier.size(sideSize)) {
          Icon(Icons.Rounded.SkipNext, stringResource(R.string.next_track), Modifier.size(25.dp), tint = secondary)
        }
      }
    }
  }
}
