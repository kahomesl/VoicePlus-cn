package voice.features.folderPicker.selectType

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import voice.core.ui.GlassSheet
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.folderPicker.FolderChoice
import voice.features.folderPicker.FolderTypeIcon
import voice.core.strings.R as StringsR

@Composable
internal fun FolderModeSheet(
  viewState: SelectFolderTypeViewState,
  onModeSelect: (FolderMode) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val close: () -> Unit = {
    scope.launch {
      sheetState.hide()
      if (!sheetState.isVisible) onDismiss()
    }
  }
  GlassSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = null,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth().libraryMist()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
    ) {
      Box(
        Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 4.dp)
          .size(38.dp, 5.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .18f), CircleShape),
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          modifier = Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() },
          text = stringResource(StringsR.string.folder_mode_sheet_title, viewState.folderName),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        IconButton(onClick = close) {
          Icon(
            Icons.Outlined.Close,
            stringResource(StringsR.string.close),
            Modifier.libraryGlass(CircleShape).padding(8.dp).size(20.dp),
          )
        }
      }
      Column(
        modifier = Modifier
          .padding(top = 8.dp)
          .libraryGlass(RoundedCornerShape(24.dp)).padding(6.dp)
          .selectableGroup(),
      ) {
        FolderMode.entries.forEach { mode ->
          FolderModeOption(
            mode = mode,
            viewState = viewState,
            onClick = {
              onModeSelect(mode)
              close()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun FolderModeOption(
  mode: FolderMode,
  viewState: SelectFolderTypeViewState,
  onClick: () -> Unit,
) {
  val selected = mode == viewState.selectedMode
  val books = viewState.booksByMode?.get(mode).orEmpty()
  val accent = libraryAccent()
  val highlight by animateColorAsState(
    accent.copy(alpha = if (selected) .10f else 0f),
    tween(170),
    label = "Folder grouping",
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(highlight)
      .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
      .padding(horizontal = 12.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    FolderTypeIcon(mode.toFolderType())
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = mode.optionTitle(viewState.folderName),
        style = MaterialTheme.typography.titleMedium,
      )
      val summary = mode.summary(books)
      if (summary.isNotBlank()) {
        Text(
          text = summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (mode == viewState.guessedMode) {
          Text(
            modifier = Modifier.background(accent.copy(alpha = 0.12f), CircleShape)
              .padding(horizontal = 9.dp, vertical = 3.dp),
            text = stringResource(StringsR.string.folder_mode_guess),
            color = accent,
            style = MaterialTheme.typography.labelMedium,
          )
        }
        Text(
          modifier = Modifier.align(Alignment.CenterVertically),
          text = pluralStringResource(StringsR.plurals.folder_mode_book_count, books.size, books.size),
          style = MaterialTheme.typography.labelLarge,
          color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    FolderChoice(selected)
  }
}

@Composable
private fun FolderMode.summary(books: List<SelectFolderTypeViewState.Book>): String {
  return when (this) {
    FolderMode.SingleBook -> stringResource(StringsR.string.folder_mode_single_summary)
    FolderMode.Audiobooks,
    FolderMode.Authors,
    -> {
      val examples = books.take(3).joinToString(separator = ", ") { it.name }
      if (books.size > 3) "$examples, …" else examples
    }
  }
}

@Composable
internal fun FolderMode.optionTitle(folderName: String): String {
  val res = when (this) {
    FolderMode.SingleBook -> StringsR.string.folder_mode_single_option
    FolderMode.Audiobooks -> StringsR.string.folder_mode_root_option
    FolderMode.Authors -> StringsR.string.folder_mode_author_option
  }
  return stringResource(res, folderName)
}
