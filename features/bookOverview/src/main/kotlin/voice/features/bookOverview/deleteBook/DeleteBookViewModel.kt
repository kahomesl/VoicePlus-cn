package voice.features.bookOverview.deleteBook

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.core.DataStore
import androidx.documentfile.provider.DocumentFile
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import voice.core.common.DispatcherProvider
import voice.core.common.RetainedViewModel
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.repo.BookContentRepo
import voice.core.data.store.CurrentBookStore
import voice.core.data.store.ExcludedBooksStore
import voice.core.data.store.UpNextStore
import voice.core.data.toUri
import voice.core.logging.api.Logger
import voice.core.playback.PlayerController
import voice.core.scanner.MediaScanTrigger
import voice.core.scanner.documentKey
import voice.features.bookOverview.bottomSheet.BottomSheetItem
import voice.features.bookOverview.bottomSheet.BottomSheetItemViewModel
import voice.features.bookOverview.di.BookOverviewScope
import voice.core.strings.R as StringsR

@SingleIn(BookOverviewScope::class)
@ContributesIntoSet(
  scope = BookOverviewScope::class,
  binding = binding<BottomSheetItemViewModel>(),
)
@Inject
class DeleteBookViewModel(
  private val application: Application,
  private val mediaScanTrigger: MediaScanTrigger,
  private val contentRepo: BookContentRepo,
  @ExcludedBooksStore
  private val excludedBooksStore: DataStore<Set<String>>,
  private val playerController: PlayerController,
  @CurrentBookStore
  private val currentBookStoreId: DataStore<BookId?>,
  @UpNextStore
  private val upNextStore: DataStore<List<BookId>>,
  private val dispatcherProvider: DispatcherProvider,
  private val applicationScope: CoroutineScope,
) : RetainedViewModel(),
  BottomSheetItemViewModel {

  private val _state = mutableStateOf<DeleteBookViewState?>(null)
  internal val state: State<DeleteBookViewState?> get() = _state

  override suspend fun items(bookId: BookId): List<BottomSheetItem> {
    return listOf(BottomSheetItem.DeleteBook)
  }

  override suspend fun onItemClick(
    bookId: BookId,
    item: BottomSheetItem,
  ) {
    if (item != BottomSheetItem.DeleteBook) return

    val book = contentRepo.get(bookId) ?: return
    requestRemoval(mapOf(bookId to book.name))
  }

  internal fun requestRemoval(titles: Map<BookId, String>) {
    if (titles.isNotEmpty()) _state.value = DeleteBookViewState(titles)
  }

  internal fun onDismiss() {
    _state.value = null
  }

  internal fun onToggleDeleteFiles(checked: Boolean) {
    _state.value = _state.value?.copy(alsoDeleteFiles = checked)
  }

  internal fun onConfirmRemove() {
    val state = _state.value ?: return
    _state.value = null
    // A confirmed removal must finish even if the listener navigates away from the library.
    applicationScope.launch {
      val ids = state.titles.keys
      try {
        excludedBooksStore.updateData { it + ids.map(BookId::value) }
        upNextStore.updateData { it - ids }
        playerController.pauseIfCurrentBookIn(ids)
        currentBookStoreId.updateData { current -> current.takeUnless { it in ids } }
        ids.forEach { id -> contentRepo.update(id) { it.copy(isActive = false) } }
        if (state.alsoDeleteFiles && !deleteFiles(ids)) {
          Toast.makeText(application, StringsR.string.library_delete_audio_failed, Toast.LENGTH_LONG).show()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Logger.w(e, "Could not complete library removal")
        Toast.makeText(application, StringsR.string.library_remove_failed, Toast.LENGTH_LONG).show()
      } finally {
        mediaScanTrigger.scan(restartIfScanning = true)
      }
    }
  }

  private suspend fun deleteFiles(ids: Set<BookId>): Boolean = withContext(dispatcherProvider.io) {
    var success = true
    for (uri in exclusiveAudioFiles(contentRepo.all(), ids)) {
      val deleted = try {
        val document = DocumentFile.fromSingleUri(application, uri)
        document != null && document.isFile && document.delete()
      } catch (e: Exception) {
        Logger.w(e, "Could not delete audio document $uri")
        false
      }
      if (!deleted) success = false
    }
    success
  }
}

/** A nested book can own chapters also indexed by its parent, even under a different SAF tree grant. */
internal fun exclusiveAudioFiles(
  books: List<BookContent>,
  selected: Set<BookId>,
): List<Uri> {
  val shared = books.asSequence().filter { it.id !in selected }.flatMap { it.chapters }
    .mapTo(mutableSetOf()) { it.toUri().documentKey() }
  return books.asSequence().filter { it.id in selected }.flatMap { it.chapters }
    .map { it.toUri() }.distinctBy { it.documentKey() }.filterNot { it.documentKey() in shared }.toList()
}

internal data class DeleteBookViewState(
  val titles: Map<BookId, String>,
  val alsoDeleteFiles: Boolean = false,
)
