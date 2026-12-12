package voice.core.data.folders

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import voice.core.data.BookId
import voice.core.documentfile.CachedDocumentFile

public interface AudiobookFolders {
  /** The picker approved more books without changing the configured folders. */
  public val importsRequested: Flow<Unit> get() = emptyFlow()

  /** The configured folders VoicePlus may open. */
  public fun all(): Flow<Map<FolderType, List<DocumentFileWithUri>>>

  /** Configured folders whose access is gone, like a removed SD card or a provider that was reinstalled. */
  public fun withoutAccess(): Flow<Map<FolderType, List<Uri>>>

  public fun add(
    uri: Uri,
    type: FolderType,
    approvedBooks: Set<String> = emptySet(),
  )

  public fun remove(
    uri: Uri,
    folderType: FolderType,
  )

  public suspend fun hasAnyFolders(): Boolean

  /** Whether the configured roots include this book, using its document URI. */
  public suspend fun isManaged(bookId: BookId): Boolean

  /** Serialize a book write with removal of its folder. */
  public suspend fun whileConfigured(
    source: Uri,
    type: FolderType,
    action: suspend () -> Unit,
  )
}

public data class DocumentFileWithUri(
  val documentFile: CachedDocumentFile,
  val uri: Uri,
)
