package voice.core.scanner

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import voice.core.data.BookId
import voice.core.data.audioFileCount
import voice.core.data.fitIntoOneBook
import voice.core.data.folders.AudiobookFolders
import voice.core.data.folders.FolderType
import voice.core.data.folders.ImportCandidate
import voice.core.data.folders.ImportDecisions
import voice.core.data.folders.bookFiles
import voice.core.data.isAudioFile
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.ChapterRepo
import voice.core.data.store.ExcludedBooksStore
import voice.core.data.store.IgnoreFileTagsStore
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.nameWithoutExtension
import voice.core.documentfile.walk
import voice.core.logging.api.Logger

@Inject
internal class MediaScanner(
  private val contentRepo: BookContentRepo,
  private val chapterParser: ChapterParser,
  private val bookParser: BookParser,
  private val deviceHasPermissionBug: DeviceHasStoragePermissionBug,
  private val audiobookFolders: AudiobookFolders,
  @ExcludedBooksStore
  private val excludedBooksStore: DataStore<Set<String>>,
  private val chapterRepo: ChapterRepo,
  private val progressCarryOver: ProgressCarryOver,
  @IgnoreFileTagsStore private val titleSource: DataStore<Boolean>,
  private val importDecisions: DataStore<ImportDecisions>,
) {

  suspend fun scan(
    folders: Map<FolderType, List<CachedDocumentFile>>,
    forceReParse: Boolean = false,
  ) {
    val roots = folders.values.flatten()
    val probeFile = roots.asSequence().flatMap { it.walk() }
      .firstOrNull { it.isAudioFile() && it.uri.authority == "com.android.externalstorage.documents" }
    if (probeFile != null && deviceHasPermissionBug.checkForBugAndSet(probeFile)) {
      Logger.w("Device has permission bug, aborting scan! Probed $probeFile")
      return
    }

    val library = contentRepo.all()
    val imported = library.associateBy { it.id.value }
    val excluded = excludedBooksStore.data.first()
    val decisions = importDecisions.data.first()
    val files = linkedMapOf<String, LocatedBook>()
    val pending = linkedMapOf<String, ImportCandidate>()

    for ((sourceType, sources) in folders) {
      for (source in sources) {
        suspend fun discover(file: CachedDocumentFile, folderName: String) {
          currentCoroutineContext().ensureActive()
          val id = file.uri.toString()
          if (id in excluded || id in decisions.ignored) return
          val group = decisions.groups[id]
          if (file.isDirectory && (group == FolderType.Root || group == FolderType.Author)) {
            for ((child, author) in file.bookFiles(group)) discover(child, author ?: file.nameWithoutExtension())
          } else if (id in imported || id in decisions.approved || sourceType == FolderType.SingleFile) {
            files[id] = LocatedBook(file, folderName, source, sourceType)
          } else {
            val count = file.audioFileCount()
            if (count > 0) {
              pending[id] = LocatedBook(file, folderName, source, sourceType).candidate(count)
            }
          }
        }
        for ((file, author) in source.bookFiles(sourceType)) {
          discover(file, author ?: source.nameWithoutExtension())
        }
      }
    }

    val approvals = files.keys.filterTo(mutableSetOf()) { it in decisions.approved || imported[it]?.isActive != true }
    val previousBooks = if (approvals.isEmpty()) null else {
      val fullyListed = roots.all { root -> root.walk().all { !it.isDirectory || it.childrenListed } } &&
        audiobookFolders.withoutAccess().first().values.all { it.isEmpty() }
      PreviousBooks(
        library = library,
        scanned = (files.keys + pending.keys).mapTo(mutableSetOf(), ::BookId),
        excluded = excluded,
        reconciles = fullyListed,
        chapterRepo = chapterRepo,
      )
    }

    val fileNameTitles = titleSource.data.first()
    val completed = mutableSetOf<String>()
    for ((id, book) in files) {
      val refreshMetadata = forceReParse || imported[id]?.fileNameTitles != fileNameTitles
      if (scan(book, refreshMetadata, fileNameTitles, previousBooks.takeIf { id in approvals })) {
        completed += id
      } else if (id !in imported && book.file.audioFileCount() > 0) {
        pending[id] = book.candidate()
      }
    }
    importDecisions.updateData { latest ->
      val live = audiobookFolders.all().first().sourceKeys()
      latest.copy(
        pending = pending.values.filter {
          (it.sourceType to it.source) in live && it.id !in latest.ignored && it.id !in completed
        },
        approved = latest.approved - completed,
      )
    }
  }

  private class LocatedBook(
    val file: CachedDocumentFile,
    val folderName: String,
    val source: CachedDocumentFile,
    val sourceType: FolderType,
  ) {
    fun candidate(count: Int = file.audioFileCount()) = ImportCandidate(
      file.uri.toString(), file.nameWithoutExtension(), folderName, file.isDirectory, count, source.uri.toString(), sourceType,
    )
  }

  private suspend fun scan(
    book: LocatedBook,
    forceReParse: Boolean,
    fileNameTitles: Boolean,
    previousBooks: PreviousBooks?,
  ): Boolean {
    val file = book.file
    val id = BookId(file.uri)
    val parsed = chapterParser.parse(file, forceReParse, fileNameTitles)
    val chapters = parsed.chapters
    if (chapters.isEmpty()) return false
    val chapterIds = chapters.map { it.id }
    if (!chapterIds.fitIntoOneBook()) {
      Logger.e("Skipping $file, its ${chapters.size} chapters are too many for one book")
      return false
    }
    // Providers can return an empty subtree during a disconnect, even while adjacent folders still list.
    val existing = contentRepo.get(id)
    if (existing != null && !chapterIds.toHashSet().containsAll(existing.chapters) &&
      file.walk().any { it.isDirectory && (!it.childrenListed || it.children.isEmpty()) }
    ) return false

    var completed = false
    audiobookFolders.whileConfigured(book.source.uri, book.sourceType) {
      // Excluding a book commits to this same store before deactivating its row. Serialize activation
      // with that decision, so neither a restart nor a concurrent removal can resurrect a hidden book.
      excludedBooksStore.updateData { excluded ->
        if (id.value in excluded) return@updateData excluded
        val refreshTags = forceReParse || parsed.firstChapterMetadata != null || existing?.chapters?.firstOrNull() != chapterIds.first()
        val content = bookParser.parseAndStore(chapters, file, parsed.firstChapterMetadata, refreshTags, fileNameTitles)
        contentRepo.update(content.id) { current ->
          val currentChapterGone = current.currentChapter !in chapterIds
          current.copy(
            chapters = chapterIds,
            currentChapter = if (currentChapterGone) chapterIds.first() else current.currentChapter,
            positionInChapter = if (currentChapterGone) 0 else current.positionInChapter,
            isActive = true,
            fileNameTitles = fileNameTitles.takeIf { parsed.titlesCurrent },
          ).also { validateIntegrity(it, chapters) }
        }
        if (previousBooks != null) progressCarryOver.carryOver(id, previousBooks)
        completed = true
        excluded
      }
    }
    return completed
  }
}
