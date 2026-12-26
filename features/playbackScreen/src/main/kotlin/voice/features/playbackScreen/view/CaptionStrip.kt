package voice.features.playbackScreen.view

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import voice.core.data.ChapterId
import voice.features.playbackScreen.CaptionCue
import voice.features.playbackScreen.captionIndexAt
import voice.features.playbackScreen.loadLocalCaptions
import kotlin.math.abs

@Composable
internal fun CaptionStrip(
  audioFile: ChapterId?,
  positionMs: Long,
  modifier: Modifier = Modifier,
) {
  if (audioFile == null) return
  val context = LocalContext.current.applicationContext
  // Keep the last settled height across file changes, but never show the previous file's words.
  var reserveSpace by remember { mutableStateOf(false) }
  key(audioFile) {
    var cues by remember { mutableStateOf(emptyList<CaptionCue>()) }
    LaunchedEffect(context) {
      cues = loadLocalCaptions(context, audioFile)
      reserveSpace = cues.isNotEmpty()
    }
    val active = cues.captionIndexAt(positionMs)
    // A timed gap clears the text without changing the jacket size or moving the controls.
    if (active < 0) {
      if (reserveSpace) Box(modifier)
    } else {
      val animate = animationsEnabled()
      AnimatedContent(
        targetState = active,
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center,
        transitionSpec = {
          // An actual seek must never scroll through intermediate subtitles.
          if (animate && abs(targetState - initialState) == 1) {
            val direction = if (targetState > initialState) 1 else -1
            val enter = slideInVertically(tween(260)) { direction * it / 4 } + fadeIn(tween(180))
            val exit = slideOutVertically(tween(220)) { -direction * it / 4 } + fadeOut(tween(125))
            (enter togetherWith exit).using(null)
          } else {
            (EnterTransition.None togetherWith ExitTransition.None).using(null)
          }
        },
        label = "currentSubtitle",
      ) { index ->
        CaptionWindow(cues, index)
      }
    }
  }
}

@Composable
private fun CaptionWindow(
  cues: List<CaptionCue>,
  index: Int,
) {
  val colors = MaterialTheme.colorScheme
  val text = cues[index].text
  val style = MaterialTheme.typography.titleMedium.copy(
    fontSize = 18.sp,
    lineHeight = 25.sp,
    fontWeight = FontWeight.SemiBold,
    textAlign = TextAlign.Center,
  )
  val measurer = rememberTextMeasurer()
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val lineHeight = with(LocalDensity.current) { 21.sp.toDp() }
    val textHeight = measurer.measure(text, style, constraints = Constraints(maxWidth = constraints.maxWidth)).size.height
    // Give long sentences and larger fonts the full viewport before sacrificing any of the active text.
    val preview = with(LocalDensity.current) { textHeight.toDp() + lineHeight * 2 + 10.dp <= maxHeight }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      if (preview) ContextLine(cues.getOrNull(index - 1)?.text, Modifier.height(lineHeight))
      Text(
        text = text,
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        style = style,
        color = colors.onSurface,
      )
      if (preview) ContextLine(cues.getOrNull(index + 1)?.text, Modifier.height(lineHeight))
    }
  }
}

@Composable
private fun ContextLine(
  text: String?,
  modifier: Modifier = Modifier,
) {
  Box(modifier.fillMaxWidth().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
    if (!text.isNullOrBlank()) {
      Text(
        text = text.replace('\n', ' '),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .50f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
