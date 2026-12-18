package voice.features.bookOverview.librivox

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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class LvTransferHttpTest {
  @get:Rule
  val temporary = TemporaryFolder()

  private val url = "https://archive.org/download/sample/test.mp3"
  private val audio = "ID3".toByteArray() + ByteArray(512) { it.toByte() }
  private val target get() = File(temporary.root, "001 - Test.mp3")

  @Test
  fun onlyArchiveHostsOverHttps() {
    assertEquals("https://www.archive.org/chapter.mp3", lvAudioUrl("http://www.archive.org/chapter.mp3").toString())
    assertEquals("ia1.us.archive.org", lvAudioUrl("https://ia1.us.archive.org/book.mp3").host)
    for (bad in listOf("https://archive.org.invalid/", "http://archive.org:8080/", "https://user@archive.org/")) {
      assertThrows(IllegalArgumentException::class.java) { check(lvAudioUrl(bad).isHttps) }
    }
  }

  @Test
  fun resumesPartialChapterAndSkipsCompletedChapter() {
    File(temporary.root, target.name + ".part").writeBytes(audio.copyOf(200))
    File(temporary.root, target.name + ".resume").writeText("$url\nversion-one")
    var requests = 0
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      requests++
      val request = chain.request()
      assertEquals("bytes=200-", request.header("Range"))
      assertEquals("version-one", request.header("If-Range"))
      response(request, 206, audio.copyOfRange(200, audio.size))
        .header("Content-Range", "bytes 200-514/515")
        .build()
    }.build()
    runBlocking {
      repeat(2) { downloadLvChapter(url, target, client) { } }
    }
    assertArrayEquals(audio, target.readBytes())
    assertEquals(1, requests)
    assertFalse(File(temporary.root, target.name + ".part").exists())
  }

  @Test
  fun changedRemoteFileReplacesPartialBytes() {
    File(temporary.root, target.name + ".part").writeBytes(ByteArray(200))
    File(temporary.root, target.name + ".resume").writeText("$url\nold-version")
    val client = OkHttpClient.Builder().addInterceptor {
      response(it.request(), 200, audio).build()
    }.build()
    runBlocking { downloadLvChapter(url, target, client) { } }
    assertArrayEquals(audio, target.readBytes())
  }

  @Test
  fun unsolicitedFullRangeReplacesUnvalidatedPartial() {
    File(temporary.root, target.name + ".part").writeBytes(audio.copyOf(200))
    val client = OkHttpClient.Builder().addInterceptor {
      assertNull(it.request().header("Range"))
      response(it.request(), 206, audio).header("Content-Range", "bytes 0-514/515").build()
    }.build()
    runBlocking { downloadLvChapter(url, target, client) { } }
    assertArrayEquals(audio, target.readBytes())
  }

  @Test
  fun wrongRangeOrChangedValidatorRestartsWithoutMixingAudio() {
    for (changed in listOf(true, false)) {
      val file = File(temporary.root, "$changed.mp3")
      File(temporary.root, file.name + ".part").writeBytes(audio.copyOf(200).also { it[100] = 0 })
      File(temporary.root, file.name + ".resume").writeText("$url\nold")
      var requests = 0
      val client = OkHttpClient.Builder().addInterceptor {
        requests++
        if (requests == 1) {
          assertEquals("bytes=200-", it.request().header("Range"))
          response(it.request(), 206, audio.copyOfRange(200, audio.size))
            .header("ETag", if (changed) "new" else "old")
            .header("Content-Range", if (changed) "bytes 200-514/515" else "bytes 200-511/515")
            .build()
        } else {
          assertNull(it.request().header("Range"))
          response(it.request(), 200, audio).build()
        }
      }.build()
      runBlocking { downloadLvChapter(url, file, client) { } }
      assertEquals(2, requests)
      assertArrayEquals(audio, file.readBytes())
    }
  }

  @Test
  fun interruptedResponseRetriesFromLastWrittenByte() {
    var requests = 0
    val client = OkHttpClient.Builder().addInterceptor {
      requests++
      if (requests == 1) {
        val truncated = Buffer().write(audio.copyOf(200)).asResponseBody(contentLength = audio.size.toLong())
        response(it.request(), 200, audio).body(truncated).header("ETag", "v1").build()
      } else {
        assertEquals("bytes=200-", it.request().header("Range"))
        assertEquals("v1", it.request().header("If-Range"))
        response(it.request(), 206, audio.copyOfRange(200, audio.size)).header("Content-Range", "bytes 200-514/515").build()
      }
    }.build()
    runBlocking { downloadLvChapter(url, target, client) { } }
    assertEquals(2, requests)
    assertArrayEquals(audio, target.readBytes())
  }

  @Test
  fun unknownLengthCannotConsumeReservedSpaceOrRetry() {
    var requests = 0
    val client = OkHttpClient.Builder().addInterceptor {
      requests++
      response(it.request(), 200, audio).body(Buffer().write(audio).asResponseBody()).build()
    }.build()
    val error = assertThrows(IOException::class.java) {
      runBlocking { downloadLvChapter(url, target, client, capacity = 2_000_100L) { } }
    }
    assertEquals("ENOSPC", error.message)
    assertEquals(1, requests)
    assertFalse(target.exists())
  }

  @Test
  fun cancellingDoesNotPublishOrRetry() {
    var requests = 0
    val client = OkHttpClient.Builder().addInterceptor {
      requests++
      response(it.request(), 200, audio).build()
    }.build()
    assertThrows(CancellationException::class.java) {
      runBlocking { downloadLvChapter(url, target, client) { throw CancellationException() } }
    }
    assertFalse(target.exists())
    assertEquals(1, requests)
  }

  @Test
  fun rejectsOffsiteRedirectAndHtmlPayload() {
    for (redirect in listOf(false, true)) {
      val client = OkHttpClient.Builder().addInterceptor {
        val bad = "<html>".repeat(50).toByteArray()
        response(it.request(), if (redirect) 302 else 200, bad)
          .header("Location", "https://example.org/test.mp3")
          .build()
      }.build()
      assertThrows(IllegalArgumentException::class.java) {
        runBlocking { downloadLvChapter(url, target, client) { } }
      }
      assertFalse(target.exists())
    }
  }

  private fun response(
    request: Request,
    code: Int,
    data: ByteArray,
  ): Response.Builder = Response.Builder()
    .request(request)
    .protocol(Protocol.HTTP_1_1)
    .code(code)
    .message("Test")
    .body(data.toResponseBody())
}
