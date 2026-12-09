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
)

/** Decisions are keyed by the same document URI as the book. Approvals survive interrupted scans. */
@Serializable
public data class ImportDecisions(
  val pending: List<ImportCandidate> = emptyList(),
  val approved: Set<String> = emptySet(),
  val ignored: Set<String> = emptySet(),
  val groups: Map<String, FolderType> = emptyMap(),
) {
  public fun approveBooks(ids: Set<String>): ImportDecisions = copy(
    approved = approved + ids,
    ignored = ignored - ids,
    groups = groups - ids,
  )
}
