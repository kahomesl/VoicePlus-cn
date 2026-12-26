package voice.core.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Animate only the icon, leaving the full touch target in place. */
@Composable
fun TransportIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  feedback: HapticFeedbackType = HapticFeedbackType.ContextClick,
  content: @Composable () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val source = remember { MutableInteractionSource() }
  val pressed by source.collectIsPressedAsState()
  val durationScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
  val scale by animateFloatAsState(
    if (pressed && (durationScale?.scaleFactor ?: 1f) > 0f) .90f else 1f,
    spring(dampingRatio = .68f, stiffness = Spring.StiffnessMedium),
    label = "transportPress",
  )
  IconButton(
    onClick = {
      haptics.performHapticFeedback(feedback)
      onClick()
    },
    modifier = modifier,
    interactionSource = source,
  ) {
    Box(
      Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
    ) {
      content()
    }
  }
}
