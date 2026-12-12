package voice.core.data.folders

import kotlinx.serialization.Serializable

@Serializable
public data class ImportCandidate(
  val id: String,
  val name: String,
  val folderName: String,
  val isDirectory: Boolean,
  val fileCount: Int,
  val source: String,
  val sourceType: FolderType,
  val recommended: FolderType = if (isDirectory) FolderType.SingleFolder else FolderType.SingleFile,
  val separateCount: Int? = null,
  val authorCount: Int? = null,
) {
  public fun countFor(mode: FolderType): Int? = when (mode) {
    FolderType.SingleFile, FolderType.SingleFolder -> 1
    FolderType.Root -> separateCount
    FolderType.Author -> authorCount
  }
}

/** The exact documents selected by the listener. Never expand to the parent directory. */
@Serializable
public data class MergedFiles(
  val source: String,
  val sourceType: FolderType,
  val title: String,
  val members: List<String>,
)

/** Decisions are keyed by the same document URI as the book. Approvals survive interrupted scans. */
@Serializable
public data class ImportDecisions(
  val pending: List<ImportCandidate> = emptyList(),
  val approved: Set<String> = emptySet(),
  val ignored: Set<String> = emptySet(),
  val groups: Map<String, FolderType> = emptyMap(),
  val merged: Map<String, MergedFiles> = emptyMap(),
) {
  public fun approveBooks(ids: Set<String>): ImportDecisions = copy(
    approved = approved + ids,
    ignored = ignored - ids,
    groups = groups - ids,
  )
}
