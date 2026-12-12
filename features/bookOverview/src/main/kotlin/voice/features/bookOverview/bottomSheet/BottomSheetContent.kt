package voice.features.bookOverview.bottomSheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist

@Composable
internal fun BottomSheetContent(
  state: EditBookBottomSheetState,
  onItemClick: (BottomSheetItem) -> Unit,
) {
  LibrarySheetContent {
    Column(
      Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 18.dp)
        .libraryGlass(RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState()).padding(6.dp),
    ) {
      state.items.forEach { item ->
        LibraryActionRow(stringResource(item.titleRes), item.icon, destructive = item == BottomSheetItem.DeleteBook) {
          onItemClick(item)
        }
      }
    }
  }
}

@Composable
internal fun LibrarySheetContent(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.fillMaxWidth().libraryMist()) {
    Box(
      Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 4.dp)
        .size(38.dp, 5.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .18f), CircleShape),
    )
    content()
  }
}

@Composable
internal fun LibraryActionRow(
  text: String,
  icon: ImageVector,
  enabled: Boolean = true,
  destructive: Boolean = false,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(icon, null, Modifier.size(21.dp), tint = if (destructive) colors.error else libraryAccent())
    Text(text, color = if (destructive) colors.error else colors.onSurface)
  }
}
