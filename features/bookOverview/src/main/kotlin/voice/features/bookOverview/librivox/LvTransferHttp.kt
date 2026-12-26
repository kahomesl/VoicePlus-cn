package voice.features.bookOverview.librivox

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import voice.core.data.guardOffline
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.coroutineContext

private val audioClient by lazy {
  OkHttpClient.Builder()
    .guardOffline()
    .followRedirects(false)
    .followSslRedirects(false)
    .build()
}

internal fun lvAudioUrl(raw: String): HttpUrl {
  val url = raw.toHttpUrl()
  require(url.host == "archive.org" || url.host.endsWith(".archive.org"))
  require(url.username.isEmpty() && url.password.isEmpty())
  require(url.port == HttpUrl.defaultPort(url.scheme))
  return url.newBuilder().scheme("https").port(443).build()
}

internal class LvLinkExpired : IOException()

internal fun File.isStagedLvChapter(): Boolean = isFile && length() >= 128L

private class TemporaryServerError(code: Int) : IOException("Audio HTTP $code")

private val contentRange = Regex("""bytes (\d+)-(\d+)/(\d+)""", RegexOption.IGNORE_CASE)

/** Keep partially received data only if a strong validator allows a safe If-Range request. */
internal suspend fun downloadLvChapter(
  raw: String,
  target: File,
  calls: Call.Factory = audioClient,
  capacity: Long = Long.MAX_VALUE,
  progress: suspend (Double) -> Unit,
): Unit = withContext(Dispatchers.IO) {
  if (target.isStagedLvChapter()) return@withContext
  val directory = requireNotNull(target.parentFile)
  if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create staging directory")
  val partial = File(directory, target.name + ".part")
  val metadata = File(directory, target.name + ".resume")
  // Existing bytes are already allocated. Share one budget across all attempts, including chunked responses.
  val existing = partial.length()
  val limit = (capacity.coerceAtMost(Long.MAX_VALUE - existing) + existing - 2_000_000L).coerceAtLeast(0L)
  var retries = 0
  while (true) {
    ensureActive()
    try {
      downloadAttempt(raw, partial, metadata, calls, limit, progress)
      break
    } catch (error: IOException) {
      val transient = error is TemporaryServerError || error is SocketException || error is SocketTimeoutException ||
        error is UnknownHostException || error is EOFException || error is ProtocolException
      if (!transient || retries >= 2) throw error
      // Re-read the on-disk offset and validator after each interruption, including a network handover.
      retries++
      delay(500L * retries)
    }
  }
  ensureActive()
  if (!partial.renameTo(target)) throw IOException("Cannot finish staging audio")
  metadata.delete()
}

private suspend fun downloadAttempt(
  raw: String,
  partial: File,
  metadata: File,
  calls: Call.Factory,
  limit: Long,
  progress: suspend (Double) -> Unit,
) {
  val old = if (metadata.isFile) metadata.readLines() else emptyList()
  val validator = old.getOrNull(1)?.takeIf { old.firstOrNull() == raw && it.isNotBlank() }
  var start = if (validator == null) 0L else partial.length()
  var url = lvAudioUrl(raw)
  repeat(8) {
    coroutineContext.ensureActive()
    val request = Request.Builder()
      .url(url)
      .header("Accept-Encoding", "identity")
      .apply {
        if (start > 0 && validator != null) {
          header("Range", "bytes=$start-")
          header("If-Range", validator)
        }
      }
      .build()
    val done = supervisorScope {
      val call = calls.newCall(request)
      val transfer = async {
        call.execute().use { response ->
          when {
            response.isRedirect -> {
              val location = requireNotNull(response.header("Location"))
              url = lvAudioUrl(requireNotNull(url.resolve(location)).toString())
              false
            }
            start > 0 && (response.code == 416 || (response.code == 206 && !response.matchesResume(start, validator))) -> {
              start = 0L
              false
            }
            response.code in listOf(403, 404, 410) -> throw LvLinkExpired()
            response.code in listOf(408, 500, 502, 503, 504) && response.header("Retry-After") == null ->
              throw TemporaryServerError(response.code)
            response.code == 200 || response.code == 206 -> {
              copyResponse(response, partial, metadata, raw, start, limit, progress)
              true
            }
            else -> throw IOException("Audio HTTP ${response.code}")
          }
        }
      }
      try {
        transfer.await()
      } finally {
        call.cancel()
      }
    }
    if (done) return
  }
  throw IOException("Too many audio redirects")
}

private fun Response.matchesResume(
  start: Long,
  validator: String?,
): Boolean {
  if (validator == null || rangeTotal(start) == null) return false
  val field = if (validator.endsWith(" GMT")) "Last-Modified" else "ETag"
  return header(field)?.let { it == validator } ?: true
}

private fun Response.rangeTotal(start: Long): Long? {
  val match = contentRange.matchEntire(header("Content-Range").orEmpty()) ?: return null
  val first = match.groupValues[1].toLongOrNull() ?: return null
  val last = match.groupValues[2].toLongOrNull() ?: return null
  val total = match.groupValues[3].toLongOrNull() ?: return null
  val length = body.contentLength()
  return total.takeIf { first == start && first <= last && last == total - 1 && (length < 0 || length == total - first) }
}

private suspend fun copyResponse(
  response: Response,
  partial: File,
  metadata: File,
  url: String,
  start: Long,
  limit: Long,
  progress: suspend (Double) -> Unit,
) {
  val append = response.code == 206 && start > 0L
  val expected = if (response.code == 206) requireNotNull(response.rangeTotal(start)) else response.body.contentLength()
  val mime = response.body.contentType()
  require(mime == null || mime.type == "audio" || mime.subtype == "octet-stream")
  var received = if (append) start else 0L
  if (expected > limit) throw IOException("ENOSPC")
  FileOutputStream(partial, append).use { output ->
    if (!append) {
      val stamp = response.header("ETag")?.takeUnless { it.startsWith("W/") } ?: response.header("Last-Modified").orEmpty()
      metadata.writeText("$url\n$stamp")
    }
    val input = response.body.byteStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
      coroutineContext.ensureActive()
      val count = input.read(buffer)
      if (count == -1) break
      if (received + count > limit) throw IOException("ENOSPC")
      output.write(buffer, 0, count)
      received += count
      progress(if (expected > 0L) received.toDouble() / expected else 0.0)
    }
  }
  if (expected >= 0L && received != expected) throw EOFException("Incomplete audio")
  val mp3 = FileInputStream(partial).use { audio ->
    val first = audio.read()
    val second = audio.read()
    (first == 0x49 && second == 0x44 && audio.read() == 0x33) || (first == 0xff && second >= 0xe0)
  }
  if (!mp3 || received < 128L) {
    partial.delete()
    metadata.delete()
    throw IllegalArgumentException("Invalid MP3 file")
  }
}
