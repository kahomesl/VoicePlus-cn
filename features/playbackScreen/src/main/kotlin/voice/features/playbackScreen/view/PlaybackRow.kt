// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun PlaybackRow(
  playing: Boolean,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  compact: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth().height(if (compact) 68.dp else 80.dp),
    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SkipButton(
      forward = false,
      onClick = onRewindClick,
      modifier = Modifier.fillMaxHeight(0.72F).testTag("rewind"),
    )
    FullscreenPlayButton(
      playing = playing,
      onClick = onPlayClick,
      modifier =
        Modifier
          .fillMaxHeight()
          .aspectRatio(1F, matchHeightConstraintsFirst = true),
    )
    SkipButton(
      forward = true,
      onClick = onFastForwardClick,
      modifier = Modifier.fillMaxHeight(0.72F).testTag("fast_forward"),
    )
  }
}
