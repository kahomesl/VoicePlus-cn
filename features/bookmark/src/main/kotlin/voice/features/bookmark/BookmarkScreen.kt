package voice.features.bookmark

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.data.BookId
import voice.core.data.Bookmark
import voice.core.ui.GlassTopAppBar
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.bookmark.dialogs.AddBookmarkDialog
import voice.features.bookmark.dialogs.EditBookmarkDialog
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import java.util.UUID
import voice.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface Graph {
  val bookmarkViewModelFactory: BookmarkViewModel.Factory
}

@ContributesTo(AppScope::class)
interface BookmarkProvider {

  @Provides
  @IntoSet
  fun bookmarkNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.Bookmarks> { key ->
    NavEntry(key) {
      BookmarkScreen(bookId = key.bookId)
    }
  }
}

@Composable
fun BookmarkScreen(bookId: BookId) {
  val viewModel = retain(bookId.value) {
    rootGraphAs<Graph>().bookmarkViewModelFactory.create(bookId)
  }
  val snackbarHostState = remember { SnackbarHostState() }
  val deletedMessage = stringResource(id = StringsR.string.bookmark_deleted)
  val undoLabel = stringResource(id = StringsR.string.undo)
  val unavailableMessage = stringResource(id = StringsR.string.bookmark_unavailable)
  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { effect ->
      when (effect) {
        is BookmarkViewEffect.BookmarkDeleted -> {
          val result = snackbarHostState.showSnackbar(
            message = deletedMessage,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
          )
          if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoDelete(effect.bookmark)
          }
        }
        BookmarkViewEffect.BookmarkUnavailable -> {
          snackbarHostState.showSnackbar(message = unavailableMessage)
        }
      }
    }
  }
  val viewState = viewModel.viewState()
  BookmarkScreen(
    viewState = viewState,
    snackbarHostState = snackbarHostState,
    onClose = viewModel::closeScreen,
    onAdd = viewModel::onAddClick,
    onQuickAdd = viewModel::addQuickBookmark,
    onDelete = viewModel::deleteBookmark,
    onEdit = viewModel::onEditClick,
    onScrollConfirm = viewModel::onScrollConfirm,
    onClick = viewModel::selectBookmark,
    onNewBookmarkNameChoose = viewModel::addBookmark,
    onCloseDialog = viewModel::closeDialog,
    onEditBookmark = viewModel::editBookmark,
  )
}

@Composable
internal fun BookmarkScreen(
  viewState: BookmarkViewState,
  snackbarHostState: SnackbarHostState,
  onClose: () -> Unit,
  onAdd: () -> Unit,
  onQuickAdd: () -> Unit,
  onDelete: (Bookmark.Id) -> Unit,
  onEdit: (Bookmark.Id) -> Unit,
  onScrollConfirm: () -> Unit,
  onClick: (Bookmark.Id) -> Unit,
  onCloseDialog: () -> Unit,
  onNewBookmarkNameChoose: (String) -> Unit,
  onEditBookmark: (Bookmark.Id, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.libraryMist(),
    containerColor = Color.Transparent,
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState)
    },
    topBar = {
      GlassTopAppBar(
        title = { Text(text = stringResource(id = StringsR.string.bookmark)) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(id = StringsR.string.close),
            )
          }
        },
        actions = {
          IconButton(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = stringResource(id = StringsR.string.bookmark_add_named))
          }
        },
      )
    },
    floatingActionButtonPosition = FabPosition.Center,
    floatingActionButton = {
      Row(
        Modifier.libraryAction(CircleShape).clickable(role = Role.Button, onClick = onQuickAdd)
          .heightIn(min = 52.dp).padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = Color.White)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(id = StringsR.string.bookmark_type_quick), fontWeight = FontWeight.SemiBold, color = Color.White)
      }
    },
  ) { paddingValues ->
    val lazyListState = rememberLazyListState()
    LaunchedEffect(viewState.shouldScrollTo, onScrollConfirm) {
      val index = viewState.bookmarks.indexOfFirst { it.id == viewState.shouldScrollTo }
      if (index != -1) {
        lazyListState.animateScrollToItem(index)
        onScrollConfirm()
      }
    }
    if (viewState.bookmarks.isEmpty()) {
      Box(Modifier.fillMaxSize().padding(paddingValues).padding(bottom = 72.dp), contentAlignment = Alignment.Center) {
        Column(
          Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onAdd).padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Outlined.BookmarkAdd, null, Modifier.size(56.dp), tint = libraryAccent())
          Text(stringResource(StringsR.string.bookmark_add_named), style = MaterialTheme.typography.titleMedium)
        }
      }
    } else {
      LazyColumn(
        state = lazyListState,
        modifier = Modifier.padding(paddingValues),
      ) {
        items(
          items = viewState.bookmarks,
          key = { it.id.value.toString() },
        ) { bookmark ->
          BookmarkItem(
            modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp).libraryGlass(RoundedCornerShape(22.dp)),
            bookmark = bookmark,
            onDelete = onDelete,
            onEdit = onEdit,
            onClick = onClick,
          )
        }
        item { Spacer(Modifier.size(92.dp)) }
      }
    }
  }

  when (viewState.dialogViewState) {
    BookmarkDialogViewState.AddBookmark -> {
      AddBookmarkDialog(
        onDismissRequest = onCloseDialog,
        onBookmarkNameChoose = onNewBookmarkNameChoose,
      )
    }
    BookmarkDialogViewState.None -> {
    }
    is BookmarkDialogViewState.EditBookmark -> {
      EditBookmarkDialog(
        onDismissRequest = onCloseDialog,
        onEditBookmark = onEditBookmark,
        bookmarkId = viewState.dialogViewState.id,
        initialTitle = viewState.dialogViewState.title ?: "",
      )
    }
  }
}

@Composable
internal fun BookmarkItem(
  bookmark: BookmarkItemViewState,
  onDelete: (Bookmark.Id) -> Unit,
  onEdit: (Bookmark.Id) -> Unit,
  onClick: (Bookmark.Id) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val accent = libraryAccent()
  val card = if (MaterialTheme.colorScheme.surface.luminance() < .4f) Color(0xFF24262E) else Color.White
  SwipeToDismissBox(
    modifier = modifier,
    onDismiss = {
      if (it == SwipeToDismissBoxValue.StartToEnd) {
        onDelete(bookmark.id)
      }
    },
    enableDismissFromEndToStart = false,
    backgroundContent = {
      Box(
        Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.error),
      ) {
        Icon(
          modifier = Modifier
            .padding(start = 16.dp)
            .align(Alignment.CenterStart),
          imageVector = Icons.Outlined.Delete,
          contentDescription = stringResource(id = StringsR.string.delete),
          tint = Color.White,
        )
      }
    },
    state = rememberSwipeToDismissBoxState(),
    content = {
      ListItem(
        colors = ListItemDefaults.colors(containerColor = card),
        modifier = Modifier
          .background(card)
          .clickable { onClick(bookmark.id) }
          .padding(vertical = 4.dp),
        headlineContent = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              modifier = Modifier.weight(1F),
              text = bookmark.title,
              fontWeight = FontWeight.SemiBold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              modifier = Modifier.padding(start = 8.dp).widthIn(max = 112.dp)
                .background(accent.copy(alpha = .09f), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
              text = stringResource(
                when (bookmark.type) {
                  BookmarkType.Manual -> StringsR.string.bookmark_type_manual
                  BookmarkType.QuickBookmark -> StringsR.string.bookmark_type_quick
                  BookmarkType.SleepTimer -> StringsR.string.bookmark_type_sleep_timer
                },
              ),
              color = accent,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        },
        trailingContent = {
          Box {
            IconButton(
              onClick = {
                expanded = !expanded
              },
              content = {
                Icon(
                  imageVector = Icons.Default.MoreHoriz,
                  contentDescription = stringResource(id = StringsR.string.popup_edit),
                )
              },
            )
            DropdownMenu(
              expanded = expanded,
              onDismissRequest = { expanded = false },
              shape = RoundedCornerShape(20.dp),
              containerColor = card,
              shadowElevation = 6.dp,
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(id = StringsR.string.popup_edit)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                onClick = {
                  expanded = false
                  onEdit(bookmark.id)
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(id = StringsR.string.remove), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                  expanded = false
                  onDelete(bookmark.id)
                },
              )
            }
          }
        },
        supportingContent = {
          Column {
            Text(
              text = stringResource(
                StringsR.string.bookmark_position,
                bookmark.chapterPosition,
                bookmark.bookPosition,
              ),
              modifier = Modifier.padding(vertical = 3.dp),
              style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            )
            Text(
              text = stringResource(
                StringsR.string.bookmark_saved,
                DateUtils.getRelativeTimeSpanString(
                  bookmark.addedAt.toEpochMilli(),
                  System.currentTimeMillis(),
                  DateUtils.MINUTE_IN_MILLIS,
                  DateUtils.FORMAT_ABBREV_RELATIVE,
                ),
              ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        },
      )
    },
  )
}

@Composable
@Preview
private fun BookmarkItemPreview() {
  BookmarkItem(
    bookmark = BookmarkItemViewState(
      title = "Bookmark 1",
      chapterPosition = "10:10",
      bookPosition = "12:12:12",
      addedAt = java.time.Instant.now(),
      type = BookmarkType.QuickBookmark,
      id = Bookmark.Id(UUID.randomUUID()),
    ),
    onDelete = {},
    onEdit = { },
    onClick = {},
  )
}
