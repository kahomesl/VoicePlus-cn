package voice.features.bookOverview.librivox

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.storage.StorageManager
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import voice.core.strings.R as StringsR

// We must detect failed disk commits before deleting chapter files. AndroidX edit(commit = true) discards that result.
@SuppressLint("UseKtx")
internal fun SharedPreferences.persistTransfer(write: SharedPreferences.Editor.() -> Unit) {
  check(edit().apply(write).commit())
}

internal enum class LvState { DOWNLOADING, PAUSED, ERROR, READY, IMPORTED }

internal data class LvJob(
  val state: LvState,
  val percent: Int,
  val uri: String = "",
  val book: LvBook,
  val error: Int = 0,
  val key: String = UUID.randomUUID().toString(),
)

/** Queue mutations run on Main. A single foreground service owns the current worker. */
internal object LvTransfers {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val loaded = CompletableDeferred<Unit>()
  private val items = MutableStateFlow<Map<Int, LvJob>>(emptyMap())
  val jobs: StateFlow<Map<Int, LvJob>> = items.asStateFlow()

  private lateinit var storage: StorageManager
  private lateinit var preferences: SharedPreferences
  private lateinit var root: File
  private var current: Pair<Int, Job>? = null

  @Synchronized
  fun initialize(context: Context) {
    if (::preferences.isInitialized) return
    val app = context.applicationContext
    storage = app.getSystemService(StorageManager::class.java)
    root = File(app.noBackupFilesDir, "lv-transfers")
    preferences = app.getSharedPreferences("lv-transfers", Context.MODE_PRIVATE)
    scope.launch {
      voice.core.data.OfflineMode.enabled.collect { if (it) pauseAll() }
    }
    scope.launch {
      try {
        items.value = withContext(Dispatchers.IO) {
          preferences.all.values.mapNotNull { raw ->
            runCatching { restore(JSONObject(raw as String)) }.getOrNull()
          }.associateBy { it.book.id }
        }
      } finally {
        loaded.complete(Unit)
      }
    }
  }

  fun start(
    context: Context,
    book: LvBook,
  ) {
    initialize(context)
    scope.launch {
      loaded.await()
      if (voice.core.data.OfflineMode.enabled.value) return@launch
      val old = items.value[book.id]
      if (old != null && old.state != LvState.ERROR && old.state != LvState.PAUSED) return@launch
      val task = old?.copy(state = LvState.DOWNLOADING, error = 0) ?: LvJob(state = LvState.DOWNLOADING, percent = 0, book = book)
      save(task)
      try {
        context.startForegroundService(Intent(context, LvTransferService::class.java))
      } catch (_: RuntimeException) {
        save(task.copy(state = LvState.ERROR, error = StringsR.string.lv_transfer_blocked))
      }
    }
  }

  fun pause(id: Int) {
    scope.launch {
      val job = items.value[id] ?: return@launch
      if (job.state == LvState.DOWNLOADING) {
        save(job.copy(state = LvState.PAUSED))
        current?.takeIf { it.first == id }?.second?.cancel()
      }
    }
  }

  fun cancel(id: Int) {
    scope.launch {
      val job = items.value[id] ?: return@launch
      val active = current?.takeIf { it.first == id }?.second
      active?.cancel()
      items.value -= id
      preferences.edit { remove(id.toString()) }
      active?.join()
      removeStage(job)
    }
  }

  suspend fun imported(
    id: Int,
    uri: String,
  ) = withContext(Dispatchers.Main.immediate) {
    val job = checkNotNull(items.value[id])
    check(job.state == LvState.READY)
    val imported = job.copy(state = LvState.IMPORTED, uri = uri)
    // Retain the recoverable staging files until the book's final document ID is durable.
    withContext(Dispatchers.IO) {
      preferences.persistTransfer { putString(id.toString(), encode(imported)) }
    }
    items.value += id to imported
    removeStage(job)
  }

  fun files(id: Int): List<File> {
    val job = items.value[id]?.takeIf { it.state == LvState.READY } ?: return emptyList()
    return job.book.chapters.mapIndexed { index, chapter -> job.file(index, chapter) }
  }

  private suspend fun removeStage(job: LvJob): Unit = withContext(Dispatchers.IO) {
    // This app-private directory is named with a UUID, never a remote path or a SAF URI.
    File(root, job.key).deleteRecursively()
  }

  private fun LvJob.file(
    index: Int,
    chapter: LvChapter,
  ): File {
    val number = (index + 1).toString().padStart(maxOf(3, book.chapters.size.toString().length), '0')
    val safe = chapter.title.replace(Regex("""[\p{Cntrl}\\/:*?"<>|]"""), "_").trim().take(70).trimEnd { it.isHighSurrogate() }
    return File(File(root, key), "$number - $safe.mp3")
  }

  internal fun pauseAll() {
    items.value.values.filter { it.state == LvState.DOWNLOADING }.forEach { pause(it.book.id) }
  }

  internal suspend fun drain(progress: (LvJob) -> Unit) = coroutineScope {
    loaded.await()
    if (voice.core.data.OfflineMode.enabled.value) pauseAll()
    while (true) {
      ensureActive()
      val next = items.value.values.firstOrNull { it.state == LvState.DOWNLOADING } ?: break
      val worker = launch(start = CoroutineStart.LAZY) { transfer(next, progress) }
      current = next.book.id to worker
      try {
        worker.join()
      } finally {
        current = null
      }
    }
  }

  private suspend fun transfer(
    task: LvJob,
    progress: (LvJob) -> Unit,
  ) {
    val id = task.book.id
    var fetchingList = task.book.chapters.isEmpty() || task.book.chapters.any { it.url.isBlank() }
    try {
      progress(task)
      val book = task.book
      val detailed = if (fetchingList) {
        withContext(Dispatchers.IO) { loadLvDetails(book) }
      } else {
        book
      }
      fetchingList = false
      val chapters = detailed.chapters
      require(detailed.id == id && chapters.isNotEmpty() && chapters.none { it.url.isBlank() })
      require(chapters.distinctBy { it.url }.size == chapters.size)
      val ready = task.copy(book = detailed)
      save(ready)
      var previous = -1
      for ((index, chapter) in chapters.withIndex()) {
        val target = ready.file(index, chapter)
        val capacity = withContext(Dispatchers.IO) {
          runCatching { storage.getAllocatableBytes(StorageManager.UUID_DEFAULT) }.getOrDefault(Long.MAX_VALUE)
        }
        downloadLvChapter(chapter.url, target, capacity = capacity) { fraction ->
          val percent = ((index + fraction) * 100 / chapters.size).toInt().coerceIn(0, 99)
          if (percent != previous) {
            previous = percent
            withContext(Dispatchers.Main.immediate) {
              ensureActive()
              val updated = ready.copy(percent = percent)
              items.value += id to updated
              progress(updated)
            }
          }
        }
      }
      save(ready.copy(state = LvState.READY, percent = 100))
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (error: Exception) {
      kotlin.coroutines.coroutineContext.ensureActive()
      val reason = when {
        error is IllegalArgumentException || error is LvLinkExpired -> StringsR.string.lv_transfer_invalid
        fetchingList -> StringsR.string.lv_transfer_catalog
        error.message?.contains("ENOSPC") == true -> StringsR.string.lv_transfer_storage
        else -> StringsR.string.lv_transfer_network
      }
      val latest = items.value.getValue(id)
      val retryBook = if (reason == StringsR.string.lv_transfer_invalid) latest.book.copy(chapters = emptyList()) else latest.book
      save(latest.copy(state = LvState.ERROR, error = reason, book = retryBook))
    }
  }

  private fun save(job: LvJob) {
    items.value += job.book.id to job
    preferences.edit { putString(job.book.id.toString(), encode(job)) }
  }

  private fun encode(job: LvJob): String {
    val book = job.book
    return JSONObject()
      .put("id", book.id)
      .put("title", book.title)
      .put("author", book.author)
      .put("language", book.language)
      .put("seconds", book.seconds)
      .put("count", book.count)
      .put("slug", book.slug)
      .put("categories", JSONArray(book.categories))
      .put(
        "chapters",
        JSONArray().also { list ->
          for (c in book.chapters) list.put(JSONArray().put(c.title).put(c.seconds).put(c.reader).put(c.url))
        },
      )
      .put("key", job.key)
      .put("state", job.state.name)
      .put("percent", job.percent)
      .put(
        "error",
        when (job.error) {
          StringsR.string.lv_transfer_catalog -> "catalog"
          StringsR.string.lv_transfer_storage -> "storage"
          StringsR.string.lv_transfer_invalid -> "invalid"
          StringsR.string.lv_transfer_blocked -> "blocked"
          else -> "network"
        },
      )
      .put("uri", job.uri)
      .toString()
  }

  private fun restore(data: JSONObject): LvJob {
    val key = UUID.fromString(data.getString("key")).toString()
    val chapters = data.getJSONArray("chapters")
    val categories = data.getJSONArray("categories")
    val book = LvBook(
      id = data.getInt("id"),
      title = data.getString("title"),
      author = data.getString("author"),
      language = data.getString("language"),
      seconds = data.getInt("seconds"),
      count = data.getInt("count"),
      slug = data.getString("slug"),
      categories = List(categories.length()) { categories.getString(it) },
      chapters = List(chapters.length()) {
        val c = chapters.getJSONArray(it)
        LvChapter(c.getString(0), c.getInt(1), c.getString(2), c.getString(3))
      },
    )
    val previous = LvState.valueOf(data.getString("state"))
    val restored = LvJob(state = previous, percent = data.getInt("percent"), uri = data.getString("uri"), book = book, key = key)
    if (previous == LvState.IMPORTED) return restored
    if (previous == LvState.ERROR) {
      val error = when (data.optString("error")) {
        "catalog" -> StringsR.string.lv_transfer_catalog
        "storage" -> StringsR.string.lv_transfer_storage
        "invalid" -> StringsR.string.lv_transfer_invalid
        "blocked" -> StringsR.string.lv_transfer_blocked
        else -> StringsR.string.lv_transfer_network
      }
      return restored.copy(error = error)
    }
    val total = book.chapters.size
    val complete = book.chapters.withIndex().count { (index, chapter) -> restored.file(index, chapter).isStagedLvChapter() }
    if (total > 0 && total == complete) return restored.copy(state = LvState.READY, percent = 100)
    val percent = if (previous == LvState.PAUSED) restored.percent.coerceIn(0, 99) else complete * 100 / total.coerceAtLeast(1)
    return restored.copy(state = LvState.PAUSED, percent = percent)
  }
}
