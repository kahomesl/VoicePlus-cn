package voice.features.playbackScreen.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import voice.core.data.CaptionBinding
import voice.core.data.CaptionPreferences
import voice.core.data.ChapterId
import voice.features.playbackScreen.CaptionDocument
import voice.features.playbackScreen.loadLocalCaptions

internal class CaptionTrack(
  val file: ChapterId,
  private val preferences: CaptionPreferences,
) {
  var binding by mutableStateOf(preferences.read(file))
    private set
  var document by mutableStateOf<CaptionDocument?>(null)
  var selectionError by mutableStateOf<Int?>(null)
  var request by mutableStateOf(Request())
    private set

  class Request(val chosen: String? = null)

  fun reload(chosen: String? = null) {
    selectionError = null
    request = Request(chosen)
  }

  fun restoreAutomatic() {
    save(CaptionBinding())
    reload()
  }

  fun save(value: CaptionBinding) {
    preferences.save(file, value)
    binding = value
  }
}

@Composable
internal fun rememberCaptionTrack(file: ChapterId): CaptionTrack {
  val context = LocalContext.current.applicationContext
  val store = remember(context) { CaptionPreferences(context) }
  val track = remember(file) { CaptionTrack(file, store) }
  LaunchedEffect(track, track.request) {
    val chosen = track.request.chosen
    val uri = chosen ?: track.binding.uri
    if (chosen == null) track.document = null
    val result = loadLocalCaptions(context, file, uri, persistGrant = chosen != null)
    if (chosen != null && result.error != null) {
      // Never overwrite a working binding with an unreadable or malformed document.
      track.selectionError = result.error
    } else {
      if (chosen != null && chosen != track.binding.uri) track.save(CaptionBinding(uri = chosen))
      track.document = result
    }
  }
  return track
}
