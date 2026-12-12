package voice.features.playbackScreen.view

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import voice.core.data.BookId
import voice.core.data.PlaybackToolbarAction
import voice.core.ui.VoiceTheme
import voice.core.ui.generatedCoverColor
import voice.core.ui.glassSource
import voice.core.ui.rememberCoverColor
import voice.core.ui.rememberGlassBackdrop
import voice.features.playbackScreen.BookPlayViewState

internal val LocalPlayerBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
internal fun BookPlayView(
  bookId: BookId,
  sharedTransitionScope: SharedTransitionScope?,
  viewState: BookPlayViewState,
  useLandscapeLayout: Boolean,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onSeek: (Duration) -> Unit,
  onSleepTimerClick: () -> Unit,
  onBookmarkClick: () -> Unit,
  onBookmarkLongClick: () -> Unit,
  onSpeedChangeClick: () -> Unit,
  onSkipSilenceClick: () -> Unit,
  onVolumeBoostClick: () -> Unit,
  onListeningLogClick: () -> Unit,
  onCharacterListClick: () -> Unit,
  onUpNextClick: () -> Unit,
  onAboutBookClick: () -> Unit,
  onCustomizeToolbarClick: () -> Unit,
  onSkipToNext: () -> Unit,
  onSkipToPrevious: () -> Unit,
  onCloseClick: () -> Unit,
  onCurrentChapterClick: () -> Unit,
  onChapterTimeClick: () -> Unit,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onEditChapterNamesClick: (() -> Unit)? = null,
) {
  val (pinnedActions, overflowActions) = partitionToolbarActions(
    pinnedActions = viewState.toolbarActions,
    chapterFixAvailable = onEditChapterNamesClick != null,
  )
  val onActionClick: (PlaybackToolbarAction) -> Unit = { action ->
    when (action) {
      PlaybackToolbarAction.BOOKMARKS -> onBookmarkClick()
      PlaybackToolbarAction.CHARACTER_LIST -> onCharacterListClick()
      PlaybackToolbarAction.PLAYBACK_SPEED -> onSpeedChangeClick()
      PlaybackToolbarAction.CHAPTER_FIX -> onEditChapterNamesClick?.invoke()
      PlaybackToolbarAction.LISTENING_LOG -> onListeningLogClick()
      PlaybackToolbarAction.UP_NEXT -> onUpNextClick()
      PlaybackToolbarAction.ABOUT_BOOK -> onAboutBookClick()
    }
  }
  val colors = MaterialTheme.colorScheme
  val seed = when {
    !viewState.coverGlow -> null
    viewState.cover == null -> generatedCoverColor(viewState.title)
    else -> rememberCoverColor(viewState.cover)?.takeIf { it.alpha > 0f }
  }
  val scheme = remember(colors, seed) {
    if (seed == null) colors else {
      val dark = colors.surface.luminance() < 0.5f
      val primary = lerp(seed, if (dark) Color.White else Color.Black, if (dark) 0.55f else 0.36f)
      colors.copy(
        primary = primary,
        onPrimary = if (primary.luminance() > 0.179f) Color.Black else Color.White,
        primaryContainer = lerp(colors.surface, seed, if (dark) .51f else .37f),
        onPrimaryContainer = colors.onSurface,
        secondaryContainer = lerp(colors.surface, seed, if (dark) .24f else .16f),
        tertiaryContainer = lerp(colors.surface, primary, if (dark) .28f else .18f),
        onSecondaryContainer = colors.onSurface,
      )
    }
  }
  val clock = rememberAnimationClock(viewState.playing)
  val backdrop = rememberGlassBackdrop()
  MaterialTheme(colorScheme = scheme) {
    CompositionLocalProvider(LocalPlayerBackdrop provides backdrop) {
      Box {
        AuroraBackground(
          clock = { clock.value },
          showStars = viewState.sleepTimerState is BookPlayViewState.SleepTimerViewState.Enabled,
          modifier = Modifier.matchParentSize().glassSource(backdrop),
        )
        Scaffold(
          containerColor = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          topBar = {
            BookPlayAppBar(onCloseClick, viewState.showPreviousNextButtons, onCurrentChapterClick) {
              OverflowMenu(
                skipSilence = viewState.skipSilence,
                onSkipSilenceClick = onSkipSilenceClick,
                onVolumeBoostClick = onVolumeBoostClick,
                overflowActions = overflowActions,
                onActionClick = onActionClick,
                onQuickBookmarkClick = onBookmarkLongClick.takeIf { PlaybackToolbarAction.BOOKMARKS in overflowActions },
                onCustomizeToolbarClick = onCustomizeToolbarClick,
              )
            }
          },
        ) { padding ->
          BookPlayContent(
            accent = seed ?: colors.primary,
            bookId = bookId,
            sharedTransitionScope = sharedTransitionScope,
            contentPadding = padding,
            viewState = viewState,
            onPlayClick = onPlayClick,
            onRewindClick = onRewindClick,
            onFastForwardClick = onFastForwardClick,
            onSeek = onSeek,
            onSkipToNext = onSkipToNext,
            onSkipToPrevious = onSkipToPrevious,
            onCurrentChapterClick = onCurrentChapterClick,
            onChapterTimeClick = onChapterTimeClick,
            useLandscapeLayout = useLandscapeLayout,
          ) {
            PlaybackShortcuts(viewState, pinnedActions, onActionClick, onSleepTimerClick, onBookmarkLongClick, onVolumeBoostClick)
          }
        }
      }
    }
  }
}

@Composable
@Preview
private fun BookPlayPreview(
  @PreviewParameter(BookPlayViewStatePreviewProvider::class)
  viewState: BookPlayViewState,
) {
  VoiceTheme {
    BookPlayView(
      bookId = BookId("preview"),
      sharedTransitionScope = null,
      viewState = viewState,
      onPlayClick = {},
      onRewindClick = {},
      onFastForwardClick = {},
      onSeek = {},
      onSleepTimerClick = {},
      onBookmarkClick = {},
      onBookmarkLongClick = {},
      onSpeedChangeClick = {},
      onSkipSilenceClick = {},
      onVolumeBoostClick = {},
      onListeningLogClick = {},
      onCharacterListClick = {},
      onUpNextClick = {},
      onAboutBookClick = {},
      onCustomizeToolbarClick = {},
      onSkipToNext = {},
      onSkipToPrevious = {},
      onCloseClick = {},
      onCurrentChapterClick = {},
      onChapterTimeClick = {},
      useLandscapeLayout = false,
    )
  }
}

private class BookPlayViewStatePreviewProvider : PreviewParameterProvider<BookPlayViewState> {
  override val values = sequence {
    val initial = BookPlayViewState(
      chapterName = "My Chapter",
      showPreviousNextButtons = false,
      cover = null,
      bookJacket = false,
      coverGlow = true,
      chapterCountdown = false,
      duration = 10.minutes,
      playedTime = 3.minutes,
      playbackSpeed = 1F,
      bookProgress = 0.42F,
      bookTimeLeft = 109.minutes,
      playing = true,
      skipSilence = true,
      sleepTimerState = BookPlayViewState.SleepTimerViewState.Disabled,
      title = "Das Ende der Welt",
      characterCount = 0,
      editChapterNamesVisible = false,
      toolbarActions = PlaybackToolbarAction.DEFAULT,
      ratePrompt = false,
    )
    yield(initial)
    yield(
      initial.copy(
        showPreviousNextButtons = !initial.showPreviousNextButtons,
        playing = !initial.playing,
        skipSilence = !initial.skipSilence,
      ),
    )
    yield(initial.copy(chapterName = null))
  }
}
