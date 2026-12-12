// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import voice.core.strings.R
import voice.core.ui.formatTime
import voice.features.playbackScreen.BookPlayViewState
import voice.features.playbackScreen.atSpeed

@Composable
internal fun PlayerBookTitle(viewState: BookPlayViewState) {
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth()) {
    MarqueeText(
      viewState.title,
      MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp),
      bleed = 12.dp,
    )
    viewState.author?.takeIf(String::isNotBlank)?.let {
      MarqueeText(it, MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
    val progressStyle = MaterialTheme.typography.labelMedium.copy(
      color = colors.onSurfaceVariant,
      fontFeatureSettings = "tnum",
    )
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(stringResource(R.string.book_progress_completed, (viewState.bookProgress * 100).toInt()), style = progressStyle)
      if (viewState.showPreviousNextButtons) {
        Box(
          Modifier.weight(1f).padding(horizontal = 12.dp).height(2.dp)
            .progressSemantics(viewState.bookProgress)
            .background(colors.onSurface.copy(alpha = 0.12f), CircleShape),
        ) {
          Box(Modifier.fillMaxWidth(viewState.bookProgress).height(2.dp).background(colors.primary, CircleShape))
        }
      }
      Text(
        stringResource(R.string.book_time_left, formatTime(viewState.bookTimeLeft.atSpeed(viewState.playbackSpeed).inWholeMilliseconds)),
        style = progressStyle,
      )
    }
  }
}
