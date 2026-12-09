package voice.core.data.folders

import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.nameWithoutExtension

/** Book roots and optional author directory, shared by the picker, discovery and review. */
public fun CachedDocumentFile.bookFiles(mode: FolderType): List<Pair<CachedDocumentFile, String?>> = when (mode) {
  FolderType.SingleFile, FolderType.SingleFolder -> listOf(this to null)
  FolderType.Root -> children.map { it to null }
  FolderType.Author -> children.flatMap { author ->
    if (author.isFile) listOf(author to null) else author.children.map { it to author.nameWithoutExtension() }
  }
}
