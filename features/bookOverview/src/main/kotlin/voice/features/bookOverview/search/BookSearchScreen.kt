package voice.features.bookOverview.search

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.features.bookOverview.overview.BookOverviewLayoutMode
import voice.features.bookOverview.views.LibraryGridBook
import voice.features.bookOverview.views.ListBookRow
import voice.features.bookOverview.views.booksColumnCount
import voice.core.strings.R as StringsR

@Composable
internal fun BookSearchContent(
  sharedTransitionScope: SharedTransitionScope?,
  viewState: BookSearchViewState,
  contentPadding: PaddingValues,
  onQueryChange: (String) -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: (BookId) -> Unit,
) {
  when (viewState) {
    is BookSearchViewState.EmptySearch -> {
      LazyColumn(
        modifier = Modifier.padding(contentPadding),
        contentPadding = PaddingValues(14.dp),
      ) {
        suggestions(viewState.recentQueries, authors = false, onQueryChange = onQueryChange)
        if (viewState.recentQueries.isNotEmpty() && viewState.suggestedAuthors.isNotEmpty()) {
          item { Spacer(Modifier.height(16.dp)) }
        }
        suggestions(viewState.suggestedAuthors, authors = true, onQueryChange = onQueryChange)
      }
    }
    is BookSearchViewState.SearchResults -> {
      when (viewState.layoutMode) {
        BookOverviewLayoutMode.List -> {
          LazyColumn(
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier
              .testTag("book-search-results")
              .padding(contentPadding)
              .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = {
              items(viewState.books) { book ->
                ListBookRow(
                  book = book,
                  onBookClick = onBookClick,
                  onBookLongClick = onBookLongClick,
                  sharedTransitionScope = sharedTransitionScope,
                )
              }
            },
          )
        }
        BookOverviewLayoutMode.Grid, BookOverviewLayoutMode.Books -> {
          val booksMode = viewState.layoutMode == BookOverviewLayoutMode.Books
          BoxWithConstraints(Modifier.padding(contentPadding)) {
            val columns = if (booksMode) {
              booksColumnCount(maxWidth, viewState.booksPerRow, LocalDensity.current.fontScale)
            } else {
              (maxWidth / 180.dp).toInt().coerceAtLeast(1)
            }
            LazyVerticalGrid(
              modifier = Modifier.testTag("book-search-results"),
              columns = GridCells.Fixed(columns),
              // 20dp between rows, as in the library: Books tiles bring their own padding.
              verticalArrangement = Arrangement.spacedBy(if (booksMode) 0.dp else 20.dp),
              horizontalArrangement = Arrangement.spacedBy(if (booksMode) 8.dp else 16.dp),
              contentPadding = PaddingValues(horizontal = if (booksMode) 12.dp else 16.dp, vertical = 8.dp),
              content = {
                items(viewState.books, key = { it.id.value }) { book ->
                  LibraryGridBook(
                    booksMode = booksMode,
                    book = book,
                    onBookClick = onBookClick,
                    onBookLongClick = onBookLongClick,
                    sharedTransitionScope = sharedTransitionScope,
                    compact = booksMode && columns >= 3 && maxWidth / columns < 144.dp,
                  )
                }
              },
            )
          }
        }
      }
    }
  }
}

private fun LazyListScope.suggestions(
  values: List<String>,
  authors: Boolean,
  onQueryChange: (String) -> Unit,
) {
  itemsIndexed(values) { index, value ->
    val top = if (index == 0) 20.dp else 0.dp
    val bottom = if (index == values.lastIndex) 20.dp else 0.dp
    ListItem(
      modifier = Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).clickable { onQueryChange(value) },
      headlineContent = { Text(value) },
      colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
      leadingContent = {
        Icon(
          imageVector = if (authors) Icons.Outlined.Person else Icons.Outlined.History,
          contentDescription = stringResource(
            if (authors) StringsR.string.cover_search_author else StringsR.string.cover_search_icon_recent,
          ),
          tint = if (authors) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
    )
  }
}
