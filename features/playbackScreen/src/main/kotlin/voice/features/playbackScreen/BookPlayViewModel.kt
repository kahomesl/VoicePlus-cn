package voice.features.playbackScreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.datastore.core.DataStore
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.common.RetainedViewModel
import voice.core.common.resolveChapterName
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.data.GridMode
import voice.core.data.ListeningEventType
import voice.core.data.PlaybackToolbarAction
import voice.core.data.byMarkKey
import voice.core.data.durationMs
import voice.core.data.isBooks
import voice.core.data.repo.BookCharacterRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.BookmarkRepo
import voice.core.data.repo.ChapterNameOverrideRepo
import voice.core.data.repo.LibraryOrganisationRepo
import voice.core.data.sleeptimer.SleepTimerPreference
import voice.core.data.store.ChapterCountdownStore
import voice.core.data.store.CoverGlowStore
import voice.core.data.store.GlobalVolumeGainStore
import voice.core.data.store.GridModeStore
import voice.core.data.store.PlaybackToolbarActionsStore
import voice.core.data.store.SleepTimerPreferenceStore
import voice.core.logging.api.Logger
import voice.core.playback.CurrentBookResolver
import voice.core.playback.PlayerController
import voice.core.playback.ScrubOrigin
import voice.core.playback.misc.Decibel
import voice.core.playback.misc.VolumeGain
import voice.core.playback.playstate.PlayStateManager
import voice.core.sleeptimer.SleepTimer
import voice.core.sleeptimer.SleepTimerMode
import voice.core.sleeptimer.SleepTimerMode.TimedWithDuration
import voice.core.sleeptimer.SleepTimerState
import voice.core.ui.AboutBookState
import voice.core.ui.ImmutableFile
import voice.core.ui.aboutBookState
import voice.core.ui.formatTime
import voice.features.playbackScreen.batteryOptimization.BatteryOptimization
import voice.features.sleepTimer.SleepTimerViewState
import voice.navigation.Destination
import voice.navigation.Navigator
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@AssistedInject
class BookPlayViewModel(
  private val bookRepository: BookRepository,
  private val currentBookResolver: CurrentBookResolver,
  private val player: PlayerController,
  private val sleepTimer: SleepTimer,
  private val playStateManager: PlayStateManager,
  private val navigator: Navigator,
  private val bookmarkRepository: BookmarkRepo,
  private val characterRepo: BookCharacterRepo,
  private val chapterNameOverrideRepo: ChapterNameOverrideRepo,
  private val organisation: LibraryOrganisationRepo,
  private val volumeGainFormatter: VolumeGainFormatter,
  private val batteryOptimization: BatteryOptimization,
  dispatcherProvider: DispatcherProvider,
  @SleepTimerPreferenceStore
  private val sleepTimerPreferenceStore: DataStore<SleepTimerPreference>,
  @PlaybackToolbarActionsStore
  private val toolbarActionsStore: DataStore<Set<PlaybackToolbarAction>>,
  @GlobalVolumeGainStore
  private val globalVolumeGainStore: DataStore<Float?>,
  @GridModeStore
  private val gridModeStore: DataStore<GridMode>,
  @CoverGlowStore
  private val coverGlowStore: DataStore<Boolean>,
  @ChapterCountdownStore
  private val chapterCountdownStore: DataStore<Boolean>,
  @Assisted
  private val bookId: BookId,
) : RetainedViewModel(MainScope(dispatcherProvider)) {

  private val _viewEffects = MutableSharedFlow<BookPlayViewEffect>(extraBufferCapacity = 1)
  internal val viewEffects: Flow<BookPlayViewEffect> get() = _viewEffects

  private val _dialogState = mutableStateOf<BookPlayDialogViewState?>(null)
  internal val dialogState: State<BookPlayDialogViewState?> get() = _dialogState

  @Composable
  fun viewState(): BookPlayViewState? {
    val persistedBook = remember(bookId) {
      bookRepository.flow(bookId).filterNotNull()
    }.collectAsState(initial = null).value ?: return null

    val livePlaybackState = remember(bookId) { player.livePlaybackStateFlow(bookId) }
      .collectAsState(null).value
    val managerPlayState by remember {
      playStateManager.flow
    }.collectAsState()

    // Only the playhead changes on a tick. Keep the immutable book and reuse its file offsets.
    val content = persistedBook.content
    val chapters = persistedBook.chapters
    val liveIndex = remember(content.chapters, livePlaybackState?.chapterId) {
      livePlaybackState?.chapterId?.let(content.chapters::indexOf) ?: -1
    }
    val live = livePlaybackState?.takeIf { it.bookId == bookId && liveIndex >= 0 }
    val chapterIndex = if (live == null) content.currentChapterIndex else liveIndex
    val chapter = chapters[chapterIndex]
    val filePosition = live?.positionMs ?: content.positionInChapter
    val fileStart = remember(chapters, chapterIndex) {
      chapters.subList(0, chapterIndex).sumOf { it.duration }
    }
    val position = fileStart + filePosition
    val isPlaying = live?.isPlaying ?: (managerPlayState == PlayStateManager.PlayState.Playing)

    val characterCount by remember { characterRepo.characterCount(bookId) }.collectAsState(initial = 0)
    // Held until the store answers so a customised toolbar never flashes the default set first.
    val toolbarActions = remember { toolbarActionsStore.data }.collectAsState(initial = null).value
      ?: return null
    // Held like the toolbar, so a Books-layout user never sees the square cover flash first.
    val gridMode = remember { gridModeStore.data }.collectAsState(initial = null).value ?: return null
    val coverGlow = remember { coverGlowStore.data }.collectAsState(initial = null).value ?: return null
    val chapterCountdown = remember { chapterCountdownStore.data }.collectAsState(initial = null).value ?: return null

    // Marks are sorted, contiguous and begin at zero. The file end belongs to the last mark.
    val found = chapter.chapterMarks.binarySearchBy(filePosition) { it.startMs }
    val markIndex = if (found >= 0) found else (-found - 2).coerceAtLeast(0)
    val currentMark = chapter.chapterMarks[markIndex]
    val relative = filePosition - currentMark.startMs
    val positionInCurrentMark = if (isPlaying) relative.coerceIn(0L, currentMark.durationMs) else relative

    val sleepTime = remember { sleepTimer.state }.collectAsState().value
    val chapterCounts = remember(chapters) { chapters.runningFold(0) { count, file -> count + file.chapterMarks.size } }
    val chapterCount = chapterCounts.last()
    val hasMoreThanOneChapter = chapterCount > 1

    val overrides by remember(persistedBook.content.id) {
      chapterNameOverrideRepo.overridesForBook(persistedBook.content.id)
    }.collectAsState(emptyList())
    val overrideMap = remember(overrides) { overrides.byMarkKey() }
    val chapterName = remember(chapter.id, currentMark, content.chapterNameOffset, overrideMap) {
      resolveChapterName(currentMark.name ?: "", content.chapterNameOffset, overrideMap[chapter.id.value to currentMark.startMs])
    }

    return BookPlayViewState(
      sleepTimerState = sleepTime.toViewState(),
      playing = isPlaying,
      title = content.name,
      author = content.author?.takeIf { it.isNotBlank() },
      chapterCount = chapterCount,
      chapterNumber = chapterCounts[chapterIndex] + markIndex + 1,
      showPreviousNextButtons = hasMoreThanOneChapter,
      chapterName = chapterName.takeIf { hasMoreThanOneChapter },
      duration = currentMark.durationMs.milliseconds,
      playedTime = positionInCurrentMark.milliseconds,
      audioFile = chapter.id,
      filePositionMs = filePosition,
      fileDurationMs = chapter.duration,
      markStartMs = currentMark.startMs,
      playbackSpeed = live?.playbackSpeed ?: content.playbackSpeed,
      bookProgress = (position.toFloat() / persistedBook.duration).coerceIn(0F, 1F),
      bookTimeLeft = (persistedBook.duration - position).coerceAtLeast(0).milliseconds,
      cover = content.cover?.let(::ImmutableFile),
      bookJacket = gridMode.isBooks,
      coverGlow = coverGlow,
      chapterCountdown = chapterCountdown,
      skipSilence = content.skipSilence,
      characterCount = characterCount,
      // Gate on chapter MARKS (what the editor actually lists), not raw markData — otherwise the
      // entry is hidden for the common one-file-per-chapter book whose files carry no embedded marks.
      editChapterNamesVisible = hasMoreThanOneChapter,
      toolbarActions = toolbarActions,
      // The saved position, not the live one, so the card appears once the end is reached and stored.
      ratePrompt = persistedBook.duration > 0 && persistedBook.position >= persistedBook.duration - BOOK_END_MS &&
        persistedBook.content.rating == null && !persistedBook.content.ratingPrompted,
    )
  }

  internal val aboutBook: Flow<AboutBookState?> by lazy { aboutBookState(bookRepository, organisation, bookId) }

  fun onAboutBookClick() {
    _dialogState.value = BookPlayDialogViewState.AboutBook
  }

  /** Rating from the player also settles the end-of-book question. */
  fun rate(rating: Int?) {
    scope.launch { bookRepository.updateBook(bookId) { it.copy(rating = rating, ratingPrompted = true) } }
  }

  fun dismissRatePrompt() {
    scope.launch { bookRepository.updateBook(bookId) { it.copy(ratingPrompted = true) } }
  }

  fun onChapterTimeClick() {
    scope.launch { chapterCountdownStore.updateData { !it } }
  }

  fun onCustomizeToolbarClick() {
    _dialogState.value = BookPlayDialogViewState.ToolbarActions
  }

  fun setToolbarAction(
    action: PlaybackToolbarAction,
    pinned: Boolean,
  ) {
    scope.launch {
      toolbarActionsStore.updateData { current ->
        when {
          !pinned -> current - action
          current.size >= PlaybackToolbarAction.MAX_PINNED -> current
          else -> current + action
        }
      }
    }
  }

  fun dismissDialog() {
    Logger.d("dismissDialog")
    _dialogState.value = null
  }

  fun incrementSleepTime() {
    updateSleepTimeViewState {
      val customTime = it.customSleepTime
      // The +/- controls auto-repeat while held; without a cap a stuck long-press sets an
      // arbitrarily large timer (decrement already clamps at 1).
      val newTime = (customTime + 1).coerceAtMost(MAX_SLEEP_TIME_MINUTES)
      sleepTimerPreferenceStore.updateData { preference -> preference.copy(duration = newTime.minutes) }
      SleepTimerViewState(newTime, it.chapterCount)
    }
  }

  fun decrementSleepTime() {
    updateSleepTimeViewState {
      val customTime = it.customSleepTime
      val newTime = (customTime - 1).coerceAtLeast(1)
      sleepTimerPreferenceStore.updateData { preference ->
        preference.copy(duration = newTime.minutes)
      }
      SleepTimerViewState(newTime, it.chapterCount)
    }
  }

  fun incrementChapterCount() {
    updateSleepTimeViewState {
      val newCount = it.chapterCount + 1
      sleepTimerPreferenceStore.updateData { preference ->
        preference.copy(chaptersCount = newCount)
      }
      SleepTimerViewState(it.customSleepTime, newCount)
    }
  }

  fun decrementChapterCount() {
    updateSleepTimeViewState {
      val newCount = (it.chapterCount - 1).coerceAtLeast(1)
      sleepTimerPreferenceStore.updateData { preference ->
        preference.copy(chaptersCount = newCount)
      }
      SleepTimerViewState(it.customSleepTime, newCount)
    }
  }

  fun onAcceptSleepTime(time: Int) {
    updateSleepTimeViewState {
      sleepTimer.enable(TimedWithDuration(time.minutes))
      null
    }
  }

  fun onAcceptSleepAtEndOfChapter() {
    updateSleepTimeViewState {
      sleepTimer.enable(SleepTimerMode.EndOfChapter(it.chapterCount))
      null
    }
  }

  private fun updateSleepTimeViewState(update: suspend (SleepTimerViewState) -> SleepTimerViewState?) {
    scope.launch {
      val current = dialogState.value
      val updated: SleepTimerViewState? = if (current is BookPlayDialogViewState.SleepTimer) {
        update(current.viewState)
      } else {
        val pref = sleepTimerPreferenceStore.data.first()
        update(
          SleepTimerViewState(
            customSleepTime = pref.duration.inWholeMinutes.toInt(),
            chapterCount = pref.chaptersCount,
          ),
        )
      }
      _dialogState.value = updated?.let(BookPlayDialogViewState::SleepTimer)
    }
  }

  fun onPlaybackSpeedChanged(speed: Float) {
    _dialogState.value = BookPlayDialogViewState.SpeedDialog(speed)
    scope.launch {
      player.setSpeed(speed)
    }
  }

  fun onVolumeGainChanged(
    gain: Decibel,
    remember: Boolean = (_dialogState.value as? BookPlayDialogViewState.VolumeGainDialog)?.remember == true,
  ) {
    _dialogState.value = volumeGainDialogViewState(gain, remember)
    player.setGain(gain, remember)
  }

  fun next() {
    scope.launch {
      player.next()
    }
  }

  fun previous() {
    scope.launch {
      player.previous()
    }
  }

  fun playPause() {
    scope.launch {
      val snapshot = player.currentPlaybackSnapshot() ?: return@launch
      val (playingId, isPlaying) = snapshot
      val willPlay = !(playingId == bookId && isPlaying)
      if (willPlay) {
        if (batteryOptimization.shouldRequest()) {
          _viewEffects.tryEmit(BookPlayViewEffect.RequestIgnoreBatteryOptimization)
          batteryOptimization.onBatteryOptimizationsRequested()
        }
      }
      player.playPauseForBook(bookId)
    }
  }

  fun rewind() {
    scope.launch {
      player.rewind()
    }
  }

  fun fastForward() {
    scope.launch {
      player.fastForward()
    }
  }

  fun onCloseClick() {
    navigator.goBack()
  }

  fun onEditChapterNamesClick() {
    scope.launch {
      val book = currentBook() ?: return@launch
      navigator.goTo(Destination.ChapterEditor(book.content.id))
    }
  }

  fun onCurrentChapterClick() {
    scope.launch {
      val book = currentBook() ?: return@launch
      val offset = book.content.chapterNameOffset
      val overrideList = chapterNameOverrideRepo.overridesForBook(book.content.id).first()
      val overrideMap = overrideList.byMarkKey()
      val items = buildList {
        var fileStart = 0L
        for (chapter in book.chapters) {
          for (mark in chapter.chapterMarks) {
            val override = overrideMap[chapter.id.value to mark.startMs]
            add(
              BookPlayDialogViewState.SelectChapterDialog.ItemViewState(
                number = size + 1,
                name = resolveChapterName(mark.name ?: "", offset, override),
                originalName = mark.name.orEmpty(),
                active = chapter.id == book.currentChapter.id && mark == book.currentMark,
                time = formatTime(fileStart + mark.startMs),
              ),
            )
          }
          fileStart += chapter.duration
        }
      }
      _dialogState.value = BookPlayDialogViewState.SelectChapterDialog(items)
    }
  }

  fun onChapterClick(number: Int) {
    scope.launch {
      val book = currentBook() ?: return@launch
      var currentIndex = -1
      book.chapters.forEach { chapter ->
        chapter.chapterMarks.forEach { mark ->
          currentIndex++
          if (currentIndex == number - 1) {
            player.setPosition(mark.startMs, chapter.id, tag = ListeningEventType.GoToChapter)
            _dialogState.value = null
            return@launch
          }
        }
      }
    }
  }

  fun onPlaybackSpeedIconClick() {
    scope.launch {
      val playbackSpeed = currentBook()?.content?.playbackSpeed ?: return@launch
      _dialogState.value = BookPlayDialogViewState.SpeedDialog(playbackSpeed)
    }
  }

  fun onVolumeGainIconClick() {
    scope.launch {
      player.awaitGainChanges()
      // Wait behind queued saves, including those from another playback screen.
      val globalGain = globalVolumeGainStore.updateData { it }
      val content = currentBook()?.content ?: return@launch
      _dialogState.value = volumeGainDialogViewState(Decibel(globalGain ?: content.gain), globalGain != null)
    }
  }

  private fun volumeGainDialogViewState(
    gain: Decibel,
    remember: Boolean,
  ): BookPlayDialogViewState.VolumeGainDialog {
    return BookPlayDialogViewState.VolumeGainDialog(
      gain = gain,
      maxGain = VolumeGain.MAX_GAIN,
      valueFormatted = volumeGainFormatter.format(gain),
      remember = remember,
    )
  }

  fun onBookmarkClick() {
    navigator.goTo(Destination.Bookmarks(bookId))
  }

  fun onListeningLogClick() {
    navigator.goTo(Destination.ListeningLog(bookId))
  }

  fun onCharacterListClick() {
    navigator.goTo(Destination.CharacterList(bookId))
  }

  fun onUpNextClick() {
    _dialogState.value = BookPlayDialogViewState.UpNext
  }

  fun onBookmarkLongClick() {
    scope.launch {
      val book = currentBook() ?: return@launch
      bookmarkRepository.addBookmarkAtBookPosition(
        book = book,
        title = null,
        setBySleepTimer = false,
      )
      _viewEffects.tryEmit(BookPlayViewEffect.BookmarkAdded)
    }
  }

  fun seekTo(
    audioFile: ChapterId,
    markStartMs: Long,
    position: Duration,
  ) {
    player.setPosition(markStartMs + position.inWholeMilliseconds, audioFile, scrub = ScrubOrigin(bookId, markStartMs))
  }

  fun seekCaption(
    file: ChapterId,
    markStartMs: Long,
    fileTimeMs: Long,
  ) {
    // The mark only guards against stale gestures. LRC timestamps already refer to the whole file.
    player.setPosition(fileTimeMs, file, scrub = ScrubOrigin(bookId, markStartMs))
  }

  suspend fun bookmarkCaption(
    file: ChapterId,
    fileTimeMs: Long,
    text: String,
  ): Boolean {
    val book = currentBook() ?: return false
    if (book.currentChapter.id != file || fileTimeMs !in 0L until book.currentChapter.duration) return false
    val snapshot = book.update { it.copy(positionInChapter = fileTimeMs) }
    bookmarkRepository.addBookmarkAtBookPosition(snapshot, text.take(160), setBySleepTimer = false)
    return true
  }

  fun toggleSleepTimer() {
    scope.launch {
      Logger.d("toggleSleepTimer while active=${sleepTimer.state.value}")
      if (sleepTimer.state.value.enabled) {
        sleepTimer.disable()
        _dialogState.value = null
      } else {
        _dialogState.value = BookPlayDialogViewState.SleepTimer(
          viewState = SleepTimerViewState(
            customSleepTime = sleepTimerPreferenceStore.data.first().duration.inWholeMinutes.toInt(),
          ),
        )
      }
    }
  }

  fun onBatteryOptimizationRequested() {
    navigator.goTo(Destination.BatteryOptimization)
  }

  fun toggleSkipSilence() {
    scope.launch {
      val book = bookRepository.get(bookId) ?: return@launch
      val skipSilence = book.content.skipSilence
      player.skipSilence(!skipSilence)
    }
  }

  private suspend fun currentBook(): Book? {
    return currentBookResolver.book(bookId)
  }

  @AssistedFactory
  interface Factory {
    fun create(bookId: BookId): BookPlayViewModel
  }
}

/** 12 hours — longer than any plausible sleep timer, and short enough to bound a stuck long-press. */
private const val MAX_SLEEP_TIME_MINUTES = 12 * 60

private fun SleepTimerState.toViewState(): BookPlayViewState.SleepTimerViewState = when (this) {
  SleepTimerState.Disabled -> BookPlayViewState.SleepTimerViewState.Disabled
  is SleepTimerState.Enabled.WithDuration -> BookPlayViewState.SleepTimerViewState.Enabled.WithDuration(this.leftDuration)
  is SleepTimerState.Enabled.WithEndOfChapter -> BookPlayViewState.SleepTimerViewState.Enabled.WithEndOfChapter(this.chaptersRemaining)
}

/** Within this much of the end a book counts as finished, as in the library. */
private const val BOOK_END_MS = 5_000L
