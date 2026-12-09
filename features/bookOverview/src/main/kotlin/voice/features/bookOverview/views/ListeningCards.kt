package voice.features.bookOverview.views

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.NumberFormat
import kotlin.math.floor
import voice.core.data.BookId
import voice.core.ui.glassSurface
import voice.core.ui.sharedBookCover
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.series.LibraryEntry
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

@Composable
internal fun CurrentListeningStrip(
  entries: List<LibraryEntry>,
  tile: @Composable (LibraryEntry, Modifier) -> Unit,
) {
  val state = rememberLazyListState()
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cardWidth = if (entries.size == 1) maxWidth else (maxWidth * .80f).coerceAtMost(320.dp)
    LazyRow(
      state = state,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("current-listening-strip")
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
          drawContent()
          val info = state.layoutInfo
          val last = info.visibleItemsInfo.lastOrNull() ?: return@drawWithContent
          val edge = 28.dp.toPx().coerceAtMost(size.width / 3)
          val start = if (state.firstVisibleItemIndex == 0) state.firstVisibleItemScrollOffset.toFloat().coerceAtMost(edge) else edge
          val end = if (last.index == info.totalItemsCount - 1) {
            (last.offset + last.size - info.viewportEndOffset).toFloat().coerceIn(0f, edge)
          } else {
            edge
          }
          val left = if (layoutDirection == LayoutDirection.Ltr) start else end
          val right = if (layoutDirection == LayoutDirection.Ltr) end else start
          if (left > 0) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, left), blendMode = BlendMode.DstIn)
          if (right > 0) {
            drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - right, size.width), blendMode = BlendMode.DstIn)
          }
        },
    ) {
      items(entries, key = { it.key }) { entry -> tile(entry, Modifier.width(cardWidth).padding(vertical = 3.dp)) }
    }
  }
}

@Composable
internal fun CurrentListeningCard(
  book: BookOverviewItemViewState,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  scope: SharedTransitionScope?,
) {
  val percent = remember(book.progress) {
    NumberFormat.getPercentInstance().format(floor(book.progress * 100) / 100)
  }
  Row(
    Modifier.fillMaxWidth().glassSurface(MaterialTheme.shapes.large)
      .combinedClickable(onClick = { onBookClick(book.id) }, onLongClick = onBookLongClick?.let { { it(book.id) } })
      .padding(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ListeningCover(book, Modifier.size(48.dp).sharedBookCover(book.id, scope))
    Column(Modifier.weight(1f).padding(end = 4.dp)) {
      Text(book.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(book.statusLabel(), Modifier.weight(1f), style = TileSubtitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(percent, style = TileSubtitleStyle)
      }
      BookProgress(book, Modifier.padding(top = 3.dp))
    }
  }
}

@Composable
internal fun NowPlayingBar(
  book: BookOverviewItemViewState,
  playing: Boolean,
  onOpen: () -> Unit,
  onPlayPause: () -> Unit,
) {
  Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
    Column(
      Modifier.widthIn(max = 620.dp).fillMaxWidth().glassSurface(MaterialTheme.shapes.extraLarge).testTag("now-playing"),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ListeningCover(book, Modifier.size(44.dp))
          Column {
            Text(book.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = book.chapterName?.takeUnless { it.isBlank() || it == book.name } ?: book.statusLabel()
            Text(subtitle, style = TileSubtitleStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
        IconButton(onClick = onPlayPause) {
          Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) StringsR.string.pause else StringsR.string.play),
            Modifier.size(30.dp),
          )
        }
      }
      BookProgress(book, Modifier.padding(start = 17.dp, end = 17.dp, top = 2.dp, bottom = 7.dp))
    }
  }
}

@Composable
private fun ListeningCover(book: BookOverviewItemViewState, modifier: Modifier) {
  val fallback = painterResource(UiR.drawable.album_art)
  AsyncImage(
    model = book.cover?.file,
    contentDescription = null,
    modifier = modifier.clip(MaterialTheme.shapes.small),
    contentScale = ContentScale.Crop,
    placeholder = fallback,
    error = fallback,
  )
}

@Composable
private fun BookProgress(book: BookOverviewItemViewState, modifier: Modifier) {
  LinearProgressIndicator(
    progress = { book.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f },
    modifier = modifier.fillMaxWidth().height(2.dp),
    gapSize = 0.dp,
    drawStopIndicator = {},
  )
}
