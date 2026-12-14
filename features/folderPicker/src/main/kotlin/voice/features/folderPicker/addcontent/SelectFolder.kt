package voice.features.folderPicker.addcontent

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import voice.core.ui.libraryAccent
import voice.core.ui.libraryMist
import voice.features.folderPicker.R
import voice.features.folderPicker.folderPicker.FileTypeSelection
import voice.navigation.Origin
import voice.core.strings.R as StringsR

@Composable
internal fun SelectFolder(
  onBack: () -> Unit,
  onAdd: (FileTypeSelection, Uri) -> Unit,
  origin: Origin,
  modifier: Modifier = Modifier,
  onSkip: () -> Unit = {},
) {
  Scaffold(
    modifier = modifier.libraryMist(),
    containerColor = Color.Transparent,
    topBar = {
      SelectFolderAppBar(onBack)
    },
    content = { contentPadding ->
      Column(
        Modifier.fillMaxSize().padding(contentPadding).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        if (shouldShowImage()) {
          Box(
            modifier = Modifier.size(220.dp)
              .background(Brush.radialGradient(listOf(libraryAccent().copy(alpha = 0.22f), Color.Transparent)), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              modifier = Modifier.size(200.dp, 164.dp),
              painter = painterResource(id = R.drawable.folder_type_artwork),
              contentDescription = null,
            )
          }
        }

        Column(
          Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(bottom = 32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Spacer(modifier = Modifier.size(8.dp))

          Text(
            modifier = Modifier.padding(horizontal = 24.dp),
            text = stringResource(
              when (origin) {
                Origin.Default -> StringsR.string.select_folder_title_default
                Origin.Onboarding -> StringsR.string.select_folder_title_onboarding
              },
            ),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.size(14.dp))
          Text(
            modifier = Modifier.padding(horizontal = 24.dp),
            text = stringResource(StringsR.string.folder_add_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.size(32.dp))
          // saved, so the tips survive a rotation; a new visit starts without them
          var help by rememberSaveable { mutableStateOf<FolderHelp?>(null) }
          var answer by rememberSaveable { mutableStateOf<FolderHelpAnswer?>(null) }
          ContentTypeChoices(
            onAdd = onAdd,
            onFolderPickerCancel = { if (help == null) help = FolderHelp.PickerClosed },
            onNoPicker = { help = FolderHelp.NoPicker },
            modifier = Modifier.padding(horizontal = 24.dp),
          )
          if (origin == Origin.Onboarding) {
            TextButton(onClick = onSkip) {
              Text(stringResource(StringsR.string.lv_skip), color = libraryAccent(), textAlign = TextAlign.Center)
            }
          }
          help?.let { shownHelp ->
            FolderHelpCard(
              help = shownHelp,
              answer = answer,
              onAnswer = { answer = it },
              modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            )
          }
        }
      }
    },
  )
}

@Composable
private fun shouldShowImage(): Boolean {
  val localWindowInfo = LocalWindowInfo.current
  val thresholdPx = with(LocalDensity.current) { 600.dp.toPx() }
  return localWindowInfo.containerSize.height > thresholdPx
}

@Composable
@Preview
private fun SelectFolderPreview() {
  SelectFolder(
    onBack = {},
    onAdd = { _, _ -> },
    origin = Origin.Default,
  )
}
