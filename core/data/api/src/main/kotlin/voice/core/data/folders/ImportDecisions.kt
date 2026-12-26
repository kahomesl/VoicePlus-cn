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
  val overlap: AudioOverlap? = null,
) {
  public fun countFor(mode: FolderType): Int? = when (mode) {
    FolderType.SingleFile, FolderType.SingleFolder -> 1
    FolderType.Root -> separateCount
    FolderType.Author -> authorCount
  }
}

/** A match suggested to the listener. Paths here are document URIs, never display names. */
@Serializable
public data class AudioOverlap(
  val title: String,
  val matched: Int,
  val previousId: String?,
  val chapter: String,
  val positionMs: Long,
  val tracks: Map<String, String>,
  val moved: Boolean,
  val files: List<String>,
)

@Serializable
public enum class OverlapAction {
  Separate,
  NewTracks,
  Link,
}

@Serializable
public data class ImportRule(
  val action: OverlapAction,
  val overlap: AudioOverlap,
)

@Serializable
public data class MissingAudio(
  val bookId: String,
  val name: String,
  val count: Int,
  val first: String,
)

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
  val missing: List<MissingAudio> = emptyList(),
  val rules: Map<String, ImportRule> = emptyMap(),
) {
  public fun approveBooks(ids: Set<String>): ImportDecisions = copy(
    approved = approved + ids,
    ignored = ignored - ids,
    groups = groups - ids,
  )
}
