package voice.features.folderPicker.selectType

import voice.core.data.folders.guessBookMode
import voice.core.data.folders.previewBooks
import voice.core.documentfile.CachedDocumentFile

internal suspend fun CachedDocumentFile.guessFolderMode(): FolderMode {
  val guess = guessBookMode()
  return FolderMode.entries.firstOrNull { it.toFolderType() == guess } ?: FolderMode.SingleBook
}

internal suspend fun CachedDocumentFile.books(
  mode: FolderMode,
  excludedIds: Set<String> = emptySet(),
): List<SelectFolderTypeViewState.Book> {
  return previewBooks(mode.toFolderType(), excludedIds).map { book ->
    SelectFolderTypeViewState.Book(name = book.name, author = book.author, fileCount = book.fileCount, id = book.id)
  }
}
