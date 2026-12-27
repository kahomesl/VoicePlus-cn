package voice.features.settings.update

import kotlinx.coroutines.ensureActive
import okhttp3.Response
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

internal enum class TransferStage { PRIMARY, FALLBACK, RETRY, VERIFYING }

internal data class TransferProgress(
  val percent: Int,
  val bytes: Long,
  val bytesPerSecond: Long,
  val remainingSeconds: Long?,
  val stage: TransferStage,
)

internal enum class UpdateFailure { NETWORK, STORAGE, INTEGRITY }

internal class UpdateDownloadException(
  val reason: UpdateFailure,
  cause: Throwable? = null,
) : IOException(reason.name, cause)

private const val PART_SIZE = 256 * 1024L

/** Each file contains a contiguous prefix of one range. Its length is the resume offset. */
internal class UpdateParts(
  private val target: File,
  private val release: ReleaseApk,
  private val progress: (TransferProgress) -> Unit,
) {
  private val parent = requireNotNull(target.parentFile)
  private val directory = File(parent, "parts-${release.sha256}-${release.size}")
  private val files = List(((release.size + PART_SIZE - 1) / PART_SIZE).toInt()) { File(directory, "$it.part") }
  private val merged = File(directory, "assembling.tmp")
  private var received = 0L
  private var stage = TransferStage.PRIMARY
  private var source = TransferStage.PRIMARY
  private var lastUpdate = 0L
  private var sampleTime = System.nanoTime()
  private var sampleBytes = 0L
  private var speed = 0L

  val complete: Boolean get() = received == release.size

  fun prepare() {
    storage {
      if (!parent.isDirectory && !parent.mkdirs()) throw IOException("No update cache")
      parent.listFiles()?.filter { it.name.matches(Regex("parts-[0-9a-f]{64}-[0-9]+")) && it != directory }
        ?.forEach { it.deleteRecursively() }
      merged.delete()
      if (files.indices.any { files[it].length() > length(it) }) discard()
      received = files.sumOf { it.length() }
      sampleBytes = received
      report(stage)
      if (!directory.isDirectory && !directory.mkdirs()) throw IOException("No update cache")
      // Cache space can be reclaimed while downloading. Classify actual write failures in storage().
    }
  }

  private fun length(index: Int) = minOf(PART_SIZE, release.size - index * PART_SIZE)

  fun pending(): List<Int> = files.indices.filter { files[it].length() < length(it) }

  fun missingRange(index: Int): LongRange {
    val start = index * PART_SIZE
    return start + files[index].length() until start + length(index)
  }

  fun discard() {
    directory.deleteRecursively()
  }

  @Synchronized
  fun report(next: TransferStage) {
    if (next == TransferStage.PRIMARY || next == TransferStage.FALLBACK) source = next
    stage = next
    emit(System.nanoTime(), false)
  }

  @Synchronized
  private fun advance(bytes: Int) {
    if (stage == TransferStage.RETRY) stage = source
    received += bytes
    val now = System.nanoTime()
    if (now - lastUpdate >= 250_000_000L || received == release.size) emit(now, false)
  }

  private fun emit(
    now: Long,
    published: Boolean,
  ) {
    lastUpdate = now
    val elapsed = now - sampleTime
    if (elapsed >= 500_000_000L) {
      speed = (received - sampleBytes) * 1_000_000_000L / elapsed
      sampleTime = now
      sampleBytes = received
    }
    val eta = if (speed > 0) (release.size - received + speed - 1) / speed else null
    val percent = if (published) 100 else (received * 100 / release.size).toInt().coerceAtMost(99)
    progress(TransferProgress(percent, received, speed, eta, stage))
  }

  suspend fun receiveRange(
    index: Int,
    range: LongRange,
    response: Response,
  ) {
    val count = range.last - range.first + 1
    validate(response.header("Content-Range") == "bytes ${range.first}-${range.last}/${release.size}")
    validateBody(response, count)
    val input = response.body.byteStream()
    append(index, input, count)
    validate(input.read() == -1)
  }

  // A GitHub API response may contain the APK itself. If Range is ignored,
  // consume from byte zero and skip the prefixes already stored on disk.
  suspend fun receiveFull(response: Response) {
    validateBody(response, release.size)
    val input = response.body.byteStream()
    for ((index, file) in files.withIndex()) {
      val saved = file.length()
      var skip = saved
      while (skip > 0) {
        coroutineContext.ensureActive()
        val count = input.skip(skip)
        if (count == 0L) {
          validate(input.read() != -1)
          skip--
        } else {
          skip -= count
        }
      }
      if (saved < length(index)) {
        try {
          append(index, input, length(index) - saved)
        } catch (error: EOFException) {
          if (response.body.contentLength() == release.size) throw error
          throw UpdateDownloadException(UpdateFailure.INTEGRITY, error)
        }
      }
    }
    validate(input.read() == -1)
  }

  private fun validateBody(
    response: Response,
    expected: Long,
  ) {
    val length = response.body.contentLength()
    validate(length == -1L || length == expected)
    validate(response.header("Content-Encoding", "identity").equals("identity", ignoreCase = true))
  }

  private suspend fun append(
    index: Int,
    input: InputStream,
    count: Long,
  ) {
    var left = count
    val buffer = ByteArray(32 * 1024)
    storage { FileOutputStream(files[index], true) }.use { output ->
      while (left > 0) {
        coroutineContext.ensureActive()
        val read = input.read(buffer, 0, minOf(buffer.size, left.toInt()))
        if (read == -1) throw EOFException()
        storage { output.write(buffer, 0, read) }
        left -= read
        advance(read)
      }
    }
  }

  suspend fun publish() {
    report(TransferStage.VERIFYING)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    try {
      storage {
        merged.outputStream().use { output ->
          for ((index, file) in files.withIndex()) {
            coroutineContext.ensureActive()
            validate(file.length() == length(index))
            file.inputStream().use { input ->
              while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
                output.write(buffer, 0, read)
              }
            }
          }
        }
        validate(merged.length() == release.size && digest.digest().toHexString() == release.sha256)
        coroutineContext.ensureActive()
        Files.move(merged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        Unit
      }
      discard()
      emit(System.nanoTime(), true)
    } finally {
      merged.delete()
    }
  }

  private fun validate(ok: Boolean) {
    if (!ok) throw UpdateDownloadException(UpdateFailure.INTEGRITY)
  }

  private inline fun <T> storage(block: () -> T): T = try {
    block()
  } catch (error: UpdateDownloadException) {
    throw error
  } catch (error: IOException) {
    throw UpdateDownloadException(UpdateFailure.STORAGE, error)
  }
}
