package voice.features.bookOverview.views.topbar

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.bookOverview.librivox.LvHost
import voice.features.bookOverview.librivox.LvTabs
import voice.features.bookOverview.search.BookSearchContent
import voice.features.bookOverview.search.BookSearchViewState
import voice.core.strings.R as StringsR

@Composable
internal fun ColumnScope.BookOverviewSearchBar(
  sharedTransitionScope: SharedTransitionScope?,
  horizontalPadding: Dp,
  onQueryChange: (String) -> Unit,
  onActiveChange: (Boolean) -> Unit,
  onBookFolderClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onSearchBookClick: (BookId) -> Unit,
  onSearchBookLongClick: (BookId) -> Unit,
  searchActive: Boolean,
  showAddBookHint: Boolean,
  showFolderPickerIcon: Boolean,
  searchViewState: BookSearchViewState,
) {
  var online by rememberSaveable { mutableStateOf(false) }
  var publicQuery by rememberSaveable { mutableStateOf<String?>(null) }
  val query = if (online) publicQuery.orEmpty() else searchViewState.query
  val update: (String) -> Unit = if (online) {
    { publicQuery = it }
  } else {
    onQueryChange
  }
  fun switch(source: Boolean) {
    if (source && publicQuery == null) publicQuery = searchViewState.query
    online = source
  }
  SearchBar(
    colors = SearchBarDefaults.colors(containerColor = Color.Transparent, dividerColor = Color.Transparent),
    inputField = {
      SearchBarDefaults.InputField(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).libraryGlass(CircleShape),
        placeholder = { Text(stringResource(if (online) StringsR.string.lv_query else StringsR.string.library_search)) },
        query = if (searchActive) query else "",
        onQueryChange = update,
        onSearch = update,
        expanded = searchActive,
        onExpandedChange = onActiveChange,
        leadingIcon = {
          TopBarLeadingIcon(
            searchActive = searchActive,
            onActiveChange = onActiveChange,
          )
        },
        trailingIcon = {
          if (searchActive && query.isNotEmpty()) {
            IconButton(onClick = { update("") }) {
              Icon(Icons.Outlined.Close, stringResource(StringsR.string.lv_clear))
            }
          }
          TopBarTrailingIcon(
            searchActive = searchActive,
            showAddBookHint = showAddBookHint,
            showFolderPickerIcon = showFolderPickerIcon,
            onBookFolderClick = onBookFolderClick,
            onSettingsClick = onSettingsClick,
          )
        },
      )
    },
    expanded = searchActive,
    onExpandedChange = onActiveChange,
    modifier = Modifier
      .fillMaxWidth()
      .libraryMist()
      .padding(horizontal = horizontalPadding),
    content = {
      LvTabs(online, ::switch)
      if (online) {
        LvHost(query)
      } else {
        if (
          searchViewState is BookSearchViewState.SearchResults && !searchViewState.searching &&
          searchViewState.books.isEmpty() && query.isNotBlank()
        ) {
          TextButton(onClick = {
            publicQuery = query
            switch(true)
          }) { Text(stringResource(StringsR.string.lv_scope)) }
        }
        BookSearchContent(
          sharedTransitionScope = sharedTransitionScope,
          viewState = searchViewState,
          contentPadding = PaddingValues(),
          onQueryChange = onQueryChange,
          onBookClick = onSearchBookClick,
          onBookLongClick = onSearchBookLongClick,
        )
      }
    },
  )
}
