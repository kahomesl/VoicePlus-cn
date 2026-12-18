package voice.features.bookOverview.librivox

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import voice.core.data.BookId
import voice.core.data.folders.AudiobookFolders
import voice.core.data.folders.FolderType
import voice.core.data.repo.BookRepository
import voice.core.scanner.MediaScanTrigger
import voice.navigation.Navigator
import java.io.File
import voice.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface LvGraph {
  val lvImporter: LvImporter
  val lvNavigator: Navigator
}

@SingleIn(AppScope::class)
@Inject
class LvImporter(
  private val context: Context,
  private val folders: AudiobookFolders,
  private val trigger: MediaScanTrigger,
  private val books: BookRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val prefs = context.getSharedPreferences("lv-destination", Context.MODE_PRIVATE)
  val active = MutableStateFlow<Int?>(null)
  val result = MutableStateFlow<Int?>(null)

  fun destination(): Uri? = prefs.getString("directory", null)?.toUri()

  internal suspend fun exists(job: LvJob): Boolean = books.get(BookId(job.uri))?.content?.isActive == true

  internal fun add(
    job: LvJob,
    tree: Uri,
  ) {
    if (!active.compareAndSet(null, job.book.id)) return
    scope.launch {
      try {
        publish(job, tree)
        result.value = StringsR.string.lv_added
      } catch (error: CancellationException) {
        throw error
      } catch (_: InvalidFolder) {
        result.value = StringsR.string.lv_folder_invalid
      } catch (_: Exception) {
        result.value = StringsR.string.lv_add_error
      } finally {
        active.value = null
      }
    }
  }

  private class InvalidFolder : Exception()

  private suspend fun publish(
    job: LvJob,
    tree: Uri,
  ) {
    val files = LvTransfers.files(job.book.id)
    check(files.isNotEmpty() && files.all { it.isStagedLvChapter() })
    val parent = DocumentFile.fromTreeUri(context, tree) ?: throw InvalidFolder()
    val roots = folders.all().first()
    val known = roots[FolderType.Root].orEmpty().any { it.uri == tree }
    val name = DocumentsContract.getTreeDocumentId(tree)
    // A process exit between publishing and registering the folder leaves just our previous copy in it.
    val key = "published-" + job.key
    val previous = prefs.getString(key, null)?.toUri()?.takeIf {
      it.authority == tree.authority && DocumentsContract.getTreeDocumentId(it) == name &&
        DocumentFile.fromSingleUri(context, it)?.exists() == true
    }
    if (!known && (
        parent.listFiles().any { it.uri != previous } || roots.values.flatten().any {
          val uri = it.uri
          uri.authority == tree.authority && DocumentsContract.isTreeUri(uri) &&
            (name + "/").startsWith(DocumentsContract.getTreeDocumentId(uri) + "/")
        }
        )
    ) {
      throw InvalidFolder()
    }
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    context.contentResolver.takePersistableUriPermission(tree, flags)
    if (!parent.canWrite() || !parent.isDirectory) throw InvalidFolder()
    // Keep a completed publication across scanner failures and process death. Never replace a user file.
    val document = previous ?: copyBook(parent, job, files).also { uri ->
      prefs.persistTransfer {
        putString(key, uri.toString())
        putString("directory", tree.toString())
      }
    }
    val id = document.toString()
    folders.add(tree, FolderType.Root, approvedBooks = setOf(id))
    val attached = withTimeoutOrNull(12000) {
      folders.all().first { sources -> sources[FolderType.Root].orEmpty().any { it.uri == tree } }
    }
    check(attached != null)
    // add() serializes approvals asynchronously. Wait for the actual active row, not just a scan request.
    check(trigger.scanChangesAndAwait())
    val book = withTimeoutOrNull(30000) {
      books.flow(BookId(id)).first { it?.content?.isActive == true && it.chapters.size == files.size }
    }
    check(book != null)
    LvTransfers.imported(job.book.id, id)
    prefs.edit { remove(key) }
  }

  private fun copyBook(
    parent: DocumentFile,
    job: LvJob,
    files: List<File>,
  ): Uri {
    val temporary = checkNotNull(parent.createDirectory(".voice-lv-" + job.key))
    try {
      for (file in files) {
        val child = checkNotNull(temporary.createFile("audio/mpeg", file.nameWithoutExtension))
        val output = checkNotNull(context.contentResolver.openOutputStream(child.uri))
        val size = output.use { out -> file.inputStream().use { it.copyTo(out) } }
        check(size == file.length() && child.length() == size)
      }
      val title = job.book.title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
        .trim(' ', '.').take(65).trimEnd { it.isHighSurrogate() }.ifBlank { "LibriVox " + job.book.id }
      val name = if (parent.findFile(title) == null) title else "$title (LibriVox " + job.book.id + ")"
      check(temporary.renameTo(name))
      return temporary.uri
    } catch (error: Exception) {
      // Only this freshly created, private-to-the-job staging folder can be discarded.
      try {
        if (!temporary.delete()) error.addSuppressed(IllegalStateException("Staging cleanup failed"))
      } catch (cleanup: Exception) {
        error.addSuppressed(cleanup)
      }
      throw error
    }
  }
}
