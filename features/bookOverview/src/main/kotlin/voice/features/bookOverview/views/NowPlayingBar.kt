package voice.features.bookOverview.views

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.ui.glassSurface
import voice.core.ui.libraryAccent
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
  val accent by animateColorAsState(
    coverTint?.takeIf { it.alpha > 0f } ?: MaterialTheme.colorScheme.primary,
    animationSpec = tween(350),
    label = "Playing cover tint",
  )
  val dark = MaterialTheme.colorScheme.surface.luminance() < .4f
  val surface = if (dark) Color(0xFF171D2C) else Color.White
  val base = lerp(surface, accent, if (dark) .08f else .05f)
  val ink = MaterialTheme.colorScheme.onSurface
  val chapter = book.chapterName?.takeUnless { it.isBlank() || it == book.name }
  val route = if (Build.VERSION.SDK_INT >= 30) selectedAudioRoute() else null
  val fade = Brush.verticalGradient(listOf(surface.copy(alpha = 0f), surface.copy(alpha = .70f)))
  Box(Modifier.fillMaxWidth().background(fade).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 7.dp)) {
    Column(
      Modifier.fillMaxWidth().testTag("now-playing")
        .glassSurface(RoundedCornerShape(31.dp), backdrop, base, transmission = if (dark) .36f else .40f),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          Modifier.weight(1f).clickable(onClick = onOpen).heightIn(min = 60.dp).padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ListeningCover(book, Modifier.size(45.dp), RoundedCornerShape(15.dp))
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              book.name,
              color = ink,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              val secondary = ink.copy(alpha = .75f)
              if (route != null) Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(13.dp), tint = secondary)
              val detail = listOfNotNull(route, chapter).joinToString(" · ").ifEmpty { book.statusLabel() }
              Text(detail, color = secondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        IconButton(onClick = onOpenQueue) {
          Icon(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(StringsR.string.up_next), tint = ink)
        }
        val playInteraction = remember { MutableInteractionSource() }
        val pressed by playInteraction.collectIsPressedAsState()
        val scale by animateFloatAsState(
          if (pressed) .86f else 1f,
          spring(dampingRatio = .70f, stiffness = 480f),
          label = "Mini player press",
        )
        IconButton(onClick = onPlayPause, interactionSource = playInteraction) {
          Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) StringsR.string.pause else StringsR.string.play),
            Modifier.graphicsLayer {
              scaleX = scale
              scaleY = scale
            }.background(ink, CircleShape).padding(7.dp).size(26.dp),
            tint = surface,
          )
        }
      }
      LinearProgressIndicator(
        progress = { book.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f },
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 4.dp).height(2.dp),
        color = libraryAccent(),
        trackColor = ink.copy(alpha = .10f),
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
  val output = route ?: return null
  val builtInSpeaker = remember(context, output) {
    if (Build.VERSION.SDK_INT >= 34) {
      output.type == MediaRoute2Info.TYPE_BUILTIN_SPEAKER
    } else {
      // Older releases expose only a route name. Keep it if an external output could be active.
      val audio = context.getSystemService(AudioManager::class.java)
      val devices = audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
      output.isSystemRoute && devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } &&
        devices.all {
          it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ||
            it.type == AudioDeviceInfo.TYPE_TELEPHONY
        }
    }
  }
  return if (builtInSpeaker) {
    stringResource(StringsR.string.audio_output_speaker)
  } else {
    output.name.toString().takeIf { it.isNotBlank() }
  }
}
