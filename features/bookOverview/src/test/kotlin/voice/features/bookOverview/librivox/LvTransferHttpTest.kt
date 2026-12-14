package voice.features.bookOverview.librivox

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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
