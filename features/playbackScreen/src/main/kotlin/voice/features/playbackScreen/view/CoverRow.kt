package voice.features.playbackScreen.view

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.strings.R
import voice.core.ui.POSTER_ASPECT_RATIO
import voice.core.ui.formatTime
import voice.features.playbackScreen.BookPlayViewState

@Composable
internal fun CoverRow(
  bookId: BookId,
  captions: CaptionTrack?,
  onCaptionClick: () -> Unit,
  sharedTransitionScope: SharedTransitionScope?,
  state: BookPlayViewState,
  accent: Color,
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sleepTimerState = state.sleepTimerState
  BoxWithConstraints(modifier) {
    val captionHeight = (maxHeight * .34f).coerceIn(92.dp, 144.dp).coerceAtMost(maxHeight * .6f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      val frame = Modifier.weight(1f).fillMaxWidth()
      Box(frame.wrapContentSize().aspectRatio(if (state.bookJacket) POSTER_ASPECT_RATIO else 1f, matchHeightConstraintsFirst = true)) {
        Cover(
          bookId = bookId,
          sharedTransitionScope = sharedTransitionScope,
          onDoubleClick = onPlayClick,
          cover = state.cover,
          title = state.title,
          author = state.author,
          bookJacket = state.bookJacket,
          playing = state.playing,
          glow = state.coverGlow,
          accent = accent,
        )
        when (sleepTimerState) {
          BookPlayViewState.SleepTimerViewState.Disabled -> {
          }
          is BookPlayViewState.SleepTimerViewState.Enabled -> {
            Text(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .background(
                  color = Color(0x7E000000),
                  shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
              style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
              text = when (sleepTimerState) {
                is BookPlayViewState.SleepTimerViewState.Enabled.WithDuration -> formatTime(
                  timeMs = sleepTimerState.leftDuration.inWholeMilliseconds,
                )
                is BookPlayViewState.SleepTimerViewState.Enabled.WithEndOfChapter -> pluralStringResource(
                  R.plurals.end_of_chapter_count,
                  sleepTimerState.chaptersRemaining,
                  sleepTimerState.chaptersRemaining,
                )
              },
              color = Color.White,
            )
          }
        }
      }
      if (captions != null) {
        CaptionStrip(captions, state.filePositionMs, onCaptionClick, Modifier.fillMaxWidth().height(captionHeight))
      }
    }
  }
}
