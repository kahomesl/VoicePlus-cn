package voice.core.scanner

import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import voice.core.common.DispatcherProvider
import voice.core.data.audioFileCount
import voice.core.data.folders.AudiobookFolders
import voice.core.data.folders.DocumentFileWithUri
import voice.core.data.folders.FolderType
import voice.core.data.folders.ImportCandidate
import voice.core.data.folders.ImportDecisions
import voice.core.data.folders.ImportRule
import voice.core.data.folders.MergedFiles
import voice.core.data.folders.MissingAudio
import voice.core.data.folders.OverlapAction
import voice.core.data.folders.previewBooks
import voice.core.data.isAudioFile
import voice.core.data.store.ExcludedBooksStore
import voice.core.documentfile.CachedDocumentFileFactory
import java.util.UUID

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
  public val missing: Flow<List<MissingAudio>> = decisions.data.map { it.missing }.distinctUntilChanged()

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
        rules = state.rules - selected,
        pending = state.pending.filterNot { it.id in selected },
      )
    }
  }

  public suspend fun importSelected(
    selections: Map<String, FolderType>,
    mergeTitle: String? = null,
    expectedBooks: Int? = null,
    resolutions: Map<String, OverlapAction> = emptyMap(),
    reviewed: Map<String, PendingImport>? = null,
  ): Unit = withContext(dispatcher.io) {
    val items = pending.first().filter { it.id in selections }
    if (items.isEmpty() && mergeTitle == null && expectedBooks == null) return@withContext
    check(items.size == selections.size) { "Selection changed during review" }
    check(reviewed == null || items.all { reviewed[it.id] == it }) { "Audio changed during review" }
    val groups = mutableMapOf<String, FolderType>()
    val approved = mutableSetOf<String>()
    val hidden = excluded.data.first() + decisions.data.first().ignored
    val loose = items.filterNot { it.isDirectory }
    val rules = items.mapNotNull { item ->
      val conflict = item.overlap ?: return@mapNotNull null
      val action = resolutions.getValue(item.id)
      require(mergeTitle == null || item.isDirectory)
      require(selections[item.id] == if (item.isDirectory) FolderType.SingleFolder else FolderType.SingleFile)
      when (action) {
        OverlapAction.Link -> require(conflict.previousId != null)
        OverlapAction.NewTracks -> require(!conflict.moved && item.fileCount > conflict.matched)
        OverlapAction.Separate -> Unit
      }
      item.id to ImportRule(action, conflict)
    }.toMap()
    val replacing = rules.values.filter { it.action == OverlapAction.Link }.map { it.overlap.previousId }
    require(replacing.distinct().size == replacing.size)
    val merge = if (mergeTitle != null) {
      require(mergeTitle.isNotBlank() && loose.size >= 2)
      val first = loose.first()
      require(loose.all { it.source == first.source && it.sourceType == first.sourceType })
      MergedFiles(first.source, first.sourceType, mergeTitle.trim(), loose.map { it.id }.sorted())
    } else {
      null
    }
    for (item in items) {
      val mode = selections.getValue(item.id)
      require(if (item.isDirectory) mode != FolderType.SingleFile else mode == FolderType.SingleFile)
      val file = fileFactory.create(item.id.toUri())
      if (!item.isDirectory) {
        check(file.isAudioFile() && item.id !in hidden)
        if (merge == null) approved += item.id
        continue
      }
      check(file.isDirectory && file.audioFileCount() == item.fileCount) { "Audio count changed during review" }
      val books = file.previewBooks(mode, hidden)
      check(books.isNotEmpty() && (item.countFor(mode) == null || books.size == item.countFor(mode))) {
        "Folder changed during review"
      }
      approved += books.map { it.id }
      if (mode != FolderType.SingleFolder) groups[item.id] = mode
    }
    val merged = if (merge == null) {
      emptyMap()
    } else {
      // Keep the tree grant, but never give the new book the ID of an individual file.
      val key = UUID.nameUUIDFromBytes(merge.members.joinToString("\u0000").encodeToByteArray())
      val id = merge.members.first().toUri().buildUpon().fragment("voice-merge-$key").build().toString()
      check(id !in hidden)
      approved += id
      mapOf(id to merge)
    }
    check(expectedBooks == null || expectedBooks == approved.size) { "Book count changed" }
    decisions.updateData { state ->
      val live = folders.all().first().sourceKeys()
      val current = state.pending.associateBy { it.id }
      check(items.all { (it.sourceType to it.source) in live && it.id !in state.ignored && current[it.id] == it }) {
        "Discovery changed during review"
      }
      if (merge != null) {
        val ids = merge.members.toSet()
        check(state.merged.values.none { group -> group.members.any { it in ids } })
      }
      state.approveBooks(approved).copy(
        groups = (state.groups - approved) + groups,
        merged = state.merged + merged,
        rules = state.rules + rules,
      )
    }
    check(trigger.scanChangesAndAwait()) { "Import scan failed" }
    val result = decisions.data.first()
    check(
      result.approved.intersect(approved).isEmpty() && result.merged.keys.containsAll(merged.keys) &&
        result.pending.none { it.id in approved },
    ) {
      "Some selected audio could not be imported"
    }
  }
}

internal fun Map<FolderType, List<DocumentFileWithUri>>.sourceKeys(): Set<Pair<FolderType, String>> =
  flatMap { (type, files) -> files.map { type to it.documentFile.uri.toString() } }.toSet()
