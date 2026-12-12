package voice.features.playbackScreen

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import voice.core.data.ChapterId
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.RealCachedDocumentFileFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

private const val MAX_LRC_BYTES = 4 * 1024 * 1024

internal suspend fun loadLocalCaptions(
  context: Context,
  chapter: ChapterId,
): List<CaptionCue> = withContext(Dispatchers.IO) {
  try {
    val audio = chapter.value.toUri()
    val uri = when (audio.scheme) {
      "file" -> {
        val file = audio.path?.let(::File) ?: return@withContext emptyList()
        val sibling = file.parentFile?.listFiles()?.filter { it.isFile }
          ?.firstOrNull { matchesSidecar(file.name, it.name) }
        sibling?.let(Uri::fromFile)
      }
      "content" -> findSidecar(context, audio)
      else -> null
    } ?: return@withContext emptyList()
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readSubtitle() }
    if (bytes == null) emptyList() else parseLrc(decodeLrc(bytes))
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    // A missing file, revoked grant or unavailable document provider must never interrupt playback.
    emptyList()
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
