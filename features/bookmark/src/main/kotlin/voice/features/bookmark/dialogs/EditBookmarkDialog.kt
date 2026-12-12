package voice.features.bookmark.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import voice.core.data.Bookmark
import voice.core.ui.GlassAlertDialog
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.strings.R as StringsR

@Composable
internal fun EditBookmarkDialog(
  onDismissRequest: () -> Unit,
  onEditBookmark: (Bookmark.Id, String) -> Unit,
  bookmarkId: Bookmark.Id,
  initialTitle: String,
) {
  BookmarkNameDialog(
    title = stringResource(StringsR.string.bookmark_edit_title),
    initialTitle = initialTitle,
    isValid = { it.isNotEmpty() },
    onConfirm = { onEditBookmark(bookmarkId, it) },
    onDismissRequest = onDismissRequest,
  )
}

@Composable
internal fun BookmarkNameDialog(
  title: String,
  initialTitle: String,
  isValid: (String) -> Boolean,
  onConfirm: (String) -> Unit,
  onDismissRequest: () -> Unit,
) {
  var bookmarkTitle by rememberSaveable(initialTitle, stateSaver = TextFieldValue.Saver) {
    mutableStateOf(
      TextFieldValue(
        text = initialTitle,
        selection = TextRange(0, initialTitle.length),
      ),
    )
  }
  val focusRequester = remember { FocusRequester() }
  val enabled = isValid(bookmarkTitle.text)
  fun submit() {
    if (enabled) {
      onConfirm(bookmarkTitle.text)
      onDismissRequest()
    }
  }

  GlassAlertDialog(
    onDismissRequest = onDismissRequest,
    title = { Text(title) },
    text = {
      TextField(
        value = bookmarkTitle,
        onValueChange = { bookmarkTitle = it },
        label = { Text(stringResource(StringsR.string.bookmark_edit_hint)) },
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 8.dp)
          .libraryGlass(RoundedCornerShape(17.dp))
          .focusRequester(focusRequester),
        keyboardOptions = KeyboardOptions(
          capitalization = KeyboardCapitalization.Sentences,
          autoCorrectEnabled = true,
          keyboardType = KeyboardType.Text,
          imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        colors = TextFieldDefaults.colors(
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
          focusedLabelColor = libraryAccent(),
          cursorColor = libraryAccent(),
        ),
      )
    },
    confirmButton = {
      Button(onClick = ::submit, enabled = enabled) {
        Text(stringResource(StringsR.string.dialog_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismissRequest) {
        Text(stringResource(StringsR.string.dialog_cancel))
      }
    },
  )

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }
}
