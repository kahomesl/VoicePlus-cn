package voice.features.playbackScreen

import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import voice.core.data.ChapterId
import voice.core.strings.R

@RunWith(RobolectricTestRunner::class)
class LocalCaptionsTest {
  @get:Rule val folder = TemporaryFolder()

  @Test fun reloadFindsANewSidecarAndReportsBothFilenames() = runBlocking {
    val context = RuntimeEnvironment.getApplication()
    val file = ChapterId(Uri.fromFile(folder.newFile("江岸.m4b")).toString())
    assertEquals(R.string.caption_missing, loadLocalCaptions(context, file, null).error)
    folder.newFile("江岸.LRC").writeText("[12:30]渡口")
    val result = loadLocalCaptions(context, file, null)
    assertEquals("江岸.m4b", result.audioName)
    assertEquals("江岸.LRC", result.captionName)
    assertEquals("渡口", result.cues.captionAt(750_000))
  }

  @Test fun unavailableManualDocumentNeverFallsBackToADifferentSidecar() = runBlocking {
    val context = RuntimeEnvironment.getApplication()
    val file = ChapterId(Uri.fromFile(folder.newFile("track.mp3")).toString())
    folder.newFile("track.lrc").writeText("[00:00]other language")
    val result = loadLocalCaptions(context, file, "content://demo/document/selected.lrc")
    assertEquals(R.string.caption_grant_lost, result.error)
    assertTrue(result.cues.isEmpty())
  }

  @Test fun malformedAndOversizedSubtitlesShowDifferentErrors() = runBlocking {
    val context = RuntimeEnvironment.getApplication()
    val file = ChapterId(Uri.fromFile(folder.newFile("audio.m4a")).toString())
    val lrc = folder.newFile("audio.lrc")
    lrc.writeText("[00:00]\nmalformed")
    assertEquals(R.string.caption_invalid, loadLocalCaptions(context, file, null).error)
    lrc.writeBytes(ByteArray(4 * 1024 * 1024 + 1))
    assertEquals(R.string.caption_too_large, loadLocalCaptions(context, file, null).error)
  }
}
