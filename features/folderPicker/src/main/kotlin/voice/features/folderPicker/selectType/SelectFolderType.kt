package voice.features.folderPicker.selectType

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.ui.GlassTopAppBar
import voice.core.ui.VoiceTheme
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.folderPicker.FolderAction
import voice.features.folderPicker.FolderGlyph
import voice.features.folderPicker.rememberFolderPicker
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import voice.navigation.Origin
import voice.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface SelectFolderTypeGraph {
  val selectFolderTypeViewModelFactory: SelectFolderTypeViewModel.Factory
}

@ContributesTo(AppScope::class)
interface SelectFolderTypeProvider {

  @Provides
  @IntoSet
  fun selectFolderTypeNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.SelectFolderType> { key ->
    NavEntry(key) {
      SelectFolderType(
        uri = key.uri,
        origin = key.origin,
      )
    }
  }
}

@Composable
fun SelectFolderType(
  uri: Uri,
  origin: Origin,
) {
  val context = LocalContext.current
  val viewModel = retain(uri.toString(), origin.name) {
    rootGraphAs<SelectFolderTypeGraph>().selectFolderTypeViewModelFactory
      .create(
        uri = uri,
        origin = origin,
        documentFile = DocumentFile.fromTreeUri(context, uri)!!,
      )
  }
  SelectFolderType(
    viewState = viewModel.viewState(),
    onModeSelect = viewModel::selectMode,
    onAddClick = viewModel::add,
    onBackClick = viewModel::onCloseClick,
    onChooseAnotherFolder = viewModel::chooseAnotherFolder,
  )
}

@Composable
private fun SelectFolderType(
  viewState: SelectFolderTypeViewState,
  onModeSelect: (FolderMode) -> Unit,
  onAddClick: () -> Unit,
  onBackClick: () -> Unit,
  onChooseAnotherFolder: (Uri) -> Unit,
) {
  var showModes by rememberSaveable { mutableStateOf(false) }
  Scaffold(
    modifier = Modifier.libraryMist(),
    containerColor = Color.Transparent,
    topBar = {
      GlassTopAppBar(
        title = {},
        navigationIcon = {
          IconButton(onClick = onBackClick) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
              contentDescription = stringResource(StringsR.string.navigate_back),
            )
          }
        },
      )
    },
    bottomBar = {
      ReviewActions(
        viewState = viewState,
        onAddClick = onAddClick,
        onChooseAnotherFolder = rememberFolderPicker(onChooseAnotherFolder),
      )
    },
  ) { contentPadding ->
    ReviewContent(contentPadding = contentPadding, viewState = viewState, onChangeClick = { showModes = true })
  }
  if (showModes) {
    FolderModeSheet(
      viewState = viewState,
      onModeSelect = onModeSelect,
      onDismiss = { showModes = false },
    )
  }
}

@Composable
private fun ReviewContent(
  contentPadding: PaddingValues,
  viewState: SelectFolderTypeViewState,
  onChangeClick: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(contentPadding),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
  ) {
    item(key = "header") {
      ReviewHeader(viewState)
    }
    if (viewState.loading) {
      item(key = "loading") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = libraryAccent())
        }
      }
    } else {
      // A mode can give zero books even though another mode found some.
      if (viewState.hasBooksInAnyMode) {
        item(key = "mode") {
          Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 10.dp)) {
            FolderAction(
              label = stringResource(StringsR.string.folder_review_action_change),
              icon = Icons.Outlined.Tune,
              onClick = onChangeClick,
              primary = false,
            )
          }
        }
      }
      items(viewState.books, key = { it.id }) { book ->
        Row(
          modifier = Modifier.animateItem().widthIn(max = 600.dp).fillMaxWidth().libraryGlass(MaterialTheme.shapes.large)
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FolderGlyph(if (book.fileCount > 1) Icons.Outlined.FolderOpen else Icons.Outlined.AudioFile)
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(book.name, style = MaterialTheme.typography.titleMedium)
            Text(book.details(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

private val SelectFolderTypeViewState.hasBooksInAnyMode: Boolean
  get() = booksByMode?.values?.any { it.isNotEmpty() } == true

@Composable
private fun ReviewHeader(viewState: SelectFolderTypeViewState) {
  val empty = !viewState.loading && !viewState.hasBooksInAnyMode
  Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().animateContentSize(tween(180)).padding(horizontal = 6.dp, vertical = 12.dp)) {
    Text(
      modifier = Modifier.semantics {
        heading()
        liveRegion = LiveRegionMode.Polite
      },
      text = when {
        viewState.loading -> stringResource(StringsR.string.folder_review_loading, viewState.folderName)
        empty -> stringResource(StringsR.string.folder_review_empty_title, viewState.folderName)
        else -> pluralStringResource(StringsR.plurals.folder_review_title, viewState.books.size, viewState.books.size)
      },
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.Bold,
    )
    if (!viewState.loading) {
      Text(
        modifier = Modifier.padding(top = 8.dp),
        text = if (empty) {
          stringResource(StringsR.string.folder_review_empty_subtitle)
        } else {
          viewState.selectedMode.optionTitle(viewState.folderName)
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (viewState.existingTracks > 0) {
        Text(
          stringResource(StringsR.string.scan_picker_existing, viewState.existingTracks),
          modifier = Modifier.padding(top = 8.dp),
          style = MaterialTheme.typography.bodyMedium,
          color = libraryAccent(),
        )
      }
    }
  }
}

@Composable
private fun SelectFolderTypeViewState.Book.details(): String {
  return listOfNotNull(
    author,
    pluralStringResource(StringsR.plurals.folder_type_file_count, fileCount, fileCount),
  ).joinToString(separator = " · ")
}

@Composable
private fun ReviewActions(
  viewState: SelectFolderTypeViewState,
  onAddClick: () -> Unit,
  onChooseAnotherFolder: () -> Unit,
) {
  val empty = !viewState.loading && viewState.books.isEmpty()
  val surface = MaterialTheme.colorScheme.surface
  Box(
    modifier = Modifier.fillMaxWidth()
      .background(Brush.verticalGradient(listOf(Color.Transparent, surface.copy(alpha = .82f))))
      .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
      FolderAction(
        label = if (empty) {
          stringResource(StringsR.string.folder_add_action_folder)
        } else {
          pluralStringResource(StringsR.plurals.folder_review_action_add, viewState.books.size, viewState.books.size)
        },
        icon = if (empty) Icons.Outlined.FolderOpen else Icons.Outlined.Check,
        onClick = if (empty) onChooseAnotherFolder else onAddClick,
        enabled = !viewState.loading,
      )
    }
  }
}

@Preview
@Composable
private fun SelectFolderTypePreview() {
  val books = listOf(
    SelectFolderTypeViewState.Book(id = "dune", name = "Dune", author = "Frank Herbert", fileCount = 24),
    SelectFolderTypeViewState.Book(id = "hyperion", name = "Hyperion", author = null, fileCount = 31),
  )
  VoiceTheme {
    SelectFolderType(
      viewState = SelectFolderTypeViewState(
        folderName = "Audiobooks",
        selectedMode = FolderMode.Audiobooks,
        guessedMode = FolderMode.Audiobooks,
        booksByMode = FolderMode.entries.associateWith { books },
      ),
      onModeSelect = {},
      onAddClick = {},
      onBackClick = {},
      onChooseAnotherFolder = {},
    )
  }
}
