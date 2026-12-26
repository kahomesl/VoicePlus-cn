package voice.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

@Composable
fun GlassSwitch(
  checked: Boolean,
  onCheckedChange: ((Boolean) -> Unit)?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val pressed by interactionSource.collectIsPressedAsState()
  val colors = MaterialTheme.colorScheme
  val track by animateColorAsState(if (checked) Color(0xFF2ABC66) else colors.onSurface.copy(alpha = 0.17f))
  val width by animateDpAsState(if (pressed) 31.dp else 26.dp, spring(stiffness = 700f))
  val travel by animateDpAsState(if (checked) 20.dp else 0.dp, spring(dampingRatio = 0.85f, stiffness = 550f))
  val input = if (onCheckedChange != null) {
    Modifier.toggleable(
      value = checked,
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      role = Role.Switch,
      onValueChange = onCheckedChange,
    ).minimumInteractiveComponentSize()
  } else {
    // The containing row owns the tap target and accessibility semantics.
    Modifier
  }
  Box(
    modifier.then(input)
      .alpha(if (enabled) 1f else 0.45f)
      .size(51.dp, 31.dp)
      .background(track, CircleShape)
      .padding(2.5.dp),
  ) {
    Box(
      Modifier
        .offset { IntOffset(travel.coerceIn(0.dp, 46.dp - width).roundToPx(), 0) }
        .size(width, 26.dp)
        .shadow(3.dp, CircleShape)
        .background(Color.White),
    )
  }
}
