package voice.features.bookOverview.librivox

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

private val audioClient by lazy {
  OkHttpClient.Builder()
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

/** Keep partially received data only if a strong validator allows a safe If-Range request. */
internal suspend fun downloadLvChapter(
  raw: String,
  target: File,
  calls: Call.Factory = audioClient,
  capacity: Long = Long.MAX_VALUE,
  progress: suspend (Double) -> Unit,
): Unit = withContext(Dispatchers.IO) {
  if (target.isFile && target.length() > 0L) return@withContext
  val directory = requireNotNull(target.parentFile)
  if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create staging directory")
  val partial = File(directory, target.name + ".part")
  val metadata = File(directory, target.name + ".resume")
  val old = if (metadata.isFile) metadata.readLines() else emptyList()
  val validator = old.getOrNull(1)?.takeIf { old.firstOrNull() == raw && it.isNotBlank() }
  var start = if (validator == null) 0L else partial.length()
  var url = lvAudioUrl(raw)
  repeat(8) {
    ensureActive()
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
            response.code == 416 && start > 0 -> {
              start = 0L
              false
            }
            response.code in listOf(403, 404, 410) -> throw LvLinkExpired()
            response.code == 200 || response.code == 206 -> {
              copyResponse(response, partial, metadata, raw, start, capacity, progress)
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
    if (done) {
      ensureActive()
      if (!partial.renameTo(target)) throw IOException("Cannot finish staging audio")
      metadata.delete()
      return@withContext
    }
  }
  throw IOException("Too many audio redirects")
}

private suspend fun copyResponse(
  response: Response,
  partial: File,
  metadata: File,
  url: String,
  start: Long,
  capacity: Long,
  progress: suspend (Double) -> Unit,
) {
  val append = response.code == 206
  val expected = if (append) {
    val range = requireNotNull(Regex("""bytes (\d+)-(\d+)/(\d+)""").matchEntire(response.header("Content-Range").orEmpty()))
    require(range.groupValues[1].toLong() == start)
    range.groupValues[3].toLong()
  } else {
    response.body.contentLength()
  }
  val mime = response.body.contentType()
  require(mime == null || mime.type == "audio" || mime.subtype == "octet-stream")
  var received = if (append) start else 0L
  if (expected > 0 && expected - received + 2_000_000 > capacity) throw IOException("ENOSPC")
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
      output.write(buffer, 0, count)
      received += count
      progress(if (expected > 0L) received.toDouble() / expected else 0.0)
    }
  }
  if (expected >= 0L && received != expected) throw IOException("Incomplete audio")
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
