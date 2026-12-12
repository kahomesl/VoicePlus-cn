package voice.features.playbackScreen.view

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import voice.core.data.BookId
import voice.core.ui.GeneratedCover
import voice.core.ui.ImmutableFile
import voice.core.ui.sharedBookCover
import voice.core.strings.R as StringsR

/**
 * @param glow a soft halo behind the cover in a colour picked from the artwork (the theme's primary
 * without artwork), rising while playing.
 */
@Composable
internal fun Cover(
  bookId: BookId,
  sharedTransitionScope: SharedTransitionScope?,
  onDoubleClick: () -> Unit,
  cover: ImmutableFile?,
  title: String,
  author: String?,
  bookJacket: Boolean,
  playing: Boolean,
  glow: Boolean,
  accent: Color,
) {
  // Both are read only while drawing the shadow, so the slow spring doesn't recompose the cover.
  val glowStrength = animateFloatAsState(
    targetValue = when {
      !glow -> 0f
      playing -> 1f
      else -> 0.4f
    },
    animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
    label = "coverGlow",
  )
  // Fades in from transparent, so the artwork's colour doesn't replace a fallback as it arrives.
  val glowColor = animateColorAsState(
    targetValue = accent,
    label = "coverGlowColor",
  )
  val shape = RoundedCornerShape(19.dp)
  val scale = animateFloatAsState(
    targetValue = if (playing || !animationsEnabled()) 1f else 0.93f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
    label = "coverScale",
  )
  val doubleTap by rememberUpdatedState(onDoubleClick)
  val glowAndDoubleTap = Modifier
    .graphicsLayer {
      scaleX = scale.value
      scaleY = scale.value
    }
    // A coloured drop shadow: the platform elevation shadow is too faint to carry a colour.
    .dropShadow(shape) {
      radius = 32.dp.toPx()
      spread = 1.dp.toPx()
      offset = Offset(0f, 13.dp.toPx())
      color = glowColor.value
      alpha = 0.48f * glowStrength.value
    }
    .shadow(10.dp, shape, clip = false)
    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { doubleTap() }) }
  val coverLabel = stringResource(StringsR.string.cover)
  var failed by remember(cover) { mutableStateOf(false) }
  Box(
    Modifier.fillMaxSize()
      .sharedBookCover(bookId, sharedTransitionScope)
      .then(glowAndDoubleTap)
      .clip(shape)
      .border(.8.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .46f), Color.Transparent)), shape)
      .semantics {
        contentDescription = coverLabel
        role = Role.Image
      },
  ) {
    if (cover == null || failed) {
      GeneratedCover(title, Modifier.fillMaxSize(), author)
    } else {
      AsyncImage(
        model = cover.file,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        alignment = if (bookJacket) Alignment.TopCenter else Alignment.Center,
        contentScale = ContentScale.Crop,
        onError = { failed = true },
      )
    }
  }
}
