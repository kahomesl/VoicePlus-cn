package voice.features.bookOverview.deleteBook

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import voice.core.ui.GlassAlertDialog
import voice.features.bookOverview.views.SelectionMark
import voice.core.strings.R as StringsR

@Composable
internal fun DeleteBookDialog(
  viewState: DeleteBookViewState,
  onDismiss: () -> Unit,
  onConfirmRemove: () -> Unit,
  onToggleDeleteFiles: (Boolean) -> Unit,
) {
  GlassAlertDialog(
    scrollable = false,
    onDismissRequest = onDismiss,
    title = {
      Text(pluralStringResource(StringsR.plurals.library_remove_books_title, viewState.titles.size, viewState.titles.size))
    },
    confirmButton = {
      Button(
        onClick = onConfirmRemove,
        colors = if (viewState.alsoDeleteFiles) {
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          )
        } else {
          ButtonDefaults.buttonColors()
        },
      ) {
        Text(
          if (viewState.alsoDeleteFiles) {
            stringResource(StringsR.string.remove_book_and_delete)
          } else {
            stringResource(StringsR.string.remove_book_confirm)
          },
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.dialog_cancel))
      }
    },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
        item {
          Text(
            stringResource(
              if (viewState.alsoDeleteFiles) StringsR.string.library_remove_delete_audio else StringsR.string.library_remove_keep_audio,
            ),
          )
          if (!viewState.alsoDeleteFiles) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(StringsR.string.remove_book_restore_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().toggleable(
              value = viewState.alsoDeleteFiles,
              role = Role.Checkbox,
              onValueChange = onToggleDeleteFiles,
            ).padding(vertical = 8.dp),
          ) {
            SelectionMark(ToggleableState(viewState.alsoDeleteFiles), Modifier.padding(end = 8.dp))
            Text(stringResource(StringsR.string.remove_book_also_delete_files))
          }
        }
        items(viewState.titles.entries.toList(), key = { it.key.value }) { (id, title) ->
          Text(title, style = MaterialTheme.typography.bodyMedium)
          Text(
            text = id.toUri().lastPathSegment?.removePrefix("primary:") ?: id.value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
        }
      }
    },
  )
}
