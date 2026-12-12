package voice.core.scanner

import android.content.Context
import android.net.Uri
import dev.zacsweers.metro.Inject
import voice.core.data.Book
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.Chapter
import voice.core.data.repo.BookContentRepo
import voice.core.data.toUri
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.CachedDocumentFileFactory
import voice.core.logging.api.Logger
import java.time.Instant

@Inject
internal class BookParser(
  private val context: Context,
  private val contentRepo: BookContentRepo,
  private val mediaAnalyzer: MediaAnalyzer,
  private val fileFactory: CachedDocumentFileFactory,
) {

  suspend fun parseAndStore(
    chapters: List<Chapter>,
    file: CachedDocumentFile,
    firstChapterMetadata: Metadata? = null,
    forceReParse: Boolean = false,
    fileNameTitles: Boolean = false,
  ): BookContent {
    val id = BookId(file.uri)
    val existing = contentRepo.get(id)
    // A null synopsis means the book predates synopses: read its files once more to pick one up.
    if (existing != null && !forceReParse && existing.synopsis != null) {
      return existing
    }

    val analyzed = firstChapterMetadata ?: mediaAnalyzer.analyze(fileFactory.create(chapters.first().id.toUri()))
    // Keep the last readable tags if the provider temporarily fails to open this file.
    if (existing != null && analyzed == null) return existing
    val parsed = parse(chapters, id, analyzed, file, fileNameTitles).let {
      if (file is MergedBookFile) it.copy(name = file.name, nameOverridden = true) else it
    }

    // When re-parsing an existing book (e.g. after switching the title source), only the
    // metadata derived from tags/file names is refreshed. Playback-related state such as the
    // position, speed and added/last-played timestamps is preserved. The one-time synopsis
    // look-up for books from before synopses changes nothing else.
    val content = if (existing != null) {
      contentRepo.update(id) { current ->
        if (!forceReParse) return@update current.copy(synopsis = parsed.synopsis)
        current.copy(
          author = parsed.author,
          name = if (current.nameOverridden) current.name else parsed.name,
          genre = parsed.genre,
          narrator = parsed.narrator,
          series = parsed.series,
          part = parsed.part,
          synopsis = parsed.synopsis,
        )
      } ?: parsed.also { contentRepo.put(it) }
    } else {
      parsed.also { contentRepo.put(it) }
    }
    return content
  }

  fun parse(
    chapters: List<Chapter>,
    id: BookId,
    analyzed: Metadata?,
    file: CachedDocumentFile,
    fileNameTitles: Boolean = false,
  ): BookContent {
    return BookContent(
      id = id,
      isActive = true,
      addedAt = Instant.now(),
      author = analyzed?.artist,
      lastPlayedAt = Instant.EPOCH,
      name = if (fileNameTitles) {
        file.bookName()
      } else {
        analyzed?.album ?: analyzed?.title?.takeIf { file.isFile } ?: file.bookName()
      },
      playbackSpeed = 1F,
      skipSilence = false,
      chapters = chapters.map { it.id },
      positionInChapter = 0L,
      currentChapter = chapters.first().id,
      cover = null,
      gain = 0F,
      genre = analyzed?.genre,
      narrator = analyzed?.narrator,
      series = analyzed?.series,
      part = analyzed?.part,
      // Empty, not null, once looked for: a synopsis file beside the audio wins over the tags.
      synopsis = file.synopsisFile() ?: analyzed?.synopsis ?: "",
    ).also {
      validateIntegrity(it, chapters)
    }
  }

  /** The text of a desc.txt or description.txt in a folder book, as audiobook managers write them. */
  private fun CachedDocumentFile.synopsisFile(): String? {
    if (!isDirectory) return null
    val file = children.firstOrNull { it.isFile && it.name?.lowercase() in SYNOPSIS_FILES && it.length in 1..MAX_SYNOPSIS_BYTES }
      ?: return null
    return try {
      context.contentResolver.openInputStream(file.uri)?.use { it.readBytes().decodeToString() }
        ?.removePrefix("\uFEFF")?.trim()?.takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
      Logger.w(e, "Could not read ${file.uri}")
      null
    }
  }

  private fun CachedDocumentFile.bookName(): String {
    val fileName = name
    return if (fileName == null) {
      uri.toString()
        .removePrefix("/storage/emulated/0/")
        .removePrefix("/storage/emulated/")
        .removePrefix("/storage/")
        .also {
          Logger.w("Could not parse fileName from $this. Fallback to $it")
        }
    } else {
      if (isFile) {
        fileName.substringBeforeLast(".")
      } else {
        fileName
      }
    }
  }
}

internal fun validateIntegrity(
  content: BookContent,
  chapters: List<Chapter>,
) {
  // the init block performs integrity validation
  @Suppress("RETURN_VALUE_NOT_USED")
  Book(content, chapters)
}

internal fun Uri.filePath(): String? {
  return pathSegments.lastOrNull()
    ?.dropWhile { it != ':' }
    ?.removePrefix(":")
}

private val SYNOPSIS_FILES = setOf("desc.txt", "description.txt")
private const val MAX_SYNOPSIS_BYTES = 64 * 1024L
