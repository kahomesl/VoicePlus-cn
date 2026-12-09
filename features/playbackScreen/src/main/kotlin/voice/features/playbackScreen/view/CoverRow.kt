package voice.features.playbackScreen.view

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.strings.R
import voice.core.ui.ImmutableFile
import voice.core.ui.PosterAspectRatio
import voice.core.ui.formatTime
import voice.features.playbackScreen.BookPlayViewState
import voice.features.playbackScreen.CaptionCue
import voice.features.playbackScreen.captionAt
import voice.features.playbackScreen.loadLocalCaptions

@Composable
internal fun CoverRow(
  bookId: BookId,
  sharedTransitionScope: SharedTransitionScope?,
  cover: ImmutableFile?,
  bookJacket: Boolean,
  glow: Boolean,
  accent: Color,
  playing: Boolean,
  sleepTimerState: BookPlayViewState.SleepTimerViewState,
  audioFile: ChapterId?,
  filePositionMs: Long,
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val frame = Modifier.weight(1f).fillMaxWidth()
    Box(frame.wrapContentSize().aspectRatio(if (bookJacket) PosterAspectRatio else 1f, matchHeightConstraintsFirst = true)) {
      Cover(
        bookId = bookId,
        sharedTransitionScope = sharedTransitionScope,
        onDoubleClick = onPlayClick,
        cover = cover,
        bookJacket = bookJacket,
        playing = playing,
        glow = glow,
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
              .padding(horizontal = 20.dp, vertical = 16.dp),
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
    PlaybackCaption(audioFile, filePositionMs)
  }
}

@Composable
private fun PlaybackCaption(audioFile: ChapterId?, positionMs: Long) {
  val context = LocalContext.current.applicationContext
  var cues by remember(audioFile) { mutableStateOf(emptyList<CaptionCue>()) }
  LaunchedEffect(context, audioFile) {
    if (audioFile != null) cues = loadLocalCaptions(context, audioFile)
  }
  val caption = cues.captionAt(positionMs) ?: return
  key(caption) {
    Text(
      text = caption,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
        .heightIn(max = 108.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 10.dp),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
  }
}
