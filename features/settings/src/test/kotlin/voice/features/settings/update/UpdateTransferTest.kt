package voice.features.settings.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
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
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class UpdateTransferTest {
  @get:Rule
  val folder = TemporaryFolder()

  private val target get() = File(folder.root, "update.apk")
  private val chunk = 256 * 1024
  private val cut = 96 * 1024
  private val bytes = ByteArray(4 * chunk + 117) { (it + it / chunk).toByte() }
  private val asset = ReleaseApk(
    version = "2.0.0",
    url = "https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-2.0.0/VoicePlus-cn-2.0.0-release.apk",
    sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString(),
    size = bytes.size.toLong(),
    assetId = 42L,
  )
  private val cdn = "https://release-assets.githubusercontent.com/download?token=temporary"
  private val ranges = ConcurrentLinkedQueue<IntRange>()

  @Test
  fun fallsBackToOfficialApiAndFetchesBoundedParallelRangesIncludingShortTail() {
    val workers = AtomicInteger()
    val parallel = CountDownLatch(2)
    val client = client { range, reply ->
      if (range.first != 0) {
        assertTrue(workers.incrementAndGet() <= 3)
        parallel.countDown()
        assertTrue("Expected overlapping range requests", parallel.await(5, TimeUnit.SECONDS))
        workers.decrementAndGet()
      }
      reply.build()
    }
    runBlocking { client.download(asset, target) { } }
    val expected = (bytes.indices step chunk).map { it until minOf(it + chunk, bytes.size) }
    assertEquals(expected, ranges.sortedBy { it.first })
    assertArrayEquals(bytes, target.readBytes())
  }

  @Test
  fun retriesFromTheFirstMissingByteAfterConnectionLoss() {
    val client = interrupted(IOException("Disconnected"))
    val states = mutableListOf<TransferProgress>()
    runBlocking { client.download(asset, target) { states.add(it) } }
    assertTrue(states.any { it.stage == TransferStage.RETRY })
    assertTrue(states.any { it.bytes > cut && it.stage == TransferStage.FALLBACK })
    assertTrue(states.zipWithNext().all { (a, b) -> a.bytes <= b.bytes })
    assertEquals(listOf(0 until chunk, cut until chunk), ranges.take(2))
    assertArrayEquals(bytes, target.readBytes())
  }

  @Test
  fun cancellationStopsRequestsAndANewClientCanResumeTheSameRelease() {
    val first = interrupted(CancellationException("Dismissed"))
    assertThrows(CancellationException::class.java) {
      runBlocking { first.download(asset, target) { } }
    }
    assertFalse(target.exists())
    assertEquals(listOf(0 until chunk), ranges.toList())
    ranges.clear()
    runBlocking { client().download(asset, target) { } }
    assertTrue(cut until chunk in ranges)
    assertFalse(ranges.any { it.first < cut })
    assertArrayEquals(bytes, target.readBytes())
  }

  @Test
  fun rejectsIncorrectContentRangeEvenWhenPayloadBytesMatch() {
    val client = client { range, reply ->
      reply.header("Content-Range", "bytes ${range.first}-${range.last}/${bytes.size + 1}").build()
    }
    assertIntegrityFailure(client)
  }

  @Test
  fun badDigestNeverReplacesExistingApkAndCorruptedChunksAreDiscarded() {
    val corrupted = client { range, reply ->
      if (range.first == 0) reply.body(ByteArray(chunk).toResponseBody())
      reply.build()
    }
    assertIntegrityFailure(corrupted)
    ranges.clear()
    runBlocking { client().download(asset, target) { } }
    assertTrue(0 until chunk in ranges)
    assertArrayEquals(bytes, target.readBytes())
  }

  @Test
  fun interruptedFullResponseIsNeverRetriedAsConcurrentOverlappingWrites() {
    val count = AtomicInteger()
    val downloader = client { _, reply ->
      val stream = if (count.getAndIncrement() == 0) {
        val input = object : ForwardingSource(Buffer().write(bytes, 0, chunk + cut)) {
          override fun read(
            sink: Buffer,
            byteCount: Long,
          ): Long = super.read(sink, byteCount).also { if (it == -1L) throw IOException("Interrupted") }
        }
        input.buffer().asResponseBody(contentLength = bytes.size.toLong())
      } else {
        bytes.toResponseBody()
      }
      reply.code(200).removeHeader("Content-Range").body(stream).build()
    }
    runBlocking { downloader.download(asset, target) {} }
    assertArrayEquals(bytes, target.readBytes())
    assertEquals(2, count.get())
  }

  @Test
  fun staleAttachmentLinkIsRefreshedWhenForbidden() {
    val attempts = AtomicInteger()
    val downloader = client { _, reply ->
      if (attempts.getAndIncrement() == 0) reply.code(403)
      reply.build()
    }
    runBlocking { downloader.download(asset, target) {} }
    assertArrayEquals(bytes, target.readBytes())
  }

  private fun assertIntegrityFailure(client: GithubReleaseClient) {
    val previous = byteArrayOf(1, 2, 3)
    target.writeBytes(previous)
    val error = assertThrows(UpdateDownloadException::class.java) {
      runBlocking { client.download(asset, target) { assertTrue(it.percent < 100) } }
    }
    assertEquals(UpdateFailure.INTEGRITY, error.reason)
    assertArrayEquals(previous, target.readBytes())
  }

  private fun interrupted(error: Exception) = client { range, reply ->
    if (range.first == 0 && ranges.size == 1) {
      val source = object : ForwardingSource(Buffer().write(bytes, 0, cut)) {
        override fun read(
          sink: Buffer,
          byteCount: Long,
        ): Long = super.read(sink, byteCount).also { if (it == -1L) throw error }
      }
      reply.body(source.buffer().asResponseBody(contentLength = chunk.toLong()))
    }
    reply.build()
  }

  private fun client(serve: (IntRange, Response.Builder) -> Response = { _, reply -> reply.build() }): GithubReleaseClient {
    val calls = OkHttpClient.Builder().followRedirects(false).addInterceptor {
      val request = it.request()
      assertNull(request.header("Authorization"))
      assertEquals("identity", request.header("Accept-Encoding"))
      val reply = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("Test").body(ByteArray(0).toResponseBody())
      when (request.url.toString()) {
        asset.url -> throw IOException("Unreachable browser download")
        "https://api.github.com/repos/kahomesl/VoicePlus-cn/releases/assets/42" -> {
          assertEquals("application/octet-stream", request.header("Accept"))
          reply.code(302).header("Location", cdn).build()
        }
        cdn -> {
          val header = requireNotNull(request.header("Range"))
          val (from, to) = Regex("""bytes=(\d+)-(\d+)""").matchEntire(header)!!.destructured
          val range = from.toInt()..to.toInt()
          ranges.add(range)
          reply.code(206).header("Content-Range", "bytes $from-$to/${bytes.size}").body(bytes.sliceArray(range).toResponseBody())
          serve(range, reply)
        }
        else -> error("Unexpected download URL")
      }
    }.build()
    return GithubReleaseClient(calls)
  }
}
