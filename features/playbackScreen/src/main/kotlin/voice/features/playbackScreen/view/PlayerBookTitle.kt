// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.formatTime
import voice.features.playbackScreen.BookPlayViewState
import voice.features.playbackScreen.atSpeed

@Composable
internal fun PlayerBookTitle(viewState: BookPlayViewState) {
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth()) {
    MarqueeText(viewState.title, MaterialTheme.typography.headlineSmall, bleed = 12.dp)
    viewState.author?.let { MarqueeText(it, MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant) }
    if (viewState.showPreviousNextButtons) {
      LinearProgressIndicator(
        progress = { viewState.bookProgress },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        drawStopIndicator = {},
      )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(stringResource(R.string.book_progress_completed, (viewState.bookProgress * 100).toInt()), style = MaterialTheme.typography.labelMedium)
      Text(stringResource(R.string.book_time_left, formatTime(viewState.bookTimeLeft.atSpeed(viewState.playbackSpeed).inWholeMilliseconds)),
        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
  }
}
