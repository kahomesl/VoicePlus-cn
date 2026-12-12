package voice.features.bookOverview.views

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.features.bookOverview.overview.BookOverviewItemViewState

@Composable
internal fun BookshelfBook(
  book: BookOverviewItemViewState,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  sharedTransitionScope: SharedTransitionScope?,
  modifier: Modifier = Modifier,
  coverModifier: Modifier = Modifier,
  detailsModifier: Modifier = Modifier,
  chipModifier: Modifier = Modifier,
  title: String = book.name,
  overline: String? = null,
  onCoverReady: () -> Unit = {},
  compact: Boolean = false,
) {
  GridBookBody(
    book = book,
    modifier = modifier
      .padding(vertical = BooksTileVerticalPadding)
      .combinedClickable(
        onClick = { onBookClick(book.id) },
        onLongClick = onBookLongClick?.let { { it(book.id) } },
      ),
    coverModifier = coverModifier,
    detailsModifier = detailsModifier,
    chipModifier = chipModifier,
    title = title,
    overline = overline,
    onCoverReady = onCoverReady,
    sharedTransitionScope = sharedTransitionScope,
    compact = compact,
    portrait = true,
  )
}

internal val BooksTileVerticalPadding = 6.dp
