package voice.core.scanner

import androidx.core.net.toUri
import voice.core.data.BookContent
import voice.core.data.Chapter
import voice.core.data.ChapterId
import voice.core.data.folders.AudioOverlap
import voice.core.data.folders.MissingAudio
import voice.core.data.isAudioFile
import voice.core.data.repo.ChapterRepo
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.walk

/** Document identity survives a change from a single-file grant to a parent tree grant. */
internal class ImportOverlap(
  library: List<BookContent>,
  private val scanned: Set<String>,
  private val chapters: ChapterRepo,
) {
  private val owners = library.flatMap { book -> book.chapters.map { it.key() to book } }
    .groupBy({ it.first }, { it.second })
  private val unavailable = library.filter { it.id.value !in scanned }
  private var bySizes: Map<List<Long>, List<BookContent>>? = null

  // Size is a suggestion for an explicit relink, never authorization. Equal-length tracks
  // within one book cannot be mapped by size alone, so require distinct filenames there.
  private suspend fun missingBySize(): Map<List<Long>, List<BookContent>> {
    bySizes?.let { return it }
    return unavailable.mapNotNull { book ->
      val sizes = book.chapters.map { chapters.get(it)?.fileSize ?: 0L }
      if (sizes.any { it <= 0L }) null else sizes.sorted() to book
    }.groupBy({ it.first }, { it.second }).also { bySizes = it }
  }

  suspend fun review(
    file: CachedDocumentFile,
    checkMoved: Boolean,
  ): AudioOverlap? {
    val audio = file.walk().filter { it.isAudioFile() }.toList()
    if (audio.isEmpty()) return null
    val byKey = audio.associateBy { it.uri.documentKey() }
    val matches = byKey.keys.flatMap { owners[it].orEmpty() }.distinctBy { it.id }
    if (matches.isNotEmpty()) {
      if (!checkMoved && matches.none { it.id.value in scanned }) return null
      val paths = matches.flatMap { it.chapters }
        .mapNotNull { id -> byKey[id.key()]?.let { id.value to it.uri.toString() } }.toMap()
      val single = matches.singleOrNull()
      val link = single?.takeIf { book ->
        book.chapters.size == paths.size && paths.values.toSet().size == paths.size &&
          book.chapters.all { id ->
            val old = chapters.get(id) ?: return@all false
            val size = byKey.getValue(id.key()).length
            old.fileSize <= 0 || size <= 0 || old.fileSize == size
          }
      }
      return suggestion(matches, link, paths, false, audio)
    }

    if (!checkMoved || audio.any { it.length <= 0L }) return null
    val missing = missingBySize()[audio.map { it.length }.sorted()]?.singleOrNull() ?: return null
    val bySize = audio.groupBy { it.length }
    val paths = mutableMapOf<String, String>()
    for (id in missing.chapters) {
      val old = chapters.get(id) ?: return null
      val possible = bySize[old.fileSize] ?: return null
      val match = possible.singleOrNull() ?: possible.singleOrNull { it.name == id.fileName() } ?: return null
      paths[id.value] = match.uri.toString()
    }
    if (paths.values.toSet().size != audio.size) return null
    return suggestion(listOf(missing), missing, paths, true, audio)
  }

  private suspend fun suggestion(
    matches: List<BookContent>,
    link: BookContent?,
    paths: Map<String, String>,
    moved: Boolean,
    audio: List<CachedDocumentFile>,
  ): AudioOverlap {
    val matching = paths.values.toSet()
    return AudioOverlap(
      title = matches.joinToString(" · ", limit = 3) { it.name },
      matched = matching.size,
      previousId = link?.id?.value,
      chapter = link?.let { chapters.get(it.currentChapter)?.name ?: it.currentChapter.fileName() }.orEmpty(),
      positionMs = link?.positionInChapter ?: 0,
      tracks = paths,
      moved = moved,
      files = audio.filter { it.uri.toString() in matching }.take(3).mapNotNull { it.name },
    )
  }
}

private fun ChapterId.key(): String = value.toUri().documentKey()

private fun ChapterId.fileName(): String = value.toUri().lastPathSegment?.substringAfterLast('/').orEmpty()

internal fun BookContent.missingAudio(ids: List<ChapterId> = chapters): MissingAudio =
  MissingAudio(id.value, name, ids.size, ids.first().fileName())

internal suspend fun AudioOverlap.validatedMove(
  old: BookContent,
  incoming: List<Chapter>,
  chapters: ChapterRepo,
): Predecessors? {
  if (old.id.value != previousId || old.chapters.map { it.value }.toSet() != tracks.keys) return null
  val incomingById = incoming.associateBy { it.id.value }
  val mapped = old.chapters.associateWith { id ->
    val previous = chapters.get(id) ?: return null
    val next = incomingById[tracks[id.value]] ?: return null
    if (previous.duration != next.duration || (previous.fileSize > 0 && next.fileSize > 0 && previous.fileSize != next.fileSize)) {
      return null
    }
    next.id
  }
  if (mapped.values.toSet().size != mapped.size) return null
  return Predecessors(listOf(old), mapped, old)
}
