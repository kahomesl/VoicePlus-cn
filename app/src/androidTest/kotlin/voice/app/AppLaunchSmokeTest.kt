package voice.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.datastore.core.DataStore
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.zacsweers.metro.Inject
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import voice.core.common.rootGraphAs
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.Chapter
import voice.core.data.ChapterId
import voice.core.data.GridMode
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.ChapterRepo
import voice.core.data.store.GridModeStore
import voice.core.data.store.OnboardingCompletedStore
import voice.core.scanner.MediaScanTrigger
import java.time.Instant
import voice.core.strings.R as StringsR

@RunWith(AndroidJUnit4::class)
class AppLaunchSmokeTest {

  @get:Rule
  @Suppress("DEPRECATION") // Real controller listeners must be disposed on the Android main thread.
  val composeRule = createEmptyComposeRule()

  @Inject
  lateinit var bookContentRepo: BookContentRepo

  @Inject
  lateinit var chapterRepo: ChapterRepo

  @field:[Inject GridModeStore]
  lateinit var gridModeStore: DataStore<GridMode>

  @Inject
  lateinit var scanner: MediaScanTrigger

  @field:[Inject OnboardingCompletedStore]
  lateinit var onboardingCompletedStore: DataStore<Boolean>

  // The mini player and listening strip can repeat a book's title. Check its actual shelf tile.
  private val libraryList = hasScrollToIndexAction() and !hasTestTag("current-listening-strip")
  private val shelfTile = hasTestTag("other:book:scroll-test-book-29")
  private val shelfBook = hasText("Scroll Test Book 29") and hasClickAction() and hasAnyAncestor(shelfTile)

  private fun label(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

  private var oldActive = emptyList<BookId>()
  private var oldLayout = GridMode.FOLLOW_DEVICE
  private var oldOnboarding = false

  @Before
  fun rememberLibrary() = runBlocking {
    rootGraphAs<TestGraph>().inject(this@AppLaunchSmokeTest)
    oldActive = bookContentRepo.all().filter { it.isActive }.map { it.id }
    oldLayout = gridModeStore.data.first()
    oldOnboarding = onboardingCompletedStore.data.first()
    scanner.scanAndAwait()
  }

  @After
  fun restoreLibrary() = runBlocking {
    bookContentRepo.setAllInactiveExcept(oldActive)
    gridModeStore.updateData { oldLayout }
    onboardingCompletedStore.updateData { oldOnboarding }
    Unit
  }

  @Test
  fun mainActivityReachesResumedState() {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.lifecycle.currentState shouldBe Lifecycle.State.RESUMED
      }
    }
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun bookOverviewListRestoresScrollPositionAfterPlaybackBack() {
    assertBookOverviewRestoresScrollPosition(GridMode.LIST)
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun bookOverviewGridRestoresScrollPositionAfterPlaybackBack() {
    assertBookOverviewRestoresScrollPosition(GridMode.GRID)
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun bookOverviewBooksRestoresScrollPositionAfterPlaybackBack() {
    assertBookOverviewRestoresScrollPosition(GridMode.BOOKS)
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun bookOverviewRestoresListPositionAfterSettingsBack() {
    prepareScrollableLibrary(GridMode.LIST)

    ActivityScenario.launch(MainActivity::class.java).use {
      composeRule.waitUntilAtLeastOneExists(libraryList, 10_000)
      composeRule.onNode(libraryList).performScrollToNode(shelfBook)
      composeRule.onNode(shelfBook).assertIsDisplayed()
      composeRule.onNode(hasContentDescription(label(StringsR.string.action_settings))).performClick()
      composeRule.waitUntilAtLeastOneExists(hasContentDescription(label(StringsR.string.close)), 10_000)
      composeRule.onNode(hasContentDescription(label(StringsR.string.close))).performClick()

      composeRule.waitUntilAtLeastOneExists(
        matcher = shelfBook,
        timeoutMillis = 10_000,
      )
      composeRule.onNode(shelfBook).assertIsDisplayed()
    }
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun bookOverviewRestoresListPositionAfterActivityRecreation() {
    prepareScrollableLibrary(GridMode.LIST)

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      composeRule.waitUntilAtLeastOneExists(libraryList, 10_000)
      composeRule.onNode(libraryList).performScrollToNode(shelfBook)
      composeRule.onNode(shelfBook).assertIsDisplayed()

      scenario.recreate()

      composeRule.waitUntilAtLeastOneExists(
        matcher = shelfBook,
        timeoutMillis = 10_000,
      )
      composeRule.onNode(shelfBook).assertIsDisplayed()
    }
  }

  @OptIn(ExperimentalTestApi::class)
  private fun assertBookOverviewRestoresScrollPosition(gridMode: GridMode) {
    prepareScrollableLibrary(gridMode)

    ActivityScenario.launch(MainActivity::class.java).use {
      composeRule.waitUntilAtLeastOneExists(libraryList, 10_000)
      val library = composeRule.onNode(libraryList)
      library.performScrollToNode(shelfBook)
      composeRule.onNode(shelfBook)
        .assertIsDisplayed()
        .performClick()

      composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodes(libraryList).fetchSemanticsNodes().isEmpty()
      }
      composeRule.waitUntilAtLeastOneExists(
        matcher = hasContentDescription(label(StringsR.string.close)),
        timeoutMillis = 10_000,
      )
      composeRule.onNode(hasContentDescription(label(StringsR.string.close))).performClick()

      composeRule.waitUntilAtLeastOneExists(
        matcher = libraryList,
        timeoutMillis = 10_000,
      )
      composeRule.waitUntilAtLeastOneExists(
        matcher = shelfBook,
        timeoutMillis = 10_000,
      )
      composeRule.onNode(shelfBook)
        .assertIsDisplayed()
    }
  }

  private fun prepareScrollableLibrary(gridMode: GridMode) = runBlocking {
    onboardingCompletedStore.updateData { true }
    gridModeStore.updateData { gridMode }
    prepareScrollableLibrary()
    bookContentRepo.setAllInactiveExcept((0 until 30).map { BookId("scroll-test-book-$it") })
  }

  private suspend fun prepareScrollableLibrary() {
    val chapterId = ChapterId("file:///scroll-position-test.mp3")
    chapterRepo.put(
      Chapter(
        id = chapterId,
        duration = 120_000L,
        name = "Scroll Test Chapter",
        fileLastModified = Instant.EPOCH,
        markData = emptyList(),
      ),
    )

    repeat(30) { index ->
      bookContentRepo.put(
        BookContent(
          id = BookId("scroll-test-book-$index"),
          playbackSpeed = 1f,
          skipSilence = false,
          isActive = true,
          lastPlayedAt = Instant.EPOCH.plusSeconds(index.toLong()),
          author = "Scroll Test Author",
          name = "Scroll Test Book $index",
          addedAt = Instant.EPOCH.plusSeconds(index.toLong()),
          chapters = listOf(chapterId),
          currentChapter = chapterId,
          positionInChapter = 0L,
          cover = null,
          gain = 0f,
          genre = null,
          narrator = null,
          series = null,
          part = null,
        ),
      )
    }
  }
}
