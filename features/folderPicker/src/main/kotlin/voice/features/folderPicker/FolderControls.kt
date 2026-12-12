package voice.features.folderPicker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass

@Composable
internal fun FolderAction(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  enabled: Boolean = true,
  primary: Boolean = true,
) {
  val ink = if (primary) Color.White else libraryAccent()
  val surface = if (primary) Modifier.libraryAction(CircleShape) else Modifier.libraryGlass(CircleShape)
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(if (pressed) .975f else 1f, label = "Folder action")
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled) 1f else .5f
      }
      .then(surface)
      .clickable(
        interactionSource = interaction,
        indication = LocalIndication.current,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      )
      .heightIn(min = if (primary) 56.dp else 50.dp)
      .padding(horizontal = 20.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, null, Modifier.size(21.dp), tint = ink)
    Text(
      label,
      style = if (primary) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
      color = ink,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
internal fun FolderGlyph(
  icon: ImageVector,
  description: String? = null,
) {
  val accent = libraryAccent()
  Box(
    modifier = Modifier.size(40.dp).background(accent.copy(alpha = 0.12f), RoundedCornerShape(13.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = description, tint = accent, modifier = Modifier.size(22.dp))
  }
}

@Composable
internal fun FolderChoice(selected: Boolean) {
  val accent = libraryAccent()
  val dot by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "Folder choice")
  Box(
    modifier = Modifier.size(20.dp).border(
      width = 1.5.dp,
      color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
      shape = CircleShape,
    ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier.size(11.dp).graphicsLayer {
        scaleX = dot
        scaleY = dot
      }.background(accent, CircleShape),
    )
  }
}
