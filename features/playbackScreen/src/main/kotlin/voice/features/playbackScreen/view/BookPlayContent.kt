// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.data.BookId
import voice.features.playbackScreen.BookPlayViewState
import kotlin.time.Duration

@Composable
internal fun BookPlayContent(
  accent: Color,
  backdrop: LayerBackdrop?,
  bookId: BookId,
  sharedTransitionScope: SharedTransitionScope?,
  contentPadding: PaddingValues,
  captions: CaptionTrack?,
  onCaptionClick: () -> Unit,
  viewState: BookPlayViewState,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onSeek: (Duration) -> Unit,
  onSkipToNext: () -> Unit,
  onSkipToPrevious: () -> Unit,
  onCurrentChapterClick: () -> Unit,
  onChapterTimeClick: () -> Unit,
  useLandscapeLayout: Boolean,
  toolbar: @Composable () -> Unit,
) {
  val cover: @Composable (Modifier) -> Unit = { modifier ->
    CoverRow(
      bookId = bookId,
      captions = captions,
      onCaptionClick = onCaptionClick,
      sharedTransitionScope = sharedTransitionScope,
      state = viewState,
      accent = accent,
      onPlayClick = onPlayClick,
      modifier = modifier,
    )
  }
  val controls: @Composable () -> Unit = {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      viewState.chapterName?.let { name ->
        ChapterRow(name, viewState.chapterNumber, viewState.chapterCount, onCurrentChapterClick)
      }
      // Changing file or embedded chapter cancels the pointer gesture and the post-seek hold.
      key(bookId, viewState.audioFile, viewState.markStartMs) {
        SliderRow(
          duration = viewState.duration,
          playedTime = viewState.playedTime,
          playbackSpeed = viewState.playbackSpeed,
          onSeek = onSeek,
          showRemaining = viewState.chapterCountdown,
          onTimeClick = onChapterTimeClick,
        )
      }
      PlaybackRow(
        playing = viewState.playing,
        backdrop = backdrop,
        onPlayClick = onPlayClick,
        onRewindClick = onRewindClick,
        onFastForwardClick = onFastForwardClick,
        showChapters = viewState.showPreviousNextButtons,
        onPrevious = onSkipToPrevious,
        onNext = onSkipToNext,
        compact = useLandscapeLayout,
      )
    }
    toolbar()
  }
  BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
    val availableHeight = maxHeight
    val gap = Arrangement.spacedBy(if (useLandscapeLayout || maxHeight < 650.dp) 6.dp else 10.dp, Alignment.CenterVertically)
    if (useLandscapeLayout) {
      Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
          cover(Modifier.height((availableHeight - 96.dp).coerceAtLeast(185.dp)).padding(bottom = 6.dp))
          PlayerBookTitle(viewState)
        }
        Column(
          Modifier.weight(1.3f).fillMaxHeight().verticalScroll(rememberScrollState()).heightIn(min = availableHeight)
            .padding(vertical = 4.dp),
          verticalArrangement = gap,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          controls()
        }
      }
    } else {
      // When space is tight, allow the whole page to scroll so the captions and every action remain reachable.
      val scroll = maxHeight < 555.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
      val column = Modifier.widthIn(max = 560.dp).fillMaxWidth()
      Column(
        (if (scroll) column.verticalScroll(rememberScrollState()) else column.fillMaxHeight())
          .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = gap,
      ) {
        cover(if (scroll) Modifier.height(300.dp) else Modifier.weight(1f))
        PlayerBookTitle(viewState)
        controls()
      }
    }
  }
}
