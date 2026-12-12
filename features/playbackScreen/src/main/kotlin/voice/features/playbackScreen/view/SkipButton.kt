// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R

@Composable
internal fun SkipButton(
  forward: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  IconButton(
    modifier = modifier.aspectRatio(1f, matchHeightConstraintsFirst = true),
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
      onClick()
    },
  ) {
    Icon(
      modifier = Modifier.size(32.dp).graphicsLayer { scaleX = if (forward) -1f else 1f },
      imageVector = Icons.Rounded.Replay,
      contentDescription = stringResource(if (forward) R.string.fast_forward else R.string.rewind),
    )
  }
}
