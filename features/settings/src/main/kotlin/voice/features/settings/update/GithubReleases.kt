package voice.features.settings.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import voice.core.data.OfflineMode
import voice.core.data.guardOffline
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

private const val REPO = "kahomesl/VoicePlus-cn"
private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
private const val MAX_APK_BYTES = 128L * 1024 * 1024
private val versionPattern = Regex("""(?:0|[1-9]\d{0,8})(?:\.(?:0|[1-9]\d{0,8})){1,2}""")
private val digestPattern = Regex("[0-9a-f]{64}")
private val assetHosts = setOf(
  "release-assets.githubusercontent.com",
  "objects.githubusercontent.com",
  "github-releases.githubusercontent.com",
)

private val downloadLock = Mutex()

private fun assetApi(id: Long) = "https://api.github.com/repos/$REPO/releases/assets/$id"

private fun assetName(version: String) = "VoicePlus-cn-$version-release.apk"

internal data class ReleaseApk(
  val version: String,
  val url: String,
  val sha256: String,
  val size: Long,
  val assetId: Long? = null,
) {
  init {
    require(versionPattern.matches(version))
    require(assetId == null || assetId > 0)
    require(url == "https://github.com/$REPO/releases/download/cn-$version/${assetName(version)}")
    require(size in 1..MAX_APK_BYTES && digestPattern.matches(sha256))
  }
}

internal object GithubReleases {
  private val client by lazy {
    GithubReleaseClient(
      OkHttpClient.Builder()
        .guardOffline()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    )
  }

  suspend fun latest(): ReleaseApk = client.latest()

  fun newer(
    candidate: String,
    installed: String,
  ): Boolean {
    val current = installed.removeSuffix("-debug")
    if (!versionPattern.matches(candidate) || !versionPattern.matches(current)) return false
    val nextParts = candidate.split('.')
    val currentParts = current.split('.')
    for (index in 0..2) {
      val next = nextParts.getOrNull(index)?.toInt() ?: 0
      val previous = currentParts.getOrNull(index)?.toInt() ?: 0
      if (next != previous) return next > previous
    }
    return false
  }

  suspend fun download(
    release: ReleaseApk,
    target: File,
    progress: (TransferProgress) -> Unit,
  ) = client.download(release, target, progress)
}

internal class GithubReleaseClient(private val calls: Call.Factory) {
  suspend fun latest(): ReleaseApk = withContext(Dispatchers.IO) {
    try {
      fetchLatest()
    } catch (error: IOException) {
      checkRetry(error)
      if (error is ResponseFailure && error.code !in 500..599 && error.code != 408) throw error
      delay(800)
      fetchLatest()
    }
  }

  private suspend fun fetchLatest(): ReleaseApk = request(LATEST.toHttpUrl()) { response ->
    // The API endpoint itself must never redirect to a different repository.
    if (response.code != 200) throw ResponseFailure(response.code)
    val source = response.body.source()
    if (source.request(1024 * 1024L + 1)) throw IOException("Oversized release")
    val release = Json.parseToJsonElement(source.readUtf8()).jsonObject
    require(release["draft"] == JsonPrimitive(false) && release["prerelease"] == JsonPrimitive(false))
    val tag = release.getValue("tag_name").jsonPrimitive.content
    val version = tag.removePrefix("cn-")
    require(tag != version && versionPattern.matches(version))
    val assets = release.getValue("assets").jsonArray
    val matching = requireNotNull(assets.singleOrNull { it.jsonObject["name"] == JsonPrimitive(assetName(version)) }).jsonObject
    require(matching["state"] == JsonPrimitive("uploaded"))
    val digest = matching.getValue("digest").jsonPrimitive.content
    require(digest.startsWith("sha256:"))
    val size = matching.getValue("size").jsonPrimitive
    require(!size.isString)
    val id = matching["id"]?.jsonPrimitive?.let {
      require(!it.isString && it.long > 0)
      it.long
    }
    matching["url"]?.let { require(id != null && it.jsonPrimitive.content == assetApi(id)) }
    ReleaseApk(version, matching.getValue("browser_download_url").jsonPrimitive.content, digest.removePrefix("sha256:"), size.long, id)
  }

  suspend fun download(
    release: ReleaseApk,
    target: File,
    progress: (TransferProgress) -> Unit,
  ) = withContext(Dispatchers.IO) {
    downloadLock.withLock {
      val parts = UpdateParts(target, release, progress)
      try {
        parts.prepare()
        if (!parts.complete) transfer(release, parts)
        parts.publish()
      } catch (e: UpdateDownloadException) {
        if (e.reason == UpdateFailure.INTEGRITY) parts.discard()
        throw e
      } catch (e: IOException) {
        coroutineContext.ensureActive()
        throw UpdateDownloadException(UpdateFailure.NETWORK, e)
      }
    }
  }

  // Resolve a temporary CDN URL once per attempt. Never cache signed URLs or
  // send arbitrary metadata URLs to OkHttp.
  private suspend fun transfer(
    release: ReleaseApk,
    parts: UpdateParts,
  ) {
    val fallback = release.assetId?.let { assetApi(it).toHttpUrl() }
    repeat(4) { attempt ->
      val useApi = attempt > 0 && fallback != null
      val endpoint = if (useApi) checkNotNull(fallback) else release.url.toHttpUrl()
      if (attempt > 0) {
        if (attempt > 1) {
          parts.report(TransferStage.RETRY)
          delay(if (attempt == 2) 1500 else 3500)
        }
        parts.report(if (useApi) TransferStage.FALLBACK else TransferStage.PRIMARY)
      }
      try {
        val location = request(endpoint, binary = useApi) { response ->
          when {
            response.isRedirect -> trustedRedirect(response)
            response.code == 200 -> {
              parts.receiveFull(response)
              null
            }
            else -> throw ResponseFailure(response.code)
          }
        }
        if (location != null) fetchRanges(location, parts)
        return
      } catch (e: IOException) {
        checkRetry(e)
        if (attempt == 3 || (useApi && e is ResponseFailure && e.code == 429)) throw e
      }
    }
  }

  private suspend fun fetchRanges(
    url: HttpUrl,
    parts: UpdateParts,
  ) {
    val pending = parts.pending()
    val first = pending.firstOrNull() ?: return
    // A host may ignore Range and stream the whole APK. Detect this before
    // other workers open files, so we never write overlapping bytes.
    fetchPart(url, parts, first, allowFull = true)
    if (parts.complete) return
    val next = AtomicInteger(1)
    coroutineScope {
      repeat(minOf(3, pending.size - 1)) {
        launch {
          while (true) {
            val index = pending.getOrNull(next.getAndIncrement()) ?: break
            fetchPart(url, parts, index, allowFull = false)
          }
        }
      }
    }
  }

  private suspend fun fetchPart(
    url: HttpUrl,
    parts: UpdateParts,
    index: Int,
    allowFull: Boolean,
  ) {
    repeat(4) { attempt ->
      val range = parts.missingRange(index)
      if (range.isEmpty()) return
      var fullResponse = false
      try {
        var current = url
        repeat(3) {
          val redirect = request(current, range = range) { response ->
            when {
              response.isRedirect -> trustedRedirect(response)
              response.code == 206 -> {
                parts.receiveRange(index, range, response)
                null
              }
              response.code == 200 && allowFull -> {
                fullResponse = true
                parts.receiveFull(response)
                null
              }
              response.code == 200 || response.code == 416 -> throw UpdateDownloadException(UpdateFailure.INTEGRITY)
              else -> throw ResponseFailure(response.code)
            }
          } ?: return
          current = redirect
        }
        throw UpdateDownloadException(UpdateFailure.INTEGRITY)
      } catch (e: IOException) {
        checkRetry(e)
        // An interrupted full stream may have filled multiple parts. Recompute pending ranges.
        if (fullResponse || attempt == 3 || (e is ResponseFailure && e.code in 400..499 && e.code != 408)) throw e
        parts.report(TransferStage.RETRY)
        delay(450L shl attempt)
      }
    }
  }

  private fun trustedRedirect(response: Response): HttpUrl {
    val next = response.header("Location")?.let { response.request.url.resolve(it) }
    if (next == null || !next.isHttps || next.port != 443 || next.host !in assetHosts ||
      next.username.isNotEmpty() || next.password.isNotEmpty()
    ) {
      throw UpdateDownloadException(UpdateFailure.INTEGRITY)
    }
    return next
  }

  private suspend fun checkRetry(error: IOException) {
    coroutineContext.ensureActive()
    if (error is UpdateDownloadException || OfflineMode.enabled.value) throw error
  }

  // Cancel OkHttp even when blocked waiting for response headers or a read on a stalled connection.
  private suspend fun <T> request(
    url: HttpUrl,
    binary: Boolean = false,
    range: LongRange? = null,
    read: suspend (Response) -> T,
  ): T = supervisorScope {
    ensureActive()
    if (OfflineMode.enabled.value) throw IOException("Offline mode")
    val builder = Request.Builder().url(url).header("Accept-Encoding", "identity")
    if (binary) builder.header("Accept", "application/octet-stream")
    if (range != null) builder.header("Range", "bytes=${range.first}-${range.last}")
    val call = calls.newCall(builder.build())
    // Full-body downloads can be slow even while making progress. A stalled read still times out.
    if (url.toString() == LATEST) call.timeout().timeout(30, TimeUnit.SECONDS)
    val transfer = async { call.execute().use { read(it) } }
    try {
      transfer.await()
    } finally {
      call.cancel()
    }
  }
}

private class ResponseFailure(val code: Int) : IOException("HTTP $code")
