package voice.features.playbackScreen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import voice.core.data.ChapterId
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.RealCachedDocumentFileFactory
import voice.core.strings.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

private const val MAX_LRC_BYTES = 4 * 1024 * 1024

internal class CaptionDocument(
  val audioName: String,
  val captionName: String? = null,
  val cues: List<CaptionCue> = emptyList(),
  val error: Int? = null,
)

private fun Context.documentName(uri: Uri): String {
  if (uri.scheme == "file") return uri.path?.let { File(it).name }.orEmpty()
  if (uri.scheme == "content") {
    try {
      contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0)?.let { return it }
      }
    } catch (_: RuntimeException) {
      // Providers can allow reading without implementing metadata queries.
    }
  }
  return uri.lastPathSegment.orEmpty().substringAfterLast('/')
}

internal suspend fun loadLocalCaptions(
  context: Context,
  chapter: ChapterId,
  manualUri: String?,
  persistGrant: Boolean = false,
): CaptionDocument = withContext(Dispatchers.IO) {
  val audio = chapter.value.toUri()
  val audioName = context.documentName(audio)
  var source: String? = null
  fun failed(reason: Int) = CaptionDocument(audioName, source, error = reason)
  try {
    val uri = when {
      manualUri != null -> {
        val chosen = manualUri.toUri()
        if (chosen.scheme != "content" || chosen.authority.isNullOrBlank() || manualUri.length > 8192) {
          return@withContext failed(R.string.caption_grant_lost)
        }
        if (!persistGrant && context.contentResolver.persistedUriPermissions.none { it.uri == chosen && it.isReadPermission }) {
          source = chosen.lastPathSegment.orEmpty().substringAfterLast('/')
          return@withContext failed(R.string.caption_grant_lost)
        }
        chosen
      }
      audio.scheme == "file" -> {
        val file = audio.path?.let(::File) ?: return@withContext failed(R.string.caption_missing)
        val sibling = file.parentFile?.listFiles()?.filter { it.isFile }
          ?.firstOrNull { matchesSidecar(file.name, it.name) }
        sibling?.let(Uri::fromFile)
      }
      audio.scheme == "content" && !DocumentsContract.isTreeUri(audio) -> {
        return@withContext failed(R.string.caption_single_file)
      }
      audio.scheme == "content" -> findSidecar(context, audio)
      else -> null
    } ?: return@withContext failed(R.string.caption_missing)
    source = context.documentName(uri)
    val input = context.contentResolver.openInputStream(uri) ?: return@withContext failed(R.string.caption_unavailable)
    val bytes = input.use { it.readSubtitle() } ?: return@withContext failed(R.string.caption_too_large)
    val cues = parseLrc(decodeLrc(bytes))
    if (cues.none { it.text.isNotBlank() }) return@withContext failed(R.string.caption_invalid)
    if (persistGrant && manualUri != null) {
      context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    CaptionDocument(audioName, source, cues)
  } catch (e: CancellationException) {
    throw e
  } catch (_: SecurityException) {
    failed(R.string.caption_grant_lost)
  } catch (_: Exception) {
    // A missing file, revoked grant or unavailable document provider must never interrupt playback.
    failed(R.string.caption_unavailable)
  }
}

private fun matchesSidecar(
  audio: String,
  other: String,
): Boolean = other.equals(audio.substringBeforeLast('.') + ".lrc", ignoreCase = true)

private suspend fun findSidecar(
  context: Context,
  audio: Uri,
): Uri? {
  if (!DocumentsContract.isTreeUri(audio)) return null
  val factory = RealCachedDocumentFileFactory(context)
  val target = DocumentsContract.getDocumentId(audio)
  val parent = try {
    DocumentsContract.findDocumentPath(context.contentResolver, audio)?.path?.dropLast(1)?.lastOrNull()
  } catch (_: UnsupportedOperationException) {
    null
  }
  fun directory(id: String) = factory.create(DocumentsContract.buildDocumentUriUsingTree(audio, id))
  fun sibling(
    children: List<CachedDocumentFile>,
    track: CachedDocumentFile,
  ): Uri? {
    val name = track.name ?: return null
    return children.firstOrNull { it.isFile && it.name?.let { other -> matchesSidecar(name, other) } == true }?.uri
  }
  if (parent != null) {
    val children = directory(parent).children
    val track = children.firstOrNull { DocumentsContract.getDocumentId(it.uri) == target } ?: return null
    return sibling(children, track)
  }
  // Providers without path discovery can still expose opaque document IDs through the granted tree.
  val pending = ArrayDeque<CachedDocumentFile>()
  val seen = mutableSetOf<Uri>()
  pending.add(directory(DocumentsContract.getTreeDocumentId(audio)))
  while (pending.isNotEmpty()) {
    currentCoroutineContext().ensureActive()
    val folder = pending.removeLast()
    if (!seen.add(folder.uri)) continue
    val children = folder.children
    val track = children.firstOrNull { DocumentsContract.getDocumentId(it.uri) == target }
    if (track != null) return sibling(children, track)
    children.filterTo(pending) { it.isDirectory }
  }
  return null
}

private suspend fun InputStream.readSubtitle(): ByteArray? {
  val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
  val output = ByteArrayOutputStream()
  while (true) {
    currentCoroutineContext().ensureActive()
    val count = read(buffer)
    if (count < 0) return output.toByteArray()
    if (output.size() + count > MAX_LRC_BYTES) return null
    output.write(buffer, 0, count)
  }
}
