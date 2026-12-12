package voice.core.data.folders

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import voice.core.data.isAudioFile
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.nameWithoutExtension
import voice.core.documentfile.walk

public data class PreviewBook(
  val id: String,
  val name: String,
  val author: String?,
  val fileCount: Int,
)

/**
 * Guesses how the books in this folder are organized, looking at its first two levels:
 * - Only folders like "CD 1" and "CD 2", or mostly loose chapter files: one book.
 * - Mostly folders that hold several books (book folders or whole-book files): authors (or series).
 * - Otherwise: a library where every folder or audiobook file is a book.
 */
public suspend fun CachedDocumentFile.guessBookMode(): FolderType {
  if (isFile) return FolderType.SingleFile
  val folders = audioFolders()
  if (folders.isNotEmpty() && folders.all { it.isPartFolder() }) {
    return FolderType.SingleFolder
  }
  val (wholeBooks, chapters) = audioFiles().partition { it.looksLikeWholeBook() }
  if (chapters.size > folders.size + wholeBooks.size) {
    return FolderType.SingleFolder
  }
  val authorFolders = folders.count { it.looksLikeAuthor() }
  return if (authorFolders * 2 > folders.size) FolderType.Author else FolderType.Root
}

/**
 * The books the scanner adds from this folder in the given [mode], mirroring MediaScanner: its
 * [excludedIds] are left out, as the scan skips them.
 */
public suspend fun CachedDocumentFile.previewBooks(
  mode: FolderType,
  excludedIds: Set<String> = emptySet(),
): List<PreviewBook> {
  return bookFiles(mode).mapNotNull { (file, author) ->
    currentCoroutineContext().ensureActive()
    val id = file.uri.toString()
    if (id in excludedIds) return@mapNotNull null
    val count = file.countAudioFiles()
    if (count == 0) return@mapNotNull null
    PreviewBook(id = id, name = file.nameWithoutExtension(), author = author, fileCount = count)
  }
}

// Guessing a folder's structure only needs the first playable file in each subtree.
private suspend fun CachedDocumentFile.countAudioFiles(limit: Int = Int.MAX_VALUE): Int {
  var count = 0
  val context = currentCoroutineContext()
  for (file in walk()) {
    context.ensureActive()
    if (file.isAudioFile()) {
      count++
      if (count == limit) break
    }
  }
  return count
}

private fun CachedDocumentFile.audioFiles(): List<CachedDocumentFile> = children.filter { it.isAudioFile() }

private suspend fun CachedDocumentFile.audioFolders(): List<CachedDocumentFile> {
  return children.filter { it.isDirectory && it.countAudioFiles(limit = 1) > 0 }
}

// an author folder holds several books, as book folders or whole-book files, but no loose chapters
private suspend fun CachedDocumentFile.looksLikeAuthor(): Boolean {
  val (wholeBooks, chapters) = audioFiles().partition { it.looksLikeWholeBook() }
  return chapters.isEmpty() && (wholeBooks.size > 1 || audioFolders().any { !it.isPartFolder() })
}

// An m4b or a very large file is a whole book, unless it is named like a part of one, as in a book
// split into "Chapter 01.m4b", "Chapter 02.m4b".
private fun CachedDocumentFile.looksLikeWholeBook(): Boolean {
  val bookSized = name.orEmpty().endsWith(".m4b", ignoreCase = true) || length > WHOLE_BOOK_MIN_BYTES
  return bookSized && !partFileName.matches(nameWithoutExtension().trim())
}

private fun CachedDocumentFile.isPartFolder(): Boolean = partFolderName.matches(name.orEmpty().trim())

// "CD 1", "Disc 02", "My Book - CD2", "Part 3", "Teil 1", "Vol. 2" or just "01"
private val partFolderName = Regex(
  """(?i)^((.*[\s._-])?(cd|disc|disk|tape|side)|part|teil|vol\.?|volume)?[\s._-]*\d{1,3}$""",
)

// "01", "Chapter 01", "Track 3", "My Book - Part 2", "Kapitel 4", but not "Harry Potter 1"
private val partFileName = Regex(
  """(?i)^((.*[\s._-])?(chapter|chap|ch|track|part|teil|kapitel|cd|disc|disk))?[\s._-]*\d{1,3}$""",
)

private const val WHOLE_BOOK_MIN_BYTES = 200_000_000L
