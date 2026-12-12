package voice.features.bookOverview.views

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

@Composable
internal fun SelectionMark(
  state: ToggleableState,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  overCover: Boolean = false,
) {
  val colors = MaterialTheme.colorScheme
  val mark = modifier.size(24.dp).alpha(if (enabled) 1f else 0.45f)
  val ring = if (overCover) mark.background(Color.Black.copy(alpha = 0.22f), CircleShape).border(1.5.dp, Color.White, CircleShape) else mark
  if (state == ToggleableState.Off) {
    Box(if (overCover) ring else mark.border(1.5.dp, colors.outline, CircleShape))
  } else {
    Icon(
      if (state == ToggleableState.On) Icons.Outlined.Check else Icons.Outlined.Remove,
      contentDescription = null,
      modifier = ring.background(colors.primary, CircleShape).padding(3.dp),
      tint = colors.onPrimary,
    )
  }
}
