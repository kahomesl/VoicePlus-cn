package voice.features.bookOverview.views

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.ui.RatingLabel
import voice.core.ui.formatShortTime
import voice.core.ui.libraryGlass
import voice.core.ui.sharedBookCover
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.overview.BookOverviewLayoutMode
import voice.features.bookOverview.series.LibraryEntry
import voice.features.bookOverview.shelves.CURRENT
import voice.features.bookOverview.shelves.LibraryEntryTile
import voice.features.bookOverview.shelves.LibrarySection
import voice.features.bookOverview.shelves.LibraryShelfDragState
import voice.features.bookOverview.shelves.boundsInRootOrNull
import voice.core.strings.R as StringsR

@Composable
internal fun ListBooks(
  sharedTransitionScope: SharedTransitionScope?,
  state: LazyListState,
  sections: List<LibrarySection>,
  onShelfToggle: (LibrarySection) -> Unit,
  onShelfMenu: (String) -> Unit,
  onShelfAdd: (String) -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  showPermissionBugCard: Boolean,
  onPermissionBugCardClick: () -> Unit,
  onSeriesClick: (String, Rect) -> Unit = { _, _ -> },
  onSeriesLongClick: (BookId) -> Unit = {},
  openSeriesKey: String? = null,
  onCoverOrigin: (String) -> Unit = {},
  activeCoverKey: String? = null,
  selecting: Boolean = false,
  selected: Set<BookId> = emptySet(),
  onSelect: (Set<BookId>) -> Unit = {},
  organising: Boolean = false,
  dragState: LibraryShelfDragState? = null,
  onOrganise: (Set<BookId>) -> Unit = {},
  onUpNextClick: () -> Unit = {},
  topInset: Dp = 0.dp,
  bottomInset: Dp = 0.dp,
  playingBook: BookId? = null,
) {
  Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 840.dp),
      state = state,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(top = topInset + 8.dp, start = 16.dp, end = 16.dp, bottom = bottomInset + 12.dp),
    ) {
      if (showPermissionBugCard) {
        item(key = "permission") {
          PermissionBugCard(onPermissionBugCardClick)
        }
      }
      sections.filter { (!selecting && !organising) || !it.projection }.forEachIndexed { index, section ->
        val expanded = section.expanded
        item(
          key = "header:${section.id}",
          contentType = "header",
        ) {
          // Where the heading is, read only while something is being dragged.
          val header = remember { arrayOfNulls<LayoutCoordinates>(1) }
          val headerBounds = remember { { header[0]?.boundsInRootOrNull() } }
          DisposableEffect(dragState, section.id) {
            onDispose { dragState?.unregisterShelf(section.id) }
          }
          ShelfHeader(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("shelf-header:${section.id}")
              .padding(top = if (index == 0) 0.dp else 10.dp, start = 2.dp)
              .onPlaced {
                header[0] = it
                dragState?.registerShelf(section.id, headerBounds)
              },
            title = section.title(),
            count = section.count.takeUnless { section.projection && !section.upNext },
            expanded = expanded,
            onToggle = if (section.projection) null else ({ onShelfToggle(section) }),
            onMenu = if (section.projection || selecting) null else ({ onShelfMenu(section.id) }),
            dropActive = dragState?.hoveredShelf == section.id,
            onOpen = onUpNextClick.takeIf { section.upNext },
          )
        }
        if (expanded) {
          if (section.entries.isEmpty()) {
            item(key = "empty:${section.id}") {
              if (section.totalCount > 0 || selecting) {
                Text(
                  stringResource(if (selecting) StringsR.string.library_empty_shelf else StringsR.string.library_no_matching_books),
                  Modifier.padding(16.dp),
                )
              } else {
                TextButton(onClick = { onShelfAdd(section.id) }) { Text(stringResource(StringsR.string.series_add_books)) }
              }
            }
          }
          val tile: @Composable (LibraryEntry, Modifier) -> Unit = { entry, modifier ->
            LibraryEntryTile(
              entry = entry,
              playingBook = playingBook,
              layout = BookOverviewLayoutMode.List,
              onBookClick = onBookClick,
              onBookLongClick = onBookLongClick,
              onSeriesClick = onSeriesClick,
              onSeriesLongClick = onSeriesLongClick,
              onCoverOrigin = onCoverOrigin,
              activeCoverKey = activeCoverKey,
              sharedTransitionScope = sharedTransitionScope,
              openSeriesKey = openSeriesKey,
              selecting = selecting && !section.projection,
              selected = selected,
              onSelect = onSelect,
              modifier = modifier,
              dragState = dragState,
              onOrganise = if (organising) onOrganise else null,
            )
          }
          if (section.id == CURRENT) {
            item(key = CURRENT) { CurrentListeningStrip(section.entries, tile) }
          } else {
            items(section.entries, key = { it.key }, contentType = { "item" }) { entry ->
              tile(entry, Modifier.animateItem())
            }
          }
        }
      }
      item {
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.systemBars))
      }
    }
  }
}

@Composable
internal fun ListBookRow(
  book: BookOverviewItemViewState,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  sharedTransitionScope: SharedTransitionScope?,
  modifier: Modifier = Modifier,
  queuePosition: Int? = null,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .libraryGlass(RoundedCornerShape(23.dp))
      .combinedClickable(
        onClick = { onBookClick(book.id) },
        onLongClick = onBookLongClick?.let { { it(book.id) } },
      ),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      ListeningCover(
        book,
        Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
          .size(60.dp, 75.dp).sharedBookCover(book.id, sharedTransitionScope),
        RoundedCornerShape(14.dp),
      )

      Column(
        Modifier
          .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
          .weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = book.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (book.author != null) {
          Text(
            text = book.author,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          StatusWithRating(book, MaterialTheme.typography.labelMedium, Modifier.weight(1f, fill = false))

          if (!book.finished && book.progress > 0f) {
            Text(
              text = "${(book.progress * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }

      if (queuePosition != null) {
        QueueBadge(queuePosition, Modifier.padding(horizontal = 12.dp))
      }

      if (book.finished) {
        CompletedMedal(
          size = 44.dp,
          modifier = Modifier.padding(end = 12.dp),
        )
      }
    }

    if (!book.finished && book.progress > 0.05f) {
      LinearProgressIndicator(
        progress = { book.progress },
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
          .height(GridBarHeight),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .10f),
        gapSize = 0.dp,
        drawStopIndicator = {},
      )
    }
  }
}

/** The book's status line, with its star rating after it when rated. */
@Composable
internal fun StatusWithRating(
  book: BookOverviewItemViewState,
  style: TextStyle,
  modifier: Modifier = Modifier,
) {
  Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = book.statusLabel(),
      modifier = Modifier.weight(1f, fill = false),
      style = style,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    book.rating?.let { RatingLabel(it, style = style) }
  }
}

/**
 * Time left at the listener's speed while listening (issue #6), and otherwise the book's length
 * (Discussion #32), written like "14h 20m". A shelf sorted by length shows every book's length.
 * A finished book in a list row says when it was finished instead; a tile has no room for that,
 * and its medal already says it. Empty while a book's length is still unknown.
 *
 * @param sayLeft false drops the word "left", where the bar and percentage already say it.
 */
@Composable
internal fun BookOverviewItemViewState.statusLabel(
  tile: Boolean = false,
  sayLeft: Boolean = true,
): String {
  val listening = !showLength && !finished && progress > 0f
  return when {
    listening && !sayLeft -> formatShortTime(remainingMs)
    listening -> stringResource(StringsR.string.book_time_left, formatShortTime(remainingMs))
    durationMs <= 0 && !finished -> ""
    showLength || !finished || tile -> if (durationMs > 0) formatShortTime(durationMs) else ""
    finishedOn != null -> stringResource(StringsR.string.book_finished_on, finishedOn)
    else -> stringResource(StringsR.string.book_header_completed)
  }
}

@Composable
@Preview
private fun ListBookRowPreviewFinished() {
  ListBookRow(
    book = BookOverviewPreviewParameterProvider().book().copy(progress = 1f, finished = true, finishedOn = "12 Mar 2026"),
    onBookClick = {},
    onBookLongClick = {},
    sharedTransitionScope = null,
  )
}

@Composable
@Preview
private fun ListBookRowPreviewWithProgress() {
  ListBookRow(
    book = BookOverviewPreviewParameterProvider().book().copy(progress = 0.6f),
    onBookClick = {},
    onBookLongClick = {},
    sharedTransitionScope = null,
  )
}

@Composable
@Preview
private fun ListBookRowPreviewWithoutProgress() {
  ListBookRow(
    book = BookOverviewPreviewParameterProvider().book().copy(progress = 0f),
    onBookClick = {},
    onBookLongClick = {},
    sharedTransitionScope = null,
  )
}
