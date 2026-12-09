package voice.core.scanner

import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import voice.core.common.DispatcherProvider
import voice.core.data.audioFileCount
import voice.core.data.folders.AudiobookFolders
import voice.core.data.folders.DocumentFileWithUri
import voice.core.data.folders.FolderType
import voice.core.data.folders.ImportCandidate
import voice.core.data.folders.ImportDecisions
import voice.core.data.folders.bookFiles
import voice.core.data.store.ExcludedBooksStore
import voice.core.documentfile.CachedDocumentFileFactory

public typealias PendingImport = ImportCandidate

@Inject
public class ImportReview internal constructor(
  private val decisions: DataStore<ImportDecisions>,
  private val folders: AudiobookFolders,
  private val fileFactory: CachedDocumentFileFactory,
  private val dispatcher: DispatcherProvider,
  private val trigger: MediaScanTrigger,
  @ExcludedBooksStore private val excluded: DataStore<Set<String>>,
) {
  public val pending: Flow<List<PendingImport>> = combine(decisions.data, folders.all(), excluded.data) { state, sources, hidden ->
    val live = sources.sourceKeys()
    state.pending.filter { (it.sourceType to it.source) in live && it.id !in hidden && it.id !in state.ignored }
  }.distinctUntilChanged()

  public suspend fun ignore(ids: Set<String>) {
    decisions.updateData { state ->
      val selected = state.pending.map { it.id }.intersect(ids)
      state.copy(
        ignored = state.ignored + selected,
        approved = state.approved - selected,
        pending = state.pending.filterNot { it.id in selected },
      )
    }
  }

  public suspend fun importSelected(selections: Map<String, FolderType>): Unit = withContext(dispatcher.io) {
    val items = pending.first().filter { it.id in selections }
    if (items.isEmpty()) return@withContext
    val groups = mutableMapOf<String, FolderType>()
    val approved = mutableSetOf<String>()
    val hidden = excluded.data.first()
    for (item in items) {
      val mode = selections.getValue(item.id)
      require(if (item.isDirectory) mode != FolderType.SingleFile else mode == FolderType.SingleFile)
      val file = fileFactory.create(item.id.toUri())
      val books = file.bookFiles(mode).map { it.first }.filter { it.audioFileCount() > 0 }
      check(books.isNotEmpty()) { "Audio is no longer available for ${item.name}" }
      approved += books.map { it.uri.toString() }.filterNot { it in hidden }
      if (mode == FolderType.Root || mode == FolderType.Author) groups[item.id] = mode
    }
    decisions.updateData { state ->
      val live = folders.all().first().sourceKeys()
      check(items.all { (it.sourceType to it.source) in live && it.id !in state.ignored && it in state.pending }) { "Discovery changed during review" }
      state.approveBooks(approved).copy(groups = (state.groups - approved) + groups)
    }
    check(trigger.scanChangesAndAwait()) { "Import scan failed" }
    check(decisions.data.first().approved.intersect(approved).isEmpty()) { "Some selected audio could not be imported" }
  }
}

internal fun Map<FolderType, List<DocumentFileWithUri>>.sourceKeys(): Set<Pair<FolderType, String>> =
  flatMap { (type, files) -> files.map { type to it.documentFile.uri.toString() } }.toSet()
