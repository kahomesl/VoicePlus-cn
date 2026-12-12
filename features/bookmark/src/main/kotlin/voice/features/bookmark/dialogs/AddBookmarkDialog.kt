package voice.features.bookmark.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR

@Composable
internal fun AddBookmarkDialog(
  onDismissRequest: () -> Unit,
  onBookmarkNameChoose: (String) -> Unit,
) {
  BookmarkNameDialog(
    title = stringResource(StringsR.string.bookmark),
    initialTitle = "",
    isValid = { it.isNotBlank() },
    onConfirm = onBookmarkNameChoose,
    onDismissRequest = onDismissRequest,
  )
}
