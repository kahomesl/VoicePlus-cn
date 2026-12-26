package voice.core.scanner

import android.net.Uri
import androidx.core.net.toUri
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
import voice.core.data.folders.ImportRule
import voice.core.data.folders.MissingAudio
import voice.core.data.folders.OverlapAction
import voice.core.data.folders.bookFiles
import voice.core.data.folders.guessBookMode
import voice.core.data.folders.previewBooks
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
    val sourcesForReview = mutableMapOf<String, CachedDocumentFile>()
    val hidden = excluded + decisions.ignored
    val members = mutableMapOf<String, LocatedBook>()
    val newMerges = decisions.merged.keys.intersect(decisions.approved)
    val owned = if (newMerges.isEmpty()) {
      emptySet()
    } else {
      library.asSequence()
        .filter { it.id.value !in newMerges && (it.isActive || it.id.value in excluded) }
        .flatMap { it.chapters }.map { it.value.toUri().documentKey() }.toSet()
    }

    for ((sourceType, sources) in folders) {
      for (source in sources) {
        val merged = decisions.merged.filterValues { it.sourceType == sourceType && it.source == source.uri.toString() }
        val memberIds = merged.values.flatMapTo(mutableSetOf()) { it.members }
        suspend fun discover(
          file: CachedDocumentFile,
          folderName: String,
        ) {
          currentCoroutineContext().ensureActive()
          val id = file.uri.toString()
          if (id in hidden) return
          if (file.isDirectory && file.name?.startsWith(".voice-lv-") == true) return
          if (id in memberIds && file.isAudioFile()) {
            members[id] = LocatedBook(file, folderName, source, sourceType)
            return
          }
          val group = decisions.groups[id]
          if (file.isDirectory && (group == FolderType.Root || group == FolderType.Author)) {
            for ((child, author) in file.bookFiles(group)) discover(child, author ?: file.nameWithoutExtension())
          } else if (id in imported || id in decisions.approved || sourceType == FolderType.SingleFile) {
            files[id] = LocatedBook(file, folderName, source, sourceType)
          } else {
            val count = file.audioFileCount()
            if (count > 0) {
              pending[id] = LocatedBook(file, folderName, source, sourceType).candidate(hidden, count)
              sourcesForReview[id] = file
            }
          }
        }
        for ((file, author) in source.bookFiles(sourceType)) {
          discover(file, author ?: source.nameWithoutExtension())
        }
        for ((id, group) in merged) {
          if (id in hidden) continue
          val parts = group.members.mapNotNull { members[it]?.file }
          // On a partial provider listing keep the complete stored book and its current chapter.
          if (parts.size != group.members.size || (id in newMerges && parts.any { it.uri.documentKey() in owned })) continue
          val file = MergedBookFile(id.toUri(), group.title, parts)
          files[id] = LocatedBook(file, source.nameWithoutExtension(), source, sourceType)
        }
      }
    }

    // Review before parsing or writing anything, including direct file and folder selections
    // made outside the automatic discovery screen.
    val active = library.filter { it.isActive && it.id.value !in hidden }
    val overlap by lazy {
      val accessible = files.filterValues { it.file.walk().any { part -> part.isAudioFile() } }.keys
      ImportOverlap(active, accessible, chapterRepo)
    }
    for ((id, file) in sourcesForReview) {
      val item = pending.getValue(id)
      val conflict = overlap.review(file, checkMoved = true) ?: continue
      pending[id] = item.copy(overlap = conflict)
    }
    val blocked = mutableSetOf<String>()
    for ((id, book) in files.toMap()) {
      if (id in imported || id in decisions.merged) continue
      val rule = decisions.rules[id]
      val conflict = overlap.review(
        book.file,
        checkMoved = rule != null || id !in decisions.approved ||
          book.sourceType == FolderType.SingleFolder || book.sourceType == FolderType.SingleFile,
      )
      if (rule != null && conflict != null && conflict.tracks == rule.overlap.tracks &&
        conflict.previousId == rule.overlap.previousId
      ) {
        continue
      }
      if (rule == null && conflict == null) continue
      pending[id] = book.candidate(hidden).copy(overlap = conflict)
      files.remove(id)
      blocked += id
    }
    val links = decisions.rules.filter { (id, rule) -> id in files && rule.action == OverlapAction.Link }
    val replacing = links.values.mapNotNullTo(mutableSetOf()) { it.overlap.previousId }
    files.keys.removeAll(replacing)
    val approvals = files.keys.filterTo(mutableSetOf()) { it in decisions.approved || imported[it]?.isActive != true }
    val previousBooks = if (approvals.isEmpty()) {
      null
    } else {
      val fullyListed = roots.all { root -> root.walk().all { !it.isDirectory || it.childrenListed } } &&
        audiobookFolders.withoutAccess().first().values.all { it.isEmpty() }
      PreviousBooks(
        library = library,
        scanned = (files.keys + pending.keys + decisions.merged.keys).mapTo(mutableSetOf(), ::BookId),
        excluded = hidden + replacing,
        reconciles = fullyListed,
        chapterRepo = chapterRepo,
      )
    }

    val fileNameTitles = titleSource.data.first()
    val completed = mutableSetOf<String>()
    val missing = mutableListOf<MissingAudio>()
    if (roots.isNotEmpty() || audiobookFolders.withoutAccess().first().values.any { it.isNotEmpty() }) {
      active.filter { it.id.value !in files && it.id.value !in replacing && it.id.value !in pending }
        .forEach { missing += it.missingAudio() }
    }
    for ((id, book) in files) {
      val refreshMetadata = forceReParse || imported[id]?.fileNameTitles != fileNameTitles
      val rule = decisions.rules[id]
      val previous = previousBooks.takeIf { rule == null && id in approvals && id !in decisions.merged }
      if (scan(book, refreshMetadata, fileNameTitles, previous, rule, missing)) {
        completed += id
      } else if (id !in decisions.merged && id !in imported && book.file.audioFileCount() > 0) {
        pending[id] = book.candidate(hidden).copy(overlap = rule?.overlap)
        if (rule != null) blocked += id
      }
    }
    // A new merge is all-or-nothing. Let the listener retry or pick a different set of files.
    val rejected = newMerges - completed - imported.keys
    for (id in rejected) {
      for (member in decisions.merged.getValue(id).members) {
        members[member]?.let { pending[member] = it.candidate(hidden) }
      }
    }
    val retired = links.filterKeys { it in completed }.values.mapNotNull { it.overlap.previousId }
    val remainingMissing = missing.filter { contentRepo.get(BookId(it.bookId))?.isActive == true }
    importDecisions.updateData { latest ->
      val live = audiobookFolders.all().first().sourceKeys()
      val invalidated = blocked.filter { latest.rules[it] == decisions.rules[it] }.toSet()
      val applied = completed.filter { decisions.rules[it]?.action != OverlapAction.NewTracks }.toSet()
      latest.copy(
        pending = pending.values.filter {
          (it.sourceType to it.source) in live && it.id !in latest.ignored && it.id !in completed
        },
        approved = latest.approved - completed - rejected - invalidated,
        ignored = latest.ignored + retired,
        missing = remainingMissing,
        rules = latest.rules - invalidated - applied,
        merged = latest.merged - rejected,
      )
    }
  }

  private class LocatedBook(
    val file: CachedDocumentFile,
    val folderName: String,
    val source: CachedDocumentFile,
    val sourceType: FolderType,
  ) {
    suspend fun candidate(
      hidden: Set<String>,
      count: Int = file.audioFileCount(),
    ): ImportCandidate {
      val separate = if (file.isDirectory) file.previewBooks(FolderType.Root, hidden).size else null
      val authors = if (file.isDirectory) file.previewBooks(FolderType.Author, hidden).size else null
      val recommendation = when (val guess = file.guessBookMode()) {
        FolderType.Root -> if (separate == 0) FolderType.SingleFolder else guess
        FolderType.Author -> if (authors == 0) FolderType.SingleFolder else guess
        else -> guess
      }
      return ImportCandidate(
        file.uri.toString(), file.nameWithoutExtension(), folderName, file.isDirectory, count, source.uri.toString(), sourceType,
        recommendation, separate, authors,
      )
    }
  }

  private suspend fun scan(
    book: LocatedBook,
    forceReParse: Boolean,
    fileNameTitles: Boolean,
    previousBooks: PreviousBooks?,
    rule: ImportRule?,
    missing: MutableList<MissingAudio>,
  ): Boolean {
    val file = book.file
    val id = BookId(file.uri)
    val skipped = if (rule?.action == OverlapAction.NewTracks) rule.overlap.tracks.values.toSet() else emptySet()
    val parsed = chapterParser.parse(file, forceReParse, fileNameTitles, skipped)
    val chapters = parsed.chapters
    val existing = contentRepo.get(id)
    if (existing?.isActive == true) {
      val lost = existing.chapters - chapters.mapTo(mutableSetOf()) { it.id }
      if (lost.isNotEmpty()) {
        missing += existing.missingAudio(lost)
        // A provider can drop just the playing track while listing its siblings normally.
        // Never overwrite the saved playback position with the first track in that case.
        if (existing.currentChapter in lost &&
          (existing.positionInChapter > 0 || existing.lastPlayedAt != java.time.Instant.EPOCH)
        ) {
          return false
        }
      }
    }
    if (chapters.isEmpty() || (file is MergedBookFile && chapters.size != file.children.size)) return false
    val chapterIds = chapters.map { it.id }
    if (!chapterIds.fitIntoOneBook()) {
      Logger.e("Skipping $file, its ${chapters.size} chapters are too many for one book")
      return false
    }
    // Providers can return an empty subtree during a disconnect, even while adjacent folders still list.
    if (existing != null && !chapterIds.toHashSet().containsAll(existing.chapters) &&
      file.walk().any { it.isDirectory && (!it.childrenListed || it.children.isEmpty()) }
    ) {
      return false
    }
    val transfer = if (rule?.action == OverlapAction.Link) {
      val oldId = rule.overlap.previousId ?: return false
      val old = contentRepo.get(BookId(oldId)) ?: return false
      if (old.id == id || parsed.chapters.size != file.audioFileCount()) return false
      rule.overlap.validatedMove(old, chapters, chapterRepo) ?: return false
    } else {
      null
    }

    var completed = false
    audiobookFolders.whileConfigured(book.source.uri, book.sourceType) {
      // Excluding a book commits to this same store before deactivating its row. Serialize activation
      // with that decision, so neither a restart nor a concurrent removal can resurrect a hidden book.
      excludedBooksStore.updateData { excluded ->
        if (id.value in excluded) return@updateData excluded
        if (transfer?.sameBook?.id?.value in excluded) return@updateData excluded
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
        if (transfer != null) progressCarryOver.link(id, transfer)
        completed = true
        excluded
      }
    }
    return completed
  }
}

/** A read-only folder view, never used to open audio. Chapters keep their original document URIs. */
internal class MergedBookFile(
  override val uri: Uri,
  override val name: String,
  override val children: List<CachedDocumentFile>,
) : CachedDocumentFile by children.first() {
  override val isFile: Boolean = false
  override val isDirectory: Boolean = true
  override val childrenListed: Boolean = true
}
