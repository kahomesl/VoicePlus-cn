package voice.core.data.store.snapshot

import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import voice.core.data.BookContent
import voice.core.data.repo.internals.AppDb
import voice.core.data.repo.internals.transaction
import voice.core.data.store.ExcludedBooksStore
import voice.core.data.store.snapshot.identity.DeviceRelativePath
import java.time.Clock

/** Read a fresh self-consistent copy, including for pre-restore saves when the ring may be stale. */
@Inject
internal class SnapshotCapture(
  private val appDb: AppDb,
  private val settingsSnapshotter: SettingsSnapshotter,
  @ExcludedBooksStore private val excludedBooksStore: DataStore<Set<String>>,
  private val clock: Clock,
  val playback: PlaybackBackupStore,
) {
  suspend fun read(currentBooks: List<BookContent>? = null): LibrarySnapshot {
    val excludedIds = excludedBooksStore.data.first()
    val settings = settingsSnapshotter.capture()
    val profiles = playback.capture()
    return appDb.transaction {
      val books = currentBooks ?: appDb.bookContentDao().all()
      val allChapters = appDb.chapterDao().all()
      // Identity stamps for re-keying are DERIVED from the stored URIs on restore
      // (OsWipeRestorer.reconstructStamp), so the bundle doesn't carry them.
      val bookDtos = books.map { it.toDto() }
      val bookRelPathByChapterId: Map<String, String> = buildMap {
        books.forEach { book ->
          val relPath = DeviceRelativePath.documentId(book.id.value.toUri())
          book.chapters.forEach { put(it.value, relPath) }
        }
      }
      val chapterDtos = allChapters.map { chapter ->
        val relName = bookRelPathByChapterId[chapter.id.value]
          ?.let { DeviceRelativePath.relName(chapter.id.value.toUri(), it) }
          .orEmpty()
        chapter.toDto(relName = relName)
      }
      // Manual exports and pre-restore copies read the live library and include all events.
      // Only the frequent automatic snapshots use the UI's per-book limit.
      val allEvents = appDb.listeningEventDao().all()
      val events = if (currentBooks == null) {
        allEvents
      } else {
        allEvents.groupBy { it.bookId }.values.flatMap { it.take(EVENTS_PER_BOOK) }
      }
      LibrarySnapshot(
        schemaVersion = LibrarySnapshot.SCHEMA_VERSION,
        dbVersion = AppDb.VERSION,
        sequence = 0L, // assigned by the ring
        savedAtEpochMillis = clock.millis(),
        totalCount = books.size,
        activeCount = books.count { it.isActive },
        books = bookDtos,
        bookmarks = appDb.bookmarkDao().all().map { it.toDto() },
        characters = appDb.bookCharacterDao().all().map { it.toDto() },
        chapterNameOverrides = appDb.chapterNameOverrideDao().all().map { it.toDto() },
        sessions = appDb.listeningSessionDao().all().map { it.toDto() },
        chapters = chapterDtos,
        events = events.map { it.toDto() },
        hiddenBooks = excludedIds,
        settings = settings,
        playback = profiles,
        organisation = appDb.libraryOrganisationDao().get(),
      )
    }
  }

  private companion object {
    const val EVENTS_PER_BOOK = 500
  }
}
