package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass

@Composable
internal fun ReaderSearch(
  query: String,
  label: String,
  onChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  BasicTextField(
    value = query,
    onValueChange = onChange,
    singleLine = true,
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
    cursorBrush = SolidColor(libraryAccent()),
    modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
    decorationBox = { input ->
      Row(
        Modifier.libraryGlass(CircleShape).heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariant)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
          if (query.isEmpty()) Text(label, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
          input()
        }
        if (query.isNotEmpty()) {
          IconButton(onClick = { onChange("") }) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.caption_clear))
          }
        }
      }
    },
  )
}
