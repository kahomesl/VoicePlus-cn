// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.ui.glassSurface
import voice.core.strings.R as StringsR

@Composable
internal fun FullscreenPlayButton(
  playing: Boolean,
  backdrop: LayerBackdrop?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 104.dp,
) {
  val haptics = LocalHapticFeedback.current
  val animate = animationsEnabled()
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && animate) .90f else 1f,
    animationSpec = spring(dampingRatio = .68f, stiffness = Spring.StiffnessMedium),
    label = "glassPress",
  )
  val colors = MaterialTheme.colorScheme
  val dark = colors.surface.luminance() < .4f
  val glass = lerp(if (dark) colors.surface else Color.White, colors.primaryContainer, if (dark) .57f else .16f)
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
        .glassSurface(CircleShape, backdrop, glass)
        .drawWithCache {
          val sheen = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = if (dark) .26f else .63f), Color.Transparent),
            center = Offset(this.size.width * 0.30f, -this.size.height * 0.12f),
            radius = this.size.width * 0.80f,
          )
          val rim = Brush.radialGradient(
            .76f to Color.Transparent,
            .95f to colors.primary.copy(alpha = .12f),
            1f to Color.White.copy(alpha = if (dark) .27f else .88f),
            radius = this.size.minDimension / 2,
          )
          onDrawBehind {
            drawCircle(brush = sheen)
            drawCircle(brush = rim)
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Crossfade(
        targetState = playing,
        modifier = Modifier.fillMaxSize(.37f),
        animationSpec = tween(130),
        label = "transportGlyph",
      ) { active ->
        Box(
          Modifier.fillMaxSize().drawWithCache {
            val side = this.size.minDimension
            val playPath = Path().apply {
              moveTo(0.14f * side, 0.15f * side)
              quadraticTo(0.14f * side, -0.01f * side, 0.28f * side, 0.06f * side)
              lineTo(0.90f * side, 0.41f * side)
              quadraticTo(1.04f * side, 0.50f * side, 0.90f * side, 0.59f * side)
              lineTo(0.28f * side, 0.94f * side)
              quadraticTo(0.14f * side, 1.01f * side, 0.14f * side, 0.85f * side)
              close()
            }
            onDrawBehind {
              if (active) {
                val bar = Size(side * 0.29f, side * 0.9f)
                val corner = CornerRadius(side * 0.085f)
                drawRoundRect(colors.onSurface, Offset(side * 0.12f, side * 0.05f), bar, corner)
                drawRoundRect(colors.onSurface, Offset(side * 0.59f, side * 0.05f), bar, corner)
              } else {
                drawPath(playPath, colors.onSurface)
              }
            }
          },
        )
      }
    }
  }
}
