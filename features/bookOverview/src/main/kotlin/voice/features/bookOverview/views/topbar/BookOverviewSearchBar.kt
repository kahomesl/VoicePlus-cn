package voice.features.bookOverview.views.topbar

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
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
  SearchBar(
    colors = SearchBarDefaults.colors(containerColor = Color.Transparent, dividerColor = Color.Transparent),
    inputField = {
      SearchBarDefaults.InputField(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).libraryGlass(CircleShape),
        placeholder = { Text(stringResource(StringsR.string.library_search)) },
        query = if (searchActive) {
          searchViewState.query
        } else {
          ""
        },
        onQueryChange = onQueryChange,
        onSearch = onQueryChange,
        expanded = searchActive,
        onExpandedChange = onActiveChange,
        leadingIcon = {
          TopBarLeadingIcon(
            searchActive = searchActive,
            onActiveChange = onActiveChange,
          )
        },
        trailingIcon = {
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
      BookSearchContent(
        sharedTransitionScope = sharedTransitionScope,
        viewState = searchViewState,
        contentPadding = PaddingValues(),
        onQueryChange = onQueryChange,
        onBookClick = onSearchBookClick,
        onBookLongClick = onSearchBookLongClick,
      )
    },
  )
}
