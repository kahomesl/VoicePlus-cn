package voice.features.settings.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.supervisorScope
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
import voice.core.data.guardOffline
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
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

private fun assetName(version: String) = "VoicePlus-cn-$version-release.apk"

internal data class ReleaseApk(
  val version: String,
  val url: String,
  val sha256: String,
  val size: Long,
) {
  init {
    require(versionPattern.matches(version))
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
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(4, TimeUnit.MINUTES)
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
    progress: (Int) -> Unit,
  ) = client.download(release, target, progress)
}

internal class GithubReleaseClient(private val calls: Call.Factory) {
  suspend fun latest(): ReleaseApk = withContext(Dispatchers.IO) {
    request(LATEST.toHttpUrl()) { response ->
      // The API endpoint itself must never redirect to a different repository.
      if (response.code != 200) throw IOException("Release HTTP ${response.code}")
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
      ReleaseApk(version, matching.getValue("browser_download_url").jsonPrimitive.content, digest.removePrefix("sha256:"), size.long)
    }
  }

  suspend fun download(
    release: ReleaseApk,
    target: File,
    progress: (Int) -> Unit,
  ): Unit = withContext(Dispatchers.IO) {
    val directory = requireNotNull(target.parentFile)
    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("No update directory")
    val partial = File.createTempFile("update-", ".part", directory)
    try {
      var url = release.url.toHttpUrl()
      repeat(4) {
        ensureActive()
        val redirect = request(url) { response ->
          if (response.isRedirect) {
            val next = requireNotNull(url.resolve(requireNotNull(response.header("Location"))))
            require(next.isHttps && next.port == 443 && next.host in assetHosts && next.username.isEmpty() && next.password.isEmpty())
            next
          } else {
            if (response.code != 200) throw IOException("APK HTTP ${response.code}")
            copyVerified(response, release, partial, progress)
            null
          }
        }
        if (redirect == null) {
          ensureActive()
          Files.move(partial.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
          progress(100)
          return@withContext
        }
        url = redirect
      }
      throw IOException("Too many APK redirects")
    } finally {
      partial.delete()
    }
  }

  private suspend fun copyVerified(
    response: Response,
    release: ReleaseApk,
    partial: File,
    progress: (Int) -> Unit,
  ) {
    val length = response.body.contentLength()
    require(length == -1L || length == release.size)
    val digest = MessageDigest.getInstance("SHA-256")
    var total = 0L
    var previous = -1
    val input = response.body.byteStream()
    val buffer = ByteArray(64 * 1024)
    partial.outputStream().use { output ->
      while (true) {
        coroutineContext.ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        require(total <= release.size)
        output.write(buffer, 0, count)
        digest.update(buffer, 0, count)
        val percent = (total * 100 / release.size).toInt().coerceAtMost(99)
        if (percent != previous) {
          progress(percent)
          previous = percent
        }
      }
    }
    require(total == release.size && digest.digest().toHexString() == release.sha256)
  }

  // Cancel OkHttp even when blocked waiting for response headers or a read on a stalled connection.
  private suspend fun <T> request(
    url: HttpUrl,
    read: suspend (Response) -> T,
  ): T = supervisorScope {
    val call = calls.newCall(Request.Builder().url(url).header("Accept-Encoding", "identity").build())
    if (url.host == "api.github.com") call.timeout().timeout(30, TimeUnit.SECONDS)
    val transfer = async { call.execute().use { read(it) } }
    try {
      transfer.await()
    } finally {
      call.cancel()
    }
  }
}
