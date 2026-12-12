package voice.features.folderPicker.addcontent

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.logging.api.Logger
import voice.core.strings.R
import voice.features.folderPicker.FolderAction
import voice.features.folderPicker.folderPicker.FileTypeSelection
import voice.features.folderPicker.rememberFolderPicker

/**
 * Picking a folder is the way to go: it can hold one book or a whole library.
 * A single file is the exception, so it is quieter.
 */
@Composable
internal fun ContentTypeChoices(
  onAdd: (FileTypeSelection, Uri) -> Unit,
  onFolderPickerCancel: () -> Unit,
  onNoPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val openDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      onAdd(FileTypeSelection.File, uri)
    }
  }
  val pickFolder = rememberFolderPicker(
    onPick = { onAdd(FileTypeSelection.Folder, it) },
    onCancel = onFolderPickerCancel,
    onNoPicker = onNoPicker,
  )
  Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    FolderAction(
      label = stringResource(R.string.folder_add_action_folder),
      icon = Icons.Outlined.FolderOpen,
      onClick = pickFolder,
    )
    FolderAction(
      label = stringResource(R.string.folder_add_action_file),
      icon = Icons.Outlined.AudioFile,
      primary = false,
      onClick = {
        try {
          openDocumentLauncher.launch(arrayOf("*/*"))
        } catch (e: ActivityNotFoundException) {
          Logger.w(e, "Could not add file")
          onNoPicker()
        }
      },
    )
  }
}
