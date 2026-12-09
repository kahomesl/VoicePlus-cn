package voice.features.bookOverview.views

import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.ui.glassSurface
import voice.core.ui.rememberCoverColor
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.core.strings.R as StringsR

@Composable
internal fun NowPlayingBar(
  book: BookOverviewItemViewState,
  playing: Boolean,
  backdrop: LayerBackdrop?,
  tintFromCover: Boolean,
  onOpen: () -> Unit,
  onOpenQueue: () -> Unit,
  onPlayPause: () -> Unit,
) {
  val coverTint = rememberCoverColor(book.cover.takeIf { tintFromCover })
  val accent = coverTint?.takeIf { it.alpha > 0f } ?: MaterialTheme.colorScheme.primary
  val base = lerp(accent, Color(0xFF101722), .55f)
  val edge = lerp(base, Color(0xFF0E1420), .48f)
  val chapter = book.chapterName?.takeUnless { it.isBlank() || it == book.name }
  val route = if (Build.VERSION.SDK_INT >= 30) selectedAudioRoute() else null
  Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 3.dp)) {
    Column(
      Modifier.fillMaxWidth().testTag("now-playing")
        .glassSurface(RoundedCornerShape(11.dp), backdrop, base)
        .background(Brush.horizontalGradient(listOf(base.copy(alpha = .62f), edge.copy(alpha = .83f)))),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          Modifier.weight(1f).clickable(onClick = onOpen).heightIn(min = 60.dp).padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ListeningCover(book, Modifier.size(44.dp), RoundedCornerShape(5.dp))
          Column(Modifier.weight(1f)) {
            Text(book.name, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              val secondary = lerp(Color.White, accent, .17f)
              if (route != null) Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(13.dp), tint = secondary)
              val detail = listOfNotNull(route, chapter).joinToString(" · ").ifEmpty { book.statusLabel() }
              Text(detail, color = secondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        IconButton(onClick = onOpenQueue) {
          Icon(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(StringsR.string.up_next), tint = Color.White.copy(alpha = .86f))
        }
        IconButton(onClick = onPlayPause) {
          Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) StringsR.string.pause else StringsR.string.play),
            Modifier.size(32.dp),
            tint = Color.White,
          )
        }
      }
      LinearProgressIndicator(
        progress = { book.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = Color.White,
        trackColor = Color.White.copy(alpha = .22f),
        strokeCap = StrokeCap.Butt,
        gapSize = 0.dp,
        drawStopIndicator = {},
      )
    }
  }
}

/** The selected system media route, including changes while the library is visible. */
@RequiresApi(30)
@Composable
private fun selectedAudioRoute(): String? {
  val context = LocalContext.current
  val router = remember(context) { MediaRouter2.getInstance(context) }
  fun selected() = router.systemController.selectedRoutes.firstOrNull()
  var route by remember(router) { mutableStateOf(selected()) }
  DisposableEffect(router) {
    val callback = object : MediaRouter2.ControllerCallback() {
      override fun onControllerUpdated(controller: MediaRouter2.RoutingController) {
        route = selected()
      }
    }
    router.registerControllerCallback(context.mainExecutor, callback)
    // Subscribe passively so the system delivers route changes without scanning for devices.
    val routes = object : MediaRouter2.RouteCallback() {}
    val preference = RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build()
    router.registerRouteCallback(context.mainExecutor, routes, preference)
    route = selected()
    onDispose {
      router.unregisterRouteCallback(routes)
      router.unregisterControllerCallback(callback)
    }
  }
  return when (route?.type) {
    MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> stringResource(StringsR.string.audio_output_speaker)
    else -> route?.name?.toString()?.takeIf { it.isNotBlank() }
  }
}
