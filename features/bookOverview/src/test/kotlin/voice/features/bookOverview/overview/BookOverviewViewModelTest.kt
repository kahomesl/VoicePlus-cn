package voice.features.bookOverview.overview

import androidx.datastore.core.DataStore
import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test
import voice.core.common.DispatcherProvider
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.GridMode
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ListeningSessionRepo
import voice.core.data.repo.internals.dao.RecentBookSearchDao
import voice.core.featureflag.MemoryFeatureFlag
import voice.core.playback.LivePlaybackState
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.core.playback.playstate.PlayStateManager
import voice.core.scanner.DeviceHasStoragePermissionBug
import voice.core.scanner.MediaScanTrigger
import voice.core.search.BookSearch
import voice.features.bookOverview.book
import voice.features.bookOverview.search.BookSearchViewState
import voice.navigation.Navigator

class BookOverviewViewModelTest {

  @Test
  fun `state waits for saved density then updates the current book item from live playback`() = runTest {
    val currentBook = book(name = "Current", time = 1_000)
    val otherBook = book(name = "Other", time = 2_000)
    val library = MutableStateFlow(listOf(currentBook, otherBook))
    val livePlaybackFlow = MutableStateFlow<LivePlaybackState?>(null)
    val savedDensity = MutableSharedFlow<Int>(replay = 1)
    val viewModel = viewModel(currentBook, library, livePlaybackFlow, savedDensity)

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      awaitItem() shouldBe BookOverviewViewState.Loading
      // let the library arrive through its io hop, so only the missing density holds the state back
      testScheduler.runCurrent()
      expectNoEvents()
      savedDensity.emit(3)
      val initial = awaitItem()
      initial.layoutMode shouldBe BookOverviewLayoutMode.Books
      initial.currentBookId shouldBe currentBook.id
      initial.booksPerRow shouldBe 3
      val initialCurrentItem = initial.currentBook(currentBook.id)
      val initialOtherItem = initial.currentBook(otherBook.id)
      val initialKeys = initial.books.getValue(BookOverviewCategory.CURRENT).keys.toList()

      initialCurrentItem shouldBe currentBook.toItemViewState()
      initialOtherItem shouldBe otherBook.toItemViewState()

      val livePlaybackState = LivePlaybackState(
        bookId = currentBook.id,
        chapterId = currentBook.chapters.first().id,
        positionMs = 6_000,
        isPlaying = true,
        playbackSpeed = 1F,
      )
      livePlaybackFlow.value = livePlaybackState
      yield()

      initial.books.getValue(BookOverviewCategory.CURRENT).keys.toList() shouldBe initialKeys
      initial.currentBook(currentBook.id) shouldBe currentBook.overlay(livePlaybackState).toItemViewState()
      initial.currentBook(otherBook.id) shouldBe initialOtherItem
      expectNoEvents()

      // Lazy layouts may still hold the previous map while a new book changes the order.
      val addedBook = book(name = "New", time = 1_000)
      library.value = listOf(currentBook, addedBook, otherBook)
      val updated = awaitItem()
      updated.currentBook(addedBook.id).id shouldBe addedBook.id
      initial.currentBook(otherBook.id).id shouldBe otherBook.id
      updated.currentBook(otherBook.id).id shouldBe otherBook.id
    }
  }

  @Test
  fun `new query clears stale local results until the matching response arrives`() = runTest {
    val first = book(name = "First")
    val second = book(name = "Second")
    val response = CompletableDeferred<List<Book>>()
    val search = mockk<BookSearch> {
      coEvery { search("First") } returns listOf(first)
      coEvery { search("Second") } coAnswers { response.await() }
    }
    val viewModel = viewModel(first, bookSearch = search)
    viewModel.onSearchActiveChange(true)
    viewModel.onSearchQueryChange("First")
    val results = backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.bookSearchViewState(BookOverviewLayoutMode.Books, 2)
    }
    testScheduler.runCurrent()
    (results.value as BookSearchViewState.SearchResults).books.single().id shouldBe first.id

    viewModel.onSearchQueryChange("Second")
    testScheduler.runCurrent()
    val pending = results.value as BookSearchViewState.SearchResults
    pending.query shouldBe "Second"
    pending.searching shouldBe true
    pending.books shouldBe emptyList<BookOverviewItemViewState>()
    response.complete(listOf(second))
    testScheduler.runCurrent()
    (results.value as BookSearchViewState.SearchResults).books.single().id shouldBe second.id
  }

  private fun TestScope.viewModel(
    currentBook: Book,
    library: Flow<List<Book>> = MutableStateFlow(listOf(currentBook)),
    livePlaybackFlow: Flow<LivePlaybackState?> = MutableStateFlow(null),
    savedDensity: Flow<Int> = MutableStateFlow(2),
    bookSearch: BookSearch = mockk(),
  ): BookOverviewViewModel {
    return BookOverviewViewModel(
      repo = mockk<BookRepository> {
        every { flow() } returns library
      },
      dispatcherProvider = StandardTestDispatcher(testScheduler).let { DispatcherProvider(it, it, it) },
      mediaScanner = mockk<MediaScanTrigger> {
        every { scannerActive } returns MutableStateFlow(false)
        every { scan(any()) } just Runs
      },
      playStateManager = PlayStateManager(),
      playerController = mockk<PlayerController> {
        every { livePlaybackStateFlow(currentBook.id) } returns livePlaybackFlow
      },
      coverGlowStore = MemoryDataStore(false),
      currentBookStoreDataStore = MemoryDataStore(currentBook.id),
      gridModeStore = MemoryDataStore(GridMode.BOOKS),
      upNextStore = MemoryDataStore(emptyList()),
      booksPerRowStore = mockk { every { data } returns savedDensity },
      navigator = mockk<Navigator>(),
      recentBookSearchDao = mockk<RecentBookSearchDao> {
        every { recentBookSearches() } returns MutableStateFlow(emptyList())
      },
      search = bookSearch,
      contentRepo = mockk<BookContentRepo> { coEvery { all() } returns emptyList() },
      chapterNames = mockk { every { overridesForBook(any()) } returns MutableStateFlow(emptyList()) },
      sessionRepo = mockk<ListeningSessionRepo> {
        every { allSessions() } returns MutableStateFlow(emptyList())
      },
      deviceHasStoragePermissionBug = mockk<DeviceHasStoragePermissionBug> {
        every { hasBug } returns MutableStateFlow(false)
      },
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      experimentalPlaybackPersistenceFeatureFlag = MemoryFeatureFlag(true),
      organisationRepo = mockk { every { flow() } returns MutableStateFlow(voice.core.data.LibraryOrganisation()) },
    )
  }

  private fun BookOverviewViewState.currentBook(bookId: BookId): BookOverviewItemViewState {
    return books.getValue(BookOverviewCategory.CURRENT).getValue(bookId).value
  }
}

private class MemoryDataStore<T>(initial: T) : DataStore<T> {

  private val value = MutableStateFlow(initial)

  override val data: Flow<T> get() = value

  override suspend fun updateData(transform: suspend (t: T) -> T): T {
    return value.updateAndGet { transform(it) }
  }
}
