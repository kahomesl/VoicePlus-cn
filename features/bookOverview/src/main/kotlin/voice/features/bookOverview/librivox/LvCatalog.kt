package voice.features.bookOverview.librivox

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import voice.core.data.guardOffline
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlin.math.abs

internal data class LvChapter(
  val title: String,
  val seconds: Int,
  val reader: String,
  val url: String,
)

internal data class LvBook(
  val id: Int,
  val title: String,
  val author: String = "",
  val language: String = "",
  val seconds: Int = 0,
  val count: Int = 0,
  val slug: String = "",
  val categories: List<String> = emptyList(),
  val chapters: List<LvChapter> = emptyList(),
  val original: String = title,
  val aliases: String = "",
) {
  val searchKey: String = normalized("$title $original $author $aliases")
  val chapterKey: String = if (chapters.isEmpty()) "" else normalized(chapters.joinToString(" ") { it.title + " " + it.reader })
}

private val punctuation = Regex("[^\\p{L}\\p{N}]+")
private fun normalized(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKD).lowercase().replace(punctuation, "")

internal fun filterLv(
  books: List<LvBook>,
  query: String,
  language: String,
  category: String,
): List<LvBook> {
  val terms = query.trim().split(Regex("\\s+")).map(::normalized).filter { it.isNotEmpty() }
  if (terms.isEmpty() && language.isEmpty() && category.isEmpty()) return books
  val matches = books.filter { book ->
    (language.isEmpty() || language == book.language) &&
      (category.isEmpty() || category in book.categories) &&
      terms.all { it in book.searchKey || it in book.chapterKey }
  }
  if (terms.isEmpty()) return matches
  val key = terms.joinToString("")
  return matches.sortedBy { book ->
    when {
      book.searchKey.startsWith(key) -> 0
      key in book.searchKey -> 1
      else -> 2
    }
  }
}

// A title can belong to several shelves. Publication dates are not genres.
private val genreGroups = mapOf(
  "fiction" to "fiction|short stories|romance|satire|westerns|sagas|fables|fairy tales|thrillers",
  "mystery" to "mystery|detective|crime|suspense|thrillers|espionage",
  "adventure" to "adventure|exploration|travel|nautical|westerns",
  "essays" to "essays|short non-fiction|literary collections|literary criticism",
  "poetry" to "poetry|poems|ballads|sonnets|elegies|lyric|epics",
  "history" to "history|historical|antiquity|medieval|ancient|military|early modern",
  "philosophy" to "philosophy|psychology|ethics|logic",
  "children" to "children|fairy tales|nursery|juvenile",
  "science" to "science|physics|mathematics|astronomy|chemistry|technology|engineering|medical|nature",
  "biography" to "biograph|memoirs|letters",
  "drama" to "drama|plays|tragedy|comedy",
  "religion" to "religio|bible|bibles|christian|testament|king james|standard version|rheims|literal translation",
).mapValues { Regex(it.value) }

internal fun lvCategories(genres: String): List<String> {
  val names = genres.lowercase()
  return genreGroups.mapNotNull { (tag, rule) ->
    val text = when (tag) {
      "fiction" -> names.replace("non-fiction", "")
      "science" -> names.replace("science fiction", "")
      else -> names
    }
    tag.takeIf { rule.containsMatchIn(text) }
  }.ifEmpty { listOf("other") }
}

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

private val client by lazy {
  OkHttpClient.Builder()
    .guardOffline()
    .callTimeout(35, TimeUnit.SECONDS)
    .followRedirects(false)
    .build()
}

private const val LV_API = "https://librivox.org/api/feed/audiobooks/?format=json&extended=1&"

private fun requestBooks(params: String): List<JSONObject> {
  val request = Request.Builder().url(LV_API + params).header("User-Agent", "VoicePlus/1.34 (Android)").build()
  return client.newCall(request).execute().use { response ->
    if (!response.isSuccessful) throw IOException("Catalog HTTP " + response.code)
    val source = response.body.source()
    if (source.request(8L * 1024 * 1024)) throw IOException("Oversized response")
    JSONObject(source.readUtf8()).getJSONArray("books").objects()
  }
}

internal suspend fun loadLvDetails(book: LvBook): LvBook = withContext(Dispatchers.IO) {
  val item = requestBooks("id=" + book.id).single()
  check(item.getInt("id") == book.id)
  val sections = item.getJSONArray("sections").objects().sortedBy { it.getInt("section_number") }
  val chapters = sections.map { s ->
    val readers = s.optJSONArray("readers")?.objects().orEmpty()
    LvChapter(
      title = s.getString("title").trim(),
      seconds = s.optInt("playtime"),
      reader = readers.map { it.optString("display_name") }.distinct().joinToString(", "),
      url = s.getString("listen_url").trim(),
    )
  }
  validateLvChapters(chapters, item.optInt("totaltimesecs", book.seconds))
  book.copy(chapters = chapters, count = chapters.size)
}

internal fun validateLvChapters(
  chapters: List<LvChapter>,
  seconds: Int,
) {
  require(chapters.isNotEmpty() && chapters.size == chapters.distinctBy { it.url }.size)
  require(chapters.all { it.url.isNotBlank() && it.url != "null" })
  if (seconds > 0 && chapters.all { it.seconds > 0 }) {
    require(abs(chapters.sumOf { it.seconds.toLong() } - seconds) <= maxOf(10, chapters.size * 2))
  }
}

internal object LvCatalog {
  private val lock = Mutex()

  // The browser owns the live list. After it closes the player need not retain the entire catalog.
  private var snapshot: WeakReference<List<LvBook>>? = null
  private val cacheLock = Mutex()
  val recent = MutableStateFlow<Map<Int, List<LvChapter>>>(emptyMap())

  // Cache only public chapter labels and readers. Never rely on an old audio URL for a new transfer.
  private fun cache(context: Context) = AtomicFile(File(context.cacheDir, "lv-chapters.json"))

  private suspend fun restoreRecent(context: Context) = cacheLock.withLock {
    if (recent.value.isNotEmpty()) return@withLock
    try {
      val data = JSONArray(cache(context).readFully().decodeToString())
      recent.value = data.objects().associate { row ->
        row.getInt("id") to row.getJSONArray("sections").objects().map { chapter ->
          LvChapter(chapter.getString("title"), chapter.getInt("seconds"), chapter.getString("reader"), "")
        }
      }
    } catch (_: IOException) {
      // Android may evict this cache at any time.
    } catch (_: org.json.JSONException) {
      cache(context).delete()
    }
  }

  suspend fun rememberDetails(
    context: Context,
    book: LvBook,
  ) = withContext(Dispatchers.IO) {
    restoreRecent(context)
    cacheLock.withLock {
      val updated = (recent.value - book.id).entries.toList().takeLast(39).associate { it.toPair() } +
        (book.id to book.chapters.map { it.copy(url = "") })
      recent.value = updated
      val json = JSONArray()
      for ((id, chapters) in updated) {
        val sections = JSONArray()
        for (c in chapters) sections.put(JSONObject().put("title", c.title).put("reader", c.reader).put("seconds", c.seconds))
        json.put(JSONObject().put("id", id).put("sections", sections))
      }
      val file = cache(context)
      try {
        val output = file.startWrite()
        try {
          output.write(json.toString().encodeToByteArray())
          file.finishWrite(output)
        } catch (error: IOException) {
          file.failWrite(output)
        }
      } catch (_: IOException) {
        // Low storage should not prevent opening the book.
      }
    }
  }

  private const val SINCE_SNAPSHOT = 1797120000L

  private fun extra(context: Context) = AtomicFile(File(context.noBackupFilesDir, "lv-additions.json"))

  private fun additions(context: Context): JSONObject = try {
    JSONObject(extra(context).readFully().decodeToString())
  } catch (_: IOException) {
    JSONObject()
  } catch (_: org.json.JSONException) {
    JSONObject()
  }

  suspend fun read(context: Context): List<LvBook> = withContext(Dispatchers.IO) {
    restoreRecent(context)
    lock.withLock { readLocked(context) }
  }

  private fun readLocked(context: Context): List<LvBook> {
    snapshot?.get()?.let { return it }
    val decoder = LvRowDecoder()
    val seen = hashSetOf<Int>()
    return buildList<LvBook> {
      fun append(row: JSONArray) {
        if (seen.add(row.getInt(0))) add(decoder.parseRow(row))
      }

      val extra = additions(context).optJSONArray("rows")
      if (extra != null) repeat(extra.length()) { append(extra.getJSONArray(it)) }
      context.assets.open("librivox.jsonl").bufferedReader().useLines { lines ->
        lines.forEach { append(JSONArray(it)) }
      }
    }.also { snapshot = WeakReference(it) }
  }

  // Only user-initiated. Persist the cursor and new rows together, after the last successful page.
  suspend fun refresh(context: Context): Int = withContext(Dispatchers.IO) {
    restoreRecent(context)
    lock.withLock {
      val current = readLocked(context)
      val decoder = LvRowDecoder()
      val state = additions(context)
      val rows = state.optJSONArray("rows") ?: JSONArray()
      val known = current.mapTo(hashSetOf()) { it.id }
      val since = state.optLong("since", SINCE_SNAPSHOT)
      val now = System.currentTimeMillis() / 1000
      val added = mutableListOf<LvBook>()
      var offset = 0
      do {
        if (offset != 0) delay(2400)
        val items = requestBooks(
          "since=$since&offset=$offset&limit=500&sort_order=asc&fields=%7Bid,title,authors,language," +
            "totaltimesecs,num_sections,url_librivox,genres%7D",
        )
        for (item in items) {
          val id = item.getInt("id")
          val link = item.optString("url_librivox").trim()
          if (!link.startsWith("https://librivox.org/") || item.optInt("totaltimesecs") <= 0 ||
            item.optInt("num_sections") <= 0 || !known.add(id)
          ) {
            continue
          }
          val authors = item.getJSONArray("authors").objects().joinToString(", ") {
            (it.optString("first_name") + " " + it.optString("last_name")).trim()
          }
          val genres = item.getJSONArray("genres").objects().joinToString("|") { it.optString("name") }
          val row = JSONArray().put(id).put(item.getString("title")).put(authors).put(item.getString("language"))
            .put(item.getInt("totaltimesecs")).put(item.getInt("num_sections"))
            .put(link.trimEnd('/').substringAfterLast('/')).put(genres)
          added += decoder.parseRow(row)
          rows.put(row)
        }
        offset += items.size
      } while (items.size == 500)
      val file = extra(context)
      val output = file.startWrite()
      try {
        output.write(state.put("rows", rows).put("since", now - 86400).toString().encodeToByteArray())
        file.finishWrite(output)
      } catch (e: Exception) {
        file.failWrite(output)
        throw e
      }
      if (added.isNotEmpty()) snapshot = WeakReference(added + current)
      added.size
    }
  }
}

// Keep repeated catalog fields shared without permanently interning user-downloaded strings.
internal class LvRowDecoder {
  private val genreCache = hashMapOf<String, List<String>>()
  private val shared = hashMapOf<String, String>()

  private fun share(value: String): String = shared.getOrPut(value) { value }

  fun parseRow(row: JSONArray): LvBook {
    val sections = row.optJSONArray(10)
    val chapters = if (sections == null) {
      emptyList()
    } else {
      List(sections.length()) { index ->
        val chapter = sections.getJSONArray(index)
        LvChapter(chapter.getString(0), chapter.getInt(1), share(chapter.getString(2)), "")
      }
    }
    return LvBook(
      id = row.getInt(0),
      title = row.getString(1),
      author = share(row.getString(2)),
      language = share(row.getString(3)),
      seconds = row.getInt(4),
      count = chapters.size.takeIf { it > 0 } ?: row.getInt(5),
      slug = row.getString(6),
      categories = when (row.getInt(0)) {
        9414 -> listOf("fiction") // The True Story of Ah Q has no genre tags on LibriVox.
        else -> genreCache.getOrPut(row.getString(7)) { lvCategories(row.getString(7)) }
      },
      original = row.optString(8, row.getString(1)),
      aliases = row.optString(9),
      chapters = chapters,
    )
  }
}
