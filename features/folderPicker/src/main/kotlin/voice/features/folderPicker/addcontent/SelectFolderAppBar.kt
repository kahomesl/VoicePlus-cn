package voice.features.folderPicker.addcontent

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import voice.core.strings.R
import voice.core.ui.GlassTopAppBar

@Composable
internal fun SelectFolderAppBar(onBack: () -> Unit) {
  GlassTopAppBar(
    title = { },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
          contentDescription = stringResource(id = R.string.navigate_back),
        )
      }
    },
  )
}
