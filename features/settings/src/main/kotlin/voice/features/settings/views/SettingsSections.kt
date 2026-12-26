package voice.features.settings.views

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import voice.core.ui.GlassSwitch
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass

@Composable
internal fun SettingsSection(
  title: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
    Text(
      modifier = Modifier.padding(horizontal = 14.dp).semantics { heading() },
      text = title,
      fontWeight = FontWeight.SemiBold,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    content()
  }
}

@Composable
internal fun SettingsGroup(content: @Composable () -> Unit) {
  Column(Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(24.dp))) { content() }
}

@Composable
internal fun SettingsDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(start = 56.dp),
    thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f),
  )
}

@Composable
internal fun SettingsRow(
  icon: ImageVector,
  tint: Color,
  title: String,
  modifier: Modifier = Modifier,
  summary: String? = null,
  value: String? = null,
  showChevron: Boolean = false,
  controls: @Composable () -> Unit = {},
) {
  Row(
    modifier = modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(30.dp)
        .background(
          Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.2f).compositeOver(tint), tint)),
          RoundedCornerShape(8.dp),
        ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
    }
    Column(
      Modifier.weight(1f).padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      if (summary != null) {
        Text(
          summary,
          style = MaterialTheme.typography.bodySmall,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (value != null) {
      Text(
        value,
        modifier = Modifier.widthIn(max = 128.dp).padding(vertical = 8.dp),
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    controls()
    if (showChevron) {
      Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
      )
    }
  }
}

@Composable
internal fun SettingsToggle(
  icon: ImageVector,
  tint: Color,
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  summary: String? = null,
  infoLabel: String? = null,
  onInfo: (() -> Unit)? = null,
) {
  val press = remember { MutableInteractionSource() }
  SettingsRow(
    icon = icon,
    tint = tint,
    title = title,
    modifier = modifier.toggleable(
      value = checked,
      role = Role.Switch,
      onValueChange = onCheckedChange,
      interactionSource = press,
      indication = LocalIndication.current,
    ),
    summary = summary,
  ) {
    if (onInfo != null) {
      IconButton(onClick = onInfo) {
        Icon(Icons.Outlined.Info, infoLabel, Modifier.size(21.dp), tint = libraryAccent())
      }
    }
    GlassSwitch(checked = checked, onCheckedChange = null, interactionSource = press)
  }
}

@Composable
internal fun SettingsChoice(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) libraryAccent().copy(alpha = .10f) else Color.Transparent)
      .selectable(selected, role = Role.RadioButton, onClick = onClick)
      .heightIn(min = 50.dp)
      .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      label,
      Modifier.weight(1f),
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
    )
    if (selected) {
      Icon(Icons.Outlined.Check, null, Modifier.libraryAction(CircleShape).padding(4.dp).size(16.dp), tint = Color.White)
    }
  }
}
