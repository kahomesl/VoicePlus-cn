package voice.core.data

import android.content.Context
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A positive delay displays this track's cues later. Never write changes back to the LRC itself. */
@Serializable
public data class CaptionBinding(
  val uri: String? = null,
  val offsetMs: Long = 0L,
) {
  init {
    require(offsetMs in -86_400_000L..86_400_000L)
    if (uri != null) {
      val parsed = uri.toUri()
      require(uri.length <= 8192 && parsed.scheme == "content" && !parsed.authority.isNullOrBlank())
    }
  }
}

public class CaptionPreferences(context: Context) {
  private val prefs = context.getSharedPreferences("voice_caption_bindings", Context.MODE_PRIVATE)

  public fun read(chapter: ChapterId): CaptionBinding = decode(prefs.getString(chapter.value, null)) ?: CaptionBinding()

  public fun save(
    chapter: ChapterId,
    binding: CaptionBinding,
  ) {
    prefs.edit {
      if (binding == CaptionBinding()) remove(chapter.value) else putString(chapter.value, Json.encodeToString(binding))
    }
  }

  public fun bindings(): Map<String, CaptionBinding> = buildMap {
    prefs.all.forEach { (id, raw) -> decode(raw)?.let { put(id, it) } }
  }

  /** A single validated editor transaction for backup restore. */
  public fun replace(bindings: Map<String, CaptionBinding>) {
    val encoded = bindings.filterValues { it != CaptionBinding() }.mapValues { Json.encodeToString(it.value) }
    prefs.edit(commit = true) {
      clear()
      encoded.forEach { (key, value) -> putString(key, value) }
    }
  }

  private fun decode(raw: Any?): CaptionBinding? {
    if (raw !is String) return null
    return runCatching { Json.decodeFromString<CaptionBinding>(raw) }.getOrNull()
  }
}
