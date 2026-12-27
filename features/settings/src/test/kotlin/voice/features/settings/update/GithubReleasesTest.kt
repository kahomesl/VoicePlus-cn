package voice.features.settings.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class GithubReleasesTest {
  @get:Rule
  val folder = TemporaryFolder()

  private val target get() = File(folder.root, "release.apk")
  private val bytes = ByteArray(160_000) { it.toByte() }
  private val digest = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
  private val url = "https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-1.34.0/VoicePlus-cn-1.34.0-release.apk"
  private val asset = ReleaseApk("1.34.0", url, digest, bytes.size.toLong())
  private val metadata = """
    {
      "draft": false, "prerelease": false, "tag_name": "cn-1.34.0",
      "assets": [
        {"name":"source.zip"},
        {
          "name":"VoicePlus-cn-1.34.0-release.apk", "state":"uploaded",
          "digest":"sha256:$digest", "size":${bytes.size}, "browser_download_url":"$url"
        }
      ]
    }
  """.trimIndent()

  @Test
  fun officialApiCanStreamBinaryAfterBrowserLinkFails() {
    val json = metadata.replace("\"state\"", "\"id\":237,\"state\"")
    val github = client { request ->
      when (request.url.encodedPath.substringAfterLast("/")) {
        "latest" -> response(request).body(json.toResponseBody()).build()
        "237" -> {
          assertEquals("application/octet-stream", request.header("Accept"))
          response(request).body(bytes.toResponseBody()).build()
        }
        else -> throw IOException("connection reset")
      }
    }
    runBlocking { github.download(github.latest(), target) {} }
    assertArrayEquals(bytes, target.readBytes())
  }

  @Test
  fun refusesInvalidAssetIdentifiersAndCrossRepositoryApiLinks() {
    for (extra in listOf(
      "\"id\":-1",
      "\"id\":\"1\"",
      "\"id\":0",
      "\"id\":3,\"url\":\"https://api.github.com/repos/other/other/releases/assets/3\"",
    )) {
      val json = metadata.replace("\"state\"", "$extra,\"state\"")
      assertThrows(IllegalArgumentException::class.java) {
        runBlocking<ReleaseApk> { client { response(it).body(json.toResponseBody()).build() }.latest() }
      }
    }
  }

  @Test
  fun comparesNumericVersionsAndRejectsDowngrades() {
    assertTrue(GithubReleases.newer("1.32", "1.31"))
    assertTrue(GithubReleases.newer("1.34.10", "1.34.9"))
    assertTrue(GithubReleases.newer("2.0.0", "1.35.0-debug"))
    assertFalse(GithubReleases.newer("1.32", "1.32.0"))
    assertFalse(GithubReleases.newer("1.34.0", "1.35.0-debug"))
    assertFalse(GithubReleases.newer("1.99.99", "2.0"))
    assertFalse(GithubReleases.newer("1.35.0-beta", "1.34.0"))
    assertFalse(GithubReleases.newer("1.35.0", "unknown"))
    assertFalse(GithubReleases.newer("1.99999999999", "1.34"))
  }

  @Test
  fun readsOnlyLatestPublishedReleaseAndMatchingAsset() {
    val github = client { request ->
      assertEquals("https://api.github.com/repos/kahomesl/VoicePlus-cn/releases/latest", request.url.toString())
      assertEquals("GET", request.method)
      response(request).body(metadata.toResponseBody()).build()
    }
    assertEquals(asset, runBlocking { github.latest() })
    val old = metadata.replace("1.34.0", "1.32")
    assertEquals("1.32", runBlocking { client { response(it).body(old.toResponseBody()).build() }.latest().version })
  }

  @Test
  fun refusesMalformedOrUntrustedReleaseMetadata() {
    val invalid = listOf(
      metadata.replace("\"draft\": false", "\"draft\": true"),
      metadata.replace("\"prerelease\": false", "\"prerelease\": true"),
      metadata.replace("cn-1.34.0", "v1.34.0"),
      metadata.replace("1.34.0", "1.34.0-rc"),
      metadata.replace("uploaded", "new"),
      metadata.replace("source.zip", "VoicePlus-cn-1.34.0-release.apk"),
      metadata.replace("release.apk", "debug.apk"),
      metadata.replace(url, "$url?other"),
      metadata.replace("github.com/kahomesl", "github.com/other"),
      metadata.replace("sha256:", "md5:"),
      metadata.replace(digest, "abc"),
      metadata.replace(bytes.size.toString(), "0"),
      metadata.replace(bytes.size.toString(), "2147483648"),
    )
    for (body in invalid) {
      assertThrows(IllegalArgumentException::class.java) {
        runBlocking<ReleaseApk> { client { response(it).body(body.toResponseBody()).build() }.latest() }
      }
    }
  }

  @Test
  fun refusesApiRedirectAndOversizedResponse() {
    assertThrows(IOException::class.java) {
      runBlocking<ReleaseApk> { client { response(it, 302).header("Location", url).build() }.latest() }
    }
    assertThrows(IOException::class.java) {
      val data = ByteArray(1024 * 1024 + 1)
      runBlocking<ReleaseApk> { client { response(it).body(data.toResponseBody()).build() }.latest() }
    }
  }

  @Test
  fun followsTrustedRedirectAndPublishesOnlyAfterVerification() {
    val cdn = "https://release-assets.githubusercontent.com/github-production-release-asset/abc?token=test"
    val client = client {
      if (it.url.toString() == url) {
        response(it, 302).header("Location", cdn).build()
      } else {
        assertEquals(cdn, it.url.toString())
        response(it).body(bytes.toResponseBody()).build()
      }
    }
    val progress = mutableListOf<Int>()
    runBlocking {
      client.download(asset, target) {
        assertEquals(it.percent == 100, target.exists())
        if (progress.lastOrNull() != it.percent) progress.add(it.percent)
      }
    }
    assertEquals(100, progress.last())
    assertTrue(progress.zipWithNext().all { (a, b) -> a < b })
    assertArrayEquals(bytes, target.readBytes())
    assertEquals(listOf(target), folder.root.listFiles()?.toList())
  }

  @Test
  fun neverRequestsAnOffsiteOrInsecureRedirect() {
    val cdn = "release-assets.githubusercontent.com"
    for (location in listOf("http://$cdn/file", "https://$cdn.evil.org", "https://$cdn:8443", "https://user@$cdn/file")) {
      val client = client {
        assertEquals(url, it.url.toString())
        response(it, 302).header("Location", location).build()
      }
      assertThrows(UpdateDownloadException::class.java) { runBlocking { client.download(asset, target) { } } }
      assertTrue(folder.root.listFiles().isNullOrEmpty())
    }
  }

  @Test
  fun wrongDigestAndTruncatedOrOverlongStreamsLeavePreviousApkUntouched() {
    val previous = byteArrayOf(4, 2)
    target.writeBytes(previous)
    for (data in listOf(bytes.reversedArray(), bytes.copyOf(bytes.size - 1), bytes.copyOf(bytes.size + 1))) {
      val client = client { response(it).body(Buffer().write(data).asResponseBody()).build() }
      assertThrows(UpdateDownloadException::class.java) {
        runBlocking { client.download(asset, target) { assertTrue(it.percent < 100) } }
      }
      assertArrayEquals(previous, target.readBytes())
      assertEquals(listOf(target), folder.root.listFiles()?.toList())
    }
  }

  @Test
  fun cancellingBeforeAnyBytesArriveLeavesNoFiles() {
    val client = client { response(it).body(bytes.toResponseBody()).build() }
    assertThrows(CancellationException::class.java) {
      runBlocking { client.download(asset, target) { throw CancellationException() } }
    }
    assertTrue(folder.root.listFiles().isNullOrEmpty())
  }

  @Test
  fun validOfficialAssetIdIsRetainedForBinaryRequests() {
    val base = "https://api.github.com/repos/kahomesl/VoicePlus-cn/releases/assets"
    val json = metadata.replace("\"state\"", "\"id\":123,\"url\":\"$base/123\",\"state\"")
    assertEquals(123L, runBlocking { client { response(it).body(json.toResponseBody()).build() }.latest().assetId })
  }

  @Test
  fun changingAssetDiscardsPartialBytesEvenWithTheSameVersionAndLength() {
    val partial = UpdateParts(target, asset) {}
    partial.prepare()
    val firstHash = File(folder.root, "parts-$digest-${bytes.size}")
    File(firstHash, "0.part").writeBytes(bytes.take(32).toByteArray())
    val data = bytes.reversedArray()
    val changed = asset.copy(sha256 = MessageDigest.getInstance("SHA-256").digest(data).toHexString())
    val downloads = client { response(it).body(data.toResponseBody()).build() }
    runBlocking { downloads.download(changed, target) {} }
    assertArrayEquals(data, target.readBytes())
    assertFalse(firstHash.exists())
  }

  @Test
  fun unavailableStorageDoesNotStartNetworkRequests() {
    val badTarget = File(folder.newFile("no-directory"), "file.apk")
    val noNetwork = client { error("Must not download") }
    val result = assertThrows(UpdateDownloadException::class.java) {
      runBlocking { noNetwork.download(asset, badTarget) {} }
    }
    assertEquals(UpdateFailure.STORAGE, result.reason)
  }

  @Test
  fun assetApiCannotRedirectToAnArbitraryOrigin() {
    val github = client {
      if (it.url.toString() == url) throw IOException("No browser download")
      assertEquals("api.github.com", it.url.host)
      response(it, 302).header("Location", "https://attacker.invalid/download").build()
    }
    val result = assertThrows(UpdateDownloadException::class.java) {
      runBlocking { github.download(asset.copy(assetId = 1), target) {} }
    }
    assertEquals(UpdateFailure.INTEGRITY, result.reason)
    assertTrue(folder.root.listFiles().isNullOrEmpty())
  }

  @Test
  fun transientMetadataFailureRetriesOnceWithoutChangingHosts() {
    var calls = 0
    val github = client { request ->
      assertEquals("api.github.com", request.url.host)
      if (++calls == 1) throw IOException("connection reset")
      response(request).body(metadata.toResponseBody()).build()
    }
    assertEquals(asset, runBlocking { github.latest() })
    assertEquals(2, calls)
  }

  @Test
  fun noAutomaticRetryAfterApiRateLimit() {
    var calls = 0
    val github = client { request ->
      calls++
      response(request, 429).build()
    }
    assertThrows(IOException::class.java) { runBlocking<ReleaseApk> { github.latest() } }
    assertEquals(1, calls)
  }

  private fun client(reply: (Request) -> Response): GithubReleaseClient {
    val calls = OkHttpClient.Builder().followRedirects(false).addInterceptor {
      val request = it.request()
      assertNull(request.header("Authorization"))
      assertNull(request.body)
      reply(request)
    }.build()
    return GithubReleaseClient(calls)
  }

  private fun response(
    request: Request,
    code: Int = 200,
  ): Response.Builder = Response.Builder()
    .request(request)
    .protocol(Protocol.HTTP_1_1)
    .code(code)
    .message("Test")
    .body(ByteArray(0).toResponseBody())
}
