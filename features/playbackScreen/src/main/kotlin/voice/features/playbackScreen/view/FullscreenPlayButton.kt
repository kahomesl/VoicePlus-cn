// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import voice.core.ui.glassSurface
import voice.core.strings.R as StringsR

@Composable
internal fun FullscreenPlayButton(
  playing: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 104.dp,
) {
  val haptics = LocalHapticFeedback.current
  val animate = animationsEnabled()
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && animate) 0.95f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
    label = "glassPress",
  )
  val colors = MaterialTheme.colorScheme
  val actionLabel = stringResource(if (playing) StringsR.string.pause else StringsR.string.play)
  Box(
    modifier = modifier.size(size)
      .semantics { contentDescription = actionLabel }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
      ) {
        haptics.performHapticFeedback(if (playing) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        onClick()
      }
      .testTag(if (playing) "pause" else "play"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier.fillMaxSize()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .glassSurface(CircleShape, LocalPlayerBackdrop.current, colors.primaryContainer)
        .drawWithCache {
          val sheen = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(this.size.width * 0.30f, -this.size.height * 0.12f),
            radius = this.size.width * 0.80f,
          )
          val rim = Brush.radialGradient(
            0.82f to Color.Transparent,
            0.97f to colors.primary.copy(alpha = 0.12f),
            1f to Color.Transparent,
          )
          onDrawBehind {
            drawCircle(brush = sheen)
            drawCircle(brush = rim)
          }
        }
        .indication(interactionSource, ripple(color = colors.onPrimaryContainer)),
      contentAlignment = Alignment.Center,
    ) {
      Crossfade(targetState = playing, modifier = Modifier.fillMaxSize(0.52f), animationSpec = tween(120), label = "transportGlyph") { active ->
        Icon(
          imageVector = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          tint = colors.onPrimaryContainer,
        )
      }
    }
  }
}
