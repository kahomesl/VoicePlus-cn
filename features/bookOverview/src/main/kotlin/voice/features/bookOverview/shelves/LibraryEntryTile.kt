package voice.features.bookOverview.shelves

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import voice.core.data.BookId
import voice.features.bookOverview.overview.BookOverviewLayoutMode
import voice.features.bookOverview.series.LibraryEntry
import voice.features.bookOverview.series.SeriesCard
import voice.features.bookOverview.views.CurrentListeningCard
import voice.features.bookOverview.views.LibraryGridBook
import voice.features.bookOverview.views.ListBookRow
import voice.features.bookOverview.views.QueueBadge
import voice.features.bookOverview.views.SelectionMark

@Composable
internal fun LibraryEntryTile(
  entry: LibraryEntry,
  layout: BookOverviewLayoutMode,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  onSeriesClick: (String, Rect) -> Unit,
  onSeriesLongClick: ((BookId) -> Unit)?,
  onCoverOrigin: (String) -> Unit,
  activeCoverKey: String?,
  sharedTransitionScope: SharedTransitionScope?,
  openSeriesKey: String?,
  selecting: Boolean,
  selected: Set<BookId>,
  onSelect: (Set<BookId>) -> Unit,
  modifier: Modifier = Modifier,
  compactBooks: Boolean = false,
  dragState: LibraryShelfDragState? = null,
  onOrganise: ((Set<BookId>) -> Unit)? = null,
  playingBook: BookId? = null,
) {
  val ids = entry.allBooks.map { it.value.id }.toSet()
  val toggle = { onSelect(ids) }
  // Where the tile is, read only when a drag starts; recording it each frame cost every tile work while scrolling.
  val placed = remember(entry.key) { arrayOfNulls<LayoutCoordinates>(1) }
  val bounds = remember(entry.key) { { placed[0]?.boundsInRootOrNull() } }
  DisposableEffect(dragState, entry.key) {
    onDispose { dragState?.unregisterEntry(entry.key) }
  }
  val moving = dragState?.let { it.dragged == entry.key || it.returning == entry.key } == true
  // Holding a book lifts it; letting go without moving still opens its menu, as a long press did.
  val holdMenu: (() -> Unit)? = when {
    selecting || onOrganise != null -> null
    entry.seriesName != null -> onSeriesLongClick?.let { { it(entry.allBooks.first().value.id) } }
    else -> onBookLongClick?.let { { it(entry.books.single().value.id) } }
  }
  val menu = rememberUpdatedState(holdMenu)
  val touchSlop = LocalViewConfiguration.current.touchSlop
  val dragModifier = if (dragState == null) {
    Modifier
  } else {
    Modifier
      .onPlaced {
        placed[0] = it
        dragState.registerEntry(entry.key, entry.sectionId, entry.itemId, bounds)
      }
      .pointerInput(entry.key, dragState, touchSlop, ids) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
          val pointer = placed[0]?.takeIf { it.isAttached }?.localToRoot(press.position) ?: return@awaitEachGesture
          dragState.start(entry.key, entry.itemId, ids, entry.sectionId, pointer)
          // Crossing touch slop cancels the menu for this entire gesture, even if the
          // finger comes back to its starting point. Never treat cancellation as a drop.
          var moved = false
          try {
            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Initial)
              val change = event.changes.firstOrNull { it.id == press.id } ?: break
              val released = change.changedToUp()
              val delta = change.positionChange()
              moved = moved || (change.position - press.position).getDistanceSquared() >= touchSlop * touchSlop
              change.consume()
              if (!change.pressed) {
                if (released && !moved) menu.value?.invoke()
                if (released && moved && dragState.dragged == entry.key) dragState.drop()
                break
              }
              if (dragState.dragged == entry.key) dragState.drag(delta)
            }
          } finally {
            if (dragState.dragged == entry.key) dragState.cancel()
          }
        }
      }
      .zIndex(if (moving) 2f else 0f)
      .graphicsLayer {
        val offset = dragState.visualOffset(entry.key)
        translationX = offset.x
        translationY = offset.y
        if (moving) {
          scaleX = 1.035f
          scaleY = 1.035f
          alpha = .94f
          shadowElevation = 12.dp.toPx()
        }
      }
  }
  val target = if (dragState?.hoveredEntry == entry.key) {
    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
  } else {
    Modifier
  }
  Box(modifier.then(dragModifier).then(target).then(if (entry.seriesName == null) Modifier.testTag(entry.key) else Modifier)) {
    if (entry.seriesName != null) {
      SeriesCard(
        entry,
        onClick = { bounds ->
          when {
            selecting -> toggle()
            onOrganise != null -> onOrganise(ids)
            else -> onSeriesClick(entry.key, bounds)
          }
        },
        onLongClick = when {
          selecting -> toggle
          onOrganise != null || dragState != null -> null
          else -> onSeriesLongClick?.let { { it(entry.allBooks.first().value.id) } }
        },
        listMode = layout == BookOverviewLayoutMode.List,
        booksMode = layout == BookOverviewLayoutMode.Books,
        expanded = entry.key == openSeriesKey,
        compact = compactBooks,
      )
    } else {
      val click: (BookId) -> Unit = {
        if (selecting) {
          toggle()
        } else if (onOrganise != null) {
          onOrganise(ids)
        } else {
          onCoverOrigin(entry.key)
          onBookClick(it)
        }
      }
      val longClick: ((BookId) -> Unit)? = when {
        selecting -> ({ toggle() })
        onOrganise != null || dragState != null -> null
        else -> onBookLongClick
      }
      val scope = sharedTransitionScope.takeIf { entry.key == activeCoverKey }
      if (entry.sectionId == CURRENT) {
        val book = entry.books.single().value
        CurrentListeningCard(book, click, longClick, scope, playing = book.id == playingBook)
      } else if (layout == BookOverviewLayoutMode.List) {
        ListBookRow(entry.books.single().value, click, longClick, scope, queuePosition = entry.queuePosition)
      } else {
        LibraryGridBook(entry.books.single().value, click, longClick, scope, layout == BookOverviewLayoutMode.Books, compactBooks)
        entry.queuePosition?.let { QueueBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp)) }
      }
    }
    if (selecting) {
      val checked = selected.containsAll(ids)
      SelectionMark(
        state = ToggleableState(checked),
        overCover = layout != BookOverviewLayoutMode.List,
        modifier = Modifier.align(Alignment.TopEnd)
          .toggleable(checked, role = Role.Checkbox, onValueChange = { toggle() })
          .minimumInteractiveComponentSize(),
      )
    }
  }
}
